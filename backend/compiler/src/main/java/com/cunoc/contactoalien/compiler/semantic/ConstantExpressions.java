package com.cunoc.contactoalien.compiler.semantic;

import com.cunoc.contactoalien.compiler.ast.Node.Binary;
import com.cunoc.contactoalien.compiler.ast.Node.Expr;
import com.cunoc.contactoalien.compiler.ast.Node.Literal;
import com.cunoc.contactoalien.compiler.ast.Node.Unary;
import java.math.BigInteger;

/** Integer expressions whose value is known when compiling: literals and the arithmetic between them. */
final class ConstantExpressions {

    private ConstantExpressions() {
    }

    /** Value of the expression, or null if it is not an integer constant (or divides by zero). */
    static BigInteger valueOf(Expr e) {
        if (e instanceof Literal literal) {
            return literal.kind() == Literal.Kind.ENTERO ? new BigInteger(literal.text()) : null;
        }
        if (e instanceof Unary u) {
            BigInteger operand = valueOf(u.operand());
            return operand == null ? null : switch (u.op()) {
                case NEGATIVO -> operand.negate();
                case POSITIVO -> operand;
                default -> null;
            };
        }
        return e instanceof Binary b ? operate(b.op(), valueOf(b.left()), valueOf(b.right())) : null;
    }

    private static BigInteger operate(Binary.Op op, BigInteger left, BigInteger right) {
        if (left == null || right == null) {
            return null;
        }
        boolean byZero = right.signum() == 0;
        return switch (op) {
            case SUMA -> left.add(right);
            case RESTA -> left.subtract(right);
            case MULTIPLICACION -> left.multiply(right);
            case DIVISION -> byZero ? null : left.divide(right);
            case MODULO -> byZero ? null : left.remainder(right);
            default -> null;
        };
    }

    /** Whether the value fits in an entero, which has 32 bits. */
    static boolean inRange(BigInteger value) {
        return value.bitLength() < Integer.SIZE;
    }
}
