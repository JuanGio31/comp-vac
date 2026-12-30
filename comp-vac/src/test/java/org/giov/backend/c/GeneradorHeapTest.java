package org.giov.backend.c;

import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.semantic.ErrorReporter;
import org.giov.intermediatecode.tac.Cuadrupla;
import org.giov.frontend.symbols.tabla.TablaSimbolos;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.CategoriaTipo;
import org.giov.frontend.types.compuestos.Clase;
import org.giov.frontend.types.TablaTipos;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class GeneradorHeapTest {

    @Test
    public void calculaTamanoDeTipoCompuestoConNombreCalificado() {
        TablaTipos tablaTipos = new TablaTipos();
        tablaTipos.registrarClase(new Clase("Caja", CategoriaTipo.CLASE,
                Map.of("primero", tablaTipos.get("int"), "segundo", tablaTipos.get("int")),
                "paquete"));
        ColeccionContext contexto = new ColeccionContext(
                tablaTipos, new TablaSimbolos(), new ErrorReporter());
        GeneradorHeap heap = new GeneradorHeap(List.of(), contexto);

        assertEquals(2, heap.sizeOf("Caja"));
        assertEquals(2, heap.sizeOf("paquete.Caja"));
    }

    @Test
    public void fallaExplicitamenteCuandoNoPuedeResolverElTipoCompuesto() {
        GeneradorHeap heap = new GeneradorHeap(List.of(), (ColeccionContext) null);

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class, () -> heap.sizeOf("Desconocida"));

        assertTrue(error.getMessage().contains("Desconocida"));
    }

    @Test
    public void rechazaArreglosComoTipoParaCalcularTamanoDeObjeto() {
        TablaTipos tablaTipos = new TablaTipos();
        tablaTipos.registrarArreglo(new Arreglo(tablaTipos.get("int"), List.of(3)));
        ColeccionContext contexto = new ColeccionContext(
                tablaTipos, new TablaSimbolos(), new ErrorReporter());
        GeneradorHeap heap = new GeneradorHeap(List.of(), contexto);

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class, () -> heap.sizeOf("int[3]"));

        assertTrue(error.getMessage().contains("no es un tipo compuesto"));
    }

    @Test
    public void permiteReservasDinamicasDeArreglosConTipoElementoPrimitivo() {
        GeneradorHeap heap = new GeneradorHeap(
                List.of(new Cuadrupla("new", "int", "t0", "t1")),
                (ColeccionContext) null);

        assertEquals("t1", heap.getBlocks().get(0).target);
    }
}