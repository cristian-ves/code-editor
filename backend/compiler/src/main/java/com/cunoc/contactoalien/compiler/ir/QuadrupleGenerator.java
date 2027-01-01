package com.cunoc.contactoalien.compiler.ir;

import com.cunoc.contactoalien.compiler.ast.AstVisitor;
import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.*;
import com.cunoc.contactoalien.compiler.semantic.ConstructorRules;
import com.cunoc.contactoalien.compiler.semantic.SemanticAnalyzer;
import com.cunoc.contactoalien.compiler.symbols.Symbol;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Method;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Type.StructType;
import com.cunoc.contactoalien.compiler.types.TypeTable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 * Generates the quadruples of a program without errors. Expressions return their address (a variable, a literal or a
 * temporary); statements and declarations return null. The quadruples and the frame of each function go to an
 * {@link IrBuilder}, which several generators can share to put the functions of many files in one program.
 */
public class QuadrupleGenerator implements AstVisitor<String> {

    private static final String THIS = "this";
    /** Written as one literal, because without the sign it is out of range. */
    private static final String SMALLEST_ENTERO = String.valueOf(Integer.MIN_VALUE);

    private final SemanticAnalyzer analysis;
    private final Language language;
    private final IrBuilder builder;
    /** Targets of break and continue, innermost first. */
    private final Deque<String> breakLabels = new ArrayDeque<>();
    private final Deque<String> continueLabels = new ArrayDeque<>();
    /** Class whose members are being generated, or null. */
    private ClassType currentClass;
    /** Type returned by the function being generated. */
    private Type currentReturn = Type.VACIO;

    /**
     * @param analysis the finished analysis of the same program that will be generated
     * @param language language of that program
     * @param builder  receives the functions
     */
    public QuadrupleGenerator(SemanticAnalyzer analysis, Language language, IrBuilder builder) {
        this.analysis = analysis;
        this.language = language;
        this.builder = builder;
    }

    /** Adds every function of {@code program} to the builder and, in Pig Latin, its main program. */
    public void generate(Program program) {
        builder.startFile(analysis.symbols().symbols().stream().map(Symbol::name).toList());
        program.accept(this);
    }

    // ---------------------------------------------------------------- helpers

    private void emit(String op, String arg1, String arg2, String result) {
        builder.emit(op, arg1, arg2, result);
    }

    /** Emits an instruction that leaves its value in a new temporary, and returns the temporary. */
    private String emitValue(Type type, String op, String arg1, String arg2) {
        String result = builder.temporary(type);
        emit(op, arg1, arg2, result);
        return result;
    }

    private void label(String name) {
        emit("label", "", "", name);
    }

    private void jump(String target) {
        emit("goto", "", "", target);
    }

    private String newLabel() {
        return builder.label();
    }

    private Type typeOf(Expr e) {
        Type type = analysis.typeOf(e);
        return type == null ? Type.ERROR : type;
    }

    private Type typeOf(TypeRef ref) {
        Type base = analysis.types().lookup(ref.name()).orElse(Type.ERROR);
        return ref.dimensions() == 0 ? base : new ArrayType(base, ref.dimensions());
    }

    private String nameOf(Type type) {
        return language == Language.ZETARIANO ? TypeTable.zetarianoName(type) : type.name();
    }

    /** Statements of a block, whose variables are not visible after it. */
    private void block(List<Stmt> body) {
        builder.enterScope();
        statements(body);
        builder.exitScope();
    }

    private void statements(List<Stmt> body) {
        for (Stmt s : body) {
            s.accept(this);
        }
    }

    /** Evaluates an expression whose value is not used: x++ needs no copy of the old value. */
    private void discard(Expr e) {
        if (e instanceof Unary u && isStep(u.op())) {
            step(u, false);
        } else {
            e.accept(this);
        }
    }

    /**
     * The value that {@code address} had when the instruction at {@code start} was about to be generated. If a later
     * operand wrote the variable (as in {@code x + x++}), its value is first copied to a temporary.
     */
    private String hold(String address, int start) {
        for (int i = start; i < builder.position(); i++) {
            Quadruple q = builder.at(i);
            if (q.result().equals(address) && !q.op().equals("[]=") && !q.op().equals("set")) {
                return builder.copyAt(start, address);
            }
        }
        return address;
    }

