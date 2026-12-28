package com.cunoc.contactoalien.api.dto;

import java.util.List;

/**
 * Result of {@code POST /api/compile}. {@code ast}, {@code astDot}, {@code symbols} and {@code types} are null when
 * there were lexical or syntax errors. {@code astDot} is the same tree in Graphviz DOT, drawn by the client.
 * {@code quadruples} and {@code threeAddressCode} are empty when there was any error.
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
        String threeAddressCode) {
}
