package org.giov;

import org.giov.ast.Nodo;
import org.giov.ast.NodoExpr;
import org.giov.ast.NodoSentencia;
import org.giov.utils.Posicion;

import java.util.List;

/**
 * Utilidad para representar el AST como un árbol de texto con sangría y posiciones.
 * Sus métodos estáticos evitan mantener estado entre llamadas; cada formateo crea su propio impresor.
 */
public final class PrintAST {
    private PrintAST() {
    }

    /** Imprime en la consola la representación de un nodo del AST. */
    public static void imprimir(Nodo nodo) {
        System.out.print(formatear(nodo));
    }

    /** Imprime en la consola la representación de un proyecto completo. */
    public static void imprimir(Driver.Proyecto proyecto) {
        System.out.print(formatear(proyecto));
    }

    /** Devuelve la representación en árbol de un nodo del AST. */
    public static String formatear(Nodo nodo) {
        Impresor impresor = new Impresor();
        impresor.appendNodo(nodo, 0);
        return impresor.resultado();
    }

    /** Devuelve la representación en árbol del proyecto y sus elementos combinados. */
    public static String formatear(Driver.Proyecto proyecto) {
        Impresor impresor = new Impresor();
        if (proyecto == null) {
            impresor.linea(0, "Proyecto (vacío)", null);
        } else {
            Nodo.Programa principal = proyecto.principal();
            String lenguaje = principal != null ? principal.lenguajeOrigen() : "desconocido";
            impresor.linea(0, "Proyecto (lenguaje principal: " + lenguaje + ")", principal != null ? principal.pos() : null);
            impresor.appendLista("Importaciones", principal != null ? principal.imports() : null, 1);
            impresor.appendLista("Tipos", proyecto.allTipos(), 1);
            impresor.appendLista("Variables globales", proyecto.varGlobals(), 1);
            impresor.appendLista("Funciones", proyecto.allFunc(), 1);
        }
        return impresor.resultado();
    }

    /** Recorre los nodos y construye su representación textual con sangría. */
    private static final class Impresor {
        private final StringBuilder resultado = new StringBuilder();

        /** Devuelve el texto acumulado durante el recorrido. */
        private String resultado() {
            return resultado.toString();
        }

