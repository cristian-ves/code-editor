package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.Program;
import com.cunoc.contactoalien.compiler.semantic.SemanticAnalyzer;
import com.cunoc.contactoalien.compiler.syntax.Language;

/** A .y or .z file without errors that the program imports, with its wildcard imports expanded. */
record ImportedFile(String path, Language language, Program program, SemanticAnalyzer analyzer) {
}
