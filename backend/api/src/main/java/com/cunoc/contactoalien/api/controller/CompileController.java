package com.cunoc.contactoalien.api.controller;

import com.cunoc.contactoalien.api.dto.CompileRequest;
import com.cunoc.contactoalien.api.dto.CompileResponse;
import com.cunoc.contactoalien.api.dto.DiagnosticsResponse;
import com.cunoc.contactoalien.api.service.CompileService;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class CompileController {

    private final CompileService service;

    public CompileController(CompileService service) {
        this.service = service;
    }

    /** Compiles {@code entry}; compiler errors still answer 200 with {@code success: false}. */
    @PostMapping("/compile")
    public CompileResponse compile(@RequestBody CompileRequest request) {
        return service.compile(request);
    }

    /** Same request as {@code /compile}; answers only the errors, without the tree or the tables. */
    @PostMapping("/diagnostics")
    public DiagnosticsResponse diagnostics(@RequestBody CompileRequest request) {
        return service.diagnostics(request);
    }
}
