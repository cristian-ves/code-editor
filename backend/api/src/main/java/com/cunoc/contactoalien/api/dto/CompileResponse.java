package com.cunoc.contactoalien.api.dto;

import java.util.List;

/**
 * Result of {@code POST /api/compile}. {@code ast}, {@code astDot}, {@code symbols} and {@code types} are null when
 * there were lexical or syntax errors. {@code astDot} is the same tree in Graphviz DOT, drawn by the client.
 * {@code quadruples} and {@code cCode} are empty when there was any error. {@code cMessage} tells why a file without
 * errors has no C code; otherwise it is empty. {@code riscvCode} and {@code riscvMessage} are the same for RISC-V.
 */
public record CompileResponse(
        String language,
        boolean success,
        List<ErrorDto> errors,
        AstNodeDto ast,
        String astDot,
        List<SymbolDto> symbols,
        List<TypeDto> types,
        List<QuadrupleDto> quadruples,
        String cCode,
        String cMessage,
        String riscvCode,
        String riscvMessage) {
}
