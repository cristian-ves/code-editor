package com.cunoc.contactoalien.compiler.semantic;

import com.cunoc.contactoalien.compiler.ast.AstVisitor;
import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.*;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.common.Phase;
import com.cunoc.contactoalien.compiler.symbols.Symbol;
import com.cunoc.contactoalien.compiler.symbols.Symbol.Category;
import com.cunoc.contactoalien.compiler.symbols.SymbolTable;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Signature;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.Type.ClassType;
import com.cunoc.contactoalien.compiler.types.Type.StructType;
import com.cunoc.contactoalien.compiler.types.TypeTable;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Semantic analysis for Y, Zetariano and Pig Latin in two passes: first registers structs, classes (with their
 * attributes, method and constructor signatures) and function signatures; then walks the bodies filling the symbol
 * table. Every visit returns the node's type (statements return {@link Type#VACIO}); {@link Type#ERROR} marks a value
 * that already produced an error, so nothing built on it is reported again.
 *
 * <p>Errors detected: undeclared names, duplicate declarations in a scope, incompatible types in a declaration,
 * assignment, argument or return, invalid operations (per {@link TypeTable}), non-bool conditions, calls whose
 * arguments fit no signature, misplaced break/continue, initializers that do not match their struct or array, reads
 * into non-primitive targets, case values that cannot be compared with the switch value, constant indexes out of
 * range, functions that may end without returning their value and unreachable statements.
 */
public class SemanticAnalyzer implements AstVisitor<Type> {

    private final Language language;
    private final TypeTable types = new TypeTable();
    private final SymbolTable symbols = new SymbolTable();
    private final List<CompilerError> errors = new ArrayList<>();
    /** Structs registered in the first pass, to fill their fields when visited. */
    private final Map<StructDecl, StructType> registered = new IdentityHashMap<>();
    /** Structs rejected as duplicates in the first pass; they are skipped afterwards. */
    private final Map<StructDecl, Boolean> rejected = new IdentityHashMap<>();
    /** Classes registered in the first pass. */
    private final Map<ClassDecl, ClassType> classes = new IdentityHashMap<>();
    /** Resolved types of class members (attribute type, method return type), computed in the first pass. */
    private final Map<Member, Type> memberTypes = new IdentityHashMap<>();
    /** Signatures of Y functions by name (the first declaration wins). */
    private final Map<String, Signature> functions = new HashMap<>();
    /** Return type of every function, method and constructor (constructors return vacio). */
    private final Map<FuncDecl, Type> returnTypes = new IdentityHashMap<>();
    /** Class whose body is being analyzed (Zetariano), or null. */
    private ClassType currentClass;
    /** Function, method or constructor whose body is being analyzed, or null. */
    private FuncDecl currentFunction;
    private Type currentReturn = Type.VACIO;
    /** Loops and switches that enclose the current statement, inside the current function. */
    private int loopDepth;
    private int switchDepth;
    /** Assignments of the program being analyzed, which may replace the array held by an attribute. */
    private ArraySizes programSizes = ArraySizes.of(null);
    /** Type of every expression visited; a { ... } initializer has the type of the target it fills. */
    private final Map<Expr, Type> expressionTypes = new IdentityHashMap<>();
    /** Signature chosen for each call to a function, method or constructor. */
    private final Map<Node, Signature> signatures = new IdentityHashMap<>();
    /** Variables that name an attribute of the current class, without "this.". */
    private final Set<Var> attributes = Collections.newSetFromMap(new IdentityHashMap<>());

    public SemanticAnalyzer(Language language) {
        this.language = language;
    }

    public void analyze(Program program) {
        program.accept(this);
    }

    /**
     * Makes the declarations of an imported file (Pig Latin) visible: its structs, classes and functions. Errors
     * inside the imported file are not reported here; that file is checked when it is compiled on its own.
     */
    public void importDeclarations(Program imported) {
        int before = errors.size();
        declareGlobals(imported.declarations());
        errors.subList(before, errors.size()).clear();
    }

    /** Reports an error found outside the AST walk (e.g. an import that cannot be loaded). */
    public void addError(Node at, String message) {
        error(at, message);
    }

    public TypeTable types() {
        return types;
    }

    public SymbolTable symbols() {
        return symbols;
    }

    public List<CompilerError> errors() {
        return List.copyOf(errors);
    }

    /** Type computed for an expression, or null if it was not visited. */
    public Type typeOf(Expr e) {
        return expressionTypes.get(e);
    }

    /** Signature chosen for a call or a {@code new}, or null if it is unknown (e.g. an external class). */
    public Signature signatureOf(Expr call) {
        return signatures.get(call);
    }

    /** Whether a variable is an attribute of the current class used without "this.". */
    public boolean isAttribute(Var v) {
        return attributes.contains(v);
    }

    // ---------------------------------------------------------------- helpers

    private Type visit(Expr e) {
        Type type = e.accept(this);
        expressionTypes.put(e, type);
        return type;
    }

    private void error(Node at, String message) {
        errors.add(new CompilerError(Phase.SEMANTICO, message, at.line(), at.column()));
    }

    private void declare(String name, Category category, Type type, Node at) {
        if (!symbols.declare(name, category, type, at.line(), at.column())) {
            error(at, "'" + name + "' ya está declarado en este ámbito");
        }
    }

