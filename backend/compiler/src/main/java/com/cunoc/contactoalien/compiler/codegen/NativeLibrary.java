package com.cunoc.contactoalien.compiler.codegen;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Native functions used by a program. Each one is a file {@code c3d/native_*.c} of the resources; using a function
 * also includes the ones it calls.
 */
final class NativeLibrary {

    private static final Pattern CALL = Pattern.compile("\\b(native_\\w+)\\(\\)");
    private static final Pattern DEFINITION = Pattern.compile("void \\w+\\(\\) \\{\\R(.*)}\\s*", Pattern.DOTALL);

    private final Map<String, CFunction> used = new LinkedHashMap<>();

    void use(String name) {
        if (used.containsKey(name)) {
            return;
        }
        CFunction function = load(name);
        used.put(name, function);
        Matcher calls = CALL.matcher(function.body());
        while (calls.find()) {
            use(calls.group(1));
        }
    }

    List<CFunction> functions() {
        return new ArrayList<>(used.values());
    }

    private static CFunction load(String name) {
        try (InputStream file = NativeLibrary.class.getResourceAsStream("/c3d/" + name + ".c")) {
            if (file == null) {
                throw new IllegalStateException("Missing native function: " + name);
            }
            Matcher definition = DEFINITION.matcher(new String(file.readAllBytes(), StandardCharsets.UTF_8));
            if (!definition.matches()) {
                throw new IllegalStateException("Malformed native function: " + name);
            }
            return new CFunction(name, definition.group(1));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