    /** Addresses of expressions evaluated from left to right. */
    private List<String> operands(List<Expr> expressions) {
        return operands(expressions, expressions.stream().map(this::typeOf).toList());
    }

    /** The same, with the type of the place where each value will be stored. */
    private List<String> operands(List<Expr> expressions, List<Type> targets) {
        List<String> addresses = new ArrayList<>();
        List<Integer> ends = new ArrayList<>();
        for (int i = 0; i < expressions.size(); i++) {
            addresses.add(valueFor(targets.get(i), expressions.get(i)));
            ends.add(builder.position());
        }
        // From right to left, so that an inserted copy does not move the positions still to check.
        for (int i = addresses.size() - 1; i >= 0; i--) {
            addresses.set(i, hold(addresses.get(i), ends.get(i)));
        }
        return addresses;
    }

    /** Address of a value that will be stored in a {@code target}: a bare read takes the type of the target. */
    private String valueFor(Type target, Expr value) {
        return value instanceof Read read ? read(read, target) : value.accept(this);
    }

    // ---------------------------------------------------------------- places that can be read and written

    /** A variable ({@code key}), a field of {@code base} or an element of {@code base}; {@code type} is its content. */
    private record Place(Kind kind, String base, String key, Type type) {
        enum Kind { VARIABLE, FIELD, ELEMENT }
    }

    private Place place(Expr target) {
        if (target instanceof FieldAccess f) {
            String owner = f.target().accept(this);
            if (f.target() instanceof Super) {
                // A copy with the type of the superclass: the attribute may be hidden by one of this class.
                owner = emitValue(typeOf(f.target()), "=", owner, "");
            }
            return new Place(Place.Kind.FIELD, owner, f.field(), typeOf(f));
        }
        if (target instanceof Index i) {
            List<String> parts = operands(List.of(i.target(), i.index()));
            return new Place(Place.Kind.ELEMENT, parts.get(0), parts.get(1), typeOf(i));
        }
        if (target instanceof Var v && analysis.isAttribute(v)) {
            return new Place(Place.Kind.FIELD, THIS, v.name(), typeOf(v));
        }
        return new Place(Place.Kind.VARIABLE, "", target.accept(this), typeOf(target));
    }

    private Place hold(Place place, int start) {
        return switch (place.kind()) {
            case VARIABLE -> place;
            case FIELD -> new Place(place.kind(), hold(place.base(), start), place.key(), place.type());
            case ELEMENT -> {
                String key = hold(place.key(), start);
                yield new Place(place.kind(), hold(place.base(), start), key, place.type());
            }
        };
    }

    private String read(Place place) {
        return switch (place.kind()) {
            case VARIABLE -> place.key();
            case FIELD -> emitValue(place.type(), "get", place.base(), place.key());
            case ELEMENT -> emitValue(place.type(), "=[]", place.base(), place.key());
        };
    }

    private void write(Place place, String value) {
        switch (place.kind()) {
            case VARIABLE -> emit("=", value, "", place.key());
            case FIELD -> emit("set", value, place.key(), place.base());
            case ELEMENT -> emit("[]=", value, place.key(), place.base());
        }
    }

    // ---------------------------------------------------------------- { ... } initializers

    /** Values of a list and of its inner lists, from left to right, with the type of the place each one fills. */
    private List<String> valuesOf(ListLiteral list, Type type) {
        List<Expr> values = new ArrayList<>();
        List<Type> targets = new ArrayList<>();
        flatten(list, type, values, targets);
        return operands(values, targets);
    }

    private static void flatten(ListLiteral list, Type type, List<Expr> values, List<Type> targets) {
        for (int i = 0; i < list.elements().size(); i++) {
            Expr e = list.elements().get(i);
            Type element = elementType(type, i);
            if (e instanceof ListLiteral inner) {
                flatten(inner, element, values, targets);
            } else {
                values.add(e);
                targets.add(element);
            }
        }
    }

    /** Type of the field or element that position {@code i} of a list fills. */
    private static Type elementType(Type type, int i) {
        if (type instanceof StructType s && i < s.fields().size()) {
            return List.copyOf(s.fields().values()).get(i);
        }
        return type instanceof ArrayType array ? array.element() : Type.ERROR;
    }

