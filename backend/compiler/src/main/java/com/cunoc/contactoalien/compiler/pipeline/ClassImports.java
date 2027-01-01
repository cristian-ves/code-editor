package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.ClassDecl;
import com.cunoc.contactoalien.compiler.ast.Node.Decl;
import com.cunoc.contactoalien.compiler.ast.Node.Import;
import com.cunoc.contactoalien.compiler.pipeline.SourceUnit.Link;
import com.cunoc.contactoalien.compiler.syntax.Language;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Links a .z to the classes it uses. As in Java, an import that names the class goes first, then the classes of the
 * same package (the same folder), which need no import, and last the ones of {@code import carpeta.*}.
 */
final class ClassImports {

    private static final String EXTENSION = "." + Language.ZETARIANO.extension();
    private static final List<Language> NOT_CLASSES = List.of(Language.Y, Language.PIG);

    private final SourceUnit unit;
    private final SourceLoader loader;
    /** Full name of the class that each simple name stands for. */
    private final Map<String, String> visible = new HashMap<>();

    ClassImports(SourceUnit unit, SourceLoader loader) {
        this.unit = unit;
        this.loader = loader;
    }

    void link() {
        PackageRules.check(unit);
        Set<String> used = new LinkedHashSet<>(ClassNames.usedIn(unit.parse().tree()));
        for (Decl d : unit.ast().declarations()) {
            if (d instanceof ClassDecl c) {
                used.remove(c.name());
            }
        }
        for (Decl d : unit.ast().declarations()) {
            if (d instanceof Import i && !i.wildcard()) {
                linkNamed(i);
            }
        }
        used.removeAll(visible.keySet());
        used.removeIf(this::linkFromPackage);
        for (Decl d : unit.ast().declarations()) {
            if (d instanceof Import i && i.wildcard()) {
                linkWildcard(i, used);
            }
        }
    }

    /** A class that cannot be read stays visible with unknown members, so its uses are not reported too. */
    private void linkNamed(Import i) {
        String simpleName = i.name().substring(i.name().lastIndexOf('.') + 1);
        String previous = visible.putIfAbsent(simpleName, i.name());
        if (previous != null) {
            if (!previous.equals(i.name())) {
                error(i, "La clase '" + simpleName + "' ya se importó desde '" + previous + "'");
            }
            return;
        }
        String path = i.name().replace('.', '/');
        Optional<SourceUnit> found = find(i, path + EXTENSION);
        if (found.isPresent()) {
            add(i, simpleName, found.get());
            return;
        }
        error(i, missing(i, path, simpleName));
        unit.links().add(new Link(i, simpleName, null));
    }

    /** Explains why the import is wrong: the file is of another language or there is no such class. */
    private String missing(Import i, String path, String simpleName) {
        for (Language language : NOT_CLASSES) {
            boolean written = simpleName.equals(language.extension()) && path.contains("/");
            String file = (written ? path.substring(0, path.lastIndexOf('/')) : path) + "." + language.extension();
            if (find(i, file).isPresent()) {
                return "No se puede importar '" + file + "': un .z solo importa clases de archivos .z";
            }
        }
        return "La clase importada '" + i.name() + "' no existe";
    }

    private boolean linkFromPackage(String name) {
        Optional<SourceUnit> found = find(null, unit.folder() + name + EXTENSION);
        found.ifPresent(other -> add(null, name, other));
        return found.isPresent();
    }

    /** Only the classes that the file uses are loaded. */
    private void linkWildcard(Import i, Set<String> used) {
        String packageName = i.name().substring(0, i.name().length() - 2);
        String folder = packageName.replace('.', '/');
        try {
            List<String> files = loader.resolver().list(folder);
            if (files.stream().noneMatch(file -> file.endsWith(EXTENSION))) {
                error(i, "El paquete '" + packageName + "' no existe o no tiene clases para importar");
                return;
            }
            for (String name : used) {
                if (!files.contains(name + EXTENSION)) {
                    continue;
                }
                String previous = visible.putIfAbsent(name, packageName + "." + name);
                if (previous == null) {
                    find(i, folder + "/" + name + EXTENSION).ifPresent(other -> add(i, name, other));
                } else if (!previous.equals(packageName + "." + name)) {
                    error(i, "La clase '" + name + "' es ambigua: está en '" + previous + "' y en '" + packageName
                            + "." + name + "'");
                }
            }
        } catch (IOException e) {
            error(i, "No se pudo leer el paquete '" + packageName + "'");
        }
    }

    private void add(Import at, String name, SourceUnit other) {
        if (other == unit) {
            return;
        }
        boolean declared = !other.parsed() || other.ast().declarations().stream()
                .anyMatch(d -> d instanceof ClassDecl c && c.name().equals(name));
        if (!declared && at != null) {
            error(at, "El archivo '" + other.path() + "' no declara la clase '" + name + "'");
        }
        unit.links().add(new Link(at, name, declared ? other : null));
    }

    private Optional<SourceUnit> find(Import at, String path) {
        try {
            return loader.find(path);
        } catch (IOException e) {
            error(at, "No se pudo leer el archivo '" + path + "'");
            return Optional.empty();
        }
    }

    private void error(Import at, String message) {
        unit.analyzer().addError(at != null ? at : unit.ast(), message);
    }
}
