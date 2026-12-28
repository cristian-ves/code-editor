package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.Decl;
import com.cunoc.contactoalien.compiler.ast.Node.Import;
import com.cunoc.contactoalien.compiler.ast.Node.Program;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.ir.QuadrupleGenerator;
import com.cunoc.contactoalien.compiler.ir.ThreeAddressCode;
import com.cunoc.contactoalien.compiler.semantic.SemanticAnalyzer;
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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Source code → errors, AST, tables, quadruples and three-address code. Stops after parsing if there are lexical or syntax errors. */
public final class Compiler {

    private Compiler() {
    }

    /** Compiles without access to other files: Pig imports cannot be loaded. */
    public static CompilationResult compile(String source, Language language) {
        return compile(source, language, ImportResolver.NONE);
    }

    /**
     * Compiles {@code source}. Pig imports ({@code import carpeta.Archivo.z}) are loaded through {@code imports},
     * with paths relative to the source file. The errors of the imported files come after those of {@code source}.
     */
    public static CompilationResult compile(String source, Language language, ImportResolver imports) {
        Analysis analysis = analyze(source, language, imports);
        List<CompilerError> errors = analysis.errors();
        if (analysis.ast() == null) {
            return new CompilationResult(analysis.parse(), null, null, null, errors, List.of(), "");
        }
        SemanticAnalyzer analyzer = analysis.analyzer();
        List<Quadruple> quadruples = errors.isEmpty()
                ? new QuadrupleGenerator(analyzer).generate(analysis.ast()) : List.of();
        return new CompilationResult(analysis.parse(), analysis.ast(), analyzer.symbols(), analyzer.types(), errors,
                quadruples, ThreeAddressCode.toText(quadruples));
    }

    /** {@code ast} and {@code analyzer} are null when there were lexical or syntax errors. */
    private record Analysis(ParseResult parse, Program ast, SemanticAnalyzer analyzer, List<CompilerError> errors) {
    }

    /** Every phase that finds errors, for the compiled file and for each imported one. */
    private static Analysis analyze(String source, Language language, ImportResolver imports) {
        ParseResult parse = SourceParser.parse(source, language);
        if (parse.hasErrors()) {
            return new Analysis(parse, null, null, sorted(parse.errors()));
        }
        Program ast = buildAst(parse);
        SemanticAnalyzer analyzer = new SemanticAnalyzer(language);
        // By path, so that a file imported twice gives its errors once.
        Map<String, List<CompilerError>> importedErrors = new LinkedHashMap<>();
        for (Decl d : ast.declarations()) {
            if (d instanceof Import i && i.file()) {
                loadImport(i, imports, analyzer, importedErrors);
            }
        }
        analyzer.analyze(ast);
        List<CompilerError> errors = sorted(analyzer.errors());
        importedErrors.values().forEach(errors::addAll);
        return new Analysis(parse, ast, analyzer, errors);
    }

    private static List<CompilerError> sorted(List<CompilerError> errors) {
        List<CompilerError> result = new ArrayList<>(errors);
        result.sort(Comparator.comparingInt(CompilerError::line).thenComparingInt(CompilerError::column));
        return result;
    }

    private static Program buildAst(ParseResult parse) {
        return switch (parse.language()) {
            case Y -> new YAstBuilder().build((YParser.ProgramContext) parse.tree());
            case ZETARIANO -> new ZetarianoAstBuilder().build((ZetarianoParser.ClassDeclarationContext) parse.tree());
            case PIG -> new PigAstBuilder().build((PigParser.ProgramContext) parse.tree());
        };
    }

    /** Analyzes an imported .y or .z file, keeps its errors and makes its declarations visible to the analyzer. */
    private static void loadImport(Import i, ImportResolver imports, SemanticAnalyzer analyzer,
            Map<String, List<CompilerError>> importedErrors) {
        Optional<Language> language = Language.fromFileName(i.name());
        try {
            Optional<String> source = language.isEmpty() ? Optional.empty() : imports.resolve(i.name());
            if (source.isEmpty()) {
                analyzer.addError(i, "El archivo importado '" + i.name() + "' no existe");
                return;
            }
            Analysis imported = analyze(source.get(), language.get(), ImportResolver.NONE);
            // The imports of an imported .pig are not followed, so only its syntax can be checked.
            List<CompilerError> errors = language.get() == Language.PIG
                    ? imported.parse().errors() : imported.errors();
            if (!errors.isEmpty()) {
                String path = imports.pathOf(i.name());
                importedErrors.put(path, errors.stream().map(error -> error.withFile(path)).toList());
                analyzer.addError(i, "El archivo importado '" + i.name() + "' tiene "
                        + (errors.size() == 1 ? "1 error" : errors.size() + " errores"));
            }
            if (imported.ast() != null) {
                analyzer.importDeclarations(imported.ast());
            }
        } catch (IOException e) {
            analyzer.addError(i, "No se pudo leer el archivo importado '" + i.name() + "'");
        }
    }
}