    /** Fills {@code address}, already reserved, with the values of the list. */
    private void store(String address, Type type, ListLiteral list, Iterator<String> values) {
        List<String> fields = type instanceof StructType s ? List.copyOf(s.fields().keySet()) : null;
        for (int i = 0; i < list.elements().size(); i++) {
            Type element = elementType(type, i);
            Place place;
            if (fields == null) {
                place = new Place(Place.Kind.ELEMENT, address, String.valueOf(i), element);
            } else if (i < fields.size()) {
                place = new Place(Place.Kind.FIELD, address, fields.get(i), element);
            } else {
                return;
            }
            if (!(list.elements().get(i) instanceof ListLiteral inner)) {
                write(place, values.next());
            } else if (language == Language.ZETARIANO) {
                String row = builder.temporary(element);
                reserve(row, element, inner);
                write(place, row);
                store(row, element, inner, values);
            } else {
                store(read(place), element, inner, values);
            }
        }
    }

    // ---------------------------------------------------------------- memory for structs and arrays

    /** Reserves the struct or array that {@code list} fills. In Zetariano each row of a matrix is another array. */
    private void reserve(String address, Type type, ListLiteral list) {
        if (type instanceof ArrayType array) {
            if (language == Language.ZETARIANO) {
                emit("newarr", nameOf(array.element()), String.valueOf(list.elements().size()), address);
            } else {
                emit("newarr", nameOf(array.base()), String.join(",", ListShape.of(array, list)), address);
            }
        } else {
            emit("newstruct", nameOf(type), "", address);
        }
    }

    /** First content of a variable declared without a value; {@code sizes} is empty if it is not an array. */
    private void initializeEmpty(String address, Type type, List<String> sizes) {
        if (type instanceof StructType) {
            emit("newstruct", nameOf(type), "", address);
        } else if (type instanceof ArrayType array && !sizes.isEmpty()) {
            emit("newarr", nameOf(array.base()), String.join(",", sizes), address);
        } else {
            emit("default", nameOf(type), "", address);
        }
    }

    // ---------------------------------------------------------------- program, functions and classes

    @Override
    public String visitProgram(Program n) {
        for (Decl d : n.declarations()) {
            if (!(d instanceof VarDecl)) {
                d.accept(this);
            }
        }
        if (language == Language.PIG) {
            builder.startFunction();
            for (Decl d : n.declarations()) {
                if (d instanceof VarDecl) {
                    d.accept(this);
                }
            }
            block(n.body());
            builder.endFunction("", language, Type.VACIO);
        }
        return null;
    }

    @Override
    public String visitFuncDecl(FuncDecl n) {
        function(n.name(), n);
        return null;
    }

    private void startFunction(Type returns, FuncDecl f) {
        builder.startFunction();
        currentReturn = returns;
        if (currentClass != null) {
            builder.parameter(THIS, currentClass);
        }
        if (f != null) {
            f.params().forEach(p -> builder.parameter(p.name(), typeOf(p.type())));
        }
    }

    private void function(String name, FuncDecl f) {
        startFunction(f.returnType() == null ? Type.VACIO : typeOf(f.returnType()), f);
        statements(f.body());
        builder.endFunction(name, language, currentReturn);
    }

    /**
     * A constructor runs the one of the superclass, then the initial values of the attributes and then its body. One
     * that starts with {@code this(...)} leaves the first two to the other constructor.
     *
     * @param f the declaration, or null for the constructor of a class that declares none
     */
    private void constructor(String name, FuncDecl f, List<VarDecl> initialized) {
        startFunction(Type.VACIO, f);
        Call explicit = f == null ? null : ConstructorRules.explicitCall(f);
        if (explicit != null) {
            explicit.accept(this);
        } else if (currentClass.superclass() != null) {
            construct(currentClass.superclass(), ConstructorRules.withoutParameters(currentClass.superclass()), List.of());
        }
        if (explicit == null || !explicit.name().equals(THIS)) {
            for (VarDecl field : initialized) {
                emit("set", valueFor(typeOf(field.type()), field.init()), field.name(), THIS);
            }
        }
        if (f != null) {
            statements(explicit == null ? f.body() : f.body().subList(1, f.body().size()));
        }
        builder.endFunction(name, language, Type.VACIO);
    }

