package org.giov.backend.c;

import org.giov.intermediatecode.tac.Cuadrupla;
import org.junit.Test;
import org.junit.Assume;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class GeneradorCTest {
    @Test
    public void generaCParaElPipelinePrincipalYSePuedeInvocarMasDeUnaVez() {
        List<Cuadrupla> cuadruplas = List.of(
                new Cuadrupla("=", "10", null, "global$x$1"),
                new Cuadrupla("=", "global$x$1", null, "t1"),
                new Cuadrupla(">", "t1", "5", "t2"),
                new Cuadrupla("ifTrue", "t2", null, "L1"),
                new Cuadrupla("ifFalse", "0", null, "L2"),
                new Cuadrupla("goto", null, null, "L2"),
                new Cuadrupla("label", null, null, "L1"),
                new Cuadrupla("print", "t1", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("label", null, null, "L2")
        );
        GeneradorC generador = new GeneradorC(cuadruplas);

        String codigo = generador.traducir();

        assertTrue(codigo.contains("#include <stdio.h>"));
        assertTrue(codigo.contains("float stack[100000];"));
        assertTrue(codigo.contains("float heap[100000];"));
        assertTrue(codigo.contains("float t1, t2, d1"));
        assertTrue(codigo.contains("d1 = 0 + 0;"));
        assertTrue(codigo.contains("stack[(int)d1] = 10;"));
        assertTrue(codigo.contains("t1 = stack[(int)d2];"));
        assertTrue(codigo.contains("if (t2) goto L1;"));
        assertTrue(codigo.contains("if (!(0)) goto L2;"));
        assertTrue(codigo.contains("printf(\"%d\", (int)t1);"));
        assertTrue(codigo.contains("printf(\"%c\", 10);"));
        assertEquals(codigo, generador.traducir());
    }

    @Test
    public void representaCadenasYCaracteresConCodigosAsciiEnHeap() {
        GeneradorC generador = new GeneradorC(List.of(
                new Cuadrupla("print", "\"Hi\"", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("=", "\"OK\"", null, "global$mensaje$1"),
                new Cuadrupla("print", "global$mensaje$1", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("print", "'A'", null, null)
        ));

        String codigo = generador.traducir();

        assertTrue(codigo.contains("heap[(int)H] = 72;"));
        assertTrue(codigo.contains("heap[(int)H] = 105;"));
        assertTrue(codigo.contains("heap[(int)H] = 79;"));
        assertTrue(codigo.contains("heap[(int)H] = 75;"));
        assertTrue(codigo.contains("printf(\"%c\", (int)t"));
        assertTrue(codigo.contains("printf(\"%c\", (int)65);"));
        assertTrue(!codigo.contains("printf(\"%s\""));
        assertCompila(codigo);
        assertEjecuta(codigo, "Hi\nOK\nA");
    }

    @Test
    public void imprimeCadenasUnicodeYEscapesUnicodeCorrectamente() {
        String escapeEnie = "\\" + "u00f1";
        GeneradorC generador = new GeneradorC(List.of(
                new Cuadrupla("print", "\"España\"", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("print", "\"Espa" + escapeEnie + "a\"", null, null),
                new Cuadrupla("println", null, null, null)
        ));

        String codigo = generador.traducir();

        assertCompila(codigo);
        assertEjecuta(codigo, "España\nEspaña\n");
    }

    @Test
    public void imprimeBooleanosComoVerumOFalsus() {
        GeneradorC generador = new GeneradorC(List.of(
                new Cuadrupla("print", "true", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("print", "false", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("=", "true", null, "global$verdadero$1"),
                new Cuadrupla("print", "global$verdadero$1", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("=", "false", null, "global$falso$1"),
                new Cuadrupla("print", "global$falso$1", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("<", "1", "2", "t1"),
                new Cuadrupla("print", "t1", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("==", "1", "2", "t2"),
                new Cuadrupla("print", "t2", null, null),
                new Cuadrupla("println", null, null, null)
        ));

        String codigo = generador.traducir();

        assertCompila(codigo);
        assertEjecuta(codigo, "verum\nfalsus\nverum\nfalsus\nverum\nfalsus\n");
    }

    @Test
    public void concatenaCadenasEnTiempoDeEjecucion() {
        GeneradorC generador = new GeneradorC(List.of(
                new Cuadrupla("concat", "\"Hola\"", "\" mundo\"", "t1"),
                new Cuadrupla("print", "t1", null, null),
                new Cuadrupla("println", null, null, null)
        ));

        String codigo = generador.traducir();

        assertCompila(codigo);
        assertEjecuta(codigo, "Hola mundo\n");
    }

    @Test
    public void emiteCodigoDeEntradaParaCadaTipoDeDato() {
        GeneradorC generador = new GeneradorC(List.of(
                new Cuadrupla("SCAN_INT", null, null, "t1"),
                new Cuadrupla("SCAN_FLOAT", null, null, "t2"),
                new Cuadrupla("SCAN_CHAR", null, null, "t3"),
                new Cuadrupla("SCAN_TEXT", null, null, "t4")
        ));

        String codigo = generador.traducir();

        assertTrue(codigo.contains("int scan_int_tmp;"));
        assertTrue(codigo.contains("float scan_float_tmp;"));
        assertTrue(codigo.contains("char scan_char_tmp;"));
        assertTrue(codigo.contains("char scan_text_tmp[4096];"));
        assertTrue(codigo.contains("scanf(\"%d\", &scan_int_tmp);"));
        assertTrue(codigo.contains("scanf(\"%f\", &scan_float_tmp);"));
        assertTrue(codigo.contains("scanf(\" %c\", &scan_char_tmp);"));
        assertTrue(codigo.contains("scanf(\"%4095s\", scan_text_tmp);"));
        assertTrue(codigo.contains("SCAN_TEXTO_INICIO_"));
        assertCompila(codigo);
    }

    @Test
    public void emiteDivisionEnteraModuloYConversionNumerica() {
        GeneradorC generador = new GeneradorC(List.of(
                new Cuadrupla("/", "9", "2", "t1"),
                new Cuadrupla("%", "9", "2", "t2"),
                new Cuadrupla("convert", "t1", "double", "t3"),
                new Cuadrupla("print", "t1", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("print", "t2", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("print", "t3", null, null),
                new Cuadrupla("println", null, null, null)
        ));

        String codigo = generador.traducir();

        assertCompila(codigo);
        assertEjecuta(codigo, "4\n1\n4\n");
    }

    @Test
    public void emiteFuncionesComoEtiquetasDentroDeMain() {
        GeneradorC generador = new GeneradorC(List.of(
                new Cuadrupla("func_begin", "suma", null, null),
                new Cuadrupla("return", "3", null, null),
                new Cuadrupla("func_end", "suma", null, null)
        ));

        String codigo = generador.traducir();

        assertTrue(codigo.contains("int main() {"));
        assertTrue(codigo.contains("suma:;"));
        assertTrue(codigo.contains("stack[(int)P] = 3;"));
        assertTrue(codigo.contains("goto suma_fin;"));
        assertTrue(!codigo.contains("float suma()"));
        assertEquals(1, codigo.split("int main\\(\\) \\{", -1).length - 1);
    }

    @Test
    public void llamaLaMismaFuncionConDistintosArgumentosYRetornosEtiquetados() {
        GeneradorC generador = new GeneradorC(List.of(
                new Cuadrupla("func_begin", "suma_int_int", null, null),
                new Cuadrupla("param_decl", "0", "suma_int_int$a$1", null),
                new Cuadrupla("param_decl", "1", "suma_int_int$b$2", null),
                new Cuadrupla("+", "suma_int_int$a$1", "suma_int_int$b$2", "t1"),
                new Cuadrupla("return", "t1", null, null),
                new Cuadrupla("func_end", "suma_int_int", null, null),
                new Cuadrupla("func_begin", "main", null, null),
                new Cuadrupla("=", "4", null, "main$x$1"),
                new Cuadrupla("arg", "0", "main$x$1", null),
                new Cuadrupla("arg", "1", "5", null),
                new Cuadrupla("call", "suma", "2", "t2"),
                new Cuadrupla("=", "t2", null, "main$z$2"),
                new Cuadrupla("arg", "0", "main$z$2", null),
                new Cuadrupla("arg", "1", "10", null),
                new Cuadrupla("call", "suma", "2", "t3"),
                new Cuadrupla("=", "t3", null, "main$w$3"),
                new Cuadrupla("print", "main$z$2", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("print", "main$w$3", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("func_end", "main", null, null)
        ));

        String codigo = generador.traducir();

        assertTrue(codigo.contains("stack[(int)(d"));
        assertTrue(codigo.contains(" + 2)] ="));
        assertTrue(codigo.contains("if (t"));
        assertTrue(codigo.contains("goto R1;"));
        assertTrue(codigo.contains("goto R2;"));
        assertEquals(1, codigo.split("int main\\(\\) \\{", -1).length - 1);
        assertCompila(codigo);
        assertEjecuta(codigo, "9\n19\n");
    }

    @Test
    public void conservaLosTemporalesDeCadaMarcoEnLlamadasRecursivas() {
        List<Cuadrupla> cuadruplas = List.of(
                new Cuadrupla("func_begin", "factorial", null, null),
                new Cuadrupla("param_decl", "0", "factorial$n$1", null),
                new Cuadrupla("<=", "factorial$n$1", "1", "t1"),
                new Cuadrupla("ifTrue", "t1", null, "L1"),
                new Cuadrupla("-", "factorial$n$1", "1", "t2"),
                new Cuadrupla("arg", "0", "t2", null),
                new Cuadrupla("call", "factorial", "1", "t3"),
                new Cuadrupla("*", "factorial$n$1", "t3", "t4"),
                new Cuadrupla("return", "t4", null, null),
                new Cuadrupla("label", null, null, "L1"),
                new Cuadrupla("return", "1", null, null),
                new Cuadrupla("func_end", "factorial", null, null),
                new Cuadrupla("func_begin", "main", null, null),
                new Cuadrupla("arg", "0", "5", null),
                new Cuadrupla("call", "factorial", "1", "t5"),
                new Cuadrupla("print", "t5", null, null),
                new Cuadrupla("println", null, null, null),
                new Cuadrupla("func_end", "main", null, null)
        );
        GeneradorC generador = new GeneradorC(cuadruplas);

        String codigo = generador.traducir();

        assertTrue(codigo.contains("stack[(int)(P + "));
        assertCompila(codigo);
        assertEjecuta(codigo, "120\n");
    }

    @Test
    public void generaReservasYAccesosDeArregloUsandoHeap() {
        GeneradorC generador = new GeneradorC(List.of(
                new Cuadrupla("arg", "0", "2", null),
                new Cuadrupla("arg", "1", "3", null),
                new Cuadrupla("new_array", "int", "2", "t1"),
                new Cuadrupla("new_array_init", "2", null, "t2"),
                new Cuadrupla("index_addr", "t2", "0", "t3"),
                new Cuadrupla("store", "4", null, "t3"),
                new Cuadrupla("load_index", "t2", "0", "t4"),
                new Cuadrupla("print", "t4", null, null)
        ));

        String codigo = generador.traducir();

        assertTrue(codigo.contains("H = H + (d"));
        assertTrue(codigo.contains("heap[(int)t3] = 4;"));
        assertTrue(codigo.contains("t4 = heap[(int)(t2 + 0)];"));
        assertCompila(codigo);
    }

    private void assertCompila(String codigo) {
        Process proceso;
        try {
            proceso = new ProcessBuilder("gcc", "-x", "c", "-fsyntax-only", "-")
                    .redirectErrorStream(true).start();
        } catch (IOException e) {
            Assume.assumeNoException("gcc no está disponible", e);
            return;
        }

        try {
            proceso.getOutputStream().write(codigo.getBytes(StandardCharsets.UTF_8));
            proceso.getOutputStream().close();
            String salida = new String(proceso.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertEquals(salida, 0, proceso.waitFor());
        } catch (IOException e) {
            throw new AssertionError("No se pudo enviar el C generado a gcc", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Se interrumpió la compilación del C generado", e);
        }
    }

    private void assertEjecuta(String codigo, String salidaEsperada) {
        Path ejecutable;
        try {
            ejecutable = Files.createTempFile("generador-c-", ".out");
        } catch (IOException e) {
            throw new AssertionError("No se pudo crear el ejecutable temporal", e);
        }

        try {
            Process compilador;
            try {
                compilador = new ProcessBuilder("gcc", "-x", "c", "-o", ejecutable.toString(), "-")
                        .redirectErrorStream(true).start();
            } catch (IOException e) {
                Assume.assumeNoException("gcc no está disponible", e);
                return;
            }
            compilador.getOutputStream().write(codigo.getBytes(StandardCharsets.UTF_8));
            compilador.getOutputStream().close();
            String error = new String(compilador.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertEquals(error, 0, compilador.waitFor());

            Process programa = new ProcessBuilder(ejecutable.toString()).redirectErrorStream(true).start();
            String salida = new String(programa.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertEquals(0, programa.waitFor());
            assertEquals(salidaEsperada, salida);
        } catch (IOException e) {
            throw new AssertionError("No se pudo compilar o ejecutar el C generado", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Se interrumpió la ejecución del C generado", e);
        } finally {
            try {
                Files.deleteIfExists(ejecutable);
            } catch (IOException ignored) {
                // El archivo temporal no debe afectar el resultado del test.
            }
        }
    }
}