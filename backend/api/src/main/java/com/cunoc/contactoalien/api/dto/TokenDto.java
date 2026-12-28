package com.cunoc.contactoalien.api.dto;

/**
 * A colored range of the source.
 *
 * @param line     line of the first character, from 1
 * @param column   column of the first character, from 1
 * @param length   number of characters (a block comment may span several lines)
 * @param category keyword, type, identifier, number, string, character, comment, operator, punctuation, section or
 *                 error
 */
public record TokenDto(int line, int column, int length, String category) {
}
