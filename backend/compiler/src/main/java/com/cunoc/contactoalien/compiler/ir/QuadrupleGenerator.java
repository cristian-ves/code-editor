package com.cunoc.contactoalien.compiler.ir;

import com.cunoc.contactoalien.compiler.ast.AstVisitor;
import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.*;
import com.cunoc.contactoalien.compiler.semantic.SemanticAnalyzer;
import com.cunoc.contactoalien.compiler.symbols.Symbol;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Signature;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.Type.ClassType;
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
            return new Place(Place.Kind.FIELD, f.target().accept(this), f.field(), typeOf(f));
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

    /** First content of a variable declared without a value. */
    private void initializeEmpty(String address, Type type) {
        List<String> sizes = language == Language.ZETARIANO ? List.of() : ListShape.declared(type);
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
        function(n.name(), n, List.of());
        return null;
    }

    /** @param f the declaration, or null for the constructor of a class that declares none */
    private void function(String name, FuncDecl f, List<VarDecl> initialized) {
        builder.startFunction();
        currentReturn = f == null || f.returnType() == null ? Type.VACIO : typeOf(f.returnType());
        if (currentClass != null) {
            builder.parameter(THIS, currentClass);
        }
        if (f != null) {
            f.params().forEach(p -> builder.parameter(p.name(), typeOf(p.type())));
        }
        for (VarDecl field : initialized) {
            emit("set", field.init().accept(this), field.name(), THIS);
        }
        if (f != null) {
            statements(f.body());
        }
        builder.endFunction(name, language, currentReturn);
    }

    @Override
    public String visitClassDecl(ClassDecl n) {
        currentClass = (ClassType) analysis.types().lookup(n.name()).orElseThrow();
        List<VarDecl> initialized = new ArrayList<>();
        for (Member m : n.members()) {
            if (m.decl() instanceof VarDecl field && field.init() != null) {
                initialized.add(field);
            }
        }
        if (currentClass.constructors().isEmpty() && !initialized.isEmpty()) {
            function(constructorName(currentClass, null), null, initialized);
        }
        for (Member m : n.members()) {
            if (m.decl() instanceof FuncDecl f) {
                boolean constructor = m.kind() == Member.Kind.CONSTRUCTOR;
                int overloads = constructor ? currentClass.constructors().size()
                        : currentClass.overloads(f.name()).size();
                String name = n.name() + "." + f.name() + (overloads > 1 ? describeParams(f) : "");
                function(name, f, constructor ? initialized : List.of());
            }
        }
        currentClass = null;
        return null;
    }

    private static String describeParams(FuncDecl f) {
        return "(" + String.join(", ", f.params().stream().map(p -> p.type().toString()).toList()) + ")";
    }

    private static String describeParams(Signature signature) {
        return "(" + String.join(", ", signature.params().stream().map(TypeTable::zetarianoName).toList()) + ")";
    }

    /** Suffix that tells the chosen constructor apart when the class has several. */
    private static String constructorSuffix(ClassType type, Signature chosen) {
        return chosen != null && type.constructors().size() > 1 ? describeParams(chosen) : "";
    }

    private static String constructorName(ClassType type, Signature chosen) {
        return type.name() + "." + type.name() + constructorSuffix(type, chosen);
    }

    /** Name of a method as it was generated: with the class that declares it, not the class of the object. */
    private static String methodName(Type type, String name, Signature chosen) {
        if (!(type instanceof ClassType start)) {
            return name;
        }
        for (ClassType c = start; c != null; c = c.superclass()) {
            if (c.external()) {
                return c.name() + "." + name;
            }
            for (Signature signature : c.overloads(name)) {
                if (signature == chosen) {
                    return c.name() + "." + name + (c.overloads(name).size() > 1 ? describeParams(chosen) : "");
                }
            }
        }
        return start.name() + "." + name;
    }

    @Override
    public String visitMember(Member n) {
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
        if (n.init() == null || namesType(n)) {
            initializeEmpty(builder.variable(n.name(), type), type);
        } else if (n.init() instanceof ListLiteral list) {
            List<String> values = valuesOf(list, type);
            String name = builder.variable(n.name(), type);
            reserve(name, type, list);
            store(name, type, list, values.iterator());
        } else {
            // The value is evaluated first: it may use another variable with the same name.
            String value = valueFor(type, n.init());
            emit("=", value, "", builder.variable(n.name(), type));
        }
        return null;
    }

    private Type declaredType(VarDecl n) {
        if (n.type() == null) {
            return namesType(n) ? analysis.types().lookup(((Var) n.init()).name()).orElseThrow() : typeOf(n.init());
        }
        Type type = typeOf(n.type());
        if (n.sizes().isEmpty()) {
            return type;
        }
        Type base = type instanceof ArrayType array ? array.base() : type;
        return new ArrayType(base, n.type().dimensions() + n.sizes().size()).withSizes(n.sizes());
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
        args.forEach(arg -> emit("param", arg, "", ""));
        String result = typeOf(n) == Type.VACIO ? "" : builder.temporary(typeOf(n));
        emit("call", name, String.valueOf(args.size()), result);
        return result;
    }

    private List<String> withThis(List<String> args) {
        List<String> all = new ArrayList<>(List.of(THIS));
        all.addAll(args);
        return all;
    }

    @Override
    public String visitCall(Call n) {
        Signature chosen = analysis.signatureOf(n);
        List<String> args = operands(n.args());
        if (currentClass == null) {
            return call(n.name(), args, n);
        }
        if (n.name().equals("super") || n.name().equals(THIS)) {
            ClassType built = n.name().equals("super") ? currentClass.superclass() : currentClass;
            return call(constructorName(built, chosen), withThis(args), n);
        }
        return call(methodName(currentClass, n.name(), chosen), withThis(args), n);
    }

    @Override
    public String visitMethodCall(MethodCall n) {
        List<Expr> all = new ArrayList<>(List.of(n.target()));
        all.addAll(n.args());
        return call(methodName(analysis.typeOf(n.target()), n.name(), analysis.signatureOf(n)), operands(all), n);
    }

    @Override
    public String visitNew(New n) {
        List<String> args = operands(n.args());
        args.forEach(arg -> emit("param", arg, "", ""));
        String suffix = analysis.typeOf(n) instanceof ClassType c ? constructorSuffix(c, analysis.signatureOf(n)) : "";
        return emitValue(typeOf(n), "new", n.className() + suffix, String.valueOf(args.size()));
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
