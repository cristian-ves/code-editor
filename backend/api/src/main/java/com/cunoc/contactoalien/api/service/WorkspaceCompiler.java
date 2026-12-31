package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.SourceFileDto;
import com.cunoc.contactoalien.compiler.pipeline.CompilationResult;
import com.cunoc.contactoalien.compiler.pipeline.Compiler;
import com.cunoc.contactoalien.compiler.syntax.Language;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Checks the files of a request and compiles one of them. */
@Component
class WorkspaceCompiler {

    record Compilation(Language language, CompilationResult result) {
    }

    /** @throws InvalidRequestException if the request is incomplete or {@code entry} cannot be compiled */
    Compilation compile(String entryPath, List<SourceFileDto> sources) {
        if (entryPath == null || entryPath.isBlank() || sources == null) {
            throw new InvalidRequestException("La petición debe incluir 'entry' y 'files'.");
        }
        Map<String, String> files = new HashMap<>();
        for (SourceFileDto file : sources) {
            if (file == null || file.path() == null || file.path().isBlank() || file.content() == null) {
                throw new InvalidRequestException("Cada archivo de 'files' debe tener 'path' y 'content'.");
            }
            files.put(normalize(file.path()), file.content());
        }
        String entry = normalize(entryPath);
        String source = files.get(entry);
        if (source == null) {
            throw new InvalidRequestException("El archivo '" + entryPath + "' no está en 'files'.");
        }
        Language language = Language.fromFileName(entry).orElseThrow(() -> new InvalidRequestException(
                "Extensión no reconocida: '" + entryPath + "'. Use .y, .z o .pig."));

        return new Compilation(language,
                Compiler.compile(source, language, new WorkspaceImportResolver(files, entry)));
    }

    /** Uses '/' between folders and drops a leading "./" or "/", so that both sides of a lookup match. */
    private static String normalize(String path) {
        String normalized = path.strip().replace('\\', '/');
        while (normalized.startsWith("./") || normalized.startsWith("/")) {
            normalized = normalized.substring(normalized.startsWith("/") ? 1 : 2);
        }
        return normalized;
    }
}
