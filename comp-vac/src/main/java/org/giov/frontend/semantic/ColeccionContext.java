package org.giov.frontend.semantic;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.symbols.tabla.TablaSimbolos;
import org.giov.frontend.types.TablaTipos;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.compuestos.Clase;
import org.giov.frontend.types.especiales.TipoNulo;
import org.giov.frontend.types.especiales.TipoVoid;
import org.giov.util.Normalizar;

import java.util.*;

public final class ColeccionContext {
    private final TablaTipos tablaTipos;
    private final TablaSimbolos tablaSimbolos;
    private final ErrorReporter errores;
    private final ComprobadorTipos comprobadorTipos;

    /**
     * Tipos inferidos/asociados a cada nodo del AST. Se usa identidad para no
     * depender de implementaciones de equals/hashCode y no se modifica el AST.
     */
    private final Map<NodoAST, Tipo> tiposNodos = new IdentityHashMap<>();
    private final Map<NodoAST, Simbolo> llamadasResueltas = new IdentityHashMap<>();
    private final Map<NodoAST, Simbolo> simbolosResueltos = new IdentityHashMap<>();

    private final Deque<Tipo> pilaRetornos = new ArrayDeque<>();
    private final Deque<Clase> clasesActuales = new ArrayDeque<>();
    private int nivelBucles;
    private int nivelSeleccion;

    private final Set<String> mensajesReportados = new HashSet<>();

    public ColeccionContext(TablaTipos tablaTipos, TablaSimbolos tablaSimbolos,
                            ErrorReporter errores) {
        this.tablaTipos = tablaTipos;
        this.tablaSimbolos = tablaSimbolos;
        this.errores = errores;
        this.comprobadorTipos = new ComprobadorTipos(this);
    }

    public TablaTipos tablaTipos() {
        return tablaTipos;
    }

    public TablaSimbolos tablaSimbolos() {
        return tablaSimbolos;
    }

    public ErrorReporter errores() {
        return errores;
    }

    public ComprobadorTipos comprobadorTipos() {
        return comprobadorTipos;
    }

    public Tipo error() {
        return tablaTipos.error();
    }

    public Tipo voidType() {
        return TipoVoid.INSTANCIA;
    }

    public Tipo nuloType() {
        return TipoNulo.INSTANCIA;
    }

    /**
     * Busca un tipo normalizando antes el nombre recibido.
     */
    public Tipo getTipo(String nombre) {
        return tablaTipos.get(Normalizar.tipo(nombre));
    }

    /**
     * Resuelve un tipo y reporta un error si no está declarado.
     */
    public Tipo resolverTipo(NodoAST nodo, String nombre) {
        String nombreNormalizado = Normalizar.tipo(nombre);
        Tipo tipo = nombreNormalizado == null ? null : tablaTipos.get(nombreNormalizado);
        if (tipo == null) {
            reportar(nodo, "Tipo no declarado: " + nombre);
            return error();
        }
        return tipo;
    }

    public Tipo registrarArreglo(Tipo tipoElemento, List<Integer> dimensiones) {
        return tablaTipos.registrarArreglo(new Arreglo(tipoElemento, dimensiones));
    }

    /**
     * Devuelve el tipo resultante de aplicar un índice a un arreglo.
     */
    public Tipo tipoElementoTrasIndice(Arreglo arreglo) {
        List<Integer> dimensiones = arreglo.getDimensiones();
        if (dimensiones.size() <= 1) return arreglo.getTipoElemento();
        List<Integer> restantes = new ArrayList<>(dimensiones.subList(1, dimensiones.size()));
        return registrarArreglo(arreglo.getTipoElemento(), restantes);
    }

    /**
     * Abre un scope semántico que se cierra automáticamente al finalizar un
     * bloque try-with-resources.
     */
    public ScopeSemantico abrirScope(String nombre) {
        return ScopeSemantico.abrir(tablaSimbolos, nombre);
    }

