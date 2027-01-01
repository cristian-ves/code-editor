package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.layout.ValueWords;
import com.cunoc.contactoalien.compiler.types.Type;

/** Printing and reading, by the type of the value. Each read takes one line of the input. */
final class InputOutputInstructions implements InstructionTranslator {

    private static final String NEW_LINE = "\"\\n\"";

    @Override
    public boolean handles(Quadruple q, FrameContext f) {
        return q.op().equals("print") || q.op().equals("read");
    }

    @Override
    public void translate(Quadruple q, FrameContext f) {
        if (q.op().equals("read")) {
            Type type = f.typeOf(q.result());
            read(type, f);
            f.store(q.result(), Cells.result(type));
        } else {
            print(q.arg1(), f);
        }
    }

    private static void read(Type type, FrameContext f) {
        if (type == Type.ENTERO) {
            f.run("native_read_int");
        } else if (type == Type.FLOTANTE) {
            f.out().line("li a0, 1");
            f.run("native_read_number");
        } else if (type == Type.CARACTER) {
            f.run("native_read_char");
        } else {
            f.run("native_read_line");
            if (type == Type.BOOL) {
                readBool(f);
            }
        }
    }

    /** Accepts only the two words of the language. */
    private static void readBool(FrameContext f) {
        String end = f.out().newLabel();
        f.out().line("mv s3, a0");
        f.out().line("la a1, " + f.data().string(ValueWords.trueWord(f.language())));
        f.run("native_compare_strings");
        f.out().line("bnez a0, " + end);
        f.out().line("mv a0, s3");
        f.out().line("la a1, " + f.data().string(ValueWords.falseWord(f.language())));
        f.run("native_compare_strings");
        f.require("bnez a0", "native_error_input");
        f.out().line("li a0, 0");
        f.out().label(end);
    }

    private static void print(String address, FrameContext f) {
        Type type = f.typeOf(address);
        if (address.equals(NEW_LINE)) {
            f.out().line("li a0, 10");
            f.run("native_put");
        } else if (type == Type.FLOTANTE) {
            f.loadDouble(address, "fa0");
            f.run("native_print_float");
        } else if (type == Type.ENTERO || type == Type.CARACTER) {
            f.load(address, "a0");
            f.run(type == Type.ENTERO ? "native_print_int" : "native_print_char");
        } else {
            TextValues.load(address, f);
            f.run("native_print_string");
        }
    }
}
