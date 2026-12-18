package org.giov.semantico;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoProyecto;
import org.giov.ast.nodos.expresiones.NodoAcceso;
import org.giov.core.CargadorProyectoAST;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.Arreglo;
import org.giov.tipos.TablaTipos;
import org.giov.tipos.Tipo;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ArreglosIndexacionTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void resuelveTipoDeIndicesEnArreglosYAnidadosEnY() throws IOException {
        Analisis analisis = analizar("modelo.y", """
                %funciones
                definir funcion revisar():
                    entero vector[4]
                    entero matriz[2][3]
                    imprimir(vector[0])
                    imprimir(matriz[0])
                    imprimir(matriz[0][0])
                """);

        assertTrue(analisis.contexto().errores().getErrores().toString(),
                analisis.contexto().errores().getErrores().isEmpty());
        assertTiposDeAccesoIndexado(analisis);
    }

    @Test
    public void resuelveTipoDeIndicesEnArreglosYAnidadosEnZ() throws IOException {
        Analisis analisis = analizar("arreglos.z", """
                class Arreglos {
                    public void revisar() {
                        int[] vector = new int[4];
                        int[][] matriz = new int[2][3];
                        println(vector[0]);
                        println(matriz[0]);
                        println(matriz[0][0]);
                    }
                }
                """);

        assertTrue(analisis.contexto().errores().getErrores().toString(),
                analisis.contexto().errores().getErrores().isEmpty());
        assertTiposDeAccesoIndexado(analisis);
    }

    @Test
    public void rechazaIndiceNoEnteroEnY() throws IOException {
        Analisis analisis = analizar("modelo.y", """
                %funciones
                definir funcion revisar():
                    entero vector[4]
                    imprimir(vector[verdadero])
                """);

        assertTrue(analisis.contexto().errores().getErrores().toString(),
                analisis.contexto().errores().getErrores().stream()
                        .anyMatch(error -> error.contains("índice de arreglo")));
    }

    @Test
    public void rechazaIndiceNoEnteroEnZ() throws IOException {
        Analisis analisis = analizar("arreglos.z", """
                class Arreglos {
                    public void revisar() {
                        int[] vector = new int[4];
                        println(vector[true]);
                    }
                }
                """);

        assertTrue(analisis.contexto().errores().getErrores().toString(),
                analisis.contexto().errores().getErrores().stream()
                        .anyMatch(error -> error.contains("índice de arreglo")));
    }

    private Analisis analizar(String archivoImportado, String codigo) throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("principal.pig"), """
                import %s;
                MAIOR>
                FINIS;
                """.formatted(archivoImportado));
        Files.writeString(raiz.resolve(archivoImportado), codigo);

        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = CargadorProyectoAST.cargar(raiz, errores);
        ColeccionContext contexto = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), errores);
        proyecto.recolectar(contexto);
        proyecto.analizarSemantica(contexto);
        return new Analisis(proyecto, contexto);
    }

    private void assertTiposDeAccesoIndexado(Analisis analisis) {
        List<Tipo> tipos = tiposDeAccesosRaiz(analisis.proyecto(), analisis.contexto());

        assertEquals(3, tipos.size());
        assertEquals("int", tipos.get(0).getNombre());
        assertTrue(tipos.get(1) instanceof Arreglo);
        Arreglo fila = (Arreglo) tipos.get(1);
        assertEquals(1, fila.getDimensiones().size());
        assertEquals("int", fila.getTipoElemento().getNombre());
        assertEquals("int", tipos.get(2).getNombre());
    }

    private List<Tipo> tiposDeAccesosRaiz(NodoAST nodo, ColeccionContext contexto) {
        List<Tipo> tipos = new ArrayList<>();
        recolectarTiposDeAccesos(nodo, contexto, false, tipos);
        return tipos;
    }

    private void recolectarTiposDeAccesos(NodoAST nodo, ColeccionContext contexto,
                                          boolean padreEsAcceso, List<Tipo> tipos) {
        boolean esAcceso = nodo instanceof NodoAcceso;
        if (esAcceso && !padreEsAcceso) tipos.add(contexto.getTipo(nodo));
        for (NodoAST hijo : nodo.hijos()) {
            recolectarTiposDeAccesos(hijo, contexto, esAcceso, tipos);
        }
    }

    private record Analisis(NodoProyecto proyecto, ColeccionContext contexto) {
    }
}