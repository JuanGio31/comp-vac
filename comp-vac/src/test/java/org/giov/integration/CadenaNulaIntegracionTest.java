package org.giov.integration;

import org.giov.app.Controlador;
import org.giov.app.ResultadoAnalisis;
import org.giov.project.CargadorProyectoAST;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CadenaNulaIntegracionTest {
    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void aceptaNullEnTextumYLoDistingueDeUnaCadenaNoNula() throws Exception {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("programa.pig"), """
                VARIABILES>
                    esto a: textum;
                    esto b: textum;
                    esto igual: bool;
                MAIOR>
                    a = null;
                    b = "hola";
                    igual = a == null;
                    >> igual;
                    >> b == null;
                    >> b != null;
                    >> b == "hola";
                    >> b != "otra";
                    >> a;
                    >> a + b;
                FINIS;
                """);

        ResultadoAnalisis resultado = new Controlador(new CargadorProyectoAST()).analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
        assertEquals("verum\nfalsus\nverum\nverum\nverum\n\nhola\n",
                ejecutar(resultado.salidaC()));
    }

    @Test
    public void aceptaInicializacionNullEnDeclaracionYRechazaOtrosPrimitivos() throws Exception {
        Path raiz = carpetaTemporal.newFolder().toPath();
        Files.writeString(raiz.resolve("programa.pig"), """
                VARIABILES>
                    esto mensaje: textum null;
                    esto numero: numerus null;
                MAIOR>
                    >> mensaje == null;
                FINIS;
                """);

        ResultadoAnalisis resultado = new Controlador(new CargadorProyectoAST()).analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("Tipo incompatible en inicialización de numero")));
        assertFalse(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("inicialización de mensaje")));
    }

    @Test
    public void aceptaNullEnArgumentoConstructorString() throws Exception {
        Path raiz = carpetaTemporal.newFolder().toPath();
        escribir(raiz.resolve("programa.pig"), """
                import lib.Contenedor.z;
                MAIOR>
                    FINIS;
                """);
        escribir(raiz.resolve("lib/Caja.z"), """
                package lib;
                public class Caja {
                    public String valor;
                    public Caja(String valor) { this.valor = valor; }
                }
                """);
        escribir(raiz.resolve("lib/Contenedor.z"), """
                package lib;
                import lib.Caja.z;
                public class Contenedor {
                    public Caja crear() { return new Caja(null); }
                }
                """);

        ResultadoAnalisis resultado = new Controlador(new CargadorProyectoAST()).analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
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