    private Type resolve(TypeRef ref, int extraDimensions) {
        Optional<Type> base = types.lookup(ref.name());
        if (base.isEmpty()) {
            error(ref, "El tipo '" + ref.name() + "' no está declarado");
            return Type.ERROR;
        }
        return withDimensions(base.get(), ref.dimensions() + extraDimensions);
    }

    /** Like {@link #resolve} but silent: the same TypeRef is resolved (and reported) again when its body is visited. */
    private Type resolveQuietly(TypeRef ref) {
        return types.lookup(ref.name()).map(base -> withDimensions(base, ref.dimensions())).orElse(Type.ERROR);
    }

    private static Type withDimensions(Type base, int dimensions) {
        return dimensions == 0 ? base : new ArrayType(base, dimensions);
    }

    private static Type withoutSizes(Type type) {
        return type instanceof ArrayType array ? array.withSizes(List.of()) : type;
    }

    private static List<Integer> sizesOf(Type type) {
        return type instanceof ArrayType array ? array.sizes() : List.of();
    }

    private List<Type> paramTypes(FuncDecl f) {
        List<Type> params = new ArrayList<>();
        for (Param p : f.params()) {
            params.add(resolveQuietly(p.type()));
        }
        return params;
    }

    /** Whether {@code value} can be stored in {@code target}; a { ... } list is accepted for a struct. */
    private boolean accepts(Type target, Type value, Expr valueNode) {
        return types.isAssignable(target, value) || (target instanceof StructType && valueNode instanceof ListLiteral);
    }

    private void checkAssignable(Type target, Type value, Expr valueNode, Node at) {
        if (!accepts(target, value, valueNode)) {
            error(at, "Tipos incompatibles: no se puede asignar " + value.name() + " a " + target.name());
        }
    }

    private void checkCondition(Expr condition, String statement) {
        if (condition == null) {
            return;
        }
        Type type = visit(condition);
        if (!type.isError() && type != Type.BOOL) {
            error(condition, "La condición de " + statement + " debe ser bool, pero es " + type.name());
        }
    }

    private void block(String scopeName, List<Stmt> body) {
        symbols.enter(scopeName);
        statements(body);
        symbols.exit();
    }

    /** Visits every statement; only the first unreachable one of the list is reported. */
    private void statements(List<Stmt> body) {
        Stmt cut = null;
        boolean reported = false;
        for (Stmt s : body) {
            if (cut != null && !reported) {
                error(s, "Código inalcanzable: esta sentencia está después de un '" + cutWord(cut) + "'");
                reported = true;
            }
            s.accept(this);
            if (cut == null && !completesNormally(s)) {
                cut = s;
            }
        }
    }

    /** Whether the statement after {@code s} can be reached: false after a return, break or continue. */
    private static boolean completesNormally(Stmt s) {
        if (s instanceof ReturnStmt || s instanceof BreakStmt || s instanceof ContinueStmt) {
            return false;
        }
        if (s instanceof Block b) {
            return completesNormally(b.body());
        }
        if (s instanceof IfStmt i) {
            return i.elseBody() == null || completesNormally(i.elseBody())
                    || i.branches().stream().anyMatch(b -> completesNormally(b.body()));
        }
        return true;
    }

    private static boolean completesNormally(List<Stmt> body) {
        return body.stream().allMatch(SemanticAnalyzer::completesNormally);
    }

    /** The keyword that cuts the flow in {@code s}; for an if, the one of its first branch. */
    private String cutWord(Stmt s) {
        if (s instanceof BreakStmt) {
            return breakWord();
        }
        if (s instanceof ContinueStmt) {
            return continueWord();
        }
        List<Stmt> body = s instanceof Block b ? b.body()
                : s instanceof IfStmt i ? i.branches().get(0).body() : List.of();
        for (Stmt inner : body) {
            if (!completesNormally(inner)) {
                return cutWord(inner);
            }
        }
        return returnWord();
    }

    /** Whether every path through {@code s} ends in a return. Conservative: while and for never guarantee it. */
    private static boolean alwaysReturns(Stmt s) {
        if (s instanceof ReturnStmt) {
            return true;
        }
        if (s instanceof Block b) {
            return alwaysReturns(b.body());
        }
        if (s instanceof IfStmt i) {
            return i.elseBody() != null && alwaysReturns(i.elseBody())
                    && i.branches().stream().allMatch(b -> alwaysReturns(b.body()));
        }
        if (s instanceof SwitchStmt w) {
            return w.defaultBody() != null && caseReturns(w.defaultBody())
                    && w.cases().stream().allMatch(c -> caseReturns(c.body()));
        }
        if (s instanceof DoWhileStmt d) {
            return alwaysReturns(d.body()) && !jumps(d.body(), true, true);
        }
        return false;
    }

    private static boolean alwaysReturns(List<Stmt> body) {
        return body.stream().anyMatch(SemanticAnalyzer::alwaysReturns);
    }

    private static boolean caseReturns(List<Stmt> body) {
        return alwaysReturns(body) && !jumps(body, true, false);
    }

