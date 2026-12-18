package org.giov.semantico;

import org.giov.ast.NodoProyecto;
import org.giov.core.CargadorProyectoAST;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.TablaTipos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertTrue;

public class SobrecargaZTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    private ColeccionContext analizar(Path raiz, ErrorReporter errores) throws IOException {
        NodoProyecto proyecto = CargadorProyectoAST.cargar(raiz, errores);
        ColeccionContext ctx = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), errores);
        proyecto.recolectar(ctx);
        proyecto.analizarSemantica(ctx);
        return ctx;
    }

    @Test
    public void permiteSobrecargaDeMetodosYConstructoresEnZ() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("Calc.z"), """
                class Calc {
                    public int valor;
                    public Calc() {
                        valor = 0;
                    }
                    public Calc(int v) {
                        valor = v;
                    }
                    public int sumar(int a, int b) {
                        return a + b;
                    }
                    public double sumar(double a, double b) {
                        return a + b;
                    }
                    public int sumar(int a) {
                        return sumar(a, valor);
                    }
                    public double sumar(double a) {
                        return sumar(a, valor);
                    }
                }
                """);
        Files.writeString(raiz.resolve("principal.pig"), """
                import Calc.z;
                MAIOR>
                esto c: novus Calc();
                esto c2: novus Calc(10);
                esto i: numerus c.sumar(1, 2);
                esto d: decimalis c.sumar(1.5, 2.5);
                esto j: numerus c2.sumar(3);
                esto k: decimalis c2.sumar(2.5);
                >> i;
                >> d;
                >> j;
                >> k;
                FINIS;
                """);
        ErrorReporter errores = new ErrorReporter();

        analizar(raiz, errores);

        assertTrue(errores.getErrores().toString(), errores.getErrores().isEmpty());
    }

    @Test
    public void reportaMetodosDuplicadosConLaMismaFirma() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("Mala.z"), """
                class Mala {
                    public int f(int a) {
                        return a;
                    }
                    public int f(int b) {
                        return b;
                    }
                }
                """);
        Files.writeString(raiz.resolve("principal.pig"), """
                import Mala.z;
                MAIOR>
                FINIS;
                """);
        ErrorReporter errores = new ErrorReporter();

        analizar(raiz, errores);

        assertTrue(errores.getErrores().toString(),
                errores.getErrores().stream().anyMatch(e -> e.contains("Símbolo duplicado: f")));
    }
}
