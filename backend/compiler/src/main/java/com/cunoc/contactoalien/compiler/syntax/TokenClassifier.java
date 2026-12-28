package com.cunoc.contactoalien.compiler.syntax;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.Lexer;
import org.antlr.v4.runtime.LexerNoViableAltException;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.misc.Interval;

/**
 * Splits source code into colored ranges for the editor. Only the lexer runs, so code with syntax errors is still
 * colored. Each token gets a category from its symbolic name in the generated lexer; comments come from the HIDDEN
 * channel; characters the lexer could not recognize become {@link Category#ERROR} ranges.
 */
public final class TokenClassifier {

    /** Syntax categories; the editor has one color for each. */
    public enum Category {
        KEYWORD, TYPE, IDENTIFIER, NUMBER, STRING, CHARACTER, COMMENT, OPERATOR, PUNCTUATION, SECTION, ERROR;

        /** Name used in the API, e.g. "keyword". */
        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * A colored range.
     *
     * @param line   line of the first character, from 1
     * @param column column of the first character, from 1
     * @param length number of characters; a block comment may span several lines
     */
    public record ClassifiedToken(int line, int column, int length, Category category) {
    }

    /** Symbolic token name → category, for the three lexers. Names that are not listed are not colored. */
    private static final Map<String, Category> CATEGORIES = new HashMap<>();

    static {
        put(Category.KEYWORD,
                // Y
                "ESTRUCTURA", "DEFINIR", "RETORNAR", "SI", "ENTONCES", "SINO", "CONTRARIO", "ELEGIR", "CASO",
                "SIEMPRE", "ROMPER", "PARA", "MIENTRAS", "HACER", "CONTINUAR", "IMPRIMIR", "LEER", "VERDADERO",
                "FALSO",
                // Zetariano
                "PACKAGE", "IMPORT", "PUBLIC", "PRIVATE", "PROTECTED", "EXTENDS", "SUPER", "OVERRIDE", "CLASS", "NEW",
                "RETURN", "IF", "ELSE", "WHILE", "DO", "FOR", "SWITCH", "CASE", "DEFAULT", "BREAK", "CONTINUE",
                "TRUE", "FALSE", "NULL", "THIS", "PRINTLN", "PRINT", "READLN",
                // Pig Latin
                "ESTO", "NOVUS", "ALITER", "FINIS", "SERIES", "DUM", "FACERE", "PER", "PERGE", "INTERRUMPE",
                "VERUM", "FALSUS", "NON");
        put(Category.TYPE,
                "ENTERO", "CADENA", "FLOTANTE", "CARACTER", "BOOL",
                "INT", "DOUBLE", "CHAR", "BOOLEAN", "STRING", "VOID",
                "NUMERUS", "TEXTUM", "DECIMALIS", "LITTERA");
        put(Category.IDENTIFIER, "IDENTIFIER");
        put(Category.NUMBER, "INT_LITERAL", "FLOAT_LITERAL", "DOUBLE_LITERAL");
        put(Category.STRING, "STRING_LITERAL");
        put(Category.CHARACTER, "CHAR_LITERAL");
        put(Category.COMMENT, "LINE_COMMENT", "BLOCK_COMMENT");
        put(Category.OPERATOR,
                "PLUS", "MINUS", "STAR", "DIV", "MOD", "EQ", "NEQ", "LT", "GT", "LE", "GE", "AND", "OR", "NOT",
                "INC", "DEC", "PLUS_PLUS", "MINUS_MINUS", "ASSIGN", "PLUS_ASSIGN", "MINUS_ASSIGN", "MUL_ASSIGN",
                "ARROW", "QUESTION", "PRINT_OP", "READ_OP");
        put(Category.PUNCTUATION,
                "COLON", "COMMA", "DOT", "SEMI", "LPAREN", "RPAREN", "LBRACE", "RBRACE", "LBRACK", "RBRACK",
                "LBRACKET", "RBRACKET");
        put(Category.SECTION,
                "SECCION_ESTRUCTURAS", "SECCION_FUNCIONES",
                "VARIABILES_SECTION", "MAIOR_SECTION", "FUNCTIONS_SECTION", "PROGRAM_END");
    }

    private static void put(Category category, String... names) {
        for (String name : names) {
            CATEGORIES.put(name, category);
        }
    }

    private TokenClassifier() {
    }

    /**
     * Classifies every token of {@code source}, in order. Line breaks, indentation tokens (including the ones the Y
     * lexer adds on its own) and whitespace are left out.
     */
    public static List<ClassifiedToken> classify(String source, Language language) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(language, "language");
        CharStream input = CharStreams.fromString(source);
        Lexer lexer = SourceParser.createLexer(language, input);
        List<ClassifiedToken> result = new ArrayList<>();
        lexer.removeErrorListeners();
        lexer.addErrorListener(new UnrecognizedText(input, result));

        for (Token token = lexer.nextToken(); token.getType() != Token.EOF; token = lexer.nextToken()) {
            Category category = categoryOf(lexer, token);
            int length = token.getStopIndex() - token.getStartIndex() + 1;
            if (category != null && length > 0) {
                result.add(new ClassifiedToken(token.getLine(), token.getCharPositionInLine() + 1, length, category));
            }
        }
        return result;
    }

    /** Null for tokens without color: NEWLINE, INDENT, DEDENT, whitespace and any name not listed. */
    private static Category categoryOf(Lexer lexer, Token token) {
        if (token.getChannel() == Token.HIDDEN_CHANNEL) {
            return Category.COMMENT;
        }
        String name = lexer.getVocabulary().getSymbolicName(token.getType());
        return name == null ? null : CATEGORIES.get(name);
    }

    /**
     * Turns lexical errors into ERROR ranges: from the start of the rejected text to the end of that line (or one
     * character). Indentation errors of the Y lexer carry no exception and are left to the diagnostics.
     */
    private static final class UnrecognizedText extends BaseErrorListener {

        private final CharStream input;
        private final List<ClassifiedToken> result;

        UnrecognizedText(CharStream input, List<ClassifiedToken> result) {
            this.input = input;
            this.result = result;
        }

        @Override
        public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line,
                int charPositionInLine, String msg, RecognitionException e) {
            if (!(e instanceof LexerNoViableAltException noViableAlt)) {
                return;
            }
            int start = noViableAlt.getStartIndex();
            int end = Math.min(input.index(), input.size() - 1);
            int length = 1;
            for (int i = start + 1; i <= end; i++) {
                int c = input.getText(Interval.of(i, i)).codePointAt(0);
                if (c == '\n' || c == '\r') {
                    break;
                }
                length++;
            }
            result.add(new ClassifiedToken(line, charPositionInLine + 1, length, Category.ERROR));
        }
    }
}
