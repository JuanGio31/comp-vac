package org.giov.frontend.ast.nodos.declaraciones;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.frontend.ast.nodos.sentencias.NodoLeer;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.semantic.resolucion.EvaluadorConstantes;
import org.giov.frontend.symbols.modelo.ModificadorAcceso;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.compuestos.Estructura;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoDeclaracionVar extends NodoSentencia {
    private final String tipo;
    private final String nombre;
    private final List<NodoExpresion> dimensiones;
    private final NodoExpresion inicializador;
    private final boolean esMiembroEstructura;
    private final ModificadorAcceso modificadorAcceso;

    public NodoDeclaracionVar(Posicion posicion, String tipo, String nombre,
                              List<NodoExpresion> dimensiones, NodoExpresion inicializador) {
        this(posicion, tipo, nombre, dimensiones, inicializador, false, ModificadorAcceso.PUBLIC);
    }

    public NodoDeclaracionVar(Posicion posicion, String tipo, String nombre,
                              List<NodoExpresion> dimensiones, NodoExpresion inicializador,
                              boolean esMiembroEstructura) {
        this(posicion, tipo, nombre, dimensiones, inicializador, esMiembroEstructura,
                ModificadorAcceso.PUBLIC);
    }

    public NodoDeclaracionVar(Posicion posicion, String tipo, String nombre,
                              List<NodoExpresion> dimensiones, NodoExpresion inicializador,
                              boolean esMiembroEstructura, ModificadorAcceso modificadorAcceso) {
        super(posicion);
        this.tipo = tipo;
        this.nombre = nombre;
        this.dimensiones = listaInmutable(dimensiones);
        this.inicializador = inicializador;
        this.esMiembroEstructura = esMiembroEstructura;
        this.modificadorAcceso = modificadorAcceso;
    }

    public String getTipo() {
        return tipo;
    }

    public String getNombre() {
        return nombre;
    }

    public List<NodoExpresion> getDimensiones() {
        return dimensiones;
    }

    public NodoExpresion getInicializador() {
        return inicializador;
    }

    public ModificadorAcceso getModificadorAcceso() {
        return modificadorAcceso;
    }

    public NodoDeclaracionVar conModificadorAcceso(ModificadorAcceso modificador) {
        return new NodoDeclaracionVar(pos(), tipo, nombre, dimensiones, inicializador,
                true, modificador);
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        Tipo tipoVariable = tipoResuelto(ctx);
        if (!ctx.tablaSimbolos().insertar(nombre, Simbolo.variable(nombre, tipoVariable))) {
            ctx.reportar(this, "Símbolo duplicado: " + nombre);
        }
        super.recolectar(ctx);
    }

    public Tipo tipoResuelto(ColeccionContext ctx) {
        Tipo tipoBase = ctx.resolverTipo(this, tipo);
        if (dimensiones.isEmpty()) return tipoBase;

        return ctx.registrarArreglo(tipoBase, resolverTamanosDimensiones());
    }

    private List<Integer> resolverTamanosDimensiones() {
        List<Integer> tamanos = new ArrayList<>(dimensiones.size());
        for (NodoExpresion dimension : dimensiones) {
            Integer constante = EvaluadorConstantes.entero(dimension);
            tamanos.add(constante == null ? 0 : constante);
        }
        return tamanos;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipoVariable = tipoResuelto(ctx);
        registrarVariableLocal(ctx, tipoVariable);
        validarDimensiones(ctx);
        validarInicializador(ctx, tipoVariable);
        return registrarTipo(ctx, tipoVariable);
    }

    private void registrarVariableLocal(ColeccionContext ctx, Tipo tipoVariable) {
        if (esMiembroEstructura || ctx.tablaSimbolos().getScopeActual().esGlobal()) return;
        if (!ctx.tablaSimbolos().insertar(nombre, Simbolo.variable(nombre, tipoVariable))) {
            ctx.reportar(this, "Símbolo duplicado: " + nombre);
        }
    }

    private void validarDimensiones(ColeccionContext ctx) {
        Tipo tipoEntero = ctx.getTipo("int");
        for (NodoExpresion dimension : dimensiones) {
            if (dimension == null) continue;
            validarDimension(ctx, dimension, tipoEntero);
        }
    }

    private void validarDimension(ColeccionContext ctx, NodoExpresion dimension, Tipo tipoEntero) {
        if (esMiembroEstructura && EvaluadorConstantes.entero(dimension) == null) {
            ctx.reportar(dimension,
                    "La dimensión de arreglo en una estructura debe ser una expresión constante");
        }
        Tipo tipoDimension = dimension.analizarSemantica(ctx);
        ctx.comprobadorTipos().validarAsignacion(dimension, tipoEntero, tipoDimension,
                "tamaño de dimensión de " + nombre);
    }

    private void validarInicializador(ColeccionContext ctx, Tipo tipoVariable) {
        if (inicializador == null) return;
        if (inicializador instanceof NodoInitArreglo initArreglo
                && (tipoVariable instanceof Arreglo || tipoVariable instanceof Estructura)) {
            initArreglo.validarContra(ctx, tipoVariable);
            return;
        }

        Tipo tipoInicializador = inicializador.analizarSemantica(ctx);
        if (inicializador instanceof NodoLeer && tipoVariable.esPrimitivo()) return;
        ctx.comprobadorTipos().validarAsignacion(inicializador, tipoVariable, tipoInicializador,
                "inicialización de " + nombre);
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        for (NodoExpresion dimension : dimensiones) {
            if (dimension != null) resultado.add(dimension);
        }
        if (inicializador != null) resultado.add(inicializador);
        return List.copyOf(resultado);
    }

}
