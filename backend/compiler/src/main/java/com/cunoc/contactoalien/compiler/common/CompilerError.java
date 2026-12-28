package com.cunoc.contactoalien.compiler.common;

import java.util.Objects;

/**
 * An error found while compiling.
 *
 * @param phase   phase that found it
 * @param message user-facing message
 * @param line    line, starting at 1
 * @param column  column, starting at 1
 * @param file    path of the imported file that has the error; empty for the compiled file
 */
public record CompilerError(Phase phase, String message, int line, int column, String file) {

    public CompilerError {
        Objects.requireNonNull(phase, "phase");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(file, "file");
    }

    /** An error of the compiled file. */
    public CompilerError(Phase phase, String message, int line, int column) {
        this(phase, message, line, column, "");
    }

    /** The same error, placed in another file. */
    public CompilerError withFile(String path) {
        return new CompilerError(phase, message, line, column, path);
    }

    /** Formats the error as "Error sintáctico en línea 4, columna 9: mensaje", with the file first if it is another one. */
    public String format() {
        return "Error " + phase.label() + " en " + (file.isEmpty() ? "" : file + ", ") + "línea " + line + ", columna " + column + ": " + message;
    }

    @Override
    public String toString() {
        return format();
    }
}
