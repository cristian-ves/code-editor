package com.cunoc.contactoalien.compiler.syntax;

import org.antlr.v4.runtime.DefaultErrorStrategy;
import org.antlr.v4.runtime.FailedPredicateException;
import org.antlr.v4.runtime.InputMismatchException;
import org.antlr.v4.runtime.NoViableAltException;
import org.antlr.v4.runtime.Parser;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.Vocabulary;

/**
 * Keeps ANTLR's default recovery but words every syntax error in Spanish, with readable token names.
 */
public class SpanishErrorStrategy extends DefaultErrorStrategy {

    @Override
    protected void reportNoViableAlternative(Parser recognizer, NoViableAltException e) {
        Vocabulary vocabulary = recognizer.getVocabulary();
        Token offending = e.getOffendingToken();
        String message;
        if (offending.getType() == Token.EOF) {
            message = "El archivo termina antes de completar la instrucción";
        } else {
            message = "No se reconoce la instrucción en " + TokenNames.describeToken(vocabulary, offending)
                    + " (ninguna alternativa viable)";
        }
        recognizer.notifyErrorListeners(offending, message, e);
    }

    @Override
    protected void reportInputMismatch(Parser recognizer, InputMismatchException e) {
        Vocabulary vocabulary = recognizer.getVocabulary();
        Token offending = e.getOffendingToken();
        String message = unexpected(vocabulary, offending)
                + "; se esperaba " + TokenNames.describeExpected(vocabulary, e.getExpectedTokens());
        recognizer.notifyErrorListeners(offending, message, e);
    }

    @Override
    protected void reportFailedPredicate(Parser recognizer, FailedPredicateException e) {
        String rule = recognizer.getRuleNames()[recognizer.getContext().getRuleIndex()];
        recognizer.notifyErrorListeners(e.getOffendingToken(),
                "No se cumple la condición de la regla " + rule, e);
    }

    @Override
    protected void reportUnwantedToken(Parser recognizer) {
        if (inErrorRecoveryMode(recognizer)) {
            return;
        }
        beginErrorCondition(recognizer);
        Vocabulary vocabulary = recognizer.getVocabulary();
        Token current = recognizer.getCurrentToken();
        String found = current.getType() == Token.EOF
                ? "Fin de archivo inesperado"
                : "Sobra " + TokenNames.describeToken(vocabulary, current);
        String message = found + "; se esperaba " + TokenNames.describeExpected(vocabulary, getExpectedTokens(recognizer));
        recognizer.notifyErrorListeners(current, message, null);
    }

    @Override
    protected void reportMissingToken(Parser recognizer) {
        if (inErrorRecoveryMode(recognizer)) {
            return;
        }
        beginErrorCondition(recognizer);
        Vocabulary vocabulary = recognizer.getVocabulary();
        Token current = recognizer.getCurrentToken();
        String message = "Falta " + TokenNames.describeExpected(vocabulary, getExpectedTokens(recognizer))
                + " antes de " + TokenNames.describeToken(vocabulary, current);
        recognizer.notifyErrorListeners(current, message, null);
    }

    /** "Token inesperado 'x'", or "Fin de archivo inesperado" at the end of the input. */
    private static String unexpected(Vocabulary vocabulary, Token token) {
        if (token.getType() == Token.EOF) {
            return "Fin de archivo inesperado";
        }
        return "Token inesperado " + TokenNames.describeToken(vocabulary, token);
    }
}
