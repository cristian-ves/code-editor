package com.cunoc.contactoalien.compiler.syntax;

import com.cunoc.contactoalien.compiler.common.CompilerError;
import java.util.List;
import org.antlr.v4.runtime.Vocabulary;
import org.antlr.v4.runtime.tree.ParseTree;

/**
 * Result of lexing and parsing one source file.
 *
 * @param language   language that was parsed
 * @param tree       parse tree from the start rule; when there are errors it is incomplete and must not be used
 * @param ruleNames  parser rule names, to print the tree
 * @param vocabulary token vocabulary, to print the tree
 * @param errors     lexical and syntax errors, sorted by position
 */
public record ParseResult(Language language, ParseTree tree, List<String> ruleNames, Vocabulary vocabulary,
        List<CompilerError> errors) {

    public ParseResult {
        ruleNames = List.copyOf(ruleNames);
        errors = List.copyOf(errors);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /** The parse tree as indented text, one node per line. */
    public String treeAsText() {
        return ParseTreePrinter.print(tree, ruleNames, vocabulary);
    }
}
