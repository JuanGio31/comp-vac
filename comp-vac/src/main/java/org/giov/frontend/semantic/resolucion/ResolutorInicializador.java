package org.giov.frontend.semantic.resolucion;

import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.compuestos.Estructura;
import org.giov.frontend.types.Tipo;

import java.util.ArrayList;
import java.util.List;

/**
 * Resuelve la validación semántica de los inicializadores de arreglos y
 * estructuras, incluyendo la inferencia del tipo de elemento.
 */
public final class ResolutorInicializador {

    private ResolutorInicializador() {
    }

    public static Tipo analizar(ColeccionContext ctx, NodoInitArreglo nodo) {
        return validar(ctx, nodo, null);
    }

    public static Tipo validarContra(ColeccionContext ctx, NodoInitArreglo nodo,
                                     Tipo tipoEsperado) {
        return validar(ctx, nodo, tipoEsperado);
    }

    private static Tipo validar(ColeccionContext ctx, NodoInitArreglo nodo,
                                Tipo tipoEsperado) {
        if (tipoEsperado instanceof Estructura estructura) {
            return validarEstructura(ctx, nodo, estructura);
        }

        boolean esperadoEsArreglo = tipoEsperado instanceof Arreglo;
        if (tipoEsperado != null && !esperadoEsArreglo && !tipoEsperado.esError()) {
            ctx.reportar(nodo, "Inicializador de arreglo incompatible con el tipo "
                    + tipoEsperado.getNombre());
        }

        List<NodoExpresion> elementos = nodo.getElementos();
        Tipo tipoElementoEsperado = null;
        if (tipoEsperado instanceof Arreglo arreglo) {
            tipoElementoEsperado = ctx.tipoElementoTrasIndice(arreglo);
        }

        Tipo tipoElementoInferido = null;
        for (NodoExpresion elemento : elementos) {
            if (elemento == null) continue;

            if (tipoElementoEsperado != null) {
                if (elemento instanceof NodoInitArreglo subInicializador) {
                    validarContra(ctx, subInicializador, tipoElementoEsperado);
                    continue;
                }
                Tipo tipoElemento = elemento.analizarSemantica(ctx);
                ctx.comprobadorTipos().validarAsignacion(elemento, tipoElementoEsperado,
                        tipoElemento, "elemento de arreglo");
                continue;
            }

            Tipo tipoElemento = elemento.analizarSemantica(ctx);
            if (tipoElemento == null || tipoElemento.esError()) continue;
            if (tipoElementoInferido == null) {
                tipoElementoInferido = tipoElemento;
            } else {
                Tipo comun = ctx.comprobadorTipos().tipoComun(
                        elemento, tipoElementoInferido, tipoElemento, "inicialización de arreglo");
                if (!comun.esError()) {
                    tipoElementoInferido = comun;
                }
            }
        }

        Tipo resultado;
        if (tipoEsperado instanceof Arreglo) {
            resultado = tipoEsperado;
        } else if (tipoElementoInferido != null) {
            resultado = ctx.registrarArreglo(tipoElementoInferido, List.of(elementos.size()));
        } else if (tipoEsperado != null) {
            resultado = ctx.error();
        } else {
            ctx.reportar(nodo, "No se puede inferir el tipo de un arreglo vacío");
            resultado = ctx.error();
        }
        return registrarTipo(ctx, nodo, resultado);
    }

    private static Tipo validarEstructura(ColeccionContext ctx, NodoInitArreglo nodo,
                                          Estructura estructura) {
        List<NodoExpresion> elementos = nodo.getElementos();
        List<String> nombresCampos = new ArrayList<>(estructura.nombresCampos());
        if (elementos.size() != nombresCampos.size()) {
            ctx.reportar(nodo, "Número de campos incompatible para " + estructura.getNombre()
                    + ": se esperaban " + nombresCampos.size()
                    + " pero se encontraron " + elementos.size());
        }

        int total = Math.min(elementos.size(), nombresCampos.size());
        for (int i = 0; i < total; i++) {
            NodoExpresion elemento = elementos.get(i);
            if (elemento == null) continue;
            String nombreCampo = nombresCampos.get(i);
            Tipo tipoCampo = estructura.buscarCampo(nombreCampo);
            if (tipoCampo == null) continue;
            if (elemento instanceof NodoInitArreglo subInicializador) {
                validarContra(ctx, subInicializador, tipoCampo);
            } else {
                Tipo tipoElemento = elemento.analizarSemantica(ctx);
                ctx.comprobadorTipos().validarAsignacion(elemento, tipoCampo, tipoElemento,
                        "campo '" + nombreCampo + "' de " + estructura.getNombre());
            }
        }
        for (int i = total; i < elementos.size(); i++) {
            NodoExpresion elemento = elementos.get(i);
            if (elemento != null) elemento.analizarSemantica(ctx);
        }
        return registrarTipo(ctx, nodo, estructura);
    }

    private static Tipo registrarTipo(ColeccionContext ctx, NodoInitArreglo nodo, Tipo tipo) {
        Tipo resultado = tipo == null ? ctx.error() : tipo;
        ctx.registrarTipo(nodo, resultado);
        return resultado;
    }
}
