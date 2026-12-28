package com.cunoc.contactoalien.api.dto;

/**
 * Body of {@code POST /api/tokenize}. The language is taken from {@code language} or, when it is missing, from the
 * extension of {@code path}.
 *
 * @param language "y", "z" or "pig" (a language name such as "zetariano" is accepted too)
 * @param path     file name or path, e.g. "modelos/Persona.z"
 * @param content  source code to color
 */
public record TokenizeRequest(String language, String path, String content) {
}
