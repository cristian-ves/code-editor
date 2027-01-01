package com.cunoc.contactoalien.compiler.semantic;

import com.cunoc.contactoalien.compiler.types.ClassType;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Finds classes that inherit from themselves. Every other walk over superclasses relies on there being none. */
final class ClassHierarchy {

    private ClassHierarchy() {
    }

    /** The cycle that starts and ends in {@code type}, e.g. "A → B → A", or null if there is none. */
    static String cycleOf(ClassType type) {
        List<ClassType> visited = new ArrayList<>();
        for (ClassType c = type; c != null; c = c.superclass()) {
            if (!visited.isEmpty() && c.equals(type)) {
                return visited.stream().map(ClassType::name).collect(Collectors.joining(" → ")) + " → " + type.name();
            }
            if (visited.contains(c)) {
                // It inherits from a cycle, but it is not part of it.
                return null;
            }
            visited.add(c);
        }
        return null;
    }
}
