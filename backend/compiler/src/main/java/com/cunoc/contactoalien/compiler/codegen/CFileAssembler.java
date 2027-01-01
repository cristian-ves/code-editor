package com.cunoc.contactoalien.compiler.codegen;

import java.util.ArrayList;
import java.util.List;

/** Joins the parts of the .c file: header, memory, temporaries, functions and main. */
final class CFileAssembler {

    static final int STACK_SIZE = 200_000;
    /** Every position is a double, which holds any entero and any address without losing digits. */
    static final int HEAP_SIZE = 4_000_000;
    private static final int TEMPORARIES_PER_LINE = 15;

    private CFileAssembler() {
    }

    /**
     * @param support         functions that never recurse; each one gets temporaries of its own, so they do not change
     *                        the ones of their caller
     * @param program         functions of the source program
     * @param main            body of main, after the memory is ready
     * @param lastTemporary   last temporary used by {@code program} and {@code main}
     */
    static String assemble(List<CFunction> support, List<CFunction> program, String main, int lastTemporary) {
        List<CFunction> functions = new ArrayList<>();
        int temporaries = lastTemporary;
        for (CFunction f : support) {
            functions.add(f.shifted(temporaries));
            temporaries += f.lastTemporary();
        }
        functions.addAll(program);

        StringBuilder file = new StringBuilder();
        file.append("#include <stdio.h>\n#include <stdlib.h>\n\n");
        file.append("#define STACK_SIZE ").append(STACK_SIZE).append('\n');
        file.append("#define HEAP_SIZE ").append(HEAP_SIZE).append("\n\n");
        file.append("double stack[STACK_SIZE];\ndouble heap[HEAP_SIZE];\ndouble P;\ndouble H;\ndouble M;\n");
        declareTemporaries(file, temporaries);
        file.append('\n');
        functions.forEach(f -> file.append(f.prototype()));
        functions.forEach(f -> file.append('\n').append(f.definition()));
        file.append("\nint main() {\n    P = 0;\n    init_heap();\n").append(main).append("    return 0;\n}\n");
        return file.toString();
    }

    private static void declareTemporaries(StringBuilder file, int count) {
        for (int first = 1; first <= count; first += TEMPORARIES_PER_LINE) {
            List<String> names = new ArrayList<>();
            for (int i = first; i < first + TEMPORARIES_PER_LINE && i <= count; i++) {
                names.add("t" + i);
            }
            file.append("double ").append(String.join(", ", names)).append(";\n");
        }
    }
}
