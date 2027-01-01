package org.giov.app;

import org.giov.project.CargadorProyectoAST;
import org.giov.intermediatecode.tac.Cuadrupla;
import org.junit.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ControladorTest {
    @Test
    public void analizaProyectoYDevuelveResultadosInmutables() throws Exception {
        Path directorio = Files.createTempDirectory("controlador-analisis-");
        Path archivo = directorio.resolve("programa.pig");
        Files.writeString(archivo, "VARIABILES> esto contador: numerus; MAIOR> FINIS;");

        try {
            ResultadoAnalisis resultado = new Controlador(new CargadorProyectoAST()).analizar(directorio);

            assertTrue(resultado.errores().isEmpty());
            assertFalse(resultado.filasTipos().isEmpty());
            assertTrue(resultado.filasSimbolos().stream()
                    .anyMatch(fila -> fila.nombre().equals("contador")));
            assertTrue(resultado.salidaRiscV().contains(".text"));
            assertThrows(UnsupportedOperationException.class,
                    () -> resultado.filasTipos().clear());
        } finally {
            Files.deleteIfExists(archivo);
            Files.deleteIfExists(directorio);
        }
    }

    @Test
    public void cadaAnalisisDescartaErroresYSimbolosDelAnalisisAnterior() throws Exception {
        Path directorio = Files.createTempDirectory("controlador-analisis-consecutivo-");
        Path archivo = directorio.resolve("programa.pig");
        Controlador controlador = new Controlador(new CargadorProyectoAST());

        try {
            Files.writeString(archivo, "VARIABILES> esto contador: faltante; MAIOR> FINIS;");
            ResultadoAnalisis primerResultado = controlador.analizar(directorio);

            assertFalse(primerResultado.errores().isEmpty());
            assertTrue(primerResultado.filasSimbolos().stream()
                    .anyMatch(fila -> fila.nombre().equals("contador")));

            Files.writeString(archivo, "VARIABILES> esto total: numerus; MAIOR> FINIS;");
            ResultadoAnalisis segundoResultado = controlador.analizar(directorio);

            assertTrue(segundoResultado.errores().toString(), segundoResultado.errores().isEmpty());
            assertFalse(segundoResultado.filasSimbolos().stream()
                    .anyMatch(fila -> fila.nombre().equals("contador")));
            assertTrue(segundoResultado.filasSimbolos().stream()
                    .anyMatch(fila -> fila.nombre().equals("total")));
        } finally {
            Files.deleteIfExists(archivo);
            Files.deleteIfExists(directorio);
        }
    }

    @Test
    public void generaCuadruplasSoloCuandoElAnalisisSemanticoEsValido() throws Exception {
        Path directorio = Files.createTempDirectory("controlador-cuadruplas-");
        Path archivo = directorio.resolve("programa.pig");
        Controlador controlador = new Controlador(new CargadorProyectoAST());

        try {
            Files.writeString(archivo,
                    "VARIABILES> esto contador: numerus; MAIOR> contador = 1 + 2; FINIS;");
            ResultadoAnalisis resultadoValido = controlador.analizar(directorio);

            assertTrue(resultadoValido.errores().toString(), resultadoValido.errores().isEmpty());
            assertTrue(resultadoValido.cuadruplas().contains(
                    new Cuadrupla("+", "1", "2", "t1")));
            assertThrows(UnsupportedOperationException.class,
                    () -> resultadoValido.cuadruplas().clear());

            Files.writeString(archivo,
                    "VARIABILES> esto contador: faltante; MAIOR> FINIS;");
            ResultadoAnalisis resultadoConErrores = controlador.analizar(directorio);

            assertFalse(resultadoConErrores.errores().isEmpty());
            assertTrue(resultadoConErrores.cuadruplas().isEmpty());
        } finally {
            Files.deleteIfExists(archivo);
            Files.deleteIfExists(directorio);
        }
    }

    @Test
    public void listaYAnalizaElArchivoPigSeleccionadoCuandoHayVarios() throws Exception {
        Path directorio = Files.createTempDirectory("controlador-varios-pig-");
        Path archivoA = directorio.resolve("a.pig");
        Path archivoB = directorio.resolve("b.pig");
        Controlador controlador = new Controlador(new CargadorProyectoAST());

        try {
            Files.writeString(archivoA, "VARIABILES> esto primero: numerus; MAIOR> FINIS;");
            Files.writeString(archivoB, "VARIABILES> esto segundo: numerus; MAIOR> FINIS;");

            List<Path> archivosPig = controlador.listarArchivosPig(directorio);
            assertEquals(List.of(archivoA.toAbsolutePath().normalize(),
                    archivoB.toAbsolutePath().normalize()), archivosPig);
            assertThrows(IOException.class, () -> controlador.analizar(directorio));

            ResultadoAnalisis resultado = controlador.analizar(directorio, archivoB);

            assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
            assertTrue(resultado.filasSimbolos().stream()
                    .anyMatch(fila -> fila.nombre().equals("segundo")));
            assertFalse(resultado.filasSimbolos().stream()
                    .anyMatch(fila -> fila.nombre().equals("primero")));
        } finally {
            Files.deleteIfExists(archivoA);
            Files.deleteIfExists(archivoB);
            Files.deleteIfExists(directorio);
        }
    }

    @Test
    public void propagaErrorCuandoElProyectoNoTieneArchivoPig() throws Exception {
        Path directorio = Files.createTempDirectory("controlador-sin-pig-");

        try {
            assertThrows(IOException.class,
                    () -> new Controlador(new CargadorProyectoAST()).analizar(directorio));
        } finally {
            Files.deleteIfExists(directorio);
        }
    }
}