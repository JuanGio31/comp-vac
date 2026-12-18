package org.giov.utils;

/**
 * Lenguajes soportados por el compilador. Se usa para identificar el origen
 * de los errores léxicos, sintácticos y semánticos.
 */
public enum Lenguaje {
    PIGLATIN("PigLatin"),
    Y("Y"),
    ZETARIANO("Zetariano");

    private final String nombre;

    Lenguaje(String nombre) {
        this.nombre = nombre;
    }

    @Override
    public String toString() {
        return nombre;
    }
}
