package com.cunoc.contactoalien.compiler.syntax;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cunoc.contactoalien.compiler.syntax.y.YLexer;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.Token;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Smoke test: every valid sample of each language parses without lexical or syntax errors. */
class SyntaxSmokeTest {

    static Stream<Arguments> validSamples() {
        return Stream.of(Language.values())
                .flatMap(language -> Samples.filesIn(folder(language)).stream()
                        .map(file -> Arguments.of(language, file.getFileName().toString(), file)));
    }

    static String folder(Language language) {
        return language.name().toLowerCase();
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("validSamples")
    void validSampleParsesWithoutErrors(Language language, String name, Path file) {
        assertEquals(Language.fromPath(file).orElseThrow(), language, "extension matches folder");
        ParseResult result = SourceParser.parse(Samples.read(file), language);
        assertEquals(List.of(), result.errors());
        assertFalse(result.treeAsText().isBlank());
    }

    @Test
    void everyLanguageHasAtLeastOneValidSample() {
        for (Language language : Language.values()) {
            assertFalse(Samples.filesIn(folder(language)).isEmpty(), language.name());
        }
    }

    @Test
    void ySampleHasBalancedIndentAndDedent() {
        String source = Samples.read(Samples.file("y/funciones.y"));
        YLexer lexer = new YLexer(CharStreams.fromString(source));
        lexer.removeErrorListeners();
        List<? extends Token> tokens = lexer.getAllTokens();
        long indents = tokens.stream().filter(t -> t.getType() == YLexer.INDENT).count();
        long dedents = tokens.stream().filter(t -> t.getType() == YLexer.DEDENT).count();
        assertTrue(indents > 0, "expected INDENT tokens");
        assertEquals(indents, dedents, "INDENT/DEDENT must be balanced");
    }
}
