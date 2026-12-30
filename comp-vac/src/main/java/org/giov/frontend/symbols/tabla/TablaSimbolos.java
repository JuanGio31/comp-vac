package org.giov.frontend.symbols.tabla;

import org.giov.frontend.symbols.ambito.Scope;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.Tipo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

public class TablaSimbolos {
    private final Scope global;
    private Scope actual;

    public TablaSimbolos() {
        this.global = new Scope(null, "global", new LinkedHashMap<>());
        this.actual = global;
    }

    public void entrarScope(String nombre) {
        Scope nuevo = new Scope(actual, nombre, new LinkedHashMap<>());
        actual.agregarHijo(nuevo);
        actual = nuevo;
    }

    public void salirScope() {
        if (actual.esGlobal()) throw new IllegalStateException("No hay más scopes");
        actual = actual.padre();
    }

    public boolean insertar(String nombre, Simbolo sym) {
        return actual.insertar(nombre, sym);
    }

    public boolean insertarFuncion(String nombre, Simbolo sym) {
        return actual.insertarFuncion(nombre, sym);
    }

    public Simbolo get(String nombre) {
        return actual.get(nombre);
    }

    /**
     * Devuelve todos los símbolos con {@code nombre} del scope más cercano que
     * lo declare. Para métodos/funciones incluye todas sus sobrecargas.
     */
    public List<Simbolo> getTodos(String nombre) {
        Scope scope = actual;
        while (scope != null) {
            if (scope.simbolos().containsKey(nombre)) {
                return scope.todos(nombre);
            }
            scope = scope.padre();
        }
        return List.of();
    }

    public Scope getScopeActual() {
        return actual;
    }

    public Scope getScopeGlobal() {
        return global;
    }

    public List<FilaSimbolo> aFilaDeTabla() {
        List<FilaSimbolo> filas = new ArrayList<>();
        recolectarFilas(global, filas);
        return filas;
    }

    private void recolectarFilas(Scope scope, List<FilaSimbolo> filas) {
        for (String nombre : scope.simbolos().keySet()) {
            for (Simbolo simbolo : scope.todos(nombre)) {
                Tipo tipo = simbolo.getTipo();
                String nombreTipo = tipo == null ? "-" : tipo.getNombre();
                String parametros = simbolo.getTiposParametros().stream()
                        .map(Tipo::getNombre)
                        .collect(Collectors.joining(", "));
                filas.add(new FilaSimbolo(
                        scope.nombre(),
                        simbolo.getNombre(),
                        simbolo.getCategoria().name(),
                        nombreTipo,
                        parametros
                ));
            }
        }
        for (Scope hijo : scope.hijos()) {
            recolectarFilas(hijo, filas);
        }
    }
}
