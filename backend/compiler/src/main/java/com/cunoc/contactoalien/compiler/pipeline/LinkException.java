package com.cunoc.contactoalien.compiler.pipeline;

/** The imported files cannot be joined in one program; the message is shown to the user. */
final class LinkException extends Exception {

    LinkException(String message) {
        super(message);
    }
}
