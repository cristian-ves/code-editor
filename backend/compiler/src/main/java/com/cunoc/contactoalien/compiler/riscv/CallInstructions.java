package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.MethodTables;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.layout.FunctionNames;
import com.cunoc.contactoalien.compiler.layout.HeapLayout;
import com.cunoc.contactoalien.compiler.layout.MatrixRules;
import com.cunoc.contactoalien.compiler.layout.UnsupportedCodeException;
import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Parameters, calls, creation of objects and returns. The {@code param} quadruples are kept until their call, which
 * writes the arguments below sp: there is where the frame of the called function starts.
 */
final class CallInstructions implements InstructionTranslator {

    private static final int WORD = 4;

    private final FunctionNames names;
    private final MethodTables tables;
    private final List<String> params = new ArrayList<>();

    CallInstructions(FunctionNames names, MethodTables tables) {
        this.names = names;
        this.tables = tables;
    }

    @Override
    public boolean handles(Quadruple q, FrameContext f) {
        return switch (q.op()) {
            case "param", "call", "callv", "new", "return" -> true;
            default -> false;
        };
    }

    @Override
    public void translate(Quadruple q, FrameContext f) {
        switch (q.op()) {
            case "param" -> params.add(q.arg1());
            case "new" -> create(q, f);
            case "return" -> {
                if (!q.arg1().isEmpty()) {
                    f.loadAs(f.function().returns(), q.arg1(), "a0", "fa0");
                }
                leave(f.out());
            }
            default -> call(q, f);
        }
    }

    /** Gives back the frame and returns to the caller. */
    static void leave(AsmWriter out) {
        out.line("lw ra, -4(s0)");
        out.line("mv sp, s0");
        out.line("lw s0, -8(s0)");
        out.line("ret");
    }

    private void call(Quadruple q, FrameContext f) {
        List<String> args = takeParams();
        IrFunction target = names.find(q.arg1(), f.function().file()).orElseThrow(
                () -> new UnsupportedCodeException("no se encontró el código de '" + q.arg1() + "'"));
        MatrixRules.checkCall(f.function(), target);
        if (target.isMember() && !args.get(0).equals("this")) {
            f.load(args.get(0), "t0");
            f.requireNotNull("t0");
        }
        writeArguments(args, target, 0, f);
        if (q.op().equals("callv")) {
            // Object → method table of its class → function at the position of the method.
            f.load(args.get(0), "t0");
            f.out().line("lw t0, " + HeapLayout.METHOD_TABLE * Cells.SIZE + "(t0)");
            f.out().access("lw", "t0", tables.slotOf(q.arg1()) * WORD, "t0");
            f.out().line("jalr t0");
        } else {
            f.out().call(names.of(target));
        }
        if (!q.result().isEmpty()) {
            f.store(q.result(), Cells.result(f.typeOf(q.result())));
        }
    }

    /** Each argument, with the type of its parameter, in the position that the parameter has in its frame. */
    private static void writeArguments(List<String> args, IrFunction target, int first, FrameContext f) {
        for (int i = 0; i < args.size(); i++) {
            Type type = target.frame().typeOf(target.params().get(first + i));
            String register = f.loadAs(type, args.get(i), "t0", "ft0");
            f.out().access(Cells.store(type), register, FrameContext.offsetOf(first + i + 1), "sp");
        }
    }

    /** Reserves the object and calls its constructor, if there is one, with the object as {@code this}. */
    private void create(Quadruple q, FrameContext f) {
        List<String> args = takeParams();
        ClassType type = (ClassType) f.typeOf(q.result());
        // "modelos.Persona(String)" → "modelos.Persona.Persona(String)"
        String suffix = q.arg1().substring(type.qualifiedName().length());
        Optional<IrFunction> constructor = names.find(type.qualifiedName() + "." + type.name() + suffix,
                f.function().file());
        f.out().line("li a0, " + HeapLayout.sizeOf(type));
        f.run("native_alloc");
        f.out().line("la t0, " + f.data().labelOf(type));
        f.out().line("sw t0, " + HeapLayout.METHOD_TABLE * Cells.SIZE + "(a0)");
        f.store(q.result(), "a0");
        if (constructor.isPresent()) {
            MatrixRules.checkCall(f.function(), constructor.get());
            writeArguments(List.of(q.result()), constructor.get(), 0, f);
            writeArguments(args, constructor.get(), 1, f);
            f.out().call(names.of(constructor.get()));
        }
    }

    private List<String> takeParams() {
        List<String> taken = List.copyOf(params);
        params.clear();
        return taken;
    }
}
