package org.giov.semantico;

import org.giov.ast.NodoProyecto;
import org.giov.ast.nodos.declaraciones.NodoEstructuraOClase;
import org.giov.ast.nodos.declaraciones.NodoFuncion;
import org.giov.ast.nodos.declaraciones.NodoParametro;
import org.giov.core.CargadorProyectoAST;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.Arreglo;
import org.giov.tipos.Estructura;
import org.giov.tipos.TablaTipos;
import org.giov.tipos.Tipo;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FuncionYArregloTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    private NodoProyecto cargarYUsarPrincipal(String nombreY, String contenidoY,
                                              ErrorReporter errores) throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("principal.pig"), """
                import modelo.y;
                MAIOR>
                FINIS;
                """);
        Files.writeString(raiz.resolve("modelo.y"), contenidoY);
        return CargadorProyectoAST.cargar(raiz, errores);
    }

    private ColeccionContext analizar(NodoProyecto proyecto, ErrorReporter errores) {
        ColeccionContext ctx = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), errores);
        proyecto.recolectar(ctx);
        proyecto.analizarSemantica(ctx);
        return ctx;
    }

    @Test
    public void aceptaFuncionYConParametroArregloBucleYContinuar() throws IOException {
        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = cargarYUsarPrincipal("modelo.y", """
                %funciones
                definir funcion promediar([] entero notas, entero cantidad) -> flotante:
                    entero suma = 0
                    para (entero i = 0; i < cantidad; i++):
                        si (notas[i] < 0) entonces
                            continuar
                        suma = suma + notas[i]
                    retornar suma / cantidad
                """, errores);

        analizar(proyecto, errores);

        assertTrue(errores.getErrores().toString(), errores.getErrores().isEmpty());
    }

    @Test
    public void validaPasoPorValorYReferenciaFuncionesSinRetornoYArreglosAplanados()
            throws IOException {
        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = cargarYUsarPrincipal("modelo.y", """
                %estructuras
                estructura Punto:
                    entero x
                    entero matriz[2][3]
                    entero constante[2 + 3]
                %funciones
                definir funcion sinRetorno(entero valor):
                    entero copia = valor
                definir funcion sinParametros():
                    entero total = 0
                definir funcion usarReferencias({} Punto p, [] entero datos, entero n):
                    entero local[n]
                    entero primero = datos[0]
                """, errores);

        ColeccionContext ctx = analizar(proyecto, errores);

        assertTrue(errores.getErrores().toString(), errores.getErrores().isEmpty());
        Estructura punto = (Estructura) ctx.tablaTipos().get("Punto");
        Arreglo matriz = (Arreglo) punto.buscarCampo("matriz");
        assertEquals(List.of(2, 3), matriz.getDimensiones());
        assertEquals("int[2][3]", matriz.getNombre());
        assertEquals(24, matriz.size());
        Arreglo constante = (Arreglo) punto.buscarCampo("constante");
        assertEquals(List.of(5), constante.getDimensiones());

        NodoFuncion sinRetorno = buscarFuncion(proyecto, "sinRetorno");
        assertFalse(sinRetorno.getParametros().get(0).isReferencia());
        NodoFuncion sinParametros = buscarFuncion(proyecto, "sinParametros");
        assertTrue(sinParametros.getParametros().isEmpty());
        NodoFuncion usarReferencias = buscarFuncion(proyecto, "usarReferencias");
        NodoParametro puntoParam = usarReferencias.getParametros().get(0);
        NodoParametro datosParam = usarReferencias.getParametros().get(1);
        NodoParametro enteroParam = usarReferencias.getParametros().get(2);
        assertTrue(puntoParam.isReferencia());
        assertTrue(datosParam.isReferencia());
        assertFalse(enteroParam.isReferencia());
        assertTrue(datosParam.tipoResuelto(ctx) instanceof Arreglo);
        Tipo tipoPunto = puntoParam.tipoResuelto(ctx);
        assertTrue(tipoPunto instanceof Estructura);
    }

    @Test
    public void rechazaDimensionNoConstanteEnEstructura() throws IOException {
        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = cargarYUsarPrincipal("modelo.y", """
                %estructuras
                estructura Mala:
                    entero n
                    entero arreglo[n]
                """, errores);

        analizar(proyecto, errores);

        assertTrue(errores.getErrores().toString(),
                errores.getErrores().stream()
                        .anyMatch(e -> e.contains("expresión constante")));
    }

    @Test
    public void rechazaEstructuraPorValorYReferenciaQueNoEsEstructura() throws IOException {
        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = cargarYUsarPrincipal("modelo.y", """
                %estructuras
                estructura Punto:
                    entero x
                %funciones
                definir funcion porValor(Punto p):
                    entero valor = 0
                definir funcion refInvalida({} numerus e):
                    entero valor = 0
                """, errores);

        analizar(proyecto, errores);

        String todos = errores.getErrores().toString();
        assertTrue(todos, errores.getErrores().stream()
                .anyMatch(e -> e.contains("debe pasarse por referencia")));
        assertTrue(todos, errores.getErrores().stream()
                .anyMatch(e -> e.contains("solo se permite para estructuras")));
    }

    private NodoFuncion buscarFuncion(NodoProyecto proyecto, String nombre) {
        return proyecto.getFunciones().stream()
                .filter(f -> f.getNombre().equals(nombre))
                .findFirst()
                .orElseThrow();
    }
}
