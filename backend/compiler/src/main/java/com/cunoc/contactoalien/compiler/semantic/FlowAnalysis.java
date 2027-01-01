package com.cunoc.contactoalien.compiler.semantic;

import com.cunoc.contactoalien.compiler.ast.Node.Block;
import com.cunoc.contactoalien.compiler.ast.Node.BreakStmt;
import com.cunoc.contactoalien.compiler.ast.Node.ContinueStmt;
import com.cunoc.contactoalien.compiler.ast.Node.DoWhileStmt;
import com.cunoc.contactoalien.compiler.ast.Node.IfStmt;
import com.cunoc.contactoalien.compiler.ast.Node.ReturnStmt;
import com.cunoc.contactoalien.compiler.ast.Node.Stmt;
import com.cunoc.contactoalien.compiler.ast.Node.SwitchStmt;
import java.util.List;

/**
 * Which statements can be reached and which bodies always return. {@code breaks} and {@code continues} tell whether a
 * break or a continue is valid at that point: a misplaced one is already an error and does not cut the flow.
 */
record FlowAnalysis(boolean breaks, boolean continues) {

    private static final FlowAnalysis LOOP = new FlowAnalysis(true, true);

    /** Whether the statement after {@code s} can be reached: false after a return, break or continue. */
    boolean completesNormally(Stmt s) {
        if (s instanceof ReturnStmt) {
            return false;
        }
        if (s instanceof BreakStmt) {
            return !breaks;
        }
        if (s instanceof ContinueStmt) {
            return !continues;
        }
        if (s instanceof Block b) {
            return completesNormally(b.body());
        }
        if (s instanceof IfStmt i) {
            return i.elseBody() == null || completesNormally(i.elseBody())
                    || i.branches().stream().anyMatch(b -> completesNormally(b.body()));
        }
        return true;
    }

    private boolean completesNormally(List<Stmt> body) {
        return body.stream().allMatch(this::completesNormally);
    }

    /** The return, break or continue that cuts the flow in {@code s}; for an if, the one of its first branch. */
    Stmt cutIn(Stmt s) {
        List<Stmt> body = s instanceof Block b ? b.body()
                : s instanceof IfStmt i ? i.branches().get(0).body() : List.of();
        for (Stmt inner : body) {
            if (!completesNormally(inner)) {
                return cutIn(inner);
            }
        }
        return s;
    }

    /** Whether every path through the body ends in a return. Conservative: while and for never guarantee it. */
    static boolean alwaysReturns(List<Stmt> body) {
        return body.stream().anyMatch(FlowAnalysis::alwaysReturns);
    }

    private static boolean alwaysReturns(Stmt s) {
        if (s instanceof ReturnStmt) {
            return true;
        }
        if (s instanceof Block b) {
            return alwaysReturns(b.body());
        }
        if (s instanceof IfStmt i) {
            return i.elseBody() != null && alwaysReturns(i.elseBody())
                    && i.branches().stream().allMatch(b -> alwaysReturns(b.body()));
        }
        if (s instanceof SwitchStmt w) {
            return w.defaultBody() != null && caseReturns(w.defaultBody())
                    && w.cases().stream().allMatch(c -> caseReturns(c.body()));
        }
        if (s instanceof DoWhileStmt d) {
            return alwaysReturns(d.body()) && !jumps(d.body(), true, true);
        }
        return false;
    }

    private static boolean caseReturns(List<Stmt> body) {
        return alwaysReturns(body) && !jumps(body, true, false);
    }

    /** Whether a reachable break (or continue) in {@code body} belongs to the loop or switch that encloses it. */
    private static boolean jumps(List<Stmt> body, boolean breaks, boolean continues) {
        for (Stmt s : body) {
            boolean found = false;
            if (s instanceof BreakStmt) {
                found = breaks;
            } else if (s instanceof ContinueStmt) {
                found = continues;
            } else if (s instanceof Block b) {
                found = jumps(b.body(), breaks, continues);
            } else if (s instanceof IfStmt i) {
                found = i.branches().stream().anyMatch(b -> jumps(b.body(), breaks, continues))
                        || (i.elseBody() != null && jumps(i.elseBody(), breaks, continues));
            } else if (s instanceof SwitchStmt w) {
                // A break inside a nested switch only leaves that switch.
                found = w.cases().stream().anyMatch(c -> jumps(c.body(), false, continues))
                        || (w.defaultBody() != null && jumps(w.defaultBody(), false, continues));
            }
            if (found) {
                return true;
            }
            if (!LOOP.completesNormally(s)) {
                return false;
            }
        }
        return false;
    }
}
