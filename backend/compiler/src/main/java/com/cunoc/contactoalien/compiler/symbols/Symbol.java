package com.cunoc.contactoalien.compiler.symbols;

import com.cunoc.contactoalien.compiler.types.Type;

/**
 * A declared name.
 *
 * @param name for methods and constructors, their signature, e.g. "A(String)", so overloads do not collide
 * @param type for a function, method or constructor, its return type
 * @param scope name of the scope it was declared in
 */
public record Symbol(String name, Category category, Type type, String scope, int line, int column) {

    public enum Category {
        VARIABLE("variable"),
        PARAMETRO("parámetro"),
        FUNCION("función"),
        ESTRUCTURA("estructura"),
        CAMPO("campo"),
        CLASE("clase"),
        ATRIBUTO("atributo"),
        CONSTRUCTOR("constructor"),
        METODO("método");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }
}
