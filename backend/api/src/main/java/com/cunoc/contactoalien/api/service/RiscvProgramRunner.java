package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.RunResponse;
import com.cunoc.contactoalien.api.service.ProcessExecutor.Result;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;

/** Assembles and runs the generated RISC-V code with the RARS simulator. */
@Component
class RiscvProgramRunner extends FolderProgramRunner {

    /** Larger than the one of C: a simulator is slower than the processor. */
    private static final Duration RUN_LIMIT = Duration.ofSeconds(10);
    private static final String CODE = "programa.s";
    private static final String ERRORS = "errores.txt";
    private static final int ASSEMBLY_ERROR = 2;
    private static final int SIMULATION_ERROR = 3;

    private final ProcessExecutor executor;
    private final RarsJar rars;

    RiscvProgramRunner(ProcessExecutor executor, RarsJar rars) {
        super(CODE, RUN_LIMIT);
        this.executor = executor;
        this.rars = rars;
    }

    @Override
    public RunTarget target() {
        return RunTarget.RISCV;
    }

    /**
     * nc: no copyright notice; me: messages of RARS to the standard error; sm: start at main; ae and se: exit codes
     * for errors while assembling and while running.
     */
    @Override
    Result execute(Path folder, Path input, Duration limit) throws IOException, InterruptedException {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        List<String> command = List.of(java, "-Xmx256m", "-jar", rars.path().toString(), "nc", "me", "sm",
                "ae" + ASSEMBLY_ERROR, "se" + SIMULATION_ERROR, CODE);
        return executor.execute(command, folder, input, folder.resolve(ERRORS), limit, MAX_OUTPUT_BYTES);
    }

    @Override
    RunResponse failed(Result program, Path folder) throws IOException {
        if (program.exitCode() != ASSEMBLY_ERROR && program.exitCode() != SIMULATION_ERROR) {
            return super.failed(program, folder);
        }
        String step = program.exitCode() == ASSEMBLY_ERROR ? "ensamblar" : "ejecutar";
        return new RunResponse("rars_error", program.output(), "RARS no pudo " + step + " el código RISC-V:\n"
                + Files.readString(folder.resolve(ERRORS)).strip(), program.exitCode());
    }
}
