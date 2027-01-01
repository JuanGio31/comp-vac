package org.giov.intermediatecode.tac;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoProyecto;
import org.giov.frontend.ast.nodos.expresiones.NodoAcceso;
import org.giov.frontend.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.frontend.ast.nodos.declaraciones.NodoParametro;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.compuestos.TipoCompuesto;

import java.util.List;
import java.util.Objects;

public class GeneradorCuadruplas {
    public static final String SALTO = EmisorCuadruplas.SALTO;

    private final ColeccionContext ctx;
    private final EmisorCuadruplas emisor = new EmisorCuadruplas();
    private final AmbitosTAC ambitos = new AmbitosTAC();
    private final DimensionesArregloTAC dimensionesArreglos = new DimensionesArregloTAC();
    private final ControlFlujoTAC controlFlujo = new ControlFlujoTAC();
    private final ContextoClaseFuncionTAC contextoCompilacion = new ContextoClaseFuncionTAC();

    public GeneradorCuadruplas(ColeccionContext ctx) {
        this.ctx = Objects.requireNonNull(ctx);
    }

    public ColeccionContext contexto() {
        return this.ctx;
    }

    public List<Cuadrupla> listar() {
        return emisor.listar();
    }

    public String generarExpresion(NodoExpresion expresion) {
        return GeneradorExpresionesTAC.generar(this, expresion);
    }

    public void generarCodigo(NodoAST nodo) {
        GeneradorSentenciasTAC.generar(this, nodo);
    }

    public Lugar generarLugar(NodoAcceso acceso) {
        return GeneradorAcceso.generarLugar(this, acceso);
    }

    public void inicializarEnArreglo(NodoInitArreglo inicializador, String base, Arreglo arreglo) {
        GeneradorInicializador.inicializarEnArreglo(this, inicializador, base, arreglo);
    }

    public void generar(NodoProyecto proyecto) {
        verificarNodo(proyecto);
        for (var variable : proyecto.getVariablesGlobales()) {
            if (variable != null) generarCodigo(variable);
        }
        for (var tipo : proyecto.getTipos()) {
            if (tipo != null) generarCodigo(tipo);
        }
        for (var funcion : proyecto.getFunciones()) {
            if (funcion != null) generarCodigo(funcion);
        }
        if (proyecto.getFuncionMain() != null) {
            generarCodigo(proyecto.getFuncionMain());
        }
    }

    public Tipo tipo(NodoAST nodo) {
        Tipo t = ctx.tiposNodos().get(nodo);
        if (t == null) {
            throw new IllegalStateException("Nodo sin tipo semántico: "
                    + nodo.getClass().getSimpleName());
        }
        if (t.esError()) {
            throw new IllegalStateException("No se genera C3D para nodos con tipo de error: "
                    + nodo.getClass().getSimpleName());
        }
        return t;
    }

    public void verificarNodo(NodoAST nodo) {
        tipo(Objects.requireNonNull(nodo));
    }

    public String nuevoTemporal() {
        return emisor.nuevoTemporal();
    }

    public String nuevaEtiqueta() {
        return emisor.nuevaEtiqueta();
    }

    // emits
    public void emitir(String op, String arg1, String arg2, String resultado) {
        emisor.emitir(op, arg1, arg2, resultado);
    }

    public void emitirEtiqueta(String result) {
        emisor.emitirEtiqueta(result);
    }

    public void emitirSalto(String result) {
        emisor.emitirSalto(result);
    }

    public void emitirAsignacion(String nombre, String result) {
        emisor.emitirAsignacion(nombre, result);
    }

    public void emitirSiFalso(String condicion, String destino) {
        emisor.emitirSiFalso(condicion, destino);
    }

    public void emitirSiVerdadero(String condicion, String destino) {
        emisor.emitirSiVerdadero(condicion, destino);
    }

    public void emitirConcat(String arg1, String arg2, String resultado) {
        emisor.emitirConcat(arg1, arg2, resultado);
    }

    public void emitirPrint(String valor) {
        emisor.emitirPrint(valor);
    }

    public void emitirSaltoLinea() {
        emisor.emitirSaltoLinea();
    }

    public String operacionBinaria(String operador, Tipo tipoResultado) {
        return emisor.operacionBinaria(operador, tipoResultado);
    }

    public void emitirOperacionBinaria(String operador, String arg1, String arg2,
                                       String resultado, Tipo tipoResultado) {
        emisor.emitirOperacionBinaria(operador, arg1, arg2, resultado, tipoResultado);
    }

