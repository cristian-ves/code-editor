package com.cunoc.contactoalien.compiler.layout;

import com.cunoc.contactoalien.compiler.types.Attribute;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Type.StructType;
import java.util.List;

/**
 * Position of each field of a struct and each attribute of an object inside its block of the heap. The first position
 * of an object is for the method table of its class.
 */
public final class HeapLayout {

    /** Position of the method table in an object. */
    public static final int METHOD_TABLE = 0;
    private static final int HEADER = 1;

    private HeapLayout() {
    }

    /** Positions to reserve; one at least, so that every object has an address of its own. */
    public static int sizeOf(Type type) {
        return Math.max(1, type instanceof ClassType c ? HEADER + attributesOf(c) : ((StructType) type).fields().size());
    }

    public static int offsetOf(Type type, String field) {
        if (type instanceof StructType s) {
            return List.copyOf(s.fields().keySet()).indexOf(field);
        }
        for (ClassType c = type instanceof ClassType start ? start : null; c != null; c = c.superclass()) {
            int index = c.attributes().stream().map(Attribute::name).toList().indexOf(field);
            if (index >= 0) {
                return HEADER + attributesOf(c.superclass()) + index;
            }
        }
        throw new UnsupportedCodeException("no se conoce la posición de '" + field + "' en " + type.name());
    }

    /** Declared type of a field or attribute. */
    public static Type typeOf(Type type, String field) {
        return type instanceof StructType s ? s.fields().get(field) : ((ClassType) type).findAttribute(field).type();
    }

    /** Own and inherited attributes; the inherited ones go first, so they keep their position in every subclass. */
    private static int attributesOf(ClassType type) {
        return type == null ? 0 : attributesOf(type.superclass()) + type.attributes().size();
    }
}
