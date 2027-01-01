package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.MethodTables;
import com.cunoc.contactoalien.compiler.ir.MethodTables.Table;
import com.cunoc.contactoalien.compiler.layout.FunctionNames;
import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The .data section of the program: string literals, flotante constants and method tables, each one with a label. */
final class DataSegment {

    private static final String EMPTY = "string_empty";

    private final MethodTables tables;
    private final Map<ClassType, String> tableLabels = new LinkedHashMap<>();
    private final Map<String, String> strings = new LinkedHashMap<>();
    private final Map<String, String> doubles = new LinkedHashMap<>();

    DataSegment(MethodTables tables) {
        this.tables = tables;
        for (Table table : tables.all()) {
            String name = "class_" + table.type().qualifiedName().replaceAll("\\W+", "_");
            tableLabels.put(table.type(), tableLabels.containsValue(name) ? name + "_" + tableLabels.size() : name);
        }
    }

    String labelOf(ClassType type) {
        return tableLabels.get(type);
    }

    /** Label of a string; equal strings share it. */
    String string(String content) {
        return content.isEmpty() ? EMPTY : strings.computeIfAbsent(content, key -> "string_" + (strings.size() + 1));
    }

    String number(String literal) {
        return doubles.computeIfAbsent(literal, key -> "double_" + (doubles.size() + 1));
    }

    /** @param names gives the label of each function of the tables */
    String text(FunctionNames names) {
        StringBuilder out = new StringBuilder(".data\n.align 3\n");
        doubles.forEach((literal, label) -> out.append(label).append(": .double ").append(literal).append('\n'));
        for (Table table : tables.all()) {
            List<String> functions = new ArrayList<>();
            for (Method method : table.methods()) {
                functions.add(names.find(method.functionName(), 0).map(names::of).orElseThrow());
            }
            out.append(tableLabels.get(table.type())).append(": .word ")
                    .append(functions.isEmpty() ? "0" : String.join(", ", functions)).append('\n');
        }
        out.append(EMPTY).append(": .word 0\n");
        strings.forEach((content, label) -> writeString(out, label, content));
        return out.toString();
    }

    /** The length in bytes and then the bytes in UTF-8. */
    private static void writeString(StringBuilder out, String label, String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        out.append(".align 2\n").append(label).append(": .word ").append(bytes.length).append('\n');
        boolean plain = content.chars().allMatch(c -> c >= ' ' && c < 127 && c != '"' && c != '\\');
        if (plain) {
            out.append("    .ascii \"").append(content).append("\"\n");
            return;
        }
        List<String> values = new ArrayList<>();
        for (byte b : bytes) {
            values.add(String.valueOf(b));
        }
        out.append("    .byte ").append(String.join(", ", values)).append('\n');
    }
}
