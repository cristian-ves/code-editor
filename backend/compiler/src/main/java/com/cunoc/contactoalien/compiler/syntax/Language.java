package com.cunoc.contactoalien.compiler.syntax;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

/** Source languages the compiler understands, each identified by its file extension. */
public enum Language {
    Y("y", "Y"),
    ZETARIANO("z", "Zetariano"),
    PIG("pig", "Pig Latin");

    private final String extension;
    private final String displayName;

    Language(String extension, String displayName) {
        this.extension = extension;
        this.displayName = displayName;
    }

    /** File extension without the dot, e.g. "pig". */
    public String extension() {
        return extension;
    }

    /** User-facing name, e.g. "Pig Latin". */
    public String displayName() {
        return displayName;
    }

    /** Detects the language from a file name's extension (case-insensitive). */
    public static Optional<Language> fromFileName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return Optional.empty();
        }
        String ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        for (Language language : values()) {
            if (language.extension.equals(ext)) {
                return Optional.of(language);
            }
        }
        return Optional.empty();
    }

    /** Detects the language from a path's file name. */
    public static Optional<Language> fromPath(Path path) {
        Path name = path.getFileName();
        return name == null ? Optional.empty() : fromFileName(name.toString());
    }
}
