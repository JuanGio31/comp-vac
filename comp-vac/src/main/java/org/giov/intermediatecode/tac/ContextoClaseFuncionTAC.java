package org.giov.intermediatecode.tac;

import org.giov.frontend.types.compuestos.TipoCompuesto;

/**
 * Mantiene el contexto de clase y función que se está generando actualmente.
 */
final class ContextoClaseFuncionTAC {

    private String claseActual;
    private TipoCompuesto tipoClaseActual;
    private String funcionActual;

    String getClaseActual() {
        return claseActual;
    }

    void setClaseActual(String claseActual) {
        this.claseActual = claseActual;
    }

    TipoCompuesto getTipoClaseActual() {
        return tipoClaseActual;
    }

    void setTipoClaseActual(TipoCompuesto tipoClaseActual) {
        this.tipoClaseActual = tipoClaseActual;
    }

    String getFuncionActual() {
        return funcionActual;
    }

    void setFuncionActual(String funcionActual) {
        this.funcionActual = funcionActual;
    }
}
