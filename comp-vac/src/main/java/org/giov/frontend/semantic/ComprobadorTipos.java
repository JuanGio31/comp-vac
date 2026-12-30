package org.giov.frontend.semantic;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.types.Tipo;

public final class ComprobadorTipos {
    private final ColeccionContext ctx;

    ComprobadorTipos(ColeccionContext ctx) {
        this.ctx = ctx;
    }

    public Tipo validarAsignacion(NodoAST nodo, Tipo destino, Tipo origen, String contexto) {
        if (destino == null || origen == null) return ctx.error();
        if (destino.esError()) return destino;
        if (origen.esError()) return destino;
        if (destino.esAsignableDesde(origen)) return destino;

        ctx.reportar(nodo, "Tipo incompatible en " + contexto + ": se esperaba "
                + destino.getNombre() + " pero se encontró " + origen.getNombre());
        return ctx.error();
    }

    public Tipo tipoOperacionCompuesta(NodoAST nodo, String operador, Tipo destino, Tipo valor) {
        if (destino == null || valor == null) return ctx.error();
        if ("%".equals(operador)) return tipoModulo(nodo, destino, valor);

        Tipo resultado = destino.tipoAritmetico(operador, valor, ctx.tablaTipos());
        if (resultado != null) return resultado;

        ctx.reportar(nodo, "La operación '" + operador
                + "=' no es válida para los tipos "
                + destino.getNombre() + " y " + valor.getNombre());
        return ctx.error();
    }

    public void verificarBooleano(NodoAST nodo, Tipo tipo, String contexto) {
        if (tipo == null || tipo.esError()) return;
        if (!tipo.esBooleano()) {
            ctx.reportar(nodo, "La condición de " + contexto
                    + " debe ser de tipo bool, pero es " + tipo.getNombre());
        }
    }

    public Tipo tipoOperacionBinaria(NodoAST nodo, String operador, Tipo izquierda, Tipo derecha) {
        if (izquierda == null || izquierda.esError() || derecha == null || derecha.esError()) {
            return ctx.error();
        }

        String op = operador == null ? "" : operador;
        return switch (op) {
            case "+", "-", "*", "/" -> tipoAritmetico(nodo, op, izquierda, derecha);
            case "%" -> tipoModulo(nodo, izquierda, derecha);
            case "<", ">", "<=", ">=" -> tipoRelacional(nodo, op, izquierda, derecha);
            case "==", "!=" -> tipoIgualdad(nodo, op, izquierda, derecha);
            case "&&", "||" -> tipoLogico(nodo, op, izquierda, derecha);
            default -> {
                ctx.reportar(nodo, "Operador binario no soportado: " + op);
                yield ctx.error();
            }
        };
    }

    private Tipo tipoModulo(NodoAST nodo, Tipo izquierda, Tipo derecha) {
        if (izquierda == null || izquierda.esError() || derecha == null || derecha.esError()) {
            return ctx.error();
        }
        if ("int".equals(izquierda.getNombre()) && "int".equals(derecha.getNombre())) {
            return ctx.getTipo("int");
        }

        ctx.reportar(nodo, "El operador '%' requiere operandos de tipo int, pero se encontró "
                + izquierda.getNombre() + " y " + derecha.getNombre());
        return ctx.error();
    }

    public Tipo tipoOperacionUnaria(NodoAST nodo, String operador, Tipo operando) {
        if (operando == null || operando.esError()) return ctx.error();

        String op = operador == null ? "" : operador;
        return switch (op) {
            case "!" -> {
                if (!operando.esBooleano()) {
                    ctx.reportar(nodo, "El operador '!' requiere un operando bool, pero se encontró "
                            + operando.getNombre());
                    yield ctx.error();
                }
                yield ctx.getTipo("bool");
            }
            case "+", "-", "++", "--" -> {
                if (!operando.esNumerico()) {
                    String claseOperador = "+".equals(op) || "-".equals(op) ? "unario " : "";
                    ctx.reportar(nodo, "El operador " + claseOperador + "'" + op
                            + "' requiere un operando numérico, pero se encontró "
                            + operando.getNombre());
                    yield ctx.error();
                }
                yield "+".equals(op) || "-".equals(op)
                        ? operando.promoverCon(operando, ctx.tablaTipos()) : operando;
            }
            default -> {
                ctx.reportar(nodo, "Operador unario no soportado: " + op);
                yield ctx.error();
            }
        };
    }

    public Tipo tipoComun(NodoAST nodo, Tipo izquierda, Tipo derecha, String contexto) {
        if (izquierda == null || izquierda.esError()) {
            return derecha == null ? ctx.error() : derecha;
        }
        if (derecha == null || derecha.esError()) return izquierda;

        Tipo comun = izquierda.tipoComunCon(derecha, ctx.tablaTipos());
        if (comun != null) return comun;

        ctx.reportar(nodo, "Tipos incompatibles en " + contexto + ": "
                + izquierda.getNombre() + " y " + derecha.getNombre());
        return ctx.error();
    }

    private Tipo tipoAritmetico(NodoAST nodo, String operador, Tipo izquierda, Tipo derecha) {
        Tipo resultado = izquierda.tipoAritmetico(operador, derecha, ctx.tablaTipos());
        if (resultado != null) return resultado;

        if ("+".equals(operador)) {
            ctx.reportar(nodo, "El operador '" + operador
                    + "' requiere operandos numéricos, char o String, pero se encontró "
                    + izquierda.getNombre() + " y " + derecha.getNombre());
        } else {
            ctx.reportar(nodo, "El operador '" + operador
                    + "' requiere operandos numéricos, pero se encontró "
                    + izquierda.getNombre() + " y " + derecha.getNombre());
        }
        return ctx.error();
    }

    private Tipo tipoRelacional(NodoAST nodo, String operador, Tipo izquierda, Tipo derecha) {
        if (izquierda.esNumerico() && derecha.esNumerico()) return ctx.getTipo("bool");

        ctx.reportar(nodo, "El operador relacional '" + operador
                + "' requiere operandos numéricos, pero se encontró "
                + izquierda.getNombre() + " y " + derecha.getNombre());
        return ctx.error();
    }

    private Tipo tipoIgualdad(NodoAST nodo, String operador, Tipo izquierda, Tipo derecha) {
        if (izquierda.esAsignableDesde(derecha) || derecha.esAsignableDesde(izquierda)) {
            return ctx.getTipo("bool");
        }

        ctx.reportar(nodo, "No se pueden comparar con '" + operador + "' los tipos "
                + izquierda.getNombre() + " y " + derecha.getNombre());
        return ctx.error();
    }

    private Tipo tipoLogico(NodoAST nodo, String operador, Tipo izquierda, Tipo derecha) {
        if (izquierda.esBooleano() && derecha.esBooleano()) return ctx.getTipo("bool");

        ctx.reportar(nodo, "El operador lógico '" + operador
                + "' requiere operandos bool, pero se encontró "
                + izquierda.getNombre() + " y " + derecha.getNombre());
        return ctx.error();
    }
}