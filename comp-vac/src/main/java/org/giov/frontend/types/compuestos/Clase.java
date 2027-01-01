package org.giov.frontend.types.compuestos;

import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.CategoriaTipo;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.especiales.TipoNulo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Clase extends TipoCompuesto {
    private final String paquete;
    private Clase superClase;

    public Clase(String nombre, CategoriaTipo categoriaTipo, Map<String, Tipo> campos) {
        this(nombre, categoriaTipo, campos, "");
    }

    public Clase(String nombre, CategoriaTipo categoriaTipo, Map<String, Tipo> campos, String paquete) {
        super(nombre, categoriaTipo, campos);
        this.paquete = paquete == null ? "" : paquete;
    }

    public String getPaquete() {
        return paquete;
    }

    /**
     * Devuelve el nombre canónico de la clase; incluye el paquete si existe.
     */
    public String getIdentificador() {
        return paquete.isEmpty() ? getNombre() : paquete + "." + getNombre();
    }

    public Clase getSuperClase() {
        return superClase;
    }

    public void setSuperClase(Clase superClase) {
        this.superClase = superClase;
    }

    /**
     * Indica si esta clase es la misma o una subclase de la clase indicada.
     */
    public boolean esSubclaseDe(String identificadorClase) {
        for (Clase actual = this; actual != null; actual = actual.superClase) {
            if (actual.getIdentificador().equals(identificadorClase)) return true;
        }
        return false;
    }

    @Override
    public Tipo buscarCampo(String nombreCampo) {
        Tipo campo = super.buscarCampo(nombreCampo);
        return campo != null || superClase == null ? campo : superClase.buscarCampo(nombreCampo);
    }

    @Override
    public Simbolo buscarSimboloCampo(String nombreCampo) {
        Simbolo campo = super.buscarSimboloCampo(nombreCampo);
        return campo != null || superClase == null ? campo : superClase.buscarSimboloCampo(nombreCampo);
    }

    @Override
    public Set<String> nombresCampos() {
        Set<String> resultado = new LinkedHashSet<>();
        if (superClase != null) resultado.addAll(superClase.nombresCampos());
        resultado.addAll(super.nombresCampos());
        return resultado;
    }

    @Override
    public Set<String> nombresMetodos() {
        Set<String> resultado = new LinkedHashSet<>();
        if (superClase != null) resultado.addAll(superClase.nombresMetodos());
        resultado.addAll(super.nombresMetodos());
        return resultado;
    }

    @Override
    public List<Simbolo> buscarMetodos(String nombre) {
        List<Simbolo> resultado = new ArrayList<>(super.buscarMetodos(nombre));
        if (superClase != null) resultado.addAll(superClase.buscarMetodos(nombre));
        return List.copyOf(resultado);
    }

    /**
     * Una clase acepta valores nulos y de sus propias subclases.
     */
    @Override
    public boolean esAsignableDesde(Tipo origen) {
        if (origen instanceof TipoNulo) return true;
        if (origen instanceof Clase otra && otra.esSubclaseDe(getIdentificador())) return true;
        return super.esAsignableDesde(origen);
    }
}
