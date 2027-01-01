package com.cunoc.contactoalien.api.service;

import com.cunoc.contactoalien.api.dto.RunResponse;

/** Executes the code generated for one target. */
interface ProgramRunner {

    RunTarget target();

    /** @param input what the program reads from its standard input */
    RunResponse run(String code, String input);
}