    /** Whether a reachable break (or continue) in {@code body} belongs to the loop or switch that encloses it. */
    private static boolean jumps(List<Stmt> body, boolean breaks, boolean continues) {
        for (Stmt s : body) {
            boolean found = false;
            if (s instanceof BreakStmt) {
                found = breaks;
            } else if (s instanceof ContinueStmt) {
                found = continues;
            } else if (s instanceof Block b) {
                found = jumps(b.body(), breaks, continues);
            } else if (s instanceof IfStmt i) {
                found = i.branches().stream().anyMatch(b -> jumps(b.body(), breaks, continues))
                        || (i.elseBody() != null && jumps(i.elseBody(), breaks, continues));
            } else if (s instanceof SwitchStmt w) {
                // A break inside a nested switch only leaves that switch.
                found = w.cases().stream().anyMatch(c -> jumps(c.body(), false, continues))
                        || (w.defaultBody() != null && jumps(w.defaultBody(), false, continues));
            }
            if (found) {
                return true;
            }
            if (!completesNormally(s)) {
                return false;
            }
        }
        return false;
    }

    private static boolean isPrimitive(Type type) {
        return type == Type.ENTERO || type == Type.FLOTANTE || type == Type.CADENA || type == Type.CARACTER
                || type == Type.BOOL;
    }

    private static String count(int amount, String singular, String plural) {
        return amount + " " + (amount == 1 ? singular : plural);
    }

    /** The keyword of each language for break, continue and switch (Pig Latin has no switch). */
    private String breakWord() {
        return switch (language) {
            case Y -> "romper";
            case ZETARIANO -> "break";
            case PIG -> "interrumpe";
        };
    }

    private String continueWord() {
        return switch (language) {
            case Y -> "continuar";
            case ZETARIANO -> "continue";
            case PIG -> "perge";
        };
    }

    /** Pig Latin has no return. */
    private String returnWord() {
        return language == Language.ZETARIANO ? "return" : "retornar";
    }

    private String switchWord() {
        return language == Language.ZETARIANO ? "switch" : "elegir";
    }

    private void registerStructs(List<? extends Decl> decls) {
        for (Decl d : decls) {
            if (d instanceof ClassDecl c) {
                ClassType type = new ClassType(c.name(), false);
                if (types.registerClass(type)) {
                    classes.put(c, type);
                } else {
                    error(c, "'" + c.name() + "' ya está declarado en este ámbito");
                }
            } else if (d instanceof Import i && !i.file() && !i.name().endsWith(".*")) {
                // Zetariano import of a class from another file: known by name, members unknown.
                String simpleName = i.name().substring(i.name().lastIndexOf('.') + 1);
                types.registerClass(new ClassType(simpleName, true));
            } else if (d instanceof StructDecl s) {
                StructType type = new StructType(s.name());
                if (types.registerStruct(type)) {
                    registered.put(s, type);
                } else {
                    rejected.put(s, true);
                    error(s, "'" + s.name() + "' ya está declarado en este ámbito");
                }
                registerStructs(s.members());
            }
        }
    }

    // ---------------------------------------------------------------- values stored somewhere

    /**
     * Visits {@code value} as something stored in {@code target} (declaration, assignment or return) and returns its
     * type. A { ... } initializer is checked element by element against a struct or array target, and a bare read
     * takes the type of a primitive target; both report their own errors and then return {@code target} or ERROR.
     *
     * @param name  the variable being initialized, for array size messages; may be null
     * @param sizes declared sizes of the array dimensions still to fill (empty when unknown)
     */
    private Type valueFor(Type target, Expr value, String name, List<Integer> sizes) {
        if (value instanceof ListLiteral list && target instanceof StructType struct) {
            expressionTypes.put(list, target);
            checkStructInitializer(struct, list);
            return target;
        }
        if (value instanceof ListLiteral list && target instanceof ArrayType array) {
            expressionTypes.put(list, target);
            checkArrayInitializer(array, list, name, sizes);
            return target;
        }
        if (value instanceof Read read) {
            visit(read);
            if (target.isError() || isPrimitive(target)) {
                return target;
            }
            error(read, "No se puede leer un valor de tipo " + target.name());
            return Type.ERROR;
        }
        return visit(value);
    }

    /** Each element against the field in the same position. Fewer elements than fields are accepted. */
    private void checkStructInitializer(StructType struct, ListLiteral list) {
        List<String> names = new ArrayList<>(struct.fields().keySet());
        List<Type> fieldTypes = new ArrayList<>(struct.fields().values());
        List<Expr> elements = list.elements();
        if (elements.size() > fieldTypes.size()) {
            error(elements.get(fieldTypes.size()), "La estructura " + struct.name() + " tiene "
                    + count(fieldTypes.size(), "campo", "campos") + ", pero el inicializador tiene "
                    + count(elements.size(), "elemento", "elementos"));
        }
        for (int i = 0; i < elements.size(); i++) {
            Expr element = elements.get(i);
            if (i >= fieldTypes.size()) {
                visit(element);
                continue;
            }
            Type field = fieldTypes.get(i);
            Type value = valueFor(field, element, names.get(i), sizesOf(field));
            if (!accepts(field, value, element)) {
                error(element, "El campo '" + names.get(i) + "' de " + struct.name() + " es " + field.name()
                        + ", pero recibió " + value.name());
            }
        }
    }

    /** Each element against the element type, and no more elements than the declared size (when known). */
    private void checkArrayInitializer(ArrayType array, ListLiteral list, String name, List<Integer> sizes) {
        List<Expr> elements = list.elements();
        if (!sizes.isEmpty() && name != null && sizes.get(0) >= 0 && elements.size() > sizes.get(0)) {
            error(elements.get(sizes.get(0)), "El arreglo '" + name + "' tiene tamaño " + sizes.get(0)
                    + ", pero el inicializador tiene " + count(elements.size(), "elemento", "elementos"));
        }
        Type element = array.element();
        List<Integer> inner = sizes.isEmpty() ? List.of() : sizes.subList(1, sizes.size());
        for (Expr e : elements) {
            Type value = valueFor(element, e, name, inner);
            checkAssignable(element, value, e, e);
        }
    }

