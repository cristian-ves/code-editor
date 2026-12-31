package com.cunoc.contactoalien.compiler.codegen;

import java.util.List;

/**
 * Writes calls from one function. The arguments go in the frame that starts after the caller's: position 0 is for the
 * returned value and the next ones for the arguments. P only moves during the call.
 */
final class CallEmitter {

    private final CWriter out;
    private final NativeLibrary natives;
    private final int frameSize;

    CallEmitter(CWriter out, NativeLibrary natives, int frameSize) {
        this.out = out;
        this.natives = natives;
        this.frameSize = frameSize;
    }

    /** Calls a native function whose returned value is not needed. */
    void run(String nativeName, String... args) {
        natives.use(nativeName);
        invoke(nativeName, List.of(args), false);
    }

    /** Calls a native function that ends the program. */
    void fail(String nativeName) {
        natives.use(nativeName);
        out.line(nativeName + "();");
    }

    /** Calls a native function and returns the temporary with its value. */
    String get(String nativeName, String... args) {
        natives.use(nativeName);
        return invoke(nativeName, List.of(args), true);
    }

    /** Calls any C function; the result is null when {@code returns} is false. */
    String invoke(String function, List<String> args, boolean returns) {
        for (int i = 0; i < args.size(); i++) {
            argument(i, args.get(i));
        }
        return invoke(function, returns);
    }

    void argument(int index, String value) {
        out.assign("stack[(int)" + out.compute("P + " + (frameSize + 1 + index)) + "]", value);
    }

    /** Reads an argument again after the call, when the called function never changes it. */
    String argumentAfterCall(int index) {
        return out.compute("stack[(int)" + out.compute("P + " + (frameSize + 1 + index)) + "]");
    }

    /** The call itself, when the arguments are already in place. */
    String invoke(String function, boolean returns) {
        out.assign("P", "P + " + frameSize);
        out.line(function + "();");
        String result = returns ? out.compute("stack[(int)P]") : null;
        out.assign("P", "P - " + frameSize);
        return result;
    }
}
