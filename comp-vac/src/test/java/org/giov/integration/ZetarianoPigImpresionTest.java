package org.giov.integration;

import org.giov.controller.Controlador;
import org.giov.controller.ResultadoAnalisis;
import org.giov.core.CargadorProyectoAST;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ZetarianoPigImpresionTest {
    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void imprimeNombreDeObjetoZetarianoInvocadoDesdePig() throws Exception {
        Path raiz = carpetaTemporal.getRoot().toPath();
        escribir(raiz.resolve("lib/Planta.z"), """
                package lib;
                public class Planta {
                    public String nombre;

                    public void imprimirResumen() {
                        print("Planta monitoreada: ");
                        println(nombre);
                    }
                }
                """);
        escribir(raiz.resolve("programa.pig"), """
                import lib.Planta.z;
                VARIABILES>
                    esto planta: novus Planta();
                MAIOR>
                    planta.nombre = "Monstera deliciosa";
                    planta.imprimirResumen();
                FINIS;
                """);

        ResultadoAnalisis resultado = new Controlador(new CargadorProyectoAST()).analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
        assertEquals("Planta monitoreada: Monstera deliciosa\n", ejecutar(resultado.salidaC()));
    }

    private void escribir(Path archivo, String contenido) throws IOException {
        Files.createDirectories(archivo.getParent());
        Files.writeString(archivo, contenido, StandardCharsets.UTF_8);
    }

    private String ejecutar(String codigo) throws IOException, InterruptedException {
        Path ejecutable = carpetaTemporal.getRoot().toPath().resolve("programa");
        Process compilador;
        try {
            compilador = new ProcessBuilder("gcc", "-x", "c", "-o", ejecutable.toString(), "-")
                    .redirectErrorStream(true).start();
        } catch (IOException e) {
            Assume.assumeNoException("gcc no está disponible", e);
            return "";
        }

        compilador.getOutputStream().write(codigo.getBytes(StandardCharsets.UTF_8));
        compilador.getOutputStream().close();
        String error = new String(compilador.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(error, 0, compilador.waitFor());

        Process programa = new ProcessBuilder(ejecutable.toString()).redirectErrorStream(true).start();
        String salida = new String(programa.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, programa.waitFor());
        return salida;
    }
}