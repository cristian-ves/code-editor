package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.IrProgram;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.ir.ThreeAddressCode;
import com.cunoc.contactoalien.compiler.layout.FunctionNames;
import com.cunoc.contactoalien.compiler.layout.UnsupportedCodeException;
import java.util.List;

/**
 * Quadruples → RISC-V assembly (RV32IMFD) for the RARS simulator. It works as the C generator: each quadruple is
 * translated by the first translator that handles it, and nothing else of the source program is needed.
 *
 * <p>Registers: sp and s0 limit the frame of the current function, s1 is the first free address of the heap and s2
 * its end. The rest only keep values while one quadruple runs.
 */
public final class RiscvGenerator {

    /** Lowest address of the stack, with room below for the native functions. */
    private static final int STACK_LIMIT = 0x7fc10000;

    private final IrProgram program;
    private final RuntimeLibrary runtime = new RuntimeLibrary();
    private final FunctionNames names;
    private final DataSegment data;
    private final StructCreators creators;
    private final List<InstructionTranslator> translators;
    private int lastLabel;

    private RiscvGenerator(IrProgram program) {
        this.program = program;
        lastLabel = program.labels();
        names = new FunctionNames(program);
        data = new DataSegment(program.tables());
        creators = new StructCreators(data, runtime);
        translators = List.of(new StringInstructions(), new ArithmeticInstructions(), new ControlFlowInstructions(),
                new CallInstructions(names, program.tables()), new ArrayInstructions(creators, runtime),
                new ObjectInstructions(creators), new InputOutputInstructions());
    }

    /**
     * The .s file of a program.
     *
     * @throws UnsupportedCodeException if some quadruple has no translation
     */
    public static String generate(IrProgram program) {
        return new RiscvGenerator(program).generate();
    }

    private String generate() {
        StringBuilder functions = new StringBuilder();
        String main = "";
        for (IrFunction f : program.functions()) {
            if (f.isMain()) {
                main = translate(f);
            } else {
                functions.append('\n').append(names.of(f)).append(":\n").append(translate(f));
            }
        }
        return AsmFileAssembler.assemble(data.text(names), main, functions.toString(), creators.text(),
                runtime.text());
    }

    private String translate(IrFunction function) {
        AsmWriter out = new AsmWriter(lastLabel, "L");
        FrameContext context = new FrameContext(function, out, data, runtime);
        enter(function, context);
        for (Quadruple q : function.body()) {
            if (!q.op().equals("label")) {
                out.comment(ThreeAddressCode.instruction(q));
            }
            translatorOf(q, context).translate(q, context);
        }
        if (function.isMain()) {
            out.line("li a0, 0");
            context.run("native_exit");
        } else if (!endsWithReturn(function)) {
            CallInstructions.leave(out);
        }
        lastLabel = out.lastLabel();
        return out.text();
    }

    /** Checks that the frame fits in the stack, saves ra and s0 in its first position and reserves it. */
    private static void enter(IrFunction function, FrameContext context) {
        AsmWriter out = context.out();
        if (!function.isMain()) {
            out.line("li t0, " + (STACK_LIMIT + context.size()));
            context.require("bgeu sp, t0", "native_error_stack");
            out.line("sw ra, -4(sp)");
            out.line("sw s0, -8(sp)");
        }
        out.line("mv s0, sp");
        out.reserve(context.size());
    }

    private static boolean endsWithReturn(IrFunction function) {
        List<Quadruple> body = function.body();
        return !body.isEmpty() && body.get(body.size() - 1).op().equals("return");
    }

    private InstructionTranslator translatorOf(Quadruple q, FrameContext context) {
        return translators.stream().filter(t -> t.handles(q, context)).findFirst().orElseThrow(
                () -> new UnsupportedCodeException("la operación '" + q.op() + "' todavía no tiene traducción"));
    }
}
