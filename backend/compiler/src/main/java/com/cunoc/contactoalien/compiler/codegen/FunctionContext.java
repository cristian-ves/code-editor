package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.FrameLayout;
import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.Literals;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.layout.RowViews;
import com.cunoc.contactoalien.compiler.layout.UnsupportedCodeException;
import com.cunoc.contactoalien.compiler.types.Type;
import java.math.BigInteger;
import java.util.List;
import java.util.OptionalInt;

/** The function being translated: where each operand of its quadruples is and how to read it or write it in C. */
final class FunctionContext {

    private final IrFunction function;
    private final CWriter out;
    private final CallEmitter calls;
    private final StringPool strings;
    private final TemporaryLiveness liveness;
    private final RowViews rows;
    /** Position of the quadruple being translated. */
    private int position;

    FunctionContext(IrFunction function, CWriter out, CallEmitter calls, StringPool strings,
            TemporaryLiveness liveness, RowViews rows) {
        this.function = function;
        this.out = out;
        this.calls = calls;
        this.strings = strings;
        this.liveness = liveness;
        this.rows = rows;
    }

    void startQuadruple(int newPosition) {
        position = newPosition;
        out.releaseTemporaries();
    }

    CWriter out() {
        return out;
    }

    CallEmitter calls() {
        return calls;
    }

    StringPool strings() {
        return strings;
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

    /** C expression with the value of an operand: a temporary or a constant. */
    String load(String address) {
        FrameLayout frame = function.frame();
        if (frame.isTemporary(address)) {
            return address;
        }
        OptionalInt offset = frame.offsetOf(address);
        return offset.isPresent() ? out.compute(slot(offset.getAsInt())) : constant(address);
    }

    void store(String address, String value) {
        OptionalInt offset = function.frame().offsetOf(address);
        out.assign(offset.isPresent() ? slot(offset.getAsInt()) : address, value);
    }

    /** A position of the frame. The main program starts at 0, so its variables have fixed positions. */
    String slot(int offset) {
        if (function.isMain()) {
            return "stack[" + offset + "]";
        }
        return "stack[(int)" + (offset == 0 ? "P" : out.compute("P + " + offset)) + "]";
    }

    /** Stops the program with the message of a native function unless {@code condition} is true. */
    void require(String condition, String errorFunction) {
        String valid = out.newLabel();
        out.jumpIf(condition, valid);
        calls.fail(errorFunction);
        out.label(valid);
    }

    void requireNotNull(String reference) {
        require(reference + " != 0", "native_error_null");
    }

    /** Copies to the end of the frame the temporaries that are needed after the current call. */
    void saveTemporaries() {
        List<String> live = liveness.at(position);
        for (int i = 0; i < live.size(); i++) {
            out.assign(slot(function.frame().size() + i), live.get(i));
        }
    }

    void restoreTemporaries() {
        List<String> live = liveness.at(position);
        for (int i = 0; i < live.size(); i++) {
            out.assign(live.get(i), slot(function.frame().size() + i));
        }
    }

    private String constant(String literal) {
        Type type = Literals.typeOf(literal);
        if (type == Type.ENTERO) {
            // Without leading zeros, which would make it octal.
            return new BigInteger(literal).toString();
        }
        if (type == Type.FLOTANTE) {
            return literal;
        }
        if (type == Type.BOOL) {
            return Literals.isTrue(literal) ? "1" : "0";
        }
        if (type == Type.CARACTER) {
            return String.valueOf(Literals.unquote(literal).codePointAt(0));
        }
        if (type == Type.CADENA) {
            return strings.addressOf(Literals.unquote(literal));
        }
        if (type == Type.NULO) {
            return "0";
        }
        throw new UnsupportedCodeException("no se conoce el valor de '" + literal + "'");
    }
}
