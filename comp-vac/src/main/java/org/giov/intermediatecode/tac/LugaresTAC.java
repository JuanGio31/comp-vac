package org.giov.intermediatecode.tac;

/**
 * Construye los destinos asignables usados por la generación TAC.
 */
final class LugaresTAC {

    private LugaresTAC() {
    }

    static GeneradorCuadruplas.Lugar directo(String operando) {
        return new GeneradorCuadruplas.Lugar() {
            @Override
            public String directo() {
                return operando;
            }

            @Override
            public String leer(GeneradorCuadruplas generador) {
                return operando;
            }

            @Override
            public void escribir(GeneradorCuadruplas generador, String valor) {
                generador.emitir("=", valor, null, operando);
            }
        };
    }

    static GeneradorCuadruplas.Lugar campo(String base, String campo) {
        return new GeneradorCuadruplas.Lugar() {
            @Override
            public String directo() {
                return null;
            }

            @Override
            public String claveDimensiones() {
                return base + "." + campo;
            }

            @Override
            public String leer(GeneradorCuadruplas generador) {
                String temp = generador.nuevoTemporal();
                generador.emitir("get_field", base, campo, temp);
                return temp;
            }

            @Override
            public void escribir(GeneradorCuadruplas generador, String valor) {
                String dir = generador.nuevoTemporal();
                generador.emitir("field_addr", base, campo, dir);
                generador.emitir("store", valor, null, dir);
            }
        };
    }
}
