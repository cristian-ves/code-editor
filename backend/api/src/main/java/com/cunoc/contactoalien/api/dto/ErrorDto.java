package com.cunoc.contactoalien.api.dto;

/**
 * A compiler error; {@code phase} is the Spanish phase name, e.g. "semántico". {@code file} is the workspace path of
 * the imported file that has the error, and is empty for the entry file.
 */
public record ErrorDto(String phase, String message, int line, int column, String file) {
}
