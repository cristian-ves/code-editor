package com.cunoc.contactoalien.compiler.ast;

import java.util.List;

/**
 * Typed AST shared by Y, Zetariano and Pig Latin. Every node carries its source position (line and column, both from 1).
 * Categories: {@link Decl} (declarations), {@link Stmt} (statements) and {@link Expr} (expressions);
 * {@link Program}, {@link TypeRef}, {@link Branch}, {@link Case} and {@link Member} are structural parts.
 * Records marked "Zetariano" or "Pig" exist only for constructs Y does not have.
 * Declarations that can appear as statements ({@link VarDecl}, {@link StructDecl}) are both Decl and Stmt.
 */
public sealed interface Node {

    int line();

    int column();

    <R> R accept(AstVisitor<R> visitor);

    sealed interface Decl extends Node {
    }

    sealed interface Stmt extends Node {
    }

    sealed interface Expr extends Node {
    }

    // ---------------------------------------------------------------- structure

    /**
     * A source file: top-level declarations (Y: structs and functions; Zetariano: package, imports and its class; Pig: imports
     * and VARIABILES) and the main body (Pig: MAIOR section; empty in Y and Zetariano).
     */
    record Program(List<Decl> declarations, List<Stmt> body, int line, int column) implements Node {
        public <R> R accept(AstVisitor<R> v) { return v.visitProgram(this); }
    }

    /** A type as written: a primitive or struct name, plus array dimensions ({@code [] entero} has 1). */
    record TypeRef(String name, int dimensions, int line, int column) implements Node {
        public <R> R accept(AstVisitor<R> v) { return v.visitTypeRef(this); }

        @Override
        public String toString() {
            return name + "[]".repeat(dimensions);
        }
    }

    /** One {@code si}/{@code sino} branch of an if statement. */
    record Branch(Expr condition, List<Stmt> body, int line, int column) implements Node {
        public <R> R accept(AstVisitor<R> v) { return v.visitBranch(this); }
    }

    /** One {@code caso} of an {@code elegir}. */
    record Case(Expr value, List<Stmt> body, int line, int column) implements Node {
        public <R> R accept(AstVisitor<R> v) { return v.visitCase(this); }
    }

    /** Zetariano: a class member with its modifiers; {@code decl} is a VarDecl (attribute) or a FuncDecl. */
    record Member(Kind kind, String visibility, boolean override, Decl decl, int line, int column) implements Node {
        public <R> R accept(AstVisitor<R> v) { return v.visitMember(this); }

        public enum Kind { ATRIBUTO, CONSTRUCTOR, METODO }
    }

    // ---------------------------------------------------------------- declarations

    /** Zetariano: {@code package escuela.modelos;}. */
    record PackageDecl(String name, int line, int column) implements Decl {
        public <R> R accept(AstVisitor<R> v) { return v.visitPackageDecl(this); }
    }

    /**
     * Zetariano and Pig: {@code import}. In Pig it names a file ({@code file} true, e.g. "modelos/Persona.z") or a
     * folder ("modelos/*"); in Zetariano a class ("modelos.seres.Animal") or a package ("utilidades.*").
     */
    record Import(String name, boolean file, int line, int column) implements Decl {
        public <R> R accept(AstVisitor<R> v) { return v.visitImport(this); }

        public boolean wildcard() {
            return name.endsWith("*");
        }
    }

    /** Zetariano: {@code class Name extends SuperName { members }}; {@code superName} is null without extends. */
    record ClassDecl(String name, String superName, List<Member> members, int line, int column) implements Decl {
        public <R> R accept(AstVisitor<R> v) { return v.visitClassDecl(this); }
    }

