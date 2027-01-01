package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.Import;
import com.cunoc.contactoalien.compiler.ast.Node.Program;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.semantic.SemanticAnalyzer;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.syntax.ParseResult;
import com.cunoc.contactoalien.compiler.types.ClassType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** One file of a program, with the files it uses. {@code ast} is null when it has lexical or syntax errors. */
final class SourceUnit {

    /** A file made visible by an import; {@code name} is the class it gives, or empty for a .y. */
    record Link(Import at, String name, SourceUnit unit) {
    }

    private final String path;
    private final ParseResult parse;
    private final Program ast;
    private final SemanticAnalyzer analyzer;
    private final List<Link> links = new ArrayList<>();

    /** @param path path from the root of the project; empty when it is unknown */
    SourceUnit(String path, ParseResult parse, Program ast) {
        this.path = path;
        this.parse = parse;
        this.ast = ast;
        this.analyzer = new SemanticAnalyzer(parse.language(), packageName());
    }

    String path() {
        return path;
    }

    Language language() {
        return parse.language();
    }

    ParseResult parse() {
        return parse;
    }

    Program ast() {
        return ast;
    }

    boolean parsed() {
        return ast != null;
    }

    SemanticAnalyzer analyzer() {
        return analyzer;
    }

    List<Link> links() {
        return links;
    }

    /** Folder from the root, with a final '/', or an empty string at the root. */
    String folder() {
        return path.substring(0, path.lastIndexOf('/') + 1);
    }

    /** Package that the folder stands for, e.g. "escuela.modelos". */
    String packageName() {
        String folder = folder();
        return folder.isEmpty() ? "" : folder.substring(0, folder.length() - 1).replace('/', '.');
    }

    /** File name without the extension. */
    String baseName() {
        String file = path.substring(path.lastIndexOf('/') + 1);
        int dot = file.lastIndexOf('.');
        return dot < 0 ? file : file.substring(0, dot);
    }

    /** The class of a .z; an external one, with unknown members, when the file could not be parsed. */
    ClassType classType() {
        ClassType declared = analyzer.declaredClass();
        return declared != null ? declared : ClassType.external(packageName(), baseName());
    }

    /** Errors of this file only, by position. */
    List<CompilerError> errors() {
        List<CompilerError> result = new ArrayList<>(parsed() ? analyzer.errors() : parse.errors());
        result.sort(Comparator.comparingInt(CompilerError::line).thenComparingInt(CompilerError::column));
        return result;
    }
}
