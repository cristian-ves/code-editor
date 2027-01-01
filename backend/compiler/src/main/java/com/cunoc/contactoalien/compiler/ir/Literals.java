package com.cunoc.contactoalien.compiler.ir;

import com.cunoc.contactoalien.compiler.types.Type;
import java.util.Set;

/** Reads the literals of the three languages as they appear in a quadruple (strings and characters keep their quotes). */
public final class Literals {

    private static final Set<String> TRUE_WORDS = Set.of("verdadero", "true", "verum");
    private static final Set<String> FALSE_WORDS = Set.of("falso", "false", "falsus");

    private Literals() {
    }

    /** Type of a literal, or {@link Type#ERROR} if the text is not one. */
    public static Type typeOf(String text) {
        if (text.startsWith("\"")) {
            return Type.CADENA;
        }
        if (text.startsWith("'")) {
            return Type.CARACTER;
        }
        String digits = text.startsWith("-") ? text.substring(1) : text;
        if (!digits.isEmpty() && Character.isDigit(digits.charAt(0))) {
            return text.contains(".") ? Type.FLOTANTE : Type.ENTERO;
        }
        if (isTrue(text) || FALSE_WORDS.contains(text)) {
            return Type.BOOL;
        }
        return text.equals("null") ? Type.NULO : Type.ERROR;
    }

    public static boolean isTrue(String text) {
        return TRUE_WORDS.contains(text);
    }

    /** Content of a string or character literal: without quotes and with its escape sequences replaced. */
    public static String unquote(String literal) {
        StringBuilder content = new StringBuilder();
        for (int i = 1; i < literal.length() - 1; i++) {
            char c = literal.charAt(i);
            if (c != '\\') {
                content.append(c);
                continue;
            }
            char escaped = literal.charAt(++i);
            content.append(switch (escaped) {
                case 'n' -> '\n';
                case 't' -> '\t';
                case 'r' -> '\r';
                default -> escaped;
            });
        }
        return content.toString();
    }
}
