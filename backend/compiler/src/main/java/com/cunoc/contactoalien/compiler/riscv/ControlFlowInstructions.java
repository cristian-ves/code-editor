package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.Quadruple;

/** Labels and jumps. The labels keep the names they have in the quadruples. */
final class ControlFlowInstructions implements InstructionTranslator {

    @Override
    public boolean handles(Quadruple q, FrameContext f) {
        return switch (q.op()) {
            case "label", "goto", "if", "ifFalse" -> true;
            default -> false;
        };
    }

    @Override
    public void translate(Quadruple q, FrameContext f) {
        switch (q.op()) {
            case "label" -> f.out().label(q.result());
            case "goto" -> f.out().jump(q.result());
            default -> {
                f.load(q.arg1(), "t0");
                f.out().unless(q.op().equals("if") ? "beqz t0" : "bnez t0", q.result());
            }
        }
    }
}
