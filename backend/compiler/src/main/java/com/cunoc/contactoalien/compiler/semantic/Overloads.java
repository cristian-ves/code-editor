package com.cunoc.contactoalien.compiler.semantic;

import com.cunoc.contactoalien.compiler.ast.Node.Expr;
import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Method;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.TypeTable;
import java.util.ArrayList;
import java.util.List;

/** Chooses, among the methods or constructors with the same name, the one that best fits the arguments of a call. */
final class Overloads {

    /** Whether a value, written as {@code node}, can be stored in a {@code target}. */
    interface Acceptance {
        boolean accepts(Type target, Type value, Expr node);
    }

    private final Acceptance acceptance;

    Overloads(Acceptance acceptance) {
        this.acceptance = acceptance;
    }

    /** Methods with a name that a class declares or inherits, nearest class first, without the replaced ones. */
    static List<Method> of(ClassType type, String name) {
        List<Method> found = new ArrayList<>();
        for (ClassType c = type; c != null; c = c.superclass()) {
            for (Method method : c.methods(name)) {
                if (found.stream().noneMatch(method::sameParameters)) {
                    found.add(method);
                }
            }
        }
        return found;
    }

    /** The method that needs the fewest conversions; the first one if several are equal, and null if none fits. */
    Method choose(List<Method> candidates, List<Expr> args, List<Type> argTypes) {
        Method best = null;
        int bestCost = Integer.MAX_VALUE;
        for (Method method : candidates) {
            List<Type> params = method.signature().params();
            if (fits(params, args, argTypes)) {
                int cost = 0;
                for (int i = 0; i < params.size(); i++) {
                    cost += TypeTable.conversionCost(params.get(i), argTypes.get(i));
                }
                if (cost < bestCost) {
                    best = method;
                    bestCost = cost;
                }
            }
        }
        return best;
    }

    private boolean fits(List<Type> params, List<Expr> args, List<Type> argTypes) {
        if (params.size() != args.size()) {
            return false;
        }
        for (int i = 0; i < args.size(); i++) {
            if (!acceptance.accepts(params.get(i), argTypes.get(i), args.get(i))) {
                return false;
            }
        }
        return true;
    }
}
