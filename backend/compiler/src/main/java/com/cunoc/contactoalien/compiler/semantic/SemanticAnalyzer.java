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
import com.cunoc.contactoalien.compiler.types.Attribute;
import com.cunoc.contactoalien.compiler.types.Method;
import com.cunoc.contactoalien.compiler.types.Signature;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Type.StructType;
import com.cunoc.contactoalien.compiler.types.TypeTable;
import com.cunoc.contactoalien.compiler.types.Visibility;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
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
    private final String packageName;
    private final TypeTable types = new TypeTable();
    private final SymbolTable symbols = new SymbolTable();
    private final List<CompilerError> errors = new ArrayList<>();
    /** Structs registered in the first pass, to fill their fields when visited. */
    private final Map<StructDecl, StructType> registered = new IdentityHashMap<>();
    /** Structs rejected as duplicates in the first pass; they are skipped afterwards. */
    private final Map<StructDecl, Boolean> rejected = new IdentityHashMap<>();
    /** Classes registered in the first pass. */
    private final Map<ClassDecl, ClassType> classes = new LinkedHashMap<>();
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
    private ArraySizes programSizes;
    /** Type of every expression visited; a { ... } initializer has the type of the target it fills. */
    private final Map<Expr, Type> expressionTypes = new IdentityHashMap<>();
    /** Method or constructor chosen for each call. */
    private final Map<Node, Method> methods = new IdentityHashMap<>();
    /** Method or constructor of each declaration. */
    private final Map<FuncDecl, Method> declaredMethods = new IdentityHashMap<>();
    /** The super(...) or this(...) that starts each constructor: anywhere else they are not valid. */
    private final Set<Call> constructorCalls = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Overloads overloads = new Overloads(this::accepts);
    /** Type of each variable declared with a statement, with the sizes of an array. */
    private final Map<VarDecl, Type> declaredTypes = new IdentityHashMap<>();
    /** Variables that name an attribute of the current class, without "this.". */
    private final Set<Var> attributes = Collections.newSetFromMap(new IdentityHashMap<>());

    public SemanticAnalyzer(Language language) {
        this(language, "");
    }

    /** @param packageName package of the classes of the file, which is its folder */
    public SemanticAnalyzer(Language language, String packageName) {
        this.language = language;
        this.packageName = packageName;
    }

    /** Every pass over a program that needs no other file. */
    public void analyze(Program program) {
        registerTypes(program);
        linkSuperclasses();
        reportCycles().forEach(SemanticAnalyzer::cutCycle);
        declareMembers(program);
        analyzeBodies(program);
    }

    // ---------------------------------------------------------------- passes; the files of a program go through each
    // one together, so that a class can use the members of any other

    /** Pass 1: the names of the structs and classes of the file. */
    public void registerTypes(Program program) {
        registerStructs(program.declarations());
    }

    /** Pass 2: the superclass of each class, once the imported names are known. */
    public void linkSuperclasses() {
        classes.forEach((declaration, type) -> linkSuperclass(declaration, type));
    }

    /** Pass 3: reports the classes of the file that inherit from themselves and returns them. */
    public List<ClassType> reportCycles() {
        List<ClassType> found = new ArrayList<>();
        classes.forEach((declaration, type) -> {
            String cycle = ClassHierarchy.cycleOf(type);
            if (cycle != null) {
                error(declaration, "Herencia circular: " + cycle);
                found.add(type);
            }
        });
        return found;
    }

    /** Leaves a class of a cycle with an unknown superclass, so that walking up from it always ends. */
    public static void cutCycle(ClassType type) {
        type.setSuperclass(ClassType.external("", type.superclass().name()));
    }

    /** Pass 4: struct fields, class members and function signatures. */
    public void declareMembers(Program program) {
        declareGlobals(program.declarations());
    }

    /** Pass 5: bodies of functions and methods, global variables and the main program. */
    public void analyzeBodies(Program program) {
        program.accept(this);
    }

    /**
     * Makes the structs and functions of an imported .y visible. Errors inside that file are not reported here.
     *
     * @return the names that another file had already declared
     */
    public List<String> importDeclarations(Program imported) {
        List<String> repeated = imported.declarations().stream()
                .map(d -> d instanceof FuncDecl f ? f.name() : d instanceof StructDecl s ? s.name() : "")
                .filter(name -> symbols.lookup(name).isPresent()).distinct().toList();
        int before = errors.size();
        registerStructs(imported.declarations());
        declareGlobals(imported.declarations());
        errors.subList(before, errors.size()).clear();
        return repeated;
    }

    /** Makes a class of another file visible by its name; false if the name is taken. */
    public boolean importClass(String name, ClassType type) {
        return types.registerClass(name, type);
    }

    /** The class that the file declares, or null. */
    public ClassType declaredClass() {
        return classes.values().stream().findFirst().orElse(null);
    }

    /** Uses the assignments of the whole program to know which attributes may hold an array of another size. */
    public void shareSizes(ArraySizes sizes) {
        programSizes = sizes;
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

    /** Type of a declared variable; the sizes of an array are in it when they are constant. */
    public Type typeOf(VarDecl declaration) {
        return declaredTypes.get(declaration);
    }

    /** Method or constructor chosen for a call or a {@code new}, or null for a function or an unknown class. */
    public Method methodOf(Expr call) {
        return methods.get(call);
    }

    /** Method or constructor that a declaration adds to its class. */
    public Method methodOf(FuncDecl declaration) {
        return declaredMethods.get(declaration);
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
        FlowAnalysis flow = new FlowAnalysis(loopDepth > 0 || switchDepth > 0, loopDepth > 0);
        Stmt cut = null;
        boolean reported = false;
        for (Stmt s : body) {
            if (cut != null && !reported) {
                error(s, "Código inalcanzable: esta sentencia está después de un '" + cutWord(flow.cutIn(cut)) + "'");
                reported = true;
            }
            s.accept(this);
            if (cut == null && !flow.completesNormally(s)) {
                cut = s;
            }
        }
    }

    private String cutWord(Stmt s) {
        return s instanceof BreakStmt ? breakWord() : s instanceof ContinueStmt ? continueWord() : returnWord();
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
                ClassType type = ClassType.declared(packageName, c.name());
                if (types.registerClass(c.name(), type)) {
                    classes.put(c, type);
                } else {
                    error(c, "'" + c.name() + "' ya está declarado en este ámbito");
                }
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

    /** Keeps the method of a call, after checking that it can be used here. */
    private void chooseMethod(Node call, Method method, List<Expr> args) {
        if (!AccessRules.allows(method.owner(), method.visibility(), currentClass)) {
            String member = method.isConstructor() ? "El constructor '" : "El método '";
            error(call, AccessRules.message(member + method.describe() + "'", method.owner(), method.visibility(),
                    currentClass));
        }
        methods.put(call, method);
        typeLists(method.signature(), args);
    }

    /** A { ... } argument takes the type of a struct parameter. */
    private void typeLists(Signature signature, List<Expr> args) {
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

    /**
     * Type of a call to method {@code name} of {@code type}, or null if the class has no method with that name.
     * With {@code detailed}, a method with a single signature reports the number and types of its arguments like a
     * function; otherwise a call that fits no overload reports the argument types it received.
     */
    private Type callMethod(ClassType type, String name, List<Expr> args, List<Type> argTypes, Node at,
            boolean detailed) {
        List<Method> all = Overloads.of(type, name);
        boolean complete = !type.hasUnknownMembers();
        if (all.isEmpty()) {
            return complete ? null : Type.ERROR;
        }
        if (detailed && complete && all.size() == 1) {
            Method only = all.get(0);
            chooseMethod(at, only, args);
            checkArguments(name, only.signature(), args, argTypes, at);
            return only.signature().returns();
        }
        Method match = chooseAccessible(all, args, argTypes);
        if (match != null) {
            chooseMethod(at, match, args);
            return match.signature().returns();
        }
        if (complete && argTypes.stream().noneMatch(Type::isError)) {
            error(at, "No hay un método '" + name + "' en la clase " + type.name() + " que reciba "
                    + Signature.describe(argTypes));
        }
        return Type.ERROR;
    }

    /** One that cannot be used here is chosen only when no other fits, so that its access is what gets reported. */
    private Method chooseAccessible(List<Method> all, List<Expr> args, List<Type> argTypes) {
        List<Method> accessible = all.stream()
                .filter(m -> AccessRules.allows(m.owner(), m.visibility(), currentClass)).toList();
        Method match = overloads.choose(accessible, args, argTypes);
        return match != null ? match : overloads.choose(all, args, argTypes);
    }

    /** A class that declares no constructor only accepts a call without arguments. */
    private void checkConstructor(ClassType type, List<Expr> args, List<Type> argTypes, Node at) {
        if (type.external() || (type.constructors().isEmpty() && args.isEmpty())) {
            return;
        }
        Method match = chooseAccessible(type.constructors(), args, argTypes);
        if (match != null) {
            chooseMethod(at, match, args);
        } else if (argTypes.stream().noneMatch(Type::isError)) {
            error(at, "No hay un constructor de " + type.name() + " que reciba " + Signature.describe(argTypes));
        }
    }

    // ---------------------------------------------------------------- program and declarations

    @Override
    public Type visitProgram(Program n) {
        if (programSizes == null) {
            programSizes = ArraySizes.of(List.of(n));
        }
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

    private void declareGlobals(List<Decl> declarations) {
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

    private void linkSuperclass(ClassDecl n, ClassType type) {
        declare(n.name(), Category.CLASE, type, n);
        if (n.superName() == null) {
            return;
        }
        Optional<Type> parent = types.lookup(n.superName());
        if (parent.isPresent() && parent.get() instanceof ClassType superclass) {
            type.setSuperclass(superclass);
        } else {
            error(n, "La clase '" + n.superName() + "' no está declarada");
            type.setSuperclass(ClassType.external("", n.superName()));
        }
    }

    /** Resolves the attribute types and the method and constructor signatures (no bodies yet). */
    private void declareClassMembers(ClassDecl n, ClassType type) {
        ArraySizes sizes = ArraySizes.of(List.of(n));
        for (Member m : n.members()) {
            Visibility visibility = Visibility.of(m.visibility());
            if (m.decl() instanceof VarDecl field) {
                Type fieldType = sizes.infer(field.name(), resolve(field.type(), 0), field.init());
                memberTypes.put(m, fieldType);
                type.addAttribute(field.name(), fieldType, visibility);
                if (field.init() != null) {
                    type.setInitializesAttributes();
                }
            } else if (m.decl() instanceof FuncDecl method && m.kind() == Member.Kind.CONSTRUCTOR) {
                memberTypes.put(m, type);
                returnTypes.put(method, Type.VACIO);
                declaredMethods.put(method,
                        type.addConstructor(new Signature(paramTypes(method), Type.VACIO), visibility));
            } else if (m.decl() instanceof FuncDecl method) {
                Type returns = method.returnType() == null ? Type.VACIO : resolve(method.returnType(), 0);
                memberTypes.put(m, returns);
                returnTypes.put(method, returns);
                declaredMethods.put(method,
                        type.addMethod(method.name(), new Signature(paramTypes(method), returns), visibility));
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
            if (m.decl() instanceof VarDecl field && field.init() != null) {
                initializeAttribute(field, memberTypes.get(m));
            }
        }
        checkConstructors(n, type);
        for (Member m : n.members()) {
            if (m.decl() instanceof FuncDecl f) {
                if (m.kind() == Member.Kind.METODO) {
                    OverrideRules.check(declaredMethods.get(f), m.override()).forEach(problem -> error(m, problem));
                }
                f.accept(this);
            }
        }
        symbols.exit();
        currentClass = null;
        return type;
    }

    private void initializeAttribute(VarDecl field, Type type) {
        Type value = valueFor(type, field.init(), field.name(), List.of());
        checkAssignable(type, value, field.init(), field);
    }

    /** Each constructor, and the default one of a class that declares none, starts by calling another one. */
    private void checkConstructors(ClassDecl n, ClassType type) {
        String problem = ConstructorRules.checkImplicitSuper(type);
        if (type.constructors().isEmpty() && problem != null) {
            error(n, problem);
        }
        for (Member m : n.members()) {
            if (m.kind() != Member.Kind.CONSTRUCTOR || !(m.decl() instanceof FuncDecl constructor)) {
                continue;
            }
            if (!constructor.name().equals(n.name())) {
                error(m, "El constructor '" + constructor.name() + "' debe llamarse como la clase, '" + n.name() + "'");
            }
            Call explicit = ConstructorRules.explicitCall(constructor);
            if (explicit != null) {
                constructorCalls.add(explicit);
            } else if (problem != null) {
                error(m, problem);
            }
        }
    }

    @Override
    public Type visitMember(Member n) {
        return Type.VACIO;
    }

    @Override
    public Type visitPackageDecl(PackageDecl n) {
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
        if (currentReturn != Type.VACIO && !currentReturn.isError() && !FlowAnalysis.alwaysReturns(n.body())) {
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

    /** Sizes written in a declaration. Each wrong one is reported once and left as unknown. */
    private List<Integer> sizesOf(VarDecl n, boolean inStruct) {
        List<Integer> sizes = new ArrayList<>();
        for (Expr size : n.sizes()) {
            BigInteger value = ConstantExpressions.valueOf(size);
            boolean known = value != null && ConstantExpressions.inRange(value) && value.signum() >= 0;
            if (known) {
                visit(size);
            } else if (value != null && !ConstantExpressions.inRange(value)) {
                error(size, "El tamaño del arreglo '" + n.name() + "' está fuera de rango: " + value);
            } else if (value != null) {
                error(size, "El tamaño del arreglo '" + n.name() + "' no puede ser negativo: " + value);
            } else if (inStruct) {
                error(size, "El tamaño del arreglo '" + n.name()
                        + "' debe ser una expresión entera constante, porque está dentro de una estructura");
            } else {
                checkSize(size);
            }
            sizes.add(known ? value.intValue() : ArrayType.UNKNOWN_SIZE);
        }
        return sizes;
    }

    private void checkSize(Expr size) {
        Type type = visit(size);
        if (!types.isAssignable(Type.ENTERO, type)) {
            error(size, "Operación inválida: el tamaño del arreglo debe ser entero, pero es " + type.name());
        }
    }

    private Type declareVariable(VarDecl n, Category category) {
        Type type;
        List<Integer> sizes = List.of();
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
                sizes = sizesOf(n, category == Category.CAMPO);
                type = language == Language.ZETARIANO
                        ? ArraySizes.of(currentFunction == null ? List.of() : List.of(currentFunction))
                                .infer(n.name(), array, n.init())
                        : array.withSizes(sizes);
            }
            if (n.init() != null) {
                Type value = valueFor(type, n.init(), n.name(), sizes);
                checkAssignable(type, value, n.init(), n);
            }
        }
        declare(n.name(), category, type, n);
        declaredTypes.put(n, type);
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
        if (n.op() == Unary.Op.NEGATIVO && n.operand() instanceof Literal literal
                && literal.kind() == Literal.Kind.ENTERO) {
            // The sign counts for the range: -2147483648 is valid.
            checkRange(ConstantExpressions.valueOf(n), n);
            expressionTypes.put(literal, Type.ENTERO);
            return Type.ENTERO;
        }
        Type operand = visit(n.operand());
        Type result = types.unary(n.op(), operand);
        if (result.isError() && !operand.isError()) {
            error(n, "Operación inválida: " + n.op().label() + " (" + n.op().symbol() + ") de " + operand.name());
        }
        return result;
    }

    private void checkRange(BigInteger value, Node at) {
        if (!ConstantExpressions.inRange(value)) {
            error(at, "El número entero " + value + " está fuera de rango: debe estar entre " + Integer.MIN_VALUE
                    + " y " + Integer.MAX_VALUE);
        }
    }

    @Override
    public Type visitLiteral(Literal n) {
        if (n.kind() == Literal.Kind.ENTERO) {
            checkRange(ConstantExpressions.valueOf(n), n);
        }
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
            return symbol.get().category() == Category.ATRIBUTO
                    ? programSizes.recheck(n.name(), symbol.get().type()) : symbol.get().type();
        }
        if (currentClass != null) {
            // An attribute inherited from a superclass.
            Attribute inherited = currentClass.findAttribute(n.name());
            if (inherited != null) {
                attributes.add(n);
                checkAccess(inherited, n);
                return programSizes.recheck(n.name(), inherited.type());
            }
            if (currentClass.hasUnknownMembers()) {
                return Type.ERROR;
            }
        }
        error(n, "'" + n.name() + "' no está declarado");
        return Type.ERROR;
    }

    private void checkAccess(Attribute attribute, Node at) {
        if (!AccessRules.allows(attribute.owner(), attribute.visibility(), currentClass)) {
            error(at, AccessRules.message("El atributo '" + attribute.name() + "'", attribute.owner(),
                    attribute.visibility(), currentClass));
        }
    }

    @Override
    public Type visitFieldAccess(FieldAccess n) {
        Type target = visit(n.target());
        if (target.isError()) {
            return Type.ERROR;
        }
        if (target instanceof ClassType c) {
            Attribute attribute = c.findAttribute(n.field());
            if (attribute == null) {
                if (!c.hasUnknownMembers()) {
                    error(n, "El atributo '" + n.field() + "' no está declarado en la clase " + c.name());
                }
                return Type.ERROR;
            }
            checkAccess(attribute, n);
            return programSizes.recheck(n.field(), attribute.type());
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
        if (!types.isAssignable(Type.ENTERO, index)) {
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
        BigInteger index = ConstantExpressions.valueOf(n.index());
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
        if (ConstructorRules.isConstructorCall(n)) {
            return callConstructor(n, argTypes);
        }
        Optional<Symbol> symbol = symbols.lookup(n.name());
        if (symbol.isPresent() && symbol.get().category() == Category.FUNCION) {
            Signature signature = functions.get(n.name());
            if (signature != null) {
                typeLists(signature, n.args());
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

    /** {@code super(...)} or {@code this(...)}. */
    private Type callConstructor(Call n, List<Type> argTypes) {
        boolean isSuper = n.name().equals("super");
        if (currentClass == null || (isSuper && currentClass.superclass() == null)) {
            error(n, "'" + n.name() + "' no está declarado");
            return Type.ERROR;
        }
        if (!constructorCalls.contains(n)) {
            error(n, "'" + n.name() + "(...)' solo puede ser la primera sentencia de un constructor");
        }
        checkConstructor(isSuper ? currentClass.superclass() : currentClass, n.args(), argTypes, n);
        return Type.VACIO;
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
            checkSize(size);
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