    public void reportar(NodoAST n, String msg) {
        String clave = (n != null ? n.pos().clave() : "-") + "|" + msg;
        if (!mensajesReportados.add(clave)) return;
        errores.error(n != null ? n.pos() : null, msg);
    }

    // Información asociada a nodos y scopes

    /**
     * Asocia al nodo el tipo inferido durante el análisis semántico.
     */
    public void registrarTipo(NodoAST nodo, Tipo tipo) {
        if (nodo != null && tipo != null) {
            tiposNodos.put(nodo, tipo);
        }
    }

    /**
     * Devuelve el tipo inferido para el nodo, o {@code null} si no se registró.
     */
    public Tipo getTipo(NodoAST nodo) {
        return tiposNodos.get(nodo);
    }

    public Map<NodoAST, Tipo> tiposNodos() {
        return Collections.unmodifiableMap(tiposNodos);
    }

    public void registrarLlamada(NodoAST nodo, Simbolo simbolo) {
        if (nodo != null && simbolo != null) {
            llamadasResueltas.put(nodo, simbolo);
        }
    }

    public Simbolo getLlamadaResuelta(NodoAST nodo) {
        return llamadasResueltas.get(nodo);
    }

    public Map<NodoAST, Simbolo> llamadasResueltas() {
        return Collections.unmodifiableMap(llamadasResueltas);
    }

    public void registrarSimboloResuelto(NodoAST nodo, Simbolo simbolo) {
        if (nodo != null && simbolo != null) {
            simbolosResueltos.put(nodo, simbolo);
        }
    }

    public Simbolo getSimboloResuelto(NodoAST nodo) {
        return simbolosResueltos.get(nodo);
    }

    public Map<NodoAST, Simbolo> simbolosResueltos() {
        return Collections.unmodifiableMap(simbolosResueltos);
    }

    public void entrarClase(Clase clase) {
        clasesActuales.push(Objects.requireNonNull(clase));
    }

    public void salirClase() {
        if (!clasesActuales.isEmpty()) clasesActuales.pop();
    }

    public Clase claseActual() {
        return clasesActuales.peek();
    }

    public boolean puedeAcceder(Simbolo simbolo) {
        if (simbolo == null || simbolo.getClaseDeclarante() == null) return true;
        Clase claseActual = claseActual();
        String paqueteActual = claseActual == null ? "" : claseActual.getPaquete();
        return switch (simbolo.getModificadorAcceso()) {
            case PUBLIC -> true;
            case PRIVATE -> claseActual != null
                    && claseActual.getIdentificador().equals(simbolo.getClaseDeclarante());
            case PROTECTED -> simbolo.getPaqueteDeclarante().equals(paqueteActual)
                    || claseActual != null && claseActual.esSubclaseDe(simbolo.getClaseDeclarante());
            case DEFAULT -> true;
        };
    }

    public boolean validarAcceso(NodoAST nodo, Simbolo simbolo) {
        if (puedeAcceder(simbolo)) return true;
        reportar(nodo, "El miembro '" + simbolo.getNombre() + "' no es accesible desde esta clase");
        return false;
    }

    // Contexto de retorno y ciclos

    public void entrarRetorno(Tipo tipo) {
        pilaRetornos.push(tipo == null ? error() : tipo);
    }

    public void salirRetorno() {
        if (!pilaRetornos.isEmpty()) pilaRetornos.pop();
    }

    public Tipo retornoActual() {
        return pilaRetornos.peek();
    }

    public void entrarBucle() {
        nivelBucles++;
    }

    public void salirBucle() {
        if (nivelBucles > 0) nivelBucles--;
    }

    public void entrarSeleccion() {
        nivelSeleccion++;
    }

    public void salirSeleccion() {
        if (nivelSeleccion > 0) nivelSeleccion--;
    }

    public boolean enBucle() {
        return nivelBucles > 0;
    }

    public boolean enSeleccion() {
        return nivelSeleccion > 0;
    }

}
