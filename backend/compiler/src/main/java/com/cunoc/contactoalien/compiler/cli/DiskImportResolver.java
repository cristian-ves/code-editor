package com.cunoc.contactoalien.compiler.cli;

import com.cunoc.contactoalien.compiler.pipeline.ImportResolver;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Reads imported files from the root folder of the project. */
final class DiskImportResolver implements ImportResolver {

    private final Path root;

    DiskImportResolver(Path root) {
        this.root = root;
    }

    @Override
    public Optional<String> resolve(String path) throws IOException {
        Path file = root.resolve(path);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
    }

    @Override
    public List<String> list(String folder) throws IOException {
        if (!Files.isDirectory(root.resolve(folder))) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(root.resolve(folder))) {
            return files.filter(Files::isRegularFile).map(file -> file.getFileName().toString()).toList();
        }
    }
}
