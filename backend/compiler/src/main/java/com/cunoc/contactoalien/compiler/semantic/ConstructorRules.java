package com.cunoc.contactoalien.compiler.semantic;

import com.cunoc.contactoalien.compiler.ast.Node.Call;
import com.cunoc.contactoalien.compiler.ast.Node.ExprStmt;
import com.cunoc.contactoalien.compiler.ast.Node.FuncDecl;
import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Method;

/** The constructor of the superclass always runs first: with {@code super(...)} or, without it, an implicit one. */
public final class ConstructorRules {

    private ConstructorRules() {
    }

    /** The {@code super(...)} or {@code this(...)} that starts a constructor, or null. */
    public static Call explicitCall(FuncDecl constructor) {
        boolean starts = !constructor.body().isEmpty() && constructor.body().get(0) instanceof ExprStmt s
                && s.expr() instanceof Call c && isConstructorCall(c);
        return starts ? (Call) ((ExprStmt) constructor.body().get(0)).expr() : null;
    }

    static boolean isConstructorCall(Call call) {
        return call.name().equals("super") || call.name().equals("this");
    }

    /** The constructor without parameters of {@code type}, or null when it has none or only the default one. */
    public static Method withoutParameters(ClassType type) {
        return type.constructors().stream().filter(c -> c.signature().params().isEmpty()).findFirst().orElse(null);
    }

    /** Why the implicit {@code super()} of a class cannot run, or null if it can. */
    static String checkImplicitSuper(ClassType type) {
        ClassType base = type.superclass();
        if (base == null || base.external() || base.constructors().isEmpty()) {
            return null;
        }
        Method called = withoutParameters(base);
        if (called == null) {
            return "Falta llamar a super(...): la clase " + base.name() + " no tiene un constructor sin argumentos";
        }
        return AccessRules.allows(base, called.visibility(), type) ? null
                : "Falta llamar a super(...): "
                        + AccessRules.message("el constructor sin argumentos", base, called.visibility(), type);
    }
}
