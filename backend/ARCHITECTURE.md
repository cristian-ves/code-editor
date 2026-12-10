# Arquitectura del backend

## Módulos

| Módulo | Packaging | Contenido |
|---|---|---|
| `backend/` (padre) | `pom` | Java 17, UTF-8 y versiones centralizadas (ANTLR 4.13.2, JUnit 5, plugins). |
| `backend/compiler` | `jar` | Compilador de Y, Zetariano y Pig Latin. Sin Spring. |
| `backend/api` *(futuro)* | `jar` | API REST con Spring Boot; dependerá de `compiler`. |

## Paquetes de `compiler`

Paquete base: `com.cunoc.contactoalien.compiler`.

| Paquete | Responsabilidad |
|---|---|
| `common` | Errores, posición en el código (línea/columna), fases. |
| `syntax` | Lexers y parsers generados, `YIndentLexerBase`, AstBuilders (uno por lenguaje), listener de errores. |
| `syntax.y`, `syntax.zetariano`, `syntax.pig` | Código que ANTLR genera para cada lenguaje (y `YIndentLexerBase` en `syntax.y`). |
| `ast` | Nodos del AST (`sealed interface` + `record`) y `AstVisitor<R>`. **No depende de ANTLR.** |
| `ast.render` | Árbol en texto, DOT y PNG (comando `dot`). |
| `types` | `Type` y `TypeTable`. |
| `symbols` | `Symbol`, `Scope` y `SymbolTable`. |
| `semantic` | `SemanticAnalyzer`. |
| `pipeline` | `Compiler`: código → errores, AST y tablas. |
| `cli` | `Main` para `java -jar ... -f archivo`. |

Dependencias permitidas (de arriba hacia abajo):

```
cli → pipeline → semantic → symbols, types → ast → common
               → syntax ─────────────────────↗
```

`syntax` conoce ANTLR y `ast`; `ast` y todo lo que está por debajo de `syntax` no conocen ANTLR.

## Gramáticas

En `compiler/src/main/antlr4/com/cunoc/contactoalien/compiler/syntax/{y,zetariano,pig}/`. La carpeta define el
paquete del código generado (no se usa `@header`). El plugin genera visitors (`visitor=true`) y no listeners.

| Lenguaje | Extensión | Gramáticas | Regla inicial | Notas |
|---|---|---|---|---|
| Y | `.y` | `YLexer.g4`, `YParser.g4` | `program` | `superClass = YIndentLexerBase` genera INDENT/DEDENT. |
| Zetariano | `.z` | `ZetarianoLexer.g4`, `ZetarianoParser.g4` | `classDeclaration` | |
| Pig Latin | `.pig` | `PigLexer.g4`, `PigParser.g4` | `program` | |

## Flujo

```
código fuente
   │  CharStreams
   ▼
tokens            Lexer generado (+ YIndentLexerBase en Y)       ─┐ errores léxicos
   │  CommonTokenStream                                          │ (línea, columna)
   ▼                                                             │
parse tree        Parser generado                                ─┤ errores sintácticos
   │  AstBuilder (visitor de ANTLR, uno por lenguaje)            │ si hay errores, se detiene
   ▼                                                             │
AST               records de `ast`                               │
   │  SemanticAnalyzer (AstVisitor, dos pasadas)                 │
   ▼                                                             │
tablas + errores  TypeTable, SymbolTable, errores semánticos     ─┘
   │
   ▼
reportes / render (texto, DOT, PNG)
```

`pipeline.Compiler` encadena las fases y devuelve errores, AST y tablas; `cli.Main` y la futura API lo usan.

## Errores

- `common.CompilerError(phase, message, line, column)`: línea y columna **desde 1**; `format()` da
  `Error sintáctico en línea 4, columna 9: ...`. `common.Phase`: `LEXICO`, `SINTACTICO`, `SEMANTICO`.
- `syntax.ErrorCollector`: listener único para lexer y parser; traduce los mensajes léxicos de ANTLR
  ("Carácter no reconocido", "Cadena sin cerrar", "Comentario de bloque sin cerrar") y ordena por posición.
- `syntax.SpanishErrorStrategy`: subclase de `DefaultErrorStrategy` que conserva la recuperación de ANTLR pero redacta
  en español token inesperado, faltante, sobrante y "ninguna alternativa viable". `TokenNames` da nombres legibles
  (`'si'`, `identificador`, `salto de línea`, `fin de archivo`, …).
- Los errores de indentación de `YIndentLexerBase` son errores **léxicos**, ya en español.

## Fachada de parseo

`syntax.SourceParser.parse(código, Language)` → `ParseResult(language, tree, ruleNames, vocabulary, errors)`:
crea lexer y parser, quita los listeners de consola, instala `ErrorCollector` y `SpanishErrorStrategy`, y ejecuta la
regla inicial. Si `hasErrors()`, el árbol está incompleto y no se usa. `Language.fromFileName/fromPath` detecta el
lenguaje por extensión (`.y`, `.z`, `.pig`).

## YIndentLexerBase

Mantiene una pila de marcos:

| Marco | Se abre con | Comportamiento |
|---|---|---|
| raíz | inicio del archivo | niveles de indentación desde 0 |
| bloque de llaves | `{` de una línea de `elegir (...)` | niveles propios; la base es la primera línea dentro; antes de `}` se cierran los niveles abiertos |
| agrupación | `(`, `[`, `{` de literal o de parámetro | los saltos de línea no cuentan (ni NEWLINE ni INDENT/DEDENT) |

- Solo se emite INDENT si la línea anterior abre bloque (termina en `:`, `entonces`, `hacer` o `contrario`).
- Una línea mal indentada (más adentro sin abrir bloque, o hacia afuera a un nivel que no existe) da **un** error y se
  trata como si estuviera en el nivel actual, así que no hay errores en cascada.
- Las líneas que solo tienen comentarios (`//` o `/* */`, aunque ocupe varias líneas) se ignoran; una línea que
  empieza con `/* */` seguida de código es una línea con código.

## CLI

```
java -jar backend/compiler/target/compiler.jar -f archivo [--tree]
```

- Código de salida: `0` sin errores, `1` con errores léxicos o sintácticos, `2` por un uso incorrecto (sin argumentos,
  archivo inexistente, extensión desconocida).
- Los errores van a la salida de error; "Análisis correcto" y el árbol (`--tree`) van a la salida estándar.
- El jar lo arma `maven-shade-plugin` con el runtime de ANTLR adentro.

## Pruebas

- `compiler/src/test/resources/samples/{y,zetariano,pig}/`: ejemplos válidos de cada lenguaje.
- `compiler/src/test/resources/samples/{y,zetariano,pig}/invalid/`: un ejemplo con errores por lenguaje.
- `SyntaxSmokeTest`: cada ejemplo válido se parsea sin errores; en Y aparecen INDENT y DEDENT balanceados.
- `InvalidSamplesTest`: fase, línea y columna de cada error de los ejemplos inválidos.
- `ErrorMessagesTest`, `LanguageTest`: mensajes en español, columnas desde 1, detección por extensión.
- `YIndentLexerTest`: secuencia de tokens esperada para cada corrección de `YIndentLexerBase`.
- `MainTest`: códigos de salida y mensajes del CLI.
