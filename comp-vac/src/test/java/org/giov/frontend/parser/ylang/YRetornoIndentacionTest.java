package org.giov.frontend.parser.ylang;

import org.giov.app.Controlador;
import org.giov.app.ResultadoAnalisis;
import org.giov.project.CargadorProyectoAST;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class YRetornoIndentacionTest {
    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void reportaCodigoInalcanzableLuegoDeRetornarEnLaMismaFuncion() throws Exception {
        Path raiz = proyectoY("""
                %funciones
                definir calcular() -> entero:
                    retornar 1
                    imprimir(2)
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("Código inalcanzable después de retornar")));
        assertTrue(resultado.cuadruplas().isEmpty());
        assertTrue(resultado.salidaC().isEmpty());
    }

    @Test
    public void reportaCodigoInalcanzableDentroDeUnaRamaIndentada() throws Exception {
        Path raiz = proyectoY("""
                %funciones
                definir calcular(entero x) -> entero:
                    si (x > 0) entonces
                        retornar 1
                        imprimir(2)
                    retornar 0
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("Código inalcanzable después de retornar")));
    }

    @Test
    public void permiteCodigoTrasUnRetornoCondicionalYLaSiguienteFuncion() throws Exception {
        Path raiz = proyectoY("""
                %funciones
                definir calcular(entero x) -> entero:
                    si (x > 0) entonces
                        retornar 1
                    retornar 0
                definir siguiente() -> entero:
                    retornar 2
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
        assertFalse(resultado.cuadruplas().isEmpty());
    }

    @Test
    public void aceptaFuncionCuandoTodasLasRamasSiSinoYContrarioRetornan() throws Exception {
        Path raiz = proyectoY("""
                %funciones
                definir calcular(entero x) -> entero:
                    si (x > 0) entonces
                        retornar 1
                    sino (x < 0) entonces
                        retornar -1
                    contrario
                        retornar 0
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void rechazaFuncionSiUnaRamaSinoNoRetornaYNoHayRetornoPosterior() throws Exception {
        Path raiz = proyectoY("""
                %funciones
                definir calcular(entero x) -> entero:
                    si (x > 0) entonces
                        retornar 1
                    sino (x < 0) entonces
                        imprimir(2)
                    contrario
                        retornar 0
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains("no retorna un valor en todos los caminos")));
        assertTrue(resultado.cuadruplas().isEmpty());
        assertTrue(resultado.salidaC().isEmpty());
    }

    private Path proyectoY(String moduloY) throws Exception {
        Path raiz = carpetaTemporal.newFolder().toPath();
        Files.writeString(raiz.resolve("programa.pig"),
                "import lib.Modulo.y;\nMAIOR> FINIS;\n");
        Path modulo = raiz.resolve("lib/Modulo.y");
        Files.createDirectories(modulo.getParent());
        Files.writeString(modulo, moduloY);
        return raiz;
    }

    private ResultadoAnalisis analizar(Path raiz) throws Exception {
        return new Controlador(new CargadorProyectoAST()).analizar(raiz);
    }
}
