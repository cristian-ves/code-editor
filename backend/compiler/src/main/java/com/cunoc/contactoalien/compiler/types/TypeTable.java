package com.cunoc.contactoalien.compiler.types;

import com.cunoc.contactoalien.compiler.ast.Node.Binary;
import com.cunoc.contactoalien.compiler.ast.Node.Unary;
import com.cunoc.contactoalien.compiler.common.TextTable;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.Type.StructType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Known types (primitives, structs and classes) and the result type of every operator, for the three languages.
 * The type names of each language point to the same internal type ({@code entero} = {@code int} = {@code numerus}).
 *
 * <p>The basic types have a hierarchy: cadena &gt; flotante &gt; entero &gt; caracter &gt; bool. An arithmetic
 * operation between two of them gives the highest one. Rules:
 * <ul>
 *   <li>+ joins when one side is a cadena; the other arithmetic operators do not take a cadena;</li>
 *   <li>&lt;, &gt;, &lt;=, &gt;=, == and != compare any two basic types other than cadena, and give bool;</li>
 *   <li>== and != also take two values of the same type, two related classes, and null with a reference type;</li>
 *   <li>&amp;&amp;, || and ! only take bool and give bool;</li>
 *   <li>unary + and -, ++ and -- take an entero or a flotante and keep its type;</li>
 *   <li>assignment: same type, caracter into entero, either of them into flotante, null into a reference type, a
 *       subclass into its superclass;</li>
 *   <li>cast (Zetariano): only between entero, flotante and caracter.</li>
 * </ul>
 */
public class TypeTable {

    /** Basic types from the lowest to the highest. */
    private static final List<Type> HIERARCHY =
            List.of(Type.BOOL, Type.CARACTER, Type.ENTERO, Type.FLOTANTE, Type.CADENA);

    /** Primitive type names in each language: Y, Zetariano, Pig Latin. */
    private static final Map<Type, List<String>> ALIASES = new LinkedHashMap<>();

    static {
        ALIASES.put(Type.ENTERO, List.of("entero", "int", "numerus"));
        ALIASES.put(Type.FLOTANTE, List.of("flotante", "double", "decimalis"));
        ALIASES.put(Type.CADENA, List.of("cadena", "String", "textum"));
        ALIASES.put(Type.CARACTER, List.of("caracter", "char", "littera"));
        ALIASES.put(Type.BOOL, List.of("bool", "boolean", "bool"));
        ALIASES.put(Type.VACIO, List.of("vacio", "void", "-"));
    }

    /** Name of a type as it is written in Zetariano, e.g. "int[]". */
    public static String zetarianoName(Type type) {
        if (type instanceof ArrayType array) {
            return zetarianoName(array.base()) + "[]".repeat(array.dimensions());
        }
        return ALIASES.containsKey(type) ? ALIASES.get(type).get(1) : type.name();
    }

    private final Map<String, Type> types = new LinkedHashMap<>();
    private final Map<String, Type> aliases = new LinkedHashMap<>();

    public TypeTable() {
        ALIASES.forEach((type, names) -> {
            types.put(type.name(), type);
            names.forEach(alias -> aliases.put(alias, type));
        });
    }

    /** Registers a struct; false if the name is already taken. */
    public boolean registerStruct(StructType struct) {
        return !aliases.containsKey(struct.name()) && types.putIfAbsent(struct.name(), struct) == null;
    }

    /** Registers a class by the name that the file uses for it; false if the name is already taken. */
    public boolean registerClass(String name, ClassType type) {
        return !aliases.containsKey(name) && types.putIfAbsent(name, type) == null;
    }

    /** Looks up a type by its name in any of the three languages. */
    public Optional<Type> lookup(String name) {
        Type primitive = aliases.get(name);
        return primitive != null ? Optional.of(primitive) : Optional.ofNullable(types.get(name));
    }

    /** Result of {@code left op right}, or {@link Type#ERROR} if the operation is not valid. */
    public Type binary(Binary.Op op, Type left, Type right) {
        if (left.isError() || right.isError()) {
            return Type.ERROR;
        }
        switch (op) {
            case SUMA, RESTA, MULTIPLICACION, DIVISION, MODULO -> {
                if (op == Binary.Op.SUMA && (left == Type.CADENA || right == Type.CADENA)) {
                    return Type.CADENA;
                }
                return isScalar(left) && isScalar(right) ? highest(left, right) : Type.ERROR;
            }
            case MENOR, MAYOR, MENOR_IGUAL, MAYOR_IGUAL -> {
                return isScalar(left) && isScalar(right) ? Type.BOOL : Type.ERROR;
            }
            case IGUAL, DIFERENTE -> {
                return areEqualityComparable(left, right) ? Type.BOOL : Type.ERROR;
            }
            case Y, O -> {
                return left == Type.BOOL && right == Type.BOOL ? Type.BOOL : Type.ERROR;
            }
            default -> {
                return Type.ERROR;
            }
        }
    }

