package com.cunoc.contactoalien.api.controller;

import com.cunoc.contactoalien.api.dto.ApiErrorResponse;
import com.cunoc.contactoalien.api.service.InvalidRequestException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns invalid requests into {@code 400 {"message": "..."}}. */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(InvalidRequestException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse invalidRequest(InvalidRequestException e) {
        return new ApiErrorResponse(e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse unreadableBody(HttpMessageNotReadableException e) {
        return new ApiErrorResponse("El cuerpo de la petición no es un JSON válido.");
    }
}
