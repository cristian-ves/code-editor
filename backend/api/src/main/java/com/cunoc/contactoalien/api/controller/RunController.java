package com.cunoc.contactoalien.api.controller;

import com.cunoc.contactoalien.api.dto.RunRequest;
import com.cunoc.contactoalien.api.dto.RunResponse;
import com.cunoc.contactoalien.api.service.RunService;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class RunController {

    private final RunService service;

    public RunController(RunService service) {
        this.service = service;
    }

    /** Compiles {@code entry} to C or to RISC-V and runs it; a program that fails still answers 200 with its status. */
    @PostMapping("/run")
    public RunResponse run(@RequestBody RunRequest request) {
        return service.run(request);
    }
}
