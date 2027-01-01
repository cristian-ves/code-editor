package com.cunoc.contactoalien.compiler.types;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A Zetariano class. Its identity is its package and its name; the members are filled in after every class of the
 * program is known. An external class is one whose file could not be read: its members are unknown, so using them
 * gives {@link Type#ERROR} and no message.
 */
public final class ClassType implements Type {

    private final String packageName;
    private final String name;
    private final boolean external;
    private ClassType superclass;
    private final Map<String, Attribute> attributes = new LinkedHashMap<>();
    private final Map<String, List<Method>> methods = new LinkedHashMap<>();
    private final List<Method> constructors = new ArrayList<>();
    private boolean initializesAttributes;

    private ClassType(String packageName, String name, boolean external) {
        this.packageName = packageName;
        this.name = name;
        this.external = external;
    }

    /** @param packageName folders of the file joined with dots, or an empty string at the root */
    public static ClassType declared(String packageName, String name) {
        return new ClassType(packageName, name, false);
    }

    public static ClassType external(String packageName, String name) {
        return new ClassType(packageName, name, true);
    }

    @Override
    public String name() {
        return name;
    }

    public String packageName() {
        return packageName;
    }

    /** Name with the package, unique in the program. */
    public String qualifiedName() {
        return packageName.isEmpty() ? name : packageName + "." + name;
    }

    public boolean external() {
        return external;
    }

    public ClassType superclass() {
        return superclass;
    }

    public void setSuperclass(ClassType superclass) {
        this.superclass = superclass;
    }

    /** Whether the class, or one it inherits from, is external. */
    public boolean hasUnknownMembers() {
        for (ClassType c = this; c != null; c = c.superclass) {
            if (c.external) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- attributes

    /** Attributes declared in this class, in order. */
    public List<Attribute> attributes() {
        return List.copyOf(attributes.values());
    }

    /** Adds an attribute; the first one with a name wins. */
    public void addAttribute(String attribute, Type type, Visibility visibility) {
        attributes.putIfAbsent(attribute, new Attribute(this, attribute, type, visibility));
    }

    /** The attribute of this class or of the nearest superclass that has it, or null. */
    public Attribute findAttribute(String attribute) {
        for (ClassType c = this; c != null; c = c.superclass) {
            Attribute found = c.attributes.get(attribute);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** Whether some attribute declared in this class has an initial value. */
    public boolean initializesAttributes() {
        return initializesAttributes;
    }

    public void setInitializesAttributes() {
        initializesAttributes = true;
    }

    // ---------------------------------------------------------------- methods and constructors

    /** Every method declared in this class, in order. */
    public List<Method> methods() {
        return methods.values().stream().flatMap(List::stream).toList();
    }

    /** Overloads of a name declared in this class only (not inherited). */
    public List<Method> methods(String method) {
        return methods.getOrDefault(method, List.of());
    }

    public Method addMethod(String method, Signature signature, Visibility visibility) {
        Method added = new Method(this, method, signature, visibility);
        methods.computeIfAbsent(method, key -> new ArrayList<>()).add(added);
        return added;
    }

    /** Constructors declared in this class, in order; empty when it only has the default one. */
    public List<Method> constructors() {
        return constructors;
    }

    public Method addConstructor(Signature signature, Visibility visibility) {
        Method added = new Method(this, name, signature, visibility);
        constructors.add(added);
        return added;
    }

    /** Whether creating an object runs some code: a constructor or initial values, here or in a superclass. */
    public boolean needsConstruction() {
        return !constructors.isEmpty() || initializesAttributes
                || (superclass != null && superclass.needsConstruction());
    }

    // ---------------------------------------------------------------- identity

    public boolean isSubclassOf(ClassType other) {
        for (ClassType c = this; c != null; c = c.superclass) {
            if (c.equals(other)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ClassType other && other.qualifiedName().equals(qualifiedName());
    }

    @Override
    public int hashCode() {
        return qualifiedName().hashCode();
    }

    @Override
    public String toString() {
        return name;
    }
}
