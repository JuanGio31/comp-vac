package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.ri.cuadrupla.GeneradorInicializador;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ResolutorInicializador;
import org.giov.tipos.compuestos.Arreglo;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.List;

public class NodoInitArreglo extends NodoExpresion {
    private final List<NodoExpresion> elementos;

    public NodoInitArreglo(Posicion posicion, List<NodoExpresion> elementos) {
        super(posicion);
        this.elementos = listaInmutable(elementos);
    }

    public List<NodoExpresion> getElementos() {
        return elementos;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        return ResolutorInicializador.analizar(ctx, this);
    }

    public Tipo validarContra(ColeccionContext ctx, Tipo tipoEsperado) {
        return ResolutorInicializador.validarContra(ctx, this, tipoEsperado);
    }

    @Override
    public List<NodoAST> hijos() {
        return List.copyOf(elementos);
    }

    @Override
    public String generarExpresion(GeneradorCuadruplas generador) {
        return GeneradorInicializador.generarExpresion(generador, this);
    }

    /**
     * Escribe los elementos de un inicializador directamente sobre la base
     * aplanada del arreglo destino, usando asignaciones clásicas base[offset].
     */
    public void inicializarEnArreglo(GeneradorCuadruplas generador, String base, Arreglo arreglo) {
        GeneradorInicializador.inicializarEnArreglo(generador, this, base, arreglo);
    }
}
