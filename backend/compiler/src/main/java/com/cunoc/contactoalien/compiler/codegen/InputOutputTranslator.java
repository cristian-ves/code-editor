package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.layout.ValueWords;
import com.cunoc.contactoalien.compiler.types.Type;

/** Printing and reading, by the type of the value. Each read takes one line of the input. */
final class InputOutputTranslator implements QuadrupleTranslator {

    private static final String NEW_LINE = "\"\\n\"";

    @Override
    public boolean handles(Quadruple q, FunctionContext f) {
        return q.op().equals("print") || q.op().equals("read");
    }

    @Override
    public void translate(Quadruple q, FunctionContext f) {
        if (q.op().equals("read")) {
            f.store(q.result(), read(f.typeOf(q.result()), f));
        } else {
            print(q, f);
        }
    }

    private static String read(Type type, FunctionContext f) {
        if (type == Type.ENTERO || type == Type.FLOTANTE) {
            return f.calls().get("native_read_number", type == Type.FLOTANTE ? "1" : "0");
        }
        if (type == Type.CARACTER) {
            return f.calls().get("native_read_char");
        }
        return type == Type.BOOL ? readBool(f) : f.calls().get("native_read_line");
    }

    /** Accepts only the two words of the language. */
    private static String readBool(FunctionContext f) {
        String line = f.calls().get("native_read_line");
        String result = f.calls().get("native_compare_strings", line,
                f.strings().addressOf(ValueWords.trueWord(f.language())));
        String end = f.out().newLabel();
        f.out().jumpIf(result + " == 1", end);
        String isFalse = f.calls().get("native_compare_strings", line,
                f.strings().addressOf(ValueWords.falseWord(f.language())));
        f.require(isFalse + " == 1", "native_error_input");
        f.out().label(end);
        return result;
    }

    private static void print(Quadruple q, FunctionContext f) {
        Type type = f.typeOf(q.arg1());
        if (q.arg1().equals(NEW_LINE)) {
            f.out().line("printf(\"%c\", 10);");
        } else if (type == Type.ENTERO) {
            f.out().line("printf(\"%d\", (int)" + f.load(q.arg1()) + ");");
        } else if (type == Type.FLOTANTE) {
            f.calls().run("native_print_float", f.load(q.arg1()));
        } else if (type == Type.CARACTER) {
            f.calls().run("native_print_char", f.load(q.arg1()));
        } else if (type == Type.CADENA) {
            f.calls().run("native_print_string", f.load(q.arg1()));
        } else {
            f.calls().run("native_print_string", ValueText.addressOf(type, f.load(q.arg1()), f));
        }
    }
}
