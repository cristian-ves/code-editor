package com.cunoc.contactoalien.api.dto;

import java.util.List;

/**
 * Body of {@code POST /api/compile}.
 *
 * @param entry path of the file to compile; it must be one of {@code files}
 * @param files every file of the workspace, so that Pig imports can be resolved
 */
public record CompileRequest(String entry, List<SourceFileDto> files) {
}
