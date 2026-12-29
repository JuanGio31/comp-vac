package org.giov.integration;

import org.giov.controller.Controlador;
import org.giov.controller.ResultadoAnalisis;
import org.giov.core.CargadorProyectoAST;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertTrue;

public class ValidacionOverrideTest {
    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void aceptaOverrideConFirmaYRetornoIguales() throws Exception {
        ResultadoAnalisis resultado = analizarConBase("""
                package lib;
                class Base {
                    public int calcular(int valor) { return valor; }
                }
                """, """
                package app;
                import lib.Base.z;
                class Hija extends Base {
                    @Override public int calcular(int valor) { return valor + 1; }
                }
                """);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void aceptaOverrideConRetornoCovariante() throws Exception {
        Path raiz = crearProyecto("import app.Hija.z;\nMAIOR> FINIS;\n");
        escribir(raiz, "lib/Base.z", """
                package lib;
                class Base {
                    public Base copiar() { return this; }
                }
                """);
        escribir(raiz, "app/Hija.z", """
                package app;
                import lib.Base.z;
                class Hija extends Base {
                    @Override public Hija copiar() { return this; }
                }
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void rechazaOverrideEnClaseSinSuperclase() throws Exception {
        Path raiz = crearProyecto("import app.Suelta.z;\nMAIOR> FINIS;\n");
        escribir(raiz, "app/Suelta.z", """
                package app;
                class Suelta {
                    @Override public int calcular() { return 1; }
                }
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertError(resultado, "no sobrescribe ningún método");
    }

    @Test
    public void rechazaOverrideDeMetodoNoHeredado() throws Exception {
        ResultadoAnalisis resultado = analizarConBase("""
                package lib;
                class Base {
                    public int calcular() { return 1; }
                }
                """, """
                package app;
                import lib.Base.z;
                class Hija extends Base {
                    @Override public int procesar() { return 1; }
                }
                """);

        assertError(resultado, "no sobrescribe ningún método heredado compatible");
    }

    @Test
    public void rechazaOverrideConParametrosDistintos() throws Exception {
        ResultadoAnalisis resultado = analizarConBase("""
                package lib;
                class Base {
                    public int calcular(int valor) { return valor; }
                }
                """, """
                package app;
                import lib.Base.z;
                class Hija extends Base {
                    @Override public int calcular(String valor) { return 1; }
                }
                """);

        assertError(resultado, "no sobrescribe ningún método heredado compatible");
    }

    @Test
    public void rechazaOverrideConRetornoIncompatible() throws Exception {
        ResultadoAnalisis resultado = analizarConBase("""
                package lib;
                class Base {
                    public int calcular() { return 1; }
                }
                """, """
                package app;
                import lib.Base.z;
                class Hija extends Base {
                    @Override public String calcular() { return "texto"; }
                }
                """);

        assertError(resultado, "no es compatible con el método heredado");
    }

    private ResultadoAnalisis analizarConBase(String fuenteBase, String fuenteHija) throws Exception {
        Path raiz = crearProyecto("import app.Hija.z;\nMAIOR> FINIS;\n");
        escribir(raiz, "lib/Base.z", fuenteBase);
        escribir(raiz, "app/Hija.z", fuenteHija);
        return analizar(raiz);
    }

    private Path crearProyecto(String fuentePig) throws Exception {
        Path raiz = carpetaTemporal.newFolder().toPath();
        Files.writeString(raiz.resolve("programa.pig"), fuentePig);
        return raiz;
    }

    private void escribir(Path raiz, String ruta, String contenido) throws Exception {
        Path archivo = raiz.resolve(ruta);
        Files.createDirectories(archivo.getParent());
        Files.writeString(archivo, contenido);
    }

    private ResultadoAnalisis analizar(Path raiz) throws Exception {
        return new Controlador(new CargadorProyectoAST()).analizar(raiz);
    }

    private void assertError(ResultadoAnalisis resultado, String mensaje) {
        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains(mensaje)));
    }
}