package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.layout.RowViews.View;
import com.cunoc.contactoalien.compiler.layout.UnsupportedCodeException;
import com.cunoc.contactoalien.compiler.riscv.ArrayReservation.Size;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import java.util.ArrayList;
import java.util.List;

/** Creates arrays and reads or writes their elements, checking every index. */
final class ArrayInstructions implements InstructionTranslator {

    private final StructCreators creators;
    private final RuntimeLibrary runtime;

    ArrayInstructions(StructCreators creators, RuntimeLibrary runtime) {
        this.creators = creators;
        this.runtime = runtime;
    }

    @Override
    public boolean handles(Quadruple q, FrameContext f) {
        return switch (q.op()) {
            case "newarr", "=[]", "[]=" -> true;
            default -> false;
        };
    }

    @Override
    public void translate(Quadruple q, FrameContext f) {
        switch (q.op()) {
            case "newarr" -> create(q, f);
            case "=[]" -> read(q, f);
            default -> write(q, f);
        }
    }

    private void create(Quadruple q, FrameContext f) {
        List<Size> sizes = new ArrayList<>();
        Type element = f.typeOf(q.result());
        for (String size : q.arg2().split(",")) {
            if (size.equals("?")) {
                throw new UnsupportedCodeException("no se conoce el tamaño del arreglo '" + q.result() + "'");
            }
            if (!Character.isDigit(size.charAt(0))) {
                f.load(size, "t0");
                f.require("bgez t0", "native_error_size");
            }
            sizes.add(register -> f.load(size, register));
            element = ((ArrayType) element).element();
        }
        new ArrayReservation(f.out(), runtime).allocate(sizes, creators.of(element, f.language(), f.out()));
        f.store(q.result(), "a0");
    }

    private void read(Quadruple q, FrameContext f) {
        int depth = select(q.arg1(), q.arg2(), f);
        Type type = f.typeOf(q.result());
        if (f.rows().of(q.result()) != null) {
            f.store(q.result(), "t1");
        } else if (isRow(type, f)) {
            describeRow(depth, (ArrayType) type, f);
            f.store(q.result(), "a0");
        } else {
            elementAddress(f);
            String register = Cells.isDouble(type) ? "ft0" : "t0";
            f.out().line(Cells.load(type) + " " + register + ", 0(t0)");
            f.store(q.result(), register);
        }
    }

    private static void write(Quadruple q, FrameContext f) {
        int depth = select(q.result(), q.arg2(), f);
        Type type = ((ArrayType) f.typeOf(q.result())).element();
        if (isRow(type, f)) {
            copyRow(depth, q.arg1(), (ArrayType) type, f);
        } else {
            elementAddress(f);
            String register = f.loadAs(type, q.arg1(), "t1", "ft0");
            f.out().line(Cells.store(type) + " " + register + ", 0(t0)");
        }
    }

    /** Whether an element with this type is a row inside a flattened matrix. */
    private static boolean isRow(Type element, FrameContext f) {
        return element instanceof ArrayType && f.language() != Language.ZETARIANO;
    }

    /**
     * Applies one more index, as i * c + j for m[i][j]. Leaves the array in t0 and the position, counted in elements
     * of its next dimension, in t1. Returns how many indexes have been applied.
     */
    private static int select(String base, String index, FrameContext f) {
        View view = f.rows().of(base);
        int depth = view == null ? 0 : view.depth();
        f.load(view == null ? base : view.matrix(), "t0");
        if (view == null) {
            f.requireNotNull("t0");
        }
        f.load(index, "t1");
        f.out().line("lw t2, " + sizeOffset(depth) + "(t0)");
        // Without sign, a negative index is larger than any size.
        String valid = f.out().newLabel();
        f.out().line("bltu t1, t2, " + valid);
        f.out().line("mv a0, t1");
        f.out().line("mv a1, t2");
        f.run("native_error_index");
        f.out().label(valid);
        if (view != null) {
            f.load(base, "t3");
            f.out().line("mul t3, t3, t2");
            f.out().line("add t1, t3, t1");
        }
        return depth + 1;
    }

    private static int sizeOffset(int dimension) {
        return (dimension + 1) * Cells.SIZE;
    }

    /** From the array in t0 and the position in t1 to the address of the element, in t0. */
    private static void elementAddress(FrameContext f) {
        f.out().line("lw t0, 0(t0)");
        f.out().line("slli t1, t1, " + Cells.SHIFT);
        f.out().line("add t0, t0, t1");
    }

    /** A new array that shares its data with the row. */
    private void describeRow(int depth, ArrayType row, FrameContext f) {
        f.out().line("mv s3, t0");
        List<Size> sizes = new ArrayList<>();
        for (int i = 0; i < row.dimensions(); i++) {
            int offset = sizeOffset(depth + i);
            sizes.add(register -> f.out().line("lw " + register + ", " + offset + "(s3)"));
            f.out().line("lw t2, " + offset + "(t0)");
            f.out().line("mul t1, t1, t2");
        }
        elementAddress(f);
        f.out().line("mv s4, t0");
        new ArrayReservation(f.out(), runtime).describe(sizes);
    }

    /** Assigning a row copies its elements, because the matrix has no place for a reference. */
    private static void copyRow(int depth, String source, ArrayType row, FrameContext f) {
        f.load(source, "t4");
        f.requireNotNull("t4");
        f.out().line("li a2, 1");
        for (int i = 0; i < row.dimensions(); i++) {
            f.out().line("lw t2, " + sizeOffset(depth + i) + "(t0)");
            f.out().line("lw t3, " + sizeOffset(i) + "(t4)");
            f.require("beq t2, t3", "native_error_size");
            f.out().line("mul a2, a2, t2");
        }
        f.out().line("mul t1, t1, a2");
        elementAddress(f);
        f.out().line("mv a0, t0");
        f.out().line("lw a1, 0(t4)");
        f.run("native_copy");
    }
}
