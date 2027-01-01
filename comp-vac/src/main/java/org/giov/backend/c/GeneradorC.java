package org.giov.backend.c;

import org.giov.backend.memoria.GeneradorStack;
import org.giov.intermediatecode.tac.Cuadrupla;
import org.giov.frontend.semantic.ColeccionContext;

import java.util.*;

public class GeneradorC {

    private final List<Cuadrupla> cuadruplas;
    private final GeneradorHeap heap;
    private final EmisorDeclaracionesC emisorDeclaraciones;
    private final EmisorAccesosC emisorAccesos;
    private final EmisorLlamadasC emisorLlamadas;
    private final EmisorCuadruplasC emisorCuadruplas;
    private final TemporalesC temporales;

    private final FuncionesC funciones;
    private final AnalizadorTiposC analizadorTipos;

    private final Map<Integer, String> argumentos = new TreeMap<>();

    private StringBuilder cuerpo;
    private String funcionActualTraduccion;
    private int siguienteEtiquetaAux;
    private boolean usaScanInt;
    private boolean usaScanFloat;
    private boolean usaScanChar;
    private boolean usaScanTexto;
    private boolean usaBufferNumero;

    public GeneradorC(List<Cuadrupla> cuadruplas) {
        this(cuadruplas, null);
    }

    public GeneradorC(List<Cuadrupla> cuadruplas, ColeccionContext contexto) {
        this.cuadruplas = List.copyOf(Objects.requireNonNull(cuadruplas));
        GeneradorStack stack = new GeneradorStack(cuadruplas);
        TiposCompuestosC tiposCompuestos = new TiposCompuestosC(contexto);
        this.heap = new GeneradorHeap(cuadruplas, tiposCompuestos);
        this.emisorDeclaraciones = new EmisorDeclaracionesC(stack, heap);
        this.temporales = new TemporalesC();
        this.funciones = new FuncionesC(contexto);
        this.analizadorTipos = new AnalizadorTiposC(
                this.cuadruplas, funciones.simbolos(), funciones.retornosConocidos(),
                funciones.tiposVariables(), funciones::resolver, tiposCompuestos::buscarCampo,
                tiposCompuestos::normalizarTipo, tiposCompuestos::esAsignable);
        EmisorCadenasC emisorCadenas = new EmisorCadenasC(
                () -> cuerpo, this::nuevoTemporal, () -> ++siguienteEtiquetaAux,
                this::operand, this::tipoDe, this::esCadena, this::escribirDestino,
                () -> usaBufferNumero = true);
        this.emisorAccesos = new EmisorAccesosC(
                () -> cuerpo, stack, () -> funcionActualTraduccion, this::nuevoDirTemp,
                emisorCadenas::materializarCadena, this::tipoDe, tiposCompuestos::offsetCampo);
        EmisorReservasHeapC emisorReservasHeap = new EmisorReservasHeapC(
                () -> cuerpo, this::operand, this::escribirDestino, this::tamanoObjeto, argumentos);
        EmisorOperacionesC emisorOperaciones = new EmisorOperacionesC(
                this::operand, this::tipoDe, this::esCadena, this::escribirDestino,
                emisorCadenas);
        EmisorEntradaC emisorEntrada = new EmisorEntradaC(
                () -> cuerpo, this::nuevoTemporal, () -> ++siguienteEtiquetaAux,
                this::escribirDestino, () -> usaScanInt = true, () -> usaScanFloat = true,
                () -> usaScanChar = true, () -> usaScanTexto = true);
        EmisorSalidaC emisorSalida = new EmisorSalidaC(
                () -> cuerpo, this::operand, this::tipoDe, this::esCadena, emisorCadenas);
        EmisorControlFlujoC emisorControlFlujo = new EmisorControlFlujoC(() -> cuerpo, this::operand);
        this.emisorLlamadas = new EmisorLlamadasC(
                () -> cuerpo, stack, argumentos, funciones.nombres(), funciones::resolver,
                funciones::nombreC, this::operand, funciones::esMain, this::nuevoDirTemp,
                this::nuevoTemporal, this::escribirDestino);
        this.emisorCuadruplas = new EmisorCuadruplasC(
                emisorControlFlujo, emisorSalida, emisorCadenas, emisorOperaciones,
                emisorReservasHeap, emisorAccesos, emisorLlamadas, emisorEntrada,
                this::emitirAssign, this::operand, this::escribirDestino);
    }

