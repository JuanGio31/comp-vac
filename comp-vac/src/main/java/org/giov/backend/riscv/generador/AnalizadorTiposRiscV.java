package org.giov.backend.riscv.generador;

import org.giov.intermediatecode.tac.Cuadrupla;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.symbols.ambito.Scope;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.compuestos.Clase;
import org.giov.frontend.types.compuestos.TipoCompuesto;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recolecta e infiere tipos, firmas de funciones, offsets de campos y temporales de main
 * a partir de las cuádruplas TAC y el contexto semántico.
 */
final class AnalizadorTiposRiscV {

    static final Pattern TEMPORAL = Pattern.compile("^t\\d+$");
    private static final Pattern TEMPORAL_EN_OPERANDO = Pattern.compile("(?<![\\w$])t\\d+(?![\\w$])");

    private final List<Cuadrupla> cuadruplas;
    private final ColeccionContext contexto;
    private final Map<String, String> tipos = new LinkedHashMap<>();
    private final Map<String, String> tiposVariablesFuente = new LinkedHashMap<>();
    private final Map<String, Map<Integer, String>> parametros = new LinkedHashMap<>();
    private final Map<String, String> retornosFuncion = new LinkedHashMap<>();
    private final Map<String, String> retornosConocidos = new LinkedHashMap<>();
    private final Map<String, Simbolo> simbolosFunciones = new LinkedHashMap<>();
    private final Map<String, String> etiquetasFuncion = new LinkedHashMap<>();
    private final Map<String, String> temporalesMain = new LinkedHashMap<>();
    private final Map<String, Integer> offsetsCampos = new LinkedHashMap<>();

    AnalizadorTiposRiscV(List<Cuadrupla> cuadruplas, ColeccionContext contexto) {
        this.cuadruplas = cuadruplas;
        this.contexto = contexto;
        recolectarFirmas();
        recolectarTiposContexto();
        asignarTiposParametros();
        analizarTipos();
        recolectarOffsetsCampos();
        recolectarTemporalesMain();
    }

    Map<String, String> etiquetasFuncion() {
        return etiquetasFuncion;
    }

    Map<String, String> temporalesMain() {
        return temporalesMain;
    }

    /** Devuelve el tipo inferido de un operando TAC. */
    String tipoDe(String operando) {
        if (operando == null) return null;
        String tipo = tipos.get(operando);
        if (tipo != null) return tipo;
        if (operando.equals("true") || operando.equals("false")) return "bool";
        if (esLiteralCadena(operando)) return "String";
        if (esLiteralCaracter(operando)) return "char";
        if (operando.matches("[-+]?\\d+")) return "int";
        if (operando.matches("[-+]?(?:\\d+\\.\\d*|\\.\\d+|\\d+)(?:[eE][-+]?\\d+)?")
                && operando.matches(".*[.eE].*")) return "double";
        if (operando.startsWith("*") || operando.indexOf('[') > 0) return null;
        String[] partes = operando.split("\\$");
        if (partes.length >= 2) {
            String nombre = partes[partes.length - 2];
            return tiposVariablesFuente.get(nombre);
        }
        return tiposVariablesFuente.get(operando);
    }

    /** Asocia una llamada TAC con su etiqueta de función más cercana. */
    String resolverFuncion(String nombre) {
        if (nombre == null) return "funcion";
        if (etiquetasFuncion.containsKey(nombre)) return nombre;
        return etiquetasFuncion.keySet().stream()
                .filter(etiqueta -> etiqueta.startsWith(nombre + "_")
                        || etiqueta.endsWith("::" + nombre)
                        || etiqueta.contains("::" + nombre + "_"))
                .findFirst().orElse(nombre);
    }

    /**
     * Devuelve el desplazamiento del campo dentro de un tipo compuesto.
     */
    int offsetCampo(String tipo, String campo) {
        if (tipo == null || campo == null) return 0;
        Integer offset = offsetsCampos.get(tipo + "$" + campo);
        if (offset != null) return offset;
        int punto = tipo.lastIndexOf('.');
        if (punto >= 0) return offsetsCampos.getOrDefault(tipo.substring(punto + 1) + "$" + campo, 0);
        return 0;
    }

    /**
     * Devuelve cuántas celdas ocupa un tipo compuesto en memoria.
     */
    int tamanoTipoCompuesto(String nombreTipo) {
        if (contexto == null || nombreTipo == null) return 1;
        Tipo tipo = contexto.tablaTipos().get(nombreTipo);
        if (tipo == null && nombreTipo.lastIndexOf('.') >= 0) {
            tipo = contexto.tablaTipos().get(nombreTipo.substring(nombreTipo.lastIndexOf('.') + 1));
        }
        if (tipo instanceof TipoCompuesto compuesto) return Math.max(compuesto.nombresCampos().size(), 1);
        return 1;
    }

