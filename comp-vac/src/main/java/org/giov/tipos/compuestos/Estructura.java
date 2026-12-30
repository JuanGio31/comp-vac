package org.giov.tipos.compuestos;

import org.giov.tipos.CategoriaTipo;
import org.giov.tipos.Tipo;

import java.util.Map;

public class Estructura extends TipoCompuesto {
    public Estructura(String nombre, CategoriaTipo categoriaTipo, Map<String, Tipo> campos) {
        super(nombre, categoriaTipo, campos);
    }
}
