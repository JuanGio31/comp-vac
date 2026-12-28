package org.giov.ri.c;

import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ErrorReporter;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.CategoriaTipo;
import org.giov.tipos.Clase;
import org.giov.tipos.TablaTipos;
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
}