# Manual técnico

Contacto Alien compila tres lenguajes que trabajan juntos: **Y** (`.y`, funciones y estructuras), **Zetariano** (`.z`, clases) y **Pig Latin** (`.pig`, programa principal). De un `.pig` se generan cuartetas, código C y código RISC-V.

## 1. Tecnologías

| Parte | Tecnología | Uso |
|---|---|---|
| Compilador | Java 21 | Todas las fases |
| Compilador | ANTLR 4.13.2 | Analizadores léxicos y sintácticos |
| Construcción | Maven (módulos `compiler` y `api`) | Compilar, probar y empaquetar |
| API | Spring Boot 4.2.0 | Servicio HTTP en el puerto 8080 |
| Ejecución en C | gcc | Compila el C generado |
| Ejecución en RISC-V | RARS 1.6 (incluido en la API) | Ensambla y simula RV32IMFD |
| Interfaz | React 19, TypeScript, Vite, Material UI | Editor, resultados y consola |
| Interfaz | Viz.js, JSZip | Dibujo del árbol y archivos `.zip` |
| Pruebas | JUnit 5 | Pruebas del compilador |

### Requisitos e instalación

Java 21, Maven, Node.js 20.19 o superior y gcc.

```bash
# API en http://localhost:8080
cd backend
mvn package
java -jar api/target/api.jar

# Interfaz en http://localhost:5173
cd frontend
npm install
npm run dev
```

## 2. Organización

```
backend/
  compiler/   compilador y línea de comandos
  api/        servicio HTTP; RARS en src/main/resources/tools/
frontend/     interfaz web
docs/         manuales
```

Paquetes de `com.cunoc.contactoalien.compiler`:

| Paquete | Responsabilidad |
|---|---|
| `syntax` | Gramáticas, errores léxicos y sintácticos, construcción del AST |
| `ast` | Nodos del árbol, visitante y dibujo |
| `pipeline` | Orden de las fases, carga de archivos, imports y paquetes |
| `types` | Tipos, clases, miembros y reglas de operación |
| `symbols` | Ámbitos y tabla de símbolos |
| `semantic` | Análisis semántico |
| `ir` | Cuartetas, tablas de métodos y código de tres direcciones |
| `layout` | Posiciones en memoria que comparten C y RISC-V |
| `codegen` | Generador de C |
| `riscv` | Generador de RISC-V |
| `cli` | Línea de comandos |

## 3. Flujo de compilación

```mermaid
flowchart LR
    A[Archivo y sus imports] --> B[Léxico y sintáctico]
    B --> C[AST]
    C --> D[Semántico]
    D --> E[Cuartetas]
    E --> F[C]
    E --> G[RISC-V]
    F --> H[gcc]
    G --> I[RARS]
```

1. `SourceLoader` lee el archivo y los que necesita, y arma el AST de cada uno.
2. `ProgramAnalysis` pasa todos los archivos juntos por el análisis semántico: registra tipos, enlaza superclases, declara miembros y revisa cuerpos.
3. Si no hay errores, `QuadrupleGenerator` escribe las cuartetas en un `IrProgram`.
4. `CGenerator` y `RiscvGenerator` reciben ese mismo `IrProgram`. Ninguno ve el AST.

Con errores léxicos o sintácticos, ese archivo no pasa al semántico. Con cualquier error, no se genera código.

## 4. Diagrama de clases del compilador

### Fases

```mermaid
classDiagram
    class Compiler {
        +compile(source, language, path, imports) CompilationResult
    }
    class CompilationResult {
        +ast
        +symbols
        +types
        +errors
        +quadruples
        +cCode
        +riscvCode
        +hasErrors() boolean
    }
    class SourceLoader {
        +load(source, language, path, resolver) List~SourceUnit~
    }
    class SourceUnit {
        +path() String
        +ast() Program
        +analyzer() SemanticAnalyzer
        +links() List~Link~
    }
    class SourceParser {
        +parse(source, language) ParseResult
    }
    class ImportResolver {
        <<interface>>
    }
    class ProgramAnalysis {
        +run()
        +errorsOf(main) List~CompilerError~
    }
    Compiler ..> SourceLoader
    Compiler ..> ProgramAnalysis
    Compiler ..> QuadrupleGenerator
    Compiler ..> CGenerator
    Compiler ..> RiscvGenerator
    Compiler ..> CompilationResult
    SourceLoader ..> SourceParser
    SourceLoader --> ImportResolver
    SourceLoader ..> PigImports
    SourceLoader ..> ClassImports
    SourceLoader ..> PackageRules
    SourceLoader o-- SourceUnit
    ProgramAnalysis o-- SourceUnit
    SourceUnit --> SemanticAnalyzer
```

### Análisis semántico y tipos

