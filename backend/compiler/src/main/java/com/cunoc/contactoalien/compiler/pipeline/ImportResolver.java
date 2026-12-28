package com.cunoc.contactoalien.compiler.pipeline;

import java.io.IOException;
import java.util.Optional;

/** Finds the content of a file imported by a Pig program ({@code import modelos.Persona.z}). */
@FunctionalInterface
public interface ImportResolver {

    /** Resolver that knows no files: every import is reported as missing. */
    ImportResolver NONE = path -> Optional.empty();

    /**
     * Returns the content of the imported file, or empty if it does not exist.
     *
     * @param relativePath path relative to the importing file, with '/' between folders, e.g. "modelos/Persona.z"
     * @throws IOException if the file exists but cannot be read
     */
    Optional<String> resolve(String relativePath) throws IOException;

    /** Path that identifies the imported file in its errors; by default, the one written in the import. */
    default String pathOf(String relativePath) {
        return relativePath;
    }
}
