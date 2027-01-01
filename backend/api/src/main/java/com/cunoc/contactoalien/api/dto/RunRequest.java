package com.cunoc.contactoalien.api.dto;

import java.util.List;

/**
 * Body of {@code POST /api/run}.
 *
 * @param entry path of the .pig to run; it must be one of {@code files}
 * @param files every file of the workspace, so that imports can be resolved
 * @param input what the program reads, one value per line; may be null
 * @param target "c", the default, or "riscv"
 */
public record RunRequest(String entry, List<SourceFileDto> files, String input, String target) {
}
