package com.cunoc.contactoalien.compiler.syntax.y;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.common.Phase;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.syntax.ParseResult;
import com.cunoc.contactoalien.compiler.syntax.SourceParser;
import java.util.List;
import java.util.stream.Collectors;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.Token;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Token sequences produced by YIndentLexerBase (INDENT/DEDENT/NEWLINE handling). */
class YIndentLexerTest {

    /** Default-channel token names of {@code source}, separated by spaces. */
    private static String tokens(String source) {
        YLexer lexer = new YLexer(CharStreams.fromString(source));
        lexer.removeErrorListeners();
        return lexer.getAllTokens().stream()
                .filter(t -> t.getChannel() == Token.DEFAULT_CHANNEL)
                .map(t -> YLexer.VOCABULARY.getSymbolicName(t.getType()))
                .collect(Collectors.joining(" "));
    }

    private static List<CompilerError> errors(String source) {
        ParseResult result = SourceParser.parse(source, Language.Y);
        return result.errors();
    }

    private static final String HEADER = "%funciones\ndefinir f():\n";
    private static final String HEADER_TOKENS = "SECCION_FUNCIONES NEWLINE DEFINIR IDENTIFIER LPAREN RPAREN COLON NEWLINE ";

    @Nested
    class BlockCommentBeforeCode {

        @Test
        void lineStartingWithBlockCommentKeepsItsNewline() {
            String src = HEADER
                    + "    /* nota */ x = 1\n"
                    + "    y = 2\n";
            assertEquals(HEADER_TOKENS
                    + "INDENT IDENTIFIER ASSIGN INT_LITERAL NEWLINE "
                    + "IDENTIFIER ASSIGN INT_LITERAL NEWLINE DEDENT",
                    tokens(src));
            assertEquals(List.of(), errors(src));
        }

        @Test
        void blockCommentInTheMiddleOfABlock() {
            String src = HEADER
                    + "    x = 1\n"
                    + "    /* a */ /* b */ y = 2\n";
            assertEquals(HEADER_TOKENS
                    + "INDENT IDENTIFIER ASSIGN INT_LITERAL NEWLINE "
                    + "IDENTIFIER ASSIGN INT_LITERAL NEWLINE DEDENT",
                    tokens(src));
        }

        @Test
        void commentOnlyLinesAreStillIgnored() {
            String src = HEADER
                    + "    // solo comentario\n"
                    + "  /* bloque */\n"
                    + "        /* bloque de\n"
                    + "   varias lineas */\n"
                    + "    x = 1\n"
                    + "/* fin */ // fin\n";
            assertEquals(HEADER_TOKENS + "INDENT IDENTIFIER ASSIGN INT_LITERAL NEWLINE DEDENT", tokens(src));
            assertEquals(List.of(), errors(src));
        }
    }

    @Nested
    class SwitchWithBraces {

        private static final String SRC = "%funciones\n"
                + "definir f(entero a) -> entero:\n"
                + "    elegir(a) {\n"
                + "        caso 1:\n"
                + "            si(a > 0) entonces\n"
                + "                a = 2\n"
                + "            romper\n"
                + "        siempre:\n"
                + "            romper\n"
                + "    }\n"
                + "    retornar a\n";

        @Test
        void bracesOpenTheirOwnIndentationContext() {
            assertEquals("SECCION_FUNCIONES NEWLINE DEFINIR IDENTIFIER LPAREN ENTERO IDENTIFIER RPAREN ARROW ENTERO "
                    + "COLON NEWLINE INDENT "
                    + "ELEGIR LPAREN IDENTIFIER RPAREN LBRACE NEWLINE "
                    + "CASO INT_LITERAL COLON NEWLINE INDENT "
                    + "SI LPAREN IDENTIFIER GT INT_LITERAL RPAREN ENTONCES NEWLINE INDENT "
                    + "IDENTIFIER ASSIGN INT_LITERAL NEWLINE DEDENT "
                    + "ROMPER NEWLINE DEDENT "
                    + "SIEMPRE COLON NEWLINE INDENT ROMPER NEWLINE DEDENT "
                    + "RBRACE NEWLINE "
                    + "RETORNAR IDENTIFIER NEWLINE DEDENT",
                    tokens(SRC));
            assertEquals(List.of(), errors(SRC));
        }

