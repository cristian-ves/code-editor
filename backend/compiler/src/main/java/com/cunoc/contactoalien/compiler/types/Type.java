package com.cunoc.contactoalien.compiler.types;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A type shared by the three languages: primitive, array, struct (Y), class (Zetariano), the type of {@code null},
 * or the error type (which silences follow-up errors).
 */
public sealed interface Type {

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

    /** Array of {@code base} with {@code dimensions} dimensions (sizes are not part of the type). */
    record ArrayType(Type base, int dimensions) implements Type {
        public String name() {
            return base.name() + "[]".repeat(dimensions);
        }

        /** Type after one index: one dimension less, or the base type. */
        public Type element() {
            return dimensions == 1 ? base : new ArrayType(base, dimensions - 1);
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

    /**
     * A Zetariano class. Identity is its name. An external class (imported, not loaded) has unknown members:
     * looking them up gives {@link Type#ERROR}, so no error is reported.
     */
    final class ClassType implements Type {
        private final String name;
        private final boolean external;
        private ClassType superclass;
        private final Map<String, Type> attributes = new LinkedHashMap<>();
        /** Method name → return type (overloads share the first return type). */
        private final Map<String, Type> methods = new LinkedHashMap<>();

        public ClassType(String name, boolean external) {
            this.name = name;
            this.external = external;
        }

        public String name() {
            return name;
        }

        public boolean external() {
            return external;
        }

        public ClassType superclass() {
            return superclass;
        }

        public void setSuperclass(ClassType superclass) {
            this.superclass = superclass;
        }

        public Map<String, Type> attributes() {
            return attributes;
        }

        public Map<String, Type> methods() {
            return methods;
        }

        /** Attribute type, searching superclasses; ERROR if an external class hides it; null if missing. */
        public Type lookupAttribute(String member) {
            return lookup(member, true);
        }

        /** Method return type, searching superclasses; ERROR if an external class hides it; null if missing. */
        public Type lookupMethod(String member) {
            return lookup(member, false);
        }

        private Type lookup(String member, boolean attribute) {
            for (ClassType c = this; c != null; c = c.superclass) {
                if (c.external) {
                    return ERROR;
                }
                Type found = (attribute ? c.attributes : c.methods).get(member);
                if (found != null) {
                    return found;
                }
            }
            return null;
        }

        public boolean isSubclassOf(ClassType other) {
            for (ClassType c = this; c != null; c = c.superclass) {
                if (c.equals(other)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof ClassType other && other.name.equals(name);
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
}
