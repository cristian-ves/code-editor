package com.cunoc.contactoalien.compiler.codegen;

import java.util.List;
import java.util.function.Supplier;

/**
 * Reserves arrays. The block has the address of the data, the size of each dimension and then the data, by rows and
 * without gaps.
 */
final class ArrayAllocator {

    private final CWriter out;
    private final CallEmitter calls;

    ArrayAllocator(CWriter out, CallEmitter calls) {
        this.out = out;
        this.calls = calls;
    }

    /**
     * @param sizes one value per dimension
     * @param fill  writes the instructions that compute the first content of an element and returns it; null when the
     *              elements start in 0, as every new position of the heap
     */
    String allocate(List<String> sizes, Supplier<String> fill) {
        String total = sizes.get(0);
        for (String size : sizes.subList(1, sizes.size())) {
            total = out.compute(total + " * " + size);
        }
        int header = sizes.size() + 1;
        String array = calls.get("native_alloc", out.compute(total + " + " + header));
        String data = out.compute(array + " + " + header);
        writeHeader(array, data, sizes);
        if (fill != null) {
            fill(data, total, fill);
        }
        return array;
    }

    /** A new array over data that already exists, such as a row of a matrix. */
    String describe(String data, List<String> sizes) {
        String array = calls.get("native_alloc", String.valueOf(sizes.size() + 1));
        writeHeader(array, data, sizes);
        return array;
    }

    private void writeHeader(String array, String data, List<String> sizes) {
        out.assign("heap[(int)" + array + "]", data);
        for (int i = 0; i < sizes.size(); i++) {
            out.assign("heap[(int)" + out.compute(array + " + " + (i + 1)) + "]", sizes.get(i));
        }
    }

    private void fill(String data, String total, Supplier<String> value) {
        String index = out.compute("0");
        String start = out.newLabel();
        String end = out.newLabel();
        out.label(start);
        out.jumpIf(index + " >= " + total, end);
        String element = value.get();
        out.assign("heap[(int)" + out.compute(data + " + " + index) + "]", element);
        out.assign(index, index + " + 1");
        out.jump(start);
        out.label(end);
    }
}
