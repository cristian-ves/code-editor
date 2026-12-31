package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.compiler.pipeline.ImportResolver;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Resolves imports against the files sent in the request, relative to the folder of the entry file. */
final class WorkspaceImportResolver implements ImportResolver {

    private final Map<String, String> files;
    private final String baseDir;

    /**
     * @param files   content by normalized path
     * @param entry   normalized path of the compiled file
     */
    WorkspaceImportResolver(Map<String, String> files, String entry) {
        this.files = files;
        int slash = entry.lastIndexOf('/');
        this.baseDir = slash < 0 ? "" : entry.substring(0, slash + 1);
    }

    @Override
    public Optional<String> resolve(String relativePath) {
        return Optional.ofNullable(files.get(pathOf(relativePath)));
    }

    @Override
    public List<String> list(String folder) {
        String prefix = pathOf(folder) + "/";
        return files.keySet().stream()
                .filter(path -> path.startsWith(prefix) && path.indexOf('/', prefix.length()) < 0)
                .map(path -> path.substring(prefix.length()))
                .toList();
    }

    /** Path from the root of the workspace, as the client knows the file. */
    @Override
    public String pathOf(String relativePath) {
        return baseDir + relativePath;
    }
}
