package com.cunoc.contactoalien.api.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

/** Runs one command, without a shell, with a limit of time and of output. The process never outlives the call. */
@Component
class ProcessExecutor {

    enum Outcome { FINISHED, TIMEOUT, OUTPUT_LIMIT }

    /** {@code exitCode} only counts when it finished. */
    record Result(Outcome outcome, String output, int exitCode) {
    }

    /**
     * The output joins the standard output and the errors.
     *
     * @throws IOException if the command cannot be started
     */
    Result execute(List<String> command, Path directory, Path input, Duration limit, int maxBytes)
            throws IOException, InterruptedException {
        return execute(builder(command, directory, input).redirectErrorStream(true), limit, maxBytes);
    }

    /** Same, but the standard error goes to the file {@code errors}. */
    Result execute(List<String> command, Path directory, Path input, Path errors, Duration limit, int maxBytes)
            throws IOException, InterruptedException {
        return execute(builder(command, directory, input).redirectError(errors.toFile()), limit, maxBytes);
    }

    private static ProcessBuilder builder(List<String> command, Path directory, Path input) {
        return new ProcessBuilder(command).directory(directory.toFile()).redirectInput(input.toFile());
    }

    private static Result execute(ProcessBuilder builder, Duration limit, int maxBytes)
            throws IOException, InterruptedException {
        Process process = builder.start();
        try {
            OutputReader reader = new OutputReader(process, maxBytes);
            reader.start();
            boolean finished = process.waitFor(limit.toMillis(), TimeUnit.MILLISECONDS);
            // Stopping a process also closes its output, so one that ended is read until the end first.
            if (!finished) {
                process.destroyForcibly().waitFor();
            }
            reader.join();
            Outcome outcome = reader.exceeded ? Outcome.OUTPUT_LIMIT : finished ? Outcome.FINISHED : Outcome.TIMEOUT;
            return new Result(outcome, reader.content.toString(StandardCharsets.UTF_8), process.exitValue());
        } finally {
            process.destroyForcibly();
        }
    }

    /** Reads while the process runs, so that a full pipe does not block it, and stops it when it prints too much. */
    private static final class OutputReader extends Thread {
        private final Process process;
        private final int maxBytes;
        private final ByteArrayOutputStream content = new ByteArrayOutputStream();
        private volatile boolean exceeded;

        OutputReader(Process process, int maxBytes) {
            this.process = process;
            this.maxBytes = maxBytes;
            setDaemon(true);
        }

        @Override
        public void run() {
            byte[] buffer = new byte[8192];
            try (InputStream in = process.getInputStream()) {
                int count;
                while ((count = in.read(buffer)) >= 0) {
                    int room = maxBytes - content.size();
                    content.write(buffer, 0, Math.min(count, room));
                    if (count > room) {
                        exceeded = true;
                        process.destroyForcibly();
                        return;
                    }
                }
            } catch (IOException e) {
                // The pipe closes when the process is stopped; what was read until then is kept.
            }
        }
    }
}
