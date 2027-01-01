package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.IrProgram;
import com.cunoc.contactoalien.compiler.ir.MethodTables.Table;
import com.cunoc.contactoalien.compiler.ir.MethodTables;
import com.cunoc.contactoalien.compiler.layout.FunctionNames;
import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Method tables in C. They are at the start of the heap, and each object keeps in its first position the address of
 * the table of its class. C has no addresses of functions here, so a table holds numbers: {@code dispatch} runs the
 * function whose number is in M.
 */
final class MethodDispatch {

    static final String FUNCTION = "dispatch";

    private final MethodTables tables;
    private final Map<ClassType, Integer> addresses = new HashMap<>();
    /** Functions that some table holds; the number of each one is its position plus one. */
    private final List<String> functions = new ArrayList<>();
    private final int end;

    /** @param start first free position of the heap */
    MethodDispatch(IrProgram program, int start) {
        tables = program.tables();
        int next = start;
        for (Table table : tables.all()) {
            addresses.put(table.type(), next);
            // One position at least, so that every table has an address of its own.
            next += Math.max(1, table.methods().size());
            for (Method method : table.methods()) {
                if (!functions.contains(method.functionName())) {
                    functions.add(method.functionName());
                }
            }
        }
        end = next;
    }

    /** First position after the tables. */
    int end() {
        return end;
    }

    int addressOf(ClassType type) {
        return addresses.get(type);
    }

    int slotOf(String functionName) {
        return tables.slotOf(functionName);
    }

    void writeTables(CWriter out) {
        for (Table table : tables.all()) {
            int position = addresses.get(table.type());
            for (Method method : table.methods()) {
                out.assign("heap[" + position++ + "]", String.valueOf(numberOf(method.functionName())));
            }
        }
    }

    private int numberOf(String functionName) {
        return functions.indexOf(functionName) + 1;
    }

    /** Empty when the program has no methods. */
    List<CFunction> function(List<IrFunction> program, FunctionNames names) {
        if (functions.isEmpty()) {
            return List.of();
        }
        CWriter out = new CWriter(0, 0);
        for (String name : functions) {
            out.jumpIf("M == " + numberOf(name), "L" + numberOf(name));
        }
        out.line("return;");
        for (String name : functions) {
            IrFunction target = program.stream().filter(f -> f.name().equals(name)).findFirst().orElseThrow();
            out.label("L" + numberOf(name));
            out.line(names.of(target) + "();");
            out.line("return;");
        }
        return List.of(new CFunction(FUNCTION, out.text()));
    }
}
