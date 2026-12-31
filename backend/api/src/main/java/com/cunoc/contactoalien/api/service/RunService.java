package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.RunRequest;
import com.cunoc.contactoalien.api.dto.RunResponse;
import com.cunoc.contactoalien.compiler.pipeline.CompilationResult;
import com.cunoc.contactoalien.compiler.syntax.Language;
import org.springframework.stereotype.Service;

/** Compiles a .pig of the workspace and runs it. Only C code generated here is ever executed. */
@Service
public class RunService {

    private final WorkspaceCompiler compiler;
    private final CProgramRunner runner;

    public RunService(WorkspaceCompiler compiler, CProgramRunner runner) {
        this.compiler = compiler;
        this.runner = runner;
    }

    public RunResponse run(RunRequest request) {
        WorkspaceCompiler.Compilation compilation = compiler.compile(
                request == null ? null : request.entry(), request == null ? null : request.files());
        CompilationResult result = compilation.result();
        if (result.hasErrors()) {
            return notRun("compile_error", "El programa tiene errores. Corrígelos y vuelve a ejecutar.");
        }
        if (result.cCode().isEmpty()) {
            return notRun(compilation.language() == Language.PIG ? "compile_error" : "library", result.cMessage());
        }
        return runner.run(result.cCode(), request.input() == null ? "" : request.input());
    }

    private static RunResponse notRun(String status, String message) {
        return new RunResponse(status, "", message, null);
    }
}
