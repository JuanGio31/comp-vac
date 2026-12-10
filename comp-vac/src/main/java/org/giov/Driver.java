package org.giov;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.giov.ast.Nodo;
import org.giov.ast.NodoSentencia;
import org.giov.builder.PigLatinASTBuilder;
import org.giov.builder.YLangASTBuilder;
import org.giov.builder.ZetarianoASTBuilder;
import org.giov.piglatin.PigLatinLexer;
import org.giov.piglatin.PigLatinParser;
import org.giov.ylang.LanguajeYParser;
import org.giov.ylang.YIndentLexer;
import org.giov.zetariano.ZetarianoLexer;
import org.giov.zetariano.ZetarianoParser;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Driver {

    public record Proyecto(Nodo.Programa principal, List<NodoSentencia.EstructuraOClase> allTipos,
                           List<Nodo.Funcion> allFunc, List<NodoSentencia.DeclaracionVar> varGlobals) {
    }

    public Proyecto cargar(Path filePrincipal) throws IOException {
        Path raiz = filePrincipal.getParent();

        Nodo.Programa astPig = parsearPigLatin(filePrincipal);

        List<NodoSentencia.EstructuraOClase> allTipos = new ArrayList<>();
        List<Nodo.Funcion> allFunc = new ArrayList<>();
        Set<Path> achivosVisitados = new HashSet<>();
        achivosVisitados.add(filePrincipal.normalize());

        for (Nodo.Importacion imp : astPig.imports()) {
            Path rutaImportada = resolverRutaImportacion(raiz, imp.path());
            if (achivosVisitados.contains(rutaImportada.normalize())) continue;
            achivosVisitados.add(rutaImportada.normalize());

            String nombreArch = rutaImportada.getFileName().toString();
            if (nombreArch.endsWith(".y")) {
                Nodo.Programa astY = parsearY(rutaImportada);
                allTipos.addAll(astPig.tipos());
                allFunc.addAll(astY.funciones());
            } else if (nombreArch.endsWith(".z")) {
                Nodo.Programa astZ = parsearZetariano(rutaImportada);
                allTipos.addAll(astZ.tipos());
            } else {
                throw new RuntimeException("Extension no soportada en import: " + nombreArch);
            }

        }
        allFunc.addAll(astPig.funciones());
        return new Proyecto(astPig, allTipos, allFunc, astPig.variablesGlobales());
    }

    private Path resolverRutaImportacion(Path directorioRaiz, String rutaImport) {
        int ultimoPunto = rutaImport.lastIndexOf('.');
        String extension = rutaImport.substring(ultimoPunto);
        String sinExtension = rutaImport.substring(0, ultimoPunto).replace('.', '/');
        return directorioRaiz.resolve(sinExtension + extension);
    }

    public Nodo.Programa parsearPigLatin(Path file) throws IOException {
        CharStream input = CharStreams.fromPath(file);
        PigLatinLexer lexer = new PigLatinLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        PigLatinParser parser = new PigLatinParser(tokens);
        return (Nodo.Programa) new PigLatinASTBuilder().visit(parser.program());
    }

    public Nodo.Programa parsearY(Path archivo) throws IOException {
        CharStream input = CharStreams.fromPath(archivo);
        YIndentLexer lexer = new YIndentLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        LanguajeYParser parser = new LanguajeYParser(tokens);
        return (Nodo.Programa) new YLangASTBuilder().visit(parser.programa());
    }

    public Nodo.Programa parsearZetariano(Path archivo) throws IOException {
        CharStream input = CharStreams.fromPath(archivo);
        ZetarianoLexer lexer = new ZetarianoLexer(input);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        ZetarianoParser parser = new ZetarianoParser(tokens);
        return (Nodo.Programa) new ZetarianoASTBuilder().visit(parser.programa());
    }
}
