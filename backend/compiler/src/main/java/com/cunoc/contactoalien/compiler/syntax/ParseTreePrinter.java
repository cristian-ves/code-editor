package com.cunoc.contactoalien.compiler.syntax;

import java.util.List;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.Vocabulary;
import org.antlr.v4.runtime.tree.ErrorNode;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

/** Prints a parse tree as indented text: rules by name, tokens as {@code TYPE 'text'}. */
final class ParseTreePrinter {

    private static final String INDENT = "  ";

    private ParseTreePrinter() {
    }

    static String print(ParseTree tree, List<String> ruleNames, Vocabulary vocabulary) {
        StringBuilder out = new StringBuilder();
        print(tree, ruleNames, vocabulary, 0, out);
        return out.toString();
    }

    private static void print(ParseTree node, List<String> ruleNames, Vocabulary vocabulary, int depth,
            StringBuilder out) {
        out.append(INDENT.repeat(depth));
        if (node instanceof ErrorNode error) {
            out.append("<error> '").append(TokenNames.escape(error.getText())).append("'\n");
        } else if (node instanceof TerminalNode terminal) {
            Token token = terminal.getSymbol();
            String name = token.getType() == Token.EOF ? "EOF" : vocabulary.getSymbolicName(token.getType());
            out.append(name);
            if (token.getType() != Token.EOF) {
                out.append(" '").append(TokenNames.escape(token.getText())).append('\'');
            }
            out.append('\n');
        } else if (node instanceof ParserRuleContext rule) {
            out.append(ruleNames.get(rule.getRuleIndex())).append('\n');
            for (int i = 0; i < rule.getChildCount(); i++) {
                print(rule.getChild(i), ruleNames, vocabulary, depth + 1, out);
            }
        }
    }
}
