package com.cunoc.contactoalien.compiler.syntax;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.Vocabulary;
import org.antlr.v4.runtime.misc.IntervalSet;

/** Turns token types and tokens into readable Spanish descriptions for error messages. */
final class TokenNames {

    private static final int MAX_EXPECTED_SHOWN = 8;

    /** Readable names for tokens that have no fixed literal text, shared by the three languages. */
    private static final Map<String, String> SYMBOLIC = Map.ofEntries(
            Map.entry("IDENTIFIER", "identificador"),
            Map.entry("INT_LITERAL", "número entero"),
            Map.entry("FLOAT_LITERAL", "número decimal"),
            Map.entry("DOUBLE_LITERAL", "número decimal"),
            Map.entry("STRING_LITERAL", "cadena"),
            Map.entry("CHAR_LITERAL", "carácter"),
            Map.entry("NEWLINE", "salto de línea"),
            Map.entry("INDENT", "aumento de indentación"),
            Map.entry("DEDENT", "fin de bloque indentado"));

    private TokenNames() {
    }

    /** Describes a token type, e.g. {@code 'si'}, {@code identificador} or {@code fin de archivo}. */
    static String describeType(Vocabulary vocabulary, int type) {
        if (type == Token.EOF) {
            return "fin de archivo";
        }
        String literal = vocabulary.getLiteralName(type);
        if (literal != null) {
            return literal;
        }
        String symbolic = vocabulary.getSymbolicName(type);
        if (symbolic == null) {
            return "token " + type;
        }
        return SYMBOLIC.getOrDefault(symbolic, symbolic);
    }

    /** Describes an actual token: its text in quotes, or a name for EOF and layout tokens. */
    static String describeToken(Vocabulary vocabulary, Token token) {
        if (token == null) {
            return "entrada desconocida";
        }
        int type = token.getType();
        String symbolic = type == Token.EOF ? null : vocabulary.getSymbolicName(type);
        if (type == Token.EOF || "NEWLINE".equals(symbolic) || "INDENT".equals(symbolic)
                || "DEDENT".equals(symbolic)) {
            return describeType(vocabulary, type);
        }
        String text = token.getText();
        if (text == null || text.isEmpty()) {
            return describeType(vocabulary, type);
        }
        return "'" + escape(text) + "'";
    }

    /** Describes a set of expected types: "X", "X o Y", "uno de: A, B, C" (shortened if long). */
    static String describeExpected(Vocabulary vocabulary, IntervalSet expected) {
        List<String> names = new ArrayList<>();
        for (int type : expected.toArray()) {
            String name = describeType(vocabulary, type);
            if (!names.contains(name)) {
                names.add(name);
            }
        }
        if (names.isEmpty()) {
            return "otra cosa";
        }
        if (names.size() == 1) {
            return names.get(0);
        }
        if (names.size() == 2) {
            return names.get(0) + " o " + names.get(1);
        }
        if (names.size() > MAX_EXPECTED_SHOWN) {
            int rest = names.size() - MAX_EXPECTED_SHOWN;
            return "uno de: " + String.join(", ", names.subList(0, MAX_EXPECTED_SHOWN)) + " (y " + rest + " más)";
        }
        return "uno de: " + String.join(", ", names);
    }

    static String escape(String text) {
        return text.replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t");
    }
}
