package com.cunoc.contactoalien.compiler.layout;

import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import java.util.HashMap;
import java.util.Map;

/**
 * Rows of flattened matrices that are only a step to an element: in {@code t1 = m[i]}, {@code t2 = t1[j]} no row is
 * needed, so {@code t1} just holds an index inside the data of {@code m}. Zetariano matrices are arrays of arrays and
 * have no such rows.
 */
public final class RowViews {

    /** {@code depth} indexes already applied to {@code matrix}. */
    public record View(String matrix, int depth) {
    }

    private final Map<String, View> views = new HashMap<>();

    public RowViews(IrFunction function) {
        if (function.language() == Language.ZETARIANO) {
            return;
        }
        for (Quadruple q : function.body()) {
            boolean row = q.op().equals("=[]") && function.frame().typeOf(q.result()) instanceof ArrayType;
            if (row && onlyIndexed(q.result(), function)) {
                View base = views.get(q.arg1());
                views.put(q.result(), base == null ? new View(q.arg1(), 1) : new View(base.matrix(), base.depth() + 1));
            }
        }
    }

    private static boolean onlyIndexed(String row, IrFunction function) {
        for (Quadruple q : function.body()) {
            boolean usedInAnotherWay = switch (q.op()) {
                case "=[]" -> q.arg2().equals(row);
                case "[]=" -> q.arg1().equals(row) || q.arg2().equals(row);
                default -> q.arg1().equals(row) || q.arg2().equals(row) || q.result().equals(row);
            };
            if (usedInAnotherWay) {
                return false;
            }
        }
        return true;
    }

    /** The view a temporary stands for, or null if it holds a normal value. */
    public View of(String address) {
        return views.get(address);
    }
}
