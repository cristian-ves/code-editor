package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node.ClassDecl;
import com.cunoc.contactoalien.compiler.ast.Node.Decl;
import com.cunoc.contactoalien.compiler.ast.Node.Import;
import com.cunoc.contactoalien.compiler.syntax.Language;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Finds the classes that the imported .z files import in turn, until none is missing. */
final class ImportedClasses {

    private static final String EXTENSION = "." + Language.ZETARIANO.extension();

    private final ImportResolver resolver;
    private final List<ImportedFile> files;
    private final Set<String> known = new HashSet<>();

    private ImportedClasses(List<ImportedFile> imported, ImportResolver resolver) {
        this.files = new ArrayList<>(imported);
        this.resolver = resolver;
        imported.forEach(this::addClasses);
    }

    /** {@code imported} followed by the files of the classes it lacked. */
    static List<ImportedFile> complete(List<ImportedFile> imported, ImportResolver resolver) throws LinkException {
        ImportedClasses classes = new ImportedClasses(imported, resolver);
        // The list grows while it is walked: a file just added can need others.
        for (int i = 0; i < classes.files.size(); i++) {
            classes.loadImportsOf(classes.files.get(i));
        }
        return classes.files;
    }

    private void addClasses(ImportedFile file) {
        for (Decl d : file.program().declarations()) {
            if (d instanceof ClassDecl c) {
                known.add(c.name());
            }
        }
    }

    private void loadImportsOf(ImportedFile file) throws LinkException {
        for (Decl d : file.program().declarations()) {
            if (d instanceof Import i && !i.file() && !known.contains(simpleName(i))) {
                ImportedFile found = load(i, file);
                files.add(found);
                addClasses(found);
                known.add(simpleName(i));
            }
        }
    }

    private static String simpleName(Import i) {
        return i.name().substring(i.name().lastIndexOf('.') + 1);
    }

    /** Looks in the folder of the package and then next to the file that imports the class. */
    private ImportedFile load(Import i, ImportedFile from) throws LinkException {
        String folder = from.path().substring(0, from.path().lastIndexOf('/') + 1);
        for (String path : List.of(i.name().replace('.', '/') + EXTENSION, folder + simpleName(i) + EXTENSION)) {
            Optional<String> source = read(path);
            if (source.isPresent()) {
                return analyze(path, source.get());
            }
        }
        throw new LinkException("no se encontró la clase '" + i.name() + "', que importa '" + from.path() + "'");
    }

    private Optional<String> read(String path) throws LinkException {
        try {
            return resolver.resolve(path);
        } catch (IOException e) {
            throw new LinkException("no se pudo leer el archivo '" + path + "'");
        }
    }

    private ImportedFile analyze(String path, String source) throws LinkException {
        Compiler.Analysis analysis = Compiler.analyze(source, Language.ZETARIANO, path, resolver);
        if (!analysis.errors().isEmpty()) {
            throw new LinkException("el archivo '" + path + "' tiene errores");
        }
        return new ImportedFile(path, Language.ZETARIANO, analysis.expanded(), analysis.analyzer());
    }
}
