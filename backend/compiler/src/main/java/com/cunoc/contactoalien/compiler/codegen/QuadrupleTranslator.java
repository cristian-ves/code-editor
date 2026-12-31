package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.Quadruple;

/** Translates one family of quadruples to C. */
interface QuadrupleTranslator {

    /** Whether this family includes {@code q}, by its operator and, if needed, the types of its operands. */
    boolean handles(Quadruple q, FunctionContext f);

    void translate(Quadruple q, FunctionContext f);
}
