package com.cunoc.contactoalien.compiler.symbols;

import com.cunoc.contactoalien.compiler.common.TextTable;
import com.cunoc.contactoalien.compiler.types.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Scope stack (global, functions, blocks, structs) plus every declared symbol, kept for the report. */
public class SymbolTable {

    private final Scope global = new Scope("global", null);
    private final List<Symbol> all = new ArrayList<>();
    private Scope current = global;


    public Scope current() {
        return current;
    }

    /** Enters a new scope; its name is the parent's name plus {@code name}, e.g. "global/sumar/si". */
    public void enter(String name) {
        current = new Scope(current.name() + "/" + name, current);
    }

    public void exit() {
        if (current.parent() != null) {
            current = current.parent();
        }
    }

    /** Declares a symbol in the current scope; false if the name already exists there. */
    public boolean declare(String name, Symbol.Category category, Type type, int line, int column) {
        Symbol symbol = new Symbol(name, category, type, current.name(), line, column);
        if (!current.declare(symbol)) {
            return false;
        }
        all.add(symbol);
        return true;
    }

    public Optional<Symbol> lookup(String name) {
        return current.lookup(name);
    }

    public List<Symbol> symbols() {
        return List.copyOf(all);
    }

    /** The table as text: nombre, categoría, tipo, ámbito, línea, columna. */
    public String toText() {
        List<List<String>> rows = new ArrayList<>();
        for (Symbol s : all) {
            rows.add(List.of(s.name(), s.category().label(), s.type().name(), s.scope(),
                    String.valueOf(s.line()), String.valueOf(s.column())));
        }
        return TextTable.format(List.of("nombre", "categoría", "tipo", "ámbito", "línea", "columna"), rows);
    }
}
