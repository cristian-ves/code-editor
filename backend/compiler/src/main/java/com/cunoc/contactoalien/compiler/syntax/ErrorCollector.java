package com.cunoc.contactoalien.compiler.syntax;

import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.common.Phase;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.Lexer;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;

/**
 * Collects lexical and syntax errors as {@link CompilerError}s, with 1-based columns and Spanish messages.
 * Attach one instance to both the lexer and the parser.
 */
public class ErrorCollector extends BaseErrorListener {

    private static final Pattern ANTLR_LEXER_MESSAGE =
            Pattern.compile("token recognition error at: '(.*)'", Pattern.DOTALL);

    private final List<CompilerError> errors = new ArrayList<>();

    @Override
    public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line,
            int charPositionInLine, String msg, RecognitionException e) {
        boolean lexical = recognizer instanceof Lexer;
        Phase phase = lexical ? Phase.LEXICO : Phase.SINTACTICO;
        String message = lexical ? translateLexical(msg) : msg;
        errors.add(new CompilerError(phase, message, line, charPositionInLine + 1));
    }

    /** Errors sorted by position (lexer and parser interleave as tokens are pulled). */
    public List<CompilerError> errors() {
        List<CompilerError> sorted = new ArrayList<>(errors);
        sorted.sort(Comparator.comparingInt(CompilerError::line).thenComparingInt(CompilerError::column));
        return List.copyOf(sorted);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /** Rewords ANTLR's English lexer message; messages already in Spanish pass through unchanged. */
    static String translateLexical(String msg) {
        Matcher matcher = ANTLR_LEXER_MESSAGE.matcher(msg);
        if (!matcher.matches()) {
            return msg;
        }
        String text = matcher.group(1);
        if (text.startsWith("\"")) {
            return "Cadena sin cerrar: falta la comilla doble de cierre";
        }
        if (text.startsWith("/*")) {
            return "Comentario de bloque sin cerrar: falta '*/'";
        }
        if (text.startsWith("'") && text.length() > 1) {
            return "Carácter literal no válido: " + text;
        }
        return "Carácter no reconocido: '" + text + "'";
    }
}
