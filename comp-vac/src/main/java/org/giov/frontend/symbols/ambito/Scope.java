package org.giov.frontend.symbols.ambito;

import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.Tipo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record Scope(
        Scope padre,
        String nombre,
        Map<String, Simbolo> simbolos,
        List<Scope> hijos,
        Map<String, List<Simbolo>> sobrecargas
) {

    public Scope(Scope padre, String nombre, Map<String, Simbolo> simbolos) {
        this(padre, nombre, simbolos, new ArrayList<>(), new LinkedHashMap<>());
    }

    public void agregarHijo(Scope hijo) {
        hijos.add(hijo);
    }

    public boolean insertar(String nombre, Simbolo sym) {
        if (simbolos.containsKey(nombre)) return false;
        simbolos.put(nombre, sym);
        return true;
    }

    /**
     * Inserta una función o método permitiendo sobrecargas con el mismo nombre
     * siempre que la lista de tipos de parámetros sea distinta.
     */
    public boolean insertarFuncion(String nombre, Simbolo sym) {
        Simbolo existente = simbolos.get(nombre);
        if (existente == null) {
            simbolos.put(nombre, sym);
            sobrecargas.computeIfAbsent(nombre, k -> new ArrayList<>()).add(sym);
            return true;
        }
        if (!existente.esFuncion() || !sym.esFuncion()) return false;
        List<Simbolo> lista = sobrecargas.computeIfAbsent(nombre, k -> new ArrayList<>());
        if (!lista.contains(existente)) lista.add(existente);
        for (Simbolo candidato : lista) {
            if (mismaFirma(candidato, sym)) return false;
        }
        lista.add(sym);
        return true;
    }

    private static boolean mismaFirma(Simbolo a, Simbolo b) {
        List<Tipo> pa = a.getTiposParametros();
        List<Tipo> pb = b.getTiposParametros();
        if (pa.size() != pb.size()) return false;
        for (int i = 0; i < pa.size(); i++) {
            Tipo ta = pa.get(i);
            Tipo tb = pb.get(i);
            if (ta != tb && (ta == null || tb == null
                    || !Objects.equals(ta.getNombre(), tb.getNombre()))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Devuelve todos los símbolos asociados a {@code nombre} en este scope,
     * incluyendo las sobrecargas de funciones/métodos si existen.
     */
    public List<Simbolo> todos(String nombre) {
        List<Simbolo> lista = sobrecargas.get(nombre);
        if (lista != null) return List.copyOf(lista);
        Simbolo simbolo = simbolos.get(nombre);
        return simbolo == null ? List.of() : List.of(simbolo);
    }

    public Simbolo get(String nombre) {
        Scope actual = this;
        while (actual != null) {
            Simbolo sym = actual.simbolos.get(nombre);
            if (sym != null) return sym;
            actual = actual.padre;
        }
        return null;
    }

    public boolean esGlobal() {
        return padre == null;
    }
}
