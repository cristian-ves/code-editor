package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.compiler.pipeline.CompilationResult;

/** The code generated for a program that can be executed. */
enum RunTarget {
    C {
        @Override
        String code(CompilationResult result) {
            return result.cCode();
        }

        @Override
        String message(CompilationResult result) {
            return result.cMessage();
        }
    },
    RISCV {
        @Override
        String code(CompilationResult result) {
            return result.riscvCode();
        }

        @Override
        String message(CompilationResult result) {
            return result.riscvMessage();
        }
    };

    /** Generated code; empty when there is none. */
    abstract String code(CompilationResult result);

    /** Why there is no code. */
    abstract String message(CompilationResult result);

    /**
     * @param name "c" or "riscv"; C when it is missing
     * @throws InvalidRequestException for any other name
     */
    static RunTarget of(String name) {
        if (name == null || name.isBlank() || name.equalsIgnoreCase("c")) {
            return C;
        }
        if (name.equalsIgnoreCase("riscv")) {
            return RISCV;
        }
        throw new InvalidRequestException("El destino '" + name + "' no existe. Use 'c' o 'riscv'.");
    }
}