```mermaid
classDiagram
    class AstVisitor~R~ {
        <<interface>>
    }
    class SemanticAnalyzer {
        +registerTypes(program)
        +linkSuperclasses()
        +reportCycles()
        +declareMembers(program)
        +analyzeBodies(program)
        +typeOf(expr) Type
        +methodOf(expr) Method
    }
    class TypeTable {
        +lookup(name) Type
        +binary(op, left, right) Type
        +unary(op, operand) Type
        +isAssignable(target, value) boolean
    }
    class Type {
        <<interface>>
    }
    class ClassType {
        +superclass() ClassType
        +findAttribute(name) Attribute
        +methods() List~Method~
        +isSubclassOf(other) boolean
    }
    class Method {
        +owner
        +name
        +signature
        +visibility
    }
    class Attribute {
        +owner
        +name
        +type
        +visibility
    }
    AstVisitor <|.. SemanticAnalyzer
    SemanticAnalyzer --> TypeTable
    SemanticAnalyzer --> SymbolTable
    SymbolTable o-- Symbol
    SemanticAnalyzer ..> AccessRules
    SemanticAnalyzer ..> OverrideRules
    SemanticAnalyzer ..> ConstructorRules
    SemanticAnalyzer ..> ClassHierarchy
    SemanticAnalyzer ..> Overloads
    SemanticAnalyzer ..> ConstantExpressions
    SemanticAnalyzer ..> ArraySizes
    SemanticAnalyzer ..> FlowAnalysis
    TypeTable o-- Type
    Type <|.. ClassType
    Type <|.. StructType
    Type <|.. ArrayType
    ClassType o-- Attribute
    ClassType o-- Method
```

### Cuartetas y generadores

```mermaid
classDiagram
    class QuadrupleGenerator {
        +generate(program)
    }
    class IrBuilder {
        +build() IrProgram
    }
    class IrProgram {
        +functions
        +tables
        +quadruples() List~Quadruple~
    }
    class IrFunction {
        +name
        +params
        +body
        +frame
    }
    class Quadruple {
        +op
        +arg1
        +arg2
        +result
    }
    class CGenerator {
        +generate(program) String
    }
    class QuadrupleTranslator {
        <<interface>>
        +handles(q, f) boolean
        +translate(q, f)
    }
    class RiscvGenerator {
        +generate(program) String
    }
    class InstructionTranslator {
        <<interface>>
        +handles(q, f) boolean
        +translate(q, f)
    }
    QuadrupleGenerator --> IrBuilder
    IrBuilder ..> IrProgram
    IrProgram o-- IrFunction
    IrProgram --> MethodTables
    IrFunction o-- Quadruple
    IrFunction --> FrameLayout
    CGenerator ..> IrProgram
    CGenerator o-- QuadrupleTranslator
    RiscvGenerator ..> IrProgram
    RiscvGenerator o-- InstructionTranslator
    CGenerator ..> HeapLayout
    RiscvGenerator ..> HeapLayout
```

### Traductores de RISC-V

```mermaid
classDiagram
    class InstructionTranslator {
        <<interface>>
    }
    InstructionTranslator <|.. ArithmeticInstructions
    InstructionTranslator <|.. StringInstructions
    InstructionTranslator <|.. ControlFlowInstructions
    InstructionTranslator <|.. CallInstructions
    InstructionTranslator <|.. ArrayInstructions
    InstructionTranslator <|.. ObjectInstructions
    InstructionTranslator <|.. InputOutputInstructions
    InstructionTranslator ..> FrameContext
    FrameContext --> AsmWriter
    FrameContext --> DataSegment
    FrameContext --> RuntimeLibrary
    ArrayInstructions ..> ArrayReservation
    ObjectInstructions --> StructCreators
    ArrayInstructions --> StructCreators
```

`codegen` tiene la misma forma: `ArithmeticTranslator`, `StringTranslator`, `ControlFlowTranslator`, `CallTranslator`, `ArrayTranslator`, `ObjectTranslator` e `InputOutputTranslator` implementan `QuadrupleTranslator`.

## 5. Diagrama de clases de la API

```mermaid
classDiagram
    class CompileController {
        +compile(request) CompileResponse
        +diagnostics(request) DiagnosticsResponse
    }
    class RunController {
        +run(request) RunResponse
    }
    class TokenizeController {
        +tokenize(request) TokenizeResponse
    }
    class ProgramRunner {
        <<interface>>
        +target() RunTarget
        +run(code, input) RunResponse
    }
    class RunTarget {
        <<enumeration>>
        C
        RISCV
    }
    CompileController --> CompileService
    RunController --> RunService
    TokenizeController --> TokenizeService
    CompileService --> WorkspaceCompiler
    CompileService --> CompileResponseMapper
    RunService --> WorkspaceCompiler
    RunService o-- ProgramRunner
    ProgramRunner --> RunTarget
    ProgramRunner <|.. FolderProgramRunner
    FolderProgramRunner <|-- CProgramRunner
    FolderProgramRunner <|-- RiscvProgramRunner
    CProgramRunner --> ProcessExecutor
    RiscvProgramRunner --> ProcessExecutor
    RiscvProgramRunner --> RarsJar
    WorkspaceCompiler ..> WorkspaceImportResolver
```

