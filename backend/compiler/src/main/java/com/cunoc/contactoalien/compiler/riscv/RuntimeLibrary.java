package com.cunoc.contactoalien.compiler.riscv;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Native functions used by a program. Each one is a file {@code riscv/native_*.s} of the resources; using a function
 * also includes the ones it calls. They take their arguments in a0-a2 and fa0, leave the result in a0 or fa0, and may
 * change any temporary register, but not s0-s4. They
 * call each other with {@code jal}, which changes only ra, because they are close.
 */
final class RuntimeLibrary {

    private static final Pattern USE = Pattern.compile("^\\s+(?:jal|j) (native_[a-z_]+)$", Pattern.MULTILINE);

    private final Map<String, String> used = new LinkedHashMap<>();

    void use(String name) {
        if (used.containsKey(name)) {
            return;
        }
        String code = load(name);
        used.put(name, code);
        Matcher uses = USE.matcher(code);
        while (uses.find()) {
            use(uses.group(1));
        }
    }

    String text() {
        return String.join("\n", used.values());
    }

    private static String load(String name) {
        try (InputStream file = RuntimeLibrary.class.getResourceAsStream("/riscv/" + name + ".s")) {
            if (file == null) {
                throw new IllegalStateException("Missing native function: " + name);
            }
            return new String(file.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