    /** {@code estructura Name:} with its fields ({@link VarDecl}) and nested structs. */
    record StructDecl(String name, List<Decl> members, int line, int column) implements Decl, Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitStructDecl(this); }
    }

    /** {@code definir name(params) -> returnType:}; {@code returnType} is null when omitted. */
    record FuncDecl(String name, List<Param> params, TypeRef returnType, List<Stmt> body, int line, int column)
            implements Decl {
        public <R> R accept(AstVisitor<R> v) { return v.visitFuncDecl(this); }
    }

    record Param(TypeRef type, String name, int line, int column) implements Decl {
        public <R> R accept(AstVisitor<R> v) { return v.visitParam(this); }
    }

    /**
     * {@code type name[size]... = init}; {@code sizes} empty for scalars, {@code init} may be null.
     * {@code type} is null when the type is inferred from {@code init} (Pig: {@code esto x : expr}).
     */
    record VarDecl(TypeRef type, String name, List<Expr> sizes, Expr init, int line, int column)
            implements Decl, Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitVarDecl(this); }
    }

    // ---------------------------------------------------------------- statements

    /** {@code si} + {@code sino} branches (in order) + optional {@code contrario} body (null when absent). */
    record IfStmt(List<Branch> branches, List<Stmt> elseBody, int line, int column) implements Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitIfStmt(this); }
    }

    /** {@code elegir}; {@code defaultBody} ({@code siempre}) is null when absent. */
    record SwitchStmt(Expr subject, List<Case> cases, List<Stmt> defaultBody, int line, int column) implements Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitSwitchStmt(this); }
    }

    /** {@code para (init; condition; updates)}; init and condition may be null, updates may be empty. */
    record ForStmt(Stmt init, Expr condition, List<Expr> updates, List<Stmt> body, int line, int column)
            implements Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitForStmt(this); }
    }

    record WhileStmt(Expr condition, List<Stmt> body, int line, int column) implements Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitWhileStmt(this); }
    }

    /** {@code hacer: ... mientras (condition)}. */
    record DoWhileStmt(List<Stmt> body, Expr condition, int line, int column) implements Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitDoWhileStmt(this); }
    }

    /** {@code retornar [value]}; value may be null. */
    record ReturnStmt(Expr value, int line, int column) implements Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitReturnStmt(this); }
    }

    record BreakStmt(int line, int column) implements Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitBreakStmt(this); }
    }

    record ContinueStmt(int line, int column) implements Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitContinueStmt(this); }
    }

    record ExprStmt(Expr expr, int line, int column) implements Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitExprStmt(this); }
    }

    /** Zetariano: a nested {@code { ... }} block with its own scope. */
    record Block(List<Stmt> body, int line, int column) implements Stmt {
        public <R> R accept(AstVisitor<R> v) { return v.visitBlock(this); }
    }

    // ---------------------------------------------------------------- expressions

    /** {@code target = value}, or a compound assignment ({@code +=}, {@code -=}, {@code *=}) when op is not null. */
    record Assign(Expr target, Binary.Op op, Expr value, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitAssign(this); }
    }

    record Binary(Op op, Expr left, Expr right, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitBinary(this); }

        public enum Op {
            SUMA("suma", "+"),
            RESTA("resta", "-"),
            MULTIPLICACION("multiplicación", "*"),
            DIVISION("división", "/"),
            MODULO("módulo", "%"),
            IGUAL("igual", "=="),
            DIFERENTE("diferente", "!="),
            MENOR("menor", "<"),
            MAYOR("mayor", ">"),
            MENOR_IGUAL("menor o igual", "<="),
            MAYOR_IGUAL("mayor o igual", ">="),
            Y("y lógico", "&&"),
            O("o lógico", "||");

            private final String label;
            private final String symbol;

            Op(String label, String symbol) {
                this.label = label;
                this.symbol = symbol;
            }

            public String label() { return label; }

            public String symbol() { return symbol; }

            public static Op fromSymbol(String symbol) {
                for (Op op : values()) {
                    if (op.symbol.equals(symbol)) {
                        return op;
                    }
                }
                throw new IllegalArgumentException("Unknown binary operator: " + symbol);
            }
        }
    }

    record Unary(Op op, Expr operand, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitUnary(this); }

        public enum Op {
            POSITIVO("positivo", "+"),
            NEGATIVO("negativo", "-"),
            NO("negación", "!"),
            PRE_INCREMENTO("preincremento", "++"),
            PRE_DECREMENTO("predecremento", "--"),
            POST_INCREMENTO("postincremento", "++"),
            POST_DECREMENTO("postdecremento", "--");

            private final String label;
            private final String symbol;

            Op(String label, String symbol) {
                this.label = label;
                this.symbol = symbol;
            }

            public String label() { return label; }

            public String symbol() { return symbol; }
        }
    }

    /** A literal; {@code text} is the source text (strings and characters keep their quotes). */
    record Literal(Kind kind, String text, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitLiteral(this); }

        public enum Kind { ENTERO, FLOTANTE, CADENA, CARACTER, BOOL, NULO }
    }

    record Var(String name, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitVar(this); }
    }

    /** {@code target.field}. */
    record FieldAccess(Expr target, String field, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitFieldAccess(this); }
    }

    /** {@code target[index]}. */
    record Index(Expr target, Expr index, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitIndex(this); }
    }

    record Call(String name, List<Expr> args, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitCall(this); }
    }

    /** {@code imprimir(args)}, {@code print}/{@code println} or Pig {@code >> a >> b}; newline only for println. */
    record Print(List<Expr> args, boolean newline, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitPrint(this); }
    }

    /** {@code leer(args)}, {@code readln()} or Pig {@code target <<} (the target is the only argument). */
    record Read(List<Expr> args, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitRead(this); }
    }

    /** {@code {e1, e2, ...}}: array or struct initializer. */
    record ListLiteral(List<Expr> elements, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitListLiteral(this); }
    }

    /** Zetariano: {@code condition ? then : otherwise}. */
    record Conditional(Expr condition, Expr then, Expr otherwise, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitConditional(this); }
    }

    /** Zetariano: {@code (type) expr}. */
    record Cast(TypeRef type, Expr expr, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitCast(this); }
    }

    /** Zetariano: {@code this}. */
    record This(int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitThis(this); }
    }

    /** Zetariano: {@code super} (as {@code super.m()}); {@code super(args)} is a Call named "super". */
    record Super(int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitSuper(this); }
    }

    /** Zetariano {@code new C(args)} and Pig {@code novus C(args)}. */
    record New(String className, List<Expr> args, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitNew(this); }
    }

    /** Zetariano: {@code new T[size]...}. */
    record NewArray(TypeRef element, List<Expr> sizes, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitNewArray(this); }
    }

    /** Zetariano and Pig: {@code target.name(args)}. */
    record MethodCall(Expr target, String name, List<Expr> args, int line, int column) implements Expr {
        public <R> R accept(AstVisitor<R> v) { return v.visitMethodCall(this); }
    }
}
