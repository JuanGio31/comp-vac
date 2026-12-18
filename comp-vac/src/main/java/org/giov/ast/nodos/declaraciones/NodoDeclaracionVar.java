package org.giov.ast.nodos.declaraciones;

import org.giov.ast.nodos.expresiones.NodoExprBinaria;
import org.giov.ast.nodos.expresiones.NodoExprUnaria;
import org.giov.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.ast.nodos.expresiones.NodoLiteral;
import org.giov.ast.nodos.sentencias.NodoLeer;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.NodoSentencia;
import org.giov.semantico.ColeccionContext;
import org.giov.sym.ModificadorAcceso;
import org.giov.sym.Simbolo;
import org.giov.tipos.Arreglo;
import org.giov.tipos.Estructura;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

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
            Integer constante = valorConstante(dimension);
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
        if (esMiembroEstructura && valorConstante(dimension) == null) {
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

    private Integer valorConstante(NodoExpresion expresion) {
        if (expresion instanceof NodoLiteral literal) return valorConstanteLiteral(literal);
        if (expresion instanceof NodoExprUnaria unaria) return valorConstanteUnaria(unaria);
        if (expresion instanceof NodoExprBinaria binaria) return valorConstanteBinaria(binaria);
        return null;
    }

    private Integer valorConstanteLiteral(NodoLiteral literal) {
        return literal.getValor() instanceof Integer valor ? valor : null;
    }

    private Integer valorConstanteUnaria(NodoExprUnaria unaria) {
        Integer valor = valorConstante(unaria.getOperando());
        if (valor == null) return null;
        return switch (unaria.getOperador()) {
            case "-" -> -valor;
            case "+" -> valor;
            default -> null;
        };
    }

    private Integer valorConstanteBinaria(NodoExprBinaria binaria) {
        Integer izq = valorConstante(binaria.getIzq());
        Integer der = valorConstante(binaria.getDer());
        if (izq == null || der == null) return null;
        return switch (binaria.getOperador()) {
            case "+" -> izq + der;
            case "-" -> izq - der;
            case "*" -> izq * der;
            case "/" -> der == 0 ? null : izq / der;
            case "%" -> der == 0 ? null : izq % der;
            default -> null;
        };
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