    // ---------------------------------------------------------------- calls

    private List<Type> visitAll(List<Expr> args) {
        List<Type> result = new ArrayList<>();
        for (Expr arg : args) {
            result.add(visit(arg));
        }
        return result;
    }

    /** The first signature with as many parameters as arguments whose types accept them, or null. */
    private Signature choose(List<Signature> candidates, List<Expr> args, List<Type> argTypes) {
        for (Signature signature : candidates) {
            if (fits(signature, args, argTypes)) {
                return signature;
            }
        }
        return null;
    }

    private boolean fits(Signature signature, List<Expr> args, List<Type> argTypes) {
        if (signature.params().size() != args.size()) {
            return false;
        }
        for (int i = 0; i < args.size(); i++) {
            if (!accepts(signature.params().get(i), argTypes.get(i), args.get(i))) {
                return false;
            }
        }
        return true;
    }

    /** Keeps the signature of a call; a { ... } argument takes the type of a struct parameter. */
    private void chooseSignature(Node call, Signature signature, List<Expr> args) {
        signatures.put(call, signature);
        for (int i = 0; i < Math.min(args.size(), signature.params().size()); i++) {
            if (args.get(i) instanceof ListLiteral && signature.params().get(i) instanceof StructType struct) {
                expressionTypes.put(args.get(i), struct);
            }
        }
    }

    /** Checks a call against the only signature of a function: the number of arguments, then each type. */
    private void checkArguments(String name, Signature signature, List<Expr> args, List<Type> argTypes, Node call) {
        int expected = signature.params().size();
        if (args.size() != expected) {
            Node at = args.size() > expected ? args.get(expected) : call;
            error(at, "La función '" + name + "' espera " + count(expected, "argumento", "argumentos")
                    + ", pero recibió " + args.size());
            return;
        }
        for (int i = 0; i < expected; i++) {
            Type param = signature.params().get(i);
            if (!accepts(param, argTypes.get(i), args.get(i))) {
                error(args.get(i), "El argumento " + (i + 1) + " de '" + name + "' debe ser " + param.name()
                        + ", pero es " + argTypes.get(i).name());
            }
        }
    }

    /** Overloads of a method visible from a class, nearest class first. */
    private record Overloads(List<Signature> signatures, boolean complete) {
    }

    /** {@code complete} is false when an external class in the hierarchy may declare more overloads. */
    private static Overloads overloadsOf(ClassType type, String name) {
        List<Signature> found = new ArrayList<>();
        for (ClassType c = type; c != null; c = c.superclass()) {
            if (c.external()) {
                return new Overloads(found, false);
            }
            found.addAll(c.overloads(name));
        }
        return new Overloads(found, true);
    }

    /**
     * Type of a call to method {@code name} of {@code type}, or null if the class has no method with that name.
     * With {@code detailed}, a method with a single signature reports the number and types of its arguments like a
     * function; otherwise a call that fits no overload reports the argument types it received.
     */
    private Type callMethod(ClassType type, String name, List<Expr> args, List<Type> argTypes, Node at,
            boolean detailed) {
        Overloads overloads = overloadsOf(type, name);
        if (overloads.signatures().isEmpty()) {
            return overloads.complete() ? null : Type.ERROR;
        }
        if (detailed && overloads.complete() && overloads.signatures().size() == 1) {
            Signature only = overloads.signatures().get(0);
            chooseSignature(at, only, args);
            checkArguments(name, only, args, argTypes, at);
            return only.returns();
        }
        Signature match = choose(overloads.signatures(), args, argTypes);
        if (match != null) {
            chooseSignature(at, match, args);
            return match.returns();
        }
        if (overloads.complete() && argTypes.stream().noneMatch(Type::isError)) {
            error(at, "No hay un método '" + name + "' en la clase " + type.name() + " que reciba "
                    + Signature.describe(argTypes));
        }
        return Type.ERROR;
    }

    /** A class that declares no constructor only accepts a call without arguments. */
    private void checkConstructor(ClassType type, List<Expr> args, List<Type> argTypes, Node at) {
        if (type.external()) {
            return;
        }
        List<Signature> constructors = type.constructors().isEmpty()
                ? List.of(new Signature(List.of(), Type.VACIO))
                : type.constructors();
        Signature match = choose(constructors, args, argTypes);
        if (match != null) {
            chooseSignature(at, match, args);
        } else if (argTypes.stream().noneMatch(Type::isError)) {
            error(at, "No hay un constructor de " + type.name() + " que reciba " + Signature.describe(argTypes));
        }
    }

    // ---------------------------------------------------------------- program and declarations

    @Override
    public Type visitProgram(Program n) {
        programSizes = ArraySizes.of(n);
        declareGlobals(n.declarations());
        // Pass 2: function and method bodies, and Pig's global variables, in source order.
        for (Decl d : n.declarations()) {
            if (d instanceof FuncDecl || d instanceof ClassDecl || d instanceof VarDecl) {
                d.accept(this);
            }
        }
        if (!n.body().isEmpty()) {
            block("principal", n.body());
        }
        return Type.VACIO;
    }

