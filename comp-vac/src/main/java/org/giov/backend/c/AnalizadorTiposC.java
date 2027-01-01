package org.giov.backend.c;

import org.giov.intermediatecode.tac.Cuadrupla;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.Tipo;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.UnaryOperator;

final class AnalizadorTiposC {

    private final List<Cuadrupla> cuadruplas;
    private final Map<String, Simbolo> simbolosFunciones;
    private final Map<String, Tipo> retornosConocidos;
    private final Map<String, String> tiposVariablesFuente;
    private final BiFunction<String, Integer, String> resolverFuncion;
    private final BiFunction<String, String, Tipo> buscarCampo;
    private final UnaryOperator<String> normalizarTipo;
    private final BiPredicate<String, String> esAsignable;

    private final Map<String, String> retornosInferidos = new HashMap<>();
    /** Tipo del valor guardado por un operando o variable. */
    private final Map<String, String> tipoBase = new HashMap<>();
    /** Tipo de los elementos cuando un operando representa un arreglo. */
    private final Map<String, String> tipoElementoArreglo = new HashMap<>();

    AnalizadorTiposC(List<Cuadrupla> cuadruplas,
                     Map<String, Simbolo> simbolosFunciones,
                     Map<String, Tipo> retornosConocidos,
                     Map<String, String> tiposVariablesFuente,
                     BiFunction<String, Integer, String> resolverFuncion,
                     BiFunction<String, String, Tipo> buscarCampo,
                     UnaryOperator<String> normalizarTipo,
                     BiPredicate<String, String> esAsignable) {
        this.cuadruplas = cuadruplas;
        this.simbolosFunciones = simbolosFunciones;
        this.retornosConocidos = retornosConocidos;
        this.tiposVariablesFuente = tiposVariablesFuente;
        this.resolverFuncion = resolverFuncion;
        this.buscarCampo = buscarCampo;
        this.normalizarTipo = normalizarTipo;
        this.esAsignable = esAsignable;
    }

    void reiniciar() {
        tipoBase.clear();
        tipoElementoArreglo.clear();
        retornosInferidos.clear();
    }

