package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.Quadruple;

/** Translates a family of quadruples to instructions. */
interface InstructionTranslator {

    boolean handles(Quadruple q, FrameContext f);

    void translate(Quadruple q, FrameContext f);
}
