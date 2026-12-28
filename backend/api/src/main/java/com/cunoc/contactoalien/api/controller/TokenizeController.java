package com.cunoc.contactoalien.api.controller;

import com.cunoc.contactoalien.api.dto.TokenizeRequest;
import com.cunoc.contactoalien.api.dto.TokenizeResponse;
import com.cunoc.contactoalien.api.service.TokenizeService;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class TokenizeController {

    private final TokenizeService service;

    public TokenizeController(TokenizeService service) {
        this.service = service;
    }

    /** Colors {@code content}; code with errors is colored as far as the lexer can read it. */
    @PostMapping("/tokenize")
    public TokenizeResponse tokenize(@RequestBody TokenizeRequest request) {
        return service.tokenize(request);
    }
}
