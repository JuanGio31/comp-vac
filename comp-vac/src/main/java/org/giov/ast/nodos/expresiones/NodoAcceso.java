package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ri.cuadrupla.GeneradorAcceso;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ResolutorAcceso;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class NodoAcceso extends NodoExpresion {

    private final FormaAcceso forma;
    private final NodoExpresion base;
    private final String nombreMiembro;
    private final List<NodoExpresion> indices;
    private final List<NodoExpresion> argsLlamada;

    private NodoAcceso(Posicion posicion, FormaAcceso forma, NodoExpresion base,
                       String nombreMiembro, List<NodoExpresion> indices,
                       List<NodoExpresion> argsLlamada) {
        super(posicion);
        this.forma = Objects.requireNonNull(forma);
        this.base = base;
        this.nombreMiembro = nombreMiembro;
        this.indices = listaInmutable(indices);
        this.argsLlamada = listaInmutable(argsLlamada);
        validarForma();
    }

    public static NodoAcceso identificador(Posicion posicion, String nombre) {
        return new NodoAcceso(posicion, FormaAcceso.IDENTIFICADOR, null, nombre, null, null);
    }

    public static NodoAcceso llamadaGlobal(Posicion posicion, String nombre,
                                           List<NodoExpresion> argumentos) {
        return new NodoAcceso(posicion, FormaAcceso.LLAMADA_GLOBAL, null, nombre, null, argumentos);
    }

    public static NodoAcceso miembro(Posicion posicion, NodoExpresion base, String nombre) {
        return new NodoAcceso(posicion, FormaAcceso.MIEMBRO, base, nombre, null, null);
    }

    public static NodoAcceso indice(Posicion posicion, NodoExpresion base, NodoExpresion indice) {
        return new NodoAcceso(posicion, FormaAcceso.INDICE, base, null, List.of(indice), null);
    }

    public static NodoAcceso llamadaEncadenada(Posicion posicion, NodoExpresion objetivo,
                                               List<NodoExpresion> argumentos) {
        return new NodoAcceso(posicion, FormaAcceso.LLAMADA_ENCADENADA, objetivo,
                null, null, argumentos);
    }

    private void validarForma() {
        boolean valida = switch (forma) {
            case IDENTIFICADOR -> base == null && nombreMiembro != null
                    && indices.isEmpty() && argsLlamada.isEmpty();
            case LLAMADA_GLOBAL -> base == null && nombreMiembro != null && indices.isEmpty();
            case MIEMBRO -> base != null && nombreMiembro != null
                    && indices.isEmpty() && argsLlamada.isEmpty();
            case INDICE -> base != null && nombreMiembro == null
                    && !indices.isEmpty() && argsLlamada.isEmpty();
            case LLAMADA_ENCADENADA -> base != null && nombreMiembro == null && indices.isEmpty();
        };
        if (!valida) {
            throw new IllegalArgumentException("Campos incompatibles con la forma de acceso " + forma);
        }
    }

    public FormaAcceso getForma() {
        return forma;
    }

    public NodoExpresion getBase() {
        return base;
    }

    public String getNombreMiembro() {
        return nombreMiembro;
    }

    public List<NodoExpresion> getIndices() {
        return indices;
    }

    public List<NodoExpresion> getArgsLlamada() {
        return argsLlamada;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        return registrarTipo(ctx, ResolutorAcceso.analizarAcceso(ctx, this));
    }

    /**
     * Indica si este acceso puede usarse como destino de asignación o de
     * operadores de incremento/decremento.
     */
    public boolean esDestinoAsignable(ColeccionContext ctx) {
        return ResolutorAcceso.esDestinoAsignable(ctx, this);
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        if (base != null) resultado.add(base);
        resultado.addAll(indices);
        resultado.addAll(argsLlamada);
        return List.copyOf(resultado);
    }

    public GeneradorCuadruplas.Lugar generarLugar(GeneradorCuadruplas generador) {
        return GeneradorAcceso.generarLugar(generador, this);
    }

    @Override
    public String generarExpresion(GeneradorCuadruplas generador) {
        return GeneradorAcceso.generarExpresion(generador, this);
    }

    public enum FormaAcceso {
        IDENTIFICADOR,
        INDICE,
        LLAMADA_ENCADENADA,
        LLAMADA_GLOBAL,
        MIEMBRO
    }
}
