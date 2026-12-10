package com.cunoc.contactoalien.compiler.semantic;

import com.cunoc.contactoalien.compiler.ast.AstVisitor;
import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.*;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.common.Phase;
import com.cunoc.contactoalien.compiler.symbols.Symbol;
import com.cunoc.contactoalien.compiler.symbols.Symbol.Category;
import com.cunoc.contactoalien.compiler.symbols.SymbolTable;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.Type.ClassType;
import com.cunoc.contactoalien.compiler.types.Type.StructType;
import com.cunoc.contactoalien.compiler.types.TypeTable;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Semantic analysis for Y, Zetariano and Pig Latin in two passes: first registers structs, classes (with their
 * attributes and method signatures) and function signatures; then walks the bodies filling the symbol table.
 * Every visit returns the node's type (statements return {@link Type#VACIO}).
 *
 * <p>Errors detected: undeclared names, duplicate declarations in a scope, incompatible types in a declaration or
 * assignment, invalid operations (per {@link TypeTable}) and non-bool conditions.
 */
public class SemanticAnalyzer implements AstVisitor<Type> {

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
    /** Class whose body is being analyzed (Zetariano), or null. */
    private ClassType currentClass;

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

    // ---------------------------------------------------------------- helpers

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
        int dims = ref.dimensions() + extraDimensions;
        return dims == 0 ? base.get() : new ArrayType(base.get(), dims);
    }

    private void checkAssignable(Type target, Type value, Expr valueNode, Node at) {
        // A list literal { ... } initializes a struct; its fields are not checked yet.
        if (target instanceof StructType && valueNode instanceof ListLiteral) {
            return;
        }
        if (!types.isAssignable(target, value)) {
            error(at, "Tipos incompatibles: no se puede asignar " + value.name() + " a " + target.name());
        }
    }

    private void checkCondition(Expr condition, String statement) {
        if (condition == null) {
            return;
        }
        Type type = condition.accept(this);
        if (!type.isError() && type != Type.BOOL) {
            error(condition, "La condición de " + statement + " debe ser bool, pero es " + type.name());
        }
    }

    private void block(String scopeName, List<Stmt> body) {
        symbols.enter(scopeName);
        for (Stmt s : body) {
            s.accept(this);
        }
        symbols.exit();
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

    // ---------------------------------------------------------------- program and declarations

    @Override
    public Type visitProgram(Program n) {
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
            }
        }
    }

    /** Resolves the superclass and the types of attributes and method returns (no bodies yet). */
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
        for (Member m : n.members()) {
            if (m.decl() instanceof VarDecl field) {
                Type fieldType = resolve(field.type(), 0);
                memberTypes.put(m, fieldType);
                type.attributes().putIfAbsent(field.name(), fieldType);
            } else if (m.decl() instanceof FuncDecl method) {
                Type returns = m.kind() == Member.Kind.CONSTRUCTOR ? type
                        : method.returnType() == null ? Type.VACIO : resolve(method.returnType(), 0);
                memberTypes.put(m, returns);
                if (m.kind() == Member.Kind.METODO) {
                    type.methods().putIfAbsent(method.name(), returns);
                }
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

    @Override
    public Type visitFuncDecl(FuncDecl n) {
        symbols.enter(n.name());
        for (Param p : n.params()) {
            p.accept(this);
        }
        for (Stmt s : n.body()) {
            s.accept(this);
        }
        symbols.exit();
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
                type = n.init().accept(this);
            }
        } else {
            type = resolve(n.type(), n.sizes().size());
            if (n.init() != null) {
                Type value = n.init().accept(this);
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
        n.subject().accept(this);
        for (Case c : n.cases()) {
            c.accept(this);
        }
        if (n.defaultBody() != null) {
            block("siempre@" + n.line(), n.defaultBody());
        }
        return Type.VACIO;
    }

    @Override
    public Type visitCase(Case n) {
        n.value().accept(this);
        block("caso@" + n.line(), n.body());
        return Type.VACIO;
    }

    @Override
    public Type visitForStmt(ForStmt n) {
        symbols.enter("para@" + n.line());
        if (n.init() != null) {
            n.init().accept(this);
        }
        checkCondition(n.condition(), "para");
        for (Expr update : n.updates()) {
            update.accept(this);
        }
        for (Stmt s : n.body()) {
            s.accept(this);
        }
        symbols.exit();
        return Type.VACIO;
    }

    @Override
    public Type visitWhileStmt(WhileStmt n) {
        checkCondition(n.condition(), "mientras");
        block("mientras@" + n.line(), n.body());
        return Type.VACIO;
    }

    @Override
    public Type visitDoWhileStmt(DoWhileStmt n) {
        block("hacer@" + n.line(), n.body());
        checkCondition(n.condition(), "mientras");
        return Type.VACIO;
    }

    @Override
    public Type visitReturnStmt(ReturnStmt n) {
        if (n.value() != null) {
            n.value().accept(this);
        }
        return Type.VACIO;
    }

    @Override
    public Type visitBreakStmt(BreakStmt n) {
        return Type.VACIO;
    }

    @Override
    public Type visitContinueStmt(ContinueStmt n) {
        return Type.VACIO;
    }

    @Override
    public Type visitExprStmt(ExprStmt n) {
        n.expr().accept(this);
        return Type.VACIO;
    }

    // ---------------------------------------------------------------- expressions

    @Override
    public Type visitAssign(Assign n) {
        Type target = n.target().accept(this);
        Type value = n.value().accept(this);
        if (n.op() != null) {
            // Compound assignment (+=, -=, *=): the operation must be valid, then its result is assigned.
            Type result = types.binary(n.op(), target, value);
            if (result.isError() && !target.isError() && !value.isError()) {
                error(n, "Operación inválida: " + target.name() + " " + n.op().symbol() + " " + value.name());
            }
            value = result;
        }
        checkAssignable(target, value, n.value(), n);
        return target;
    }

    @Override
    public Type visitBinary(Binary n) {
        Type left = n.left().accept(this);
        Type right = n.right().accept(this);
        Type result = types.binary(n.op(), left, right);
        if (result.isError() && !left.isError() && !right.isError()) {
            error(n, "Operación inválida: " + left.name() + " " + n.op().symbol() + " " + right.name());
        }
        return result;
    }

    @Override
    public Type visitUnary(Unary n) {
        Type operand = n.operand().accept(this);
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
            return symbol.get().type();
        }
        if (currentClass != null) {
            // An attribute inherited from a superclass.
            Type inherited = currentClass.lookupAttribute(n.name());
            if (inherited != null) {
                return inherited;
            }
        }
        error(n, "'" + n.name() + "' no está declarado");
        return Type.ERROR;
    }

    @Override
    public Type visitFieldAccess(FieldAccess n) {
        Type target = n.target().accept(this);
        if (target.isError()) {
            return Type.ERROR;
        }
        if (target instanceof ClassType c) {
            Type attribute = c.lookupAttribute(n.field());
            if (attribute == null) {
                error(n, "El atributo '" + n.field() + "' no está declarado en la clase " + c.name());
                return Type.ERROR;
            }
            return attribute;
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
        Type target = n.target().accept(this);
        Type index = n.index().accept(this);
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
        return array.element();
    }

    @Override
    public Type visitCall(Call n) {
        for (Expr arg : n.args()) {
            arg.accept(this);
        }
        if (n.name().equals("super") || n.name().equals("this")) {
            // Constructor call super(...) or this(...).
            if (currentClass == null || (n.name().equals("super") && currentClass.superclass() == null)) {
                error(n, "'" + n.name() + "' no está declarado");
                return Type.ERROR;
            }
            return Type.VACIO;
        }
        Optional<Symbol> symbol = symbols.lookup(n.name());
        if (symbol.isPresent() && symbol.get().category() == Category.FUNCION) {
            return symbol.get().type();
        }
        if (currentClass != null) {
            // A method of the current class (or of a superclass) called without "this.".
            Type returns = currentClass.lookupMethod(n.name());
            if (returns != null) {
                return returns;
            }
        }
        error(n, "La función '" + n.name() + "' no está declarada");
        return Type.ERROR;
    }

    @Override
    public Type visitPrint(Print n) {
        for (Expr arg : n.args()) {
            arg.accept(this);
        }
        return Type.VACIO;
    }

    @Override
    public Type visitRead(Read n) {
        for (Expr arg : n.args()) {
            arg.accept(this);
        }
        return Type.CADENA;
    }

    @Override
    public Type visitListLiteral(ListLiteral n) {
        Type first = Type.ERROR;
        for (int i = 0; i < n.elements().size(); i++) {
            Type t = n.elements().get(i).accept(this);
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
        Type a = n.then().accept(this);
        Type b = n.otherwise().accept(this);
        if (a.isError() || b.isError()) {
            return Type.ERROR;
        }
        if (a.isNumeric() && b.isNumeric()) {
            return a == Type.ENTERO && b == Type.ENTERO ? Type.ENTERO : Type.FLOTANTE;
        }
        if (types.isAssignable(a, b)) {
            return a;
        }
        if (types.isAssignable(b, a)) {
            return b;
        }
        error(n, "Operación inválida: ?: con " + a.name() + " y " + b.name());
        return Type.ERROR;
    }

    @Override
    public Type visitCast(Cast n) {
        Type target = resolve(n.type(), 0);
        Type value = n.expr().accept(this);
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
        for (Expr arg : n.args()) {
            arg.accept(this);
        }
        Optional<Type> type = types.lookup(n.className());
        if (type.isEmpty()) {
            error(n, "La clase '" + n.className() + "' no está declarada");
            return Type.ERROR;
        }
        if (!(type.get() instanceof ClassType)) {
            error(n, "Operación inválida: " + n.className() + " no es una clase");
            return Type.ERROR;
        }
        return type.get();
    }

    @Override
    public Type visitNewArray(NewArray n) {
        Type element = resolve(n.element(), 0);
        for (Expr size : n.sizes()) {
            Type t = size.accept(this);
            if (!t.isError() && t != Type.ENTERO) {
                error(size, "Operación inválida: el tamaño del arreglo debe ser entero, pero es " + t.name());
            }
        }
        return element.isError() ? Type.ERROR : new ArrayType(element, n.sizes().size());
    }

    @Override
    public Type visitMethodCall(MethodCall n) {
        Type target = n.target().accept(this);
        for (Expr arg : n.args()) {
            arg.accept(this);
        }
        if (target.isError()) {
            return Type.ERROR;
        }
        if (!(target instanceof ClassType c)) {
            error(n, "Operación inválida: " + target.name() + " no es una clase y no tiene el método '"
                    + n.name() + "'");
            return Type.ERROR;
        }
        Type returns = c.lookupMethod(n.name());
        if (returns == null) {
            error(n, "El método '" + n.name() + "' no está declarado en la clase " + c.name());
            return Type.ERROR;
        }
        return returns;
    }
}