| Ruta (`POST`) | Recibe | Responde |
|---|---|---|
| `/api/compile` | `entry`, `files` | Errores, AST, tablas, cuartetas, C y RISC-V |
| `/api/diagnostics` | `entry`, `files` | Solo los errores |
| `/api/run` | `entry`, `files`, `input`, `target` (`c` o `riscv`) | `status`, `output`, `message`, `exitCode` |
| `/api/tokenize` | `language` o `path`, `content` | Tokens para colorear el editor |

Los archivos viajan en la petición. La raíz del proyecto es la raíz de esa lista.

Límites al ejecutar: 256 KB de salida; 5 segundos en C y 10 en RISC-V.

## 6. Palabras reservadas

| Lenguaje | Palabras |
|---|---|
| Y | `estructura`, `definir`, `retornar`, `si`, `entonces`, `sino`, `contrario`, `elegir`, `caso`, `siempre`, `romper`, `para`, `mientras`, `hacer`, `continuar`, `imprimir`, `leer`, `entero`, `cadena`, `flotante`, `caracter`, `bool`, `verdadero`, `falso` |
| Zetariano | `package`, `import`, `public`, `private`, `protected`, `extends`, `super`, `@Override`, `class`, `int`, `double`, `char`, `boolean`, `String`, `void`, `new`, `return`, `if`, `else`, `while`, `do`, `for`, `switch`, `case`, `default`, `break`, `continue`, `true`, `false`, `null`, `this`, `println`, `print`, `readln` |
| Pig Latin | `import`, `esto`, `novus`, `si`, `aliter`, `finis`, `numerus`, `textum`, `decimalis`, `littera`, `bool`, `series`, `dum`, `facere`, `per`, `perge`, `interrumpe`, `verum`, `falsus`, `non`, `null` |

Secciones: `%estructuras` y `%funciones` en Y; `VARIABILES>`, `MUNERA>`, `MAIOR>` y `FINIS;` en Pig Latin. El contenido de `MUNERA>` se ignora.

## 7. Símbolos

| Símbolo | Significado | Y | Zetariano | Pig Latin |
|---|---|---|---|---|
| `+` | Suma o unión de cadenas | Sí | Sí | Sí |
| `-` | Resta o negativo | Sí | Sí | Sí |
| `*` | Multiplicación | Sí | Sí | Sí |
| `/` | División | Sí | Sí | Sí |
| `%` | Módulo | Sí | Sí | Sí |
| `==` | Igual | Sí | Sí | Sí |
| `!=` | Distinto | Sí | Sí | Sí |
| `<` | Menor | Sí | Sí | Sí |
| `>` | Mayor | Sí | Sí | Sí |
| `<=` | Menor o igual | Sí | Sí | Sí |
| `>=` | Mayor o igual | Sí | Sí | Sí |
| `&&` | Y lógico | Sí | Sí | Sí |
| `\|\|` | O lógico | Sí | Sí | Sí |
| `!` | Negación | Sí | Sí | Sí |
| `++` | Incremento | Sí | Sí | Sí |
| `--` | Decremento | Sí | Sí | Sí |
| `=` | Asignación | Sí | Sí | Sí |
| `->` | Tipo de retorno | Sí |  |  |
| `:` | Inicio de bloque, tipo o caso | Sí | Sí | Sí |
| `,` | Separador | Sí | Sí | Sí |
| `.` | Miembro o ruta | Sí | Sí | Sí |
| `[` | Abre índice o tamaño | Sí | Sí | Sí |
| `]` | Cierra índice o tamaño | Sí | Sí | Sí |
| `{` | Abre bloque o lista | Sí | Sí | Sí |
| `}` | Cierra bloque o lista | Sí | Sí | Sí |
| `(` | Abre parámetros o agrupación | Sí | Sí | Sí |
| `)` | Cierra parámetros o agrupación | Sí | Sí | Sí |
| `;` | Fin de instrucción | Sí | Sí | Sí |
| `+=` | Sumar y asignar |  | Sí |  |
| `-=` | Restar y asignar |  | Sí |  |
| `*=` | Multiplicar y asignar |  | Sí |  |
| `?` | Condicional `c ? a : b` |  | Sí |  |
| `>>` | Imprimir |  |  | Sí |
| `<<` | Leer |  |  | Sí |

Los tres lenguajes usan `//` para un comentario de línea. El de bloque es `/* */` en Y y Zetariano, y `## ##` en Pig Latin.

Y agrupa por sangría: `YIndentLexerBase` produce los tokens `INDENT` y `DEDENT`.

## 8. Gramáticas

Notación de ANTLR: `?` opcional, `*` cero o más, `+` uno o más, `|` alternativa. Las mayúsculas son tokens.

### 8.1 Y

