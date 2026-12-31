package com.cunoc.contactoalien.compiler.codegen;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A void C function. {@code body} is what goes between its braces. */
record CFunction(String name, String body) {

    private static final Pattern TEMPORARY = Pattern.compile("\\bt(\\d+)\\b");

    String prototype() {
        return "void " + name + "();\n";
    }

    String definition() {
        return "void " + name + "() {\n" + body + "}\n";
    }

    /** Highest number among its temporaries, or 0. */
    int lastTemporary() {
        return TEMPORARY.matcher(body).results().mapToInt(m -> Integer.parseInt(m.group(1))).max().orElse(0);
    }

    /** The same function with every temporary moved {@code offset} numbers forward. */
    CFunction shifted(int offset) {
        return new CFunction(name, TEMPORARY.matcher(body).replaceAll(
                m -> Matcher.quoteReplacement("t" + (Integer.parseInt(m.group(1)) + offset))));
    }
}