    /** A basic type that is a number inside: every one but cadena. */
    private static boolean isScalar(Type type) {
        return type != Type.CADENA && HIERARCHY.contains(type);
    }

    private static Type highest(Type a, Type b) {
        return HIERARCHY.indexOf(a) >= HIERARCHY.indexOf(b) ? a : b;
    }

    private static boolean areEqualityComparable(Type left, Type right) {
        if (left == Type.NULO || right == Type.NULO) {
            Type other = left == Type.NULO ? right : left;
            return other == Type.NULO || other.isReference();
        }
        boolean related = left instanceof ClassType a && right instanceof ClassType b
                && (a.isSubclassOf(b) || b.isSubclassOf(a));
        return left.equals(right) || related || (isScalar(left) && isScalar(right));
    }

    /** Result of {@code op operand}, or {@link Type#ERROR} if the operation is not valid. */
    public Type unary(Unary.Op op, Type operand) {
        if (operand.isError()) {
            return Type.ERROR;
        }
        if (op == Unary.Op.NO) {
            return operand == Type.BOOL ? Type.BOOL : Type.ERROR;
        }
        return operand.isNumeric() ? operand : Type.ERROR;
    }

    /** Whether a value of type {@code value} can be stored in a {@code target}. Error types are always accepted. */
    public boolean isAssignable(Type target, Type value) {
        if (target.isError() || value.isError()) {
            return true;
        }
        if (target.equals(value) || widens(target, value)) {
            return true;
        }
        if (value == Type.NULO) {
            return target.isReference();
        }
        return target instanceof ClassType base && value instanceof ClassType sub
                && (sub.isSubclassOf(base) || sub.hasUnknownMembers() || base.external());
    }

    /** caracter → entero → flotante. */
    private static boolean widens(Type target, Type value) {
        return (target == Type.FLOTANTE && (value == Type.ENTERO || value == Type.CARACTER))
                || (target == Type.ENTERO && value == Type.CARACTER);
    }

    /** How far a value is from the type of its target, to choose between overloads; 0 when they are equal. */
    public static int conversionCost(Type target, Type value) {
        if (target instanceof ClassType base && value instanceof ClassType sub) {
            int steps = 0;
            for (ClassType c = sub; c != null && !c.equals(base); c = c.superclass()) {
                steps++;
            }
            return steps;
        }
        if (isScalar(target) && isScalar(value)) {
            return HIERARCHY.indexOf(target) - HIERARCHY.indexOf(value);
        }
        return target.equals(value) ? 0 : 1;
    }

    /** Result of {@code (target) value}, or {@link Type#ERROR} if the conversion is not valid. */
    public Type cast(Type target, Type value) {
        if (target.isError() || value.isError()) {
            return Type.ERROR;
        }
        boolean convertible = (target.isNumeric() || target == Type.CARACTER)
                && (value.isNumeric() || value == Type.CARACTER);
        return convertible ? target : Type.ERROR;
    }

    /** One row of the type table, in Spanish. */
    public record Row(String name, String category, String detail) {
    }

    /** Every known type in registration order: primitives first, then structs and classes. */
    public List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        for (Type t : types.values()) {
            if (t instanceof ClassType c) {
                rows.add(new Row(c.name(), "clase", classDetail(c)));
            } else if (t instanceof StructType s) {
                List<String> fields = new ArrayList<>();
                s.fields().forEach((name, type) -> fields.add(name + ": " + type.name()));
                rows.add(new Row(s.name(), "estructura", fields.isEmpty() ? "sin campos" : String.join(", ", fields)));
            } else {
                List<String> names = ALIASES.get(t);
                rows.add(new Row(t.name(), "primitivo",
                        "Y: " + names.get(0) + ", Zetariano: " + names.get(1) + ", Pig: " + names.get(2)));
            }
        }
        return rows;
    }

    /** The table as text: nombre, categoría, detalle. */
    public String toText() {
        List<List<String>> rows = new ArrayList<>();
        for (Row row : rows()) {
            rows.add(List.of(row.name(), row.category(), row.detail()));
        }
        return TextTable.format(List.of("nombre", "categoría", "detalle"), rows);
    }

    private static String classDetail(ClassType c) {
        if (c.external()) {
            return "externa (no se pudo leer; miembros desconocidos)";
        }
        List<String> parts = new ArrayList<>();
        if (!c.packageName().isEmpty()) {
            parts.add("paquete " + c.packageName());
        }
        if (c.superclass() != null) {
            parts.add("hereda de " + c.superclass().name());
        }
        List<String> attributes = c.attributes().stream().map(a -> a.name() + ": " + a.type().name()).toList();
        parts.add("atributos: " + (attributes.isEmpty() ? "-" : String.join(", ", attributes)));
        List<String> methods = c.methods().stream()
                .map(m -> m.name() + "(): " + m.signature().returns().name()).distinct().toList();
        parts.add("métodos: " + (methods.isEmpty() ? "-" : String.join(", ", methods)));
        return String.join("; ", parts);
    }
}
