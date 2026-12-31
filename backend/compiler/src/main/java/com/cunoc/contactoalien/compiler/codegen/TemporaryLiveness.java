package com.cunoc.contactoalien.compiler.codegen;

import com.cunoc.contactoalien.compiler.ir.IrFunction;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Temporaries that a call must not lose: the ones written before it and read after it. They are global variables in C,
 * so the called function (or a recursive call to the same one) can change them.
 */
final class TemporaryLiveness {

    /** Position of the first quadruple that writes each temporary and of the last one that uses it. */
    private final Map<String, Integer> first = new LinkedHashMap<>();
    private final Map<String, Integer> last = new HashMap<>();
    private final Map<Integer, List<String>> liveAt = new HashMap<>();

    /** @param rows a use of a row is also a use of its matrix */
    TemporaryLiveness(IrFunction function, RowViews rows) {
        List<Quadruple> body = function.body();
        for (int i = 0; i < body.size(); i++) {
            Quadruple q = body.get(i);
            for (String address : List.of(q.arg1(), q.arg2(), q.result())) {
                use(address, i, function);
                if (rows.of(address) != null) {
                    use(rows.of(address).matrix(), i, function);
                }
            }
        }
        for (int i = 0; i < body.size(); i++) {
            if (body.get(i).op().equals("call") || body.get(i).op().equals("new")) {
                liveAt.put(i, liveAt(i));
            }
        }
    }

    private void use(String address, int position, IrFunction function) {
        if (function.frame().isTemporary(address)) {
            first.putIfAbsent(address, position);
            last.put(address, position);
        }
    }

    private List<String> liveAt(int call) {
        List<String> live = new ArrayList<>();
        first.forEach((temporary, start) -> {
            if (start < call && last.get(temporary) > call) {
                live.add(temporary);
            }
        });
        return live;
    }

    /** Temporaries to save around the call at {@code position}. */
    List<String> at(int position) {
        return liveAt.getOrDefault(position, List.of());
    }

    /** Positions needed in the frame to save them in any call. */
    int maximum() {
        return liveAt.values().stream().mapToInt(List::size).max().orElse(0);
    }
}
