package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.layout.ValueWords;
import com.cunoc.contactoalien.compiler.types.Type;

/** Fixed texts that stand for a value when it is printed or joined to a string. */
final class ValueText {

    private ValueText() {
    }

    /** Address of the text of a bool, a null, or a value whose content is not shown, such as {@code <Persona>}. */
    static String addressOf(Type type, String value, FunctionContext f) {
        if (type == Type.BOOL) {
            return choose(value, ValueWords.trueWord(f.language()), ValueWords.falseWord(f.language()), f);
        }
        return type == Type.NULO ? f.strings().addressOf("null") : choose(value, "<" + type.name() + ">", "null", f);
    }

    private static String choose(String value, String whenNotZero, String whenZero, FunctionContext f) {
        String text = f.out().compute(f.strings().addressOf(whenZero));
        String end = f.out().newLabel();
        f.out().jumpIf(value + " == 0", end);
        f.out().assign(text, f.strings().addressOf(whenNotZero));
        f.out().label(end);
        return text;
    }
}
