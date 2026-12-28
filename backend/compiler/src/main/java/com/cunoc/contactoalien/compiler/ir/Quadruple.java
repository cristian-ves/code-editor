package com.cunoc.contactoalien.compiler.ir;

import com.cunoc.contactoalien.compiler.common.TextTable;
import java.util.ArrayList;
import java.util.List;

/** A three-address instruction. Unused fields are empty strings. */
public record Quadruple(String op, String arg1, String arg2, String result) {

    /** The instructions as a numbered table, in Spanish. */
    public static String toText(List<Quadruple> quadruples) {
        List<List<String>> rows = new ArrayList<>();
        for (Quadruple q : quadruples) {
            rows.add(List.of(String.valueOf(rows.size() + 1), q.op(), q.arg1(), q.arg2(), q.result()));
        }
        return TextTable.format(List.of("#", "operador", "argumento 1", "argumento 2", "resultado"), rows);
    }
}
