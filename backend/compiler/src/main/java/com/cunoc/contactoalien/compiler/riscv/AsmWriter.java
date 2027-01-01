package com.cunoc.contactoalien.compiler.riscv;

/** Writes the body of one function in assembly: instructions, labels and comments. */
final class AsmWriter {

    private static final String INDENT = "    ";
    private static final int SMALLEST_IMMEDIATE = -2048;
    private static final int LARGEST_IMMEDIATE = 2047;
    /** Only used to reach addresses that do not fit in an instruction. */
    private static final String FAR = "t6";

    private final StringBuilder text = new StringBuilder();
    private final String labelPrefix;
    private int lastLabel;

    /** The first label written is the one after the given number. */
    AsmWriter(int usedLabels, String labelPrefix) {
        this.lastLabel = usedLabels;
        this.labelPrefix = labelPrefix;
    }

    void line(String instruction) {
        text.append(INDENT).append(instruction).append('\n');
    }

    void comment(String content) {
        text.append(INDENT).append("# ").append(content).append('\n');
    }

    String newLabel() {
        return labelPrefix + ++lastLabel;
    }

    void label(String name) {
        text.append(name).append(":\n");
    }

    void jump(String label) {
        line("j " + label);
    }

    /**
     * Jumps when the condition is false, e.g. {@code unless("bnez t0", "L1")}. A conditional branch only reaches 4 KB,
     * so it skips a jump, which reaches the whole program.
     */
    void unless(String branch, String label) {
        String near = newLabel();
        line(branch + ", " + near);
        jump(label);
        label(near);
    }

    /** Reaches any distance, but RARS changes t1 to do it. */
    void call(String function) {
        line("call " + function);
    }

    /** A load or a store at {@code offset} bytes from the address in {@code base}. */
    void access(String instruction, String register, int offset, String base) {
        if (offset >= SMALLEST_IMMEDIATE && offset <= LARGEST_IMMEDIATE) {
            line(instruction + " " + register + ", " + offset + "(" + base + ")");
        } else {
            line("li " + FAR + ", " + offset);
            line("add " + FAR + ", " + FAR + ", " + base);
            line(instruction + " " + register + ", 0(" + FAR + ")");
        }
    }

    /** Moves sp down. */
    void reserve(int bytes) {
        if (-bytes >= SMALLEST_IMMEDIATE) {
            line("addi sp, sp, -" + bytes);
        } else {
            line("li " + FAR + ", " + bytes);
            line("sub sp, sp, " + FAR);
        }
    }

    int lastLabel() {
        return lastLabel;
    }

    String text() {
        return text.toString();
    }
}
