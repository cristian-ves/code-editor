package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.layout.RowViews.View;
import com.cunoc.contactoalien.compiler.layout.UnsupportedCodeException;
import com.cunoc.contactoalien.compiler.types.Type.ArrayType;
import com.cunoc.contactoalien.compiler.types.Type;
import java.util.ArrayList;
import java.util.List;

/** Creates arrays and reads or writes their elements, checking every index. */
final class ArrayTranslator implements QuadrupleTranslator {

    /** An array and the position, counted in elements of its next dimension, that some indexes select in its data. */
    private record Selection(String array, int depth, String index) {
    }

    private final InitialValues initialValues;

    ArrayTranslator(InitialValues initialValues) {
        this.initialValues = initialValues;
    }

    @Override
    public boolean handles(Quadruple q, FunctionContext f) {
        return switch (q.op()) {
            case "newarr", "=[]", "[]=" -> true;
            default -> false;
        };
    }

    @Override
    public void translate(Quadruple q, FunctionContext f) {
        switch (q.op()) {
            case "newarr" -> create(q, f);
            case "=[]" -> read(q, f);
            default -> write(q, f);
        }
    }

    private void create(Quadruple q, FunctionContext f) {
        List<String> sizes = new ArrayList<>();
        Type element = f.typeOf(q.result());
        for (String size : q.arg2().split(",")) {
            if (size.equals("?")) {
                throw new UnsupportedCodeException("no se conoce el tamaño del arreglo '" + q.result() + "'");
            }
            String value = f.load(size);
            if (!Character.isDigit(value.charAt(0))) {
                f.require(value + " >= 0", "native_error_size");
            }
            sizes.add(value);
            element = ((ArrayType) element).element();
        }
        f.store(q.result(), new ArrayAllocator(f.out(), f.calls()).allocate(sizes,
                initialValues.of(element, f.language(), f.out(), f.calls())));
    }

    private static void read(Quadruple q, FunctionContext f) {
        Selection selection = select(q.arg1(), q.arg2(), f);
        if (f.rows().of(q.result()) != null) {
            f.store(q.result(), selection.index());
        } else if (isRow(f.typeOf(q.result()), f)) {
            List<String> sizes = remainingSizes(selection, (ArrayType) f.typeOf(q.result()), f);
            f.store(q.result(), new ArrayAllocator(f.out(), f.calls()).describe(
                    rowAddress(selection, sizes, f), sizes));
        } else {
            f.store(q.result(), f.out().compute("heap[(int)" + elementAddress(selection, f) + "]"));
        }
    }

    private static void write(Quadruple q, FunctionContext f) {
        Selection selection = select(q.result(), q.arg2(), f);
        String value = f.load(q.arg1());
        if (isRow(f.typeOf(q.arg1()), f)) {
            copyRow(selection, value, (ArrayType) f.typeOf(q.arg1()), f);
        } else {
            f.out().assign("heap[(int)" + elementAddress(selection, f) + "]", value);
        }
    }

    /** Whether an element with this type is a row inside a flattened matrix. */
    private static boolean isRow(Type element, FunctionContext f) {
        return element instanceof ArrayType && f.language() != Language.ZETARIANO;
    }

    /** Applies one more index: with sizes [r, c], m[i][j] selects i * c + j. */
    private static Selection select(String base, String indexOperand, FunctionContext f) {
        View view = f.rows().of(base);
        int depth = view == null ? 0 : view.depth();
        String array = f.load(view == null ? base : view.matrix());
        if (view == null) {
            f.requireNotNull(array);
        }
        String index = f.load(indexOperand);
        String size = sizeOf(array, depth, f);
        f.calls().run("native_check_index", index, size);
        if (view != null) {
            index = f.out().compute(f.out().compute(base + " * " + size) + " + " + index);
        }
        return new Selection(array, depth + 1, index);
    }

    private static String sizeOf(String array, int dimension, FunctionContext f) {
        return f.out().compute("heap[(int)" + f.out().compute(array + " + " + (dimension + 1)) + "]");
    }

    private static String elementAddress(Selection selection, FunctionContext f) {
        String data = f.out().compute("heap[(int)" + selection.array() + "]");
        return f.out().compute(data + " + " + selection.index());
    }

    private static List<String> remainingSizes(Selection selection, ArrayType row, FunctionContext f) {
        List<String> sizes = new ArrayList<>();
        for (int i = 0; i < row.dimensions(); i++) {
            sizes.add(sizeOf(selection.array(), selection.depth() + i, f));
        }
        return sizes;
    }

    private static String rowAddress(Selection selection, List<String> sizes, FunctionContext f) {
        String offset = selection.index();
        for (String size : sizes) {
            offset = f.out().compute(offset + " * " + size);
        }
        return f.out().compute(f.out().compute("heap[(int)" + selection.array() + "]") + " + " + offset);
    }

    /** Assigning a row copies its elements, because the matrix has no place for a reference. */
    private static void copyRow(Selection selection, String source, ArrayType row, FunctionContext f) {
        f.requireNotNull(source);
        List<String> sizes = remainingSizes(selection, row, f);
        String count = "1";
        for (int i = 0; i < sizes.size(); i++) {
            f.require(sizeOf(source, i, f) + " == " + sizes.get(i), "native_error_size");
            count = f.out().compute(count + " * " + sizes.get(i));
        }
        f.calls().run("native_copy", rowAddress(selection, sizes, f),
                f.out().compute("heap[(int)" + source + "]"), count);
    }
}
