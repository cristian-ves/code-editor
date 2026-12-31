package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.types.Type;
import java.util.Set;

/** Copies, arithmetic, comparisons and conversions between numbers. An integer division drops the decimals. */
final class ArithmeticTranslator implements QuadrupleTranslator {

    private static final Set<String> OPERATORS = Set.of("=", "+", "-", "*", "/", "%", "==", "!=", "<", ">", "<=", ">=",
            "neg", "!", "cast");
    private static final String DIVISION_ERROR = "native_error_division";

    @Override
    public boolean handles(Quadruple q, FunctionContext f) {
        return OPERATORS.contains(q.op());
    }

    @Override
    public void translate(Quadruple q, FunctionContext f) {
        String a = f.load(q.arg1());
        String value = switch (q.op()) {
            case "=" -> a;
            case "neg" -> f.out().compute("-" + a);
            case "!" -> f.out().compute("!" + a);
            case "cast" -> f.typeOf(q.result()) == Type.FLOTANTE ? a : f.out().compute("(int)" + a);
            case "/" -> divide(a, f.load(q.arg2()), f.typeOf(q.result()), f);
            case "%" -> remainder(a, f.load(q.arg2()), f.typeOf(q.result()), f);
            default -> f.out().compute(a + " " + q.op() + " " + f.load(q.arg2()));
        };
        f.store(q.result(), value);
    }

    private static String divide(String a, String b, Type type, FunctionContext f) {
        requireDivisor(b, f);
        return f.out().compute(type == Type.ENTERO ? "(int)" + a + " / (int)" + b : a + " / " + b);
    }

    private static String remainder(String a, String b, Type type, FunctionContext f) {
        requireDivisor(b, f);
        if (type == Type.ENTERO) {
            return f.out().compute("(int)" + a + " % (int)" + b);
        }
        String times = f.out().compute("(int)" + f.out().compute(a + " / " + b));
        return f.out().compute(a + " - " + f.out().compute(times + " * " + b));
    }

    /** A literal other than 0 needs no check. */
    private static void requireDivisor(String b, FunctionContext f) {
        if (!b.matches("[1-9].*")) {
            f.require(b + " != 0", DIVISION_ERROR);
        }
    }
}
