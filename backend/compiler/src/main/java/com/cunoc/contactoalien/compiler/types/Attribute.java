package com.cunoc.contactoalien.compiler.types;

/** An attribute of a class, with the class that declares it. */
public record Attribute(ClassType owner, String name, Type type, Visibility visibility) {
}
