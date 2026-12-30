package org.giov.frontend.types.compuestos;

import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.CategoriaTipo;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.especiales.TipoNulo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public abstract class TipoCompuesto extends Tipo {
    private final Map<String, Tipo> campos;
    private final Map<String, Simbolo> simbolosCampos = new LinkedHashMap<>();
    private final Map<String, List<Simbolo>> metodos = new LinkedHashMap<>();
    private final List<Simbolo> constructores = new ArrayList<>();

    public TipoCompuesto(String nombre, CategoriaTipo categoriaTipo, Map<String, Tipo> campos) {
        super(nombre, categoriaTipo);
        this.campos = new LinkedHashMap<>(campos);
    }

    public Tipo buscarCampo(String nombreCampo) {
        return campos.get(nombreCampo);
    }

    public Simbolo buscarSimboloCampo(String nombreCampo) {
        return simbolosCampos.get(nombreCampo);
    }

    public boolean registrarCampo(String nombreCampo, Tipo tipo) {
        if (campos.containsKey(nombreCampo)) return false;
        campos.put(nombreCampo, tipo);
        return true;
    }

    public boolean registrarCampo(String nombreCampo, Tipo tipo, Simbolo simbolo) {
        if (!registrarCampo(nombreCampo, tipo)) return false;
        simbolosCampos.put(nombreCampo, simbolo);
        return true;
    }

    public Set<String> nombresCampos() {
        return campos.keySet();
    }

    public Set<String> nombresMetodos() {
        return metodos.keySet();
    }

    public void registrarMetodo(Simbolo simbolo) {
        if (simbolo == null) return;
        metodos.computeIfAbsent(simbolo.getNombre(), k -> new ArrayList<>()).add(simbolo);
    }

    public void registrarConstructor(Simbolo simbolo) {
        if (simbolo == null) return;
        constructores.add(simbolo);
    }

    public List<Simbolo> buscarMetodos(String nombre) {
        return metodos.getOrDefault(nombre, List.of());
    }

    public List<Simbolo> constructores() {
        return List.copyOf(constructores);
    }

    @Override
    public int size() {
        int offset = 0;
        int maxAlign = 1;
        for (Tipo t : campos.values()) {
            int align = t.alignOf();
            maxAlign = Math.max(maxAlign, align);
            offset = nextOffset(offset, t);
        }
        // redondear al múltiplo de maxAlign.
        return ((offset + maxAlign - 1) / maxAlign) * maxAlign;
    }

    @Override
    public int alignOf() {
        return campos.values().stream()
                .mapToInt(Tipo::alignOf)
                .max().orElse(1);
    }

    private int nextOffset(int actual, Tipo t) {
        int align = t.alignOf();
        int padding = (align - (actual % align)) % align;
        return actual + padding + t.size();
    }

    @Override
    public boolean esCompuesto() {
        return true;
    }

    @Override
    public boolean esAsignableDesde(Tipo origen) {
        if (origen == null) return false;
        if (esError() || origen.esError()) return true;
        if (this == origen) return true;
        if (origen instanceof TipoNulo) return false;
        if (origen instanceof TipoCompuesto otro) {
            return getClass().equals(otro.getClass())
                    && Objects.equals(nombre, otro.nombre);
        }
        return nombre != null && nombre.equals(origen.getNombre());
    }
}
