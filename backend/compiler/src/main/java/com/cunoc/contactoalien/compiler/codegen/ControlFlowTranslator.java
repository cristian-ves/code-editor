package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.Quadruple;

/** Labels and jumps. The labels keep the names they have in the quadruples. */
final class ControlFlowTranslator implements QuadrupleTranslator {

    @Override
    public boolean handles(Quadruple q, FunctionContext f) {
        return switch (q.op()) {
            case "label", "goto", "if", "ifFalse" -> true;
            default -> false;
        };
    }

    @Override
    public void translate(Quadruple q, FunctionContext f) {
        switch (q.op()) {
            case "label" -> f.out().label(q.result());
            case "goto" -> f.out().jump(q.result());
            case "if" -> f.out().jumpIf(f.load(q.arg1()) + " != 0", q.result());
            default -> f.out().jumpIf(f.load(q.arg1()) + " == 0", q.result());
        }
    }
}
