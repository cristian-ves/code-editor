package com.cunoc.contactoalien.compiler.types;

/** Which inherited method a method replaces. Used by the semantic rules and by the method tables. */
public final class Overriding {

    private Overriding() {
    }

    /** The nearest inherited method with the same name and parameters that {@code method} can replace, or null. */
    public static Method overriddenBy(Method method) {
        Method inherited = inheritedLike(method);
        while (inherited != null && !canBeReplaced(inherited, method.owner())) {
            inherited = inheritedLike(inherited);
        }
        return inherited;
    }

    /** The nearest inherited method with the same name and parameters, even if it cannot be replaced; or null. */
    public static Method inheritedLike(Method method) {
        for (ClassType c = method.owner().superclass(); c != null; c = c.superclass()) {
            for (Method candidate : c.methods(method.name())) {
                if (candidate.sameParameters(method)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    /** A subclass cannot replace what it cannot see: a private method, or a default one of another package. */
    private static boolean canBeReplaced(Method inherited, ClassType subclass) {
        return switch (inherited.visibility()) {
            case PRIVATE -> false;
            case PACKAGE -> inherited.owner().packageName().equals(subclass.packageName());
            case PROTECTED, PUBLIC -> true;
        };
    }
}