    /**
     * Unifica los alias de tipos usados por el generador RISC-V.
     */
    static String normalizarTipo(String tipo) {
        if ("float".equals(tipo)) return "double";
        return tipo;
    }

    /**
     * Indica si el tipo se maneja como entero en RISC-V.
     */
    static boolean esTipoEntero(String tipo) {
        return "int".equals(tipo) || "char".equals(tipo) || "bool".equals(tipo);
    }

    /**
     * Indica si la función corresponde al punto de entrada del programa.
     */
    static boolean esMain(String funcion) {
        return funcion != null && ("main".equals(funcion) || funcion.startsWith("main_"));
    }

    /**
     * Indica si el código pertenece a la función principal.
     */
    static boolean esFuncionPrincipal(String funcion) {
        return funcion == null || esMain(funcion);
    }

    /**
     * Indica si el operando es un literal de cadena entre comillas dobles.
     */
    static boolean esLiteralCadena(String operando) {
        return operando != null && operando.length() >= 2
                && operando.startsWith("\"") && operando.endsWith("\"");
    }

    /**
     * Indica si el operando es un literal de carácter entre comillas simples.
     */
    static boolean esLiteralCaracter(String operando) {
        return operando != null && operando.length() >= 2
                && operando.startsWith("'") && operando.endsWith("'");
    }

    /**
     * Construye la etiqueta de ensamblador para una función.
     */
    static String nombreEtiquetaFuncion(String funcion) {
        return "fn_" + sanearEtiqueta(funcion == null ? "funcion" : funcion);
    }

    /**
     * Construye la etiqueta de ensamblador para el final de una función.
     */
    static String etiquetaFinFuncion(String funcion) {
        return "__fin_" + sanearEtiqueta(funcion == null ? "funcion" : funcion);
    }

    /**
     * Construye una etiqueta de salto válida para ensamblador.
     */
    static String nombreEtiqueta(String etiqueta) {
        return sanearEtiqueta(etiqueta == null ? "etiqueta" : etiqueta);
    }

    /**
     * Limpia un nombre para que pueda usarse como etiqueta de ensamblador.
     */
    private static String sanearEtiqueta(String etiqueta) {
        String saneado = etiqueta.replace("::", "_").replace('$', '_')
                .replaceAll("[^A-Za-z0-9_]", "_");
        if (saneado.isEmpty() || Character.isDigit(saneado.charAt(0))) return "L_" + saneado;
        return saneado;
    }

    /** Recolecta funciones y parámetros declarados en las cuádruplas. */
    private void recolectarFirmas() {
        String funcion = null;
        for (Cuadrupla cuadrupla : cuadruplas) {
            if ("func_begin".equals(cuadrupla.op())) {
                funcion = cuadrupla.arg1();
                if (!esMain(funcion) && funcion != null) {
                    etiquetasFuncion.putIfAbsent(funcion, nombreEtiquetaFuncion(funcion));
                }
            } else if ("func_end".equals(cuadrupla.op())) {
                funcion = null;
            } else if ("param_decl".equals(cuadrupla.op()) && funcion != null) {
                parametros.computeIfAbsent(funcion, ignorado -> new TreeMap<>())
                        .put(parseInt(cuadrupla.arg1()), cuadrupla.arg2());
            }
        }
    }

    /** Recorre los ámbitos semánticos para precargar tipos conocidos. */
    private void recolectarTiposContexto() {
        if (contexto == null || contexto.tablaSimbolos().getScopeGlobal() == null) return;
        recolectarTiposContexto(contexto.tablaSimbolos().getScopeGlobal());
    }

    /** Registra variables, funciones y retornos de un ámbito y sus hijos. */
    private void recolectarTiposContexto(Scope scope) {
        for (String nombre : scope.simbolos().keySet()) {
            for (Simbolo simbolo : scope.todos(nombre)) {
                if (simbolo.esFuncion()) {
                    String firma = firmaFuncion(simbolo);
                    simbolosFunciones.putIfAbsent(firma, simbolo);
                    if (simbolo.getTipo() != null) {
                        retornosConocidos.putIfAbsent(firma, nombreTipo(simbolo.getTipo()));
                    }
                }
                if (simbolo.getTipo() == null) continue;
                String tipo = nombreTipo(simbolo.getTipo());
                tiposVariablesFuente.putIfAbsent(simbolo.getNombre(), tipo);
            }
        }
        for (Scope hijo : scope.hijos()) recolectarTiposContexto(hijo);
    }

