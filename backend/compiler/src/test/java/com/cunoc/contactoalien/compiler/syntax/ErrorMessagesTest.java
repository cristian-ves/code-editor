package com.cunoc.contactoalien.compiler.syntax;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.common.Phase;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Spanish wording of lexical and syntax errors, and 1-based columns. */
class ErrorMessagesTest {

    private static List<CompilerError> errors(String source, Language language) {
        return SourceParser.parse(source, language).errors();
    }

    @Test
    void formatIsLineAndColumnInSpanish() {
        CompilerError error = new CompilerError(Phase.SINTACTICO, "Falta ';'", 4, 9);
        assertEquals("Error sintáctico en línea 4, columna 9: Falta ';'", error.format());
        assertEquals("Error léxico en línea 1, columna 1: x", new CompilerError(Phase.LEXICO, "x", 1, 1).format());
    }

    @Test
    void unrecognizedCharacterAtColumnOne() {
        assertEquals(List.of(new CompilerError(Phase.LEXICO, "Carácter no reconocido: '$'", 1, 1)),
                errors("$public class A { }", Language.ZETARIANO));
    }

    @Test
    void unclosedString() {
        List<CompilerError> errors = errors("public class A {\n  void m() { print(\"hola); }\n}\n", Language.ZETARIANO);
        CompilerError first = errors.get(0);
        assertEquals(Phase.LEXICO, first.phase());
        assertEquals(2, first.line());
        assertEquals(20, first.column());
        assertEquals("Cadena sin cerrar: falta la comilla doble de cierre", first.message());
    }

    @Test
    void unclosedBlockComment() {
        List<CompilerError> errors = errors("public class A { }\n/* sin cerrar\n", Language.ZETARIANO);
        assertEquals(List.of(new CompilerError(Phase.LEXICO, "Comentario de bloque sin cerrar: falta '*/'", 2, 1)),
                errors);
    }

    @Test
    void missingToken() {
        List<CompilerError> errors = errors("public class {\n}\n", Language.ZETARIANO);
        assertEquals(List.of(new CompilerError(Phase.SINTACTICO, "Falta identificador antes de '{'", 1, 14)),
                errors);
    }

    @Test
    void extraneousToken() {
        List<CompilerError> errors = errors("public class A {\n  int a;;\n}\n", Language.ZETARIANO);
        assertEquals(Phase.SINTACTICO, errors.get(0).phase());
        assertEquals(2, errors.get(0).line());
        assertEquals(9, errors.get(0).column());
        assertEquals(true, errors.get(0).message().startsWith("Sobra ';'"), errors.get(0).message());
    }

    @Test
    void noViableAlternative() {
        List<CompilerError> errors = errors("public class A {\n  int a = 1;\n}\n", Language.ZETARIANO);
        assertEquals(List.of(new CompilerError(Phase.SINTACTICO,
                "No se reconoce la instrucción en '=' (ninguna alternativa viable)", 2, 9)), errors);
    }

    @Test
    void layoutTokensHaveReadableNames() {
        List<CompilerError> errors = errors("%funciones\ndefinir f():\nretornar 1\n", Language.Y);
        assertEquals("Falta aumento de indentación antes de 'retornar'", errors.get(0).message());
        assertEquals(3, errors.get(0).line());
        assertEquals(1, errors.get(0).column());
    }

    @Test
    void unexpectedEndOfFile() {
        List<CompilerError> errors = errors("public class A {\n", Language.ZETARIANO);
        assertEquals(1, errors.size(), errors.toString());
        assertEquals("Fin de archivo inesperado; se esperaba uno de: 'public', 'private', 'protected', "
                + "'@Override', 'int', 'double', 'char', 'boolean' (y 4 más)", errors.get(0).message());
    }
}
