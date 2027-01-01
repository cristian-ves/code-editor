package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.RunResponse;
import com.cunoc.contactoalien.api.service.ProcessExecutor.Result;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.util.FileSystemUtils;

/** Steps shared by the runners: writes the code and the input in a temporary folder, executes it and explains the end. */
abstract class FolderProgramRunner implements ProgramRunner {

    static final int MAX_OUTPUT_BYTES = 256 * 1024;
    private static final String INPUT = "entrada.txt";

    private final String codeFile;
    private final Duration limit;

    FolderProgramRunner(String codeFile, Duration limit) {
        this.codeFile = codeFile;
        this.limit = limit;
    }

    @Override
    public final RunResponse run(String code, String input) {
        try {
            Path folder = Files.createTempDirectory("contacto-alien-");
            try {
                Files.writeString(folder.resolve(codeFile), code);
                Path inputFile = Files.writeString(folder.resolve(INPUT), input);
                RunResponse failure = prepare(folder, inputFile);
                return failure != null ? failure : explain(execute(folder, inputFile, limit), folder);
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

    /** What has to be done before the execution. Returns why it failed, or null if everything is ready. */
    RunResponse prepare(Path folder, Path input) throws IOException, InterruptedException {
        return null;
    }

    abstract Result execute(Path folder, Path input, Duration limit) throws IOException, InterruptedException;

    /** The answer for a program that ended with an exit code other than 0. */
    RunResponse failed(Result program, Path folder) throws IOException {
        return new RunResponse("runtime_error", program.output(),
                "El programa se detuvo por un error (código " + program.exitCode() + ").", program.exitCode());
    }

    private RunResponse explain(Result program, Path folder) throws IOException {
        return switch (program.outcome()) {
            case TIMEOUT -> new RunResponse("timeout", program.output(), "El programa tardó más de "
                    + limit.toSeconds() + " segundos y se detuvo. Revisa si tiene un ciclo infinito.", null);
            case OUTPUT_LIMIT -> new RunResponse("output_limit", program.output(), "El programa imprimió más de "
                    + MAX_OUTPUT_BYTES / 1024 + " KB y se detuvo.", null);
            case FINISHED -> program.exitCode() == 0 ? new RunResponse("ok", program.output(), "", 0)
                    : failed(program, folder);
        };
    }
}
