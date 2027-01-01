package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.types.Type;

/**
 * Every position of the stack, of an array and of an object has 8 bytes, so the positions are the same as in C. A
 * flotante uses all of them; any other value uses the first 4.
 */
final class Cells {

    static final int SIZE = 8;
    /** Bits to shift to go from positions to bytes. */
    static final int SHIFT = 3;

    private Cells() {
    }

    static boolean isDouble(Type type) {
        return type == Type.FLOTANTE;
    }

    static String load(Type type) {
        return isDouble(type) ? "fld" : "lw";
    }

    static String store(Type type) {
        return isDouble(type) ? "fsd" : "sw";
    }

    /** Register where a function or a native function leaves a value. */
    static String result(Type type) {
        return isDouble(type) ? "fa0" : "a0";
    }
}
