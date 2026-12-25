package org.giov.ir;

import org.giov.ast.NodoAST;
import org.giov.ast.nodos.declaraciones.NodoParametro;
import org.giov.semantico.ColeccionContext;
import org.giov.sym.Simbolo;
import org.giov.tipos.Clase;
import org.giov.tipos.Tipo;
import org.giov.tipos.TipoCompuesto;

import java.util.*;

public class Generador3CD {
    private final ColeccionContext ctx;
    private final List<Cuadrupla> cuadruplas;
    private final Deque<Map<String, String>> ambitos = new ArrayDeque<>();
    private final Deque<String> etiquetasSalida = new ArrayDeque<>();
    private final Deque<String> etiquetasContinuar = new ArrayDeque<>();
    private int temporal = 0;
    private int etiqueta = 0;
    private int variable = 0;
    private String claseActual;
    private TipoCompuesto tipoClaseActual;
    private String funcionActual;
    private Tipo tipoRetornoActual;

    public Generador3CD(ColeccionContext ctx) {
        this.ctx = Objects.requireNonNull(ctx);
        cuadruplas = new ArrayList<>();
    }

    public ColeccionContext contexto() {
        return this.ctx;
    }

    public List<Cuadrupla> listar() {
        return List.copyOf(cuadruplas);
    }


    public Tipo tipo(NodoAST nodo) {
        Tipo t = ctx.tiposNodos().get(nodo);
        if (t == null) {
            throw new IllegalStateException("Nodo sin tipo semántico: "
                    + nodo.getClass().getSimpleName());
        }
        if (t.esError()) {
            throw new IllegalStateException("No se genera TAC para nodos con tipo de error: "
                    + nodo.getClass().getSimpleName());
        }
        return t;
    }

    public void verificarNodo(NodoAST nodo) {
        tipo(Objects.requireNonNull(nodo));
    }

    public String nuevoTemporal() {
        return "t" + (++temporal);
    }

    public String nuevaEtiqueta() {
        return "L" + (++etiqueta);
    }

    // emits
    public void emitir(String op, String arg1, String arg2, String resultado) {
        cuadruplas.add(new Cuadrupla(op, arg1, arg2, resultado));
    }

    public void emitirEtiqueta(String result) {
        emitir("label", null, null, result);
    }

    public void emitirSalto(String result) {
        emitir("goto", null, null, result);
    }

    public void emitirAsignacion(String nombre, String result) {
        emitir("=", nombre, null, result);
    }

    public void emitirSiFalso(String condicion, String destino) {
        emitir("ifFalse", condicion, null, destino);
    }

    public void emitirSiVerdadero(String condicion, String destino) {
        emitir("ifTrue", condicion, null, destino);
    }


    public void nodoNoImplementado(NodoAST nodo) {
        throw new UnsupportedOperationException("Emisión 3CD no implementada para "
                + nodo.getClass().getSimpleName());
    }

    public String expresionNoImplementada(NodoAST nodo) {
        throw new UnsupportedOperationException("Emisión de expresión 3CD no implementada para "
                + nodo.getClass().getSimpleName());
    }

    public String getClaseActual() {
        return claseActual;
    }

    public void setClaseActual(String claseActual) {
        this.claseActual = claseActual;
    }

    public TipoCompuesto getTipoClaseActual() {
        return tipoClaseActual;
    }

    public void setTipoClaseActual(TipoCompuesto tipoClaseActual) {
        this.tipoClaseActual = tipoClaseActual;
    }

    public String getFuncionActual() {
        return funcionActual;
    }

    public void setFuncionActual(String funcionActual) {
        this.funcionActual = funcionActual;
    }

    public Tipo getTipoRetornoActual() {
        return tipoRetornoActual;
    }

    public void setTipoRetornoActual(Tipo tipoRetornoActual) {
        this.tipoRetornoActual = tipoRetornoActual;
    }

    public void apilarSalida(String etiqueta) {
        etiquetasSalida.push(etiqueta);
    }

    public void desapilarSalida() {
        etiquetasSalida.pop();
    }

    public void apilarContinuar(String etiqueta) {
        etiquetasContinuar.push(etiqueta);
    }

    public void desapilarContinuar() {
        etiquetasContinuar.pop();
    }

    public String firma(String nombre, List<NodoParametro> parametros) {
        if (parametros.isEmpty()) return nombre;
        List<String> tipos = parametros.stream()
                .map(this::tipo)
                .map(this::tokenTipo)
                .toList();
        return nombre + "_" + String.join("_", tipos);
    }

    public String nombreFuncion(Simbolo simbolo) {
        String firma = firma(simbolo);
        return simbolo.getClaseDeclarante() == null
                ? firma : simbolo.getClaseDeclarante() + "::" + firma;
    }

    public String firma(Simbolo simbolo) {
        if (simbolo.getTiposParametros().isEmpty()) return simbolo.getNombre();
        return simbolo.getNombre() + "_" + simbolo.getTiposParametros().stream()
                .map(this::tokenTipo)
                .reduce((izquierda, derecha) -> izquierda + "_" + derecha)
                .orElse("");
    }

    public String tokenTipo(Tipo tipo) {
        String nombre = tipo instanceof Clase clase
                ? clase.getIdentificador() : tipo.getNombre();
        return nombre.replace("_", "__")
                .replace(".", "_p_").replace("[", "_l_")
                .replace("]", "_r_").replace(",", "_c_");
    }


    public void emitirArgumentos(List<String> argumentos) {
        for (int i = 0; i < argumentos.size(); i++) {
            emitir("arg", Integer.toString(i), argumentos.get(i), null);
        }
    }

    public String convertir(String valor, Tipo origen, Tipo destino) {
        if (valor == null || origen == null || destino == null) {
            throw new IllegalStateException("Conversión TAC sin valor o tipo semántico");
        }
        if (origen == destino || origen.getNombre().equals(destino.getNombre())) return valor;
        if (!destino.esAsignableDesde(origen)) {
            throw new IllegalStateException("Conversión TAC inválida de " + origen.getNombre()
                    + " a " + destino.getNombre());
        }
        if (!origen.esNumerico() || !destino.esNumerico()) return valor;
        String resultado = nuevoTemporal();
        emitir("convert", valor, tokenTipo(destino), resultado);
        return resultado;
    }

    public void guardarLugar(String lugar, String valor) {
        if (lugar == null || valor == null) {
            throw new IllegalStateException("Asignación TAC sin lugar o valor");
        }
        if (lugar.startsWith("*")) {
            emitir("store", valor, lugar.substring(1), null);
        } else {
            emitir("assign", valor, null, lugar);
        }
    }

    public String declararVariable(String nombre) {
        if (ambitos.isEmpty()) ambitos.push(new HashMap<>());
        String prefijo = funcionActual == null ? "global" : funcionActual;
        String operando = prefijo + "$" + nombre + "$" + (++variable);
        ambitos.peek().put(nombre, operando);
        return operando;
    }


    /**
     * Abre un ámbito de nombres de variables TAC. Al cerrarlo se descarta su
     * contenido, permitiendo resolver correctamente variables sombreadas.
     */
    public Ambito abrirAmbito() {
        ambitos.push(new HashMap<>());
        return new Ambito();
    }

    public final class Ambito implements AutoCloseable {
        private boolean cerrado;

        private Ambito() {
        }

        @Override
        public void close() {
            if (cerrado) return;
            cerrado = true;
            if (!ambitos.isEmpty()) ambitos.pop();
        }
    }

}
