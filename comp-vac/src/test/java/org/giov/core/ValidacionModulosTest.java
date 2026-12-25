package org.giov.core;

import org.giov.controller.Controlador;
import org.giov.controller.ResultadoAnalisis;
import org.giov.semantico.ErrorReporter;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ValidacionModulosTest {
    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void reportaPaqueteYQueNoCoincideConElDirectorio() throws Exception {
        Path raiz = proyectoPig("import lib.Modelo.y;\n");
        escribir(raiz, "lib/Modelo.y", """
                package otro.paquete
                %estructuras
                estructura Modelo:
                        entero id
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("Paquete") && error.contains("lib/Modelo.y")));
    }

    @Test
    public void cargadorReportaPaqueteQueNoCoincideConElDirectorio() throws Exception {
        Path raiz = proyectoPig("import lib.Modelo.y;\n");
        escribir(raiz, "lib/Modelo.y", """
                package otro.paquete
                %estructuras
                estructura Modelo:
                        entero id
                """);
        ErrorReporter errores = new ErrorReporter();

        new CargadorProyectoAST().cargar(raiz, errores);

        assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                .anyMatch(error -> error.contains("Paquete") && error.contains("lib/Modelo.y")));
    }

    @Test
    public void rechazaExtensionDeImportIncompatibleSinAbortarLaCarga() throws Exception {
        Path raiz = proyectoPig("import lib.Inicio.y;\n");
        escribir(raiz, "lib/Inicio.y", """
                package lib
                import lib.Modelo.z
                %estructuras
                estructura Inicio:
                        entero id
                """);
        escribir(raiz, "lib/Modelo.z", "package lib; class Modelo {}\n");

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains(".y") && error.contains("lib/Inicio.y")));
    }

    @Test
    public void reportaImportYNoEncontradoComoErrorSemantico() throws Exception {
        Path raiz = proyectoPig("import lib.Inicio.y;\n");
        escribir(raiz, "lib/Inicio.y", """
                package lib
                import lib.NoExiste.y
                %estructuras
                estructura Inicio:
                        entero id
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("Import") && error.contains("lib.NoExiste.y")
                        && error.contains("{2, 0}")));
    }

    @Test
    public void cargaImportsZTransitivosYComodinesDePaquete() throws Exception {
        Path raiz = proyectoPig("import lib.Inicio.z;\n");
        escribir(raiz, "lib/Inicio.z", """
                package lib;
                import lib.comun.*;
                class Inicio { Base base; }
                """);
        escribir(raiz, "lib/comun/Base.z", "package lib.comun; class Base {}\n");

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void reportaClaseZDeOtroModuloNoImportada() throws Exception {
        Path raiz = proyectoPig("import lib.Inicio.z;\nimport lib.Base.z;\n");
        escribir(raiz, "lib/Inicio.z", "package lib; class Inicio { Base base; }\n");
        escribir(raiz, "lib/Base.z", "package lib; class Base {}\n");

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("no importado") && error.contains("Base")));
    }

    @Test
    public void reportaImportsDuplicados() throws Exception {
        Path raiz = proyectoPig("import lib.Inicio.y;\n");
        escribir(raiz, "lib/Inicio.y", """
                package lib
                import lib.Modelo.y
                import lib.Modelo.y
                %estructuras
                estructura Inicio:
                        entero id
                """);
        escribir(raiz, "lib/Modelo.y", """
                package lib
                %estructuras
                estructura Modelo:
                        entero id
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("duplicado") && error.contains("lib/Inicio.y")));
    }

    @Test
    public void aceptaPaqueteCorrectoEImportDelMismoLenguaje() throws Exception {
        Path raiz = proyectoPig("import lib.Inicio.y;\n");
        escribir(raiz, "lib/Inicio.y", """
                package lib
                import lib.Modelo.y
                %estructuras
                estructura Inicio:
                        entero id
                """);
        escribir(raiz, "lib/Modelo.y", """
                package lib
                %estructuras
                estructura Modelo:
                        entero id
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
        assertFalse(resultado.filasTipos().isEmpty());
    }

    @Test
    public void reportaUsoDeEstructuraYDeOtroModuloNoImportado() throws Exception {
        Path raiz = proyectoPig("import lib.Inicio.y;\nimport lib.Otro.y;\n");
        escribir(raiz, "lib/Inicio.y", """
                package lib
                %estructuras
                estructura Contenedor:
                        Otro elemento
                """);
        escribir(raiz, "lib/Otro.y", """
                package lib
                %estructuras
                estructura Otro:
                        entero valor
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("no importado") && error.contains("Otro")));
    }

    @Test
    public void permiteUsarEstructuraYImportadaPorElModulo() throws Exception {
        Path raiz = proyectoPig("import lib.Inicio.y;\n");
        escribir(raiz, "lib/Inicio.y", """
                package lib
                import lib.Otro.y
                %estructuras
                estructura Contenedor:
                        Otro elemento
                """);
        escribir(raiz, "lib/Otro.y", """
                package lib
                %estructuras
                estructura Otro:
                        entero valor
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    private Path proyectoPig(String imports) throws Exception {
        Path raiz = carpetaTemporal.newFolder().toPath();
        escribir(raiz, "programa.pig", imports + "MAIOR> FINIS;\n");
        return raiz;
    }

    private ResultadoAnalisis analizar(Path raiz) throws Exception {
        return new Controlador(new CargadorProyectoAST()).analizar(raiz);
    }

    private void escribir(Path raiz, String ruta, String contenido) throws Exception {
        Path archivo = raiz.resolve(ruta);
        Files.createDirectories(archivo.getParent());
        Files.writeString(archivo, contenido);
    }
}