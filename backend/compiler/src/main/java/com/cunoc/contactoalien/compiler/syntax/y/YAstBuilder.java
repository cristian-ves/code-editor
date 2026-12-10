package com.cunoc.contactoalien.compiler.syntax.y;

import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.*;
import com.cunoc.contactoalien.compiler.syntax.y.YParser.*;
import java.util.ArrayList;
import java.util.List;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

/** Builds the typed AST from a Y parse tree. Only call it on a tree without syntax errors. */
public class YAstBuilder extends YParserBaseVisitor<Node> {

    public Program build(ProgramContext ctx) {
        return (Program) visit(ctx);
    }

    // ---------------------------------------------------------------- helpers

    private static int line(Token t) {
        return t.getLine();
    }

    private static int col(Token t) {
        return t.getCharPositionInLine() + 1;
    }

    private Expr expr(ParseTree ctx) {
        return ctx == null ? null : (Expr) visit(ctx);
    }

    private List<Stmt> stmts(List<StatementContext> contexts) {
        List<Stmt> result = new ArrayList<>();
        for (StatementContext s : contexts) {
            result.add((Stmt) visit(s));
        }
        return result;
    }

    private List<Expr> args(ArgumentListContext ctx) {
        List<Expr> result = new ArrayList<>();
        if (ctx != null) {
            for (ExpressionContext e : ctx.expression()) {
                result.add(expr(e));
            }
        }
        return result;
    }

    private static TypeRef typeRef(TypeContext ctx, int dimensions) {
        return new TypeRef(ctx.getText(), dimensions, line(ctx.getStart()), col(ctx.getStart()));
    }

    /** Folds {@code a op b op c} left to right into nested Binary nodes, placed at each operator. */
    private Expr foldBinary(ParserRuleContext ctx) {
        Expr left = expr(ctx.getChild(0));
        for (int i = 1; i + 1 < ctx.getChildCount(); i += 2) {
            Token op = ((TerminalNode) ctx.getChild(i)).getSymbol();
            left = new Binary(Binary.Op.fromSymbol(op.getText()), left, expr(ctx.getChild(i + 1)), line(op), col(op));
        }
        return left;
    }

    // ---------------------------------------------------------------- program and declarations

    @Override
    public Node visitProgram(ProgramContext ctx) {
        List<Decl> declarations = new ArrayList<>();
        if (ctx.structuresSection() != null) {
            for (StructDeclarationContext s : ctx.structuresSection().structDeclaration()) {
                declarations.add((Decl) visit(s));
            }
        }
        for (FunctionDeclarationContext f : ctx.functionsSection().functionDeclaration()) {
            declarations.add((Decl) visit(f));
        }
        return new Program(declarations, List.of(), 1, 1);
    }

    @Override
    public Node visitStructDeclaration(StructDeclarationContext ctx) {
        List<Decl> members = new ArrayList<>();
        for (StructMemberContext m : ctx.structMember()) {
            members.add((Decl) visit(m.variableDeclaration() != null ? m.variableDeclaration() : m.structDeclaration()));
        }
        Token name = ctx.IDENTIFIER().getSymbol();
        return new StructDecl(name.getText(), members, line(name), col(name));
    }

    @Override
    public Node visitFunctionDeclaration(FunctionDeclarationContext ctx) {
        List<Param> params = new ArrayList<>();
        if (ctx.parameterList() != null) {
            for (ParameterContext p : ctx.parameterList().parameter()) {
                params.add((Param) visit(p));
            }
        }
        TypeRef returnType = ctx.type() == null ? null : typeRef(ctx.type(), 0);
        Token name = ctx.IDENTIFIER().getSymbol();
        return new FuncDecl(name.getText(), params, returnType, stmts(ctx.statement()), line(name), col(name));
    }

    @Override
    public Node visitScalarParameter(ScalarParameterContext ctx) {
        Token name = ctx.IDENTIFIER().getSymbol();
        return new Param(typeRef(ctx.type(), 0), name.getText(), line(name), col(name));
    }

    @Override
    public Node visitArrayParameter(ArrayParameterContext ctx) {
        Token name = ctx.IDENTIFIER().getSymbol();
        return new Param(typeRef(ctx.type(), ctx.LBRACK().size()), name.getText(), line(name), col(name));
    }

