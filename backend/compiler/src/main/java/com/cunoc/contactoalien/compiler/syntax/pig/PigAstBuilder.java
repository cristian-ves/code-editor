package com.cunoc.contactoalien.compiler.syntax.pig;

import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.*;
import com.cunoc.contactoalien.compiler.syntax.pig.PigParser.*;
import java.util.ArrayList;
import java.util.List;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

/** Builds the shared AST from a Pig Latin parse tree. Only call it on a tree without syntax errors. */
public class PigAstBuilder extends PigParserBaseVisitor<Node> {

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

    private List<Expr> exprs(List<ExpressionContext> contexts) {
        List<Expr> result = new ArrayList<>();
        for (ExpressionContext e : contexts) {
            result.add(expr(e));
        }
        return result;
    }

    private List<Expr> args(ArgumentListContext ctx) {
        return ctx == null ? new ArrayList<>() : exprs(ctx.expression());
    }

    private static TypeRef typeRef(Token t) {
        return new TypeRef(t.getText(), 0, line(t), col(t));
    }

    private static boolean isToken(ParseTree node, int type) {
        return node instanceof TerminalNode terminal && terminal.getSymbol().getType() == type;
    }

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
        for (ImportDeclContext i : ctx.importDecl()) {
            List<TerminalNode> parts = i.IDENTIFIER();
            StringBuilder path = new StringBuilder();
            int folders = i.STAR() != null ? parts.size() : parts.size() - 1;
            for (int p = 0; p < folders; p++) {
                path.append(p == 0 ? "" : "/").append(parts.get(p).getText());
            }
            path.append(i.STAR() != null ? "/*" : "." + parts.get(folders).getText());
            Token t = i.getStart();
            declarations.add(new Import(path.toString(), true, line(t), col(t)));
        }
        if (ctx.variabilesSection() != null) {
            for (VariableDeclContext v : ctx.variabilesSection().variableDecl()) {
                declarations.add((Decl) visit(v.getChild(0)));
            }
        }
        return new Program(declarations, stmts(ctx.maiorSection().statement()), 1, 1);
    }

    @Override
    public Node visitBasicVarDecl(BasicVarDeclContext ctx) {
        Token name = ctx.IDENTIFIER().getSymbol();
        TypeRef type = ctx.tipoBasico() == null ? null : typeRef(ctx.tipoBasico().getStart());
        return new VarDecl(type, name.getText(), List.of(), expr(ctx.expression()), line(name), col(name));
    }

    @Override
    public Node visitArrayDecl(ArrayDeclContext ctx) {
        Token name = ctx.IDENTIFIER(0).getSymbol();
        Token type = ctx.tipoBasico() != null ? ctx.tipoBasico().getStart() : ctx.IDENTIFIER(1).getSymbol();
        Expr init = null;
        if (ctx.LBRACE() != null) {
            Token brace = ctx.LBRACE().getSymbol();
            init = new ListLiteral(exprs(ctx.expression()), line(brace), col(brace));
        }
        Token size = ctx.INT_LITERAL().getSymbol();
        Expr length = new Literal(Literal.Kind.ENTERO, size.getText(), line(size), col(size));
        return new VarDecl(typeRef(type), name.getText(), List.of(length), init, line(name), col(name));
    }

    @Override
    public Node visitStructInstanceDecl(StructInstanceDeclContext ctx) {
        Token name = ctx.IDENTIFIER(0).getSymbol();
        Expr init = null;
        if (ctx.LBRACE() != null) {
            Token brace = ctx.LBRACE().getSymbol();
            init = new ListLiteral(exprs(ctx.expression()), line(brace), col(brace));
        }
        return new VarDecl(typeRef(ctx.IDENTIFIER(1).getSymbol()), name.getText(), List.of(), init,
                line(name), col(name));
    }

    @Override
    public Node visitObjectInstanceDecl(ObjectInstanceDeclContext ctx) {
        Token name = ctx.IDENTIFIER(0).getSymbol();
        if (ctx.NULL() != null) {
            Token nul = ctx.NULL().getSymbol();
            return new VarDecl(typeRef(ctx.IDENTIFIER(1).getSymbol()), name.getText(), List.of(),
                    new Literal(Literal.Kind.NULO, nul.getText(), line(nul), col(nul)), line(name), col(name));
        }
        Token created = ctx.IDENTIFIER(1).getSymbol();
        Token novus = ctx.NOVUS().getSymbol();
        Expr init = new New(created.getText(), args(ctx.argumentList()), line(novus), col(novus));
        // `: Base` after the constructor is the declared type; without it, the created class.
        Token declared = ctx.IDENTIFIER().size() > 2 ? ctx.IDENTIFIER(2).getSymbol() : created;
        return new VarDecl(typeRef(declared), name.getText(), List.of(), init, line(name), col(name));
    }

    // ---------------------------------------------------------------- statements

    @Override
    public Node visitStatement(StatementContext ctx) {
        Token t = ctx.getStart();
        if (ctx.PERGE() != null) {
            return new ContinueStmt(line(t), col(t));
        }
        if (ctx.INTERRUMPE() != null) {
            return new BreakStmt(line(t), col(t));
        }
        return visit(ctx.getChild(0));
    }

    private Expr target(AssignmentTargetContext ctx) {
        if (ctx.postfixExpression() != null) {
            return expr(ctx.postfixExpression());
        }
        Token t = ctx.IDENTIFIER().getSymbol();
        return new Var(t.getText(), line(t), col(t));
    }

    @Override
    public Node visitAssignmentStatement(AssignmentStatementContext ctx) {
        Token op = ctx.ASSIGN().getSymbol();
        Token t = ctx.getStart();
        return new ExprStmt(new Assign(target(ctx.assignmentTarget()), null, expr(ctx.expression()), line(op), col(op)),
                line(t), col(t));
    }

    @Override
    public Node visitReadStatement(ReadStatementContext ctx) {
        Token op = ctx.READ_OP().getSymbol();
        List<Expr> args = new ArrayList<>();
        if (ctx.assignmentTarget() != null) {
            args.add(target(ctx.assignmentTarget()));
        }
        Token t = ctx.getStart();
        return new ExprStmt(new Read(args, line(op), col(op)), line(t), col(t));
    }

    @Override
    public Node visitPrintStatement(PrintStatementContext ctx) {
        Token t = ctx.getStart();
        return new ExprStmt(new Print(exprs(ctx.expression()), false, line(t), col(t)), line(t), col(t));
    }

    /** {@code si (c) { } aliter (c) { } ... aliter { }}: walks the children to pair each condition with its body. */
    @Override
    public Node visitIfStatement(IfStatementContext ctx) {
        List<Branch> branches = new ArrayList<>();
        List<Stmt> elseBody = null;
        Token start = null;
        Expr condition = null;
        List<Stmt> body = new ArrayList<>();
        for (ParseTree child : ctx.children) {
            if (isToken(child, PigLexer.SI) || isToken(child, PigLexer.ALITER)) {
                start = ((TerminalNode) child).getSymbol();
                condition = null;
                body = new ArrayList<>();
            } else if (child instanceof ExpressionContext e) {
                condition = expr(e);
            } else if (child instanceof StatementContext s) {
                body.add((Stmt) visit(s));
            } else if (isToken(child, PigLexer.RBRACE) && start != null) {
                if (condition != null) {
                    branches.add(new Branch(condition, body, line(start), col(start)));
                } else {
                    elseBody = body;
                }
                start = null;
            }
        }
        Token t = ctx.SI().getSymbol();
        return new IfStmt(branches, elseBody, line(t), col(t));
    }

    @Override
    public Node visitWhileStatement(WhileStatementContext ctx) {
        Token t = ctx.DUM().getSymbol();
        return new WhileStmt(expr(ctx.expression()), stmts(ctx.statement()), line(t), col(t));
    }

    @Override
    public Node visitDoWhileStatement(DoWhileStatementContext ctx) {
        Token t = ctx.FACERE().getSymbol();
        return new DoWhileStmt(stmts(ctx.statement()), expr(ctx.expression()), line(t), col(t));
    }

    /** {@code per (init; condition; update) { }}: the semicolons tell condition and update apart. */
    @Override
    public Node visitForStatement(ForStatementContext ctx) {
        Stmt init = null;
        Expr condition = null;
        List<Expr> updates = new ArrayList<>();
        int semicolons = 0;
        for (ParseTree child : ctx.children) {
            if (isToken(child, PigLexer.SEMI)) {
                semicolons++;
            } else if (child instanceof ForInitContext fi) {
                if (fi.ESTO() != null) {
                    Token name = fi.IDENTIFIER().getSymbol();
                    init = new VarDecl(typeRef(fi.tipoBasico().getStart()), name.getText(), List.of(),
                            expr(fi.expression()), line(name), col(name));
                } else {
                    init = new ExprStmt(expr(fi.expression()), line(fi.getStart()), col(fi.getStart()));
                }
            } else if (child instanceof ExpressionContext e) {
                if (semicolons == 1) {
                    condition = expr(e);
                } else {
                    updates.add(expr(e));
                }
            }
        }
        Token t = ctx.PER().getSymbol();
        return new ForStmt(init, condition, updates, stmts(ctx.statement()), line(t), col(t));
    }

    @Override
    public Node visitExpressionStatement(ExpressionStatementContext ctx) {
        Token t = ctx.getStart();
        return new ExprStmt(expr(ctx.postfixExpression()), line(t), col(t));
    }

    // ---------------------------------------------------------------- expressions

    @Override
    public Node visitExpression(ExpressionContext ctx) {
        return visit(ctx.assignmentExpr());
    }

    @Override
    public Node visitAssignmentExpr(AssignmentExprContext ctx) {
        Expr target = expr(ctx.logicalOrExpr());
        if (ctx.assignmentExpr() == null) {
            return target;
        }
        Token op = ctx.ASSIGN().getSymbol();
        return new Assign(target, null, expr(ctx.assignmentExpr()), line(op), col(op));
    }

    @Override
    public Node visitLogicalOrExpr(LogicalOrExprContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitLogicalAndExpr(LogicalAndExprContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitEqualityExpr(EqualityExprContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitRelationalExpr(RelationalExprContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitAdditiveExpr(AdditiveExprContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitMultiplicativeExpr(MultiplicativeExprContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitUnaryExpr(UnaryExprContext ctx) {
        if (ctx.postfixExpression() != null) {
            return visit(ctx.postfixExpression());
        }
        Token t = ctx.getStart();
        Unary.Op kind = switch (t.getType()) {
            case PigLexer.PLUS -> Unary.Op.POSITIVO;
            case PigLexer.MINUS -> Unary.Op.NEGATIVO;
            default -> Unary.Op.NO; // '!' and 'non'
        };
        return new Unary(kind, expr(ctx.unaryExpr()), line(t), col(t));
    }

    @Override
    public Node visitPostfixExpression(PostfixExpressionContext ctx) {
        Expr result = expr(ctx.primaryExpression());
        for (PostfixOpContext op : ctx.postfixOp()) {
            Token t = op.getStart();
            if (op.DOT() != null) {
                result = new FieldAccess(result, op.IDENTIFIER().getText(), line(t), col(t));
            } else if (op.LBRACK() != null) {
                result = new Index(result, expr(op.expression()), line(t), col(t));
            } else if (op.LPAREN() != null) {
                List<Expr> args = args(op.argumentList());
                if (result instanceof FieldAccess f) {
                    result = new MethodCall(f.target(), f.field(), args, f.line(), f.column());
                } else {
                    String name = result instanceof Var v ? v.name() : "?";
                    result = new Call(name, args, result.line(), result.column());
                }
            } else if (op.INC() != null) {
                result = new Unary(Unary.Op.POST_INCREMENTO, result, line(t), col(t));
            } else {
                result = new Unary(Unary.Op.POST_DECREMENTO, result, line(t), col(t));
            }
        }
        return result;
    }

    @Override
    public Node visitPrimaryExpression(PrimaryExpressionContext ctx) {
        Token t = ctx.getStart();
        int line = line(t);
        int col = col(t);
        switch (t.getType()) {
            case PigLexer.INT_LITERAL:
                return new Literal(Literal.Kind.ENTERO, t.getText(), line, col);
            case PigLexer.FLOAT_LITERAL:
                return new Literal(Literal.Kind.FLOTANTE, t.getText(), line, col);
            case PigLexer.CHAR_LITERAL:
                return new Literal(Literal.Kind.CARACTER, t.getText(), line, col);
            case PigLexer.STRING_LITERAL:
                return new Literal(Literal.Kind.CADENA, t.getText(), line, col);
            case PigLexer.VERUM:
            case PigLexer.FALSUS:
                return new Literal(Literal.Kind.BOOL, t.getText(), line, col);
            case PigLexer.NULL:
                return new Literal(Literal.Kind.NULO, t.getText(), line, col);
            case PigLexer.IDENTIFIER:
                return new Var(t.getText(), line, col);
            case PigLexer.LPAREN:
                return expr(ctx.expression(0));
            case PigLexer.NOVUS:
                return new New(ctx.IDENTIFIER().getText(), args(ctx.argumentList()), line, col);
            default:
                return new ListLiteral(exprs(ctx.expression()), line, col);
        }
    }
}
