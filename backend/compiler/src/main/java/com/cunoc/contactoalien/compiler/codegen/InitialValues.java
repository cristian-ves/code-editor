package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.layout.HeapLayout;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.Type.StructType;
import com.cunoc.contactoalien.compiler.types.Type;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * First content of fields and elements. A struct is created by a C function of its own, {@code new_Persona}, that also
 * creates the structs and arrays inside it.
 */
final class InitialValues {

    private final NativeLibrary natives;
    /** Functions already written, by struct name; null while the function is being written. */
    private final Map<String, CFunction> creators = new LinkedHashMap<>();

    InitialValues(NativeLibrary natives) {
        this.natives = natives;
    }

    List<CFunction> functions() {
        return new ArrayList<>(creators.values());
    }

    /** Calls the function that creates a struct and returns its address. */
    String create(StructType type, CallEmitter calls) {
        if (!creators.containsKey(type.name())) {
            creators.put(type.name(), null);
            creators.put(type.name(), new CFunction(creatorOf(type), creatorBody(type)));
        }
        return calls.invoke(creatorOf(type), true);
    }

    /** Writes the first value of a {@code type} each time it is called; null when that value is 0. */
    Supplier<String> of(Type type, Language language, CWriter out, CallEmitter calls) {
        if (type instanceof StructType struct) {
            // A struct that contains itself would never end: the inner one starts as null.
            boolean beingWritten = creators.containsKey(struct.name()) && creators.get(struct.name()) == null;
            return beingWritten ? null : () -> create(struct, calls);
        }
        if (type instanceof ArrayType array && !array.sizes().contains(ArrayType.UNKNOWN_SIZE)) {
            List<String> sizes = array.sizes().stream().map(String::valueOf).toList();
            return () -> new ArrayAllocator(out, calls).allocate(sizes, of(array.base(), language, out, calls));
        }
        String value = DefaultTranslator.valueOf(type, language);
        return value.equals("0") ? null : () -> value;
    }

    private static String creatorOf(StructType type) {
        return "new_" + type.name();
    }

    private String creatorBody(StructType type) {
        CWriter out = new CWriter(0, 0);
        CallEmitter calls = new CallEmitter(out, natives, 1);
        String struct = calls.get("native_alloc", String.valueOf(HeapLayout.sizeOf(type)));
        type.fields().forEach((name, fieldType) -> {
            Supplier<String> value = of(fieldType, Language.Y, out, calls);
            if (value != null) {
                String content = value.get();
                String address = out.compute(struct + " + " + HeapLayout.offsetOf(type, name));
                out.assign("heap[(int)" + address + "]", content);
            }
        });
        out.assign("stack[(int)P]", struct);
        out.line("return;");
        return out.text();
    }
}
