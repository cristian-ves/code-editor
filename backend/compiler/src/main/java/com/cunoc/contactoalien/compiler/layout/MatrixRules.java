package com.cunoc.contactoalien.compiler.layout;

import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import java.util.ArrayList;
import java.util.List;

/**
 * Zetariano keeps a matrix as an array of arrays and the other languages flatten it, so a matrix cannot go from one
 * to the other.
 */
public final class MatrixRules {

    private MatrixRules() {
    }

    /** @throws UnsupportedCodeException if the call passes or returns a matrix of the other kind */
    public static void checkCall(IrFunction caller, IrFunction called) {
        boolean sameLayout =
                (called.language() == Language.ZETARIANO) == (caller.language() == Language.ZETARIANO);
        List<Type> types = new ArrayList<>(called.params().stream().map(called.frame()::typeOf).toList());
        types.add(called.returns());
        if (!sameLayout && types.stream().anyMatch(MatrixRules::isMatrix)) {
            throw new UnsupportedCodeException("'" + called.name()
                    + "' intercambia una matriz de Zetariano con otro lenguaje");
        }
    }

    /** @throws UnsupportedCodeException if a {@code get} reads a matrix of an object from another language */
    public static void checkRead(Quadruple get, IrFunction function) {
        if (isMatrix(function.frame().typeOf(get.result())) && function.language() != Language.ZETARIANO
                && function.frame().typeOf(get.arg1()) instanceof ClassType) {
            throw new UnsupportedCodeException("'" + get.arg2() + "' es una matriz de Zetariano usada en otro lenguaje");
        }
    }

    private static boolean isMatrix(Type type) {
        return type instanceof ArrayType array && array.dimensions() > 1;
    }
}
