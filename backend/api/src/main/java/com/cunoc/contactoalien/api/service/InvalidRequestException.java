package com.cunoc.contactoalien.api.service;

/** The request cannot be compiled as sent; the message is user-facing. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
