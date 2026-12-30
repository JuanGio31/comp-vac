package org.giov.frontend.semantic.resolucion;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.nodos.expresiones.NodoAcceso;
import org.giov.frontend.ast.nodos.expresiones.NodoThis;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.compuestos.TipoCompuesto;

import java.util.List;

/**
 * Resuelve las operaciones semánticas asociadas a accesos: identificadores,
 * indexación y acceso a miembros de tipos compuestos.
 */
public final class ResolutorAcceso {
    private ResolutorAcceso() {
    }

    /**
     * Analiza semánticamente un acceso según su forma.
     */
    public static Tipo analizarAcceso(ColeccionContext ctx, NodoAcceso acceso) {
        return switch (acceso.getForma()) {
            case IDENTIFICADOR -> resolverIdentificador(ctx, acceso, acceso.getNombreMiembro());
            case LLAMADA_GLOBAL -> ValidadorLlamadas.invocarGlobal(ctx,
                    acceso.getNombreMiembro(), acceso.getArgsLlamada(), acceso);
            case MIEMBRO -> resolverAccesoMiembro(ctx, acceso);
            case INDICE -> resolverAccesoIndexado(ctx, acceso);
            case LLAMADA_ENCADENADA -> resolverLlamadaEncadenada(ctx, acceso);
        };
    }

    /**
     * Indica si un acceso puede usarse como destino de asignación o de
     * operadores de incremento/decremento.
     */
    public static boolean esDestinoAsignable(ColeccionContext ctx, NodoAcceso acceso) {
        return switch (acceso.getForma()) {
            case IDENTIFICADOR -> esVariableRaizAsignable(ctx, acceso);
            case MIEMBRO, INDICE -> acceso.getBase() instanceof NodoThis
                    || acceso.getBase() instanceof NodoAcceso base
                    && esDestinoAsignable(ctx, base);
            case LLAMADA_GLOBAL, LLAMADA_ENCADENADA -> false;
        };
    }

    private static boolean esVariableRaizAsignable(ColeccionContext ctx, NodoAcceso acceso) {
        String nombre = acceso.getNombreMiembro();
        if (nombre == null) return false;
        Simbolo simbolo = ctx.tablaSimbolos().get(nombre);
        return simbolo != null && (simbolo.esVariable() || simbolo.esParametro());
    }

    private static Tipo resolverAccesoIndexado(ColeccionContext ctx, NodoAcceso acceso) {
        Tipo tipoBase = acceso.getBase().analizarSemantica(ctx);
        return aplicarIndices(ctx, acceso, tipoBase, acceso.getIndices());
    }

    private static Tipo resolverAccesoMiembro(ColeccionContext ctx, NodoAcceso acceso) {
        Tipo tipoBase = acceso.getBase().analizarSemantica(ctx);
        return validarMiembro(ctx, acceso, tipoBase, acceso.getNombreMiembro());
    }

    private static Tipo resolverLlamadaEncadenada(ColeccionContext ctx, NodoAcceso acceso) {
        if (acceso.getBase() instanceof NodoAcceso objetivo) {
            if (objetivo.getForma() == NodoAcceso.FormaAcceso.IDENTIFICADOR) {
                return invocarAccesoGlobal(ctx, acceso, objetivo);
            }
            if (objetivo.getForma() == NodoAcceso.FormaAcceso.MIEMBRO) {
                return ValidadorLlamadas.invocarMetodo(ctx, objetivo.getBase(),
                        objetivo.getNombreMiembro(), acceso.getArgsLlamada(), acceso, objetivo);
            }
        }
        ctx.reportar(acceso, "Llamada no válida");
        return ctx.error();
    }

