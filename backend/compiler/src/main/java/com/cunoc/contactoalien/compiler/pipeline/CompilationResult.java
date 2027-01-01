package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.Program;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.symbols.SymbolTable;
import com.cunoc.contactoalien.compiler.syntax.ParseResult;
import com.cunoc.contactoalien.compiler.types.TypeTable;
import java.util.List;

/**
 * Result of compiling one file. {@code ast}, {@code symbols} and {@code types} are null when there were lexical or
 * syntax errors. {@code quadruples} and {@code threeAddressCode} are empty when there was any error. {@code cCode} is
 * empty unless the program can run, and {@code cMessage} then tells why (it is empty when there are errors to read);
 * {@code riscvCode} and {@code riscvMessage} are the same for RISC-V.
 */
public record CompilationResult(ParseResult parse, Program ast, SymbolTable symbols, TypeTable types,
        List<CompilerError> errors, List<Quadruple> quadruples, String threeAddressCode,
        String cCode, String cMessage, String riscvCode, String riscvMessage) {

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public boolean analyzed() {
        return ast != null;
    }
}
