package org.giov.project;

import org.antlr.v4.runtime.*;
import org.giov.frontend.ast.ModuloProyecto;
import org.giov.frontend.ast.NodoProyecto;
import org.giov.frontend.parser.piglatin.PigLatinASTBuilder;
import org.giov.frontend.parser.piglatin.PigLatinLexer;
import org.giov.frontend.parser.piglatin.PigLatinParser;
import org.giov.frontend.parser.ylang.YASTBuilder;
import org.giov.frontend.semantic.ErrorReporter;
import org.giov.util.Lenguaje;
import org.giov.util.Posicion;
import org.giov.frontend.parser.ylang.LanguajeYParser;
import org.giov.frontend.parser.ylang.YIndentLexer;
import org.giov.frontend.parser.zetariano.ZetarianoASTBuilder;
import org.giov.frontend.parser.zetariano.ZetarianoLexer;
import org.giov.frontend.parser.zetariano.ZetarianoParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CargadorProyectoAST {
    public List<Path> listarArchivosPig(Path directorioRaiz) throws IOException {
        Path raiz = normalizarDirectorio(directorioRaiz);
        try (var archivos = Files.walk(raiz)) {
            return archivos.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".pig"))
                    .map(path -> path.toAbsolutePath().normalize())
                    .sorted()
                    .toList();
        }
    }

    public Path encontrarArchivoPig(Path directorioRaiz) throws IOException {
        Path raiz = normalizarDirectorio(directorioRaiz);
        List<Path> archivosPig = listarArchivosPig(raiz);
        if (archivosPig.isEmpty()) {
            throw new IOException("No se encontró ningún archivo .pig en: " + raiz);
        }
        if (archivosPig.size() > 1) {
            throw new IOException("Se encontraron varios archivos .pig en: " + raiz);
        }
        return archivosPig.getFirst();
    }

    private Path normalizarDirectorio(Path directorioRaiz) throws IOException {
        Path raiz = directorioRaiz.toAbsolutePath().normalize();
        if (!Files.isDirectory(raiz)) {
            throw new IOException("La ruta no es un directorio: " + raiz);
        }
        return raiz;
    }

    public NodoProyecto cargar(Path directorioRaiz, ErrorReporter errores) throws IOException {
        Path raiz = normalizarDirectorio(directorioRaiz);
        return cargar(raiz, encontrarArchivoPig(raiz), errores);
    }

    public NodoProyecto cargar(Path directorioRaiz, Path archivoPig, ErrorReporter errores) throws IOException {
        Path raiz = normalizarDirectorio(directorioRaiz);
        Path archivo = archivoPig.toAbsolutePath().normalize();
        if (!Files.isRegularFile(archivo)) {
            throw new IOException("No se encontró el archivo .pig: " + archivo);
        }
        if (!archivo.getFileName().toString().endsWith(".pig")) {
            throw new IOException("El archivo no tiene extensión .pig: " + archivo);
        }
        NodoProyecto raizUnica = new NodoProyecto();
        Set<Path> archivosVisitados = new HashSet<>();
        archivosVisitados.add(archivo);

        String archivoVisible = rutaVisible(raiz, archivo);
        PigLatinParser.ProgramContext programa = parsearPig(archivo, archivoVisible, errores);
        NodoProyecto astPig = new NodoProyecto();
        List<String> imports = programa == null
                ? List.of()
                : new PigLatinASTBuilder(astPig, archivoVisible).construir(programa);
        List<Posicion> posicionesImports = programa == null ? List.of() : programa.importar().stream()
                .map(imp -> posicion(imp.getStart(), archivoVisible, Lenguaje.PIGLATIN))
                .toList();
        registrarModulo(raizUnica, astPig, archivoVisible, Lenguaje.PIGLATIN, null,
                new Posicion(1, 0, archivoVisible, Lenguaje.PIGLATIN), imports, posicionesImports);
        for (String rutaImportada : imports) {
            cargarImportacion(raiz, rutaImportada, raizUnica, archivosVisitados, errores);
        }
        return raizUnica;
    }

    private void cargarImportacion(Path directorioRaiz,
                                   String rutaImportada,
                                   NodoProyecto raizUnica,
                                   Set<Path> archivosVisitados,
                                   ErrorReporter errores) throws IOException {
        if (!rutaImportada.endsWith(".y") && !rutaImportada.endsWith(".z")) {
            return;
        }
        Path archivo = resolverRutaImportacion(directorioRaiz, rutaImportada).toAbsolutePath().normalize();
        if (Files.isRegularFile(archivo)) {
            cargarArchivoImportado(directorioRaiz, archivo, raizUnica, archivosVisitados, errores);
        }
    }

    private void cargarArchivoImportado(Path directorioRaiz,
                                        Path archivo,
                                        NodoProyecto raizUnica,
                                        Set<Path> archivosVisitados,
                                        ErrorReporter errores) throws IOException {
        if (!archivosVisitados.add(archivo)) {
            return;
        }

        String nombreArchivo = archivo.getFileName().toString();
        String archivoVisible = rutaVisible(directorioRaiz, archivo);
        if (nombreArchivo.endsWith(".y")) {
            LanguajeYParser.ProgramaContext programa = parsearY(archivo, archivoVisible, errores);
            if (programa != null) {
                NodoProyecto astModulo = new NodoProyecto();
                new YASTBuilder(astModulo, archivoVisible).visitPrograma(programa);
                String paquete = paqueteDesdeRuta(archivoVisible);
                Posicion posicionPaquete = new Posicion(1, 0, archivoVisible, Lenguaje.Y);
                List<LanguajeYParser.ImportsContext> importsContexto = programa.imports();
                List<String> imports = importsContexto.stream()
                        .map(imp -> imp.rutaImportacion().getText() + (imp.TIMES() == null ? "" : ".*"))
                        .toList();
                List<Posicion> posicionesImports = importsContexto.stream()
                        .map(imp -> posicion(imp.getStart(), archivoVisible, Lenguaje.Y))
                        .toList();
                registrarModulo(raizUnica, astModulo, archivoVisible, Lenguaje.Y, paquete,
                        posicionPaquete, imports, posicionesImports);
                for (String rutaImportada : imports) {
                    cargarImportacionModulo(directorioRaiz, rutaImportada, Lenguaje.Y,
                            raizUnica, archivosVisitados, errores);
                }
            }
        } else if (nombreArchivo.endsWith(".z")) {
            ZetarianoParser.ProgramaContext programa = parsearZetariano(archivo, archivoVisible, errores);
            if (programa != null) {
                NodoProyecto astModulo = new NodoProyecto();
                new ZetarianoASTBuilder(astModulo, archivoVisible).visitPrograma(programa);
                String paquete = programa.packageDeclaration().rutaImportacion().getText();
                Posicion posicionPaquete = posicion(programa.packageDeclaration().getStart(),
                        archivoVisible, Lenguaje.ZETARIANO);
                validarPaquete(paquete, archivoVisible, posicionPaquete, errores);
                List<ZetarianoParser.ImportDeclarationContext> importsContexto = programa.importDeclaration();
                List<String> imports = importsContexto.stream()
                        .map(imp -> imp.rutaImportacion().getText() + (imp.MULT() == null ? "" : ".*"))
                        .toList();
                List<Posicion> posicionesImports = importsContexto.stream()
                        .map(imp -> posicion(imp.getStart(), archivoVisible, Lenguaje.ZETARIANO))
                        .toList();
                registrarModulo(raizUnica, astModulo, archivoVisible, Lenguaje.ZETARIANO, paquete,
                        posicionPaquete, imports, posicionesImports);
                for (String rutaImportada : imports) {
                    cargarImportacionModulo(directorioRaiz, rutaImportada, Lenguaje.ZETARIANO,
                            raizUnica, archivosVisitados, errores);
                }
            }
        } else {
            throw new IllegalArgumentException("Extensión no soportada en import: " + nombreArchivo);
        }
    }

    private void cargarImportacionModulo(Path directorioRaiz,
                                         String rutaImportada,
                                         Lenguaje lenguaje,
                                         NodoProyecto raizUnica,
                                         Set<Path> archivosVisitados,
                                         ErrorReporter errores) throws IOException {
        String extension = lenguaje == Lenguaje.Y ? ".y" : ".z";
        if (rutaImportada.endsWith(".*")) {
            String paquete = rutaImportada.substring(0, rutaImportada.length() - 2);
            Path directorioPaquete = directorioRaiz.resolve(paquete.replace('.', '/')).normalize();
            if (!Files.isDirectory(directorioPaquete)) return;
            try (var archivos = Files.list(directorioPaquete)) {
                for (Path archivo : archivos.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(extension))
                        .sorted()
                        .toList()) {
                    cargarArchivoImportado(directorioRaiz, archivo.toAbsolutePath().normalize(),
                            raizUnica, archivosVisitados, errores);
                }
            }
            return;
        }
        if (!rutaImportada.endsWith(extension)) return;
        Path archivo = resolverRutaImportacion(directorioRaiz, rutaImportada).toAbsolutePath().normalize();
        if (Files.isRegularFile(archivo)) {
            cargarArchivoImportado(directorioRaiz, archivo, raizUnica, archivosVisitados, errores);
        }
    }

    private void registrarModulo(NodoProyecto raizUnica,
                                 NodoProyecto astModulo,
                                 String archivo,
                                 Lenguaje lenguaje,
                                 String paquete,
                                 Posicion posicionPaquete,
                                 List<String> imports,
                                 List<Posicion> posicionesImports) {
        raizUnica.getTipos().addAll(astModulo.getTipos());
        raizUnica.getVariablesGlobales().addAll(astModulo.getVariablesGlobales());
        raizUnica.getFunciones().addAll(astModulo.getFunciones());
        if (astModulo.getFuncionMain() != null) {
            raizUnica.setFuncionMain(astModulo.getFuncionMain());
        }
        raizUnica.registrarModulo(new ModuloProyecto(
                archivo, lenguaje, paquete, imports, posicionPaquete, posicionesImports, astModulo.getTipos(),
                astModulo.getVariablesGlobales(), astModulo.getFunciones(), astModulo.getFuncionMain()));
    }

    private Posicion posicion(Token token, String archivo, Lenguaje lenguaje) {
        return new Posicion(token.getLine(), token.getCharPositionInLine(), archivo, lenguaje);
    }

    private void validarPaquete(String paquete, String archivo, Posicion posicion, ErrorReporter errores) {
        Path directorio = Path.of(archivo).getParent();
        String paqueteEsperado = directorio == null
                ? ""
                : directorio.toString().replace('\\', '/').replace('/', '.');
        if (!paqueteEsperado.equals(paquete)) {
            errores.error(posicion,
                    "Paquete declarado '" + paquete + "' no coincide con la ruta del archivo; "
                            + "se esperaba '" + paqueteEsperado + "'");
        }
    }

    private String rutaVisible(Path raiz, Path archivo) {
        Path normalizado = archivo.toAbsolutePath().normalize();
        if (normalizado.startsWith(raiz)) {
            return raiz.relativize(normalizado).toString().replace('\\', '/');
        }
        return normalizado.toString();
    }

    private String paqueteDesdeRuta(String archivo) {
        Path directorio = Path.of(archivo).getParent();
        return directorio == null
                ? ""
                : directorio.toString().replace('\\', '/').replace('/', '.');
    }

    private Path resolverRutaImportacion(Path directorioRaiz, String rutaImportada) {
        int ultimoPunto = rutaImportada.lastIndexOf('.');
        if (ultimoPunto <= 0 || ultimoPunto == rutaImportada.length() - 1) {
            throw new IllegalArgumentException("Ruta de importación inválida: " + rutaImportada);
        }
        String extension = rutaImportada.substring(ultimoPunto);
        String rutaSinExtension = rutaImportada.substring(0, ultimoPunto).replace('.', '/');
        return directorioRaiz.resolve(rutaSinExtension + extension).normalize();
    }

    private PigLatinParser.ProgramContext parsearPig(Path archivo,
                                                     String archivoVisible,
                                                     ErrorReporter errores) throws IOException {
        int cantidadErroresAntes = errores.cantidad();
        PigLatinLexer lexer = new PigLatinLexer(CharStreams.fromPath(archivo));
        configurarErrores(lexer, errores, archivoVisible, Lenguaje.PIGLATIN, "Error léxico");
        PigLatinParser parser = new PigLatinParser(new CommonTokenStream(lexer));
        configurarErrores(parser, errores, archivoVisible, Lenguaje.PIGLATIN, "Error sintáctico");
        PigLatinParser.ProgramContext programa = parser.program();
        return errores.cantidad() == cantidadErroresAntes ? programa : null;
    }

    private LanguajeYParser.ProgramaContext parsearY(Path archivo,
                                                     String archivoVisible,
                                                     ErrorReporter errores) throws IOException {
        int cantidadErroresAntes = errores.cantidad();
        YIndentLexer lexer = new YIndentLexer(CharStreams.fromPath(archivo));
        configurarErrores(lexer, errores, archivoVisible, Lenguaje.Y, "Error léxico");
        LanguajeYParser parser = new LanguajeYParser(new CommonTokenStream(lexer));
        configurarErrores(parser, errores, archivoVisible, Lenguaje.Y, "Error sintáctico");
        LanguajeYParser.ProgramaContext programa = parser.programa();
        return errores.cantidad() == cantidadErroresAntes ? programa : null;
    }

    private ZetarianoParser.ProgramaContext parsearZetariano(Path archivo,
                                                             String archivoVisible,
                                                             ErrorReporter errores) throws IOException {
        int cantidadErroresAntes = errores.cantidad();
        ZetarianoLexer lexer = new ZetarianoLexer(CharStreams.fromPath(archivo));
        configurarErrores(lexer, errores, archivoVisible, Lenguaje.ZETARIANO, "Error léxico");
        ZetarianoParser parser = new ZetarianoParser(new CommonTokenStream(lexer));
        configurarErrores(parser, errores, archivoVisible, Lenguaje.ZETARIANO, "Error sintáctico");
        ZetarianoParser.ProgramaContext programa = parser.programa();
        return errores.cantidad() == cantidadErroresAntes ? programa : null;
    }

    private void configurarErrores(Recognizer<?, ?> recognizer,
                                   ErrorReporter errores,
                                   String archivoVisible,
                                   Lenguaje lenguaje,
                                   String prefijo) {
        recognizer.removeErrorListeners();
        recognizer.addErrorListener(new BaseErrorListener() {
            @Override
            public void syntaxError(Recognizer<?, ?> r, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
                String mensaje = prefijo.equals("Error sintáctico") && r instanceof Parser
                        parser ? formatearErrorSintactico(parser, offendingSymbol, msg) : msg;
                errores.error(
                        new Posicion(
                                line, charPositionInLine, archivoVisible, lenguaje), prefijo + ": " + mensaje);
            }
        });
    }

    private String formatearErrorSintactico(Parser parser, Object offendingSymbol, String mensajeOriginal) {
        if (!(offendingSymbol instanceof Token token)) {
            return mensajeOriginal;
        }

        List<String> esperados;
        try {
            esperados = parser.getExpectedTokens()
                    .toList()
                    .stream()
                    .map(tipo -> describirTokenEsperado(parser.getVocabulary(), tipo))
                    .distinct()
                    .toList();
        } catch (IllegalStateException e) {
            return mensajeOriginal;
        }

        String encontrado = describirTokenEncontrado(token);
        if (mensajeOriginal.startsWith("missing ") && !esperados.isEmpty()) {
            return "falta " + unirOpciones(esperados) + " antes de " + encontrado + ".";
        }
        if (!esperados.isEmpty()) {
            return "se encontró " + encontrado + "; se esperaba " + unirOpciones(esperados) + ".";
        }
        return "token inesperado " + encontrado + ".";
    }

    private String describirTokenEncontrado(Token token) {
        if (token.getType() == Token.EOF) {
            return "el fin del archivo";
        }
        String texto = token.getText().replace("\r", "\\r")
                .replace("\n", "\\n").replace("\t", "\\t");
        if (texto.length() > 40) {
            texto = texto.substring(0, 37) + "...";
        }
        return "«" + texto + "»";
    }

    private String describirTokenEsperado(Vocabulary vocabulary, int tipo) {
        if (tipo == Token.EOF) {
            return "el fin del archivo";
        }

        String literal = vocabulary.getLiteralName(tipo);
        if (literal != null) {
            if (literal.length() >= 2 && literal.charAt(0) == '\'' && literal.charAt(literal.length() - 1) == '\'') {
                literal = literal.substring(1, literal.length() - 1).replace("\\'", "'");
            }
            return "«" + literal + "»";
        }

        String simbolico = vocabulary.getSymbolicName(tipo);
        if (simbolico == null) {
            return "un token válido";
        }
        return switch (simbolico) {
            case "ID" -> "un identificador";
            case "INT", "INT_LIT" -> "un número entero";
            case "DOUBLE", "DOUBLE_LIT", "FLOAT" -> "un número decimal";
            case "STRING", "STRING_LIT" -> "una cadena de texto";
            case "CHAR", "CHAR_LIT" -> "un carácter";
            case "INDENT" -> "una indentación";
            case "DEDENT" -> "el fin de la indentación";
            default -> "«" + simbolico.toLowerCase(java.util.Locale.ROOT).replace('_', ' ') + "»";
        };
    }

    private String unirOpciones(List<String> opciones) {
        if (opciones.size() == 1) {
            return opciones.getFirst();
        }
        if (opciones.size() > 5) {
            return String.join(", ", opciones.subList(0, 4)) + " u otras opciones";
        }
        return String.join(", ", opciones.subList(0, opciones.size() - 1)) + " o " + opciones.getLast();
    }
}