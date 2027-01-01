package com.cunoc.contactoalien.compiler.ir;

import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Method;
import com.cunoc.contactoalien.compiler.types.Overriding;
import com.cunoc.contactoalien.compiler.types.Visibility;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Method table of each class: the function that runs for each of its methods, declared or inherited. A subclass keeps
 * the positions of its superclass and puts its own function where it replaces a method, so the position known from the
 * declared type is valid for an object of any subclass. Private methods and constructors are not in the tables.
 */
public final class MethodTables {

    /** {@code methods} is in order of position. */
    public record Table(ClassType type, List<Method> methods) {
    }

    private final Map<ClassType, Table> tables = new LinkedHashMap<>();

    MethodTables(Collection<ClassType> classes) {
        classes.forEach(this::tableOf);
    }

    private Table tableOf(ClassType type) {
        Table known = tables.get(type);
        if (known != null) {
            return known;
        }
        List<Method> methods = new ArrayList<>();
        if (type.superclass() != null && !type.superclass().external()) {
            methods.addAll(tableOf(type.superclass()).methods());
        }
        for (Method method : type.methods()) {
            if (isVirtual(method)) {
                int replaced = methods.indexOf(Overriding.overriddenBy(method));
                if (replaced < 0) {
                    methods.add(method);
                } else {
                    methods.set(replaced, method);
                }
            }
        }
        Table table = new Table(type, List.copyOf(methods));
        tables.put(type, table);
        return table;
    }

    /** Whether the class of the object decides which function a call runs. */
    static boolean isVirtual(Method method) {
        return !method.isConstructor() && method.visibility() != Visibility.PRIVATE;
    }

    /** Superclasses go before their subclasses. */
    public List<Table> all() {
        return List.copyOf(tables.values());
    }

    /** Position of a method, given by the name of its function. */
    public int slotOf(String functionName) {
        for (Table table : tables.values()) {
            for (int i = 0; i < table.methods().size(); i++) {
                if (table.methods().get(i).functionName().equals(functionName)) {
                    return i;
                }
            }
        }
        throw new IllegalArgumentException("Not in any method table: " + functionName);
    }

    /** The tables as quadruples: {@code class}, one {@code method} per position, and {@code endclass}. */
    List<Quadruple> quadruples() {
        List<Quadruple> all = new ArrayList<>();
        for (Table table : tables.values()) {
            String name = table.type().qualifiedName();
            all.add(new Quadruple("class", name, "", ""));
            IntStream.range(0, table.methods().size()).forEach(i -> all.add(
                    new Quadruple("method", String.valueOf(i), table.methods().get(i).functionName(), "")));
            all.add(new Quadruple("endclass", name, "", ""));
        }
        return all;
    }
}