    @Override
    public String visitClassDecl(ClassDecl n) {
        currentClass = (ClassType) analysis.types().lookup(n.name()).orElseThrow();
        builder.addClass(currentClass);
        List<VarDecl> initialized = new ArrayList<>();
        for (Member m : n.members()) {
            if (m.decl() instanceof VarDecl field && field.init() != null) {
                initialized.add(field);
            }
        }
        if (currentClass.constructors().isEmpty() && currentClass.needsConstruction()) {
            constructor(defaultConstructor(currentClass), null, initialized);
        }
        for (Member m : n.members()) {
            if (m.decl() instanceof FuncDecl f && m.kind() == Member.Kind.CONSTRUCTOR) {
                constructor(analysis.methodOf(f).functionName(), f, initialized);
            } else if (m.decl() instanceof FuncDecl f) {
                function(analysis.methodOf(f).functionName(), f);
            }
        }
        currentClass = null;
        return null;
    }

    @Override
    public String visitMember(Member n) {
        return null;
    }

    @Override
    public String visitPackageDecl(PackageDecl n) {
        return null;
    }

    @Override
    public String visitImport(Import n) {
        return null;
    }

    @Override
    public String visitStructDecl(StructDecl n) {
        return null;
    }

    @Override
    public String visitParam(Param n) {
        return null;
    }

    @Override
    public String visitTypeRef(TypeRef n) {
        return null;
    }

    @Override
    public String visitVarDecl(VarDecl n) {
        Type type = declaredType(n);
        List<String> sizes = sizesOf(n, type);
        if (n.init() == null || namesType(n)) {
            initializeEmpty(builder.variable(n.name(), type), type, sizes);
        } else if (n.init() instanceof ListLiteral list) {
            List<String> values = valuesOf(list, type);
            String name = builder.variable(n.name(), type);
            if (sizes.isEmpty()) {
                reserve(name, type, list);
            } else {
                emit("newarr", nameOf(((ArrayType) type).base()), String.join(",", sizes), name);
            }
            store(name, type, list, values.iterator());
        } else {
            // The value is evaluated first: it may use another variable with the same name.
            String value = valueFor(type, n.init());
            emit("=", value, "", builder.variable(n.name(), type));
        }
        return null;
    }

    /** Sizes written in the declaration: a number when it is constant and, if not, the address of its value. */
    private List<String> sizesOf(VarDecl n, Type type) {
        List<String> sizes = new ArrayList<>();
        if (!n.sizes().isEmpty()) {
            List<Integer> known = ((ArrayType) type).sizes();
            List<String> computed = known.contains(ArrayType.UNKNOWN_SIZE) ? operands(n.sizes()) : List.of();
            for (int i = 0; i < n.sizes().size(); i++) {
                sizes.add(known.get(i) != ArrayType.UNKNOWN_SIZE ? String.valueOf(known.get(i)) : computed.get(i));
            }
        }
        return sizes;
    }

    private Type declaredType(VarDecl n) {
        if (n.type() == null) {
            return namesType(n) ? analysis.types().lookup(((Var) n.init()).name()).orElseThrow() : typeOf(n.init());
        }
        Type type = typeOf(n.type());
        return n.sizes().isEmpty() ? type : analysis.typeOf(n);
    }

    /** Pig {@code esto x : Persona}: the name of a struct or class is parsed as the value, but there is none. */
    private boolean namesType(VarDecl n) {
        return n.type() == null && n.init() instanceof Var v && analysis.types().lookup(v.name())
                .filter(type -> type instanceof StructType || type instanceof ClassType).isPresent();
    }

    // ---------------------------------------------------------------- statements

    @Override
    public String visitBlock(Block n) {
        block(n.body());
        return null;
    }

    @Override
    public String visitIfStmt(IfStmt n) {
        String end = null;
        for (int i = 0; i < n.branches().size(); i++) {
            Branch b = n.branches().get(i);
            boolean last = i == n.branches().size() - 1 && n.elseBody() == null;
            String condition = b.condition().accept(this);
            String next = last ? null : newLabel();
            if (end == null) {
                end = newLabel();
            }
            emit("ifFalse", condition, "", last ? end : next);
            block(b.body());
            if (!last) {
                jump(end);
                label(next);
            }
        }
        if (n.elseBody() != null) {
            block(n.elseBody());
        }
        label(end);
        return null;
    }

