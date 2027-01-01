package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.layout.ValueWords;
import com.cunoc.contactoalien.compiler.types.Type;

/** Turns any value into a string, to join it to another one or to print it. */
final class TextValues {

    private TextValues() {
    }

    /** Leaves in a0 a string with the text of an operand. */
    static void load(String address, FrameContext f) {
        Type type = f.typeOf(address);
        if (type == Type.FLOTANTE) {
            f.loadDouble(address, "fa0");
            f.run("native_float_to_string");
        } else if (type == Type.BOOL) {
            choose(address, ValueWords.trueWord(f.language()), ValueWords.falseWord(f.language()), f);
        } else if (type == Type.NULO) {
            f.out().line("la a0, " + f.data().string("null"));
        } else if (type == Type.CADENA || type == Type.ENTERO || type == Type.CARACTER) {
            f.load(address, "a0");
            if (type != Type.CADENA) {
                f.run(type == Type.ENTERO ? "native_int_to_string" : "native_char_to_string");
            }
        } else {
            choose(address, "<" + type.name() + ">", "null", f);
        }
    }

    private static void choose(String address, String whenNotZero, String whenZero, FrameContext f) {
        String end = f.out().newLabel();
        f.load(address, "t0");
        f.out().line("la a0, " + f.data().string(whenZero));
        f.out().line("beqz t0, " + end);
        f.out().line("la a0, " + f.data().string(whenNotZero));
        f.out().label(end);
    }
}
