package com.cunoc.contactoalien.compiler.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cunoc.contactoalien.compiler.syntax.Samples;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class MainTest {

    private final ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errBytes = new ByteArrayOutputStream();

    private int run(String... args) {
        return Main.run(args,
                new PrintStream(outBytes, true, StandardCharsets.UTF_8),
                new PrintStream(errBytes, true, StandardCharsets.UTF_8));
    }

    private String out() {
        return outBytes.toString(StandardCharsets.UTF_8);
    }

    private String err() {
        return errBytes.toString(StandardCharsets.UTF_8);
    }

    private static String sample(String relative) {
        return Samples.file(relative).toString();
    }

    @Test
    void validFileExitsWithZero() {
        assertEquals(Main.EXIT_OK, run("-f", sample("y/demo.y")));
        assertTrue(out().contains("Análisis correcto"), out());
        assertEquals("", err());
    }

    @Test
    void treeOptionPrintsTheParseTree() {
        assertEquals(Main.EXIT_OK, run("-f", sample("pig/demo.pig"), "--tree"));
        assertTrue(out().contains("\nprogram\n"), out());
        assertTrue(out().contains("maiorSection"), out());
    }

    @Test
    void invalidFileExitsWithOneAndPrintsEachError() {
        for (String file : new String[] {"y/invalid/errores.y", "zetariano/invalid/Errores.z",
                "pig/invalid/errores.pig"}) {
            outBytes.reset();
            errBytes.reset();
            assertEquals(Main.EXIT_ERRORS, run("-f", sample(file)), file);
            assertFalse(out().contains("Análisis correcto"), file);
        }
        assertTrue(err().contains("Error léxico en línea 3, columna 18: Carácter no reconocido: '@'"), err());
        assertTrue(err().contains("Error sintáctico en línea 5, columna 8: "), err());
    }

    @Test
    void noArgumentsPrintsUsage() {
        assertEquals(Main.EXIT_USAGE, run());
        assertTrue(err().contains("Uso: java -jar compiler.jar -f <archivo>"), err());
    }

    @Test
    void missingFilePrintsUsageWithoutStackTrace() {
        assertEquals(Main.EXIT_USAGE, run("-f", "no/existe.y"));
        assertTrue(err().contains("No existe el archivo"), err());
        assertTrue(err().contains("Uso:"), err());
        assertFalse(err().contains("Exception"), err());
    }

    @Test
    void missingFileNameAfterFlag() {
        assertEquals(Main.EXIT_USAGE, run("-f"));
        assertTrue(err().contains("Falta el nombre del archivo"), err());
    }

    @Test
    void unknownExtensionAndUnknownArgument() {
        assertEquals(Main.EXIT_USAGE, run("-f", Samples.dir("y").resolve("../../samples").toString()));
        errBytes.reset();
        assertEquals(Main.EXIT_USAGE, run("--otra"));
        assertTrue(err().contains("Argumento desconocido: --otra"), err());
    }
}
