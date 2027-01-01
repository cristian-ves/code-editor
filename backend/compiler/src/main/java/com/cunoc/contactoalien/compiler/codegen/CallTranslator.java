package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.layout.FunctionNames;
import com.cunoc.contactoalien.compiler.layout.HeapLayout;
import com.cunoc.contactoalien.compiler.layout.MatrixRules;
import com.cunoc.contactoalien.compiler.layout.UnsupportedCodeException;
import com.cunoc.contactoalien.compiler.types.ClassType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Parameters, calls, creation of objects and returns. The {@code param} quadruples are kept until their call, which first saves the
 * temporaries that are still needed and then writes the arguments in the new frame.
 */
final class CallTranslator implements QuadrupleTranslator {

    /** Quadruples that run a function of the program. */
    static final Set<String> CALLS = Set.of("call", "callv", "new");

    private final FunctionNames names;
    private final MethodDispatch dispatch;
    private final List<String> params = new ArrayList<>();

    CallTranslator(FunctionNames names, MethodDispatch dispatch) {
        this.names = names;
        this.dispatch = dispatch;
    }

    @Override
    public boolean handles(Quadruple q, FunctionContext f) {
        return CALLS.contains(q.op()) || q.op().equals("param") || q.op().equals("return");
    }

    @Override
    public void translate(Quadruple q, FunctionContext f) {
        switch (q.op()) {
            case "param" -> params.add(q.arg1());
            case "call", "callv" -> call(q, f);
            case "new" -> create(q, f);
            default -> {
                if (!q.arg1().isEmpty()) {
                    f.out().assign(f.slot(0), f.load(q.arg1()));
                }
                f.out().line("return;");
            }
        }
    }

    private void call(Quadruple q, FunctionContext f) {
        List<String> args = takeParams();
        IrFunction target = names.find(q.arg1(), f.function().file()).orElseThrow(
                () -> new UnsupportedCodeException("no se encontró el código de '" + q.arg1() + "'"));
        MatrixRules.checkCall(f.function(), target);
        if (target.isMember() && !args.get(0).equals("this")) {
            f.requireNotNull(f.load(args.get(0)));
        }
        if (q.op().equals("callv")) {
            selectMethod(q, f.load(args.get(0)), f);
        }
        f.saveTemporaries();
        for (int i = 0; i < args.size(); i++) {
            f.calls().argument(i, f.load(args.get(i)));
        }
        String function = q.op().equals("callv") ? MethodDispatch.FUNCTION : names.of(target);
        String result = f.calls().invoke(function, !q.result().isEmpty());
        f.restoreTemporaries();
        if (result != null) {
            f.store(q.result(), result);
        }
    }

    /** Object → method table of its class → number of the function at the position of the method. */
    private void selectMethod(Quadruple q, String object, FunctionContext f) {
        String table = f.out().compute("heap[(int)" + object + "]");
        int slot = dispatch.slotOf(q.arg1());
        String entry = slot == 0 ? table : f.out().compute(table + " + " + slot);
        f.out().assign("M", "heap[(int)" + entry + "]");
    }

    /** Reserves the object and calls its constructor, if there is one, with the object as {@code this}. */
    private void create(Quadruple q, FunctionContext f) {
        List<String> args = takeParams();
        ClassType type = (ClassType) f.typeOf(q.result());
        // "modelos.Persona(String)" → "modelos.Persona.Persona(String)"
        String params = q.arg1().substring(type.qualifiedName().length());
        Optional<IrFunction> constructor = names.find(type.qualifiedName() + "." + type.name() + params,
                f.function().file());
        String object = f.calls().get("native_alloc", String.valueOf(HeapLayout.sizeOf(type)));
        f.out().assign("heap[(int)" + object + "]", String.valueOf(dispatch.addressOf(type)));
        if (constructor.isPresent()) {
            MatrixRules.checkCall(f.function(), constructor.get());
            f.saveTemporaries();
            f.calls().argument(0, object);
            for (int i = 0; i < args.size(); i++) {
                f.calls().argument(i + 1, f.load(args.get(i)));
            }
            f.calls().invoke(names.of(constructor.get()), false);
            // The constructor may have changed every temporary, but not its "this".
            object = f.calls().argumentAfterCall(0);
            f.restoreTemporaries();
        }
        f.store(q.result(), object);
    }

    private List<String> takeParams() {
        List<String> taken = List.copyOf(params);
        params.clear();
        return taken;
    }
}
