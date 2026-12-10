package com.cunoc.contactoalien.compiler.syntax;

import static com.cunoc.contactoalien.compiler.common.Phase.LEXICO;
import static com.cunoc.contactoalien.compiler.common.Phase.SINTACTICO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.common.Phase;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Each invalid sample reports exactly the expected errors: phase, line and column. */
class InvalidSamplesTest {

    private record Expected(Phase phase, int line, int column) {
    }

    private static List<CompilerError> errorsOf(String sample, Language language) {
        return SourceParser.parse(Samples.read(Samples.file(sample)), language).errors();
    }

    private static void assertPositions(List<Expected> expected, List<CompilerError> actual) {
        List<Expected> positions = actual.stream()
                .map(e -> new Expected(e.phase(), e.line(), e.column()))
                .toList();
        assertEquals(expected, positions, actual.toString());
    }

    @Test
    void y() {
        List<CompilerError> errors = errorsOf("y/invalid/errores.y", Language.Y);
        assertPositions(List.of(
                new Expected(LEXICO, 3, 18),      // '$'
                new Expected(SINTACTICO, 3, 20),  // the '2' after the bad character
                new Expected(LEXICO, 6, 7),       // one indentation error, no cascade
                new Expected(SINTACTICO, 7, 16)), // second 'x'
                errors);
        assertEquals("Carácter no reconocido: '$'", errors.get(0).message());
        assertEquals("La indentación no coincide con ningún bloque abierto", errors.get(2).message());
        assertEquals("Sobra 'x'; se esperaba ';' o salto de línea", errors.get(3).message());
    }

    @Test
    void zetariano() {
        List<CompilerError> errors = errorsOf("zetariano/invalid/Errores.z", Language.ZETARIANO);
        assertPositions(List.of(
                new Expected(LEXICO, 4, 15),      // '#'
                new Expected(SINTACTICO, 4, 17),  // '2'
                new Expected(SINTACTICO, 5, 9)),  // 'a = ;'
                errors);
        assertEquals("Carácter no reconocido: '#'", errors.get(0).message());
        assertTrue(errors.get(2).message().startsWith("Token inesperado ';'; se esperaba uno de: "),
                errors.get(2).message());
    }

    @Test
    void pig() {
        List<CompilerError> errors = errorsOf("pig/invalid/errores.pig", Language.PIG);
        assertPositions(List.of(
                new Expected(LEXICO, 3, 18),      // '@'
                new Expected(SINTACTICO, 5, 8)),  // 'edad = * 2;'
                errors);
        assertEquals("Carácter no reconocido: '@'", errors.get(0).message());
        assertTrue(errors.get(1).message().startsWith("Sobra '*'"), errors.get(1).message());
    }
}
