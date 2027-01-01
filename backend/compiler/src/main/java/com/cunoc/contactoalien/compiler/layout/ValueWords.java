package com.cunoc.contactoalien.compiler.layout;

import com.cunoc.contactoalien.compiler.syntax.Language;

/** How each language writes the two values of a bool. */
public final class ValueWords {

    private ValueWords() {
    }

    public static String trueWord(Language language) {
        return switch (language) {
            case Y -> "verdadero";
            case ZETARIANO -> "true";
            case PIG -> "verum";
        };
    }

    public static String falseWord(Language language) {
        return switch (language) {
            case Y -> "falso";
            case ZETARIANO -> "false";
            case PIG -> "falsus";
        };
    }
}
