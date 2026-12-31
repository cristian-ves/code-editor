package com.cunoc.contactoalien.compiler.ir;

import com.cunoc.contactoalien.compiler.types.Type;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Stack frame of a function: position 0 keeps the returned value and each parameter and variable has the next one, in
 * order of declaration. Temporaries have a type but no position.
 */
public final class FrameLayout {

    private final Map<String, Type> types = new LinkedHashMap<>();
    private final Map<String, Integer> offsets = new LinkedHashMap<>();

    void addVariable(String name, Type type) {
        offsets.put(name, offsets.size() + 1);
        types.put(name, type);
    }

    void addTemporary(String name, Type type) {
        types.put(name, type);
    }

    public boolean isTemporary(String name) {
        return types.containsKey(name) && !offsets.containsKey(name);
    }

    /** Position of a parameter or variable inside the frame; empty for a temporary or a literal. */
    public OptionalInt offsetOf(String name) {
        Integer offset = offsets.get(name);
        return offset == null ? OptionalInt.empty() : OptionalInt.of(offset);
    }

    /** Type of a variable, a temporary or a literal, as written in a quadruple. */
    public Type typeOf(String address) {
        Type type = types.get(address);
        return type != null ? type : Literals.typeOf(address);
    }

    /** Positions used by the returned value, the parameters and the variables. */
    public int size() {
        return offsets.size() + 1;
    }
}
