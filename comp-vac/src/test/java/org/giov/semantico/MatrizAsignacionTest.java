package org.giov.semantico;

import org.giov.sym.TablaSimbolos;
import org.giov.tipos.CategoriaTipo;
import org.giov.tipos.Clase;
import org.giov.tipos.Estructura;
import org.giov.tipos.TablaTipos;
import org.giov.tipos.Tipo;
import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.assertEquals;

public class MatrizAsignacionTest {

    @Test
    public void verificaMatrizCompletaDeAsignacionImplicita() {
        TablaTipos tablaTipos = new TablaTipos();
        Estructura estructura = new Estructura("PuntoY", CategoriaTipo.ESTRUCTURA, Map.of());
        Clase clase = new Clase("PuntoZ", CategoriaTipo.CLASE, Map.of());
        tablaTipos.registrarEstructura(estructura);
        tablaTipos.registrarClase(clase);
        ColeccionContext ctx = new ColeccionContext(tablaTipos, new TablaSimbolos(), new ErrorReporter());

        Tipo[] origenes = {
                ctx.getTipo("int"),
                ctx.getTipo("double"),
                ctx.getTipo("char"),
                ctx.getTipo("bool"),
                ctx.getTipo("String"),
                ctx.nuloType(),
                estructura,
                clase
        };

        // Filas: destino (INT, FLOAT, CHAR, BOOL, STRING, Estructura, Clase)
        // Columnas: origen (INT, FLOAT, CHAR, BOOL, STRING, NULL, Estructura, Clase)
        boolean[][] esperado = {
                // INT
                {true, false, true, false, false, false, false, false},
                // FLOAT
                {true, true, true, false, false, false, false, false},
                // CHAR
                {false, false, true, false, false, false, false, false},
                // BOOL
                {false, false, false, true, false, false, false, false},
                // STRING
                {false, false, false, false, true, false, false, false},
                // Estructura (.y)
                {false, false, false, false, false, false, true, false},
                // Clase (.z)
                {false, false, false, false, false, true, false, true}
        };

        Tipo[] destinos = {
                ctx.getTipo("int"),
                ctx.getTipo("double"),
                ctx.getTipo("char"),
                ctx.getTipo("bool"),
                ctx.getTipo("String"),
                estructura,
                clase
        };
        String[] nombresDestino = {"INT", "FLOAT", "CHAR", "BOOL", "STRING", "Estructura", "Clase"};
        String[] nombresOrigen = {"INT", "FLOAT", "CHAR", "BOOL", "STRING", "NULL", "Estructura", "Clase"};

        for (int i = 0; i < destinos.length; i++) {
            for (int j = 0; j < origenes.length; j++) {
                boolean resultado = destinos[i].esAsignableDesde(origenes[j]);
                assertEquals("Destino " + nombresDestino[i] + " <- Origen " + nombresOrigen[j],
                        esperado[i][j], resultado);
            }
        }
    }
}