    /** Pass 1: type names, then struct fields and class members, then function signatures. */
    private void declareGlobals(List<Decl> declarations) {
        registerStructs(declarations);
        for (Decl d : declarations) {
            if (d instanceof StructDecl s) {
                s.accept(this);
            } else if (d instanceof ClassDecl c && classes.containsKey(c)) {
                declareClassMembers(c, classes.get(c));
            }
        }
        for (Decl d : declarations) {
            if (d instanceof FuncDecl f) {
                Type returns = f.returnType() == null ? Type.VACIO : resolve(f.returnType(), 0);
                declare(f.name(), Category.FUNCION, returns, f);
                returnTypes.put(f, returns);
                functions.putIfAbsent(f.name(), new Signature(paramTypes(f), returns));
            }
        }
    }

    /** Resolves the superclass, the attribute types and the method and constructor signatures (no bodies yet). */
    private void declareClassMembers(ClassDecl n, ClassType type) {
        declare(n.name(), Category.CLASE, type, n);
        if (n.superName() != null) {
            Optional<Type> parent = types.lookup(n.superName());
            if (parent.isPresent() && parent.get() instanceof ClassType superclass) {
                type.setSuperclass(superclass);
            } else {
                error(n, "La clase '" + n.superName() + "' no está declarada");
                type.setSuperclass(new ClassType(n.superName(), true));
            }
        }
        ArraySizes sizes = ArraySizes.of(n);
        for (Member m : n.members()) {
            if (m.decl() instanceof VarDecl field) {
                Type fieldType = sizes.infer(field.name(), resolve(field.type(), 0), null);
                memberTypes.put(m, fieldType);
                type.attributes().putIfAbsent(field.name(), fieldType);
            } else if (m.decl() instanceof FuncDecl method && m.kind() == Member.Kind.CONSTRUCTOR) {
                memberTypes.put(m, type);
                returnTypes.put(method, Type.VACIO);
                type.constructors().add(new Signature(paramTypes(method), Type.VACIO));
            } else if (m.decl() instanceof FuncDecl method) {
                Type returns = method.returnType() == null ? Type.VACIO : resolve(method.returnType(), 0);
                memberTypes.put(m, returns);
                returnTypes.put(method, returns);
                type.addMethod(method.name(), new Signature(paramTypes(method), returns));
            }
        }
    }

    private static String signature(FuncDecl f) {
        List<String> params = new ArrayList<>();
        for (Param p : f.params()) {
            params.add(p.type().toString());
        }
        return f.name() + "(" + String.join(", ", params) + ")";
    }

    @Override
    public Type visitClassDecl(ClassDecl n) {
        ClassType type = classes.get(n);
        if (type == null) {
            return Type.ERROR;
        }
        currentClass = type;
        symbols.enter("clase " + n.name());
        for (Member m : n.members()) {
            Type memberType = memberTypes.get(m);
            if (m.decl() instanceof VarDecl field) {
                declare(field.name(), Category.ATRIBUTO, memberType, m);
            } else if (m.decl() instanceof FuncDecl f) {
                Category category = m.kind() == Member.Kind.CONSTRUCTOR ? Category.CONSTRUCTOR : Category.METODO;
                declare(signature(f), category, memberType, m);
            }
        }
        for (Member m : n.members()) {
            if (m.decl() instanceof FuncDecl f) {
                f.accept(this);
            }
        }
        symbols.exit();
        currentClass = null;
        return type;
    }

    @Override
    public Type visitMember(Member n) {
        return Type.VACIO;
    }

    @Override
    public Type visitImport(Import n) {
        return Type.VACIO;
    }

    @Override
    public Type visitBlock(Block n) {
        block("bloque@" + n.line(), n.body());
        return Type.VACIO;
    }

    @Override
    public Type visitStructDecl(StructDecl n) {
        if (rejected.containsKey(n)) {
            return Type.ERROR;
        }
        StructType type = registered.get(n);
        if (type == null) {
            // Struct declared inside a function: register it now.
            type = new StructType(n.name());
            if (!types.registerStruct(type)) {
                error(n, "'" + n.name() + "' ya está declarado en este ámbito");
                return Type.ERROR;
            }
            registerStructs(n.members());
        }
        declare(n.name(), Category.ESTRUCTURA, type, n);
        symbols.enter("estructura " + n.name());
        for (Decl member : n.members()) {
            if (member instanceof VarDecl field) {
                Type fieldType = declareVariable(field, Category.CAMPO);
                type.fields().putIfAbsent(field.name(), fieldType);
            } else {
                member.accept(this);
            }
        }
        symbols.exit();
        return type;
    }

    /** A body starts outside any loop or switch; the enclosing function's state comes back afterwards. */
    @Override
    public Type visitFuncDecl(FuncDecl n) {
        FuncDecl outerFunction = currentFunction;
        Type outerReturn = currentReturn;
        int outerLoops = loopDepth;
        int outerSwitches = switchDepth;
        currentFunction = n;
        currentReturn = returnTypes.getOrDefault(n, Type.VACIO);
        loopDepth = 0;
        switchDepth = 0;
        symbols.enter(n.name());
        for (Param p : n.params()) {
            p.accept(this);
        }
        statements(n.body());
        symbols.exit();
        if (currentReturn != Type.VACIO && !currentReturn.isError() && !alwaysReturns(n.body())) {
            error(n, "La función '" + n.name() + "' debe retornar un valor de tipo " + currentReturn.name()
                    + " en todos sus caminos");
        }
        currentFunction = outerFunction;
        currentReturn = outerReturn;
        loopDepth = outerLoops;
        switchDepth = outerSwitches;
        return Type.VACIO;
    }

