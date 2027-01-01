package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.types.Type;
import java.util.Set;

/**
 * Copies, arithmetic, comparisons and conversions between numbers. Every value is a double in C; the type of the
 * result tells how to operate: an entero has 32 bits and drops the decimals, a caracter is the code of a character and
 * a bool is 0 or 1.
 */
final class ArithmeticTranslator implements QuadrupleTranslator {

    private static final Set<String> ARITHMETIC = Set.of("+", "-", "*", "/", "%", "neg");
    private static final Set<String> COMPARISONS = Set.of("==", "!=", "<", ">", "<=", ">=");
    private static final Set<String> OTHERS = Set.of("=", "!", "cast");
    private static final String DIVISION_ERROR = "native_error_division";
    /** Keeps the code of a character positive and with four bytes at most in UTF-8. */
    private static final int CHARACTER_MASK = 0x1FFFFF;

    @Override
    public boolean handles(Quadruple q, FunctionContext f) {
        return ARITHMETIC.contains(q.op()) || COMPARISONS.contains(q.op()) || OTHERS.contains(q.op());
    }

    @Override
    public void translate(Quadruple q, FunctionContext f) {
        String a = f.load(q.arg1());
        String value = switch (q.op()) {
            case "=" -> a;
            case "!" -> f.out().compute("!" + a);
            case "cast" -> convert(a, f.typeOf(q.arg1()), f.typeOf(q.result()), f);
            case "neg" -> f.out().compute(f.typeOf(q.result()) == Type.FLOTANTE ? "-" + a : "-(int)" + a);
            default -> {
                String b = f.load(q.arg2());
                yield COMPARISONS.contains(q.op()) ? f.out().compute(a + " " + q.op() + " " + b)
                        : operate(a, q.op(), b, f.typeOf(q.result()), f);
            }
        };
        f.store(q.result(), value);
    }

    private static String operate(String a, String op, String b, Type type, FunctionContext f) {
        boolean divides = op.equals("/") || op.equals("%");
        if (divides) {
            requireDivisor(b, f);
        }
        if (type == Type.FLOTANTE) {
            return op.equals("%") ? remainder(a, b, f) : f.out().compute(a + " " + op + " " + b);
        }
        String result = divides && !isPositive(b) ? divideBySigned(a, op, b, f)
                : f.out().compute("(int)" + a + " " + op + " (int)" + b);
        if (type == Type.CARACTER) {
            return f.out().compute("(int)" + result + " & " + CHARACTER_MASK);
        }
        return type == Type.BOOL ? f.out().compute(result + " != 0") : result;
    }

    /** Dividing the smallest entero by -1 stops a C program; here it overflows, as the other operations do. */
    private static String divideBySigned(String a, String op, String b, FunctionContext f) {
        String result = f.out().compute(op.equals("/") ? "-(int)" + a : "0");
        String end = f.out().newLabel();
        f.out().jumpIf(b + " == -1", end);
        f.out().assign(result, "(int)" + a + " " + op + " (int)" + b);
        f.out().label(end);
        return result;
    }

    private static String remainder(String a, String b, FunctionContext f) {
        String times = f.calls().get("native_truncate", f.out().compute(a + " / " + b));
        return f.out().compute(a + " - " + f.out().compute(times + " * " + b));
    }

    private static String convert(String a, Type from, Type to, FunctionContext f) {
        String value = from == Type.FLOTANTE && to != Type.FLOTANTE ? f.calls().get("native_to_int", a) : a;
        return to == Type.CARACTER ? f.out().compute("(int)" + value + " & " + CHARACTER_MASK) : value;
    }

    /** A literal other than 0. */
    private static boolean isPositive(String b) {
        return b.matches("[0-9.]*[1-9][0-9.]*");
    }

    private static void requireDivisor(String b, FunctionContext f) {
        if (!isPositive(b)) {
            f.require(b + " != 0", DIVISION_ERROR);
        }
    }
}
