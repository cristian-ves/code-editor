package com.cunoc.contactoalien.compiler.symbols;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** A scope linked to its parent; names are unique within one scope. */
public class Scope {

    private final String name;
    private final Scope parent;
    private final Map<String, Symbol> symbols = new LinkedHashMap<>();

    public Scope(String name, Scope parent) {
        this.name = name;
        this.parent = parent;
    }

    public String name() {
        return name;
    }

    public Scope parent() {
        return parent;
    }

    /** Declares {@code symbol}; false if the name already exists in this scope. */
    public boolean declare(Symbol symbol) {
        return symbols.putIfAbsent(symbol.name(), symbol) == null;
    }

    public Optional<Symbol> lookupLocal(String name) {
        return Optional.ofNullable(symbols.get(name));
    }

    /** Looks the name up here and then in the enclosing scopes. */
    public Optional<Symbol> lookup(String name) {
        for (Scope s = this; s != null; s = s.parent) {
            Symbol found = s.symbols.get(name);
            if (found != null) {
                return Optional.of(found);
            }
        }
        return Optional.empty();
    }
}
