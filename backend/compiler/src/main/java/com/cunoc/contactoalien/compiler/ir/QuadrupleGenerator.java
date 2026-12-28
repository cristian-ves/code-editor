package com.cunoc.contactoalien.compiler.ir;

import com.cunoc.contactoalien.compiler.ast.AstVisitor;
import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.*;
import com.cunoc.contactoalien.compiler.semantic.SemanticAnalyzer;
import com.cunoc.contactoalien.compiler.symbols.Symbol;
import com.cunoc.contactoalien.compiler.types.Signature;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.Type.ClassType;
import com.cunoc.contactoalien.compiler.types.Type.StructType;
import com.cunoc.contactoalien.compiler.types.TypeTable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Generates the quadruples of a program without errors. Expressions return their address (a variable, a literal or a
 * temporary); statements and declarations return null.
 */
public class QuadrupleGenerator implements AstVisitor<String> {

    private static final String THIS = "this";

    private final SemanticAnalyzer analysis;
    private final List<Quadruple> quadruples = new ArrayList<>();
    /** Names declared in the source; a temporary never takes one of them. */
    private final Set<String> declaredNames = new HashSet<>();
    private int temporaries;
    private int labels;
    /** Targets of break and continue, innermost first. */
    private final Deque<String> breakLabels = new ArrayDeque<>();
    private final Deque<String> continueLabels = new ArrayDeque<>();
    /** Class whose members are being generated, or null. */
    private ClassType currentClass;

    /** @param analysis the finished analysis of the same program that will be generated */
    public QuadrupleGenerator(SemanticAnalyzer analysis) {
        this.analysis = analysis;
        for (Symbol symbol : analysis.symbols().symbols()) {
            declaredNames.add(symbol.name());
        }
    }

    public List<Quadruple> generate(Program program) {
        program.accept(this);
        return List.copyOf(quadruples);
    }

    // ---------------------------------------------------------------- helpers

    private void emit(String op, String arg1, String arg2, String result) {
        quadruples.add(new Quadruple(op, arg1, arg2, result));
    }

    /** Emits an instruction that leaves its value in a new temporary, and returns the temporary. */
    private String emitValue(String op, String arg1, String arg2) {
        String result = newTemporary();
        emit(op, arg1, arg2, result);
        return result;
    }

    private void label(String name) {
        emit("label", "", "", name);
    }

    private void jump(String target) {
        emit("goto", "", "", target);
    }

    private String newTemporary() {
        String name;
        do {
            name = "t" + ++temporaries;
        } while (declaredNames.contains(name));
        return name;
    }

    private String newLabel() {
        return "L" + ++labels;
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
        for (int i = start; i < quadruples.size(); i++) {
            Quadruple q = quadruples.get(i);
            if (q.result().equals(address) && !q.op().equals("[]=") && !q.op().equals("set")) {
                String copy = newTemporary();
                quadruples.add(start, new Quadruple("=", address, "", copy));
                return copy;
            }
        }
        return address;
    }

    /** Addresses of expressions evaluated from left to right. */
    private List<String> operands(List<Expr> expressions) {
        List<String> addresses = new ArrayList<>();
        List<Integer> ends = new ArrayList<>();
        for (Expr e : expressions) {
            addresses.add(e.accept(this));
            ends.add(quadruples.size());
        }
        // From right to left, so that an inserted copy does not move the positions still to check.
        for (int i = addresses.size() - 1; i >= 0; i--) {
            addresses.set(i, hold(addresses.get(i), ends.get(i)));
        }
        return addresses;
    }

    // ---------------------------------------------------------------- places that can be read and written

    /** A variable ({@code key}), a field of {@code base} or an element of {@code base}. */
    private record Place(Kind kind, String base, String key) {
        enum Kind { VARIABLE, FIELD, ELEMENT }
    }

    private Place place(Expr target) {
        if (target instanceof FieldAccess f) {
            return new Place(Place.Kind.FIELD, f.target().accept(this), f.field());
        }
        if (target instanceof Index i) {
            List<String> parts = operands(List.of(i.target(), i.index()));
            return new Place(Place.Kind.ELEMENT, parts.get(0), parts.get(1));
        }
        if (target instanceof Var v && analysis.isAttribute(v)) {
            return new Place(Place.Kind.FIELD, THIS, v.name());
        }
        return new Place(Place.Kind.VARIABLE, "", target.accept(this));
    }