```antlr
parser grammar YParser;

options {
    tokenVocab = YLexer;
}

program
    : NEWLINE* structuresSection? functionsSection EOF
    ;

structuresSection
    : SECCION_ESTRUCTURAS NEWLINE structDeclaration*
    ;

structDeclaration
    : ESTRUCTURA IDENTIFIER COLON NEWLINE INDENT structMember+ DEDENT
    ;

structMember
    : variableDeclaration NEWLINE
    | structDeclaration
    ;

functionsSection
    : SECCION_FUNCIONES NEWLINE functionDeclaration+
    ;

functionDeclaration
    : DEFINIR IDENTIFIER LPAREN parameterList? RPAREN (ARROW type)? COLON NEWLINE INDENT statement+ DEDENT
    ;

parameterList
    : parameter (COMMA parameter)*
    ;

parameter
    : type IDENTIFIER                          # scalarParameter
    | (LBRACK RBRACK)+ type IDENTIFIER         # arrayParameter
    | LBRACE RBRACE IDENTIFIER IDENTIFIER      # structParameter
    ;

type
    : primitiveType
    | IDENTIFIER
    ;

primitiveType
    : ENTERO | CADENA | FLOTANTE | CARACTER | BOOL
    ;

statement
    : variableDeclaration SEMI? NEWLINE   # variableDeclarationStatement
    | ifStatement                         # ifStmt
    | switchStatement                     # switchStmt
    | forStatement                        # forStmt
    | whileStatement                      # whileStmt
    | doWhileStatement                    # doWhileStmt
    | RETORNAR expression? SEMI? NEWLINE  # returnStatement
    | ROMPER SEMI? NEWLINE                # breakStatement
    | CONTINUAR SEMI? NEWLINE             # continueStatement
    | structDeclaration                   # nestedStructStatement
    | expression SEMI? NEWLINE            # expressionStatement
    ;

variableDeclaration
    : type IDENTIFIER arraySize* (ASSIGN expression)?
    ;

arraySize
    : LBRACK expression RBRACK
    ;

ifStatement
    : SI LPAREN expression RPAREN ENTONCES NEWLINE INDENT statement+ DEDENT
      elseIfClause*
      elseClause?
    ;

elseIfClause
    : SINO LPAREN expression RPAREN ENTONCES NEWLINE INDENT statement+ DEDENT
    ;

elseClause
    : CONTRARIO NEWLINE INDENT statement+ DEDENT
    ;

switchStatement
    : ELEGIR LPAREN expression RPAREN LBRACE NEWLINE caseClause* defaultClause? RBRACE NEWLINE
    | ELEGIR LPAREN expression RPAREN COLON NEWLINE INDENT caseClause* defaultClause? DEDENT
    ;

caseClause
    : CASO expression COLON NEWLINE statement+
    | CASO expression COLON NEWLINE INDENT statement+ DEDENT
    ;

defaultClause
    : SIEMPRE COLON NEWLINE statement+
    | SIEMPRE COLON NEWLINE INDENT statement+ DEDENT
    ;

forStatement
    : PARA LPAREN forInit? SEMI expression? SEMI forUpdate? RPAREN COLON NEWLINE INDENT statement+ DEDENT
    ;

forInit
    : type IDENTIFIER ASSIGN expression
    | expression
    ;

forUpdate
    : expression
    ;

whileStatement
    : MIENTRAS LPAREN expression RPAREN COLON NEWLINE INDENT statement+ DEDENT
    | MIENTRAS LPAREN expression RPAREN HACER NEWLINE INDENT statement+ DEDENT
    ;

doWhileStatement
    : HACER COLON NEWLINE INDENT statement+ DEDENT MIENTRAS LPAREN expression RPAREN NEWLINE
    ;

expression
    : assignment
    ;

assignment
    : logicalOr (ASSIGN assignment)?
    ;

logicalOr
    : logicalAnd (OR logicalAnd)*
    ;

logicalAnd
    : equality (AND equality)*
    ;

equality
    : relational ((EQ | NEQ) relational)*
    ;

relational
    : additive ((LT | GT | LE | GE) additive)*
    ;

additive
    : multiplicative ((PLUS | MINUS) multiplicative)*
    ;

multiplicative
    : unary ((STAR | DIV | MOD) unary)*
    ;

unary
    : (PLUS | MINUS | NOT | INC | DEC) unary
    | postfix
    ;

postfix
    : primary postfixOp*
    ;

postfixOp
    : DOT IDENTIFIER
    | LBRACK expression RBRACK
    | LPAREN argumentList? RPAREN
    | INC
    | DEC
    ;

argumentList
    : expression (COMMA expression)*
    ;

primary
    : INT_LITERAL
    | FLOAT_LITERAL
    | CHAR_LITERAL
    | STRING_LITERAL
    | VERDADERO
    | FALSO
    | IDENTIFIER
    | IMPRIMIR LPAREN argumentList? RPAREN
    | LEER LPAREN argumentList? RPAREN
    | LPAREN expression RPAREN
    | LBRACE expression (COMMA expression)* RBRACE
    ;
```

