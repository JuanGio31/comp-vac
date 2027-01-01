package org.giov.backend.c;

import org.giov.intermediatecode.tac.Cuadrupla;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.symbols.ambito.Scope;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.compuestos.Clase;
import org.giov.frontend.types.Tipo;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class FuncionesC {

    private final ColeccionContext contexto;
    private final Map<String, Simbolo> simbolos = new HashMap<>();
    private final Map<String, Tipo> retornosConocidos = new HashMap<>();
    private final Map<String, String> tiposVariables = new LinkedHashMap<>();
    private final Map<String, String> nombres = new LinkedHashMap<>();
    private final Set<String> etiquetas = new LinkedHashSet<>();

    FuncionesC(ColeccionContext contexto) {
        this.contexto = contexto;
        if (contexto != null && contexto.tablaSimbolos().getScopeGlobal() != null) {
            recolectarSimbolos(contexto.tablaSimbolos().getScopeGlobal());
        }
    }

    Map<String, Simbolo> simbolos() {
        return simbolos;
    }

    Map<String, Tipo> retornosConocidos() {
        return retornosConocidos;
    }

    Map<String, String> tiposVariables() {
        return tiposVariables;
    }

    Map<String, String> nombres() {
        return nombres;
    }

    void reiniciar() {
        nombres.clear();
        etiquetas.clear();
    }

    void preparar(List<Cuadrupla> cuadruplas) {
        for (Cuadrupla cuadrupla : cuadruplas) {
            if (!"func_begin".equals(cuadrupla.op()) || cuadrupla.arg1() == null) continue;
            String nombre = cuadrupla.arg1();
            if (esMain(nombre)) continue;
            etiquetas.add(nombre);
            nombres.putIfAbsent(nombre, nombreC(nombre));
        }
    }

    /**
     * Resuelve el nombre de una llamada TAC a la etiqueta de su símbolo.
     */
    String resolver(String nombre, int cantidadArgumentos) {
        if (nombre == null) return null;
        if (etiquetas.contains(nombre) || nombres.containsKey(nombre)) {
            return nombre;
        }
        if (contexto != null) {
            for (Simbolo simbolo : simbolos.values()) {
                if (!simbolo.getNombre().equals(nombre)) continue;
                if (simbolo.getTiposParametros().size() != cantidadArgumentos) continue;
                String etiqueta = etiquetaSimbolo(simbolo);
                if (etiquetas.contains(etiqueta) || nombres.containsKey(etiqueta)) {
                    return etiqueta;
                }
            }
        }
        return etiquetas.stream()
                .filter(etiqueta -> etiqueta.startsWith(nombre + "_")
                        || etiqueta.endsWith("::" + nombre)
                        || etiqueta.contains("::" + nombre + "_")
                        || etiqueta.equals(nombre))
                .findFirst()
                .orElse(nombre);
    }

    /**
     * Convierte una etiqueta TAC en un identificador válido de C.
     */
    String nombreC(String funcion) {
        if (funcion == null || funcion.isBlank()) return "funcion";
        return funcion.replace("::", "_").replace('$', '_').replaceAll("[^A-Za-z0-9_]", "_");
    }

    boolean esMain(String funcion) {
        return funcion != null && ("main".equals(funcion) || funcion.startsWith("main_"));
    }

    private void recolectarSimbolos(Scope scope) {
        if (scope == null) return;
        for (String nombre : scope.simbolos().keySet()) {
            for (Simbolo simbolo : scope.todos(nombre)) {
                if (!simbolo.esFuncion()) {
                    if (simbolo.getTipo() != null && !simbolo.getTipo().esError()) {
                        tiposVariables.putIfAbsent(simbolo.getNombre(), simbolo.getTipo().getNombre());
                    }
                    continue;
                }
                String etiqueta = etiquetaSimbolo(simbolo);
                simbolos.putIfAbsent(etiqueta, simbolo);
                Tipo tipo = simbolo.getTipo();
                if (tipo != null && !tipo.esVoid() && !tipo.esError()) {
                    retornosConocidos.putIfAbsent(etiqueta, tipo);
                }
            }
        }
        for (Scope hijo : scope.hijos()) recolectarSimbolos(hijo);
    }

    private String etiquetaSimbolo(Simbolo simbolo) {
        String firma = simbolo.getNombre();
        if (!simbolo.getTiposParametros().isEmpty()) {
            firma += "_" + simbolo.getTiposParametros().stream()
                    .map(this::tokenTipo)
                    .reduce((izq, der) -> izq + "_" + der)
                    .orElse("");
        }
        return simbolo.getClaseDeclarante() == null
                ? firma
                : simbolo.getClaseDeclarante() + "::" + firma;
    }

    /**
     * Codifica un tipo para construir la etiqueta de una función.
     */
    private String tokenTipo(Tipo tipo) {
        String nombre = tipo instanceof Clase clase ? clase.getIdentificador() : tipo.getNombre();
        return nombre.replace("_", "__")
                .replace(".", "_p_")
                .replace("[", "_l_")
                .replace("]", "_r_")
                .replace(",", "_c_");
    }
}