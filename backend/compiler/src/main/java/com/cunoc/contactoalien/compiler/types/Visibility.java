package com.cunoc.contactoalien.compiler.types;

/** Access level of a class member, from the most restricted to the most open. */
public enum Visibility {
    PRIVATE("private"),
    /** No modifier: the classes of the same package. */
    PACKAGE("paquete"),
    PROTECTED("protected"),
    PUBLIC("public");

    private final String word;

    Visibility(String word) {
        this.word = word;
    }

    /** The modifier as the AST keeps it; "paquete" when there is none. */
    public String word() {
        return word;
    }

    public static Visibility of(String word) {
        for (Visibility v : values()) {
            if (v.word.equals(word)) {
                return v;
            }
        }
        throw new IllegalArgumentException("Unknown visibility: " + word);
    }

    public boolean isLessThan(Visibility other) {
        return compareTo(other) < 0;
    }
}
