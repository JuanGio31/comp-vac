package org.giov.semantico;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.nodos.expresiones.NodoAcceso;
import org.giov.sym.Simbolo;
import org.giov.tipos.Arreglo;
import org.giov.tipos.Tipo;
import org.giov.tipos.TipoCompuesto;

import java.util.List;

/**
 * Resuelve las operaciones semánticas asociadas a accesos: identificadores,
 * indexación y acceso a miembros de tipos compuestos.
 */
public final class ResolutorAcceso {
    private ResolutorAcceso() {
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
                actual = ctx.tipoElementoTrasIndice(arreglo);
            } else {
                ctx.reportar(nodo, "No se puede indexar un valor de tipo " + actual.getNombre());
                actual = ctx.error();
            }
        }
        return actual;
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
