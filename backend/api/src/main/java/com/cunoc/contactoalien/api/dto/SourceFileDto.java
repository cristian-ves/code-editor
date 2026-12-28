package com.cunoc.contactoalien.api.dto;

/**
 * A file of the workspace.
 *
 * @param path path from the workspace root, with '/' between folders, e.g. "carpeta/principal.pig"
 */
public record SourceFileDto(String path, String content) {
}
