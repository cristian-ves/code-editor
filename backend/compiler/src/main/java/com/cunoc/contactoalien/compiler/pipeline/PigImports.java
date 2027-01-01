package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.Decl;
import com.cunoc.contactoalien.compiler.ast.Node.Import;
import com.cunoc.contactoalien.compiler.pipeline.SourceUnit.Link;
import com.cunoc.contactoalien.compiler.syntax.Language;
import java.io.IOException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Links a .pig to the .y and .z files it imports, by name or with {@code carpeta.*}. */
final class PigImports {

    private final SourceUnit pig;
    private final SourceLoader loader;
    /** Import that made each class visible, by class name. */
    private final Map<String, Link> classes = new HashMap<>();

    PigImports(SourceUnit pig, SourceLoader loader) {
        this.pig = pig;
        this.loader = loader;
    }

    void link() {
        for (Decl d : pig.ast().declarations()) {
            if (d instanceof Import i) {
                if (i.wildcard()) {
                    linkFolder(i);
                } else {
                    linkFile(i, i.name());
                }
            }
        }
    }

    private void linkFolder(Import at) {
        String folder = at.name().substring(0, at.name().length() - 2);
        String packageName = folder.replace('/', '.');
        try {
            List<String> files = loader.resolver().list(folder).stream().filter(PigImports::isImportable)
                    .sorted(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder())).toList();
            if (files.isEmpty()) {
                error(at, "El paquete '" + packageName + "' no existe o no tiene archivos para importar");
            }
            files.forEach(file -> linkFile(at, folder + "/" + file));
        } catch (IOException e) {
            error(at, "No se pudo leer el paquete '" + packageName + "'");
        }
    }

    private static boolean isImportable(String fileName) {
        return Language.fromFileName(fileName).filter(language -> language != Language.PIG).isPresent();
    }

    private void linkFile(Import at, String path) {
        if (Language.fromFileName(path).equals(Optional.of(Language.PIG))) {
            error(at, "No se puede importar '" + path + "': un .pig solo importa archivos .y y .z");
            return;
        }
        try {
            Optional<SourceUnit> found = loader.find(path);
            if (found.isEmpty()) {
                error(at, "El archivo importado '" + path + "' no existe");
            } else {
                add(at, found.get());
            }
        } catch (IOException e) {
            error(at, "No se pudo leer el archivo importado '" + path + "'");
        }
    }

    private void add(Import at, SourceUnit unit) {
        if (pig.links().stream().anyMatch(link -> link.unit() == unit)) {
            return;
        }
        Link link = new Link(at, unit.language() == Language.ZETARIANO ? unit.baseName() : "", unit);
        Link previous = link.name().isEmpty() ? null : classes.putIfAbsent(link.name(), link);
        if (previous != null) {
            error(at, "La clase '" + link.name() + "' ya se importó desde '" + previous.unit().path() + "'");
            return;
        }
        pig.links().add(link);
    }

    private void error(Import at, String message) {
        pig.analyzer().addError(at, message);
    }
}