    @Override
    public String visitBranch(Branch n) {
        return null;
    }

    /** As in C, a case without break falls into the next one, so there are no jumps between bodies. */
    @Override
    public String visitSwitchStmt(SwitchStmt n) {
        String subject = n.subject().accept(this);
        List<String> caseLabels = new ArrayList<>();
        for (Case c : n.cases()) {
            String matches = emitValue(Type.BOOL, "==", subject, c.value().accept(this));
            String target = newLabel();
            caseLabels.add(target);
            emit("if", matches, "", target);
        }
        String defaultLabel = n.defaultBody() == null ? null : newLabel();
        String end = newLabel();
        jump(defaultLabel == null ? end : defaultLabel);
        breakLabels.push(end);
        for (int i = 0; i < n.cases().size(); i++) {
            label(caseLabels.get(i));
            block(n.cases().get(i).body());
        }
        if (defaultLabel != null) {
            label(defaultLabel);
            block(n.defaultBody());
        }
        breakLabels.pop();
        label(end);
        return null;
    }

    @Override
    public String visitCase(Case n) {
        return null;
    }

    private void loopBody(List<Stmt> body, String onBreak, String onContinue) {
        breakLabels.push(onBreak);
        continueLabels.push(onContinue);
        block(body);
        breakLabels.pop();
        continueLabels.pop();
    }

    @Override
    public String visitForStmt(ForStmt n) {
        builder.enterScope();
        if (n.init() != null) {
            n.init().accept(this);
        }
        String start = newLabel();
        String next = newLabel();
        String end = newLabel();
        label(start);
        if (n.condition() != null) {
            emit("ifFalse", n.condition().accept(this), "", end);
        }
        loopBody(n.body(), end, next);
        label(next);
        for (Expr update : n.updates()) {
            discard(update);
        }
        jump(start);
        label(end);
        builder.exitScope();
        return null;
    }

    @Override
    public String visitWhileStmt(WhileStmt n) {
        String start = newLabel();
        String end = newLabel();
        label(start);
        emit("ifFalse", n.condition().accept(this), "", end);
        loopBody(n.body(), end, start);
        jump(start);
        label(end);
        return null;
    }

    @Override
    public String visitDoWhileStmt(DoWhileStmt n) {
        String start = newLabel();
        String next = newLabel();
        String end = newLabel();
        label(start);
        loopBody(n.body(), end, next);
        label(next);
        emit("if", n.condition().accept(this), "", start);
        label(end);
        return null;
    }

    @Override
    public String visitReturnStmt(ReturnStmt n) {
        emit("return", n.value() == null ? "" : valueFor(currentReturn, n.value()), "", "");
        return null;
    }

    @Override
    public String visitBreakStmt(BreakStmt n) {
        jump(breakLabels.peek());
        return null;
    }

    @Override
    public String visitContinueStmt(ContinueStmt n) {
        jump(continueLabels.peek());
        return null;
    }

    @Override
    public String visitExprStmt(ExprStmt n) {
        discard(n.expr());
        return null;
    }

    // ---------------------------------------------------------------- expressions

    @Override
    public String visitAssign(Assign n) {
        if (n.op() == null && n.value() instanceof ListLiteral list) {
            String address = n.target().accept(this);
            store(address, typeOf(list), list, valuesOf(list, typeOf(list)).iterator());
            return address;
        }
        Place place = place(n.target());
        String value;
        if (n.op() == null) {
            int start = builder.position();
            value = valueFor(place.type(), n.value());
            place = hold(place, start);
        } else {
            String current = read(place);
            int start = builder.position();
            String operand = n.value().accept(this);
            place = hold(place, start);
            value = emitValue(place.type(), n.op().symbol(), hold(current, start), operand);
        }
        write(place, value);
        return place.kind() == Place.Kind.VARIABLE ? place.key() : value;
    }

