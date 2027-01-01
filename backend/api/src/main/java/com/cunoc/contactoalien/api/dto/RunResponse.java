package com.cunoc.contactoalien.api.dto;

/**
 * Result of {@code POST /api/run}.
 *
 * @param status   "ok", "library", "compile_error", "gcc_error", "rars_error", "runtime_error", "timeout" or
 *                 "output_limit"
 * @param output   what the program printed, even if it was stopped
 * @param message  explanation for the user; empty when the status is "ok"
 * @param exitCode exit code of the program, or null if it did not finish
 */
public record RunResponse(String status, String output, String message, Integer exitCode) {
}