    private static Tipo invocarAccesoGlobal(ColeccionContext ctx, NodoAcceso acceso,
                                            NodoAcceso objetivo) {
        List<Simbolo> candidatos = ctx.tablaSimbolos().getTodos(objetivo.getNombreMiembro());
        if (candidatos.isEmpty()) {
            ctx.reportar(objetivo, "Símbolo no declarado: " + objetivo.getNombreMiembro());
            return ctx.error();
        }
        Tipo retorno = ValidadorLlamadas.invocarCandidatos(ctx, candidatos,
                acceso.getArgsLlamada(), acceso, objetivo.getNombreMiembro());
        ctx.registrarTipo(objetivo, retorno);
        return retorno;
    }

    public static Tipo resolverIdentificador(ColeccionContext ctx, NodoAcceso acceso,
                                             String nombre) {
        Simbolo simbolo = ctx.tablaSimbolos().get(nombre);
        if (simbolo == null) {
            ctx.reportar(acceso, "Símbolo no declarado: " + nombre);
            return ctx.error();
        }
        // En Y un acceso a función sin paréntesis explícitos puede representar
        // una llamada sin argumentos; se resuelve por la categoría del símbolo.
        if (simbolo.esFuncion() || simbolo.esMain()) {
            return ValidadorLlamadas.invocarCandidatos(ctx, ctx.tablaSimbolos().getTodos(nombre),
                    List.of(), acceso, nombre);
        }
        if (simbolo.getTipo() == null) {
            ctx.reportar(acceso, "El símbolo '" + nombre + "' no tiene tipo");
            return ctx.error();
        }
        if (!ctx.validarAcceso(acceso, simbolo)) return ctx.error();
        ctx.registrarSimboloResuelto(acceso, simbolo);
        return simbolo.getTipo();
    }

    public static Tipo aplicarIndices(ColeccionContext ctx, NodoAST nodo, Tipo tipoBase,
                                      List<NodoExpresion> indices) {
        Tipo actual = tipoBase;
        for (NodoExpresion indice : indices) {
            if (indice == null) continue;
            Tipo tipoIndice = indice.analizarSemantica(ctx);
            ctx.comprobadorTipos().validarAsignacion(
                    indice, ctx.getTipo("int"), tipoIndice, "índice de arreglo");

            if (actual == null || actual.esError()) continue;
            if (actual instanceof Arreglo arreglo) {
                validarIndiceConstante(ctx, indice, arreglo);
                actual = ctx.tipoElementoTrasIndice(arreglo);
            } else {
                ctx.reportar(nodo, "No se puede indexar un valor de tipo " + actual.getNombre());
                actual = ctx.error();
            }
        }
        return actual;
    }

    private static void validarIndiceConstante(ColeccionContext ctx, NodoExpresion indice,
                                               Arreglo arreglo) {
        Integer valor = EvaluadorConstantes.entero(indice);
        List<Integer> dimensiones = arreglo.getDimensiones();
        if (valor == null || dimensiones.isEmpty()) return;

        int tamano = dimensiones.get(0);
        if (tamano > 0 && (valor < 0 || valor >= tamano)) {
            ctx.reportar(indice, "IndexPointerException: índice " + valor
                    + " fuera de los límites del arreglo de tamaño " + tamano);
        }
    }

    public static Tipo validarMiembro(ColeccionContext ctx, NodoAST nodo, Tipo tipoBase,
                                      String nombre) {
        if (tipoBase == null || tipoBase.esError()) return ctx.error();
        if (tipoBase instanceof TipoCompuesto compuesto) {
            Tipo campo = compuesto.buscarCampo(nombre);
            if (campo == null) {
                ctx.reportar(nodo, "El campo '" + nombre + "' no existe en el tipo "
                        + compuesto.getNombre());
                return ctx.error();
            }
            if (!ctx.validarAcceso(nodo, compuesto.buscarSimboloCampo(nombre))) return ctx.error();
            return campo;
        }
        ctx.reportar(nodo, "No se puede acceder al miembro '" + nombre
                + "' sobre un valor de tipo " + tipoBase.getNombre());
        return ctx.error();
    }
}