    public String operacionScan(Tipo tipo) {
        return emisor.operacionScan(tipo);
    }

    public void emitirScan(String destino, Tipo tipo) {
        emisor.emitirScan(destino, tipo);
    }

    public void nodoNoImplementado(NodoAST nodo) {
        throw new UnsupportedOperationException("Emisión C3D no implementada para "
                + nodo.getClass().getSimpleName());
    }

    public String expresionNoImplementada(NodoAST nodo) {
        throw new UnsupportedOperationException("Emisión de expresión C3D no implementada para "
                + nodo.getClass().getSimpleName());
    }

    public String getClaseActual() {
        return contextoCompilacion.getClaseActual();
    }

    public void setClaseActual(String claseActual) {
        contextoCompilacion.setClaseActual(claseActual);
    }

    public TipoCompuesto getTipoClaseActual() {
        return contextoCompilacion.getTipoClaseActual();
    }

    public void setTipoClaseActual(TipoCompuesto tipoClaseActual) {
        contextoCompilacion.setTipoClaseActual(tipoClaseActual);
    }

    public void setFuncionActual(String funcionActual) {
        contextoCompilacion.setFuncionActual(funcionActual);
    }

    public void apilarSalida(String etiqueta) {
        controlFlujo.apilarSalida(etiqueta);
    }

    public void desapilarSalida() {
        controlFlujo.desapilarSalida();
    }

    public void apilarContinuar(String etiqueta) {
        controlFlujo.apilarContinuar(etiqueta);
    }

    public void desapilarContinuar() {
        controlFlujo.desapilarContinuar();
    }

    public String etiquetaSalidaActual() {
        return controlFlujo.etiquetaSalidaActual();
    }

    public String etiquetaContinuarActual() {
        return controlFlujo.etiquetaContinuarActual();
    }

    public String firma(String nombre, List<NodoParametro> parametros) {
        return NombresTAC.firma(nombre, parametros, this::tipo);
    }

    public String nombreFuncion(Simbolo simbolo) {
        return NombresTAC.nombreFuncion(simbolo);
    }

    public String firma(Simbolo simbolo) {
        return NombresTAC.firma(simbolo);
    }

    /**
     * Devuelve el nombre canónico del tipo para usarlo en las cuádruplas.
     */
    public String nombreTipo(Tipo tipo) {
        return NombresTAC.nombreTipo(tipo);
    }

    public String tokenTipo(Tipo tipo) {
        return NombresTAC.tokenTipo(tipo);
    }

    public void emitirArgumentos(List<String> argumentos) {
        emisor.emitirArgumentos(argumentos);
    }

    /**
     * Destino de asignación resuelto una sola vez (variable, elemento de
     * arreglo aplanado o campo de una estructura/clase).
     */
    public interface Lugar {
        /**
         * Devuelve el operando directo cuando el lugar ya es un operando
         * clásico (variable o arreglo[indexado]); devuelve null para campos.
         */
        String directo();

        default String claveDimensiones() {
            return directo();
        }

        String leer(GeneradorCuadruplas generador);

        void escribir(GeneradorCuadruplas generador, String valor);
    }

    public Lugar lugarDirecto(String operando) {
        return LugaresTAC.directo(operando);
    }

    public Lugar lugarCampo(String base, String campo) {
        return LugaresTAC.campo(base, campo);
    }

    public void registrarDimensionesArreglo(String operando, List<String> dimensiones) {
        dimensionesArreglos.registrar(operando, dimensiones);
    }

    public List<String> dimensionesArreglo(String operando) {
        return dimensionesArreglos.obtener(operando);
    }

    public boolean tieneDimensionesArreglo(String operando) {
        return dimensionesArreglos.tiene(operando);
    }

    public void copiarDimensionesArreglo(String origen, String destino) {
        dimensionesArreglos.copiar(origen, destino);
    }

    public String declararVariable(String nombre) {
        String funcionActual = contextoCompilacion.getFuncionActual();
        String prefijo = funcionActual == null ? "global" : funcionActual;
        return ambitos.declararVariable(nombre, prefijo);
    }

    public String resolverVariable(String nombre) {
        return ambitos.resolverVariable(nombre);
    }

    /**
     * Abre un ámbito de nombres de variables TAC. Al cerrarlo se descarta su
     * contenido, permitiendo resolver correctamente variables sombreadas.
     */
    public AutoCloseable abrirAmbito() {
        return ambitos.abrirAmbito();
    }
}
