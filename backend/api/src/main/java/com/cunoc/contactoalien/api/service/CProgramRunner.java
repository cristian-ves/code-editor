package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.RunResponse;
import com.cunoc.contactoalien.api.service.ProcessExecutor.Result;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;

/** Compiles generated C with gcc in a temporary folder and runs the program. */
@Component
class CProgramRunner {

    private static final Duration GCC_LIMIT = Duration.ofSeconds(10);
    private static final Duration RUN_LIMIT = Duration.ofSeconds(5);
    private static final int MAX_OUTPUT_BYTES = 256 * 1024;

    private final ProcessExecutor executor;

    CProgramRunner(ProcessExecutor executor) {
        this.executor = executor;
    }

    /** @param input what the program reads from its standard input */
    RunResponse run(String code, String input) {
        try {
            Path folder = Files.createTempDirectory("contacto-alien-");
            try {
                Files.writeString(folder.resolve("programa.c"), code);
                Path inputFile = Files.writeString(folder.resolve("entrada.txt"), input);
                RunResponse gccError = compile(folder, inputFile);
                return gccError != null ? gccError : execute(folder, inputFile);
            } finally {
                FileSystemUtils.deleteRecursively(folder);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** The response that explains why gcc failed, or null if it compiled the program. */
    private RunResponse compile(Path folder, Path input) throws InterruptedException {
        Result gcc;
        try {
            gcc = executor.execute(List.of("gcc", "-O1", "-o", "programa", "programa.c"), folder, input, GCC_LIMIT,
                    MAX_OUTPUT_BYTES);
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

    private static RunResponse gccError(String message) {
        return new RunResponse("gcc_error", "", message, null);
    }

    private RunResponse execute(Path folder, Path input) throws IOException, InterruptedException {
        Result program = executor.execute(List.of(folder.resolve("programa").toString()), folder, input, RUN_LIMIT,
                MAX_OUTPUT_BYTES);
        return switch (program.outcome()) {
            case TIMEOUT -> new RunResponse("timeout", program.output(), "El programa tardó más de "
                    + RUN_LIMIT.toSeconds() + " segundos y se detuvo. Revisa si tiene un ciclo infinito.", null);
            case OUTPUT_LIMIT -> new RunResponse("output_limit", program.output(), "El programa imprimió más de "
                    + MAX_OUTPUT_BYTES / 1024 + " KB y se detuvo.", null);
            case FINISHED -> program.exitCode() == 0 ? new RunResponse("ok", program.output(), "", 0)
                    : new RunResponse("runtime_error", program.output(),
                            "El programa se detuvo por un error (código " + program.exitCode() + ").",
                            program.exitCode());
        };
    }
}