### 8.2 Zetariano

```antlr
classDeclaration
    : packageDecl? importDecl* PUBLIC? CLASS IDENTIFIER (EXTENDS IDENTIFIER)? LBRACE classMember* RBRACE EOF
    ;

packageDecl
    : PACKAGE qualifiedName SEMI
    ;

importDecl
    : IMPORT qualifiedName (DOT STAR)? SEMI
    ;

qualifiedName
    : IDENTIFIER (DOT IDENTIFIER)*
    ;

classMember
    : fieldDeclaration
    | constructorDeclaration
    | methodDeclaration
    ;

visibilityModifier
    : PUBLIC
    | PRIVATE
    | PROTECTED
    ;

type
    : (INT | DOUBLE | CHAR | BOOLEAN | STRING | IDENTIFIER) (LBRACKET RBRACKET)*
    ;

fieldDeclaration
    : visibilityModifier? type IDENTIFIER (ASSIGN variableInitializer)? SEMI
    ;

constructorDeclaration
    : visibilityModifier? IDENTIFIER LPAREN parameterList? RPAREN block
    ;

methodDeclaration
    : OVERRIDE? visibilityModifier? (type | VOID) IDENTIFIER LPAREN parameterList? RPAREN block
    ;

parameterList
    : parameter (COMMA parameter)*
    ;

parameter
    : type IDENTIFIER
    ;

block
    : LBRACE statement* RBRACE
    ;

statement
    : variableDeclarationStatement
    | ifStatement
    | whileStatement
    | doWhileStatement
    | forStatement
    | switchStatement
    | returnStatement
    | printlnStatement
    | printStatement
    | breakStatement
    | continueStatement
    | block
    | expressionStatement
    ;

variableDeclarationStatement
    : type IDENTIFIER (ASSIGN variableInitializer)? SEMI
    ;

variableInitializer
    : expression
    | arrayInitializer
    ;

arrayInitializer
    : LBRACE (variableInitializer (COMMA variableInitializer)*)? RBRACE
    ;

expressionStatement
    : expression SEMI
    ;

statementOrBlock
    : block
    | statement
    ;

ifStatement
    : IF LPAREN expression RPAREN statementOrBlock (ELSE statementOrBlock)?
    ;

whileStatement
    : WHILE LPAREN expression RPAREN statementOrBlock
    ;

doWhileStatement
    : DO statementOrBlock WHILE LPAREN expression RPAREN SEMI
    ;

forStatement
    : FOR LPAREN forInit? SEMI expression? SEMI forUpdate? RPAREN statementOrBlock
    ;

forInit
    : type IDENTIFIER (ASSIGN expression)?
    | expression
    ;

forUpdate
    : expression (COMMA expression)*
    ;

switchStatement
    : SWITCH LPAREN expression RPAREN LBRACE switchLabel* RBRACE
    ;

switchLabel
    : CASE (INT_LITERAL | CHAR_LITERAL | STRING_LITERAL | TRUE | FALSE) COLON statement*
    | DEFAULT COLON statement*
    ;

returnStatement
    : RETURN expression? SEMI
    ;

printlnStatement
    : PRINTLN LPAREN argumentList? RPAREN SEMI
    ;

printStatement
    : PRINT LPAREN argumentList? RPAREN SEMI
    ;

breakStatement
    : BREAK SEMI
    ;

continueStatement
    : CONTINUE SEMI
    ;

expression
    : assignmentExpression
    ;

assignmentExpression
    : ternaryExpression ((ASSIGN | PLUS_ASSIGN | MINUS_ASSIGN | MUL_ASSIGN) assignmentExpression)?
    ;

ternaryExpression
    : logicalOrExpression (QUESTION expression COLON expression)?
    ;

logicalOrExpression
    : logicalAndExpression (OR logicalAndExpression)*
    ;

logicalAndExpression
    : equalityExpression (AND equalityExpression)*
    ;

equalityExpression
    : relationalExpression ((EQ | NEQ) relationalExpression)*
    ;

relationalExpression
    : additiveExpression ((LT | GT | LE | GE) additiveExpression)*
    ;

additiveExpression
    : multiplicativeExpression ((PLUS | MINUS) multiplicativeExpression)*
    ;

multiplicativeExpression
    : unaryExpression ((STAR | DIV | MOD) unaryExpression)*
    ;

unaryExpression
    : (PLUS | MINUS | NOT | PLUS_PLUS | MINUS_MINUS) unaryExpression
    | LPAREN castType RPAREN unaryExpression
    | postfixExpression
    ;

castType
    : INT | DOUBLE | CHAR
    ;

postfixExpression
    : primaryExpression postfixOp*
    ;

postfixOp
    : PLUS_PLUS
    | MINUS_MINUS
    | DOT IDENTIFIER
    | LBRACKET expression RBRACKET
    | LPAREN argumentList? RPAREN
    ;

primaryExpression
    : INT_LITERAL
    | DOUBLE_LITERAL
    | CHAR_LITERAL
    | STRING_LITERAL
    | TRUE
    | FALSE
    | NULL
    | THIS
    | SUPER
    | READLN LPAREN RPAREN
    | IDENTIFIER
    | arrayCreation
    | NEW IDENTIFIER LPAREN argumentList? RPAREN
    | LPAREN expression RPAREN
    ;

arrayCreation
    : NEW (INT | DOUBLE | CHAR | BOOLEAN | STRING | IDENTIFIER) (LBRACKET expression RBRACKET)+
    ;

argumentList
    : expression (COMMA expression)*
    ;
```

