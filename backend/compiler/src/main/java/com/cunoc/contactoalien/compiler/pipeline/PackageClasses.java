package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.ClassDecl;
import com.cunoc.contactoalien.compiler.ast.Node.Decl;
import com.cunoc.contactoalien.compiler.ast.Node.Import;
import com.cunoc.contactoalien.compiler.ast.Node.Program;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.syntax.SourceParser;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoLexer;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoParser.ArrayCreationContext;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoParser.ClassDeclarationContext;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoParser.TypeContext;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

/**
 * Classes of the same package that a .z uses without importing them. The package is the declared one or, without a
 * declaration, the folder of the file.
 */
final class PackageClasses {

    private static final String EXTENSION = "." + Language.ZETARIANO.extension();

    private final String packageName;
    private final String folder;
    private final ImportResolver resolver;

    private PackageClasses(String packageName, String folder, ImportResolver resolver) {
        this.packageName = packageName;
        this.folder = folder;
        this.resolver = resolver;
    }

    /**
     * The missing imports of a file, as if they had been written.
     *
     * @param program the file, with its wildcard imports expanded
     * @param path    path of the file for {@code resolver}
     */
    static List<Import> importsFor(ParseTree tree, Program program, String path, ImportResolver resolver)
            throws IOException {
        Map<String, Token> used = new LinkedHashMap<>();
        collectClassNames(tree, used);
        for (Decl d : program.declarations()) {
            if (d instanceof ClassDecl c) {
                used.remove(c.name());
            } else if (d instanceof Import i) {
                used.remove(i.name().substring(i.name().lastIndexOf('.') + 1));
            }
        }
        PackageClasses classes = new PackageClasses(packageOf(tree), path.substring(0, path.lastIndexOf('/') + 1),
                resolver);
        List<Import> imports = new ArrayList<>();
        for (Map.Entry<String, Token> use : used.entrySet()) {
            Optional<String> name = classes.find(use.getKey());
            if (name.isPresent()) {
                Token at = use.getValue();
                imports.add(new Import(name.get(), false, at.getLine(), at.getCharPositionInLine() + 1));
            }
        }
        return imports;
    }

    /** Names written where a class can go: a type, {@code extends} and {@code new}. */
    private static void collectClassNames(ParseTree tree, Map<String, Token> names) {
        for (int i = 0; i < tree.getChildCount(); i++) {
            ParseTree child = tree.getChild(i);
            if (!isToken(child, ZetarianoLexer.IDENTIFIER)) {
                collectClassNames(child, names);
            } else if (tree instanceof TypeContext || tree instanceof ArrayCreationContext
                    || tree instanceof ClassDeclarationContext
                    || (i > 0 && isToken(tree.getChild(i - 1), ZetarianoLexer.NEW))) {
                names.putIfAbsent(child.getText(), ((TerminalNode) child).getSymbol());
            }
        }
    }

    private static boolean isToken(ParseTree node, int type) {
        return node instanceof TerminalNode t && t.getSymbol().getType() == type;
    }

    /** Declared package, or an empty string. */
    private static String packageOf(ParseTree tree) {
        ClassDeclarationContext file = (ClassDeclarationContext) tree;
        boolean declared = file.packageDecl() != null && file.packageDecl().qualifiedName() != null;
        return declared ? file.packageDecl().qualifiedName().getText() : "";
    }

    /** Full name of a class of the package, looked up in the folder of the package and then next to the file. */
    private Optional<String> find(String className) throws IOException {
        List<String> folders = packageName.isEmpty() ? List.of(folder)
                : List.of(packageName.replace('.', '/') + "/", folder);
        for (String candidate : folders) {
            Optional<String> source = resolver.resolve(candidate + className + EXTENSION);
            if (source.isPresent() && inSamePackage(source.get())) {
                return Optional.of(candidate.replace('/', '.') + className);
            }
        }
        return Optional.empty();
    }

    private boolean inSamePackage(String source) {
        String other = packageOf(SourceParser.parse(source, Language.ZETARIANO).tree());
        return packageName.isEmpty() || other.isEmpty() || other.equals(packageName);
    }
}
