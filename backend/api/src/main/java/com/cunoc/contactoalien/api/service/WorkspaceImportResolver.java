package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.compiler.pipeline.ImportResolver;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Finds the files of a request by their path from the root of the workspace, which is the root of the project. */
final class WorkspaceImportResolver implements ImportResolver {

    private final Map<String, String> files;

    /** @param files content by normalized path */
    WorkspaceImportResolver(Map<String, String> files) {
        this.files = files;
    }

    @Override
    public Optional<String> resolve(String path) {
        return Optional.ofNullable(files.get(path));
    }

    @Override
    public List<String> list(String folder) {
        String prefix = folder.isEmpty() ? "" : folder + "/";
        return files.keySet().stream()
                .filter(path -> path.startsWith(prefix) && path.indexOf('/', prefix.length()) < 0)
                .map(path -> path.substring(prefix.length()))
                .toList();
    }
}
