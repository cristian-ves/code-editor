package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoLexer;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoParser.ArrayCreationContext;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoParser.ClassDeclarationContext;
import com.cunoc.contactoalien.compiler.syntax.zetariano.ZetarianoParser.TypeContext;
import java.util.LinkedHashSet;
import java.util.Set;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

/** Names of a .z written where a class can go: a type, {@code extends} and {@code new}. */
final class ClassNames {

    private ClassNames() {
    }

    static Set<String> usedIn(ParseTree tree) {
        Set<String> names = new LinkedHashSet<>();
        collect(tree, names);
        return names;
    }

    private static void collect(ParseTree tree, Set<String> names) {
        for (int i = 0; i < tree.getChildCount(); i++) {
            ParseTree child = tree.getChild(i);
            if (!isToken(child, ZetarianoLexer.IDENTIFIER)) {
                collect(child, names);
            } else if (tree instanceof TypeContext || tree instanceof ArrayCreationContext
                    || tree instanceof ClassDeclarationContext
                    || (i > 0 && isToken(tree.getChild(i - 1), ZetarianoLexer.NEW))) {
                names.add(child.getText());
            }
        }
    }

    private static boolean isToken(ParseTree node, int type) {
        return node instanceof TerminalNode t && t.getSymbol().getType() == type;
    }
}
