package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.IrProgram;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.ir.ThreeAddressCode;
import com.cunoc.contactoalien.compiler.layout.FunctionNames;
import com.cunoc.contactoalien.compiler.layout.RowViews;
import com.cunoc.contactoalien.compiler.layout.UnsupportedCodeException;
import java.util.ArrayList;
import java.util.List;

/** Quadruples → three-address code in C. Each quadruple is translated by the first translator that handles it. */
public final class CGenerator {

    /** Room that each function leaves after its frame for the native functions it calls. */
    private static final int NATIVE_FRAMES = 100;

    private final IrProgram program;
    private final NativeLibrary natives = new NativeLibrary();
    private final MethodDispatch dispatch;
    private final StringPool strings;
    private final InitialValues initialValues = new InitialValues(natives);
    private final FunctionNames names;
    private final List<QuadrupleTranslator> translators;
    private int lastTemporary;
    private int lastLabel;

    private CGenerator(IrProgram program) {
        this.program = program;
        lastTemporary = program.temporaries();
        lastLabel = program.labels();
        names = new FunctionNames(program);
        dispatch = new MethodDispatch(program, StringPool.EMPTY + 1);
        strings = new StringPool(dispatch);
        translators = List.of(new StringTranslator(), new ArithmeticTranslator(), new ControlFlowTranslator(),
                new DefaultTranslator(), new CallTranslator(names, dispatch), new ArrayTranslator(initialValues),
                new ObjectTranslator(initialValues), new InputOutputTranslator());
    }

    /**
     * The .c file of a program.
     *
     * @throws UnsupportedCodeException if some quadruple has no translation
     */
    public static String generate(IrProgram program) {
        return new CGenerator(program).generate();
    }

    private String generate() {
        List<CFunction> functions = new ArrayList<>();
        String main = "";
        for (IrFunction f : program.functions()) {
            if (f.isMain()) {
                main = translate(f);
            } else {
                functions.add(new CFunction(names.of(f), translate(f)));
            }
        }
        functions.addAll(dispatch.function(program.functions(), names));
        List<CFunction> support = new ArrayList<>(List.of(strings.initializer()));
        support.addAll(natives.functions());
        support.addAll(initialValues.functions());
        return CFileAssembler.assemble(support, functions, main, lastTemporary);
    }

    private String translate(IrFunction function) {
        CWriter out = new CWriter(program.temporaries(), lastLabel);
        RowViews rows = new RowViews(function);
        TemporaryLiveness liveness = new TemporaryLiveness(function, rows);
        int frameSize = function.frame().size() + liveness.maximum();
        CallEmitter calls = new CallEmitter(out, natives, frameSize);
        FunctionContext context = new FunctionContext(function, out, calls, strings, liveness, rows);
        if (!function.isMain()) {
            String end = out.compute("P + " + (frameSize + NATIVE_FRAMES));
            context.require(end + " < STACK_SIZE", "native_error_stack");
        }
        for (int i = 0; i < function.body().size(); i++) {
            Quadruple q = function.body().get(i);
            context.startQuadruple(i);
            if (!q.op().equals("label")) {
                out.comment(ThreeAddressCode.instruction(q));
            }
            translatorOf(q, context).translate(q, context);
        }
        if (!function.isMain() && !endsWithReturn(function)) {
            out.line("return;");
        }
        lastTemporary = Math.max(lastTemporary, out.lastTemporary());
        lastLabel = out.lastLabel();
        return out.text();
    }

    private static boolean endsWithReturn(IrFunction function) {
        List<Quadruple> body = function.body();
        return !body.isEmpty() && body.get(body.size() - 1).op().equals("return");
    }

    private QuadrupleTranslator translatorOf(Quadruple q, FunctionContext context) {
        return translators.stream().filter(t -> t.handles(q, context)).findFirst().orElseThrow(
                () -> new UnsupportedCodeException("la operación '" + q.op() + "' todavía no tiene traducción"));
    }
}
