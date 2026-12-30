package org.giov.backend.c;

import org.giov.intermediatecode.tac.Cuadrupla;

import java.util.function.BiConsumer;
import java.util.function.Function;

final class EmisorCuadruplasC {

    private final EmisorControlFlujoC emisorControlFlujo;
    private final EmisorSalidaC emisorSalida;
    private final EmisorCadenasC emisorCadenas;
    private final EmisorOperacionesC emisorOperaciones;
    private final EmisorReservasHeapC emisorReservasHeap;
    private final EmisorAccesosC emisorAccesos;
    private final EmisorLlamadasC emisorLlamadas;
    private final EmisorEntradaC emisorEntrada;
    private final BiConsumer<String, String> emitirAsignacion;
    private final Function<String, String> operand;
    private final BiConsumer<String, String> escribirDestino;

    EmisorCuadruplasC(
            EmisorControlFlujoC emisorControlFlujo,
            EmisorSalidaC emisorSalida,
            EmisorCadenasC emisorCadenas,
            EmisorOperacionesC emisorOperaciones,
            EmisorReservasHeapC emisorReservasHeap,
            EmisorAccesosC emisorAccesos,
            EmisorLlamadasC emisorLlamadas,
            EmisorEntradaC emisorEntrada,
            BiConsumer<String, String> emitirAsignacion,
            Function<String, String> operand,
            BiConsumer<String, String> escribirDestino) {
        this.emisorControlFlujo = emisorControlFlujo;
        this.emisorSalida = emisorSalida;
        this.emisorCadenas = emisorCadenas;
        this.emisorOperaciones = emisorOperaciones;
        this.emisorReservasHeap = emisorReservasHeap;
        this.emisorAccesos = emisorAccesos;
        this.emisorLlamadas = emisorLlamadas;
        this.emisorEntrada = emisorEntrada;
        this.emitirAsignacion = emitirAsignacion;
        this.operand = operand;
        this.escribirDestino = escribirDestino;
    }

    void emitir(Cuadrupla cuadrupla, String funcion) {
        String op = cuadrupla.op();
        String resultado = cuadrupla.resultado();
        String arg1 = cuadrupla.arg1();
        String arg2 = cuadrupla.arg2();

        switch (op) {
            case "label" -> emisorControlFlujo.emitirEtiqueta(resultado);
            case "goto" -> emisorControlFlujo.emitirSalto(resultado);
            case "ifFalse", "ifTrue" -> emisorControlFlujo.emitirRama(op, arg1, resultado);
            case "print" -> emisorSalida.emitirPrint(arg1);
            case "println" -> emisorSalida.emitirSaltoLinea();
            case "=" -> emitirAsignacion.accept(resultado, arg1);
            case "check_index" -> { }
            case "concat" -> emisorCadenas.emitirConcat(arg1, arg2, resultado);
            case "+", "-", "*", "/", "%", "==", "===", "!=", "<", ">", "<=", ">=", "&&", "||" ->
                    emisorOperaciones.emitirOperacion(op, resultado, arg1, arg2);
            case "!" -> escribirDestino.accept(resultado, "!(" + operand.apply(arg1) + ")");
            case "new" -> emisorReservasHeap.emitirNuevo(resultado, arg1, arg2);
            case "new_array" -> emisorReservasHeap.emitirNuevoArreglo(resultado, arg2);
            case "new_array_init" -> emisorReservasHeap.emitirNuevoArregloInicializado(resultado, arg1);
            case "index_addr" -> emisorAccesos.emitirDireccionIndice(resultado, arg1, arg2);
            case "load_index" -> emisorAccesos.emitirCargaIndice(resultado, arg1, arg2);
            case "field_addr" -> emisorAccesos.emitirFieldAddr(resultado, arg1, arg2);
            case "get_field" -> emisorAccesos.emitirGetField(resultado, arg1, arg2);
            case "store" -> emisorAccesos.emitirStore(resultado, arg1);
            case "arg" -> emisorLlamadas.emitirArgumento(arg1, arg2);
            case "call" -> emisorLlamadas.emitirLlamada(arg1, resultado, arg2, funcion);
            case "return" -> emisorLlamadas.emitirReturn(arg1, funcion);
            case "convert" -> emisorOperaciones.emitirConversion(resultado, arg1, arg2);
            case "SCAN_INT", "SCAN_FLOAT", "SCAN_CHAR", "SCAN_TEXT" -> emisorEntrada.emitirScan(op, resultado);
            case "read" -> emisorEntrada.emitirScan("SCAN_FLOAT", resultado);
            default -> throw new IllegalArgumentException("Operación TAC no soportada: " + op);
        }
    }
}