package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ClassType;
import com.cunoc.contactoalien.compiler.types.Type.StructType;
import java.util.List;

/** Position of each field of a struct and each attribute of an object inside its block of the heap. */
final class HeapLayout {

    private HeapLayout() {
    }

    /** Positions to reserve; one at least, so that every object has an address of its own. */
    static int sizeOf(Type type) {
        return Math.max(1, type instanceof ClassType c ? attributesOf(c) : ((StructType) type).fields().size());
    }

    static int offsetOf(Type type, String field) {
        if (type instanceof StructType s) {
            return List.copyOf(s.fields().keySet()).indexOf(field);
        }
        for (ClassType c = type instanceof ClassType start ? start : null; c != null; c = c.superclass()) {
            int index = List.copyOf(c.attributes().keySet()).indexOf(field);
            if (index >= 0) {
                return attributesOf(c.superclass()) + index;
            }
        }
        throw new UnsupportedCodeException("no se conoce la posición de '" + field + "' en " + type.name());
    }

    /** Own and inherited attributes; the inherited ones go first, so they keep their position in every subclass. */
    private static int attributesOf(ClassType type) {
        return type == null ? 0 : attributesOf(type.superclass()) + type.attributes().size();
    }
}
