package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.RunResponse;
import com.cunoc.contactoalien.api.service.ProcessExecutor.Result;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;

/** Compiles the generated C with gcc and runs the program. */
@Component
class CProgramRunner extends FolderProgramRunner {

    private static final Duration GCC_LIMIT = Duration.ofSeconds(10);
    private static final Duration RUN_LIMIT = Duration.ofSeconds(5);
    /** An entero that overflows wraps around, as in RISC-V. */
    private static final List<String> GCC = List.of("gcc", "-O1", "-fwrapv", "-o", "programa", "programa.c");

    private final ProcessExecutor executor;

    CProgramRunner(ProcessExecutor executor) {
        super("programa.c", RUN_LIMIT);
        this.executor = executor;
    }

    @Override
    public RunTarget target() {
        return RunTarget.C;
    }

    @Override
    RunResponse prepare(Path folder, Path input) throws InterruptedException {
        Result gcc;
        try {
            gcc = executor.execute(GCC, folder, input, GCC_LIMIT, MAX_OUTPUT_BYTES);
        } catch (IOException e) {
            return gccError("No se pudo ejecutar gcc. Revisa que esté instalado en el servidor.");
        }
        return switch (gcc.outcome()) {
            case TIMEOUT -> gccError("gcc tardó más de " + GCC_LIMIT.toSeconds() + " segundos y se detuvo.");
            case OUTPUT_LIMIT -> gccError("gcc no pudo compilar el código C:\n" + gcc.output());
            case FINISHED -> gcc.exitCode() == 0 ? null
                    : gccError("gcc no pudo compilar el código C:\n" + gcc.output());
        };
    }

    @Override
    Result execute(Path folder, Path input, Duration limit) throws IOException, InterruptedException {
        return executor.execute(List.of(folder.resolve("programa").toString()), folder, input, limit,
                MAX_OUTPUT_BYTES);
    }

    private static RunResponse gccError(String message) {
        return new RunResponse("gcc_error", "", message, null);
    }
}
