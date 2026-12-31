package com.cunoc.contactoalien.compiler.ir;

import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Type;
import java.util.List;

/**
 * Body of a function, method or constructor as quadruples, with what is needed to place it in memory.
 *
 * @param name    name used by the calls, e.g. "Persona.getNombre"; empty for the main program
 * @param file    number of the source file it comes from
 * @param params  names of its parameters inside {@code frame}; the first one is "this" in methods and constructors
 */
public record IrFunction(String name, int file, Language language, List<String> params, Type returns,
        List<Quadruple> body, FrameLayout frame) {

    public boolean isMain() {
        return name.isEmpty();
    }

    public boolean isMember() {
        return !params.isEmpty() && params.get(0).equals("this");
    }
}
