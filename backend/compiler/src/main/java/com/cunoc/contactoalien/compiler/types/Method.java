package com.cunoc.contactoalien.compiler.types;

/** A method or constructor of a class, with the class that declares it. */
public record Method(ClassType owner, String name, Signature signature, Visibility visibility) {

    public boolean isConstructor() {
        return name.equals(owner.name());
    }

    /** Whether a call with the same arguments would fit both methods equally. */
    public boolean sameParameters(Method other) {
        return name.equals(other.name) && signature.params().equals(other.signature.params());
    }

    /** As the user writes it, e.g. "sumar(int, double)". */
    public String describe() {
        return name + "(" + String.join(", ", signature.params().stream().map(TypeTable::zetarianoName).toList()) + ")";
    }

    /** Name of its function in the quadruples; the parameters only appear when the name is overloaded. */
    public String functionName() {
        boolean overloaded = (isConstructor() ? owner.constructors() : owner.methods(name)).size() > 1;
        return owner.qualifiedName() + "." + (overloaded ? describe() : name);
    }
}
