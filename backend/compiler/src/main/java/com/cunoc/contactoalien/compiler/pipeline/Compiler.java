package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.codegen.CGenerator;
import com.cunoc.contactoalien.compiler.layout.UnsupportedCodeException;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.ir.IrBuilder;
import com.cunoc.contactoalien.compiler.ir.IrProgram;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.ir.QuadrupleGenerator;
import com.cunoc.contactoalien.compiler.ir.ThreeAddressCode;
import com.cunoc.contactoalien.compiler.riscv.RiscvGenerator;
import com.cunoc.contactoalien.compiler.semantic.SemanticAnalyzer;
import com.cunoc.contactoalien.compiler.syntax.Language;
import java.util.List;
import java.util.function.Function;

/** Source code → errors, AST, tables, quadruples, three-address code, C and RISC-V. Stops after parsing if there are lexical or syntax errors. */
public final class Compiler {

    /** Why a .y or .z file has no code to run. */
    public static final String LIBRARY_MESSAGE =
            "Este archivo es una biblioteca: ejecútalo desde un .pig que lo importe.";

    private Compiler() {
    }

    /** Compiles without access to other files, so every import is missing and the package is not checked. */
    public static CompilationResult compile(String source, Language language) {
        return compile(source, language, "", ImportResolver.NONE);
    }

    /**
     * Compiles a file and the ones it needs. The errors of the files that a .pig imports come after its own; a .z
     * only reports its own.
     *
     * @param path    path of the file from the root of the project, with '/' between folders
     * @param imports reads any other file of the project, also from the root
     */
    public static CompilationResult compile(String source, Language language, String path, ImportResolver imports) {
        List<SourceUnit> units = SourceLoader.load(source, language, path, imports);
        SourceUnit main = units.get(0);
        if (!main.parsed()) {
            return new CompilationResult(main.parse(), null, null, null, main.errors(), List.of(), "", "", "", "", "");
        }
        ProgramAnalysis analysis = new ProgramAnalysis(units, imports);
        analysis.run();
        List<CompilerError> errors = analysis.errorsOf(main);
        SemanticAnalyzer analyzer = main.analyzer();
        if (!errors.isEmpty()) {
            return new CompilationResult(main.parse(), main.ast(), analyzer.symbols(), analyzer.types(), errors,
                    List.of(), "", "", "", "", "");
        }
        boolean runs = language == Language.PIG;
        IrProgram program = quadruplesOf(runs ? analysis.generationOrder(main) : List.of(main));
        Target c = runs ? generate("C", program, CGenerator::generate) : Target.LIBRARY;
        Target riscv = runs ? generate("RISC-V", program, RiscvGenerator::generate) : Target.LIBRARY;
        List<Quadruple> quadruples = program.quadruples();
        return new CompilationResult(main.parse(), main.ast(), analyzer.symbols(), analyzer.types(), errors,
                quadruples, ThreeAddressCode.toText(quadruples), c.code(), c.message(), riscv.code(), riscv.message());
    }

    /** Code of one of the targets or, when it is empty, why there is none. */
    private record Target(String code, String message) {
        static final Target LIBRARY = new Target("", LIBRARY_MESSAGE);
    }

    private static Target generate(String name, IrProgram program, Function<IrProgram, String> generator) {
        try {
            return new Target(generator.apply(program), "");
        } catch (UnsupportedCodeException e) {
            return new Target("", "No se puede generar el código " + name + ": " + e.getMessage() + ".");
        }
    }

    private static IrProgram quadruplesOf(List<SourceUnit> units) {
        IrBuilder builder = new IrBuilder();
        for (SourceUnit unit : units) {
            new QuadrupleGenerator(unit.analyzer(), unit.language(), builder).generate(unit.ast());
        }
        return builder.build();
    }
}
