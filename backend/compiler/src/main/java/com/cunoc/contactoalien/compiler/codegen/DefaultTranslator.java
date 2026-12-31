package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Type;

/** First value of a variable declared without one. */
final class DefaultTranslator implements QuadrupleTranslator {

    @Override
    public boolean handles(Quadruple q, FunctionContext f) {
        return q.op().equals("default");
    }

    @Override
    public void translate(Quadruple q, FunctionContext f) {
        f.store(q.result(), valueOf(f.typeOf(q.result()), f.language()));
    }

    /** 0 is also false and null. A string is empty in Y and Pig Latin, and null in Zetariano. */
    static String valueOf(Type type, Language language) {
        boolean emptyString = type == Type.CADENA && language != Language.ZETARIANO;
        return emptyString ? String.valueOf(StringPool.EMPTY) : "0";
    }
}
