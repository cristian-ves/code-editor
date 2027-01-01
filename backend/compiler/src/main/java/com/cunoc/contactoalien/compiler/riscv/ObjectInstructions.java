package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.layout.HeapLayout;
import com.cunoc.contactoalien.compiler.layout.MatrixRules;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.StructType;

/** Creates structs, reads and writes fields and attributes, and gives variables their first value. */
final class ObjectInstructions implements InstructionTranslator {

    private final StructCreators creators;

    ObjectInstructions(StructCreators creators) {
        this.creators = creators;
    }

    @Override
    public boolean handles(Quadruple q, FrameContext f) {
        return switch (q.op()) {
            case "newstruct", "get", "set", "default" -> true;
            default -> false;
        };
    }

    @Override
    public void translate(Quadruple q, FrameContext f) {
        switch (q.op()) {
            case "newstruct" -> {
                creators.create((StructType) f.typeOf(q.result()), f.out());
                f.store(q.result(), "a0");
            }
            case "get" -> {
                MatrixRules.checkRead(q, f.function());
                Type type = f.typeOf(q.result());
                String register = Cells.isDouble(type) ? "ft0" : "t0";
                int offset = owner(q.arg1(), q.arg2(), f);
                f.out().access(Cells.load(type), register, offset, "t0");
                f.store(q.result(), register);
            }
            case "set" -> {
                Type type = HeapLayout.typeOf(f.typeOf(q.result()), q.arg2());
                int offset = owner(q.result(), q.arg2(), f);
                String register = f.loadAs(type, q.arg1(), "t1", "ft0");
                f.out().access(Cells.store(type), register, offset, "t0");
            }
            default -> first(q.result(), f);
        }
    }

    /** Leaves the struct or object in t0 and returns the bytes up to its field. */
    private static int owner(String owner, String field, FrameContext f) {
        f.load(owner, "t0");
        if (!owner.equals("this")) {
            f.requireNotNull("t0");
        }
        return HeapLayout.offsetOf(f.typeOf(owner), field) * Cells.SIZE;
    }

    private static void first(String variable, FrameContext f) {
        Type type = f.typeOf(variable);
        if (Cells.isDouble(type)) {
            f.out().line("fcvt.d.w ft0, zero");
            f.store(variable, "ft0");
            return;
        }
        boolean emptyString = type == Type.CADENA && f.language() != Language.ZETARIANO;
        f.out().line(emptyString ? "la t0, " + f.data().string("") : "li t0, 0");
        f.store(variable, "t0");
    }
}