    @Override
    public Type visitParam(Param n) {
        Type type = resolve(n.type(), 0);
        declare(n.name(), Category.PARAMETRO, type, n);
        return type;
    }

    @Override
    public Type visitVarDecl(VarDecl n) {
        return declareVariable(n, Category.VARIABLE);
    }

    private Type declareVariable(VarDecl n, Category category) {
        Type type;
        if (n.type() == null) {
            // Pig "esto x : expr": the type is inferred from the value. "esto x : Persona" names a type instead.
            if (n.init() instanceof Var v && symbols.lookup(v.name()).isEmpty() && types.lookup(v.name()).isPresent()) {
                type = types.lookup(v.name()).get();
            } else {
                type = withoutSizes(visit(n.init()));
            }
        } else {
            type = resolve(n.type(), n.sizes().size());
            if (type instanceof ArrayType array) {
                type = language == Language.ZETARIANO
                        ? ArraySizes.of(currentFunction).infer(n.name(), array, n.init())
                        : array.withSizes(n.sizes());
            }
            if (n.init() != null) {
                Type value = valueFor(type, n.init(), n.name(), n.sizes());
                checkAssignable(type, value, n.init(), n);
            }
        }
        declare(n.name(), category, type, n);
        return type;
    }

    @Override
    public Type visitTypeRef(TypeRef n) {
        return resolve(n, 0);
    }

    // ---------------------------------------------------------------- statements

    @Override
    public Type visitIfStmt(IfStmt n) {
        for (int i = 0; i < n.branches().size(); i++) {
            Branch b = n.branches().get(i);
            checkCondition(b.condition(), i == 0 ? "si" : "sino");
            block((i == 0 ? "si" : "sino") + "@" + b.line(), b.body());
        }
        if (n.elseBody() != null) {
            block("contrario@" + n.line(), n.elseBody());
        }
        return Type.VACIO;
    }

    @Override
    public Type visitBranch(Branch n) {
        checkCondition(n.condition(), "si");
        block("si@" + n.line(), n.body());
        return Type.VACIO;
    }

    @Override
    public Type visitSwitchStmt(SwitchStmt n) {
        Type subject = visit(n.subject());
        switchDepth++;
        for (Case c : n.cases()) {
            analyzeCase(c, subject);
        }
        if (n.defaultBody() != null) {
            block("siempre@" + n.line(), n.defaultBody());
        }
        switchDepth--;
        return Type.VACIO;
    }

    @Override
    public Type visitCase(Case n) {
        analyzeCase(n, Type.ERROR);
        return Type.VACIO;
    }

    /** The case value must be comparable (==) with the switch value. */
    private void analyzeCase(Case n, Type subject) {
        Type value = visit(n.value());
        if (!subject.isError() && !value.isError() && types.binary(Binary.Op.IGUAL, subject, value).isError()) {
            error(n.value(), "El valor del caso es " + value.name() + ", pero " + switchWord() + " evalúa "
                    + subject.name());
        }
        block("caso@" + n.line(), n.body());
    }

    @Override
    public Type visitForStmt(ForStmt n) {
        symbols.enter("para@" + n.line());
        if (n.init() != null) {
            n.init().accept(this);
        }
        checkCondition(n.condition(), "para");
        for (Expr update : n.updates()) {
            visit(update);
        }
        loopDepth++;
        statements(n.body());
        loopDepth--;
        symbols.exit();
        return Type.VACIO;
    }

    @Override
    public Type visitWhileStmt(WhileStmt n) {
        checkCondition(n.condition(), "mientras");
        loopDepth++;
        block("mientras@" + n.line(), n.body());
        loopDepth--;
        return Type.VACIO;
    }

    @Override
    public Type visitDoWhileStmt(DoWhileStmt n) {
        loopDepth++;
        block("hacer@" + n.line(), n.body());
        loopDepth--;
        checkCondition(n.condition(), "mientras");
        return Type.VACIO;
    }

    @Override
    public Type visitReturnStmt(ReturnStmt n) {
        if (currentFunction == null) {
            if (n.value() != null) {
                visit(n.value());
            }
            return Type.VACIO;
        }
        String name = currentFunction.name();
        if (n.value() == null) {
            if (currentReturn != Type.VACIO && !currentReturn.isError()) {
                error(n, "La función '" + name + "' debe retornar un valor de tipo " + currentReturn.name());
            }
            return Type.VACIO;
        }
        if (currentReturn == Type.VACIO) {
            visit(n.value());
            error(n.value(), "La función '" + name + "' es vacio y no puede retornar un valor");
            return Type.VACIO;
        }
        Type value = valueFor(currentReturn, n.value(), null, List.of());
        if (!accepts(currentReturn, value, n.value())) {
            error(n.value(), "Tipos incompatibles: '" + name + "' debe retornar " + currentReturn.name()
                    + ", pero retorna " + value.name());
        }
        return Type.VACIO;
    }

    @Override
    public Type visitBreakStmt(BreakStmt n) {
        if (loopDepth == 0 && switchDepth == 0) {
            String where = language == Language.PIG ? "de un ciclo" : "de un ciclo o de un " + switchWord();
            error(n, "'" + breakWord() + "' solo puede usarse dentro " + where);
        }
        return Type.VACIO;
    }

