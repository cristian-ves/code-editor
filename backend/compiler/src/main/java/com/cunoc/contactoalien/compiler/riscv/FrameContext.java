package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.ir.FrameLayout;
import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.Literals;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.layout.RowViews;
import com.cunoc.contactoalien.compiler.layout.UnsupportedCodeException;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Type;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * The function being translated and its stack frame. s0 points to the start of the frame, which grows down: one
 * position keeps ra and the s0 of the caller, and each parameter, variable and temporary has the next one. Since the
 * temporaries are in the frame too, a call cannot lose them.
 */
final class FrameContext {

    private final IrFunction function;
    private final AsmWriter out;
    private final DataSegment data;
    private final RuntimeLibrary runtime;
    private final RowViews rows;
    private final Map<String, Integer> temporaries = new HashMap<>();
    private final int positions;

    FrameContext(IrFunction function, AsmWriter out, DataSegment data, RuntimeLibrary runtime) {
        this.function = function;
        this.out = out;
        this.data = data;
        this.runtime = runtime;
        this.rows = new RowViews(function);
        int next = function.frame().size();
        for (Quadruple q : function.body()) {
            for (String address : List.of(q.arg1(), q.arg2(), q.result())) {
                if (function.frame().isTemporary(address) && !temporaries.containsKey(address)) {
                    temporaries.put(address, next++);
                }
            }
        }
        positions = next;
    }

    AsmWriter out() {
        return out;
    }

    DataSegment data() {
        return data;
    }

    RowViews rows() {
        return rows;
    }

    IrFunction function() {
        return function;
    }

    Language language() {
        return function.language();
    }

    Type typeOf(String address) {
        return function.frame().typeOf(address);
    }

    /** Bytes of the frame, a multiple of 16. */
    int size() {
        return (positions * Cells.SIZE + 15) / 16 * 16;
    }

    /** Bytes from the start of a frame, which is the sp of the caller, to its position {@code position}. */
    static int offsetOf(int position) {
        return -Cells.SIZE * (position + 1);
    }

    // ---------------------------------------------------------------- operands

    /** Loads an operand in {@code register}, as a value of its own type (an integer register). */
    void load(String address, String register) {
        OptionalInt position = positionOf(address);
        if (position.isPresent()) {
            out.access("lw", register, offsetOf(position.getAsInt()), "s0");
        } else {
            constant(address, register);
        }
    }

    /** Loads an operand in a flotante register, converting any other number. */
    void loadDouble(String address, String register) {
        if (!Cells.isDouble(typeOf(address))) {
            load(address, "t5");
            out.line("fcvt.d.w " + register + ", t5");
            return;
        }
        OptionalInt position = positionOf(address);
        if (position.isPresent()) {
            out.access("fld", register, offsetOf(position.getAsInt()), "s0");
        } else {
            out.line("la t5, " + data.number(address));
            out.line("fld " + register + ", 0(t5)");
        }
    }

    /** Loads an operand as a value of {@code type}: in {@code word}, or in {@code real} for a flotante. */
    String loadAs(Type type, String address, String word, String real) {
        if (Cells.isDouble(type)) {
            loadDouble(address, real);
            return real;
        }
        load(address, word);
        return word;
    }

    /** Stores a register, which has a value of the type of {@code address}. */
    void store(String address, String register) {
        int position = positionOf(address).orElseThrow();
        out.access(Cells.store(typeOf(address)), register, offsetOf(position), "s0");
    }

    private OptionalInt positionOf(String address) {
        FrameLayout frame = function.frame();
        Integer temporary = temporaries.get(address);
        return temporary != null ? OptionalInt.of(temporary) : frame.offsetOf(address);
    }

    private void constant(String literal, String register) {
        Type type = Literals.typeOf(literal);
        if (type == Type.CADENA) {
            out.line("la " + register + ", " + data.string(Literals.unquote(literal)));
        } else {
            out.line("li " + register + ", " + numberOf(literal, type));
        }
    }

    private static String numberOf(String literal, Type type) {
        if (type == Type.ENTERO) {
            return new BigInteger(literal).toString();
        }
        if (type == Type.BOOL) {
            return Literals.isTrue(literal) ? "1" : "0";
        }
        if (type == Type.CARACTER) {
            return String.valueOf(Literals.unquote(literal).codePointAt(0));
        }
        if (type == Type.NULO) {
            return "0";
        }
        throw new UnsupportedCodeException("no se conoce el valor de '" + literal + "'");
    }

    // ---------------------------------------------------------------- native functions and checks

    /** Calls a native function, whose arguments are already in their registers. */
    void run(String nativeName) {
        runtime.use(nativeName);
        out.call(nativeName);
    }

    /** Stops the program with the message of a native function unless the branch is taken. */
    void require(String branch, String errorFunction) {
        String valid = out.newLabel();
        out.line(branch + ", " + valid);
        run(errorFunction);
        out.label(valid);
    }

    void requireNotNull(String register) {
        require("bnez " + register, "native_error_null");
    }
}