    /**
     * Asigna a cada parámetro TAC el tipo declarado en su símbolo semántico.
     */
    private void asignarTiposParametros() {
        for (Map.Entry<String, Map<Integer, String>> entrada : parametros.entrySet()) {
            String funcion = entrada.getKey();
            Simbolo simbolo = simbolosFunciones.get(funcion);
            boolean esMiembro = funcion.contains("::")
                    || (simbolo != null && simbolo.getClaseDeclarante() != null);
            for (Map.Entry<Integer, String> parametro : entrada.getValue().entrySet()) {
                int indice = parametro.getKey();
                String variable = parametro.getValue();
                if (esMiembro && indice == 0) {
                    String tipoClase = simbolo != null && simbolo.getClaseDeclarante() != null
                            ? simbolo.getClaseDeclarante()
                            : funcion.substring(0, funcion.indexOf("::"));
                    fijarTipo(variable, tipoClase);
                    continue;
                }
                if (simbolo == null) continue;
                int indiceExplicito = esMiembro ? indice - 1 : indice;
                List<Tipo> tiposParametros = simbolo.getTiposParametros();
                if (indiceExplicito < 0 || indiceExplicito >= tiposParametros.size()) continue;
                Tipo tipo = tiposParametros.get(indiceExplicito);
                if (tipo != null) fijarTipo(variable, nombreTipo(tipo));
            }
        }
    }

    /** Propaga tipos por las cuádruplas hasta que no hay cambios. */
    private void analizarTipos() {
        for (int iteracion = 0; iteracion < 16; iteracion++) {
            boolean cambio = false;
            String funcion = null;
            Map<Integer, String> argumentosLlamada = new TreeMap<>();
            for (Cuadrupla cuadrupla : cuadruplas) {
                String op = cuadrupla.op();
                String a1 = cuadrupla.arg1();
                String a2 = cuadrupla.arg2();
                String resultado = cuadrupla.resultado();
                switch (op) {
                    case "func_begin" -> {
                        funcion = a1;
                        argumentosLlamada.clear();
                    }
                    case "func_end" -> {
                        funcion = null;
                        argumentosLlamada.clear();
                    }
                    case "param_decl" -> {
                    }
                    case "arg" -> argumentosLlamada.put(parseInt(a1), tipoDe(a2));
                    case "=" -> cambio |= propagarTipo(resultado, tipoDe(a1));
                    case "SCAN_INT" -> cambio |= fijarTipo(resultado, "int");
                    case "SCAN_FLOAT" -> cambio |= fijarTipo(resultado, "double");
                    case "SCAN_CHAR" -> cambio |= fijarTipo(resultado, "char");
                    case "SCAN_TEXT", "concat" -> cambio |= fijarTipo(resultado, "String");
                    case "new" -> cambio |= fijarTipo(resultado, a2 == null ? a1 : "array");
                    case "new_array", "new_array_init" -> cambio |= fijarTipo(resultado, "array");
                    case "convert" -> cambio |= fijarTipo(resultado, normalizarTipo(a2));
                    case "!", "==", "===", "!=", "<", ">", "<=", ">=", "&&", "||" ->
                            cambio |= fijarTipo(resultado, "bool");
                    case "+", "-", "*", "/", "%" -> {
                        String izq = tipoDe(a1);
                        String der = tipoDe(a2);
                        String tipo = "double".equals(izq) || "double".equals(der) ? "double" :
                                (izq == null ? der : izq);
                        cambio |= fijarTipo(resultado, tipo);
                    }
                    case "get_field" -> cambio |= fijarTipo(resultado, tipoCampo(tipoDe(a1), a2));
                    case "return" -> {
                        if (funcion != null && a1 != null) {
                            String tipo = tipoDe(a1);
                            if (tipo != null && !Objects.equals(retornosFuncion.get(funcion), tipo)) {
                                retornosFuncion.put(funcion, tipo);
                                cambio = true;
                            }
                        }
                    }
                    case "call" -> {
                        String llamada = resolverFuncion(a1);
                        String tipoRetorno = retornosFuncion.get(llamada);
                        if (tipoRetorno == null) tipoRetorno = retornosConocidos.get(llamada);
                        cambio |= fijarTipo(resultado, tipoRetorno);
                        Map<Integer, String> params = parametros.get(llamada);
                        if (params != null) {
                            for (Map.Entry<Integer, String> parametro : params.entrySet()) {
                                cambio |= fijarTipo(parametro.getValue(),
                                        argumentosLlamada.get(parametro.getKey()));
                            }
                        }
                        argumentosLlamada.clear();
                    }
                    default -> {
                    }
                }
            }
            if (!cambio) break;
        }
    }

