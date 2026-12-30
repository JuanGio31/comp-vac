package org.giov.tipos;

import org.giov.tipos.compuestos.Arreglo;
import org.giov.tipos.compuestos.Clase;
import org.giov.tipos.compuestos.Estructura;
import org.giov.tipos.especiales.TipoError;
import org.giov.tipos.especiales.TipoVoid;
import org.giov.tipos.primitivos.Primitivo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class TablaTipos {
    private final Map<String, Tipo> tipos = new LinkedHashMap<>();

    public TablaTipos() {

        registrar(TipoVoid.INSTANCIA);
        registrar(TipoError.INSTANCIA);

        registrar(new Primitivo("int", 4));
        registrar(new Primitivo("double", 8));
        registrar(new Primitivo("char", 1));
        registrar(new Primitivo("String", 8));
        registrar(new Primitivo("bool", 1));
    }

    public Tipo error() {
        return TipoError.INSTANCIA;
    }

    private void registrar(Tipo t) {
        tipos.put(t.getNombre(), t);
    }

    public void registrarEstructura(Estructura e) {
        tipos.put(e.getNombre(), e);
    }

    public void registrarClase(Clase c) {
        tipos.put(c.getNombre(), c);
    }

    public Tipo registrarArreglo(Arreglo arreglo) {
        return tipos.computeIfAbsent(arreglo.getNombre(), nombre -> arreglo);
    }

    public Tipo get(String nombre) {
        return tipos.get(nombre);
    }

    public List<FilaTipo> aFilaDeTabla() {
        return tipos.values().stream()
                .map(this::toFila)
                .toList();
    }

    private FilaTipo toFila(Tipo t) {
        return new FilaTipo(
                t.getNombre(),
                t.getCategoria().name(),
                t.size(),
                t.alignOf(),
                clasificarOrigen(t)
        );
    }

    private String clasificarOrigen(Tipo t) {
        return switch (Objects.requireNonNull(t.getCategoria())) {
            case PRIMITIVO -> "Built-in";
            case ARREGLO -> "Derivado";
            case VOID, ERROR, NULO -> "System";
            default -> "Usuario";
        };

    }
}