### 8.3 Pig Latin

```antlr
program
    : importDecl* variabilesSection? functionsSection? maiorSection EOF
    ;

functionsSection
    : FUNCTIONS_SECTION
    ;

importDecl
    : IMPORT (IDENTIFIER DOT)+ (IDENTIFIER | STAR) SEMI?
    ;

variabilesSection
    : VARIABILES_SECTION variableDecl*
    ;

variableDecl
    : objectInstanceDecl
    | basicVarDecl
    | arrayDecl
    | structInstanceDecl
    ;

basicVarDecl
    : ESTO IDENTIFIER COLON (tipoBasico expression? | expression) SEMI?
    ;

tipoBasico
    : NUMERUS
    | TEXTUM
    | DECIMALIS
    | LITTERA
    | BOOL
    ;

arrayDecl
    : SERIES IDENTIFIER LBRACK INT_LITERAL RBRACK COLON (tipoBasico | IDENTIFIER)
      (LBRACE expression (COMMA expression)* RBRACE)? SEMI
    ;

structInstanceDecl
    : ESTO IDENTIFIER COLON IDENTIFIER (LBRACE expression (COMMA expression)* RBRACE)? SEMI?
    ;

objectInstanceDecl
    : ESTO IDENTIFIER COLON NOVUS IDENTIFIER LPAREN argumentList? RPAREN (COLON IDENTIFIER)? SEMI?
    | ESTO IDENTIFIER COLON NULL COLON IDENTIFIER SEMI?
    ;

maiorSection
    : MAIOR_SECTION statement+ PROGRAM_END SEMI
    ;

statement
    : assignmentStatement
    | readStatement
    | printStatement
    | ifStatement
    | whileStatement
    | doWhileStatement
    | forStatement
    | PERGE SEMI
    | INTERRUMPE SEMI
    | expressionStatement
    ;

assignmentStatement
    : assignmentTarget ASSIGN expression SEMI?
    ;

assignmentTarget
    : IDENTIFIER
    | postfixExpression
    ;

readStatement
    : assignmentTarget? READ_OP SEMI?
    ;

printStatement
    : PRINT_OP expression (PRINT_OP expression)* SEMI?
    ;

ifStatement
    : SI LPAREN expression RPAREN LBRACE statement* RBRACE
      (ALITER (LPAREN expression RPAREN)? LBRACE statement* RBRACE)*
      (FINIS SEMI)?
    ;

whileStatement
    : DUM LPAREN expression RPAREN LBRACE statement* RBRACE (FINIS SEMI)?
    ;

doWhileStatement
    : FACERE LBRACE statement* RBRACE DUM LPAREN expression RPAREN SEMI
    ;

forStatement
    : PER LPAREN forInit? SEMI expression? SEMI expression? RPAREN LBRACE statement* RBRACE
    ;

forInit
    : ESTO IDENTIFIER COLON tipoBasico expression
    | expression
    ;

expressionStatement
    : postfixExpression SEMI?
    ;

argumentList
    : expression (COMMA expression)*
    ;

expression
    : assignmentExpr
    ;

assignmentExpr
    : logicalOrExpr (ASSIGN assignmentExpr)?
    ;

logicalOrExpr
    : logicalAndExpr (OR logicalAndExpr)*
    ;

logicalAndExpr
    : equalityExpr (AND equalityExpr)*
    ;

equalityExpr
    : relationalExpr ((EQ | NEQ) relationalExpr)*
    ;

relationalExpr
    : additiveExpr ((LT | GT | LE | GE) additiveExpr)*
    ;

additiveExpr
    : multiplicativeExpr ((PLUS | MINUS) multiplicativeExpr)*
    ;

multiplicativeExpr
    : unaryExpr ((STAR | DIV | MOD) unaryExpr)*
    ;

unaryExpr
    : (NOT | NON | MINUS | PLUS) unaryExpr
    | postfixExpression
    ;

postfixExpression
    : primaryExpression postfixOp*
    ;

postfixOp
    : DOT IDENTIFIER
    | LBRACK expression RBRACK
    | LPAREN argumentList? RPAREN
    | INC
    | DEC
    ;

primaryExpression
    : INT_LITERAL
    | FLOAT_LITERAL
    | CHAR_LITERAL
    | STRING_LITERAL
    | VERUM
    | FALSUS
    | NULL
    | IDENTIFIER
    | LPAREN expression RPAREN
    | NOVUS IDENTIFIER LPAREN argumentList? RPAREN
    | LBRACE expression (COMMA expression)* RBRACE
    ;
```

