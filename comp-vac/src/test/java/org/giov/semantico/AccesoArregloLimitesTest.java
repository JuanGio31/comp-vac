package org.giov.semantico;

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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AccesoArregloLimitesTest {
    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void reportaIndiceIgualAlTamanoDelArreglo() throws Exception {
        ResultadoAnalisis resultado = analizar("valores[4]");

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("IndexPointerException")));
    }

    @Test
    public void permiteAccederAlUltimoIndiceValido() throws Exception {
        ResultadoAnalisis resultado = analizar("valores[3]");

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void detectaIndicesFueraDeRangoEnExpresionesConstantes() throws Exception {
        ResultadoAnalisis resultado = analizar("valores[2 + 2]");

        assertFalse(resultado.errores().toString(), resultado.errores().isEmpty());
        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("IndexPointerException")));
    }

    @Test
    public void reportaIndicesNegativos() throws Exception {
        ResultadoAnalisis resultado = analizar("valores[-1]");

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("IndexPointerException")));
    }

    @Test
    public void permiteIndicesQueSeDeterminanEnEjecucion() throws Exception {
        ResultadoAnalisis resultado = analizar("valores[indice]", "esto indice: numerus; ");

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void conservaChequeoEn3cdPeroNoLoGeneraEnRuntimeC() throws Exception {
        ResultadoAnalisis resultado = analizar("indice = 4; valores[indice]", "esto indice: numerus; ");

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
        assertTrue(resultado.c3d(), resultado.c3d().contains("check_index"));
        assertFalse(resultado.c3d(), resultado.c3d().contains("Error C3D: operación no soportada: check_index"));
        assertFalse(resultado.salidaC(), resultado.salidaC().contains("IndexPointerException"));
        assertFalse(resultado.salidaC(), resultado.salidaC().contains("EXIT_FAILURE"));
    }

    @Test
    public void permiteIndiceDinamicoValidoEnTiempoDeEjecucion() throws Exception {
        ResultadoAnalisis resultado = analizar("indice = 3; valores[indice]", "esto indice: numerus; ");

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
        Ejecucion ejecucion = ejecutar(resultado.salidaC());

        assertEquals(ejecucion.salida(), 0, ejecucion.codigo());
    }

    @Test
    public void usaLaDimensionGuardadaAlReservarArregloDinamico() throws Exception {
        ResultadoAnalisis resultado = analizarFuente("""
                VARIABILES>
                    esto tamano: numerus;
                    esto indice: numerus;
                MAIOR>
                    tamano = 4;
                    series valores[tamano]: numerus;
                    tamano = 1;
                    indice = 3;
                    valores[indice];
                FINIS;
                """);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
        Ejecucion ejecucion = ejecutar(resultado.salidaC());

        assertEquals(ejecucion.salida(), 0, ejecucion.codigo());
    }

    private ResultadoAnalisis analizar(String acceso) throws Exception {
        return analizar(acceso, "");
    }

    private ResultadoAnalisis analizar(String acceso, String variablesAdicionales) throws Exception {
        return analizarPrograma("series valores[4]: numerus; " + variablesAdicionales, acceso);
    }

    private ResultadoAnalisis analizarPrograma(String declaraciones, String acceso) throws Exception {
        return analizarFuente("VARIABILES> " + declaraciones + "MAIOR> " + acceso + "; FINIS;");
    }

    private ResultadoAnalisis analizarFuente(String fuente) throws Exception {
        Path archivo = carpetaTemporal.getRoot().toPath().resolve("programa.pig");
        Files.writeString(archivo, fuente);
        return new Controlador(new CargadorProyectoAST()).analizar(archivo.getParent());
    }

    private Ejecucion ejecutar(String codigo) throws Exception {
        Path ejecutable = carpetaTemporal.getRoot().toPath().resolve("programa");
        Process compilador;
        try {
            compilador = new ProcessBuilder("gcc", "-x", "c", "-o", ejecutable.toString(), "-")
                    .redirectErrorStream(true).start();
        } catch (IOException e) {
            Assume.assumeNoException("gcc no está disponible", e);
            return null;
        }

        compilador.getOutputStream().write(codigo.getBytes(StandardCharsets.UTF_8));
        compilador.getOutputStream().close();
        String errorCompilacion = new String(compilador.getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);
        assertEquals(errorCompilacion, 0, compilador.waitFor());

        Process programa = new ProcessBuilder(ejecutable.toString()).redirectErrorStream(true).start();
        String salida = new String(programa.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Ejecucion(programa.waitFor(), salida);
    }

    private record Ejecucion(int codigo, String salida) {
    }
}