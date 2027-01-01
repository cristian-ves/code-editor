package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.types.Type;

/** Joining strings with any other value, and comparing the content of two strings. */
final class StringInstructions implements InstructionTranslator {

    @Override
    public boolean handles(Quadruple q, FrameContext f) {
        return switch (q.op()) {
            case "+" -> f.typeOf(q.result()) == Type.CADENA;
            // Compared with null, only the addresses matter.
            case "==", "!=" -> f.typeOf(q.arg1()) == Type.CADENA && f.typeOf(q.arg2()) == Type.CADENA;
            default -> false;
        };
    }

    @Override
    public void translate(Quadruple q, FrameContext f) {
        if (q.op().equals("+")) {
            TextValues.load(q.arg1(), f);
            f.out().line("mv s3, a0");
            TextValues.load(q.arg2(), f);
            f.out().line("mv a1, a0");
            f.out().line("mv a0, s3");
            f.run("native_concat");
        } else {
            f.load(q.arg1(), "a0");
            f.load(q.arg2(), "a1");
            f.run("native_compare_strings");
            if (q.op().equals("!=")) {
                f.out().line("seqz a0, a0");
            }
        }
        f.store(q.result(), "a0");
    }
}
