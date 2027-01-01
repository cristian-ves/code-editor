package com.cunoc.contactoalien.compiler.semantic;

import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Method;
import com.cunoc.contactoalien.compiler.types.Overriding;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.TypeTable;
import com.cunoc.contactoalien.compiler.types.Visibility;
import java.util.ArrayList;
import java.util.List;

/** {@code @Override} is required to replace an inherited method, and it is only valid when there is one to replace. */
final class OverrideRules {

    private OverrideRules() {
    }

    /** What is wrong with a method, given whether it has {@code @Override}. */
    static List<String> check(Method method, boolean annotated) {
        Method replaced = Overriding.overriddenBy(method);
        if (replaced == null) {
            boolean unknown = method.owner().hasUnknownMembers();
            return annotated && !unknown ? List.of(nothingToReplace(method)) : List.of();
        }
        List<String> problems = new ArrayList<>();
        String inherited = "'" + method.describe() + "' de la clase " + replaced.owner().name();
        if (!annotated) {
            problems.add("Falta @Override: el método sobrescribe a " + inherited);
        }
        Type expected = replaced.signature().returns();
        Type actual = method.signature().returns();
        if (!canReturn(expected, actual)) {
            problems.add("El método sobrescribe a " + inherited + ", que retorna "
                    + TypeTable.zetarianoName(expected) + ", pero retorna " + TypeTable.zetarianoName(actual));
        }
        if (method.visibility().isLessThan(replaced.visibility())) {
            problems.add("El método no puede reducir la visibilidad de " + inherited + ", que es "
                    + (replaced.visibility() == Visibility.PACKAGE ? "de acceso por defecto"
                            : replaced.visibility().word()));
        }
        return problems;
    }

    private static String nothingToReplace(Method method) {
        Method hidden = Overriding.inheritedLike(method);
        if (hidden != null) {
            return "@Override no es válido: '" + method.describe() + "' de la clase " + hidden.owner().name()
                    + " no es visible aquí y no se puede sobrescribir";
        }
        return "@Override no es válido: no hay un método heredado '" + method.describe() + "'";
    }

    /** The same type or, for a class, one of its subclasses. */
    private static boolean canReturn(Type expected, Type actual) {
        return expected.isError() || actual.isError() || expected.equals(actual)
                || (expected instanceof ClassType base && actual instanceof ClassType sub && sub.isSubclassOf(base));
    }
}
