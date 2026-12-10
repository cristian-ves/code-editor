package com.cunoc.contactoalien.compiler.cli;

import com.cunoc.contactoalien.compiler.ast.render.AstRenderer;
import com.cunoc.contactoalien.compiler.common.CompilerError;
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
 * Command line entry point: {@code java -jar compiler.jar -f archivo [--tree]}.
 *
 * <p>Exit codes: {@link #EXIT_OK} when the file has no errors, {@link #EXIT_ERRORS} when it has lexical or syntax
 * errors, {@link #EXIT_USAGE} for bad arguments or an unreadable file.
 */
public final class Main {

    public static final int EXIT_OK = 0;
    public static final int EXIT_ERRORS = 1;
    public static final int EXIT_USAGE = 2;

    static final String USAGE = """
            Uso: java -jar compiler.jar -f <archivo> [--tree]
              -f <archivo>  archivo a analizar; el lenguaje se detecta por la extensión:
                            .y (Y), .z (Zetariano), .pig (Pig Latin)
              --tree        muestra también el árbol de análisis sintáctico""";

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
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-f" -> {
                    if (i + 1 >= args.length) {
                        return usage(err, "Falta el nombre del archivo después de -f.");
                    }
                    file = Path.of(args[++i]);
                }
                case "--tree" -> showTree = true;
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

        String source;
        try {
            source = Files.readString(file, StandardCharsets.UTF_8);
        } catch (MalformedInputException e) {
            return usage(err, "El archivo no está en UTF-8: " + file);
        } catch (IOException e) {
            return usage(err, "No se pudo leer el archivo " + file + ": " + e.getMessage());
        }

        CompilationResult compilation = Compiler.compile(source, language.get(),
                file.toAbsolutePath().getParent());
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
            writePng(compilation, file, out, err);
            if (compilation.hasErrors()) {
                out.println();
                printErrors(compilation, err);
                return EXIT_ERRORS;
            }
            out.println();
        }
        out.println("Análisis correcto (" + language.get().displayName() + "): " + file.getFileName());
        return EXIT_OK;
    }

    private static void printErrors(CompilationResult compilation, PrintStream err) {
        for (CompilerError error : compilation.errors()) {
            err.println(error.format());
        }
        int count = compilation.errors().size();
        err.println(count == 1 ? "1 error." : count + " errores.");
    }

    /** Writes ast-<file>.png (e.g. ast-demo.y.png) to the desktop (or to the directory in the "compiler.png.dir" property). */
    private static void writePng(CompilationResult compilation, Path file, PrintStream out, PrintStream err) {
        // Keeps the extension (ast-demo.z.png) so files of different languages do not overwrite each other.
        Path png = pngDirectory().resolve("ast-" + file.getFileName() + ".png");
        try {
            AstRenderer.toPng(compilation.ast(), png);
            out.println("PNG del AST: " + png);
        } catch (IOException e) {
            err.println("Aviso: no se pudo generar el PNG del AST (" + e.getMessage() + ")");
        }
    }

    private static Path pngDirectory() {
        String override = System.getProperty("compiler.png.dir");
        if (override != null && !override.isBlank()) {
            return Path.of(override);
        }
        try {
            Process process = new ProcessBuilder("xdg-user-dir", "DESKTOP").redirectErrorStream(true).start();
            String dir = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            if (process.waitFor() == 0 && !dir.isEmpty() && Files.isDirectory(Path.of(dir))) {
                return Path.of(dir);
            }
        } catch (IOException e) {
            // xdg-user-dir is not available: fall back to ~/Desktop.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return Path.of(System.getProperty("user.home"), "Desktop");
    }

    private static int usage(PrintStream err, String problem) {
        err.println(problem);
        err.println();
        err.println(USAGE);
        return EXIT_USAGE;
    }
}
