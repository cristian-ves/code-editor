package com.cunoc.contactoalien.api.dto;

import java.util.List;

/** A node of the displayed AST: its Spanish label and its children. */
public record AstNodeDto(String label, List<AstNodeDto> children) {
}
