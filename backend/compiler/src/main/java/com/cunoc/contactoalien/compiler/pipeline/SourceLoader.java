package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.Program;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.syntax.ParseResult;
import com.cunoc.contactoalien.compiler.syntax.SourceParser;
import com.cunoc.contactoalien.compiler.syntax.pig.PigAstBuilder;
import com.cunoc.contactoalien.compiler.syntax.pig.PigParser;
import com.cunoc.contactoalien.compiler.syntax.y.YAstBuilder;
import com.cunoc.contactoalien.compiler.syntax.y.YParser;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoAstBuilder;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoParser;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads a file and every file it needs, each one once, so that two classes can import each other. The first unit is
 * the compiled file and the others follow in the order in which they were needed.
 */
final class SourceLoader {

    private final ImportResolver resolver;
    private final Map<String, SourceUnit> units = new LinkedHashMap<>();
    private final List<SourceUnit> order = new ArrayList<>();

    private SourceLoader(ImportResolver resolver) {
        this.resolver = resolver;
    }

    static List<SourceUnit> load(String source, Language language, String path, ImportResolver resolver) {
        SourceLoader loader = new SourceLoader(resolver);
        loader.add(path, source, language);
        // The list grows while it is walked: a file just added can need others.
        for (int i = 0; i < loader.order.size(); i++) {
            SourceUnit unit = loader.order.get(i);
            if (unit.parsed() && unit.language() == Language.PIG) {
                new PigImports(unit, loader).link();
            } else if (unit.parsed() && unit.language() == Language.ZETARIANO) {
                new ClassImports(unit, loader).link();
            }
        }
        return loader.order;
    }

    ImportResolver resolver() {
        return resolver;
    }

    /** The file at {@code path}, which is read the first time; empty if it does not exist. */
    Optional<SourceUnit> find(String path) throws IOException {
        SourceUnit known = units.get(path);
        if (known != null) {
            return Optional.of(known);
        }
        Optional<Language> language = Language.fromFileName(path);
        Optional<String> source = language.isEmpty() ? Optional.empty() : resolver.resolve(path);
        return source.map(content -> add(path, content, language.get()));
    }

    private SourceUnit add(String path, String source, Language language) {
        ParseResult parse = SourceParser.parse(source, language);
        SourceUnit unit = new SourceUnit(path, parse, parse.hasErrors() ? null : buildAst(parse));
        units.put(path, unit);
        order.add(unit);
        return unit;
    }

    private static Program buildAst(ParseResult parse) {
        return switch (parse.language()) {
            case Y -> new YAstBuilder().build((YParser.ProgramContext) parse.tree());
            case ZETARIANO -> new ZetarianoAstBuilder().build((ZetarianoParser.ClassDeclarationContext) parse.tree());
            case PIG -> new PigAstBuilder().build((PigParser.ProgramContext) parse.tree());
        };
    }
}
