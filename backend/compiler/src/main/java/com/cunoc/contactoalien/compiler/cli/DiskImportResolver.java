package com.cunoc.contactoalien.compiler.cli;

import com.cunoc.contactoalien.compiler.pipeline.ImportResolver;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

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
}
