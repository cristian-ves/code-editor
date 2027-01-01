package com.cunoc.contactoalien.compiler.types;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A type shared by the three languages: primitive, array, struct (Y), class (Zetariano), the type of {@code null},
 * or the error type (which silences follow-up errors).
 */
public sealed interface Type permits Type.Primitive, Type.ArrayType, Type.StructType, Type.ErrorType, ClassType {

    Primitive ENTERO = new Primitive("entero");
    Primitive FLOTANTE = new Primitive("flotante");
    Primitive CADENA = new Primitive("cadena");
    Primitive CARACTER = new Primitive("caracter");
    Primitive BOOL = new Primitive("bool");
    Primitive VACIO = new Primitive("vacio");
    /** Type of the {@code null} literal. */
    Primitive NULO = new Primitive("nulo");
    ErrorType ERROR = new ErrorType();

    /** User-facing name, e.g. "entero", "entero[][]", "Persona". */
    String name();

    default boolean isError() {
        return this instanceof ErrorType;
    }

    default boolean isNumeric() {
        return this == ENTERO || this == FLOTANTE;
    }

    /** Types that can hold {@code null}. */
    default boolean isReference() {
        return this instanceof StructType || this instanceof ClassType || this instanceof ArrayType
                || this == CADENA;
    }

    record Primitive(String name) implements Type {
        @Override
        public String toString() {
            return name;
        }
    }

    /**
     * Array of {@code base} with {@code dimensions} dimensions. {@code sizes} has the size of each dimension, or
     * {@link #UNKNOWN_SIZE}; it only serves to check constant indexes and is not part of the type's identity.
     */
    record ArrayType(Type base, int dimensions, List<Integer> sizes) implements Type {
        public static final int UNKNOWN_SIZE = -1;

        public ArrayType {
            sizes = List.copyOf(sizes);
        }

        /** An array whose sizes are unknown. */
        public ArrayType(Type base, int dimensions) {
            this(base, dimensions, Collections.nCopies(dimensions, UNKNOWN_SIZE));
        }

        /** The same type with the given sizes for its first dimensions; the others are unknown. */
        public ArrayType withSizes(List<Integer> known) {
            List<Integer> all = new ArrayList<>(Collections.nCopies(dimensions, UNKNOWN_SIZE));
            for (int i = 0; i < Math.min(dimensions, known.size()); i++) {
                all.set(i, known.get(i));
            }
            return new ArrayType(base, dimensions, all);
        }

        public String name() {
            return base.name() + "[]".repeat(dimensions);
        }

        /** Type after one index: one dimension less, or the base type. */
        public Type element() {
            return dimensions == 1 ? base : new ArrayType(base, dimensions - 1, sizes.subList(1, dimensions));
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof ArrayType other && other.base.equals(base) && other.dimensions == dimensions;
        }

        @Override
        public int hashCode() {
            return 31 * base.hashCode() + dimensions;
        }

        @Override
        public String toString() {
            return name();
        }
    }

    /**
     * A declared struct. Identity is its name; fields are filled in after the struct is registered so that structs
     * can refer to each other.
     */
    final class StructType implements Type {
        private final String name;
        private final Map<String, Type> fields = new LinkedHashMap<>();

        public StructType(String name) {
            this.name = name;
        }

        public String name() {
            return name;
        }

        /** Fields in declaration order. */
        public Map<String, Type> fields() {
            return fields;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof StructType other && other.name.equals(name);
        }

        @Override
        public int hashCode() {
            return name.hashCode();
        }

        @Override
        public String toString() {
            return name;
        }
    }

    record ErrorType() implements Type {
        public String name() {
            return "error";
        }

        @Override
        public String toString() {
            return name();
        }
    }
}
