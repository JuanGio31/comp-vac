package org.giov.utils;

public record Posicion(int linea, int columna, String archivo, Lenguaje lenguaje) {

    public Posicion(int linea, int columna) {
        this(linea, columna, null, null);
    }

    public String clave() {
        return linea + ":" + columna + ":" + archivo + ":" + lenguaje;
    }

    @Override
    public String toString() {
        return linea + ", " + columna;
    }
}
