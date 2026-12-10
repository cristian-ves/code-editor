package com.cunoc.contactoalien.compiler.ast.render;

import com.cunoc.contactoalien.compiler.ast.AstVisitor;
import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.*;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Renders an AST as indented text, as Graphviz DOT, and as PNG through the {@code dot} command. */
public final class AstRenderer {

    /** Display tree: a Spanish label and its children. */
    private record View(String label, List<View> children) {
    }

    private AstRenderer() {
    }

    public static String toText(Node root) {
        StringBuilder out = new StringBuilder();
        appendText(root.accept(new ViewBuilder()), 0, out);
        return out.toString();
    }

    public static String toDot(Node root) {
        StringBuilder out = new StringBuilder();
        out.append("digraph AST {\n");
        out.append("  node [shape=box, style=\"rounded,filled\", fillcolor=\"#eef3fb\", fontname=\"Helvetica\"];\n");
        appendDot(root.accept(new ViewBuilder()), new int[] {0}, out);
        out.append("}\n");
        return out.toString();
    }

    /**
     * Writes {@code file} as PNG by piping the DOT to the {@code dot} command.
     *
     * @throws IOException if {@code dot} is not available or fails
     */
    public static void toPng(Node root, Path file) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Process process = new ProcessBuilder("dot", "-Tpng", "-o", file.toString())
                .redirectErrorStream(true)
                .start();
        try (OutputStream in = process.getOutputStream()) {
            in.write(toDot(root).getBytes(StandardCharsets.UTF_8));
        }
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        try {
            if (!process.waitFor(30, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IOException("dot no terminó a tiempo");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrumpido esperando a dot", e);
        }
        if (process.exitValue() != 0) {
            throw new IOException("dot terminó con código " + process.exitValue() + ": " + output.strip());
        }
    }

    private static void appendText(View view, int depth, StringBuilder out) {
        out.append("  ".repeat(depth)).append(view.label()).append('\n');
        for (View child : view.children()) {
            appendText(child, depth + 1, out);
        }
    }

    private static int appendDot(View view, int[] counter, StringBuilder out) {
        int id = counter[0]++;
        out.append("  n").append(id).append(" [label=\"").append(escapeDot(view.label())).append("\"];\n");
        for (View child : view.children()) {
            int childId = appendDot(child, counter, out);
            out.append("  n").append(id).append(" -> n").append(childId).append(";\n");
        }
        return id;
    }

    private static String escapeDot(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    /** Builds the display tree, with Spanish labels. */
    private static final class ViewBuilder implements AstVisitor<View> {

        private static View leaf(String label) {
            return new View(label, List.of());
        }

        private View node(String label, Object... parts) {
            List<View> children = new ArrayList<>();
            for (Object part : parts) {
                if (part instanceof Node n) {
                    children.add(n.accept(this));
                } else if (part instanceof View v) {
                    children.add(v);
                }
            }
            return new View(label, children);
        }

        private View group(String label, List<? extends Node> nodes) {
            List<View> children = new ArrayList<>();
            for (Node n : nodes) {
                children.add(n.accept(this));
            }
            return new View(label, children);
        }

        private static String pos(Node n) {
            return " [" + n.line() + ":" + n.column() + "]";
        }

        @Override
        public View visitProgram(Program n) {
            List<View> children = new ArrayList<>();
            for (Decl d : n.declarations()) {
                children.add(d.accept(this));
            }
            if (!n.body().isEmpty()) {
                children.add(group("Principal", n.body()));
            }
            return new View("Programa", children);
        }

        @Override
        public View visitTypeRef(TypeRef n) {
            return leaf("Tipo: " + n);
        }

        @Override
        public View visitBranch(Branch n) {
            return node("Rama" + pos(n), node("Condición", n.condition()), group("Cuerpo", n.body()));
        }

        @Override
        public View visitCase(Case n) {
            return node("Caso" + pos(n), node("Valor", n.value()), group("Cuerpo", n.body()));
        }

        @Override
        public View visitStructDecl(StructDecl n) {
            return group("Estructura: " + n.name() + pos(n), n.members());
        }

        @Override
        public View visitFuncDecl(FuncDecl n) {
            String returns = n.returnType() == null ? "vacio" : n.returnType().toString();
            return node("Función: " + n.name() + " -> " + returns + pos(n),
                    group("Parámetros", n.params()), group("Cuerpo", n.body()));
        }

        @Override
        public View visitParam(Param n) {
            return leaf("Parámetro: " + n.type() + " " + n.name() + pos(n));
        }

        @Override
        public View visitVarDecl(VarDecl n) {
            StringBuilder sizes = new StringBuilder();
            n.sizes().forEach(s -> sizes.append('[').append(s).append(']'));
            String type = n.type() == null ? "(tipo inferido)" : n.type().toString();
            return node("Declaración: " + type + " " + n.name() + sizes + pos(n), n.init());
        }

        @Override
        public View visitIfStmt(IfStmt n) {
            List<View> children = new ArrayList<>();
            for (int i = 0; i < n.branches().size(); i++) {
                Branch b = n.branches().get(i);
                View branch = b.accept(this);
                children.add(new View((i == 0 ? "si" : "sino") + pos(b), branch.children()));
            }
            if (n.elseBody() != null) {
                children.add(group("contrario", n.elseBody()));
            }
            return new View("Si" + pos(n), children);
        }

        @Override
        public View visitSwitchStmt(SwitchStmt n) {
            List<View> children = new ArrayList<>();
            children.add(node("Valor", n.subject()));
            for (Case c : n.cases()) {
                children.add(c.accept(this));
            }
            if (n.defaultBody() != null) {
                children.add(group("Siempre", n.defaultBody()));
            }
            return new View("Elegir" + pos(n), children);
        }

        @Override
        public View visitForStmt(ForStmt n) {
            return node("Para" + pos(n), node("Inicio", n.init()), node("Condición", n.condition()),
                    group("Actualización", n.updates()), group("Cuerpo", n.body()));
        }

        @Override
        public View visitWhileStmt(WhileStmt n) {
            return node("Mientras" + pos(n), node("Condición", n.condition()), group("Cuerpo", n.body()));
        }

        @Override
        public View visitDoWhileStmt(DoWhileStmt n) {
            return node("Hacer-mientras" + pos(n), group("Cuerpo", n.body()), node("Condición", n.condition()));
        }

        @Override
        public View visitReturnStmt(ReturnStmt n) {
            return node("Retornar" + pos(n), n.value());
        }

        @Override
        public View visitBreakStmt(BreakStmt n) {
            return leaf("Romper" + pos(n));
        }

        @Override
        public View visitContinueStmt(ContinueStmt n) {
            return leaf("Continuar" + pos(n));
        }

        @Override
        public View visitExprStmt(ExprStmt n) {
            return n.expr().accept(this);
        }

        @Override
        public View visitAssign(Assign n) {
            String op = n.op() == null ? "=" : n.op().symbol() + "=";
            return node("Asignación (" + op + ")" + pos(n), n.target(), n.value());
        }

        @Override
        public View visitBinary(Binary n) {
            return node("Operación: " + n.op().label() + " (" + n.op().symbol() + ")" + pos(n), n.left(), n.right());
        }

        @Override
        public View visitUnary(Unary n) {
            return node("Operación: " + n.op().label() + " (" + n.op().symbol() + ")" + pos(n), n.operand());
        }

        @Override
        public View visitLiteral(Literal n) {
            return leaf("Literal " + n.kind().name().toLowerCase() + ": " + n.text());
        }

        @Override
        public View visitVar(Var n) {
            return leaf("Variable: " + n.name() + pos(n));
        }

        @Override
        public View visitFieldAccess(FieldAccess n) {
            return node("Acceso a campo: ." + n.field() + pos(n), n.target());
        }

        @Override
        public View visitIndex(Index n) {
            return node("Acceso a índice" + pos(n), n.target(), n.index());
        }

        @Override
        public View visitCall(Call n) {
            return group("Llamada: " + n.name() + pos(n), n.args());
        }

        @Override
        public View visitPrint(Print n) {
            return group((n.newline() ? "Imprimir línea" : "Imprimir") + pos(n), n.args());
        }

        @Override
        public View visitRead(Read n) {
            return group("Leer" + pos(n), n.args());
        }

        @Override
        public View visitListLiteral(ListLiteral n) {
            return group("Lista { }" + pos(n), n.elements());
        }

        @Override
        public View visitMember(Member n) {
            View decl = n.decl().accept(this);
            String kind = switch (n.kind()) {
                case ATRIBUTO -> "Atributo";
                case CONSTRUCTOR -> "Constructor";
                case METODO -> "Método";
            };
            String label = decl.label().replaceFirst("^(Declaración|Función)", kind);
            if (n.kind() == Member.Kind.CONSTRUCTOR) {
                label = label.replace(" -> vacio", "");
            }
            label = label + " (" + n.visibility()
                    + (n.override() ? ", @Override" : "") + ")";
            return new View(label, decl.children());
        }

        @Override
        public View visitImport(Import n) {
            return leaf("Import: " + n.name() + pos(n));
        }

        @Override
        public View visitClassDecl(ClassDecl n) {
            String parent = n.superName() == null ? "" : " extends " + n.superName();
            return group("Clase: " + n.name() + parent + pos(n), n.members());
        }

        @Override
        public View visitBlock(Block n) {
            return group("Bloque" + pos(n), n.body());
        }

        @Override
        public View visitConditional(Conditional n) {
            return node("Condicional (?:)" + pos(n), n.condition(), n.then(), n.otherwise());
        }

        @Override
        public View visitCast(Cast n) {
            return node("Conversión a " + n.type() + pos(n), n.expr());
        }

        @Override
        public View visitThis(This n) {
            return leaf("this" + pos(n));
        }

        @Override
        public View visitSuper(Super n) {
            return leaf("super" + pos(n));
        }

        @Override
        public View visitNew(New n) {
            return group("Nuevo objeto: " + n.className() + pos(n), n.args());
        }

        @Override
        public View visitNewArray(NewArray n) {
            return group("Nuevo arreglo: " + n.element() + pos(n), n.sizes());
        }

        @Override
        public View visitMethodCall(MethodCall n) {
            List<View> children = new ArrayList<>();
            children.add(node("Objeto", n.target()));
            for (Expr arg : n.args()) {
                children.add(arg.accept(this));
            }
            return new View("Llamada a método: " + n.name() + pos(n), children);
        }
    }
}
