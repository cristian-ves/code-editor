package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.Type.ClassType;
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
                requireKnownMatrix(q, f);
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

    /** Only Zetariano can index the matrix of an object: the other languages expect it flattened. */
    private static void requireKnownMatrix(Quadruple q, FunctionContext f) {
        Type type = f.typeOf(q.result());
        if (type instanceof ArrayType a && a.dimensions() > 1 && f.typeOf(q.arg1()) instanceof ClassType
                && f.language() != Language.ZETARIANO) {
            throw new UnsupportedCodeException("'" + q.arg2() + "' es una matriz de Zetariano usada en otro lenguaje");
        }
    }
}
