package org.giov.core;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.giov.ast.NodoProyecto;
import org.giov.builder.PigLatinASTBuilder;
import org.giov.builder.YASTBuilder;
import org.giov.builder.ZetarianoASTBuilder;
import org.giov.piglatin.PigLatinLexer;
import org.giov.piglatin.PigLatinParser;
import org.giov.semantico.ErrorReporter;
import org.giov.utils.Lenguaje;
import org.giov.utils.Posicion;
import org.giov.ylang.LanguajeYParser;
import org.giov.ylang.YIndentLexer;
import org.giov.zetariano.ZetarianoLexer;
import org.giov.zetariano.ZetarianoParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CargadorProyectoAST {
    private CargadorProyectoAST() {
    }

    public static Path encontrarArchivoPig(Path directorioRaiz) throws IOException {
        Path raiz = directorioRaiz.toAbsolutePath().normalize();
        if (!Files.isDirectory(raiz)) {
            throw new IOException("La ruta no es un directorio: " + raiz);
        }

        List<Path> archivosPig;
        try (var archivos = Files.walk(raiz)) {
            archivosPig = archivos
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".pig"))
                    .limit(2)
                    .toList();
        }

        if (archivosPig.isEmpty()) {
            throw new IOException("No se encontró ningún archivo .pig en: " + raiz);
        }
        if (archivosPig.size() > 1) {
            throw new IOException("Se encontraron varios archivos .pig en: " + raiz);
        }
        return archivosPig.get(0).toAbsolutePath().normalize();
    }

    public static NodoProyecto cargar(Path directorioRaiz) throws IOException {
        return cargar(directorioRaiz, new ErrorReporter());
    }

    public static NodoProyecto cargar(Path directorioRaiz, ErrorReporter errores) throws IOException {
        Path raiz = directorioRaiz.toAbsolutePath().normalize();
        Path archivo = encontrarArchivoPig(raiz);
        NodoProyecto raizUnica = new NodoProyecto();
        Set<Path> archivosVisitados = new HashSet<>();
        archivosVisitados.add(archivo);

        String archivoVisible = rutaVisible(raiz, archivo);
        List<String> imports = new PigLatinASTBuilder(raizUnica, archivoVisible)
                .construir(parsearPig(archivo, archivoVisible, errores));
        for (String rutaImportada : imports) {
            cargarImportacion(raiz, rutaImportada, raizUnica, archivosVisitados, errores);
        }
        return raizUnica;
    }

    private static void cargarImportacion(Path directorioRaiz, String rutaImportada, NodoProyecto raizUnica,
                                          Set<Path> archivosVisitados, ErrorReporter errores) throws IOException {
        Path archivo = resolverRutaImportacion(directorioRaiz, rutaImportada).toAbsolutePath().normalize();
        if (!archivosVisitados.add(archivo)) {
            return;
        }

        String nombreArchivo = archivo.getFileName().toString();
        String archivoVisible = rutaVisible(directorioRaiz, archivo);
        if (nombreArchivo.endsWith(".y")) {
            new YASTBuilder(raizUnica, archivoVisible)
                    .visitPrograma(parsearY(archivo, archivoVisible, errores));
        } else if (nombreArchivo.endsWith(".z")) {
            new ZetarianoASTBuilder(raizUnica, archivoVisible)
                    .visitPrograma(parsearZetariano(archivo, archivoVisible, errores));
        } else {
            throw new IllegalArgumentException("Extensión no soportada en import: " + nombreArchivo);
        }
    }

    private static String rutaVisible(Path raiz, Path archivo) {
        Path normalizado = archivo.toAbsolutePath().normalize();
        if (normalizado.startsWith(raiz)) {
            return raiz.relativize(normalizado).toString().replace('\\', '/');
        }
        return normalizado.toString();
    }

    private static Path resolverRutaImportacion(Path directorioRaiz, String rutaImportada) {
        int ultimoPunto = rutaImportada.lastIndexOf('.');
        if (ultimoPunto <= 0 || ultimoPunto == rutaImportada.length() - 1) {
            throw new IllegalArgumentException("Ruta de importación inválida: " + rutaImportada);
        }
        String extension = rutaImportada.substring(ultimoPunto);
        String rutaSinExtension = rutaImportada.substring(0, ultimoPunto).replace('.', '/');
        return directorioRaiz.resolve(rutaSinExtension + extension).normalize();
    }

    private static PigLatinParser.ProgramContext parsearPig(Path archivo, String archivoVisible,
                                                           ErrorReporter errores) throws IOException {
        PigLatinLexer lexer = new PigLatinLexer(CharStreams.fromPath(archivo));
        configurarErrores(lexer, errores, archivoVisible, Lenguaje.PIGLATIN, "Error léxico");
        PigLatinParser parser = new PigLatinParser(new CommonTokenStream(lexer));
        configurarErrores(parser, errores, archivoVisible, Lenguaje.PIGLATIN, "Error sintáctico");
        return parser.program();
    }

    private static LanguajeYParser.ProgramaContext parsearY(Path archivo, String archivoVisible,
                                                            ErrorReporter errores) throws IOException {
        YIndentLexer lexer = new YIndentLexer(CharStreams.fromPath(archivo));
        configurarErrores(lexer, errores, archivoVisible, Lenguaje.Y, "Error léxico");
        LanguajeYParser parser = new LanguajeYParser(new CommonTokenStream(lexer));
        configurarErrores(parser, errores, archivoVisible, Lenguaje.Y, "Error sintáctico");
        return parser.programa();
    }

    private static ZetarianoParser.ProgramaContext parsearZetariano(Path archivo, String archivoVisible,
                                                                   ErrorReporter errores) throws IOException {
        ZetarianoLexer lexer = new ZetarianoLexer(CharStreams.fromPath(archivo));
        configurarErrores(lexer, errores, archivoVisible, Lenguaje.ZETARIANO, "Error léxico");
        ZetarianoParser parser = new ZetarianoParser(new CommonTokenStream(lexer));
        configurarErrores(parser, errores, archivoVisible, Lenguaje.ZETARIANO, "Error sintáctico");
        return parser.programa();
    }

    private static void configurarErrores(Recognizer<?, ?> recognizer, ErrorReporter errores,
                                          String archivoVisible, Lenguaje lenguaje, String prefijo) {
        recognizer.removeErrorListeners();
        recognizer.addErrorListener(new BaseErrorListener() {
            @Override
            public void syntaxError(Recognizer<?, ?> r, Object offendingSymbol,
                                    int line, int charPositionInLine, String msg,
                                    RecognitionException e) {
                errores.error(new Posicion(line, charPositionInLine, archivoVisible, lenguaje),
                        prefijo + ": " + msg);
            }
        });
    }
}