package org.giov.semantico;

import org.giov.ast.NodoProyecto;
import org.giov.ast.nodos.declaraciones.NodoDeclaracionVar;
import org.giov.ast.nodos.declaraciones.NodoEstructuraOClase;
import org.giov.ast.nodos.declaraciones.NodoFuncion;
import org.giov.ast.nodos.declaraciones.NodoParametro;
import org.giov.sym.CategoriaSym;
import org.giov.sym.Scope;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.Arreglo;
import org.giov.tipos.Estructura;
import org.giov.tipos.TablaTipos;
import org.giov.utils.Posicion;
import org.junit.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class RecolectarASTTest {

    @Test
    public void recolectaTiposVariablesYFuncionesDelProyecto() {
        ColeccionContext contexto = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), new ErrorReporter());
        NodoProyecto proyecto = new NodoProyecto();
        NodoDeclaracionVar campo = new NodoDeclaracionVar(
                new Posicion(1, 1), "int", "edad", List.of(), null);
        NodoDeclaracionVar campoTipoPosterior = new NodoDeclaracionVar(
                new Posicion(1, 10), "Direccion", "direccion", List.of(), null);
        proyecto.getTipos().add(new NodoEstructuraOClase(
                new Posicion(1, 1), "Persona", false,
                List.of(campo, campoTipoPosterior), List.of(), List.of()));
        proyecto.getTipos().add(new NodoEstructuraOClase(
                new Posicion(2, 1), "Direccion", false, List.of(), List.of(), List.of()));
        proyecto.getVariablesGlobales().add(new NodoDeclaracionVar(
                new Posicion(3, 1), "String", "nombre", List.of(), null));
        proyecto.getVariablesGlobales().add(new NodoDeclaracionVar(
                new Posicion(3, 10), "int", "elementos", Collections.singletonList(null), null));
        NodoDeclaracionVar variableLocal = new NodoDeclaracionVar(
                new Posicion(4, 1), "double", "temporal", List.of(), null);
        proyecto.getFunciones().add(new NodoFuncion(
                new Posicion(4, 1), "buscar", "bool",
                List.of(new NodoParametro(new Posicion(4, 10), "int", "id", false)),
                List.of(variableLocal)));
        proyecto.setFuncionMain(new NodoFuncion(
                new Posicion(5, 1), "main", "void", List.of(), List.of()));

        proyecto.recolectar(contexto);

        assertTrue(contexto.tablaTipos().get("Persona") instanceof Estructura);
        Estructura persona = (Estructura) contexto.tablaTipos().get("Persona");
        assertEquals(contexto.tablaTipos().get("int"), persona.buscarCampo("edad"));
        assertEquals(contexto.tablaTipos().get("Direccion"), persona.buscarCampo("direccion"));
        assertEquals("String", contexto.tablaSimbolos().getScopeGlobal().simbolos().get("nombre").getTipo().getNombre());
        Arreglo elementos = (Arreglo) contexto.tablaSimbolos().getScopeGlobal()
                .simbolos().get("elementos").getTipo();
        assertEquals(List.of(0), elementos.getDimensiones());
        assertEquals(CategoriaSym.FUNCION,
                contexto.tablaSimbolos().getScopeGlobal().simbolos().get("buscar").getCategoria());
        assertEquals(contexto.tablaTipos().get("int"),
                contexto.tablaSimbolos().getScopeGlobal().simbolos().get("buscar").getTiposParametros().get(0));
        assertNotNull(contexto.tablaSimbolos().getScopeGlobal().simbolos().get("main"));
        assertTrue(contexto.tablaSimbolos().getScopeActual().esGlobal());
    }
}