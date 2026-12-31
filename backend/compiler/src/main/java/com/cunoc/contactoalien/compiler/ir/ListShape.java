package com.cunoc.contactoalien.compiler.ir;

import com.cunoc.contactoalien.compiler.ast.Node.Expr;
import com.cunoc.contactoalien.compiler.ast.Node.ListLiteral;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import java.util.ArrayList;
import java.util.List;

/** Sizes of the array a { ... } list needs: the declared ones and, for those unknown, the ones the list has. */
final class ListShape {

    /** Written instead of a size that cannot be known. */
    static final String UNKNOWN = "?";

    private ListShape() {
    }

    /** One size per dimension of {@code type}, e.g. [2, 3]. */
    static List<String> of(ArrayType type, ListLiteral list) {
        List<String> sizes = new ArrayList<>();
        List<Expr> level = List.of(list);
        for (int declared : type.sizes()) {
            int longest = -1;
            List<Expr> next = new ArrayList<>();
            for (Expr e : level) {
                if (e instanceof ListLiteral inner) {
                    longest = Math.max(longest, inner.elements().size());
                    next.addAll(inner.elements());
                }
            }
            int size = declared != ArrayType.UNKNOWN_SIZE ? declared : longest;
            sizes.add(size < 0 ? UNKNOWN : String.valueOf(size));
            level = next;
        }
        return sizes;
    }

    /** The declared sizes, or an empty list when some of them is unknown. */
    static List<String> declared(Type type) {
        if (!(type instanceof ArrayType array) || array.sizes().contains(ArrayType.UNKNOWN_SIZE)) {
            return List.of();
        }
        return array.sizes().stream().map(String::valueOf).toList();
    }
}
