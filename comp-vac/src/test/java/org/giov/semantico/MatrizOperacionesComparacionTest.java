package org.giov.semantico;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.nodos.expresiones.NodoExprBinaria;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.CategoriaTipo;
import org.giov.tipos.Clase;
import org.giov.tipos.Estructura;
import org.giov.tipos.TablaTipos;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MatrizOperacionesComparacionTest {

    private static NodoExpresion expr(Tipo tipo) {
        return new NodoExpresion(new Posicion(1, 1)) {
            @Override
            public Tipo analizarSemantica(ColeccionContext ctx) {
                return tipo;
            }

            @Override
            public List<NodoAST> hijos() {
                return List.of();
            }
        };
    }

    @Test
    public void verificaMatrizDeOperacionesRelacionalesYDeIgualdad() {
        TablaTipos tablaTipos = new TablaTipos();
        Estructura estructura = new Estructura("PuntoY", CategoriaTipo.ESTRUCTURA, Map.of());
        Clase clase = new Clase("PuntoZ", CategoriaTipo.CLASE, Map.of());
        tablaTipos.registrarEstructura(estructura);
        tablaTipos.registrarClase(clase);

        Tipo[] tipos = {
                tablaTipos.get("int"),
                tablaTipos.get("double"),
                tablaTipos.get("char"),
                tablaTipos.get("bool"),
                tablaTipos.get("String"),
                org.giov.tipos.TipoNulo.INSTANCIA,
                estructura,
                clase
        };
        String[] nombres = {"INT", "FLOAT", "CHAR", "BOOL", "STRING", "NULL", "Estructura", "Clase"};

        // true = BOOL válido; null = ❌. Columnas:
        // INT, FLOAT, CHAR, BOOL, STRING, NULL, Estructura, Clase
        Boolean[][] esperadoRelacional = {
                // INT
                {true, true, true, null, null, null, null, null},
                // FLOAT
                {true, true, true, null, null, null, null, null},
                // CHAR
                {true, true, true, null, null, null, null, null},
                // BOOL
                {null, null, null, null, null, null, null, null},
                // STRING
                {null, null, null, null, null, null, null, null},
                // NULL
                {null, null, null, null, null, null, null, null},
                // Estructura
                {null, null, null, null, null, null, null, null},
                // Clase
                {null, null, null, null, null, null, null, null}
        };
        Boolean[][] esperadoIgualdad = {
                // INT
                {true, true, true, null, null, null, null, null},
                // FLOAT
                {true, true, true, null, null, null, null, null},
                // CHAR
                {true, true, true, null, null, null, null, null},
                // BOOL
                {null, null, null, true, null, null, null, null},
                // STRING
                {null, null, null, null, true, null, null, null},
                // NULL
                {null, null, null, null, null, true, null, true},
                // Estructura
                {null, null, null, null, null, null, true, null},
                // Clase
                {null, null, null, null, null, true, null, true}
        };

        for (String op : List.of("<", ">", "<=", ">=", "==", "!=")) {
            Boolean[][] esperado = ("==".equals(op) || "!=".equals(op))
                    ? esperadoIgualdad : esperadoRelacional;
            for (int i = 0; i < tipos.length; i++) {
                for (int j = 0; j < tipos.length; j++) {
                    ErrorReporter errores = new ErrorReporter();
                    ColeccionContext ctx = new ColeccionContext(
                            tablaTipos, new TablaSimbolos(), errores);
                    NodoExprBinaria nodo = new NodoExprBinaria(
                            new Posicion(1, 1), expr(tipos[i]), op, expr(tipos[j]));
                    Tipo resultado = nodo.analizarSemantica(ctx);

                    String etiqueta = "Operador '" + op + "' " + nombres[i]
                            + " \\ " + nombres[j];
                    if (esperado[i][j] == null) {
                        assertTrue(etiqueta + " debería ser inválido",
                                resultado == null || resultado.esError());
                        assertTrue(etiqueta + " debería reportar error",
                                !errores.getErrores().isEmpty());
                    } else {
                        assertTrue(etiqueta + " no debería reportar errores: "
                                        + errores.getErrores(),
                                errores.getErrores().isEmpty());
                        assertEquals(etiqueta, "bool", resultado.getNombre());
                    }
                }
            }
        }
    }
}
