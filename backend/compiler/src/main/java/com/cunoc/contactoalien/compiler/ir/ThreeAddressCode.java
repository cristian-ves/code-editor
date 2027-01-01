package com.cunoc.contactoalien.compiler.ir;

import java.util.List;

/** Writes quadruples as three-address code, one instruction per line. */
public final class ThreeAddressCode {

    private static final String INDENT = "    ";

    private ThreeAddressCode() {
    }

    /** Function limits and labels are not indented; a blank line follows the end of each function. */
    public static String toText(List<Quadruple> quadruples) {
        StringBuilder out = new StringBuilder();
        for (Quadruple q : quadruples) {
            boolean indented = switch (q.op()) {
                case "func", "endfunc", "class", "endclass", "label" -> false;
                default -> true;
            };
            out.append(indented ? INDENT : "").append(instruction(q)).append('\n');
            if (q.op().equals("endfunc") || q.op().equals("endclass")) {
                out.append('\n');
            }
        }
        return out.toString();
    }

    /** One instruction as text, without indentation. */
    public static String instruction(Quadruple q) {
        String a = q.arg1();
        String b = q.arg2();
        String result = q.result();
        return switch (q.op()) {
            case "neg" -> result + " = -" + a;
            case "!" -> result + " = !" + a;
            case "=" -> result + " = " + a;
            case "=[]" -> result + " = " + a + "[" + b + "]";
            case "[]=" -> result + "[" + b + "] = " + a;
            case "get" -> result + " = " + a + "." + b;
            case "set" -> result + "." + b + " = " + a;
            case "ifFalse", "if" -> q.op() + " " + a + " goto " + result;
            case "goto" -> "goto " + result;
            case "label" -> result + ":";
            case "param", "print" -> q.op() + " " + a;
            case "call" -> (result.isEmpty() ? "" : result + " = ") + "call " + a + ", " + b;
            case "callv" -> (result.isEmpty() ? "" : result + " = ") + "call virtual " + a + ", " + b;
            case "class" -> "class " + a + ":";
            case "method" -> a + ": " + b;
            case "return" -> a.isEmpty() ? "return" : "return " + a;
            case "func" -> "func " + a + ":";
            case "endfunc", "endclass" -> "end " + a;
            case "read" -> result + " = read";
            case "new" -> result + " = new " + a + ", " + b;
            case "newarr" -> result + " = new " + a + "[" + b + "]";
            case "newstruct" -> result + " = new " + a;
            case "default" -> result + " = default " + a;
            case "cast" -> result + " = (" + b + ") " + a;
            default -> result + " = " + a + " " + q.op() + " " + b;
        };
    }
}