        /** Añade un nodo y sus descendientes al nivel indicado. */
        private void appendNodo(Nodo nodo, int nivel) {
            switch (nodo) {
                case null -> linea(nivel, "(vacío)", null);
                case Nodo.Programa(
                        Posicion pos, String lenguajeOrigen, List<Nodo.Importacion> imports,
                        List<NodoSentencia.EstructuraOClase> tipos,
                        List<NodoSentencia.DeclaracionVar> variablesGlobales, List<Nodo.Funcion> funciones
                ) -> {
                    linea(nivel, "Programa (" + lenguajeOrigen + ")", pos);
                    appendLista("Importaciones", imports, nivel + 1);
                    appendLista("Tipos", tipos, nivel + 1);
                    appendLista("Variables globales", variablesGlobales, nivel + 1);
                    appendLista("Funciones", funciones, nivel + 1);
                }
                case Nodo.Importacion(Posicion pos, String path) -> linea(nivel, "Importación: " + path, pos);
                case Nodo.Parametro(Posicion pos, String tipo, String nombre, boolean esReferencia) ->
                        linea(nivel, "Parámetro: " + tipo + " " + nombre + (esReferencia ? " (referencia)" : ""), pos);
                case Nodo.Funcion(
                        Posicion pos, String nombre, String tipoReturn, List<Nodo.Parametro> parametros,
                        List<NodoSentencia> bloque
                ) -> {
                    linea(nivel, "Función: " + nombre + " -> " + tipoReturn, pos);
                    appendLista("Parámetros", parametros, nivel + 1);
                    appendLista("Bloque", bloque, nivel + 1);
                }
                case NodoSentencia.EstructuraOClase(
                        Posicion pos, String nombre, boolean esClase, List<NodoSentencia.DeclaracionVar> atributos,
                        List<Nodo.Funcion> constructores, List<Nodo.Funcion> metodos
                ) -> {
                    linea(nivel, (esClase ? "Clase: " : "Estructura: ") + nombre, pos);
                    appendLista("Atributos", atributos, nivel + 1);
                    appendLista("Constructores", constructores, nivel + 1);
                    appendLista("Métodos", metodos, nivel + 1);
                }
                case NodoSentencia.DeclaracionVar(
                        Posicion pos, String tipo, String nombre, List<NodoExpr> dimensiones, NodoExpr inicializador
                ) -> {
                    linea(nivel, "Declaración: " + tipo + " " + nombre, pos);
                    appendLista("Dimensiones", dimensiones, nivel + 1);
                    if (inicializador != null) {
                        linea(nivel + 1, "Inicializador", null);
                        appendNodo(inicializador, nivel + 2);
                    }
                }
                case NodoSentencia.Asignacion(
                        Posicion pos, NodoExpr destino, String operador, NodoExpr valor
                ) -> {
                    linea(nivel, "Asignación (" + operador + ")", pos);
                    appendHijo("Destino", destino, nivel + 1);
                    appendHijo("Valor", valor, nivel + 1);
                }
                case NodoSentencia.Si(
                        Posicion pos, NodoExpr condicion, List<NodoSentencia> ramaVerdadera,
                        List<NodoSentencia> ramaFalsa
                ) -> {
                    linea(nivel, "Si", pos);
                    appendHijo("Condición", condicion, nivel + 1);
                    appendLista("Rama verdadera", ramaVerdadera, nivel + 1);
                    appendLista("Rama falsa", ramaFalsa, nivel + 1);
                }
                case NodoSentencia.Seleccion(
                        Posicion pos, NodoExpr selector, List<NodoSentencia.Seleccion.RamaCaso> casos,
                        List<NodoSentencia> ramaDefault
                ) -> {
                    linea(nivel, "Selección", pos);
                    appendHijo("Selector", selector, nivel + 1);
                    linea(nivel + 1, "Casos", null);
                    if (casos == null || casos.isEmpty()) {
                        linea(nivel + 2, "(vacío)", null);
                    } else {
                        for (NodoSentencia.Seleccion.RamaCaso caso : casos) {
                            linea(nivel + 2, "Caso", caso.pos());
                            appendHijo("Valor", caso.valor(), nivel + 3);
                            appendLista("Bloque", caso.bloque(), nivel + 3);
                        }
                    }
                    appendLista("Predeterminado", ramaDefault, nivel + 1);
                }
                case NodoSentencia.Mientras(
                        Posicion pos, NodoExpr condicion, List<NodoSentencia> bloque, boolean esHacerMientras
                ) -> {
                    linea(nivel, esHacerMientras ? "Hacer-mientras" : "Mientras", pos);
                    appendHijo("Condición", condicion, nivel + 1);
                    appendLista("Bloque", bloque, nivel + 1);
                }
                case NodoSentencia.Para(
                        Posicion pos, NodoSentencia inicializacion, NodoExpr condicion, NodoSentencia actualizacion,
                        List<NodoSentencia> bloque
                ) -> {
                    linea(nivel, "Para", pos);
                    appendHijo("Inicialización", inicializacion, nivel + 1);
                    appendHijo("Condición", condicion, nivel + 1);
                    appendHijo("Actualización", actualizacion, nivel + 1);
                    appendLista("Bloque", bloque, nivel + 1);
                }
                case NodoSentencia.Retornar(Posicion pos, NodoExpr valor) -> {
                    linea(nivel, "Retornar", pos);
                    if (valor != null) appendNodo(valor, nivel + 1);
                }
                case NodoSentencia.RomperContinuar(Posicion pos, boolean esRomper) ->
                        linea(nivel, esRomper ? "Romper" : "Continuar", pos);
                case NodoSentencia.Imprimir(
                        Posicion pos, List<NodoExpr> expresiones, boolean saltoLinea
                ) -> {
                    linea(nivel, "Imprimir" + (saltoLinea ? " (con salto de línea)" : ""), pos);
                    appendLista("Expresiones", expresiones, nivel + 1);
                }
                case NodoSentencia.SentenciaExpr(Posicion pos, NodoExpr expresion) -> {
                    linea(nivel, "Sentencia de expresión", pos);
                    appendNodo(expresion, nivel + 1);
                }
                case NodoExpr.ExprBinaria(
                        Posicion pos, NodoExpr izq, String operador, NodoExpr der
                ) -> {
                    linea(nivel, "Expresión binaria: " + operador, pos);
                    appendHijo("Izquierda", izq, nivel + 1);
                    appendHijo("Derecha", der, nivel + 1);
                }
                case NodoExpr.ExprUnaria(
                        Posicion pos, String operador, NodoExpr operando, boolean esPostFijo
                ) -> {
                    linea(nivel, "Expresión unaria: " + operador + (esPostFijo ? " (postfija)" : ""), pos);
                    appendHijo("Operando", operando, nivel + 1);
                }
                case NodoExpr.ExprTernaria(
                        Posicion pos, NodoExpr condicion, NodoExpr exprVerdadera, NodoExpr exprFalsa
                ) -> {
                    linea(nivel, "Expresión ternaria", pos);
                    appendHijo("Condición", condicion, nivel + 1);
                    appendHijo("Si verdadera", exprVerdadera, nivel + 1);
                    appendHijo("Si falsa", exprFalsa, nivel + 1);
                }
                case NodoExpr.Literal(Posicion pos, Object valor, String tipoLiteral) ->
                        linea(nivel, "Literal " + tipoLiteral + ": " + valor, pos);
                case NodoExpr.Acceso(
                        Posicion pos, NodoExpr base, String nombreMiembro, List<NodoExpr> indices,
                        List<NodoExpr> argsLlamada
                ) -> {
                    linea(nivel, "Acceso: " + nombreMiembro, pos);
                    if (base != null) appendHijo("Base", base, nivel + 1);
                    appendLista("Índices", indices, nivel + 1);
                    appendLista("Argumentos", argsLlamada, nivel + 1);
                }
                case NodoExpr.NuevoObjeto(Posicion pos, String nombreClase, List<NodoExpr> args) -> {
                    linea(nivel, "Nuevo objeto: " + nombreClase, pos);
                    appendLista("Argumentos", args, nivel + 1);
                }
                case NodoExpr.NuevoArreglo(
                        Posicion pos, String tipoElemento, List<NodoExpr> dimensiones
                ) -> {
                    linea(nivel, "Nuevo arreglo: " + tipoElemento, pos);
                    appendLista("Dimensiones", dimensiones, nivel + 1);
                }
                case NodoExpr.InitArreglo(Posicion pos, List<NodoExpr> elementos) -> {
                    linea(nivel, "Inicializador de arreglo", pos);
                    appendLista("Elementos", elementos, nivel + 1);
                }
                case NodoExpr.Leer(Posicion pos) -> linea(nivel, "Leer", pos);
                default -> linea(nivel, nodo.getClass().getSimpleName(), nodo.pos());
            }
        }

        /** Añade un nodo hijo bajo una etiqueta descriptiva. */
        private void appendHijo(String etiqueta, Nodo nodo, int nivel) {
            linea(nivel, etiqueta, null);
            appendNodo(nodo, nivel + 1);
        }

        /** Añade una lista de nodos, o indica si está vacía. */
        private void appendLista(String etiqueta, List<? extends Nodo> nodos, int nivel) {
            linea(nivel, etiqueta, null);
            if (nodos == null || nodos.isEmpty()) {
                linea(nivel + 1, "(vacío)", null);
                return;
            }
            for (Nodo nodo : nodos) appendNodo(nodo, nivel + 1);
        }

        /** Escribe una línea con su nivel de sangría y, si existe, su posición de origen. */
        private void linea(int nivel, String texto, Posicion posicion) {
            resultado.repeat("  ", Math.max(0, nivel)).append("- ").append(texto);
            if (posicion != null) {
                resultado.append(" [línea ").append(posicion.fila()).append(", columna ").append(posicion.columna()).append(']');
            }
            resultado.append(System.lineSeparator());
        }
    }
}
