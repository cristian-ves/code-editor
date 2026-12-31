package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Parameters, calls, creation of objects and returns. The {@code param} quadruples are kept until their call, which first saves the
 * temporaries that are still needed and then writes the arguments in the new frame.
 */
final class CallTranslator implements QuadrupleTranslator {

    private final FunctionNames names;
    private final List<String> params = new ArrayList<>();

    CallTranslator(FunctionNames names) {
        this.names = names;
    }

    @Override
    public boolean handles(Quadruple q, FunctionContext f) {
        return switch (q.op()) {
            case "param", "call", "new", "return" -> true;
            default -> false;
        };
    }

    @Override
    public void translate(Quadruple q, FunctionContext f) {
        switch (q.op()) {
            case "param" -> params.add(q.arg1());
            case "call" -> call(q, f);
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
        Optional<IrFunction> found = names.find(q.arg1(), f.function().file());
        if (found.isEmpty() && isDefaultConstructor(q.arg1(), args)) {
            return;
        }
        IrFunction target = found.orElseThrow(
                () -> new UnsupportedCodeException("no se encontró el código de '" + q.arg1() + "'"));
        requireSameMatrices(target, f);
        if (target.isMember() && !args.get(0).equals("this")) {
            f.requireNotNull(f.load(args.get(0)));
        }
        f.saveTemporaries();
        for (int i = 0; i < args.size(); i++) {
            f.calls().argument(i, f.load(args.get(i)));
        }
        String result = f.calls().invoke(names.of(target), !q.result().isEmpty());
        f.restoreTemporaries();
        if (result != null) {
            f.store(q.result(), result);
        }
    }

    /** {@code super()} of a class that declares no constructor: there is nothing to run. */
    private static boolean isDefaultConstructor(String name, List<String> args) {
        String[] parts = name.split("\\.");
        return parts.length == 2 && parts[0].equals(parts[1]) && args.equals(List.of("this"));
    }

    /** Reserves the object and calls its constructor, if there is one, with the object as {@code this}. */
    private void create(Quadruple q, FunctionContext f) {
        List<String> args = takeParams();
        Type type = f.typeOf(q.result());
        Optional<IrFunction> constructor = names.find(type.name() + "." + q.arg1(), f.function().file());
        String object = f.calls().get("native_alloc", String.valueOf(HeapLayout.sizeOf(type)));
        if (constructor.isPresent()) {
            requireSameMatrices(constructor.get(), f);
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

    /** Zetariano keeps a matrix as an array of arrays and the other languages flatten it. */
    private static void requireSameMatrices(IrFunction target, FunctionContext f) {
        boolean sameLayout = (target.language() == Language.ZETARIANO) == (f.language() == Language.ZETARIANO);
        List<Type> types = new ArrayList<>(target.params().stream().map(target.frame()::typeOf).toList());
        types.add(target.returns());
        if (!sameLayout && types.stream().anyMatch(t -> t instanceof ArrayType a && a.dimensions() > 1)) {
            throw new UnsupportedCodeException("'" + target.name()
                    + "' intercambia una matriz de Zetariano con otro lenguaje");
        }
    }

    private List<String> takeParams() {
        List<String> taken = List.copyOf(params);
        params.clear();
        return taken;
    }
}
