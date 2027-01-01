package com.cunoc.contactoalien.compiler.riscv;

import java.util.List;

/**
 * Reserves arrays. The block has the address of the data, the size of each dimension and then the data, by rows and
 * without gaps: the same positions as in C.
 */
final class ArrayReservation {

    /** Loads the size of a dimension in a register. */
    interface Size {
        void load(String register);
    }

    private final AsmWriter out;
    private final RuntimeLibrary runtime;

    ArrayReservation(AsmWriter out, RuntimeLibrary runtime) {
        this.out = out;
        this.runtime = runtime;
    }

    /**
     * Leaves the address of a new array in a0.
     *
     * @param fill writes the first content of one element; null when it is 0, as every new position of the heap
     */
    void allocate(List<Size> sizes, FirstValue fill) {
        int header = sizes.size() + 1;
        loadTotal(sizes);
        out.line("addi a0, t0, " + header);
        call("native_alloc");
        out.line("addi t1, a0, " + header * Cells.SIZE);
        writeHeader(sizes);
        if (fill != null) {
            loadTotal(sizes);
            fill(fill);
        }
    }

    /** A new array in a0 over data that already exists, whose address is in s4, such as a row of a matrix. */
    void describe(List<Size> sizes) {
        out.line("li a0, " + (sizes.size() + 1));
        call("native_alloc");
        out.line("mv t1, s4");
        writeHeader(sizes);
    }

    /** Elements in t0. A product of more than 32 bits can never fit in the heap. */
    private void loadTotal(List<Size> sizes) {
        sizes.get(0).load("t0");
        for (Size size : sizes.subList(1, sizes.size())) {
            size.load("t1");
            out.line("mulhu t2, t0, t1");
            String fits = out.newLabel();
            out.line("beqz t2, " + fits);
            call("native_error_heap");
            out.label(fits);
            out.line("mul t0, t0, t1");
        }
    }

    /** The address of the data is in t1. */
    private void writeHeader(List<Size> sizes) {
        out.line("sw t1, 0(a0)");
        for (int i = 0; i < sizes.size(); i++) {
            sizes.get(i).load("t2");
            out.line("sw t2, " + (i + 1) * Cells.SIZE + "(a0)");
        }
    }

    /** The array, the next element and the elements left are kept in the stack: a value can be another array. */
    private void fill(FirstValue value) {
        String start = out.newLabel();
        String end = out.newLabel();
        out.line("addi sp, sp, -16");
        out.line("sw a0, 0(sp)");
        out.line("lw t1, 0(a0)");
        out.line("sw t1, 4(sp)");
        out.line("sw t0, 8(sp)");
        out.label(start);
        out.line("lw t0, 8(sp)");
        out.unless("bnez t0", end);
        out.line("addi t0, t0, -1");
        out.line("sw t0, 8(sp)");
        value.write();
        out.line("lw t1, 4(sp)");
        out.line("sw a0, 0(t1)");
        out.line("addi t1, t1, " + Cells.SIZE);
        out.line("sw t1, 4(sp)");
        out.jump(start);
        out.label(end);
        out.line("lw a0, 0(sp)");
        out.line("addi sp, sp, 16");
    }

    private void call(String nativeName) {
        runtime.use(nativeName);
        out.call(nativeName);
    }
}
