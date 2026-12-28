package com.cunoc.contactoalien.compiler.semantic;

import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.*;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sizes of the arrays that are created with {@code new T[n]} instead of being declared with a size (Zetariano). Such
 * a variable can be given another array later, so a size is known only when every array assigned to that name has the
 * same literal size.
 */
final class ArraySizes {

    /** An array stored after {@code depth} indexes; {@code sizes} is empty when it is not a {@code new T[n]}. */
    private record Assigned(int depth, List<Integer> sizes) {
    }

    private final Map<String, List<Assigned>> assigned = new HashMap<>();

    /** Collects every assignment inside {@code root} by the name of the variable, field or attribute assigned. */
    static ArraySizes of(Node root) {
        ArraySizes result = new ArraySizes();
        result.collect(root);
        return result;
    }

    /** {@code type} with the sizes given by {@code init} (may be null) and by the assignments to {@code name}. */
    Type infer(String name, Type type, Expr init) {
        if (!(type instanceof ArrayType array)) {
            return type;
        }
        List<Assigned> values = new ArrayList<>();
        if (init != null) {
            values.add(new Assigned(0, literalSizes(init)));
        }
        values.addAll(assigned.getOrDefault(name, List.of()));
        for (Assigned value : values) {
            if (value.depth() == 0) {
                return restrict(array.withSizes(value.sizes()), values);
            }
        }
        return type;
    }

    /** {@code type} without the sizes that some assignment to {@code name} may change. */
    Type recheck(String name, Type type) {
        return type instanceof ArrayType array ? restrict(array, assigned.getOrDefault(name, List.of())) : type;
    }

    private static ArrayType restrict(ArrayType array, List<Assigned> values) {
        List<Integer> sizes = new ArrayList<>(array.sizes());
        for (Assigned value : values) {
            for (int d = value.depth(); d < sizes.size(); d++) {
                int position = d - value.depth();
                int size = position < value.sizes().size() ? value.sizes().get(position) : ArrayType.UNKNOWN_SIZE;
                if (sizes.get(d) != size) {
                    sizes.set(d, ArrayType.UNKNOWN_SIZE);
                }
            }
        }
        return array.withSizes(sizes);
    }

    private static List<Integer> literalSizes(Expr value) {
        List<Integer> sizes = new ArrayList<>();
        if (value instanceof NewArray created) {
            for (Expr size : created.sizes()) {
                BigInteger constant = constant(size);
                boolean valid = constant != null && constant.signum() >= 0 && constant.bitLength() < Integer.SIZE;
                sizes.add(valid ? constant.intValue() : ArrayType.UNKNOWN_SIZE);
            }
        }
        return sizes;
    }

    /** Value of an integer literal or a negated one, or null for any other expression. */
    static BigInteger constant(Expr e) {
        if (e instanceof Literal literal && literal.kind() == Literal.Kind.ENTERO) {
            return new BigInteger(literal.text());
        }
        if (e instanceof Unary u && u.op() == Unary.Op.NEGATIVO && u.operand() instanceof Literal literal
                && literal.kind() == Literal.Kind.ENTERO) {
            return new BigInteger(literal.text()).negate();
        }
        return null;
    }

    /** Name of the variable, field or attribute that holds an array, ignoring indexes; null if it has none. */
    static String nameOf(Expr array) {
        if (array instanceof Index i) {
            return nameOf(i.target());
        }
        if (array instanceof FieldAccess f) {
            return f.field();
        }
        return array instanceof Var v ? v.name() : null;
    }

    private static int depthOf(Expr target) {
        return target instanceof Index i ? depthOf(i.target()) + 1 : 0;
    }

    // ---------------------------------------------------------------- walk

    private void collect(List<? extends Node> nodes) {
        if (nodes != null) {
            nodes.forEach(this::collect);
        }
    }

    private void collect(Node n) {
        if (n instanceof Assign a) {
            String name = nameOf(a.target());
            if (name != null && a.op() == null) {
                assigned.computeIfAbsent(name, key -> new ArrayList<>())
                        .add(new Assigned(depthOf(a.target()), literalSizes(a.value())));
            }
            collect(a.target());
            collect(a.value());
        } else if (n instanceof Program p) {
            collect(p.declarations());
            collect(p.body());
        } else if (n instanceof ClassDecl c) {
            c.members().forEach(m -> collect(m.decl()));
        } else if (n instanceof FuncDecl f) {
            collect(f.body());
        } else if (n instanceof VarDecl v) {
            collect(v.init());
        } else if (n instanceof Block b) {
            collect(b.body());
        } else if (n instanceof IfStmt i) {
            for (Branch b : i.branches()) {
                collect(b.condition());
                collect(b.body());
            }
            collect(i.elseBody());
        } else if (n instanceof SwitchStmt s) {
            collect(s.subject());
            s.cases().forEach(c -> collect(c.body()));
            collect(s.defaultBody());
        } else if (n instanceof ForStmt f) {
            collect(f.init());
            collect(f.condition());
            collect(f.updates());
            collect(f.body());
        } else if (n instanceof WhileStmt w) {
            collect(w.condition());
            collect(w.body());
        } else if (n instanceof DoWhileStmt d) {
            collect(d.body());
            collect(d.condition());
        } else if (n instanceof ReturnStmt r) {
            collect(r.value());
        } else if (n instanceof ExprStmt e) {
            collect(e.expr());
        } else if (n instanceof Binary b) {
            collect(b.left());
            collect(b.right());
        } else if (n instanceof Unary u) {
            collect(u.operand());
        } else if (n instanceof FieldAccess f) {
            collect(f.target());
        } else if (n instanceof Index i) {
            collect(i.target());
            collect(i.index());
        } else if (n instanceof Call c) {
            collect(c.args());
        } else if (n instanceof MethodCall m) {
            collect(m.target());
            collect(m.args());
        } else if (n instanceof Print p) {
            collect(p.args());
        } else if (n instanceof ListLiteral l) {
            collect(l.elements());
        } else if (n instanceof Conditional c) {
            collect(c.condition());
            collect(c.then());
            collect(c.otherwise());
        } else if (n instanceof Cast c) {
            collect(c.expr());
        } else if (n instanceof New c) {
            collect(c.args());
        } else if (n instanceof NewArray a) {
            collect(a.sizes());
        }
    }
}
