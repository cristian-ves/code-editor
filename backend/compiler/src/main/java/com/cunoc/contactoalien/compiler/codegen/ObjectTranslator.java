package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.layout.HeapLayout;
import com.cunoc.contactoalien.compiler.layout.MatrixRules;
import com.cunoc.contactoalien.compiler.types.Type.StructType;

/** Creates structs and reads or writes the fields of structs and the attributes of objects. */
final class ObjectTranslator implements QuadrupleTranslator {

    private final InitialValues initialValues;

    ObjectTranslator(InitialValues initialValues) {
        this.initialValues = initialValues;
    }

    @Override
    public boolean handles(Quadruple q, FunctionContext f) {
        return switch (q.op()) {
            case "newstruct", "get", "set" -> true;
            default -> false;
        };
    }

    @Override
    public void translate(Quadruple q, FunctionContext f) {
        switch (q.op()) {
            case "newstruct" ->
                    f.store(q.result(), initialValues.create((StructType) f.typeOf(q.result()), f.calls()));
            case "get" -> {
                MatrixRules.checkRead(q, f.function());
                f.store(q.result(), f.out().compute(field(q.arg1(), q.arg2(), f)));
            }
            default -> {
                String target = field(q.result(), q.arg2(), f);
                f.out().assign(target, f.load(q.arg1()));
            }
        }
    }

    private static String field(String owner, String name, FunctionContext f) {
        String reference = f.load(owner);
        if (!owner.equals("this")) {
            f.requireNotNull(reference);
        }
        int offset = HeapLayout.offsetOf(f.typeOf(owner), name);
        return "heap[(int)" + (offset == 0 ? reference : f.out().compute(reference + " + " + offset)) + "]";
    }
}