## 9. Compatibilidad de tipos

Los tres lenguajes comparten la misma tabla (`TypeTable`), con nombres distintos:

| Tipo interno | Y | Zetariano | Pig Latin |
|---|---|---|---|
| cadena | `cadena` | `String` | `textum` |
| flotante | `flotante` | `double` | `decimalis` |
| entero | `entero` | `int` | `numerus` |
| caracter | `caracter` | `char` | `littera` |
| bool | `bool` | `boolean` | `bool` |

Jerarquía: cadena > flotante > entero > caracter > bool. El resultado de una operación toma el tipo más alto.

### 9.1 Y

Resultado de `+`. Los demás operadores aritméticos dan lo mismo, salvo con `cadena`, que es un error.

| `+` | `cadena` | `flotante` | `entero` | `caracter` | `bool` |
|---|---|---|---|---|---|
| `cadena` | cadena | cadena | cadena | cadena | cadena |
| `flotante` | cadena | flotante | flotante | flotante | flotante |
| `entero` | cadena | flotante | entero | entero | entero |
| `caracter` | cadena | flotante | entero | caracter | caracter |
| `bool` | cadena | flotante | entero | caracter | bool |

Asignación: la fila es el tipo de la variable y la columna, el del valor.

| Variable | `cadena` | `flotante` | `entero` | `caracter` | `bool` |
|---|---|---|---|---|---|
| `cadena` | Sí | No | No | No | No |
| `flotante` | No | Sí | Sí | Sí | No |
| `entero` | No | No | Sí | Sí | No |
| `caracter` | No | No | No | Sí | No |
| `bool` | No | No | No | No | Sí |

### 9.2 Zetariano

Resultado de `+`. Los demás operadores aritméticos dan lo mismo, salvo con `String`, que es un error.

| `+` | `String` | `double` | `int` | `char` | `boolean` |
|---|---|---|---|---|---|
| `String` | String | String | String | String | String |
| `double` | String | double | double | double | double |
| `int` | String | double | int | int | int |
| `char` | String | double | int | char | char |
| `boolean` | String | double | int | char | boolean |

Asignación: la fila es el tipo de la variable y la columna, el del valor.

| Variable | `String` | `double` | `int` | `char` | `boolean` |
|---|---|---|---|---|---|
| `String` | Sí | No | No | No | No |
| `double` | No | Sí | Sí | Sí | No |
| `int` | No | No | Sí | Sí | No |
| `char` | No | No | No | Sí | No |
| `boolean` | No | No | No | No | Sí |

### 9.3 Pig Latin

Resultado de `+`. Los demás operadores aritméticos dan lo mismo, salvo con `textum`, que es un error.

| `+` | `textum` | `decimalis` | `numerus` | `littera` | `bool` |
|---|---|---|---|---|---|
| `textum` | textum | textum | textum | textum | textum |
| `decimalis` | textum | decimalis | decimalis | decimalis | decimalis |
| `numerus` | textum | decimalis | numerus | numerus | numerus |
| `littera` | textum | decimalis | numerus | littera | littera |
| `bool` | textum | decimalis | numerus | littera | bool |

Asignación: la fila es el tipo de la variable y la columna, el del valor.

| Variable | `textum` | `decimalis` | `numerus` | `littera` | `bool` |
|---|---|---|---|---|---|
| `textum` | Sí | No | No | No | No |
| `decimalis` | No | Sí | Sí | Sí | No |
| `numerus` | No | No | Sí | Sí | No |
| `littera` | No | No | No | Sí | No |
| `bool` | No | No | No | No | Sí |

### 9.4 Reglas comunes

| Operación | Tipos válidos | Resultado |
|---|---|---|
| `+` con una cadena | Cadena y cualquier otro valor | cadena |
| `+ - * / %` | Cualquier par sin cadena | El tipo más alto |
| `< > <= >=` | Cualquier par sin cadena | bool |
| `== !=` | Cualquier par sin cadena; dos valores del mismo tipo; dos clases relacionadas; `null` con una referencia | bool |
| `&& \|\| !` y condiciones | bool | bool |
| Asignar, pasar y retornar | Mismo tipo; caracter → entero → flotante; una subclase en su superclase; `null` en una referencia | |
| Conversión explícita (Zetariano) | Entre entero, flotante y caracter | El tipo indicado |

- Entre dos enteros, `/` da un entero. Un entero que se desborda da la vuelta a 32 bits.
- Un literal entero fuera de -2147483648 a 2147483647 es un error.
- Dos cadenas se comparan por contenido.

## 10. Reglas de clases, paquetes y arreglos

**Paquetes e imports**

