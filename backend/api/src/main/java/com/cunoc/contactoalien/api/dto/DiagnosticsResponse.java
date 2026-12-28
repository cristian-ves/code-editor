package com.cunoc.contactoalien.api.dto;

import java.util.List;

/** Result of {@code POST /api/diagnostics}: the errors of the entry file, sorted by position, then those
 * of each imported file. */
public record DiagnosticsResponse(List<ErrorDto> errors) {
}
