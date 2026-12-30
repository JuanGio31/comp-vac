package org.giov.ast.nodos.sentencias;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.NodoSentencia;
import org.giov.ast.nodos.expresiones.NodoAcceso;
import org.giov.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.compuestos.Arreglo;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.List;

public class NodoAsignacion extends NodoSentencia {
    private final NodoExpresion destino;
    private final String operador;
    private final NodoExpresion valor;

    public NodoAsignacion(Posicion posicion, NodoExpresion destino, String operador, NodoExpresion valor) {
        super(posicion);
        this.destino = destino;
        this.operador = operador;
        this.valor = valor;
    }

    public NodoExpresion getDestino() {
        return destino;
    }

    public String getOperador() {
        return operador;
    }

    public NodoExpresion getValor() {
        return valor;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        if (destino == null || valor == null) {
            ctx.reportar(this, "Asignación incompleta");
            return registrarTipo(ctx, ctx.error());
        }

        Tipo tipoDestino = destino.analizarSemantica(ctx);
        if (tipoDestino != null && !tipoDestino.esError()
                && (!(destino instanceof NodoAcceso acceso) || !acceso.esDestinoAsignable(ctx))) {
            ctx.reportar(destino, "El destino de la asignación no es asignable");
        }

        Tipo tipoValor = valor.analizarSemantica(ctx);
        String op = operador == null ? "=" : operador;

        if (tipoDestino != null && !tipoDestino.esError() && tipoValor != null && !tipoValor.esError()) {
            if ("=".equals(op)) {
                if (!(valor instanceof NodoLeer && tipoDestino.esPrimitivo())) {
                    ctx.comprobadorTipos().validarAsignacion(this, tipoDestino, tipoValor,
                            "asignación a variable o miembro");
                }
            } else if (esAsignacionCompuesta(op)) {
                String operacion = op.substring(0, op.length() - 1);
                Tipo tipoResultado = ctx.comprobadorTipos()
                        .tipoOperacionCompuesta(this, operacion, tipoDestino, tipoValor);
                if (tipoResultado != null && !tipoResultado.esError()) {
                    ctx.comprobadorTipos().validarAsignacion(this, tipoDestino, tipoResultado,
                            "asignación compuesta '" + op + "'");
                }
            } else {
                ctx.reportar(this, "Operador de asignación no soportado: " + op);
            }
        }

        return registrarTipo(ctx, tipoDestino);
    }

    private boolean esAsignacionCompuesta(String op) {
        return "+=".equals(op) || "-=".equals(op) || "*=".equals(op)
                || "/=".equals(op) || "%=".equals(op);
    }


    @Override
    public List<NodoAST> hijos() {
        return List.of(destino, valor);
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String op = operador == null ? "=" : operador;

        if ("=".equals(op) && valor instanceof NodoInitArreglo init
                && destino instanceof NodoAcceso acceso
                && acceso.getForma() == NodoAcceso.FormaAcceso.IDENTIFICADOR
                && generador.tipo(destino) instanceof Arreglo arreglo) {
            String base = generador.resolverVariable(acceso.getNombreMiembro());
            init.inicializarEnArreglo(generador, base, arreglo);
            return;
        }

        GeneradorCuadruplas.Lugar lugar = destino instanceof NodoAcceso acceso
                ? acceso.generarLugar(generador)
                : generador.lugarDirecto(destino.generarExpresion(generador));

        if ("=".equals(op) && valor instanceof NodoLeer) {
            String directo = lugar.directo();
            if (directo != null && !directo.contains("[")) {
                generador.emitirScan(directo, generador.tipo(destino));
            } else {
                String temp = generador.nuevoTemporal();
                generador.emitirScan(temp, generador.tipo(destino));
                lugar.escribir(generador, temp);
            }
            return;
        }

        if ("=".equals(op)) {
            String val = valor.generarExpresion(generador);
            lugar.escribir(generador, val);
            String claveDimensiones = lugar.claveDimensiones();
            if (claveDimensiones != null && generador.tieneDimensionesArreglo(val)) {
                generador.copiarDimensionesArreglo(val, claveDimensiones);
            }
            return;
        }

        if (esAsignacionCompuesta(op)) {
            String actual = lugar.leer(generador);
            String val = valor.generarExpresion(generador);
            String opArit = op.substring(0, op.length() - 1);
            String temp = generador.nuevoTemporal();
            generador.emitirOperacionBinaria(opArit, actual, val, temp, generador.tipo(this));
            lugar.escribir(generador, temp);
        }
    }
}
