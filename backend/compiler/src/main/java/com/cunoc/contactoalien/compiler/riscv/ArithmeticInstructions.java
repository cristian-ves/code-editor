package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.types.Type;
import java.util.Map;

/**
 * Copies, arithmetic, comparisons and conversions between numbers. The type of the result tells whether to use the
 * integer instructions or the ones of the D extension.
 */
final class ArithmeticInstructions implements InstructionTranslator {

    private static final Map<String, String> ARITHMETIC =
            Map.of("+", "add", "-", "sub", "*", "mul", "/", "div", "%", "rem");
    /** Keeps the code of a character positive and with four bytes at most in UTF-8. */
    private static final int CHARACTER_MASK = 0x1FFFFF;

    @Override
    public boolean handles(Quadruple q, FrameContext f) {
        return switch (q.op()) {
            case "=", "!", "neg", "cast", "==", "!=", "<", ">", "<=", ">=" -> true;
            default -> ARITHMETIC.containsKey(q.op());
        };
    }

    @Override
    public void translate(Quadruple q, FrameContext f) {
        Type type = f.typeOf(q.result());
        switch (q.op()) {
            case "=" -> f.store(q.result(), f.loadAs(type, q.arg1(), "t0", "ft0"));
            case "!" -> {
                f.load(q.arg1(), "t0");
                f.out().line("seqz t0, t0");
                f.store(q.result(), "t0");
            }
            case "neg" -> {
                String register = f.loadAs(type, q.arg1(), "t0", "ft0");
                f.out().line((Cells.isDouble(type) ? "fneg.d " : "neg ") + register + ", " + register);
                f.store(q.result(), register);
            }
            case "cast" -> cast(q, type, f);
            case "+", "-", "*", "/", "%" -> {
                if (Cells.isDouble(type)) {
                    operateDoubles(q, f);
                } else {
                    operateIntegers(q, type, f);
                }
            }
            default -> compare(q, f);
        }
    }

    private static void operateIntegers(Quadruple q, Type type, FrameContext f) {
        f.load(q.arg1(), "t0");
        f.load(q.arg2(), "t1");
        if (q.op().equals("/") || q.op().equals("%")) {
            f.require("bnez t1", "native_error_division");
        }
        f.out().line(ARITHMETIC.get(q.op()) + " t0, t0, t1");
        if (type == Type.CARACTER) {
            keepCharacter(f);
        } else if (type == Type.BOOL) {
            f.out().line("snez t0, t0");
        }
        f.store(q.result(), "t0");
    }

    private static void operateDoubles(Quadruple q, FrameContext f) {
        boolean remainder = q.op().equals("%");
        f.loadDouble(q.arg1(), "ft0");
        f.loadDouble(q.arg2(), "ft1");
        if (q.op().equals("/") || remainder) {
            f.out().line("fcvt.d.w ft2, zero");
            f.out().line("feq.d t0, ft1, ft2");
            f.require("beqz t0", "native_error_division");
        }
        if (remainder) {
            // a - truncate(a / b) * b; the native function does not change ft0 and ft1.
            f.out().line("fdiv.d fa0, ft0, ft1");
            f.run("native_truncate");
            f.out().line("fmul.d fa0, fa0, ft1");
            f.out().line("fsub.d ft0, ft0, fa0");
        } else {
            f.out().line("f" + ARITHMETIC.get(q.op()) + ".d ft0, ft0, ft1");
        }
        f.store(q.result(), "ft0");
    }

    private static void compare(Quadruple q, FrameContext f) {
        if (Cells.isDouble(f.typeOf(q.arg1())) || Cells.isDouble(f.typeOf(q.arg2()))) {
            f.loadDouble(q.arg1(), "ft0");
            f.loadDouble(q.arg2(), "ft1");
            f.out().line(switch (q.op()) {
                case "<" -> "flt.d t0, ft0, ft1";
                case ">" -> "flt.d t0, ft1, ft0";
                case "<=" -> "fle.d t0, ft0, ft1";
                case ">=" -> "fle.d t0, ft1, ft0";
                default -> "feq.d t0, ft0, ft1";
            });
            if (q.op().equals("!=")) {
                f.out().line("seqz t0, t0");
            }
        } else {
            f.load(q.arg1(), "t0");
            f.load(q.arg2(), "t1");
            switch (q.op()) {
                case "<" -> f.out().line("slt t0, t0, t1");
                case ">" -> f.out().line("slt t0, t1, t0");
                case "<=" -> negated("slt t0, t1, t0", f);
                case ">=" -> negated("slt t0, t0, t1", f);
                default -> {
                    f.out().line("sub t0, t0, t1");
                    f.out().line((q.op().equals("==") ? "seqz" : "snez") + " t0, t0");
                }
            }
        }
        f.store(q.result(), "t0");
    }

    private static void negated(String comparison, FrameContext f) {
        f.out().line(comparison);
        f.out().line("xori t0, t0, 1");
    }

    private static void cast(Quadruple q, Type type, FrameContext f) {
        if (Cells.isDouble(type)) {
            f.loadDouble(q.arg1(), "ft0");
            f.store(q.result(), "ft0");
            return;
        }
        if (Cells.isDouble(f.typeOf(q.arg1()))) {
            f.loadDouble(q.arg1(), "ft0");
            f.out().line("fcvt.w.d t0, ft0, rtz");
        } else {
            f.load(q.arg1(), "t0");
        }
        if (type == Type.CARACTER) {
            keepCharacter(f);
        }
        f.store(q.result(), "t0");
    }

    private static void keepCharacter(FrameContext f) {
        f.out().line("li t1, " + CHARACTER_MASK);
        f.out().line("and t0, t0, t1");
    }
}
