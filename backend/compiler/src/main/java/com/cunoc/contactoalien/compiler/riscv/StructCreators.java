package com.cunoc.contactoalien.compiler.riscv;

import com.cunoc.contactoalien.compiler.layout.HeapLayout;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.Type;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.Type.StructType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * First content of fields and elements. A struct is created by a function of its own, {@code new_Persona}, that also
 * creates the structs and arrays inside it.
 */
final class StructCreators {

    private final DataSegment data;
    private final RuntimeLibrary runtime;
    /** Functions already written, by struct name; null while the function is being written. */
    private final Map<String, String> creators = new LinkedHashMap<>();

    StructCreators(DataSegment data, RuntimeLibrary runtime) {
        this.data = data;
        this.runtime = runtime;
    }

    String text() {
        return String.join("\n", creators.values());
    }

    /** Calls the function that creates a struct; its address is left in a0. */
    void create(StructType type, AsmWriter out) {
        String name = "new_" + type.name();
        if (!creators.containsKey(type.name())) {
            creators.put(type.name(), null);
            creators.put(type.name(), write(name, type));
        }
        out.call(name);
    }

    /** First content of a {@code type}; null when it is 0. */
    FirstValue of(Type type, Language language, AsmWriter out) {
        if (type instanceof StructType struct) {
            // A struct that contains itself would never end: the inner one starts as null.
            boolean beingWritten = creators.containsKey(struct.name()) && creators.get(struct.name()) == null;
            return beingWritten ? null : () -> create(struct, out);
        }
        if (type instanceof ArrayType array && !array.sizes().contains(ArrayType.UNKNOWN_SIZE)) {
            List<ArrayReservation.Size> sizes = array.sizes().stream()
                    .map(size -> (ArrayReservation.Size) register -> out.line("li " + register + ", " + size)).toList();
            return () -> new ArrayReservation(out, runtime).allocate(sizes, of(array.base(), language, out));
        }
        // A string is empty in Y and Pig Latin, and null in Zetariano.
        boolean emptyString = type == Type.CADENA && language != Language.ZETARIANO;
        return emptyString ? () -> out.line("la a0, " + data.string("")) : null;
    }

    private String write(String name, StructType type) {
        // Labels of its own: the numbers of the program are still being used.
        AsmWriter out = new AsmWriter(0, name + "_");
        out.label(name);
        out.line("addi sp, sp, -16");
        out.line("sw ra, 12(sp)");
        out.line("li a0, " + HeapLayout.sizeOf(type));
        runtime.use("native_alloc");
        out.call("native_alloc");
        out.line("sw a0, 0(sp)");
        type.fields().forEach((field, fieldType) -> {
            FirstValue value = of(fieldType, Language.Y, out);
            if (value != null) {
                value.write();
                out.line("lw t0, 0(sp)");
                out.access("sw", "a0", HeapLayout.offsetOf(type, field) * Cells.SIZE, "t0");
            }
        });
        out.line("lw a0, 0(sp)");
        out.line("lw ra, 12(sp)");
        out.line("addi sp, sp, 16");
        out.line("ret");
        return out.text();
    }
}
