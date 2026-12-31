package com.cunoc.contactoalien.compiler.ir;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Names of the variables of one function. Two variables with the same name in different blocks get different names:
 * the first keeps its own and the next ones are {@code x$2}, {@code x$3}...
 */
final class VariableScopes {

    private final Deque<Map<String, String>> scopes = new ArrayDeque<>();
    private final Map<String, Integer> uses = new HashMap<>();

    VariableScopes() {
        enter();
    }

    void enter() {
        scopes.push(new HashMap<>());
    }

    void exit() {
        scopes.pop();
    }

    String declare(String name) {
        int use = uses.merge(name, 1, Integer::sum);
        String unique = use == 1 ? name : name + "$" + use;
        scopes.peek().put(name, unique);
        return unique;
    }

    /** Name given to the innermost visible variable called {@code name}, or the same name if there is none. */
    String resolve(String name) {
        for (Map<String, String> scope : scopes) {
            String unique = scope.get(name);
            if (unique != null) {
                return unique;
            }
        }
        return name;
    }
}
