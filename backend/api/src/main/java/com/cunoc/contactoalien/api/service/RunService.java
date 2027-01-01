package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.RunRequest;
import com.cunoc.contactoalien.api.dto.RunResponse;
import com.cunoc.contactoalien.compiler.pipeline.CompilationResult;
import com.cunoc.contactoalien.compiler.syntax.Language;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Compiles a .pig of the workspace and runs it. Only code generated here is ever executed. */
@Service
public class RunService {

    private final WorkspaceCompiler compiler;
    private final Map<RunTarget, ProgramRunner> runners = new EnumMap<>(RunTarget.class);

    RunService(WorkspaceCompiler compiler, List<ProgramRunner> runners) {
        this.compiler = compiler;
        runners.forEach(runner -> this.runners.put(runner.target(), runner));
    }

    public RunResponse run(RunRequest request) {
        RunTarget target = RunTarget.of(request == null ? null : request.target());
        WorkspaceCompiler.Compilation compilation = compiler.compile(
                request == null ? null : request.entry(), request == null ? null : request.files());
        CompilationResult result = compilation.result();
        if (result.hasErrors()) {
            return notRun("compile_error", "El programa tiene errores. Corrígelos y vuelve a ejecutar.");
        }
        String code = target.code(result);
        if (code.isEmpty()) {
            return notRun(compilation.language() == Language.PIG ? "compile_error" : "library",
                    target.message(result));
        }
        return runners.get(target).run(code, request.input() == null ? "" : request.input());
    }

    private static RunResponse notRun(String status, String message) {
        return new RunResponse(status, "", message, null);
    }
}
