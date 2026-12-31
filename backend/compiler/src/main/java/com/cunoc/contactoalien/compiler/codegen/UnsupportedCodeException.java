package com.cunoc.contactoalien.compiler.codegen;

/** The program uses something that has no translation to C; the message is shown to the user. */
public final class UnsupportedCodeException extends RuntimeException {

    public UnsupportedCodeException(String message) {
        super(message);
    }
}