    @Override
    public String visitBinary(Binary n) {
        if (n.op() == Binary.Op.Y || n.op() == Binary.Op.O) {
            return shortCircuit(n);
        }
        List<String> sides = operands(List.of(n.left(), n.right()));
        return emitValue(typeOf(n), n.op().symbol(), sides.get(0), sides.get(1));
    }

    /** The right side is evaluated only when the left one does not decide the result. */
    private String shortCircuit(Binary n) {
        String result = emitValue(Type.BOOL, "=", n.left().accept(this), "");
        String end = newLabel();
        emit(n.op() == Binary.Op.Y ? "ifFalse" : "if", result, "", end);
        emit("=", n.right().accept(this), "", result);
        label(end);
        return result;
    }

    @Override
    public String visitUnary(Unary n) {
        if (isStep(n.op())) {
            return step(n, true);
        }
        String operand = n.operand().accept(this);
        if (n.op() == Unary.Op.NEGATIVO && operand.equals(SMALLEST_ENTERO.substring(1))) {
            return SMALLEST_ENTERO;
        }
        return switch (n.op()) {
            case NEGATIVO -> emitValue(typeOf(n), "neg", operand, "");
            case NO -> emitValue(Type.BOOL, "!", operand, "");
            default -> operand;
        };
    }

    private static boolean isStep(Unary.Op op) {
        return switch (op) {
            case PRE_INCREMENTO, PRE_DECREMENTO, POST_INCREMENTO, POST_DECREMENTO -> true;
            default -> false;
        };
    }

    /** ++ and --. The result is the new value or, for a postfix operator whose value is used, the old one. */
    private String step(Unary n, boolean valueUsed) {
        Place place = place(n.operand());
        String current = read(place);
        boolean postfix = n.op() == Unary.Op.POST_INCREMENTO || n.op() == Unary.Op.POST_DECREMENTO;
        if (place.kind() != Place.Kind.VARIABLE) {
            String updated = emitValue(place.type(), n.op().symbol().substring(1), current, "1");
            write(place, updated);
            return postfix ? current : updated;
        }
        String old = postfix && valueUsed ? emitValue(place.type(), "=", current, "") : current;
        emit(n.op().symbol().substring(1), current, "1", current);
        return old;
    }

    @Override
    public String visitLiteral(Literal n) {
        return n.text();
    }

    @Override
    public String visitVar(Var n) {
        return analysis.isAttribute(n) ? read(place(n)) : builder.resolve(n.name());
    }

    @Override
    public String visitFieldAccess(FieldAccess n) {
        return read(place(n));
    }

    @Override
    public String visitIndex(Index n) {
        return read(place(n));
    }

    @Override
    public String visitListLiteral(ListLiteral n) {
        List<String> values = valuesOf(n, typeOf(n));
        String address = builder.temporary(typeOf(n));
        reserve(address, typeOf(n), n);
        store(address, typeOf(n), n, values.iterator());
        return address;
    }

    /** Emits the parameters and the call; a vacio call leaves no result. */
    private String call(String name, List<String> args, Expr n) {
        return call("call", name, args, n);
    }

    /**
     * A call to a method runs the one of the class of the object ({@code callv}), except when it is private or called
     * with {@code super}.
     */
    private String callMethod(Method chosen, String name, List<String> args, Expr n, boolean onSuper) {
        boolean virtual = chosen != null && !onSuper && MethodTables.isVirtual(chosen);
        return call(virtual ? "callv" : "call", functionName(chosen, name), args, n);
    }

    private String call(String op, String name, List<String> args, Expr n) {
        args.forEach(arg -> emit("param", arg, "", ""));
        String result = typeOf(n) == Type.VACIO ? "" : builder.temporary(typeOf(n));
        emit(op, name, String.valueOf(args.size()), result);
        return result;
    }

    private List<String> withThis(List<String> args) {
        List<String> all = new ArrayList<>(List.of(THIS));
        all.addAll(args);
        return all;
    }

    /** Name of the function that a call runs, or {@code name} if its class is unknown. */
    private static String functionName(Method chosen, String name) {
        return chosen == null ? name : chosen.functionName();
    }

