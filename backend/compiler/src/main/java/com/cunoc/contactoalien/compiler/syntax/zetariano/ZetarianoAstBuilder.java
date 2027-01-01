package com.cunoc.contactoalien.compiler.syntax.zetariano;

import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.*;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoParser.*;
import java.util.ArrayList;
import java.util.List;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

/** Builds the shared AST from a Zetariano parse tree. Only call it on a tree without syntax errors. */
public class ZetarianoAstBuilder extends ZetarianoParserBaseVisitor<Node> {

    public Program build(ClassDeclarationContext ctx) {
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

    /** Body of if/while/for/do: a block's statements, or the single statement. */
    private List<Stmt> body(StatementOrBlockContext ctx) {
        if (ctx.block() != null) {
            return stmts(ctx.block().statement());
        }
        Stmt s = (Stmt) visit(ctx.statement());
        return s instanceof Block b ? b.body() : List.of(s);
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

    private static TypeRef typeRef(TypeContext ctx) {
        Token t = ctx.getStart();
        return new TypeRef(t.getText(), ctx.LBRACKET().size(), line(t), col(t));
    }

    private static String visibility(VisibilityModifierContext ctx) {
        return ctx == null ? "paquete" : ctx.getText();
    }

    private List<Param> params(ParameterListContext ctx) {
        List<Param> result = new ArrayList<>();
        if (ctx != null) {
            for (ParameterContext p : ctx.parameter()) {
                Token name = p.IDENTIFIER().getSymbol();
                result.add(new Param(typeRef(p.type()), name.getText(), line(name), col(name)));
            }
        }
        return result;
    }

    private Expr foldBinary(ParserRuleContext ctx) {
        Expr left = expr(ctx.getChild(0));
        for (int i = 1; i + 1 < ctx.getChildCount(); i += 2) {
            Token op = ((TerminalNode) ctx.getChild(i)).getSymbol();
            left = new Binary(Binary.Op.fromSymbol(op.getText()), left, expr(ctx.getChild(i + 1)), line(op), col(op));
        }
        return left;
    }

    // ---------------------------------------------------------------- class

    @Override
    public Node visitClassDeclaration(ClassDeclarationContext ctx) {
        List<Decl> declarations = new ArrayList<>();
        if (ctx.packageDecl() != null) {
            Token t = ctx.packageDecl().getStart();
            declarations.add(new PackageDecl(ctx.packageDecl().qualifiedName().getText(), line(t), col(t)));
        }
        for (ImportDeclContext i : ctx.importDecl()) {
            String name = i.qualifiedName().getText() + (i.STAR() != null ? ".*" : "");
            Token t = i.getStart();
            declarations.add(new Import(name, false, line(t), col(t)));
        }
        List<Member> members = new ArrayList<>();
        for (ClassMemberContext m : ctx.classMember()) {
            members.add((Member) visit(m.getChild(0)));
        }
        Token name = ctx.IDENTIFIER(0).getSymbol();
        String superName = ctx.EXTENDS() != null ? ctx.IDENTIFIER(1).getText() : null;
        declarations.add(new ClassDecl(name.getText(), superName, members, line(name), col(name)));
        return new Program(declarations, List.of(), 1, 1);
    }

    @Override
    public Node visitFieldDeclaration(FieldDeclarationContext ctx) {
        Token name = ctx.IDENTIFIER().getSymbol();
        VarDecl field = new VarDecl(typeRef(ctx.type()), name.getText(), List.of(), expr(ctx.variableInitializer()),
                line(name), col(name));
        return new Member(Member.Kind.ATRIBUTO, visibility(ctx.visibilityModifier()), false, field,
                line(name), col(name));
    }

    @Override
    public Node visitConstructorDeclaration(ConstructorDeclarationContext ctx) {
        Token name = ctx.IDENTIFIER().getSymbol();
        FuncDecl ctor = new FuncDecl(name.getText(), params(ctx.parameterList()), null,
                stmts(ctx.block().statement()), line(name), col(name));
        return new Member(Member.Kind.CONSTRUCTOR, visibility(ctx.visibilityModifier()), false, ctor,
                line(name), col(name));
    }

    @Override
    public Node visitMethodDeclaration(MethodDeclarationContext ctx) {
        Token name = ctx.IDENTIFIER().getSymbol();
        TypeRef returns = ctx.type() != null ? typeRef(ctx.type()) : null;
        FuncDecl method = new FuncDecl(name.getText(), params(ctx.parameterList()), returns,
                stmts(ctx.block().statement()), line(name), col(name));
        return new Member(Member.Kind.METODO, visibility(ctx.visibilityModifier()), ctx.OVERRIDE() != null, method,
                line(name), col(name));
    }

    // ---------------------------------------------------------------- statements

    @Override
    public Node visitStatement(StatementContext ctx) {
        return visit(ctx.getChild(0));
    }

    @Override
    public Node visitBlock(BlockContext ctx) {
        Token t = ctx.getStart();
        return new Block(stmts(ctx.statement()), line(t), col(t));
    }

    @Override
    public Node visitVariableDeclarationStatement(VariableDeclarationStatementContext ctx) {
        Token name = ctx.IDENTIFIER().getSymbol();
        Expr init = ctx.variableInitializer() == null ? null : expr(ctx.variableInitializer());
        return new VarDecl(typeRef(ctx.type()), name.getText(), List.of(), init, line(name), col(name));
    }

    @Override
    public Node visitVariableInitializer(VariableInitializerContext ctx) {
        return visit(ctx.getChild(0));
    }

    @Override
    public Node visitArrayInitializer(ArrayInitializerContext ctx) {
        List<Expr> elements = new ArrayList<>();
        for (VariableInitializerContext v : ctx.variableInitializer()) {
            elements.add(expr(v));
        }
        Token t = ctx.getStart();
        return new ListLiteral(elements, line(t), col(t));
    }

    @Override
    public Node visitExpressionStatement(ExpressionStatementContext ctx) {
        Token t = ctx.getStart();
        return new ExprStmt(expr(ctx.expression()), line(t), col(t));
    }

    @Override
    public Node visitIfStatement(IfStatementContext ctx) {
        Token t = ctx.IF().getSymbol();
        List<Branch> branches = new ArrayList<>();
        branches.add(new Branch(expr(ctx.expression()), body(ctx.statementOrBlock(0)), line(t), col(t)));
        List<Stmt> elseBody = null;
        if (ctx.ELSE() != null) {
            elseBody = body(ctx.statementOrBlock(1));
            // else if: flatten into the same IfStmt, as Y's sino.
            if (elseBody.size() == 1 && elseBody.get(0) instanceof IfStmt inner) {
                branches.addAll(inner.branches());
                elseBody = inner.elseBody();
            }
        }
        return new IfStmt(branches, elseBody, line(t), col(t));
    }

    @Override
    public Node visitWhileStatement(WhileStatementContext ctx) {
        Token t = ctx.WHILE().getSymbol();
        return new WhileStmt(expr(ctx.expression()), body(ctx.statementOrBlock()), line(t), col(t));
    }

    @Override
    public Node visitDoWhileStatement(DoWhileStatementContext ctx) {
        Token t = ctx.DO().getSymbol();
        return new DoWhileStmt(body(ctx.statementOrBlock()), expr(ctx.expression()), line(t), col(t));
    }

    @Override
    public Node visitForStatement(ForStatementContext ctx) {
        Stmt init = null;
        ForInitContext fi = ctx.forInit();
        if (fi != null) {
            if (fi.type() != null) {
                Token name = fi.IDENTIFIER().getSymbol();
                init = new VarDecl(typeRef(fi.type()), name.getText(), List.of(), expr(fi.expression()),
                        line(name), col(name));
            } else {
                init = new ExprStmt(expr(fi.expression()), line(fi.getStart()), col(fi.getStart()));
            }
        }
        List<Expr> updates = new ArrayList<>();
        if (ctx.forUpdate() != null) {
            for (ExpressionContext e : ctx.forUpdate().expression()) {
                updates.add(expr(e));
            }
        }
        Token t = ctx.FOR().getSymbol();
        return new ForStmt(init, expr(ctx.expression()), updates, body(ctx.statementOrBlock()), line(t), col(t));
    }

    @Override
    public Node visitSwitchStatement(SwitchStatementContext ctx) {
        List<Case> cases = new ArrayList<>();
        List<Stmt> defaultBody = null;
        for (SwitchLabelContext label : ctx.switchLabel()) {
            Token t = label.getStart();
            if (label.CASE() != null) {
                Expr value = literal(((TerminalNode) label.getChild(1)).getSymbol());
                cases.add(new Case(value, stmts(label.statement()), line(t), col(t)));
            } else {
                defaultBody = stmts(label.statement());
            }
        }
        Token t = ctx.SWITCH().getSymbol();
        return new SwitchStmt(expr(ctx.expression()), cases, defaultBody, line(t), col(t));
    }

    @Override
    public Node visitReturnStatement(ReturnStatementContext ctx) {
        Token t = ctx.RETURN().getSymbol();
        return new ReturnStmt(expr(ctx.expression()), line(t), col(t));
    }

    @Override
    public Node visitPrintlnStatement(PrintlnStatementContext ctx) {
        Token t = ctx.getStart();
        return new ExprStmt(new Print(args(ctx.argumentList()), true, line(t), col(t)), line(t), col(t));
    }

    @Override
    public Node visitPrintStatement(PrintStatementContext ctx) {
        Token t = ctx.getStart();
        return new ExprStmt(new Print(args(ctx.argumentList()), false, line(t), col(t)), line(t), col(t));
    }

    @Override
    public Node visitBreakStatement(BreakStatementContext ctx) {
        Token t = ctx.getStart();
        return new BreakStmt(line(t), col(t));
    }

    @Override
    public Node visitContinueStatement(ContinueStatementContext ctx) {
        Token t = ctx.getStart();
        return new ContinueStmt(line(t), col(t));
    }

    // ---------------------------------------------------------------- expressions

    @Override
    public Node visitExpression(ExpressionContext ctx) {
        return visit(ctx.assignmentExpression());
    }

    @Override
    public Node visitAssignmentExpression(AssignmentExpressionContext ctx) {
        Expr target = expr(ctx.ternaryExpression());
        if (ctx.assignmentExpression() == null) {
            return target;
        }
        Token op = ((TerminalNode) ctx.getChild(1)).getSymbol();
        Binary.Op compound = switch (op.getType()) {
            case ZetarianoLexer.PLUS_ASSIGN -> Binary.Op.SUMA;
            case ZetarianoLexer.MINUS_ASSIGN -> Binary.Op.RESTA;
            case ZetarianoLexer.MUL_ASSIGN -> Binary.Op.MULTIPLICACION;
            default -> null;
        };
        return new Assign(target, compound, expr(ctx.assignmentExpression()), line(op), col(op));
    }

    @Override
    public Node visitTernaryExpression(TernaryExpressionContext ctx) {
        Expr condition = expr(ctx.logicalOrExpression());
        if (ctx.QUESTION() == null) {
            return condition;
        }
        Token t = ctx.QUESTION().getSymbol();
        return new Conditional(condition, expr(ctx.expression(0)), expr(ctx.expression(1)), line(t), col(t));
    }

    @Override
    public Node visitLogicalOrExpression(LogicalOrExpressionContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitLogicalAndExpression(LogicalAndExpressionContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitEqualityExpression(EqualityExpressionContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitRelationalExpression(RelationalExpressionContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitAdditiveExpression(AdditiveExpressionContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitMultiplicativeExpression(MultiplicativeExpressionContext ctx) {
        return foldBinary(ctx);
    }

    @Override
    public Node visitUnaryExpression(UnaryExpressionContext ctx) {
        if (ctx.postfixExpression() != null) {
            return visit(ctx.postfixExpression());
        }
        Token t = ctx.getStart();
        if (ctx.castType() != null) {
            Token type = ctx.castType().getStart();
            return new Cast(new TypeRef(type.getText(), 0, line(type), col(type)), expr(ctx.unaryExpression()),
                    line(t), col(t));
        }
        Unary.Op kind = switch (t.getType()) {
            case ZetarianoLexer.PLUS -> Unary.Op.POSITIVO;
            case ZetarianoLexer.MINUS -> Unary.Op.NEGATIVO;
            case ZetarianoLexer.NOT -> Unary.Op.NO;
            case ZetarianoLexer.PLUS_PLUS -> Unary.Op.PRE_INCREMENTO;
            default -> Unary.Op.PRE_DECREMENTO;
        };
        return new Unary(kind, expr(ctx.unaryExpression()), line(t), col(t));
    }

    @Override
    public Node visitPostfixExpression(PostfixExpressionContext ctx) {
        Expr result = expr(ctx.primaryExpression());
        for (PostfixOpContext op : ctx.postfixOp()) {
            Token t = op.getStart();
            if (op.DOT() != null) {
                result = new FieldAccess(result, op.IDENTIFIER().getText(), line(t), col(t));
            } else if (op.LBRACKET() != null) {
                result = new Index(result, expr(op.expression()), line(t), col(t));
            } else if (op.LPAREN() != null) {
                result = call(result, args(op.argumentList()));
            } else if (op.PLUS_PLUS() != null) {
                result = new Unary(Unary.Op.POST_INCREMENTO, result, line(t), col(t));
            } else {
                result = new Unary(Unary.Op.POST_DECREMENTO, result, line(t), col(t));
            }
        }
        return result;
    }

    /** {@code f(args)} → Call, {@code obj.m(args)} → MethodCall, {@code super(args)} → Call named "super". */
    static Expr call(Expr callee, List<Expr> args) {
        if (callee instanceof FieldAccess f) {
            return new MethodCall(f.target(), f.field(), args, f.line(), f.column());
        }
        String name = callee instanceof Var v ? v.name() : callee instanceof Super ? "super" : "this";
        return new Call(name, args, callee.line(), callee.column());
    }

    private static Literal literal(Token t) {
        Literal.Kind kind = switch (t.getType()) {
            case ZetarianoLexer.INT_LITERAL -> Literal.Kind.ENTERO;
            case ZetarianoLexer.DOUBLE_LITERAL -> Literal.Kind.FLOTANTE;
            case ZetarianoLexer.CHAR_LITERAL -> Literal.Kind.CARACTER;
            case ZetarianoLexer.STRING_LITERAL -> Literal.Kind.CADENA;
            case ZetarianoLexer.NULL -> Literal.Kind.NULO;
            default -> Literal.Kind.BOOL;
        };
        return new Literal(kind, t.getText(), line(t), col(t));
    }

    @Override
    public Node visitPrimaryExpression(PrimaryExpressionContext ctx) {
        Token t = ctx.getStart();
        if (ctx.arrayCreation() != null) {
            ArrayCreationContext a = ctx.arrayCreation();
            Token type = ((TerminalNode) a.getChild(1)).getSymbol();
            List<Expr> sizes = new ArrayList<>();
            for (ExpressionContext e : a.expression()) {
                sizes.add(expr(e));
            }
            return new NewArray(new TypeRef(type.getText(), 0, line(type), col(type)), sizes, line(t), col(t));
        }
        switch (t.getType()) {
            case ZetarianoLexer.THIS:
                return new This(line(t), col(t));
            case ZetarianoLexer.SUPER:
                return new Super(line(t), col(t));
            case ZetarianoLexer.READLN:
                return new Read(List.of(), line(t), col(t));
            case ZetarianoLexer.IDENTIFIER:
                return new Var(t.getText(), line(t), col(t));
            case ZetarianoLexer.NEW:
                return new New(ctx.IDENTIFIER().getText(), args(ctx.argumentList()), line(t), col(t));
            case ZetarianoLexer.LPAREN:
                return expr(ctx.expression());
            default:
                return literal(t);
        }
    }
}
