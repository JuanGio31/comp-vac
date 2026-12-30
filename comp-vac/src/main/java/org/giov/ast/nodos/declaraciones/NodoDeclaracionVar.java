package org.giov.ast.nodos.declaraciones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.NodoSentencia;
import org.giov.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.ast.nodos.sentencias.NodoLeer;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.EvaluadorConstantes;
import org.giov.simbolos.modelo.ModificadorAcceso;
import org.giov.simbolos.modelo.Simbolo;
import org.giov.tipos.compuestos.Arreglo;
import org.giov.tipos.compuestos.Estructura;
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

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String varOperando = generador.declararVariable(nombre);
        Tipo tipoVariable = generador.tipo(this);
        if (tipoVariable instanceof Arreglo arreglo) {
            registrarDimensionesDeclaracion(generador, varOperando, arreglo);
        }

        if (inicializador instanceof NodoLeer) {
            generador.emitirScan(varOperando, tipoVariable);
            return;
        }
        if (tipoVariable instanceof Arreglo arreglo
                && inicializador instanceof NodoInitArreglo init) {
            String val = init.generarExpresion(generador);
            generador.emitirAsignacion(val, varOperando);
            if (generador.tieneDimensionesArreglo(val)) {
                generador.copiarDimensionesArreglo(val, varOperando);
            }
            return;
        }
        if (tipoVariable instanceof Arreglo arreglo
                && inicializador == null && tieneDimensionesReservables(arreglo)) {
            reservarArreglo(generador, arreglo, varOperando);
            return;
        }
        if (inicializador instanceof NodoInitArreglo init) {
            String val = init.generarExpresion(generador);
            generador.emitirAsignacion(val, varOperando);
            return;
        }
        if (inicializador != null) {
            String val = inicializador.generarExpresion(generador);
            generador.emitirAsignacion(val, varOperando);
            if (generador.tieneDimensionesArreglo(val)) {
                generador.copiarDimensionesArreglo(val, varOperando);
            }
        }
    }

    private boolean tieneDimensionesReservables(Arreglo arreglo) {
        for (Integer dimension : arreglo.getDimensiones()) {
            if (dimension != null && dimension > 0) return true;
        }
        for (NodoExpresion dimension : this.dimensiones) {
            if (dimension != null) return true;
        }
        return false;
    }

    private void reservarArreglo(GeneradorCuadruplas generador, Arreglo arreglo,
                                 String varOperando) {
        List<String> dimensiones = new ArrayList<>();
        List<String> registradas = generador.dimensionesArreglo(varOperando);
        if (registradas != null) dimensiones.addAll(registradas);
        List<Integer> dimensionesTipo = arreglo.getDimensiones();
        int cantidad = Math.max(dimensionesTipo.size(), dimensiones.size());
        for (int i = dimensiones.size(); i < cantidad; i++) {
            Integer tamano = i < dimensionesTipo.size() ? dimensionesTipo.get(i) : null;
            dimensiones.add(tamano == null ? "0" : Integer.toString(Math.max(tamano, 0)));
        }
        for (int i = 0; i < dimensiones.size(); i++) {
            if (dimensiones.get(i) == null || dimensiones.get(i).isBlank()) {
                dimensiones.set(i, "0");
            }
        }
        generador.registrarDimensionesArreglo(varOperando, dimensiones);

        int cabecera = dimensiones.size();
        String total = null;
        for (String dimension : dimensiones) {
            if (total == null) {
                total = dimension;
            } else {
                String producto = generador.nuevoTemporal();
                generador.emitir("*", total, dimension, producto);
                total = producto;
            }
        }
        if (total == null) total = "0";
        String totalConCabecera = generador.nuevoTemporal();
        generador.emitir("+", total, Integer.toString(cabecera), totalConCabecera);

        String base = generador.nuevoTemporal();
        generador.emitir("new", arreglo.getTipoElemento().getNombre(), totalConCabecera, base);
        for (int i = 0; i < dimensiones.size(); i++) {
            generador.emitirAsignacion(dimensiones.get(i), base + "[" + i + "]");
        }
        generador.emitirAsignacion(base, varOperando);
    }

    private void registrarDimensionesDeclaracion(GeneradorCuadruplas generador, String varOperando,
                                                 Arreglo arreglo) {
        List<String> dimensionesOp = new ArrayList<>();
        List<Integer> tamanos = arreglo.getDimensiones();
        for (int i = 0; i < tamanos.size(); i++) {
            Integer tamano = tamanos.get(i);
            if (tamano != null && tamano > 0) {
                dimensionesOp.add(Integer.toString(tamano));
                continue;
            }
            if (i < this.dimensiones.size() && this.dimensiones.get(i) != null) {
                NodoExpresion expresion = this.dimensiones.get(i);
                Integer constante = EvaluadorConstantes.entero(expresion);
                if (constante != null) {
                    dimensionesOp.add(Integer.toString(constante));
                    continue;
                }
                dimensionesOp.add(expresion.generarExpresion(generador));
            } else {
                dimensionesOp.add(null);
            }
        }
        generador.registrarDimensionesArreglo(varOperando, dimensionesOp);
    }
}
