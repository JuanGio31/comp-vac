package org.giov.ast.nodos.declaraciones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoSentencia;
import org.giov.semantico.ColeccionContext;
import org.giov.sym.ModificadorAcceso;
import org.giov.sym.Simbolo;
import org.giov.tipos.Clase;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoFuncion extends NodoAST {
    private final String nombre;
    private final String tipoReturn;
    private final List<NodoParametro> parametros;
    private final List<NodoSentencia> bloque;
    private final ModificadorAcceso modificadorAcceso;
    private final boolean tieneOverride;

    public NodoFuncion(Posicion posicion, String nombre, String tipoReturn,
                       List<NodoParametro> parametros, List<NodoSentencia> bloque) {
        this(posicion, nombre, tipoReturn, parametros, bloque, ModificadorAcceso.PUBLIC);
    }

    public NodoFuncion(Posicion posicion, String nombre, String tipoReturn,
                       List<NodoParametro> parametros, List<NodoSentencia> bloque,
                       ModificadorAcceso modificadorAcceso) {
        this(posicion, nombre, tipoReturn, parametros, bloque, modificadorAcceso, false);
    }

    public NodoFuncion(Posicion posicion, String nombre, String tipoReturn,
                       List<NodoParametro> parametros, List<NodoSentencia> bloque,
                       ModificadorAcceso modificadorAcceso, boolean tieneOverride) {
        super(posicion);
        this.nombre = nombre;
        this.tipoReturn = tipoReturn;
        this.parametros = listaInmutable(parametros);
        this.bloque = listaInmutable(bloque);
        this.modificadorAcceso = modificadorAcceso;
        this.tieneOverride = tieneOverride;
    }

    public String getNombre() { return nombre; }
    public List<NodoParametro> getParametros() { return parametros; }
    public List<NodoSentencia> getBloque() { return bloque; }

    @Override
    public void recolectar(ColeccionContext ctx) {
        recolectar(ctx, false);
    }

    public void recolectar(ColeccionContext ctx, boolean esMain) {
        Simbolo simboloBase = crearSimbolo(ctx);
        Simbolo simbolo = esMain ? Simbolo.fMain(nombre) : simboloBase;
        if (!ctx.tablaSimbolos().insertar(nombre, simbolo)) {
            ctx.reportar(this, "Símbolo duplicado: " + nombre);
        }
        recolectarCuerpo(ctx, simboloBase);
    }

    /**
     * Recolecta un método o constructor de una clase permitiendo sobrecargas
     * con distinta lista de tipos de parámetros.
     */
    public Simbolo recolectarComoMiembro(ColeccionContext ctx) {
        return recolectarComoMiembro(ctx, null, null);
    }

    public Simbolo recolectarComoMiembro(ColeccionContext ctx, String claseDeclarante,
                                         String paqueteDeclarante) {
        Simbolo simbolo = crearSimbolo(ctx, claseDeclarante, paqueteDeclarante);
        if (!ctx.tablaSimbolos().insertarFuncion(nombre, simbolo)) {
            ctx.reportar(this, "Símbolo duplicado: " + nombre);
        }
        recolectarCuerpo(ctx, simbolo);
        return simbolo;
    }

    private void recolectarCuerpo(ColeccionContext ctx, Simbolo simboloBase) {
        // Los parámetros y el cuerpo se analizan en la segunda pasada.
    }

    public Simbolo crearSimbolo(ColeccionContext ctx) {
        return crearSimbolo(ctx, null, null);
    }

    private Simbolo crearSimbolo(ColeccionContext ctx, String claseDeclarante, String paqueteDeclarante) {
        String retorno = tipoReturn == null ? "void" : tipoReturn;
        Tipo tipoRetorno = ctx.resolverTipo(this, retorno);
        List<Tipo> tiposParametros = parametros.stream()
                .map(parametro -> parametro.tipoResuelto(ctx))
                .toList();
        if (claseDeclarante == null) return Simbolo.funcion(nombre, tipoRetorno, tiposParametros);
        return Simbolo.miembroFuncion(nombre, tipoRetorno, tiposParametros, modificadorAcceso,
                claseDeclarante, paqueteDeclarante);
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        String retorno = tipoReturn == null ? "void" : tipoReturn;
        Tipo tipoRetorno = ctx.resolverTipo(this, retorno);
        if (tieneOverride) validarOverride(ctx, tipoRetorno);

        ctx.tablaSimbolos().entrarScope(nombre);
        try {
            ctx.entrarRetorno(tipoRetorno);
            try {
                for (NodoParametro parametro : parametros) {
                    if (parametro != null) {
                        parametro.recolectar(ctx, parametro.tipoResuelto(ctx));
                        parametro.analizarSemantica(ctx);
                    }
                }
                analizarLista(ctx, bloque);
            } finally {
                ctx.salirRetorno();
            }
        } finally {
            ctx.tablaSimbolos().salirScope();
        }

        return registrarTipo(ctx, tipoRetorno);
    }

    private void validarOverride(ColeccionContext ctx, Tipo tipoRetorno) {
        var claseActual = ctx.claseActual();
        if (claseActual == null || claseActual.getSuperClase() == null) {
            ctx.reportar(this, "El método '" + nombre + "' anotado con @Override no sobrescribe ningún método");
            return;
        }

        List<Tipo> tiposParametros = parametros.stream()
                .map(parametro -> parametro.tipoResuelto(ctx))
                .toList();
        List<Simbolo> candidatos = claseActual.getSuperClase().buscarMetodos(nombre).stream()
                .filter(ctx::puedeAcceder)
                .filter(metodo -> metodo.getTiposParametros().equals(tiposParametros))
                .toList();
        if (candidatos.isEmpty()) {
            ctx.reportar(this, "El método '" + nombre
                    + "' anotado con @Override no sobrescribe ningún método heredado compatible");
            return;
        }

        boolean retornoCompatible = candidatos.stream()
                .anyMatch(metodo -> esRetornoCompatible(tipoRetorno, metodo.getTipo()));
        if (!retornoCompatible) {
            ctx.reportar(this, "El tipo de retorno del método '" + nombre
                    + "' anotado con @Override no es compatible con el método heredado");
        }
    }

    private boolean esRetornoCompatible(Tipo retornoActual, Tipo retornoHeredado) {
        if (retornoActual == retornoHeredado) return true;
        if (retornoActual instanceof Clase claseActual
                && retornoHeredado instanceof Clase claseHeredada) {
            return claseActual.esSubclaseDe(claseHeredada.getIdentificador());
        }
        return false;
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        resultado.addAll(parametros);
        resultado.addAll(bloque);
        return List.copyOf(resultado);
    }
}
