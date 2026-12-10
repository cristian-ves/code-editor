package com.cunoc.contactoalien.compiler.common;

import java.util.Objects;

/**
 * An error found while compiling.
 *
 * @param phase   phase that found it
 * @param message user-facing message, in Spanish
 * @param line    line, starting at 1
 * @param column  column, starting at 1
 */
public record CompilerError(Phase phase, String message, int line, int column) {

    public CompilerError {
        Objects.requireNonNull(phase, "phase");
        Objects.requireNonNull(message, "message");
    }

    /** Formats the error as "Error sintáctico en línea 4, columna 9: mensaje". */
    public String format() {
        return "Error " + phase.label() + " en línea " + line + ", columna " + column + ": " + message;
    }

    @Override
    public String toString() {
        return format();
    }
}
