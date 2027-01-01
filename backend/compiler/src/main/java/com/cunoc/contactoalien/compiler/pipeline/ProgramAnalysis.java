package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.pipeline.SourceUnit.Link;
import com.cunoc.contactoalien.compiler.semantic.ArraySizes;
import com.cunoc.contactoalien.compiler.semantic.SemanticAnalyzer;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.types.ClassType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Semantic analysis of the files of a program: all of them go through each pass before the next one starts. */
final class ProgramAnalysis {

    private final List<SourceUnit> units;
    private final ImportResolver resolver;

    /** @param loaded the compiled file and the ones it needs */
    ProgramAnalysis(List<SourceUnit> loaded, ImportResolver resolver) {
        this.units = loaded.stream().filter(SourceUnit::parsed).toList();
        this.resolver = resolver;
    }

    void run() {
        ArraySizes sizes = ArraySizes.of(units.stream().map(SourceUnit::ast).toList());
        units.forEach(unit -> unit.analyzer().shareSizes(sizes));
        units.forEach(unit -> unit.analyzer().registerTypes(unit.ast()));
        units.forEach(ProgramAnalysis::importNames);
        units.forEach(unit -> unit.analyzer().linkSuperclasses());
        List<ClassType> cycles = new ArrayList<>();
        units.forEach(unit -> cycles.addAll(unit.analyzer().reportCycles()));
        cycles.forEach(SemanticAnalyzer::cutCycle);
        units.forEach(unit -> unit.analyzer().declareMembers(unit.ast()));
        units.forEach(unit -> unit.analyzer().analyzeBodies(unit.ast()));
    }

    private static void importNames(SourceUnit unit) {
        for (Link link : unit.links()) {
            if (link.unit() == null) {
                unit.analyzer().importClass(link.name(), ClassType.external("", link.name()));
            } else if (link.unit().language() == Language.ZETARIANO) {
                if (!unit.analyzer().importClass(link.name(), link.unit().classType()) && link.at() != null) {
                    unit.analyzer().addError(link.at(), "'" + link.name() + "' ya está declarado en este archivo");
                }
            } else if (link.unit().parsed()) {
                for (String name : unit.analyzer().importDeclarations(link.unit().ast())) {
                    unit.analyzer().addError(link.at(), "'" + name + "', de '" + link.unit().path()
                            + "', ya está declarado en otro archivo importado");
                }
            }
        }
    }

    /**
     * Errors to show for the compiled file. A .pig also lists the ones of every file it needs, with a summary in the
     * line of the import; a .z only has its own.
     */
    List<CompilerError> errorsOf(SourceUnit main) {
        if (main.language() != Language.PIG || !main.parsed()) {
            return main.errors();
        }
        List<CompilerError> imported = new ArrayList<>();
        Set<SourceUnit> seen = new HashSet<>(Set.of(main));
        for (Link link : main.links()) {
            addErrors(main, link, link.unit(), seen, imported);
        }
        for (Link link : main.links()) {
            addIndirectErrors(main, link, link.unit(), seen, imported);
        }
        List<CompilerError> errors = new ArrayList<>(main.errors());
        errors.addAll(imported);
        return errors;
    }

    private void addErrors(SourceUnit main, Link link, SourceUnit unit, Set<SourceUnit> seen,
            List<CompilerError> imported) {
        List<CompilerError> errors = unit.errors();
        if (!seen.add(unit) || errors.isEmpty()) {
            return;
        }
        String path = resolver.pathOf(unit.path());
        errors.forEach(error -> imported.add(error.withFile(path)));
        String amount = errors.size() == 1 ? "1 error" : errors.size() + " errores";
        main.analyzer().addError(link.at(), unit == link.unit()
                ? "El archivo importado '" + unit.path() + "' tiene " + amount
                : "El archivo importado '" + link.unit().path() + "' usa '" + unit.path() + "', que tiene " + amount);
    }

    /** The files that an imported class needs and the .pig does not import. */
    private void addIndirectErrors(SourceUnit main, Link link, SourceUnit from, Set<SourceUnit> seen,
            List<CompilerError> imported) {
        for (Link next : from.links()) {
            if (next.unit() != null && !seen.contains(next.unit())) {
                addErrors(main, link, next.unit(), seen, imported);
                addIndirectErrors(main, link, next.unit(), seen, imported);
            }
        }
    }

    /** The program as the generators need it: the imported files in order and the compiled one at the end. */
    List<SourceUnit> generationOrder(SourceUnit main) {
        List<SourceUnit> order = new ArrayList<>(units);
        order.remove(main);
        order.add(main);
        return order;
    }
}
