package com.cunoc.contactoalien.compiler.ast;

import com.cunoc.contactoalien.compiler.ast.Node.*;

/** Classic visitor over the AST: one method per record. */
public interface AstVisitor<R> {

    R visitProgram(Program node);

    R visitTypeRef(TypeRef node);

    R visitBranch(Branch node);

    R visitCase(Case node);

    R visitStructDecl(StructDecl node);

    R visitFuncDecl(FuncDecl node);

    R visitParam(Param node);

    R visitVarDecl(VarDecl node);

    R visitIfStmt(IfStmt node);

    R visitSwitchStmt(SwitchStmt node);

    R visitForStmt(ForStmt node);

    R visitWhileStmt(WhileStmt node);

    R visitDoWhileStmt(DoWhileStmt node);

    R visitReturnStmt(ReturnStmt node);

    R visitBreakStmt(BreakStmt node);

    R visitContinueStmt(ContinueStmt node);

    R visitExprStmt(ExprStmt node);

    R visitAssign(Assign node);

    R visitBinary(Binary node);

    R visitUnary(Unary node);

    R visitLiteral(Literal node);

    R visitVar(Var node);

    R visitFieldAccess(FieldAccess node);

    R visitIndex(Index node);

    R visitCall(Call node);

    R visitPrint(Print node);

    R visitRead(Read node);

    R visitListLiteral(ListLiteral node);

    // Zetariano and Pig Latin

    R visitMember(Member node);

    R visitPackageDecl(PackageDecl node);

    R visitImport(Import node);

    R visitClassDecl(ClassDecl node);

    R visitBlock(Block node);

    R visitConditional(Conditional node);

    R visitCast(Cast node);

    R visitThis(This node);

    R visitSuper(Super node);

    R visitNew(New node);

    R visitNewArray(NewArray node);

    R visitMethodCall(MethodCall node);
}
