package com.cunoc.contactoalien.compiler.types;

import java.util.List;

/** Parameter types and return type of a function, method or constructor (a constructor returns {@link Type#VACIO}). */
public record Signature(List<Type> params, Type returns) {

    public Signature {
        params = List.copyOf(params);
    }

    /** Type names in parentheses, e.g. "(entero, cadena)" or "()". */
    public static String describe(List<Type> types) {
        return "(" + String.join(", ", types.stream().map(Type::name).toList()) + ")";
    }
}
