package com.cunoc.contactoalien.compiler.semantic;

import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Visibility;

/** Encapsulation: where each member of a class can be used. Pig Latin only reaches the public ones. */
final class AccessRules {

    private AccessRules() {
    }

    /** @param from class that uses the member, or null when it is used from a .pig */
    static boolean allows(ClassType owner, Visibility visibility, ClassType from) {
        return switch (visibility) {
            case PUBLIC -> true;
            case PROTECTED -> from != null && (samePackage(owner, from) || from.isSubclassOf(owner));
            case PACKAGE -> from != null && samePackage(owner, from);
            case PRIVATE -> owner.equals(from);
        };
    }

    private static boolean samePackage(ClassType a, ClassType b) {
        return a.packageName().equals(b.packageName());
    }

    /** @param member the member with its article, e.g. "El atributo 'saldo'" */
    static String message(String member, ClassType owner, Visibility visibility, ClassType from) {
        String level = visibility == Visibility.PACKAGE ? "tiene acceso por defecto" : "es " + visibility.word();
        String scope = from == null ? "un .pig solo puede usar miembros public" : "solo se puede usar " + switch (visibility) {
            case PRIVATE -> "dentro de " + owner.name();
            case PACKAGE -> "en su paquete";
            default -> "en su paquete y en sus subclases";
        };
        return member + " de la clase " + owner.name() + " " + level + ": " + scope;
    }
}
