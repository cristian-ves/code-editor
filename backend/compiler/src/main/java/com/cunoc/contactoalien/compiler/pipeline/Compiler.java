package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.Decl;
import com.cunoc.contactoalien.compiler.ast.Node.Import;
import com.cunoc.contactoalien.compiler.ast.Node.Program;
import com.cunoc.contactoalien.compiler.common.CompilerError;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Source code → errors, AST and tables. Stops after parsing if there are lexical or syntax errors. */
public final class Compiler {

    private Compiler() {
    }

    /** Compiles without a base directory: Pig imports cannot be loaded. */
    public static CompilationResult compile(String source, Language language) {
        return compile(source, language, null);
    }

    /**
     * Compiles {@code source}. {@code baseDir} is the directory of the source file; Pig imports
     * ({@code import carpeta.Archivo.z}) are loaded from it.
     */
    public static CompilationResult compile(String source, Language language, Path baseDir) {
        ParseResult parse = SourceParser.parse(source, language);
        if (parse.hasErrors()) {
            return new CompilationResult(parse, null, null, null, parse.errors());
        }
        Program ast = buildAst(parse);
        SemanticAnalyzer analyzer = new SemanticAnalyzer();
        for (Decl d : ast.declarations()) {
            if (d instanceof Import i && i.file()) {
                loadImport(i, baseDir, analyzer);
            }
        }
        analyzer.analyze(ast);
        List<CompilerError> errors = new ArrayList<>(analyzer.errors());
        errors.sort(Comparator.comparingInt(CompilerError::line).thenComparingInt(CompilerError::column));
        return new CompilationResult(parse, ast, analyzer.symbols(), analyzer.types(), errors);
    }

    private static Program buildAst(ParseResult parse) {
        return switch (parse.language()) {
            case Y -> new YAstBuilder().build((YParser.ProgramContext) parse.tree());
            case ZETARIANO -> new ZetarianoAstBuilder().build((ZetarianoParser.ClassDeclarationContext) parse.tree());
            case PIG -> new PigAstBuilder().build((PigParser.ProgramContext) parse.tree());
        };
    }

    /** Parses an imported .y or .z file and makes its declarations visible to the analyzer. */
    private static void loadImport(Import i, Path baseDir, SemanticAnalyzer analyzer) {
        Optional<Language> language = Language.fromFileName(i.name());
        Path file = baseDir == null ? null : baseDir.resolve(i.name());
        if (language.isEmpty() || file == null || !Files.isRegularFile(file)) {
            analyzer.addError(i, "El archivo importado '" + i.name() + "' no existe");
            return;
        }
        try {
            ParseResult parse = SourceParser.parse(Files.readString(file, StandardCharsets.UTF_8), language.get());
            if (parse.hasErrors()) {
                analyzer.addError(i, "El archivo importado '" + i.name() + "' tiene errores de sintaxis");
                return;
            }
            analyzer.importDeclarations(buildAst(parse));
        } catch (IOException e) {
            analyzer.addError(i, "No se pudo leer el archivo importado '" + i.name() + "'");
        }
    }
}
