package com.cunoc.contactoalien.compiler.ir;

import java.util.ArrayList;
import java.util.List;

/**
 * A program as functions, in the order they were generated; the main program, if there is one, is the last.
 *
 * @param temporaries number of the last temporary used
 * @param labels      number of the last label used
 */
public record IrProgram(List<IrFunction> functions, int temporaries, int labels) {

    /** Every quadruple, with each function between its {@code func} and {@code endfunc}. */
    public List<Quadruple> quadruples() {
        List<Quadruple> all = new ArrayList<>();
        for (IrFunction f : functions) {
            if (f.isMain()) {
                all.addAll(f.body());
                continue;
            }
            all.add(new Quadruple("func", f.name(), "", ""));
            all.addAll(f.body());
            all.add(new Quadruple("endfunc", f.name(), "", ""));
        }
        return List.copyOf(all);
    }
}
