package com.cunoc.contactoalien.compiler.riscv;

/** Joins the parts of the .s file: data, main, functions, struct creators and native functions. */
final class AsmFileAssembler {

    /** Where RARS places the heap. The data of a large program could go beyond it. */
    private static final String HEAP_START = "0x10040000";
    private static final String HEAP_END = "0x10400000";

    private AsmFileAssembler() {
    }

    static String assemble(String data, String main, String functions, String creators, String natives) {
        return data
                + "\n.text\n.globl main\nmain:\n"
                + "    andi sp, sp, -16\n"
                + "    li s1, " + HEAP_START + "\n"
                + "    la t0, data_end\n"
                + "    bleu t0, s1, main_1\n"
                + "    mv s1, t0\n"
                + "main_1:\n"
                + "    li s2, " + HEAP_END + "\n"
                + main
                + functions
                + (creators.isEmpty() ? "" : "\n" + creators)
                + "\n" + natives
                + "\n.data\n.align 3\ndata_end: .space 8\n";
    }
}
