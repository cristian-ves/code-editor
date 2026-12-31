package com.cunoc.contactoalien.compiler.codegen;

/** Writes the body of one C function: instructions, labels and the temporaries that hold intermediate addresses. */
final class CWriter {

    private static final String INDENT = "    ";

    private final StringBuilder text = new StringBuilder();
    private final int firstTemporary;
    private int temporary;
    private int lastTemporary;
    private int lastLabel;

    /** The first temporary and label written are the ones after the given numbers. */
    CWriter(int usedTemporaries, int usedLabels) {
        firstTemporary = usedTemporaries;
        temporary = usedTemporaries;
        lastTemporary = usedTemporaries;
        lastLabel = usedLabels;
    }

    void line(String instruction) {
        text.append(INDENT).append(instruction).append('\n');
    }

    void comment(String content) {
        text.append(INDENT).append("// ").append(content).append('\n');
    }

    void assign(String target, String value) {
        line(target + " = " + value + ";");
    }

    /** Stores an expression, with one operator at most, in a new temporary and returns the temporary. */
    String compute(String expression) {
        String result = "t" + ++temporary;
        lastTemporary = Math.max(lastTemporary, temporary);
        assign(result, expression);
        return result;
    }

    /** Lets the next instructions use again the temporaries written until now. */
    void releaseTemporaries() {
        temporary = firstTemporary;
    }

    String newLabel() {
        return "L" + ++lastLabel;
    }

    void label(String name) {
        text.append(name).append(":\n");
    }

    void jump(String label) {
        line("goto " + label + ";");
    }

    void jumpIf(String condition, String label) {
        line("if (" + condition + ") goto " + label + ";");
    }

    int lastTemporary() {
        return lastTemporary;
    }

    int lastLabel() {
        return lastLabel;
    }

    String text() {
        return text.toString();
    }
}
