package com.cunoc.contactoalien.compiler.types;

import com.cunoc.contactoalien.compiler.ast.Node.Binary;
import com.cunoc.contactoalien.compiler.ast.Node.Unary;
import com.cunoc.contactoalien.compiler.common.TextTable;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.Type.ClassType;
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
 * <p>PENDIENTE: the operator and assignment rules below are provisional and must be checked against the
 * project statement (enunciado):
 * <ul>
 *   <li>arithmetic: entero op entero = entero; with a flotante = flotante; cadena + anything = cadena;</li>
 *   <li>relational (&lt;, &gt;, &lt;=, &gt;=) between numbers = bool; == and != between equal types = bool;</li>
 *   <li>&amp;&amp;, || and ! only take bool and give bool;</li>
 *   <li>unary + and -, ++ and -- take a number and keep its type;</li>
 *   <li>== and != also accept null against a reference type (struct, class, array, cadena);</li>
 *   <li>assignment: same type, entero into flotante, null into a reference type, a subclass into its superclass;</li>
 *   <li>cast (Zetariano): only between entero, flotante and caracter;</li>
 *   <li>any other combination is an error.</li>
 * </ul>
 *
 * <p>PENDIENTE: these semantic rules (in {@code SemanticAnalyzer}) are provisional as well:
 * <ul>
 *   <li>default constructor: a class that declares no constructor only accepts {@code new C()} without arguments;</li>
 *   <li>partial initialization: a struct initializer { ... } may have fewer elements than the struct has fields
 *       (never more), and an array initializer fewer elements than its declared size;</li>
 *   <li>reading: a bare {@code leer()}, {@code readln()} or Pig {@code <<} can fill any primitive (entero, flotante,
 *       cadena, caracter, bool), but never an array, a struct or a class; inside an expression it is a cadena.</li>
 * </ul>
 */
public class TypeTable {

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

    /** Registers a class; false if the name is already taken. */
    public boolean registerClass(ClassType type) {
        return !aliases.containsKey(type.name()) && types.putIfAbsent(type.name(), type) == null;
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
                if (left.isNumeric() && right.isNumeric()) {
                    return left == Type.ENTERO && right == Type.ENTERO ? Type.ENTERO : Type.FLOTANTE;
                }
                return Type.ERROR;
            }
            case MENOR, MAYOR, MENOR_IGUAL, MAYOR_IGUAL -> {
                return left.isNumeric() && right.isNumeric() ? Type.BOOL : Type.ERROR;
            }
            case IGUAL, DIFERENTE -> {
                boolean withNull = (left == Type.NULO && (right.isReference() || right == Type.NULO))
                        || (right == Type.NULO && left.isReference());
                return left.equals(right) || withNull ? Type.BOOL : Type.ERROR;
            }
            case Y, O -> {
                return left == Type.BOOL && right == Type.BOOL ? Type.BOOL : Type.ERROR;
            }
            default -> {
                return Type.ERROR;
            }
        }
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
        if (target.equals(value) || (target == Type.FLOTANTE && value == Type.ENTERO)) {
            return true;
        }
        if (value == Type.NULO) {
            return target.isReference();
        }
        return target instanceof ClassType base && value instanceof ClassType sub && sub.isSubclassOf(base);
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
            return "externa (importada; miembros desconocidos)";
        }
        List<String> parts = new ArrayList<>();
        if (c.superclass() != null) {
            parts.add("hereda de " + c.superclass().name());
        }
        List<String> attributes = new ArrayList<>();
        c.attributes().forEach((name, type) -> attributes.add(name + ": " + type.name()));
        parts.add("atributos: " + (attributes.isEmpty() ? "-" : String.join(", ", attributes)));
        List<String> methods = new ArrayList<>();
        c.methods().forEach((name, type) -> methods.add(name + "(): " + type.name()));
        parts.add("métodos: " + (methods.isEmpty() ? "-" : String.join(", ", methods)));
        return String.join("; ", parts);
    }
}
