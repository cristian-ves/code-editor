package com.cunoc.contactoalien.compiler.ir;

import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.ClassType;
import com.cunoc.contactoalien.compiler.types.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Collects the quadruples of a program function by function, together with the frame of each one. Temporaries and
 * labels are numbered across the whole program, even when several generators share the builder.
 */
public final class IrBuilder {

    private final List<IrFunction> functions = new ArrayList<>();
    private final List<ClassType> classes = new ArrayList<>();
    /** Names declared in the source; a temporary never takes one of them. */
    private final Set<String> reserved = new HashSet<>();
    private int temporaries;
    private int labels;
    private int file;

    private List<Quadruple> body = new ArrayList<>();
    private List<String> params = new ArrayList<>();
    private FrameLayout frame = new FrameLayout();
    private VariableScopes scopes = new VariableScopes();

    /** Starts a new source file, whose declared names are {@code names}. */
    void startFile(Collection<String> names) {
        file++;
        reserved.addAll(names);
    }

    /** Adds the method table of a class to the program. */
    void addClass(ClassType type) {
        classes.add(type);
    }

    void startFunction() {
        body = new ArrayList<>();
        params = new ArrayList<>();
        frame = new FrameLayout();
        scopes = new VariableScopes();
    }

    /** Ends the function started last; an empty name is the main program. */
    void endFunction(String name, Language language, Type returns) {
        functions.add(new IrFunction(name, file, language, List.copyOf(params), returns, List.copyOf(body), frame));
    }

    public IrProgram build() {
        return new IrProgram(List.copyOf(functions), new MethodTables(classes), temporaries, labels);
    }

    // ---------------------------------------------------------------- names

    void enterScope() {
        scopes.enter();
    }

    void exitScope() {
        scopes.exit();
    }

    void parameter(String name, Type type) {
        params.add(variable(name, type));
    }

    /** Declares a variable in the current scope and returns the name it has in the quadruples. */
    String variable(String name, Type type) {
        String unique = scopes.declare(name);
        frame.addVariable(unique, type);
        return unique;
    }

    String resolve(String name) {
        return scopes.resolve(name);
    }

    String temporary(Type type) {
        String name;
        do {
            name = "t" + ++temporaries;
        } while (reserved.contains(name));
        frame.addTemporary(name, type);
        return name;
    }

    String label() {
        return "L" + ++labels;
    }

    // ---------------------------------------------------------------- quadruples of the current function

    void emit(String op, String arg1, String arg2, String result) {
        body.add(new Quadruple(op, arg1, arg2, result));
    }

    int position() {
        return body.size();
    }

    Quadruple at(int position) {
        return body.get(position);
    }

    /** Inserts at {@code position} a copy of {@code address} in a new temporary, and returns the temporary. */
    String copyAt(int position, String address) {
        String copy = temporary(frame.typeOf(address));
        body.add(position, new Quadruple("=", address, "", copy));
        return copy;
    }
}
