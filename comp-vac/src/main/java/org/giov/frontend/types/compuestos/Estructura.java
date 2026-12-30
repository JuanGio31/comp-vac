package org.giov.frontend.types.compuestos;

import org.giov.frontend.types.CategoriaTipo;
import org.giov.frontend.types.Tipo;

import java.util.Map;

public class Estructura extends TipoCompuesto {
    public Estructura(String nombre, CategoriaTipo categoriaTipo, Map<String, Tipo> campos) {
        super(nombre, categoriaTipo, campos);
    }
}
