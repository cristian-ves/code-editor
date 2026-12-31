package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.CompileRequest;
import com.cunoc.contactoalien.api.dto.CompileResponse;
import com.cunoc.contactoalien.api.dto.DiagnosticsResponse;
import com.cunoc.contactoalien.api.mapper.CompileResponseMapper;
import com.cunoc.contactoalien.api.service.WorkspaceCompiler.Compilation;
import org.springframework.stereotype.Service;

/** Compiles one file of a workspace held in memory. Nothing is written to disk. */
@Service
public class CompileService {

    private final CompileResponseMapper mapper;
    private final WorkspaceCompiler compiler;

    public CompileService(CompileResponseMapper mapper, WorkspaceCompiler compiler) {
        this.mapper = mapper;
        this.compiler = compiler;
    }

    /** Full result: errors, AST (as a tree and as DOT), the symbol and type tables, the quadruples and the C code. */
    public CompileResponse compile(CompileRequest request) {
        Compilation compilation = run(request);
        return mapper.toResponse(compilation.language(), compilation.result());
    }

    /** Only the errors, for the editor to mark while the user types. */
    public DiagnosticsResponse diagnostics(CompileRequest request) {
        return mapper.toDiagnostics(run(request).result());
    }

    private Compilation run(CompileRequest request) {
        return compiler.compile(request == null ? null : request.entry(), request == null ? null : request.files());
    }
}