    @Override
    public Node visitStructParameter(StructParameterContext ctx) {
        Token type = ctx.IDENTIFIER(0).getSymbol();
        Token name = ctx.IDENTIFIER(1).getSymbol();
        return new Param(new TypeRef(type.getText(), 0, line(type), col(type)), name.getText(), line(name), col(name));
    }

    @Override
    public Node visitVariableDeclaration(VariableDeclarationContext ctx) {
        List<Integer> sizes = new ArrayList<>();
        for (TerminalNode size : ctx.INT_LITERAL()) {
            sizes.add(Integer.parseInt(size.getText()));
        }
        Token name = ctx.IDENTIFIER().getSymbol();
        return new VarDecl(typeRef(ctx.type(), 0), name.getText(), sizes, expr(ctx.expression()),
                line(name), col(name));
    }

    // ---------------------------------------------------------------- statements

    @Override
    public Node visitVariableDeclarationStatement(VariableDeclarationStatementContext ctx) {
        return visit(ctx.variableDeclaration());
    }

    @Override
    public Node visitIfStmt(IfStmtContext ctx) {
        return visit(ctx.ifStatement());
    }

    @Override
    public Node visitSwitchStmt(SwitchStmtContext ctx) {
        return visit(ctx.switchStatement());
    }

    @Override
    public Node visitForStmt(ForStmtContext ctx) {
        return visit(ctx.forStatement());
    }

    @Override
    public Node visitWhileStmt(WhileStmtContext ctx) {
        return visit(ctx.whileStatement());
    }

    @Override
    public Node visitDoWhileStmt(DoWhileStmtContext ctx) {
        return visit(ctx.doWhileStatement());
    }

    @Override
    public Node visitNestedStructStatement(NestedStructStatementContext ctx) {
        return visit(ctx.structDeclaration());
    }

    @Override
    public Node visitReturnStatement(ReturnStatementContext ctx) {
        Token t = ctx.RETORNAR().getSymbol();
        return new ReturnStmt(expr(ctx.expression()), line(t), col(t));
    }

    @Override
    public Node visitBreakStatement(BreakStatementContext ctx) {
        Token t = ctx.ROMPER().getSymbol();
        return new BreakStmt(line(t), col(t));
    }

    @Override
    public Node visitContinueStatement(ContinueStatementContext ctx) {
        Token t = ctx.CONTINUAR().getSymbol();
        return new ContinueStmt(line(t), col(t));
    }

    @Override
    public Node visitExpressionStatement(ExpressionStatementContext ctx) {
        Token t = ctx.getStart();
        return new ExprStmt(expr(ctx.expression()), line(t), col(t));
    }

    @Override
    public Node visitIfStatement(IfStatementContext ctx) {
        List<Branch> branches = new ArrayList<>();
        Token si = ctx.SI().getSymbol();
        branches.add(new Branch(expr(ctx.expression()), stmts(ctx.statement()), line(si), col(si)));
        for (ElseIfClauseContext e : ctx.elseIfClause()) {
            Token sino = e.SINO().getSymbol();
            branches.add(new Branch(expr(e.expression()), stmts(e.statement()), line(sino), col(sino)));
        }
        List<Stmt> elseBody = ctx.elseClause() == null ? null : stmts(ctx.elseClause().statement());
        return new IfStmt(branches, elseBody, line(si), col(si));
    }

    @Override
    public Node visitSwitchStatement(SwitchStatementContext ctx) {
        List<Case> cases = new ArrayList<>();
        for (CaseClauseContext c : ctx.caseClause()) {
            Token t = c.CASO().getSymbol();
            cases.add(new Case(expr(c.expression()), stmts(c.statement()), line(t), col(t)));
        }
        List<Stmt> defaultBody = ctx.defaultClause() == null ? null : stmts(ctx.defaultClause().statement());
        Token t = ctx.ELEGIR().getSymbol();
        return new SwitchStmt(expr(ctx.expression()), cases, defaultBody, line(t), col(t));
    }

    @Override
    public Node visitForStatement(ForStatementContext ctx) {
        Stmt init = null;
        ForInitContext fi = ctx.forInit();
        if (fi != null) {
            if (fi.type() != null) {
                Token name = fi.IDENTIFIER().getSymbol();
                init = new VarDecl(typeRef(fi.type(), 0), name.getText(), List.of(), expr(fi.expression()),
                        line(name), col(name));
            } else {
                init = new ExprStmt(expr(fi.expression()), line(fi.getStart()), col(fi.getStart()));
            }
        }
        List<Expr> updates = ctx.forUpdate() == null ? List.of() : List.of(expr(ctx.forUpdate().expression()));
        Token t = ctx.PARA().getSymbol();
        return new ForStmt(init, expr(ctx.expression()), updates, stmts(ctx.statement()), line(t), col(t));
    }

