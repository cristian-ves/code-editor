package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.types.Type;

/** Joining strings with any other value, and comparing the content of two strings. */
final class StringTranslator implements QuadrupleTranslator {

    @Override
    public boolean handles(Quadruple q, FunctionContext f) {
        return switch (q.op()) {
            case "+" -> f.typeOf(q.result()) == Type.CADENA;
            // Compared with null, only the addresses matter.
            case "==", "!=" -> f.typeOf(q.arg1()) == Type.CADENA && f.typeOf(q.arg2()) == Type.CADENA;
            default -> false;
        };
    }

    @Override
    public void translate(Quadruple q, FunctionContext f) {
        String value;
        if (q.op().equals("+")) {
            String left = toText(q.arg1(), f);
            value = f.calls().get("native_concat", left, toText(q.arg2(), f));
        } else {
            value = f.calls().get("native_compare_strings", f.load(q.arg1()), f.load(q.arg2()));
            if (q.op().equals("!=")) {
                value = f.out().compute("!" + value);
            }
        }
        f.store(q.result(), value);
    }

    /** Address of a string with the text of an operand. */
    private static String toText(String address, FunctionContext f) {
        Type type = f.typeOf(address);
        String value = f.load(address);
        if (type == Type.CADENA) {
            return value;
        }
        if (type == Type.ENTERO) {
            return f.calls().get("native_int_to_string", value);
        }
        if (type == Type.FLOTANTE) {
            return f.calls().get("native_float_to_string", value);
        }
        if (type == Type.CARACTER) {
            return f.calls().get("native_char_to_string", value);
        }
        return ValueText.addressOf(type, value, f);
    }
}
