package org.giov.project;

import org.giov.app.Controlador;
import org.giov.frontend.semantic.ErrorReporter;
import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertTrue;

public class DiagnosticoSintacticoTest {
    @Test
    public void informaTokenEncontradoYEsperadoEnErrorSintactico() throws Exception {
        Path directorio = Files.createTempDirectory("cargador-error-sintactico-");
        Path archivo = directorio.resolve("programa.pig");
        Files.writeString(archivo, "VARIABILES> esto contador numerus; MAIOR> FINIS;");
        ErrorReporter errores = new ErrorReporter();

        try {
            new CargadorProyectoAST().cargar(directorio, errores);

            assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                    .anyMatch(error -> error.contains("Error sintáctico: falta «:» antes de «numerus».")));
        } finally {
            Files.deleteIfExists(archivo);
            Files.deleteIfExists(directorio);
        }
    }

    @Test
    public void informaCuandoElArchivoTerminaAntesDeIniciarElPrograma() throws Exception {
        Path directorio = Files.createTempDirectory("cargador-fin-archivo-");
        Path archivo = directorio.resolve("programa.pig");
        Files.writeString(archivo, "");

        try {
            var resultado = new Controlador(new CargadorProyectoAST()).analizar(directorio);

            assertTrue(resultado.errores().toString(), resultado.errores().stream()
                    .anyMatch(error -> error.contains("Error sintáctico: se encontró el fin del archivo; se esperaba")
                            && error.contains("«import»")
                            && error.contains("«MAIOR>»")));
        } finally {
            Files.deleteIfExists(archivo);
            Files.deleteIfExists(directorio);
        }
    }
}