package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.Decl;
import com.cunoc.contactoalien.compiler.ast.Node.Import;
import com.cunoc.contactoalien.compiler.ast.Node.Program;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.ir.IrBuilder;
import com.cunoc.contactoalien.compiler.ir.IrProgram;
import com.cunoc.contactoalien.compiler.ir.QuadrupleGenerator;
import com.cunoc.contactoalien.compiler.semantic.SemanticAnalyzer;
import com.cunoc.contactoalien.compiler.syntax.Language;
import java.util.ArrayList;
import java.util.List;

/**
 * Joins a .pig and the files it imports in one program. On its own, a .z only knows the names of the classes it
 * imports; here all the classes are analyzed together, so each one sees the members of the others.
 */
final class ProgramLinker {

    private ProgramLinker() {
    }

    /** The functions of the imported files, in import order, and then the main program. */
    static IrProgram link(Program main, List<ImportedFile> imported, ImportResolver resolver) throws LinkException {
        List<ImportedFile> files = ImportedClasses.complete(imported, resolver);
        List<Decl> classes = new ArrayList<>();
        List<Decl> structsAndFunctions = new ArrayList<>();
        for (ImportedFile file : files) {
            (file.language() == Language.ZETARIANO ? classes : structsAndFunctions).addAll(declarationsOf(file));
        }
        SemanticAnalyzer classAnalyzer = new SemanticAnalyzer(Language.ZETARIANO);
        classAnalyzer.analyze(program(classes));
        requireNoErrors(classAnalyzer);

        SemanticAnalyzer mainAnalyzer = new SemanticAnalyzer(Language.PIG);
        List<Decl> visible = new ArrayList<>(classes);
        visible.addAll(structsAndFunctions);
        mainAnalyzer.importDeclarations(program(visible));
        mainAnalyzer.analyze(main);
        requireNoErrors(mainAnalyzer);

        IrBuilder builder = new IrBuilder();
        for (ImportedFile file : files) {
            SemanticAnalyzer analyzer = file.language() == Language.ZETARIANO ? classAnalyzer : file.analyzer();
            new QuadrupleGenerator(analyzer, file.language(), builder).generate(program(declarationsOf(file)));
        }
        new QuadrupleGenerator(mainAnalyzer, Language.PIG, builder).generate(main);
        return builder.build();
    }

    private static List<Decl> declarationsOf(ImportedFile file) {
        return file.program().declarations().stream().filter(d -> !(d instanceof Import)).toList();
    }

    private static Program program(List<Decl> declarations) {
        return new Program(declarations, List.of(), 1, 1);
    }

    /** With every class loaded, some errors appear that a file on its own could not show. */
    private static void requireNoErrors(SemanticAnalyzer analyzer) throws LinkException {
        if (!analyzer.errors().isEmpty()) {
            CompilerError first = analyzer.errors().get(0);
            throw new LinkException("al reunir los archivos importados, en la línea " + first.line() + ": "
                    + first.message());
        }
    }
}