    @Override
    public Type visitContinueStmt(ContinueStmt n) {
        if (loopDepth == 0) {
            error(n, "'" + continueWord() + "' solo puede usarse dentro de un ciclo");
        }
        return Type.VACIO;
    }

    @Override
    public Type visitExprStmt(ExprStmt n) {
        visit(n.expr());
        return Type.VACIO;
    }

    // ---------------------------------------------------------------- expressions

    @Override
    public Type visitAssign(Assign n) {
        Type target = visit(n.target());
        if (n.op() == null) {
            Type value = valueFor(target, n.value(), ArraySizes.nameOf(n.target()), sizesOf(target));
            checkAssignable(target, value, n.value(), n);
            return target;
        }
        // Compound assignment (+=, -=, *=): the operation must be valid, then its result is assigned.
        Type value = visit(n.value());
        Type result = types.binary(n.op(), target, value);
        if (result.isError() && !target.isError() && !value.isError()) {
            error(n, "Operación inválida: " + target.name() + " " + n.op().symbol() + " " + value.name());
        }
        checkAssignable(target, result, n.value(), n);
        return target;
    }

    @Override
    public Type visitBinary(Binary n) {
        Type left = visit(n.left());
        Type right = visit(n.right());
        Type result = types.binary(n.op(), left, right);
        if (result.isError() && !left.isError() && !right.isError()) {
            error(n, "Operación inválida: " + left.name() + " " + n.op().symbol() + " " + right.name());
        }
        return result;
    }

    @Override
    public Type visitUnary(Unary n) {
        Type operand = visit(n.operand());
        Type result = types.unary(n.op(), operand);
        if (result.isError() && !operand.isError()) {
            error(n, "Operación inválida: " + n.op().label() + " (" + n.op().symbol() + ") de " + operand.name());
        }
        return result;
    }

    @Override
    public Type visitLiteral(Literal n) {
        return switch (n.kind()) {
            case ENTERO -> Type.ENTERO;
            case FLOTANTE -> Type.FLOTANTE;
            case CADENA -> Type.CADENA;
            case CARACTER -> Type.CARACTER;
            case BOOL -> Type.BOOL;
            case NULO -> Type.NULO;
        };
    }

    @Override
    public Type visitVar(Var n) {
        Optional<Symbol> symbol = symbols.lookup(n.name());
        if (symbol.isPresent()) {
            if (symbol.get().category() == Category.ATRIBUTO) {
                attributes.add(n);
            }
            return symbol.get().type();
        }
        if (currentClass != null) {
            // An attribute inherited from a superclass.
            Type inherited = currentClass.lookupAttribute(n.name());
            if (inherited != null) {
                attributes.add(n);
                return inherited;
            }
        }
        error(n, "'" + n.name() + "' no está declarado");
        return Type.ERROR;
    }

    @Override
    public Type visitFieldAccess(FieldAccess n) {
        Type target = visit(n.target());
        if (target.isError()) {
            return Type.ERROR;
        }
        if (target instanceof ClassType c) {
            Type attribute = c.lookupAttribute(n.field());
            if (attribute == null) {
                error(n, "El atributo '" + n.field() + "' no está declarado en la clase " + c.name());
                return Type.ERROR;
            }
            return programSizes.recheck(n.field(), attribute);
        }
        if (!(target instanceof StructType struct)) {
            error(n, "Operación inválida: " + target.name() + " no es una estructura y no tiene el campo '"
                    + n.field() + "'");
            return Type.ERROR;
        }
        Type field = struct.fields().get(n.field());
        if (field == null) {
            error(n, "El campo '" + n.field() + "' no está declarado en la estructura " + struct.name());
            return Type.ERROR;
        }
        return field;
    }

    @Override
    public Type visitIndex(Index n) {
        Type target = visit(n.target());
        Type index = visit(n.index());
        if (!index.isError() && index != Type.ENTERO) {
            error(n.index(), "Operación inválida: el índice debe ser entero, pero es " + index.name());
        }
        if (target.isError()) {
            return Type.ERROR;
        }
        if (!(target instanceof ArrayType array)) {
            error(n, "Operación inválida: " + target.name() + " no es un arreglo");
            return Type.ERROR;
        }
        checkBounds(array, n);
        return array.element();
    }

    /** Only a constant index against a known size; anything else is left to execution. */
    private void checkBounds(ArrayType array, Index n) {
        int size = array.sizes().get(0);
        BigInteger index = ArraySizes.constant(n.index());
        String name = ArraySizes.nameOf(n.target());
        if (size == ArrayType.UNKNOWN_SIZE || index == null || name == null) {
            return;
        }
        if (index.signum() < 0 || index.compareTo(BigInteger.valueOf(size)) >= 0) {
            error(n.index(), "Índice fuera de rango: '" + name + "' tiene tamaño " + size
                    + ", pero se accede a la posición " + index);
        }
    }