    void analizar() {
        Map<String, Map<Integer, String>> parametrosVariables = new LinkedHashMap<>();
        String fn = null;
        for (Cuadrupla c : cuadruplas) {
            if ("func_begin".equals(c.op())) {
                fn = c.arg1();
                continue;
            }
            if ("func_end".equals(c.op())) {
                fn = null;
                continue;
            }
            if ("param_decl".equals(c.op())) {
                int indice = parseInt(c.arg1());
                String variable = c.arg2();
                if (fn == null || variable == null) continue;
                parametrosVariables.computeIfAbsent(fn, ignorado -> new TreeMap<>())
                        .putIfAbsent(indice, variable);
                asignarTipoParametro(fn, indice, variable);
            }
        }

        for (int iteracion = 0; iteracion < 12; iteracion++) {
            boolean cambio = false;
            fn = null;
            Map<Integer, String> tiposArgumentos = new TreeMap<>();
            for (Cuadrupla c : cuadruplas) {
                String op = c.op();
                String a1 = c.arg1();
                String a2 = c.arg2();
                String r = c.resultado();
                switch (op) {
                    case "func_begin" -> {
                        fn = a1;
                        tiposArgumentos.clear();
                    }
                    case "func_end" -> {
                        fn = null;
                        tiposArgumentos.clear();
                    }
                    case "arg" -> {
                        String tipo = tipoDe(a2);
                        if (tipo != null) tiposArgumentos.put(parseInt(a1), tipo);
                    }
                    case "=" -> cambio |= propagarTipo(r, a1);
                    case "new" -> {
                        if (a2 != null) {
                            cambio |= marcarArreglo(r, a1);
                        } else if (a1 != null) {
                            cambio |= fijarTipoBase(r, a1);
                        }
                    }
                    case "new_array" -> {
                        cambio |= marcarArreglo(r, a1);
                        tiposArgumentos.clear();
                    }
                    case "new_array_init" -> {
                        cambio |= marcarArreglo(r, "?");
                        tiposArgumentos.clear();
                    }
                    case "SCAN_INT" -> cambio |= fijarTipoBase(r, "int");
                    case "SCAN_FLOAT" -> cambio |= fijarTipoBase(r, "double");
                    case "SCAN_CHAR" -> cambio |= fijarTipoBase(r, "char");
                    case "SCAN_TEXT" -> cambio |= fijarTipoBase(r, "String");
                    case "concat" -> cambio |= fijarTipoBase(r, "String");
                    case "convert" -> {
                        String tipo = normalizarTipoToken(a2);
                        if (tipo != null) cambio |= fijarTipoBase(r, tipo);
                    }
                    case "!", "==", "===", "!=", "<", ">", "<=", ">=", "&&", "||" ->
                            cambio |= fijarTipoBase(r, "bool");
                    case "+", "-", "*", "/", "%" -> {
                        String tipoIzq = tipoDe(a1);
                        String tipoDer = tipoDe(a2);
                        String tipoResultado;
                        if (a2 == null) {
                            tipoResultado = tipoIzq;
                        } else if ("double".equals(tipoIzq) || "double".equals(tipoDer)) {
                            tipoResultado = "double";
                        } else if ("int".equals(tipoIzq) || "int".equals(tipoDer)) {
                            tipoResultado = "int";
                        } else {
                            tipoResultado = null;
                        }
                        if (tipoResultado != null) cambio |= fijarTipoBase(r, tipoResultado);
                    }
                    case "get_field" -> {
                        String tipoCampoBase = tipoDe(a1);
                        Tipo campo = buscarCampo.apply(tipoCampoBase, a2);
                        if (campo instanceof Arreglo arreglo) {
                            cambio |= marcarArreglo(r, arreglo.getTipoElemento().getNombre());
                        } else if (campo != null) {
                            cambio |= fijarTipoBase(r, campo.getNombre());
                        }
                    }
                    case "field_addr" -> {
                        String tipoCampoBase = tipoDe(a1);
                        Tipo campo = buscarCampo.apply(tipoCampoBase, a2);
                        if (campo != null && !(campo instanceof Arreglo)) {
                            cambio |= fijarTipoBase(r, campo.getNombre());
                        }
                    }
                    case "call" -> {
                        String funcion = resolverFuncion.apply(a1, parseInt(a2));
                        if (funcion != null && r != null) {
                            Tipo retorno = retornosConocidos.get(funcion);
                            if (retorno != null) {
                                if (retorno instanceof Arreglo arreglo) {
                                    cambio |= marcarArreglo(r,
                                            arreglo.getTipoElemento().getNombre());
                                } else {
                                    cambio |= fijarTipoBase(r, retorno.getNombre());
                                }
                            } else {
                                String inferido = retornosInferidos.get(funcion);
                                if (inferido != null) cambio |= fijarTipoBase(r, inferido);
                            }
                        }
                        if (funcion != null) {
                            Map<Integer, String> parametros = parametrosVariables.get(funcion);
                            if (parametros != null) {
                                for (Map.Entry<Integer, String> entrada : tiposArgumentos.entrySet()) {
                                    String variable = parametros.get(entrada.getKey());
                                    if (variable != null) {
                                        cambio |= fijarTipoBase(variable, entrada.getValue());
                                    }
                                }
                            }
                        }
                        tiposArgumentos.clear();
                    }
                    case "return" -> {
                        if (fn != null && a1 != null) {
                            String tipo = tipoDe(a1);
                            if (tipo != null && !tipo.equals(retornosInferidos.get(fn))) {
                                retornosInferidos.put(fn, tipo);
                                cambio = true;
                            }
                        }
                    }
                    default -> { }
                }
            }
            if (!cambio) break;
        }
    }

    private void asignarTipoParametro(String fn, int indice, String variable) {
        Simbolo simbolo = simbolosFunciones.get(fn);
        boolean esMiembro = fn.contains("::")
                || (simbolo != null && simbolo.getClaseDeclarante() != null);
        if (esMiembro && indice == 0) {
            String tipoClase;
            if (simbolo != null && simbolo.getClaseDeclarante() != null) {
                tipoClase = simbolo.getClaseDeclarante();
            } else {
                tipoClase = fn.substring(0, fn.indexOf("::"));
            }
            fijarTipoBase(variable, tipoClase);
            return;
        }
        if (simbolo == null) return;
        int indiceExplicito = esMiembro ? indice - 1 : indice;
        List<Tipo> tipos = simbolo.getTiposParametros();
        if (indiceExplicito < 0 || indiceExplicito >= tipos.size()) return;
        Tipo tipo = tipos.get(indiceExplicito);
        if (tipo instanceof Arreglo arreglo) {
            marcarArreglo(variable, arreglo.getTipoElemento().getNombre());
        } else if (tipo != null) {
            fijarTipoBase(variable, tipo.getNombre());
        }
    }

