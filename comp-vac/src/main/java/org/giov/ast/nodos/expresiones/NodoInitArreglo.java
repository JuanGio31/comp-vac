package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Arreglo;
import org.giov.tipos.Estructura;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoInitArreglo extends NodoExpresion {
    private final List<NodoExpresion> elementos;

    public NodoInitArreglo(Posicion posicion, List<NodoExpresion> elementos) {
        super(posicion);
        this.elementos = listaInmutable(elementos);
    }

    public List<NodoExpresion> getElementos() { return elementos; }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        return validarInterno(ctx, null);
    }

    public Tipo validarContra(ColeccionContext ctx, Tipo tipoEsperado) {
        return validarInterno(ctx, tipoEsperado);
    }

    private Tipo validarInterno(ColeccionContext ctx, Tipo tipoEsperado) {
        if (tipoEsperado instanceof Estructura estructura) {
            return validarEstructura(ctx, estructura);
        }

        boolean esperadoEsArreglo = tipoEsperado instanceof Arreglo;
        if (tipoEsperado != null && !esperadoEsArreglo && !tipoEsperado.esError()) {
            ctx.reportar(this, "Inicializador de arreglo incompatible con el tipo "
                    + tipoEsperado.getNombre());
        }

        Tipo tipoElementoEsperado = null;
        if (tipoEsperado instanceof Arreglo arreglo) {
            tipoElementoEsperado = tipoElementoDeArreglo(ctx, arreglo);
        }

        Tipo tipoElementoInferido = null;
        for (NodoExpresion elemento : elementos) {
            if (elemento == null) continue;

            if (tipoElementoEsperado != null) {
                if (elemento instanceof NodoInitArreglo subInicializador) {
                    subInicializador.validarContra(ctx, tipoElementoEsperado);
                    continue;
                }
                Tipo tipoElemento = elemento.analizarSemantica(ctx);
                ctx.comprobadorTipos().validarAsignacion(elemento, tipoElementoEsperado, tipoElemento,
                        "elemento de arreglo");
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
            ctx.reportar(this, "No se puede inferir el tipo de un arreglo vacío");
            resultado = ctx.error();
        }
        return registrarTipo(ctx, resultado);
    }

    private Tipo validarEstructura(ColeccionContext ctx, Estructura estructura) {
        List<String> nombresCampos = new ArrayList<>(estructura.nombresCampos());
        if (elementos.size() != nombresCampos.size()) {
            ctx.reportar(this, "Número de campos incompatible para " + estructura.getNombre()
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
                subInicializador.validarContra(ctx, tipoCampo);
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
        return registrarTipo(ctx, estructura);
    }

    private Tipo tipoElementoDeArreglo(ColeccionContext ctx, Arreglo arreglo) {
        List<Integer> dimensiones = arreglo.getDimensiones();
        if (dimensiones.size() <= 1) return arreglo.getTipoElemento();
        List<Integer> restantes = new ArrayList<>(dimensiones.subList(1, dimensiones.size()));
        return ctx.registrarArreglo(arreglo.getTipoElemento(), restantes);
    }

    @Override
    public List<NodoAST> hijos() {
        return List.copyOf(elementos);
    }
}
