package com.cunoc.contactoalien.api.dto;

/** A row of the symbol table. */
public record SymbolDto(String name, String category, String type, String scope, int line, int column) {
}
