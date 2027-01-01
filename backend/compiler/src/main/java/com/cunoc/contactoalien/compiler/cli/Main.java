package com.cunoc.contactoalien.compiler.cli;

import com.cunoc.contactoalien.compiler.ast.render.AstRenderer;
import com.cunoc.contactoalien.compiler.common.CompilerError;
import com.cunoc.contactoalien.compiler.ir.Quadruple;
import com.cunoc.contactoalien.compiler.pipeline.CompilationResult;
import com.cunoc.contactoalien.compiler.pipeline.Compiler;
import com.cunoc.contactoalien.compiler.syntax.Language;
import com.cunoc.contactoalien.compiler.syntax.ParseResult;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Command line entry point: {@code java -jar compiler.jar -f archivo [--tree] [--c salida.c]}.
 *
 * <p>Exit codes: {@link #EXIT_OK} when the file has no errors, {@link #EXIT_ERRORS} when it has lexical or syntax
 * errors, {@link #EXIT_USAGE} for bad arguments or an unreadable file.
 */
public final class Main {

    public static final int EXIT_OK = 0;
    public static final int EXIT_ERRORS = 1;
    public static final int EXIT_USAGE = 2;

    static final String USAGE = """
            Uso: java -jar compiler.jar -f <archivo> [--root <carpeta>] [--tree] [--c <salida>]
                                              [--riscv <salida>]
              -f <archivo>      archivo a analizar; el lenguaje se detecta por la extensión:
                                .y (Y), .z (Zetariano), .pig (Pig Latin)
              --root <carpeta>  raíz del proyecto: de ella parten los imports y los paquetes
                                (por defecto, la carpeta del archivo)
              --tree            muestra también el árbol de análisis sintáctico
              --c <salida>      escribe en ese archivo el código C de un .pig
              --riscv <salida>  escribe en ese archivo el código RISC-V de un .pig, para RARS""";

    private Main() {
    }

    public static void main(String[] args) {
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        PrintStream err = new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8);
        System.exit(run(args, out, err));
    }

    /** Runs the CLI and returns the exit code; never calls {@link System#exit}. */
    public static int run(String[] args, PrintStream out, PrintStream err) {
        Path file = null;
        boolean showTree = false;
        Path cFile = null;
        Path riscvFile = null;
        Path root = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-f" -> {
                    if (i + 1 >= args.length) {
                        return usage(err, "Falta el nombre del archivo después de -f.");
                    }
                    file = Path.of(args[++i]);
                }
                case "--tree" -> showTree = true;
                case "--c" -> {
                    if (i + 1 >= args.length) {
                        return usage(err, "Falta el nombre del archivo después de --c.");
                    }
                    cFile = Path.of(args[++i]);
                }
                case "--riscv" -> {
                    if (i + 1 >= args.length) {
                        return usage(err, "Falta el nombre del archivo después de --riscv.");
                    }
                    riscvFile = Path.of(args[++i]);
                }
                case "--root" -> {
                    if (i + 1 >= args.length) {
                        return usage(err, "Falta el nombre de la carpeta después de --root.");
                    }
                    root = Path.of(args[++i]);
                }
                case "-h", "--help" -> {
                    out.println(USAGE);
                    return EXIT_OK;
                }
                default -> {
                    return usage(err, "Argumento desconocido: " + args[i]);
                }
            }
        }
        if (file == null) {
            return usage(err, "Indique el archivo a analizar con -f.");
        }
        if (!Files.isRegularFile(file)) {
            return usage(err, "No existe el archivo: " + file);
        }
        Optional<Language> language = Language.fromPath(file);
        if (language.isEmpty()) {
            return usage(err, "Extensión no reconocida: " + file.getFileName());
        }

        Path absolute = file.toAbsolutePath().normalize();
        Path base = root == null ? absolute.getParent() : root.toAbsolutePath().normalize();
        if (!Files.isDirectory(base)) {
            return usage(err, "No existe la carpeta: " + root);
        }
        if (!absolute.startsWith(base)) {
            return usage(err, "El archivo " + file + " no está dentro de la raíz " + root);
        }

        String source;
        try {
            source = Files.readString(file, StandardCharsets.UTF_8);
        } catch (MalformedInputException e) {
            return usage(err, "El archivo no está en UTF-8: " + file);
        } catch (IOException e) {
            return usage(err, "No se pudo leer el archivo " + file + ": " + e.getMessage());
        }

        CompilationResult compilation = Compiler.compile(source, language.get(),
                base.relativize(absolute).toString().replace('\\', '/'), new DiskImportResolver(base));
        ParseResult result = compilation.parse();
        if (result.hasErrors()) {
            printErrors(compilation, err);
            return EXIT_ERRORS;
        }
        if (showTree) {
            out.println("=== Árbol de análisis sintáctico ===");
            out.print(result.treeAsText());
            out.println();
        }
        if (compilation.analyzed()) {
            out.println("=== AST ===");
            out.print(AstRenderer.toText(compilation.ast()));
            out.println();
            out.println("=== Tabla de símbolos ===");
            out.print(compilation.symbols().toText());
            out.println();
            out.println("=== Tabla de tipos ===");
            out.print(compilation.types().toText());
            out.println();
            if (compilation.hasErrors()) {
                out.println();
                printErrors(compilation, err);
                return EXIT_ERRORS;
            }
            out.println("=== Cuartetas ===");
            out.print(Quadruple.toText(compilation.quadruples()));
            out.println();
            out.println("=== Código de tres direcciones ===");
            out.print(compilation.threeAddressCode());
            out.println();
            boolean written = writeCode("C", compilation.cCode(), compilation.cMessage(), cFile, out, err)
                    && writeCode("RISC-V", compilation.riscvCode(), compilation.riscvMessage(), riscvFile, out, err);
            if (!written) {
                return EXIT_ERRORS;
            }
        }
        out.println("Análisis correcto (" + language.get().displayName() + "): " + file.getFileName());
        return EXIT_OK;
    }

    /** False, after telling why, when there is no code or it cannot be written. Nothing to do without a file. */
    private static boolean writeCode(String language, String code, String message, Path file, PrintStream out,
            PrintStream err) {
        if (file == null) {
            return true;
        }
        if (code.isEmpty()) {
            err.println(message);
            return false;
        }
        try {
            Files.writeString(file, code, StandardCharsets.UTF_8);
        } catch (IOException e) {
            err.println("No se pudo escribir el archivo " + file + ": " + e.getMessage());
            return false;
        }
        out.println("Código " + language + " escrito en " + file);
        return true;
    }

    private static void printErrors(CompilationResult compilation, PrintStream err) {
        for (CompilerError error : compilation.errors()) {
            err.println(error.format());
        }
        int count = compilation.errors().size();
        err.println(count == 1 ? "1 error." : count + " errores.");
    }

    private static int usage(PrintStream err, String problem) {
        err.println(problem);
        err.println();
        err.println(USAGE);
        return EXIT_USAGE;
    }
}