        @Test
        void openLevelsAreClosedBeforeTheClosingBrace() {
            String src = "%funciones\n"
                    + "definir f(entero a):\n"
                    + "    elegir(a) {\n"
                    + "        caso 1:\n"
                    + "            mientras(a < 3) hacer\n"
                    + "                a++\n"
                    + "    }\n";
            assertEquals("SECCION_FUNCIONES NEWLINE DEFINIR IDENTIFIER LPAREN ENTERO IDENTIFIER RPAREN COLON NEWLINE "
                    + "INDENT ELEGIR LPAREN IDENTIFIER RPAREN LBRACE NEWLINE "
                    + "CASO INT_LITERAL COLON NEWLINE INDENT "
                    + "MIENTRAS LPAREN IDENTIFIER LT INT_LITERAL RPAREN HACER NEWLINE INDENT "
                    + "IDENTIFIER INC NEWLINE DEDENT DEDENT RBRACE NEWLINE DEDENT",
                    tokens(src));
            assertEquals(List.of(), errors(src));
        }

        @Test
        void literalAndParameterBracesDoNotOpenBlocks() {
            String src = "%funciones\n"
                    + "definir f({} Persona p):\n"
                    + "    entero v[3] = {1, 2, 3}\n"
                    + "    p = {1, \"a\"}\n";
            assertEquals("SECCION_FUNCIONES NEWLINE DEFINIR IDENTIFIER LPAREN LBRACE RBRACE IDENTIFIER IDENTIFIER "
                    + "RPAREN COLON NEWLINE INDENT "
                    + "ENTERO IDENTIFIER LBRACK INT_LITERAL RBRACK ASSIGN "
                    + "LBRACE INT_LITERAL COMMA INT_LITERAL COMMA INT_LITERAL RBRACE NEWLINE "
                    + "IDENTIFIER ASSIGN LBRACE INT_LITERAL COMMA STRING_LITERAL RBRACE NEWLINE DEDENT",
                    tokens(src));
            assertEquals(List.of(), errors(src));
        }
    }

    @Nested
    class LineBreaksInsideBrackets {

        @Test
        void lineBreaksInsideParenthesesAreIgnored() {
            String src = HEADER
                    + "    x = (1 +\n"
                    + "        2 +\n"
                    + "  3)\n"
                    + "    y = g(a,\n"
                    + "          b)\n";
            assertEquals(HEADER_TOKENS
                    + "INDENT IDENTIFIER ASSIGN LPAREN INT_LITERAL PLUS INT_LITERAL PLUS INT_LITERAL RPAREN NEWLINE "
                    + "IDENTIFIER ASSIGN IDENTIFIER LPAREN IDENTIFIER COMMA IDENTIFIER RPAREN NEWLINE DEDENT",
                    tokens(src));
            assertEquals(List.of(), errors(src));
        }

        @Test
        void lineBreaksInsideBracketsAndLiteralBracesAreIgnored() {
            String src = HEADER
                    + "    entero v[3] = {1,\n"
                    + "                   2,\n"
                    + "      3}\n"
                    + "    v[\n"
                    + "      0] = 4\n";
            assertEquals(HEADER_TOKENS
                    + "INDENT ENTERO IDENTIFIER LBRACK INT_LITERAL RBRACK ASSIGN "
                    + "LBRACE INT_LITERAL COMMA INT_LITERAL COMMA INT_LITERAL RBRACE NEWLINE "
                    + "IDENTIFIER LBRACK INT_LITERAL RBRACK ASSIGN INT_LITERAL NEWLINE DEDENT",
                    tokens(src));
            assertEquals(List.of(), errors(src));
        }
    }

    @Nested
    class IndentationErrors {

        @Test
        void unexpectedIndentProducesASingleError() {
            String src = HEADER
                    + "    x = 1\n"
                    + "      y = 2\n"
                    + "    z = 3\n";
            assertEquals(List.of(new CompilerError(Phase.LEXICO, "Indentación inesperada", 4, 7)), errors(src));
        }

        @Test
        void dedentToUnknownLevelProducesASingleError() {
            String src = HEADER
                    + "    si(x) entonces\n"
                    + "        x = 1\n"
                    + "      y = 2\n"
                    + "    z = 3\n";
            assertEquals(List.of(new CompilerError(Phase.LEXICO,
                    "La indentación no coincide con ningún bloque abierto", 5, 7)), errors(src));
        }

        @Test
        void badLineFollowedByDeeperLinesProducesASingleError() {
            String src = HEADER
                    + "    si(x) entonces\n"
                    + "        x = 1\n"
                    + "      y = 2\n"
                    + "        z = 3\n"
                    + "    w = 4\n";
            assertEquals(1, errors(src).size(), () -> errors(src).toString());
        }
    }
}
