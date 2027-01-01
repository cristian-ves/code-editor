package com.cunoc.contactoalien.compiler.codegen;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * String literals of the program. Each one is stored once, when the program starts, so its address is a constant.
 * Position 0 of the heap is null and position 1 is the empty string; the method tables go next.
 */
final class StringPool {

    static final int EMPTY = 1;
    /** Marks the end of a string. */
    static final int END = -1;

    private final Map<String, Integer> addresses = new LinkedHashMap<>();
    /** Method tables, which go before the literals. */
    private final MethodDispatch tables;
    private int next;

    StringPool(MethodDispatch tables) {
        this.tables = tables;
        this.next = tables.end();
    }

    String addressOf(String content) {
        if (content.isEmpty()) {
            return String.valueOf(EMPTY);
        }
        Integer address = addresses.get(content);
        if (address == null) {
            address = next;
            addresses.put(content, address);
            next += bytes(content).length + 1;
        }
        return String.valueOf(address);
    }

    /** Fills the start of the heap and leaves H after the last literal. */
    CFunction initializer() {
        CWriter out = new CWriter(0, 0);
        out.assign("heap[" + EMPTY + "]", String.valueOf(END));
        tables.writeTables(out);
        addresses.forEach((content, address) -> {
            int position = address;
            for (byte b : bytes(content)) {
                out.assign("heap[" + position++ + "]", String.valueOf(b & 0xFF));
            }
            out.assign("heap[" + position + "]", String.valueOf(END));
        });
        out.assign("H", String.valueOf(next));
        out.line("return;");
        return new CFunction("init_heap", out.text());
    }

    private static byte[] bytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8);
    }
}
