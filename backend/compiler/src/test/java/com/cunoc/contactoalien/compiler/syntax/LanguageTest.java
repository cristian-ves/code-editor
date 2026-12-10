package com.cunoc.contactoalien.compiler.syntax;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LanguageTest {

    @Test
    void detectsLanguageByExtension() {
        assertEquals(Optional.of(Language.Y), Language.fromFileName("funciones.y"));
        assertEquals(Optional.of(Language.ZETARIANO), Language.fromFileName("A.z"));
        assertEquals(Optional.of(Language.PIG), Language.fromFileName("principal.pig"));
        assertEquals(Optional.of(Language.PIG), Language.fromFileName("PRINCIPAL.PIG"));
        assertEquals(Optional.of(Language.Y), Language.fromPath(Path.of("dir.z", "archivo.y")));
    }

    @Test
    void unknownExtensions() {
        assertEquals(Optional.empty(), Language.fromFileName("pom.xml"));
        assertEquals(Optional.empty(), Language.fromFileName("sin_extension"));
        assertEquals(Optional.empty(), Language.fromFileName("punto."));
    }
}
