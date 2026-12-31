package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.ClassDecl;
import com.cunoc.contactoalien.compiler.ast.Node.Decl;
import com.cunoc.contactoalien.compiler.ast.Node.Import;
import com.cunoc.contactoalien.compiler.ast.Node.Program;
import com.cunoc.contactoalien.compiler.codegen.CGenerator;
import com.cunoc.contactoalien.compiler.codegen.UnsupportedCodeException;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.ir.IrBuilder;
import com.cunoc.contactoalien.compiler.ir.IrProgram;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Source code → errors, AST, tables, quadruples, three-address code and C. Stops after parsing if there are lexical or syntax errors. */
public final class Compiler {

    /** Why a .y or .z file has no C code. */
    public static final String LIBRARY_MESSAGE =
            "Este archivo es una biblioteca: ejecútalo desde un .pig que lo importe.";

    private Compiler() {
    }

    /** Compiles without access to other files: Pig and wildcard imports cannot be loaded. */
    public static CompilationResult compile(String source, Language language) {
        return compile(source, language, ImportResolver.NONE);
    }

    /**
     * Compiles {@code source}. Pig imports ({@code import carpeta.Archivo.z}) are loaded through {@code imports},
     * with paths relative to the source file, and so are the folders of wildcard imports ({@code import carpeta.*},
     * Pig and Zetariano). The errors of the imported files come after those of {@code source}.
     */
    public static CompilationResult compile(String source, Language language, ImportResolver imports) {
        Analysis analysis = analyze(source, language, "", imports);
        List<CompilerError> errors = analysis.errors();
        if (analysis.ast() == null) {
            return new CompilationResult(analysis.parse(), null, null, null, errors, List.of(), "", "", "");
        }
        SemanticAnalyzer analyzer = analysis.analyzer();
        if (!errors.isEmpty()) {
            return new CompilationResult(analysis.parse(), analysis.ast(), analyzer.symbols(), analyzer.types(),
                    errors, List.of(), "", "", "");
        }
        IrProgram program = null;
        String cCode = "";
        String cMessage = LIBRARY_MESSAGE;
        if (language == Language.PIG) {
            try {
                program = ProgramLinker.link(analysis.expanded(), analysis.imported(), imports);
                cCode = CGenerator.generate(program);
                cMessage = "";
            } catch (LinkException | UnsupportedCodeException e) {
                cMessage = "No se puede generar el código C: " + e.getMessage() + ".";
            }
        }
        if (program == null) {
            IrBuilder builder = new IrBuilder();
            new QuadrupleGenerator(analyzer, language, builder).generate(analysis.ast());
            program = builder.build();
        }
        List<Quadruple> quadruples = program.quadruples();
        return new CompilationResult(analysis.parse(), analysis.ast(), analyzer.symbols(), analyzer.types(), errors,
                quadruples, ThreeAddressCode.toText(quadruples), cCode, cMessage);
    }

    /**
     * {@code expanded} is {@code ast} with each wildcard import replaced by the imports it stands for. Both and
     * {@code analyzer} are null when there were lexical or syntax errors. {@code imported} has the .y and .z files
     * that a .pig imports.
     */
    record Analysis(ParseResult parse, Program ast, Program expanded, SemanticAnalyzer analyzer,
            List<CompilerError> errors, List<ImportedFile> imported) {
    }

