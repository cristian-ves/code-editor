package com.cunoc.contactoalien.compiler.syntax;

import com.cunoc.contactoalien.compiler.syntax.pig.PigLexer;
import com.cunoc.contactoalien.compiler.syntax.pig.PigParser;
import com.cunoc.contactoalien.compiler.syntax.y.YLexer;
import com.cunoc.contactoalien.compiler.syntax.y.YParser;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoLexer;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoParser;
import java.util.Arrays;
import java.util.Objects;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Lexer;
import org.antlr.v4.runtime.Parser;
import org.antlr.v4.runtime.tree.ParseTree;

/**
 * Facade over the generated lexers and parsers: source code + language → parse tree + errors.
 * Used by the CLI and, later, by the compilation pipeline.
 */
public final class SourceParser {

    private SourceParser() {
    }

    /** Lexes and parses {@code source} from the start rule of {@code language}, collecting every error. */
    public static ParseResult parse(String source, Language language) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(language, "language");
        CharStream input = CharStreams.fromString(source);
        ErrorCollector errors = new ErrorCollector();

        Lexer lexer = createLexer(language, input);
        lexer.removeErrorListeners();
        lexer.addErrorListener(errors);

        Parser parser = createParser(language, new CommonTokenStream(lexer));
        parser.removeErrorListeners();
        parser.addErrorListener(errors);
        parser.setErrorHandler(new SpanishErrorStrategy());

        ParseTree tree = startRule(language, parser);
        return new ParseResult(language, tree, Arrays.asList(parser.getRuleNames()), parser.getVocabulary(),
                errors.errors());
    }

    /** The generated lexer of {@code language} (the Y lexer also produces INDENT and DEDENT). */
    static Lexer createLexer(Language language, CharStream input) {
        return switch (language) {
            case Y -> new YLexer(input);
            case ZETARIANO -> new ZetarianoLexer(input);
            case PIG -> new PigLexer(input);
        };
    }

    private static Parser createParser(Language language, CommonTokenStream tokens) {
        return switch (language) {
            case Y -> new YParser(tokens);
            case ZETARIANO -> new ZetarianoParser(tokens);
            case PIG -> new PigParser(tokens);
        };
    }

    private static ParseTree startRule(Language language, Parser parser) {
        return switch (language) {
            case Y -> ((YParser) parser).program();
            case ZETARIANO -> ((ZetarianoParser) parser).classDeclaration();
            case PIG -> ((PigParser) parser).program();
        };
    }
}