    /** Copia el tipo de origen al destino si ambos existen. */
    private boolean propagarTipo(String destino, String origen) {
        return origen != null && fijarTipo(destino, origen);
    }

    /** Registra un tipo para un operando si aún no estaba definido. */
    private boolean fijarTipo(String operando, String tipo) {
        if (operando == null || tipo == null || "null".equals(tipo)) return false;
        String actual = tipos.get(operando);
        if (actual != null && !"?".equals(actual)) return false;
        tipos.put(operando, normalizarTipo(tipo));
        return true;
    }

    /** Calcula el desplazamiento de cada campo dentro de los tipos compuestos. */
    private void recolectarOffsetsCampos() {
        if (contexto == null) return;
        for (var filaTipo : contexto.tablaTipos().aFilaDeTabla()) {
            String nombreTipo = filaTipo.tipo();
            Tipo tipo = contexto.tablaTipos().get(nombreTipo);
            if (!(tipo instanceof TipoCompuesto compuesto)) continue;
            int offset = 0;
            for (String campo : compuesto.nombresCampos()) {
                offsetsCampos.put(nombreTipo + "$" + campo, offset++);
            }
        }
    }

    /** Identifica los temporales del programa principal para darles almacenamiento global. */
    private void recolectarTemporalesMain() {
        String funcion = null;
        for (Cuadrupla cuadrupla : cuadruplas) {
            if ("func_begin".equals(cuadrupla.op())) {
                funcion = cuadrupla.arg1();
                continue;
            }
            if ("func_end".equals(cuadrupla.op())) {
                funcion = null;
                continue;
            }
            if (!esFuncionPrincipal(funcion)) continue;
            registrarTemporalMain(cuadrupla.resultado());
            registrarTemporalMain(cuadrupla.arg1());
            registrarTemporalMain(cuadrupla.arg2());
        }
    }

    /** Asigna un nombre global a cada temporal encontrado en un operando. */
    private void registrarTemporalMain(String operando) {
        if (operando == null) return;
        Matcher matcher = TEMPORAL_EN_OPERANDO.matcher(operando);
        while (matcher.find()) {
            String temporal = matcher.group();
            temporalesMain.putIfAbsent(temporal, "__main_" + temporal);
        }
    }

    /**
     * Busca el tipo de un campo dentro de un tipo compuesto.
     */
    private String tipoCampo(String tipo, String campo) {
        if (contexto == null || tipo == null || campo == null) return null;
        Tipo encontrado = contexto.tablaTipos().get(tipo);
        if (encontrado == null && tipo.lastIndexOf('.') >= 0) {
            encontrado = contexto.tablaTipos().get(tipo.substring(tipo.lastIndexOf('.') + 1));
        }
        if (encontrado instanceof TipoCompuesto compuesto) {
            Tipo tipoCampo = compuesto.buscarCampo(campo);
            return nombreTipo(tipoCampo);
        }
        return null;
    }

    /**
     * Devuelve el nombre canónico de un tipo, usando el paquete para las clases.
     */
    private static String nombreTipo(Tipo tipo) {
        if (tipo == null) return null;
        String nombre = tipo instanceof Clase clase ? clase.getIdentificador() : tipo.getNombre();
        return normalizarTipo(nombre);
    }

    /**
     * Construye la firma de una función a partir del símbolo semántico.
     */
    private String firmaFuncion(Simbolo simbolo) {
        String firma = simbolo.getNombre();
        if (!simbolo.getTiposParametros().isEmpty()) {
            firma += "_" + simbolo.getTiposParametros().stream()
                    .map(tipo -> {
                        String nombre = tipo instanceof Clase clase
                                ? clase.getIdentificador() : tipo.getNombre();
                        return nombre.replace("_", "__")
                                .replace(".", "_p_").replace("[", "_l_")
                                .replace("]", "_r_").replace(",", "_c_");
                    })
                    .reduce((izquierda, derecha) -> izquierda + "_" + derecha)
                    .orElse("");
        }
        return simbolo.getClaseDeclarante() == null
                ? firma : simbolo.getClaseDeclarante() + "::" + firma;
    }

    /** Convierte un operando numérico a entero, usando 0 si no es válido. */
    private static int parseInt(String valor) {
        try {
            return Integer.parseInt(valor == null ? "0" : valor.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
