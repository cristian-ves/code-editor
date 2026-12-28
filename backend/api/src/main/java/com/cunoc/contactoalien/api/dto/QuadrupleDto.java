package com.cunoc.contactoalien.api.dto;

/** A three-address instruction; {@code index} starts at 1 and unused fields are empty strings. */
public record QuadrupleDto(int index, String op, String arg1, String arg2, String result) {
}