    @Override
    public Node visitWhileStatement(WhileStatementContext ctx) {
        Token t = ctx.MIENTRAS().getSymbol();
        return new WhileStmt(expr(ctx.expression()), stmts(ctx.statement()), line(t), col(t));
    }

    @Override
    public Node visitDoWhileStatement(DoWhileStatementContext ctx) {
        Token t = ctx.HACER().getSymbol();
        return new DoWhileStmt(stmts(ctx.statement()), expr(ctx.expression()), line(t), col(t));
    }

    // ---------------------------------------------------------------- expressions

    @Override
    public Node visitExpression(ExpressionContext ctx) {
        return visit(ctx.assignment());
    }

    @Override
    public Node visitAssignment(AssignmentContext ctx) {
        Expr target = expr(ctx.logicalOr());
        if (ctx.assignment() == null) {
            return target;
        }
        Token op = ctx.ASSIGN().getSymbol();
        return new Assign(target, null, expr(ctx.assignment()), line(op), col(op));
    }

    @Override
    public Node visitLogicalOr(LogicalOrContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitLogicalAnd(LogicalAndContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitEquality(EqualityContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitRelational(RelationalContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitAdditive(AdditiveContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitMultiplicative(MultiplicativeContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitUnary(UnaryContext ctx) {
        if (ctx.postfix() != null) {
            return visit(ctx.postfix());
        }
        Token op = ctx.getStart();
        Unary.Op kind = switch (op.getType()) {
            case YLexer.PLUS -> Unary.Op.POSITIVO;
            case YLexer.MINUS -> Unary.Op.NEGATIVO;
            case YLexer.NOT -> Unary.Op.NO;
            case YLexer.INC -> Unary.Op.PRE_INCREMENTO;
            default -> Unary.Op.PRE_DECREMENTO;
        };
        return new Unary(kind, expr(ctx.unary()), line(op), col(op));
    }

    @Override
    public Node visitPostfix(PostfixContext ctx) {
        Expr result = expr(ctx.primary());
        for (PostfixOpContext op : ctx.postfixOp()) {
            Token t = op.getStart();
            if (op.DOT() != null) {
                result = new FieldAccess(result, op.IDENTIFIER().getText(), line(t), col(t));
            } else if (op.LBRACK() != null) {
                result = new Index(result, expr(op.expression()), line(t), col(t));
            } else if (op.LPAREN() != null) {
                String name = result instanceof Var v ? v.name() : "?";
                result = new Call(name, args(op.argumentList()), result.line(), result.column());
            } else if (op.INC() != null) {
                result = new Unary(Unary.Op.POST_INCREMENTO, result, line(t), col(t));
            } else {
                result = new Unary(Unary.Op.POST_DECREMENTO, result, line(t), col(t));
            }
        }
        return result;
    }

    @Override
    public Node visitPrimary(PrimaryContext ctx) {
        Token t = ctx.getStart();
        int line = line(t);
        int col = col(t);
        switch (t.getType()) {
            case YLexer.INT_LITERAL:
                return new Literal(Literal.Kind.ENTERO, t.getText(), line, col);
            case YLexer.FLOAT_LITERAL:
                return new Literal(Literal.Kind.FLOTANTE, t.getText(), line, col);
            case YLexer.CHAR_LITERAL:
                return new Literal(Literal.Kind.CARACTER, t.getText(), line, col);
            case YLexer.STRING_LITERAL:
                return new Literal(Literal.Kind.CADENA, t.getText(), line, col);
            case YLexer.VERDADERO:
            case YLexer.FALSO:
                return new Literal(Literal.Kind.BOOL, t.getText(), line, col);
            case YLexer.IDENTIFIER:
                return new Var(t.getText(), line, col);
            case YLexer.IMPRIMIR:
                return new Print(args(ctx.argumentList()), false, line, col);
            case YLexer.LEER:
                return new Read(args(ctx.argumentList()), line, col);
            case YLexer.LPAREN:
                return expr(ctx.expression(0));
            default: {
                List<Expr> elements = new ArrayList<>();
                for (ExpressionContext e : ctx.expression()) {
                    elements.add(expr(e));
                }
                return new ListLiteral(elements, line, col);
            }
        }
    }
}