    @Override
    public String visitCall(Call n) {
        Method chosen = analysis.methodOf(n);
        List<String> args = operands(n.args());
        if (currentClass == null) {
            return call(n.name(), args, n);
        }
        if (n.name().equals("super") || n.name().equals(THIS)) {
            construct(n.name().equals("super") ? currentClass.superclass() : currentClass, chosen, args);
            return "";
        }
        return callMethod(chosen, n.name(), withThis(args), n, false);
    }

    /** Runs a constructor of {@code built} on the current object; nothing is emitted when there is nothing to run. */
    private void construct(ClassType built, Method chosen, List<String> args) {
        if (chosen == null && !built.needsConstruction()) {
            return;
        }
        List<String> all = withThis(args);
        all.forEach(arg -> emit("param", arg, "", ""));
        emit("call", chosen == null ? defaultConstructor(built) : chosen.functionName(), String.valueOf(all.size()), "");
    }

    private static String defaultConstructor(ClassType type) {
        return type.qualifiedName() + "." + type.name();
    }

    @Override
    public String visitMethodCall(MethodCall n) {
        List<Expr> all = new ArrayList<>(List.of(n.target()));
        all.addAll(n.args());
        return callMethod(analysis.methodOf(n), n.name(), operands(all), n, n.target() instanceof Super);
    }

    /** The class is followed by the types of the parameters when it has several constructors. */
    @Override
    public String visitNew(New n) {
        List<String> args = operands(n.args());
        args.forEach(arg -> emit("param", arg, "", ""));
        String created = typeOf(n) instanceof ClassType c ? c.qualifiedName() : n.className();
        Method chosen = analysis.methodOf(n);
        if (chosen != null && chosen.owner().constructors().size() > 1) {
            created += chosen.describe().substring(chosen.name().length());
        }
        return emitValue(typeOf(n), "new", created, String.valueOf(args.size()));
    }

    @Override
    public String visitNewArray(NewArray n) {
        return allocate(new ArrayType(typeOf(n.element()), n.sizes().size()), operands(n.sizes()));
    }

    /** With several dimensions, a loop creates each row and stores it in the outer array. */
    private String allocate(ArrayType type, List<String> sizes) {
        String size = sizes.get(0);
        String array = emitValue(type, "newarr", nameOf(type.element()), size);
        if (type.element() instanceof ArrayType rowType) {
            String row = emitValue(Type.ENTERO, "=", "0", "");
            String start = newLabel();
            String end = newLabel();
            label(start);
            emit("ifFalse", emitValue(Type.BOOL, "<", row, size), "", end);
            emit("[]=", allocate(rowType, sizes.subList(1, sizes.size())), row, array);
            emit("+", row, "1", row);
            jump(start);
            label(end);
        }
        return array;
    }

    /** Y {@code imprimir} and Pig {@code >>} end the line; Zetariano {@code print} does not. */
    @Override
    public String visitPrint(Print n) {
        for (String value : operands(n.args())) {
            emit("print", value, "", "");
        }
        if (n.newline() || language != Language.ZETARIANO) {
            emit("print", "\"\\n\"", "", "");
        }
        return "";
    }

    /** Pig {@code target <<} also stores the value read. */
    @Override
    public String visitRead(Read n) {
        return read(n, Type.CADENA);
    }

    private String read(Read n, Type type) {
        Place target = n.args().isEmpty() ? null : place(n.args().get(0));
        String value = emitValue(target == null ? type : target.type(), "read", "", "");
        if (target != null) {
            write(target, value);
        }
        return value;
    }

    @Override
    public String visitConditional(Conditional n) {
        String condition = n.condition().accept(this);
        String result = builder.temporary(typeOf(n));
        String otherwise = newLabel();
        String end = newLabel();
        emit("ifFalse", condition, "", otherwise);
        emit("=", n.then().accept(this), "", result);
        jump(end);
        label(otherwise);
        emit("=", n.otherwise().accept(this), "", result);
        label(end);
        return result;
    }

    @Override
    public String visitCast(Cast n) {
        return emitValue(typeOf(n), "cast", n.expr().accept(this), n.type().toString());
    }

    @Override
    public String visitThis(This n) {
        return THIS;
    }

    /** {@code super} is the same object; only the method that is called changes. */
    @Override
    public String visitSuper(Super n) {
        return THIS;
    }
}
