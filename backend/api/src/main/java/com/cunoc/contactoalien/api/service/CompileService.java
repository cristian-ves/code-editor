package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.CompileRequest;
import com.cunoc.contactoalien.api.dto.CompileResponse;
import com.cunoc.contactoalien.api.dto.DiagnosticsResponse;
import com.cunoc.contactoalien.api.dto.SourceFileDto;
import com.cunoc.contactoalien.api.mapper.CompileResponseMapper;
import com.cunoc.contactoalien.compiler.pipeline.CompilationResult;
import com.cunoc.contactoalien.compiler.pipeline.Compiler;
import com.cunoc.contactoalien.compiler.syntax.Language;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Compiles one file of a workspace held in memory. Nothing is written to disk. */
@Service
public class CompileService {

    private final CompileResponseMapper mapper;

    public CompileService(CompileResponseMapper mapper) {
        this.mapper = mapper;
    }

    /** Full result: errors, AST (as a tree and as DOT), the symbol and type tables, the quadruples and their code. */
    public CompileResponse compile(CompileRequest request) {
        Compilation compilation = run(request);
        return mapper.toResponse(compilation.language(), compilation.result());
    }

    /** Only the errors, for the editor to mark while the user types. */
    public DiagnosticsResponse diagnostics(CompileRequest request) {
        return mapper.toDiagnostics(run(request).result());
    }

    private record Compilation(Language language, CompilationResult result) {
    }

    private Compilation run(CompileRequest request) {
        if (request == null || request.entry() == null || request.entry().isBlank() || request.files() == null) {
            throw new InvalidRequestException("La petición debe incluir 'entry' y 'files'.");
        }
        Map<String, String> files = new HashMap<>();
        for (SourceFileDto file : request.files()) {
            if (file == null || file.path() == null || file.path().isBlank() || file.content() == null) {
                throw new InvalidRequestException("Cada archivo de 'files' debe tener 'path' y 'content'.");
            }
            files.put(normalize(file.path()), file.content());
        }
        String entry = normalize(request.entry());
        String source = files.get(entry);
        if (source == null) {
            throw new InvalidRequestException("El archivo '" + request.entry() + "' no está en 'files'.");
        }
        Language language = Language.fromFileName(entry).orElseThrow(() -> new InvalidRequestException(
                "Extensión no reconocida: '" + request.entry() + "'. Use .y, .z o .pig."));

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