    /** Every phase that finds errors, for the compiled file and for each imported one. */
    static Analysis analyze(String source, Language language, String path, ImportResolver imports) {
        ParseResult parse = SourceParser.parse(source, language);
        if (parse.hasErrors()) {
            return new Analysis(parse, null, null, null, sorted(parse.errors()), List.of());
        }
        Program ast = buildAst(parse);
        SemanticAnalyzer analyzer = new SemanticAnalyzer(language);
        Program expanded = expandWildcards(ast, imports, analyzer);
        if (language == Language.ZETARIANO) {
            expanded = addPackageClasses(expanded, parse, path, imports, analyzer);
        }
        Set<String> loaded = new HashSet<>();
        List<ImportedFile> imported = new ArrayList<>();
        Map<String, List<CompilerError>> importedErrors = new LinkedHashMap<>();
        for (Decl d : expanded.declarations()) {
            if (d instanceof Import i && i.file()) {
                loadImport(i, imports, analyzer, loaded, importedErrors, imported);
            }
        }
        analyzer.analyze(expanded);
        List<CompilerError> errors = sorted(analyzer.errors());
        importedErrors.values().forEach(errors::addAll);
        return new Analysis(parse, ast, expanded, analyzer, errors, imported);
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

    /** Replaces each {@code import carpeta.*} with one import per file, at the position of the wildcard. */
    private static Program expandWildcards(Program ast, ImportResolver imports, SemanticAnalyzer analyzer) {
        List<Decl> declarations = new ArrayList<>();
        for (Decl d : ast.declarations()) {
            if (d instanceof Import i && i.wildcard()) {
                declarations.addAll(importsOf(i, ast, imports, analyzer));
            } else {
                declarations.add(d);
            }
        }
        return new Program(declarations, ast.body(), ast.line(), ast.column());
    }

    /** The imports a wildcard stands for: the .z and .y files of the folder in Pig, the classes in Zetariano. */
    private static List<Import> importsOf(Import wildcard, Program ast, ImportResolver imports,
            SemanticAnalyzer analyzer) {
        String prefix = wildcard.name().substring(0, wildcard.name().length() - 1);
        String folder = prefix.substring(0, prefix.length() - 1).replace('.', '/');
        String packageName = folder.replace('/', '.');
        List<Import> result = new ArrayList<>();
        try {
            List<String> files = imports.list(folder).stream()
                    .filter(file -> isImportable(file, wildcard.file()))
                    .sorted(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()))
                    .toList();
            if (files.isEmpty()) {
                analyzer.addError(wildcard, "El paquete '" + packageName
                        + "' no existe o no tiene archivos para importar");
            }
            for (String file : files) {
                String name = wildcard.file() ? file : file.substring(0, file.lastIndexOf('.'));
                // A class may import its own package; it must not clash with itself.
                if (wildcard.file() || !declaresClass(ast, name)) {
                    result.add(new Import(prefix + name, wildcard.file(), wildcard.line(), wildcard.column()));
                }
            }
        } catch (IOException e) {
            analyzer.addError(wildcard, "No se pudo leer el paquete '" + packageName + "'");
        }
        return result;
    }

    /** Classes of the same package need no import: the ones used are added as if they had been imported. */
    private static Program addPackageClasses(Program program, ParseResult parse, String path, ImportResolver imports,
            SemanticAnalyzer analyzer) {
        try {
            List<Decl> declarations = new ArrayList<>(
                    PackageClasses.importsFor(parse.tree(), program, path, imports));
            declarations.addAll(program.declarations());
            return new Program(declarations, program.body(), program.line(), program.column());
        } catch (IOException e) {
            analyzer.addError(program, "No se pudieron leer las clases del mismo paquete");
            return program;
        }
    }

    private static boolean isImportable(String fileName, boolean fromPig) {
        Optional<Language> language = Language.fromFileName(fileName);
        return language.equals(Optional.of(Language.ZETARIANO))
                || (fromPig && language.equals(Optional.of(Language.Y)));
    }

    private static boolean declaresClass(Program ast, String name) {
        return ast.declarations().stream().anyMatch(d -> d instanceof ClassDecl c && c.name().equals(name));
    }

    /**
     * Analyzes an imported .y or .z file, keeps its errors and makes its declarations visible to the analyzer. A file
     * already in {@code loaded} is skipped.
     */
    private static void loadImport(Import i, ImportResolver imports, SemanticAnalyzer analyzer,
            Set<String> loaded, Map<String, List<CompilerError>> importedErrors,
            List<ImportedFile> files) {
        if (loaded.contains(i.name())) {
            return;
        }
        Optional<Language> language = Language.fromFileName(i.name());
        try {
            Optional<String> source = language.isEmpty() ? Optional.empty() : imports.resolve(i.name());
            if (source.isEmpty()) {
                analyzer.addError(i, "El archivo importado '" + i.name() + "' no existe");
                return;
            }
            loaded.add(i.name());
            // The imports of an imported .pig are not followed, so only its syntax can be checked. The packages of an
            // imported .z are looked up from the folder of the compiled file.
            Analysis imported = analyze(source.get(), language.get(), i.name(),
                    language.get() == Language.PIG ? ImportResolver.NONE : imports);
            List<CompilerError> errors = language.get() == Language.PIG
                    ? imported.parse().errors() : imported.errors();
            if (!errors.isEmpty()) {
                String path = imports.pathOf(i.name());
                importedErrors.put(path, errors.stream().map(error -> error.withFile(path)).toList());
                analyzer.addError(i, "El archivo importado '" + i.name() + "' tiene "
                        + (errors.size() == 1 ? "1 error" : errors.size() + " errores"));
            }
            if (imported.expanded() != null) {
                analyzer.importDeclarations(imported.expanded());
                if (language.get() != Language.PIG) {
                    files.add(new ImportedFile(i.name(), language.get(), imported.expanded(), imported.analyzer()));
                }
            }
        } catch (IOException e) {
            analyzer.addError(i, "No se pudo leer el archivo importado '" + i.name() + "'");
        }
    }
}
