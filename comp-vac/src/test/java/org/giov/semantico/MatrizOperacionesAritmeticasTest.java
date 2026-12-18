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

public class MatrizOperacionesAritmeticasTest {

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
    public void verificaMatrizCompletaDeOperacionesAritmeticas() {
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
                estructura,
                clase
        };
        String[] nombres = {"INT", "FLOAT", "CHAR", "BOOL", "STRING", "Estructura", "Clase"};

        // Resultados esperados por fila (izquierda) y columna (derecha).
        // null indica combinación inválida (❌).
        String[][] esperadoSuma = {
                // INT
                {"int", "double", "int", null, "String", null, null},
                // FLOAT
                {"double", "double", "double", null, "String", null, null},
                // CHAR
                {"int", "double", "String", null, "String", null, null},
                // BOOL
                {null, null, null, null, "String", null, null},
                // STRING
                {"String", "String", "String", "String", "String", null, null},
                // Estructura/Clase
                {null, null, null, null, null, null, null},
                // Clase
                {null, null, null, null, null, null, null}
        };
        String[][] esperadoNumerico = {
                // INT
                {"int", "double", "int", null, null, null, null},
                // FLOAT
                {"double", "double", "double", null, null, null, null},
                // CHAR
                {"int", "double", "int", null, null, null, null},
                // BOOL
                {null, null, null, null, null, null, null},
                // STRING
                {null, null, null, null, null, null, null},
                // Estructura/Clase
                {null, null, null, null, null, null, null},
                // Clase
                {null, null, null, null, null, null, null}
        };

        for (String op : List.of("+", "-", "*", "/", "%")) {
            String[][] esperado = "+".equals(op) ? esperadoSuma : esperadoNumerico;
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
                    String esperadoNombre = esperado[i][j];
                    if (esperadoNombre == null) {
                        assertTrue(etiqueta + " debería ser inválido",
                                resultado == null || resultado.esError());
                        assertTrue(etiqueta + " debería reportar error",
                                !errores.getErrores().isEmpty());
                    } else {
                        assertTrue(etiqueta + " no debería reportar errores: "
                                        + errores.getErrores(),
                                errores.getErrores().isEmpty());
                        assertEquals(etiqueta, esperadoNombre, resultado.getNombre());
                    }
                }
            }
        }
    }
}