    public String traducir() {
        reiniciarEstado();
        funciones.preparar(cuadruplas);
        analizadorTipos.analizar();

        StringBuilder main = new StringBuilder();
        Map<String, StringBuilder> cuerposFunciones = new LinkedHashMap<>();
        cuerpo = main;
        String funcionActual = null;

        for (Cuadrupla c : cuadruplas) {
            if ("func_begin".equals(c.op())) {
                funcionActual = c.arg1();
                funcionActualTraduccion = funcionActual;
                if (funciones.esMain(funcionActual)) {
                    cuerpo = main;
                } else {
                    cuerpo = cuerposFunciones.computeIfAbsent(funcionActual, ignorado -> new StringBuilder());
                    cuerpo.append("    ").append(funciones.nombreC(funcionActual)).append(":;\n");
                }
                continue;
            }
            if ("func_end".equals(c.op())) {
                funcionActual = null;
                funcionActualTraduccion = null;
                cuerpo = main;
                continue;
            }
            if ("param_decl".equals(c.op())) continue;
            emisorCuadruplas.emitir(c, funcionActual);
        }

        for (Map.Entry<String, StringBuilder> funcion : cuerposFunciones.entrySet()) {
            cuerpo = funcion.getValue();
            cuerpo.append("    stack[(int)P] = 0;\n");
            emisorLlamadas.emitirFinFuncion(funcion.getKey());
        }

        StringBuilder sb = new StringBuilder();
        emisorDeclaraciones.emitirHeaders(sb);
        emisorDeclaraciones.emitirDeclaraciones(sb, temporales.temporales(), temporales.direcciones(),
                usaScanInt, usaScanFloat, usaScanChar, usaScanTexto, usaBufferNumero);
        sb.append("int main() {\n");
        sb.append("    P = 0;\n");
        sb.append("    H = 1;\n");
        sb.append(main);
        sb.append("    goto FIN;\n");
        for (StringBuilder funcion : cuerposFunciones.values()) sb.append(funcion);
        sb.append("FIN:\n");
        sb.append("    return 0;\n");
        sb.append("}\n");
        return sb.toString();
    }

    private void reiniciarEstado() {
        cuerpo = null;
        funcionActualTraduccion = null;
        siguienteEtiquetaAux = 0;
        usaScanInt = false;
        usaScanFloat = false;
        usaScanChar = false;
        usaScanTexto = false;
        usaBufferNumero = false;
        analizadorTipos.reiniciar();
        argumentos.clear();
        emisorLlamadas.reiniciar();
        funciones.reiniciar();
        temporales.reiniciar(cuadruplas);
    }

    private String tipoDe(String operando) {
        return analizadorTipos.tipoDe(operando);
    }

    private void emitirAssign(String destino, String fuente) {
        String valor = operand(fuente);
        escribirDestino(destino, valor);
    }


    private int tamanoObjeto(String nombre) {
        return heap.sizeOf(nombre);
    }

    private String operand(String s) {
        return emisorAccesos.operand(s);
    }

    private void escribirDestino(String destino, String valorExpresion) {
        emisorAccesos.escribirDestino(destino, valorExpresion);
    }

    private String nuevoDirTemp() {
        return temporales.nuevaDireccion();
    }

    private String nuevoTemporal() {
        return temporales.nuevoTemporal();
    }

    private boolean esCadena(String s) {
        return LiteralesC.esCadenaLiteral(s) || "String".equals(tipoDe(s));
    }
}
