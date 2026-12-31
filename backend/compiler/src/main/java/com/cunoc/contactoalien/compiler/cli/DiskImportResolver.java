package com.cunoc.contactoalien.compiler.cli;

import com.cunoc.contactoalien.compiler.pipeline.ImportResolver;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Reads imported files from the directory of the compiled file. */
final class DiskImportResolver implements ImportResolver {

    private final Path baseDir;

    DiskImportResolver(Path baseDir) {
        this.baseDir = baseDir;
    }

    @Override
    public Optional<String> resolve(String relativePath) throws IOException {
        if (baseDir == null) {
            return Optional.empty();
        }
        Path file = baseDir.resolve(relativePath);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
    }

    @Override
    public List<String> list(String folder) throws IOException {
        if (baseDir == null || !Files.isDirectory(baseDir.resolve(folder))) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(baseDir.resolve(folder))) {
            return files.filter(Files::isRegularFile).map(file -> file.getFileName().toString()).toList();
        }
    }
}