    private boolean propagarTipo(String destino, String fuente) {
        if (destino == null || esAccesoArreglo(destino)) return false;
        String elemento = elementoDeArregloOperando(fuente);
        if (elemento != null) return marcarArreglo(destino, elemento);
        String tipo = tipoDe(fuente);
        if (tipo == null || "?".equals(tipo) || "null".equals(tipo)) return false;
        String existente = tipoBase.get(destino);
        if ("char".equals(existente)
                && ("int".equals(tipo) || "double".equals(tipo) || "bool".equals(tipo))) {
            return false;
        }
        return fijarTipoBase(destino, tipo);
    }

    private boolean fijarTipoBase(String destino, String tipo) {
        if (destino == null || tipo == null) return false;
        String normalizado = normalizarTipo.apply(tipo);
        if ("?".equals(normalizado) || "null".equals(normalizado)
                || esAccesoArreglo(destino) || destino.startsWith("*")) {
            return false;
        }
        String existente = tipoBase.get(destino);
        if (existente != null && !existente.equals(normalizado)) {
            boolean numerico = sonTiposCompatibles(existente, normalizado);
            boolean destinoAceptaOrigen = esAsignable.test(existente, normalizado);
            boolean origenAceptaDestino = esAsignable.test(normalizado, existente);
            if (!numerico && !destinoAceptaOrigen && !origenAceptaDestino) {
                throw new IllegalStateException(
                        "Tipo incompatible para '" + destino + "': era '" + existente
                                + "', se intentó asignar '" + normalizado + "'");
            }
            if (!numerico && destinoAceptaOrigen && !origenAceptaDestino) {
                return tipoElementoArreglo.remove(destino) != null;
            }
        }
        boolean cambio = tipoElementoArreglo.remove(destino) != null;
        if (!normalizado.equals(existente)) {
            tipoBase.put(destino, normalizado);
            cambio = true;
        }
        return cambio;
    }

    private boolean sonTiposCompatibles(String actual, String nuevo) {
        return ("int".equals(actual) && "double".equals(nuevo))
                || ("double".equals(actual) && "int".equals(nuevo));
    }

    private boolean marcarArreglo(String destino, String tipoElemento) {
        if (destino == null || esAccesoArreglo(destino) || destino.startsWith("*")) {
            return false;
        }
        String elemento = (tipoElemento == null || tipoElemento.isBlank()) ? "?" : tipoElemento;
        if (!"?".equals(elemento)) elemento = normalizarTipo.apply(elemento);
        boolean cambio = tipoBase.remove(destino) != null;
        if (!elemento.equals(tipoElementoArreglo.get(destino))) {
            tipoElementoArreglo.put(destino, elemento);
            cambio = true;
        }
        return cambio;
    }

    String tipoDe(String operando) {
        if (operando == null) return null;
        if (LiteralesC.esCadenaLiteral(operando)) return "String";
        if (LiteralesC.esCaracterLiteral(operando)) return "char";
        if ("true".equals(operando) || "false".equals(operando)) return "bool";
        if (LiteralesC.esNumeroEntero(operando)) return "int";
        if (LiteralesC.esNumeroDecimal(operando)) return "double";
        if ("null".equals(operando)) return "null";
        if (esAccesoArreglo(operando)) {
            String base = baseAcceso(operando);
            String elemento = tipoElementoArreglo.get(base);
            return elemento == null || "?".equals(elemento) ? null : elemento;
        }
        String tipo = tipoBase.get(operando);
        if (tipo != null) return tipo;
        if (tiposVariablesFuente != null) {
            String[] partes = operando.split("\\$");
            if (partes.length >= 2) {
                String nombre = partes[partes.length - 2];
                tipo = tiposVariablesFuente.get(nombre);
                if (tipo != null) return tipo;
            }
            return tiposVariablesFuente.get(operando);
        }
        return null;
    }

    private String elementoDeArregloOperando(String operando) {
        if (operando == null || esAccesoArreglo(operando)) return null;
        return tipoElementoArreglo.get(operando);
    }

    private String normalizarTipoToken(String token) {
        return "float".equals(token) ? "double" : token;
    }

    private boolean esAccesoArreglo(String s) {
        return s != null && s.indexOf('[') > 0 && s.endsWith("]");
    }

    private String baseAcceso(String s) {
        return s.substring(0, s.indexOf('['));
    }

    private int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }
}