package com.cunoc.contactoalien.compiler.common;

/** Compiler phase that produced an error. Constant names and labels are user-facing (Spanish). */
public enum Phase {
    LEXICO("léxico"),
    SINTACTICO("sintáctico"),
    SEMANTICO("semántico");

    private final String label;

    Phase(String label) {
        this.label = label;
    }

    /** Lower-case Spanish adjective, e.g. "sintáctico". */
    public String label() {
        return label;
    }
}
