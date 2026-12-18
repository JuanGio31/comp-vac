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
import java.util.Map;

import static org.junit.Assert.assertTrue;

public class PolimorfismoZTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void aceptaOverrideDeMetodoHeredado() throws IOException {
        ErrorReporter errores = analizar(Map.of(
                "impresoras/Impresora.z", """
                        class Impresora {
                            public void imprimir() {
                                println("Imprimiendo documento genérico...");
                            }
                        }
                        """,
                "impresoras/ImpresoraExcel.z", """
                        class ImpresoraExcel extends Impresora {
                            @Override
                            public void imprimir() {
                                println("Imprimiendo hojas de cálculo en formato tabular...");
                            }
                        }
                        """
        ));

        assertTrue(errores.getErrores().toString(), errores.getErrores().isEmpty());
    }

    @Test
    public void thisPermiteAccederAMiembrosYRepresentaLaInstanciaActual() throws IOException {
        ErrorReporter errores = analizar(Map.of(
                "impresoras/Impresora.z", """
                        class Impresora {
                            private int cantidad;

                            public int imprimir() {
                                this.cantidad = this.siguiente();
                                return this.cantidad;
                            }

                            private int siguiente() {
                                return this.cantidad + 1;
                            }

                            public Impresora actual() {
                                return this;
                            }
                        }
                        """
        ));

        assertTrue(errores.getErrores().toString(), errores.getErrores().isEmpty());
    }

    @Test
    public void rechazaOverrideSinMetodoHeredadoCompatible() throws IOException {
        ErrorReporter errores = analizar(Map.of(
                "impresoras/Impresora.z", """
                        class Impresora {
                            public void imprimir() {}
                        }
                        """,
                "impresoras/ImpresoraExcel.z", """
                        class ImpresoraExcel extends Impresora {
                            @Override
                            public void imprimir(int copias) {}
                        }
                        """
        ));

        assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                .anyMatch(error -> error.contains("@Override") && error.contains("imprimir")));
    }

    private ErrorReporter analizar(Map<String, String> fuentes) throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        String imports = fuentes.keySet().stream()
                .map(ruta -> "import " + ruta.replace('/', '.') + ";")
                .reduce("", (acumulado, actual) -> acumulado + actual + "\n");
        Files.writeString(raiz.resolve("principal.pig"), imports + "MAIOR>\nFINIS;\n");
        for (Map.Entry<String, String> fuente : fuentes.entrySet()) {
            Path archivo = raiz.resolve(fuente.getKey());
            Files.createDirectories(archivo.getParent());
            Files.writeString(archivo, fuente.getValue());
        }

        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = CargadorProyectoAST.cargar(raiz, errores);
        ColeccionContext contexto = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), errores);
        proyecto.recolectar(contexto);
        proyecto.analizarSemantica(contexto);
        return errores;
    }
}