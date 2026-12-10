package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.Program;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.symbols.SymbolTable;
import com.cunoc.contactoalien.compiler.syntax.ParseResult;
import com.cunoc.contactoalien.compiler.types.TypeTable;
import java.util.List;

/**
 * Result of compiling one file. {@code ast}, {@code symbols} and {@code types} are null when there were lexical or
 * syntax errors.
 */
public record CompilationResult(ParseResult parse, Program ast, SymbolTable symbols, TypeTable types,
        List<CompilerError> errors) {

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public boolean analyzed() {
        return ast != null;
    }
}