    @Override
    public Type visitCall(Call n) {
        List<Type> argTypes = visitAll(n.args());
        if (n.name().equals("super") || n.name().equals("this")) {
            // Constructor call super(...) or this(...).
            boolean isSuper = n.name().equals("super");
            if (currentClass == null || (isSuper && currentClass.superclass() == null)) {
                error(n, "'" + n.name() + "' no está declarado");
                return Type.ERROR;
            }
            checkConstructor(isSuper ? currentClass.superclass() : currentClass, n.args(), argTypes, n);
            return Type.VACIO;
        }
        Optional<Symbol> symbol = symbols.lookup(n.name());
        if (symbol.isPresent() && symbol.get().category() == Category.FUNCION) {
            Signature signature = functions.get(n.name());
            if (signature != null) {
                chooseSignature(n, signature, n.args());
                checkArguments(n.name(), signature, n.args(), argTypes, n);
            }
            return symbol.get().type();
        }
        if (currentClass != null) {
            // A method of the current class (or of a superclass) called without "this.".
            Type returns = callMethod(currentClass, n.name(), n.args(), argTypes, n, true);
            if (returns != null) {
                return returns;
            }
        }
        error(n, "La función '" + n.name() + "' no está declarada");
        return Type.ERROR;
    }

    @Override
    public Type visitPrint(Print n) {
        visitAll(n.args());
        return Type.VACIO;
    }

    /**
     * Y {@code leer()} takes no arguments. Pig {@code target <<} reads into its only argument, which must be a
     * primitive. Used as a value, a read is a cadena; {@link #valueFor} lets a bare read fill any primitive.
     */
    @Override
    public Type visitRead(Read n) {
        if (language == Language.Y) {
            if (!n.args().isEmpty()) {
                error(n.args().get(0), "leer() no recibe argumentos");
            }
            return Type.CADENA;
        }
        for (Expr arg : n.args()) {
            Type target = visit(arg);
            if (!target.isError() && !isPrimitive(target)) {
                error(arg, "No se puede leer un valor de tipo " + target.name());
            }
        }
        return Type.CADENA;
    }

    @Override
    public Type visitListLiteral(ListLiteral n) {
        Type first = Type.ERROR;
        for (int i = 0; i < n.elements().size(); i++) {
            Type t = visit(n.elements().get(i));
            if (i == 0) {
                first = t;
            }
        }
        if (first.isError()) {
            return Type.ERROR;
        }
        if (first instanceof ArrayType inner) {
            return new ArrayType(inner.base(), inner.dimensions() + 1);
        }
        return new ArrayType(first, 1);
    }

    // ---------------------------------------------------------------- Zetariano and Pig Latin expressions

    @Override
    public Type visitConditional(Conditional n) {
        checkCondition(n.condition(), "?:");
        Type a = visit(n.then());
        Type b = visit(n.otherwise());
        if (a.isError() || b.isError()) {
            return Type.ERROR;
        }
        if (a.isNumeric() && b.isNumeric()) {
            return a == Type.ENTERO && b == Type.ENTERO ? Type.ENTERO : Type.FLOTANTE;
        }
        if (types.isAssignable(a, b)) {
            return withoutSizes(a);
        }
        if (types.isAssignable(b, a)) {
            return withoutSizes(b);
        }
        error(n, "Operación inválida: ?: con " + a.name() + " y " + b.name());
        return Type.ERROR;
    }

    @Override
    public Type visitCast(Cast n) {
        Type target = resolve(n.type(), 0);
        Type value = visit(n.expr());
        Type result = types.cast(target, value);
        if (result.isError() && !target.isError() && !value.isError()) {
            error(n, "Operación inválida: no se puede convertir " + value.name() + " a " + target.name());
        }
        return result;
    }

    @Override
    public Type visitThis(This n) {
        if (currentClass == null) {
            error(n, "'this' no está declarado");
            return Type.ERROR;
        }
        return currentClass;
    }

    @Override
    public Type visitSuper(Super n) {
        if (currentClass == null || currentClass.superclass() == null) {
            error(n, "'super' no está declarado");
            return Type.ERROR;
        }
        return currentClass.superclass();
    }

    @Override
    public Type visitNew(New n) {
        List<Type> argTypes = visitAll(n.args());
        Optional<Type> type = types.lookup(n.className());
        if (type.isEmpty()) {
            error(n, "La clase '" + n.className() + "' no está declarada");
            return Type.ERROR;
        }
        if (!(type.get() instanceof ClassType created)) {
            error(n, "Operación inválida: " + n.className() + " no es una clase");
            return Type.ERROR;
        }
        checkConstructor(created, n.args(), argTypes, n);
        return created;
    }

    @Override
    public Type visitNewArray(NewArray n) {
        Type element = resolve(n.element(), 0);
        for (Expr size : n.sizes()) {
            Type t = visit(size);
            if (!t.isError() && t != Type.ENTERO) {
                error(size, "Operación inválida: el tamaño del arreglo debe ser entero, pero es " + t.name());
            }
        }
        return element.isError() ? Type.ERROR : new ArrayType(element, n.sizes().size());
    }

    @Override
    public Type visitMethodCall(MethodCall n) {
        Type target = visit(n.target());
        List<Type> argTypes = visitAll(n.args());
        if (target.isError()) {
            return Type.ERROR;
        }
        if (!(target instanceof ClassType c)) {
            error(n, "Operación inválida: " + target.name() + " no es una clase y no tiene el método '"
                    + n.name() + "'");
            return Type.ERROR;
        }
        Type returns = callMethod(c, n.name(), n.args(), argTypes, n, false);
        if (returns == null) {
            error(n, "El método '" + n.name() + "' no está declarado en la clase " + c.name());
            return Type.ERROR;
        }
        return returns;
    }
}
