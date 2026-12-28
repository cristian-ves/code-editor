package com.cunoc.contactoalien.api.dto;

import java.util.List;

/** Result of {@code POST /api/tokenize}: the tokens in source order. */
public record TokenizeResponse(List<TokenDto> tokens) {
}
