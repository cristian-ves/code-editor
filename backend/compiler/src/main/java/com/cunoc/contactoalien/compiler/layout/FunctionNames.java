package com.cunoc.contactoalien.compiler.layout;

import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.IrProgram;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Finds the function a call names and gives each function a valid and unique name in C. */
public final class FunctionNames {

    private final List<IrFunction> functions;
    private final Map<IrFunction, String> names = new IdentityHashMap<>();

    public FunctionNames(IrProgram program) {
        functions = program.functions();
        Set<String> taken = new HashSet<>();
        for (IrFunction f : functions) {
            // "Persona.Persona(String, int)" → "fn_Persona_Persona_String_int"
            String base = "fn_" + f.name().replaceAll("\\W+", "_").replaceAll("_$", "");
            String name = base;
            for (int i = 2; !taken.add(name); i++) {
                name = base + "_" + i;
            }
            names.put(f, name);
        }
    }

    public String of(IrFunction function) {
        return names.get(function);
    }

    /** The function called {@code name}; one of the same file goes before those of other files. */
    public Optional<IrFunction> find(String name, int file) {
        List<IrFunction> found = functions.stream().filter(f -> !f.isMain() && f.name().equals(name)).toList();
        return found.stream().filter(f -> f.file() == file).findFirst().or(() -> found.stream().findFirst());
    }
}
