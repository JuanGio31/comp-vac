package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ValidadorLlamadas;
import org.giov.sym.Simbolo;
import org.giov.tipos.Arreglo;
import org.giov.tipos.Tipo;
import org.giov.tipos.TipoCompuesto;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoAcceso extends NodoExpresion {
    private final NodoExpresion base;
    private final String nombreMiembro;
    private final List<NodoExpresion> indices;
    private final List<NodoExpresion> argsLlamada;

    public NodoAcceso(Posicion posicion, NodoExpresion base, String nombreMiembro,
                      List<NodoExpresion> indices, List<NodoExpresion> argsLlamada) {
        super(posicion);
        this.base = base;
        this.nombreMiembro = nombreMiembro;
        this.indices = listaInmutable(indices);
        this.argsLlamada = listaInmutable(argsLlamada);
    }


    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        return registrarTipo(ctx, resolverTipo(ctx));
    }

    /**
     * Indica si este acceso puede usarse como destino de asignación o de
     * operadores de incremento/decremento.
     */
    public boolean esDestinoAsignable(ColeccionContext ctx) {
        if (!argsLlamada.isEmpty() || esSufijoLlamada()) return false;
        if (base == null) return esVariableRaizAsignable(ctx);
        if (indices.isEmpty() && nombreMiembro == null) return false;
        return base instanceof NodoThis
                || base instanceof NodoAcceso acceso && acceso.esDestinoAsignable(ctx);
    }

    private boolean esSufijoLlamada() {
        return base != null && nombreMiembro == null && indices.isEmpty();
    }

    private boolean esVariableRaizAsignable(ColeccionContext ctx) {
        if (nombreMiembro == null) return false;
        Simbolo simbolo = ctx.tablaSimbolos().get(nombreMiembro);
        return simbolo != null && (simbolo.esVariable() || simbolo.esParametro());
    }

    private Tipo resolverTipo(ColeccionContext ctx) {
        if (base == null) return resolverAccesoRaiz(ctx);
        if (!indices.isEmpty()) return resolverAccesoIndexado(ctx);
        if (nombreMiembro != null) return resolverAccesoMiembro(ctx);
        return resolverLlamadaEncadenada(ctx);
    }

    private Tipo resolverAccesoRaiz(ColeccionContext ctx) {
        if (nombreMiembro == null) {
            ctx.reportar(this, "Acceso inválido sin nombre ni base");
            return ctx.error();
        }
        if (!argsLlamada.isEmpty()) {
            return ValidadorLlamadas.invocarGlobal(ctx, nombreMiembro, argsLlamada, this);
        }

        Simbolo simbolo = ctx.tablaSimbolos().get(nombreMiembro);
        if (!indices.isEmpty()) return resolverIndiceRaiz(ctx, simbolo);
        return resolverIdentificadorRaiz(ctx, simbolo);
    }

    private Tipo resolverIndiceRaiz(ColeccionContext ctx, Simbolo simbolo) {
        if (simbolo == null) {
            ctx.reportar(this, "Símbolo no declarado: " + nombreMiembro);
            return ctx.error();
        }
        Tipo tipoSimbolo = simbolo.getTipo();
        if (tipoSimbolo == null) {
            ctx.reportar(this, "El símbolo '" + nombreMiembro + "' no tiene tipo de valor");
            return ctx.error();
        }
        if (!ctx.validarAcceso(this, simbolo)) return ctx.error();
        return aplicarIndices(ctx, tipoSimbolo, indices, this);
    }

    private Tipo resolverIdentificadorRaiz(ColeccionContext ctx, Simbolo simbolo) {
        if (simbolo == null) {
            ctx.reportar(this, "Símbolo no declarado: " + nombreMiembro);
            return ctx.error();
        }
        // En Y un acceso a función sin paréntesis explícitos puede representar
        // una llamada sin argumentos; se resuelve por la categoría del símbolo.
        if (simbolo.esFuncion() || simbolo.esMain()) {
            return ValidadorLlamadas.invocarCandidatos(ctx, ctx.tablaSimbolos().getTodos(nombreMiembro),
                    List.of(), this, nombreMiembro);
        }
        if (simbolo.getTipo() == null) {
            ctx.reportar(this, "El símbolo '" + nombreMiembro + "' no tiene tipo");
            return ctx.error();
        }
        if (!ctx.validarAcceso(this, simbolo)) return ctx.error();
        return simbolo.getTipo();
    }

    private Tipo resolverAccesoIndexado(ColeccionContext ctx) {
        Tipo tipoBase = base.analizarSemantica(ctx);
        Tipo resultado = aplicarIndices(ctx, tipoBase, indices, this);
        if (nombreMiembro != null) return validarMiembro(ctx, resultado, nombreMiembro, this);
        if (!argsLlamada.isEmpty()) {
            ctx.reportar(this, "No se puede invocar un valor indexado");
            return ctx.error();
        }
        return resultado;
    }

    private Tipo resolverAccesoMiembro(ColeccionContext ctx) {
        Tipo tipoBase = base.analizarSemantica(ctx);
        Tipo tipoMiembro = validarMiembro(ctx, tipoBase, nombreMiembro, this);
        if (!argsLlamada.isEmpty()) {
            ctx.reportar(this, "Acceso a miembro con argumentos no soportado");
            return ctx.error();
        }
        return tipoMiembro;
    }

    private Tipo resolverLlamadaEncadenada(ColeccionContext ctx) {
        if (base instanceof NodoAcceso objetivo) {
            if (objetivo.esAccesoRaizSimple()) return invocarAccesoGlobal(ctx, objetivo);
            if (objetivo.esAccesoMiembroSimple()) {
                return ValidadorLlamadas.invocarMetodo(ctx, objetivo.base, objetivo.nombreMiembro,
                        argsLlamada, this, objetivo);
            }
        }
        ctx.reportar(this, "Llamada no válida");
        return ctx.error();
    }

    private Tipo invocarAccesoGlobal(ColeccionContext ctx, NodoAcceso objetivo) {
        List<Simbolo> candidatos = ctx.tablaSimbolos().getTodos(objetivo.nombreMiembro);
        if (candidatos.isEmpty()) {
            ctx.reportar(objetivo, "Símbolo no declarado: " + objetivo.nombreMiembro);
            return ctx.error();
        }
        Tipo retorno = ValidadorLlamadas.invocarCandidatos(ctx, candidatos, argsLlamada, this,
                objetivo.nombreMiembro);
        ctx.registrarTipo(objetivo, retorno);
        return retorno;
    }

    private boolean esAccesoRaizSimple() {
        return base == null && nombreMiembro != null && indices.isEmpty() && argsLlamada.isEmpty();
    }

    private boolean esAccesoMiembroSimple() {
        return base != null && nombreMiembro != null && indices.isEmpty() && argsLlamada.isEmpty();
    }

    private Tipo aplicarIndices(ColeccionContext ctx, Tipo tipoBase,
                                List<NodoExpresion> listaIndices, NodoAST nodo) {
        Tipo actual = tipoBase;
        for (NodoExpresion indice : listaIndices) {
            if (indice == null) continue;
            Tipo tipoIndice = indice.analizarSemantica(ctx);
            ctx.comprobadorTipos().validarAsignacion(
                    indice, ctx.getTipo("int"), tipoIndice, "índice de arreglo");

            if (actual == null || actual.esError()) continue;
            if (actual instanceof Arreglo arreglo) {
                actual = elementoTrasIndice(ctx, arreglo);
            } else {
                ctx.reportar(nodo, "No se puede indexar un valor de tipo " + actual.getNombre());
                actual = ctx.error();
            }
        }
        return actual;
    }

    private Tipo elementoTrasIndice(ColeccionContext ctx, Arreglo arreglo) {
        List<Integer> dimensiones = arreglo.getDimensiones();
        if (dimensiones.size() <= 1) return arreglo.getTipoElemento();
        List<Integer> restantes = new ArrayList<>(dimensiones.subList(1, dimensiones.size()));
        return ctx.registrarArreglo(arreglo.getTipoElemento(), restantes);
    }

    private Tipo validarMiembro(ColeccionContext ctx, Tipo tipoBase, String nombre, NodoAST nodo) {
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

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        if (base != null) resultado.add(base);
        resultado.addAll(indices);
        resultado.addAll(argsLlamada);
        return List.copyOf(resultado);
    }
}
