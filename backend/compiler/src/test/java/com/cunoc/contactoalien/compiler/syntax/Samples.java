package com.cunoc.contactoalien.compiler.syntax;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Access to the sample files under src/test/resources/samples. */
public final class Samples {

    private Samples() {
    }

    /** Directory samples/{@code relative} on disk. */
    public static Path dir(String relative) {
        URL url = Samples.class.getResource("/samples/" + relative);
        if (url == null) {
            throw new IllegalArgumentException("No such sample directory: " + relative);
        }
        try {
            return Path.of(url.toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Sample file samples/{@code relative} on disk. */
    public static Path file(String relative) {
        return dir(relative);
    }

    /** Files directly inside samples/{@code relative} (not in subdirectories), sorted by name. */
    public static List<Path> filesIn(String relative) {
        try (Stream<Path> files = Files.list(dir(relative))) {
            return files.filter(Files::isRegularFile).sorted().collect(Collectors.toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