- Las rutas se cuentan desde la raíz: el espacio de trabajo en la interfaz, o `--root` en la línea de comandos.
- El `package` debe coincidir con la carpeta, y el archivo debe llamarse como su clase.
- Un `.z` solo importa clases. Un `.pig` importa `.z` y `.y`, no otro `.pig`.

**Acceso**

| Modificador | Quién puede usarlo |
|---|---|
| `private` | La misma clase |
| sin modificador | El mismo paquete |
| `protected` | El mismo paquete y las subclases |
| `public` | Todos; es el único que se usa desde Pig Latin |

**Herencia**

- `@Override` es obligatorio al sobrescribir. Exige la misma firma, un retorno compatible y no reducir el acceso.
- Sin `super(...)`, se llama al constructor sin argumentos de la clase base. Si no existe, es un error.
- El tipo declarado decide qué miembros se usan; la clase real del objeto decide qué método se ejecuta.
- La herencia circular es un error.

**Arreglos y estructuras**

- En una estructura, el tamaño de un arreglo debe ser una expresión constante. Fuera de ella, puede ser cualquier expresión entera.
- Asignar una estructura copia la referencia.

## 11. Cuartetas

Cada cuarteta tiene operador, dos argumentos y resultado.

| Operador | Significado |
|---|---|
| `=`, `+ - * / %`, `neg`, `!`, comparaciones, `cast` | Cálculo y copia |
| `label`, `goto`, `if`, `ifFalse` | Etiquetas y saltos |
| `func`, `endfunc`, `param`, `call`, `return` | Funciones |
| `class`, `method`, `endclass` | Tabla de métodos de una clase |
| `new`, `callv` | Crear un objeto y llamar según su clase real |
| `newarr`, `=[]`, `[]=` | Arreglos |
| `newstruct`, `get`, `set`, `default` | Estructuras, atributos y valor inicial |
| `print`, `read` | Consola |

## 12. Memoria

Las posiciones son las mismas en C y en RISC-V:

| Valor | Contenido en el heap |
|---|---|
| Objeto | Posición 0: tabla de métodos de su clase. Después, los atributos heredados y los propios |
| Estructura | Un campo por posición |
| Arreglo | Dirección de los datos, tamaño de cada dimensión y datos |
| Cadena | En C, un carácter por posición y un final. En RISC-V, tamaño en bytes y contenido en UTF-8 |

| Aspecto | C | RISC-V |
|---|---|---|
| Stack | Arreglo `stack`, puntero `P` | `sp` y `s0`, crece hacia abajo |
| Heap | Arreglo `heap`, puntero `H` | Desde `0x10040000`, puntero `s1`, límite `s2` |
| Posición | `double` | 8 bytes |
| Retorno | Primera posición del marco | `a0` o `fa0` |
| Llamada virtual | Número del método en `M` y función `dispatch` | `lw` de la tabla y `jalr` |

### Registros de RISC-V

| Registro | Uso |
|---|---|
| `s0` | Inicio del marco actual |
| `s1`, `s2` | Siguiente posición libre del heap y su límite |
| `s3`, `s4` | Valores que se conservan dentro de una cuarteta |
| `s5`–`s8` | Mensajes de error y salida |
| `t0`–`t6`, `ft0`–`ft11` | Cálculo |
| `a0`–`a7`, `fa0` | Rutinas de apoyo, retorno y llamadas al sistema |

### Marco de una función

```
s0        ->  inicio del marco (sp de quien llama)
s0 - 4        ra
s0 - 8        s0 anterior
s0 - 16       primer parámetro (this en un método)
s0 - 24 ...   otros parámetros, variables y temporales
sp        ->  final del marco, múltiplo de 16
```

Llamadas al sistema de RARS: 63 (leer), 64 (escribir) y 93 (salir con código).

## 13. Línea de comandos

```bash
java -jar backend/compiler/target/compiler.jar -f programa.pig --c programa.c --riscv programa.s
```

| Opción | Efecto |
|---|---|
| `-f <archivo>` | Archivo a compilar |
| `--root <carpeta>` | Raíz del proyecto; por defecto, la carpeta del archivo |
| `--tree` | Muestra el árbol sintáctico |
| `--c <salida>` | Escribe el código C |
| `--riscv <salida>` | Escribe el código RISC-V |

El `.s` también se abre en RARS: `java -jar rars1_6.jar nc sm programa.s`.

## 14. Límites conocidos

- RISC-V tiene unos 3.7 MB de heap, el máximo de RARS. C tiene 4 millones de posiciones.
- RARS ejecuta unos 2 millones de instrucciones por segundo: un ciclo muy largo puede agotar los 10 segundos.
- La recursión muy profunda se agota en puntos distintos en C y en RISC-V, con el mismo mensaje.
- El heap no se libera.
- Los decimales se muestran con cuatro cifras redondeadas como máximo.
- Una matriz no se puede intercambiar entre Zetariano y los otros lenguajes.
- El `.s` es para RARS; no es un programa de Linux.
