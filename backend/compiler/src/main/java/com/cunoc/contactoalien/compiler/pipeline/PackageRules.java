package com.cunoc.contactoalien.compiler.pipeline;

import com.cunoc.contactoalien.compiler.ast.Node;
import com.cunoc.contactoalien.compiler.ast.Node.ClassDecl;
import com.cunoc.contactoalien.compiler.ast.Node.Decl;
import com.cunoc.contactoalien.compiler.ast.Node.PackageDecl;

/** The package of a .z is its folder, counted from the root of the project, and the file is named as its class. */
final class PackageRules {

    private PackageRules() {
    }

    static void check(SourceUnit unit) {
        if (unit.path().isEmpty()) {
            return;
        }
        PackageDecl declared = null;
        ClassDecl declaredClass = null;
        for (Decl d : unit.ast().declarations()) {
            if (d instanceof PackageDecl p) {
                declared = p;
            } else if (d instanceof ClassDecl c) {
                declaredClass = c;
            }
        }
        checkPackage(unit, declared, declaredClass);
        if (declaredClass != null && !declaredClass.name().equals(unit.baseName())) {
            unit.analyzer().addError(declaredClass, "La clase '" + declaredClass.name()
                    + "' debe estar en un archivo llamado '" + declaredClass.name() + ".z'");
        }
    }

    private static void checkPackage(SourceUnit unit, PackageDecl declared, Node declaredClass) {
        String expected = unit.packageName();
        if (declared == null && !expected.isEmpty()) {
            unit.analyzer().addError(declaredClass, "Falta 'package " + expected + ";': el archivo está en la carpeta '"
                    + expected.replace('.', '/') + "'");
        } else if (declared != null && !declared.name().equals(expected)) {
            unit.analyzer().addError(declared, "El paquete '" + declared.name() + "' no coincide con la carpeta "
                    + (expected.isEmpty() ? "raíz, que no lleva 'package'"
                            : "'" + expected.replace('.', '/') + "': debe ser '" + expected + "'"));
        }
    }
}