    private Place hold(Place place, int start) {
        return switch (place.kind()) {
            case VARIABLE -> place;
            case FIELD -> new Place(place.kind(), hold(place.base(), start), place.key());
            case ELEMENT -> {
                String key = hold(place.key(), start);
                yield new Place(place.kind(), hold(place.base(), start), key);
            }
        };
    }

    private String read(Place place) {
        return switch (place.kind()) {
            case VARIABLE -> place.key();
            case FIELD -> emitValue("get", place.base(), place.key());
            case ELEMENT -> emitValue("=[]", place.base(), place.key());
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

    /** Fills {@code address} with the list. Every element is evaluated before the first one is stored. */
    private void initialize(String address, Type type, ListLiteral list) {
        List<Expr> values = new ArrayList<>();
        flatten(list, values);
        store(address, type, list, operands(values).iterator());
    }

    private static void flatten(ListLiteral list, List<Expr> values) {
        for (Expr e : list.elements()) {
            if (e instanceof ListLiteral inner) {
                flatten(inner, values);
            } else {
                values.add(e);
            }
        }
    }

    private void store(String address, Type type, ListLiteral list, Iterator<String> values) {
        List<String> fields = type instanceof StructType s ? List.copyOf(s.fields().keySet()) : null;
        for (int i = 0; i < list.elements().size(); i++) {
            Place place;
            Type element = Type.ERROR;
            if (fields == null) {
                place = new Place(Place.Kind.ELEMENT, address, String.valueOf(i));
                if (type instanceof ArrayType array) {
                    element = array.element();
                }
            } else if (i < fields.size()) {
                place = new Place(Place.Kind.FIELD, address, fields.get(i));
                element = ((StructType) type).fields().get(fields.get(i));
            } else {
                return;
            }
            if (list.elements().get(i) instanceof ListLiteral inner) {
                store(read(place), element, inner, values);
            } else {
                write(place, values.next());
            }
        }
    }

    /** Stores the value of {@code value} in a variable. */
    private void assignVariable(String name, Expr value) {
        if (value instanceof ListLiteral list) {
            initialize(name, analysis.typeOf(list), list);
        } else {
            emit("=", value.accept(this), "", name);
        }
    }

    // ---------------------------------------------------------------- program, functions and classes

    @Override
    public String visitProgram(Program n) {
        for (Decl d : n.declarations()) {
            d.accept(this);
        }
        statements(n.body());
        return null;
    }

    @Override
    public String visitFuncDecl(FuncDecl n) {
        function(n.name(), List.of(), n.body());
        return null;
    }

    private void function(String name, List<VarDecl> initialized, List<Stmt> body) {
        emit("func", name, "", "");
        for (VarDecl field : initialized) {
            emit("set", field.init().accept(this), field.name(), THIS);
        }
        statements(body);
        emit("endfunc", name, "", "");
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
            function(constructorName(currentClass, null), initialized, List.of());
        }
        for (Member m : n.members()) {
            if (m.decl() instanceof FuncDecl f) {
                boolean constructor = m.kind() == Member.Kind.CONSTRUCTOR;
                int overloads = constructor ? currentClass.constructors().size()
                        : currentClass.overloads(f.name()).size();
                String name = n.name() + "." + f.name() + (overloads > 1 ? describeParams(f) : "");
                function(name, constructor ? initialized : List.of(), f.body());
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
        if (n.init() != null && !namesType(n)) {
            assignVariable(n.name(), n.init());
        }
        return null;
    }

    /** Pig {@code esto x : Persona}: the name of a struct or class is parsed as the value, but there is none. */
    private boolean namesType(VarDecl n) {
        return n.type() == null && n.init() instanceof Var v && analysis.types().lookup(v.name())
                .filter(type -> type instanceof StructType || type instanceof ClassType).isPresent();
    }

    // ---------------------------------------------------------------- statements

    @Override
    public String visitBlock(Block n) {
        statements(n.body());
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
            statements(b.body());
            if (!last) {
                jump(end);
                label(next);
            }
        }
        if (n.elseBody() != null) {
            statements(n.elseBody());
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
            String matches = emitValue("==", subject, c.value().accept(this));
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
            statements(n.cases().get(i).body());
        }
        if (defaultLabel != null) {
            label(defaultLabel);
            statements(n.defaultBody());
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
        statements(body);
        breakLabels.pop();
        continueLabels.pop();
    }

    @Override
    public String visitForStmt(ForStmt n) {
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
        emit("return", n.value() == null ? "" : n.value().accept(this), "", "");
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
            initialize(address, analysis.typeOf(list), list);
            return address;
        }
        Place place = place(n.target());
        String value;
        if (n.op() == null) {
            int start = quadruples.size();
            value = n.value().accept(this);
            place = hold(place, start);
        } else {
            String current = read(place);
            int start = quadruples.size();
            String operand = n.value().accept(this);
            place = hold(place, start);
            value = emitValue(n.op().symbol(), hold(current, start), operand);
        }
        write(place, value);
        return place.kind() == Place.Kind.VARIABLE ? place.key() : value;
    }

    @Override
    public String visitBinary(Binary n) {
        List<String> sides = operands(List.of(n.left(), n.right()));
        return emitValue(n.op().symbol(), sides.get(0), sides.get(1));
    }

    @Override
    public String visitUnary(Unary n) {
        if (isStep(n.op())) {
            return step(n, true);
        }
        String operand = n.operand().accept(this);
        return switch (n.op()) {
            case NEGATIVO -> emitValue("neg", operand, "");
            case NO -> emitValue("!", operand, "");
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
            String updated = emitValue(n.op().symbol().substring(1), current, "1");
            write(place, updated);
            return postfix ? current : updated;
        }
        String old = postfix && valueUsed ? emitValue("=", current, "") : current;
        emit(n.op().symbol().substring(1), current, "1", current);
        return old;
    }

    @Override
    public String visitLiteral(Literal n) {
        return n.text();
    }

    @Override
    public String visitVar(Var n) {
        return analysis.isAttribute(n) ? read(place(n)) : n.name();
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
        String address = newTemporary();
        initialize(address, analysis.typeOf(n), n);
        return address;
    }

    /** Emits the parameters and the call; a vacio call leaves no result. */
    private String call(String name, List<String> args, Node n) {
        args.forEach(arg -> emit("param", arg, "", ""));
        String result = n instanceof Expr e && analysis.typeOf(e) == Type.VACIO ? "" : newTemporary();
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
        return emitValue("new", n.className() + suffix, String.valueOf(args.size()));
    }

    @Override
    public String visitNewArray(NewArray n) {
        return allocate(n.element().toString(), operands(n.sizes()));
    }

    /** With several dimensions, a loop creates each row and stores it in the outer array. */
    private String allocate(String element, List<String> sizes) {
        String size = sizes.get(0);
        String array = emitValue("newarr", element + "[]".repeat(sizes.size() - 1), size);
        if (sizes.size() > 1) {
            String row = emitValue("=", "0", "");
            String start = newLabel();
            String end = newLabel();
            label(start);
            emit("ifFalse", emitValue("<", row, size), "", end);
            emit("[]=", allocate(element, sizes.subList(1, sizes.size())), row, array);
            emit("+", row, "1", row);
            jump(start);
            label(end);
        }
        return array;
    }

    @Override
    public String visitPrint(Print n) {
        for (String value : operands(n.args())) {
            emit("print", value, "", "");
        }
        if (n.newline()) {
            emit("print", "\"\\n\"", "", "");
        }
        return "";
    }

    /** Pig {@code target <<} also stores the value read. */
    @Override
    public String visitRead(Read n) {
        Place target = n.args().isEmpty() ? null : place(n.args().get(0));
        String value = emitValue("read", "", "");
        if (target != null) {
            write(target, value);
        }
        return value;
    }

    @Override
    public String visitConditional(Conditional n) {
        String condition = n.condition().accept(this);
        String result = newTemporary();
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
        return emitValue("cast", n.expr().accept(this), n.type().toString());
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
