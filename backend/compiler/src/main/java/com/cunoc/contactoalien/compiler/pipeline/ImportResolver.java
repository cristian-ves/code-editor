package com.cunoc.contactoalien.compiler.pipeline;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/** Finds the files of a project, always from its root, for the imports of a program ({@code import modelos.Persona.z}, {@code import modelos.*}). */
@FunctionalInterface
public interface ImportResolver {

    /** Resolver that knows no files: every import is reported as missing. */
    ImportResolver NONE = path -> Optional.empty();

    /**
     * Returns the content of the imported file, or empty if it does not exist.
     *
     * @param path path from the root of the project, with '/' between folders, e.g. "modelos/Persona.z"
     * @throws IOException if the file exists but cannot be read
     */
    Optional<String> resolve(String path) throws IOException;

    /**
     * Returns the names of the files directly inside a folder, in any order, or an empty list if it does not exist.
     *
     * @param folder path from the root of the project, with '/' between folders, e.g. "modelos"
     * @throws IOException if the folder exists but cannot be read
     */
    default List<String> list(String folder) throws IOException {
        return List.of();
    }

    /** Path that identifies the imported file in its errors; by default, the same one. */
    default String pathOf(String path) {
        return path;
    }
}
