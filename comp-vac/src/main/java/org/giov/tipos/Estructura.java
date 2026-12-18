package org.giov.tipos;

import java.util.Map;

public class Estructura extends TipoCompuesto {
    public Estructura(String nombre, CategoriaTipo categoriaTipo, Map<String, Tipo> campos) {
        super(nombre, categoriaTipo, campos);
    }
}
