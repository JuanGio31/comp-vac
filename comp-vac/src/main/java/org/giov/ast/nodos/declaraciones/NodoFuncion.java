package org.giov.ast.nodos.declaraciones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoSentencia;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ScopeSemantico;
import org.giov.simbolos.modelo.ModificadorAcceso;
import org.giov.simbolos.modelo.Simbolo;
import org.giov.tipos.compuestos.Clase;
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

    public String getNombre() {
        return nombre;
    }

    public String getTipoReturn() {
        return tipoReturn;
    }

    public List<NodoParametro> getParametros() {
        return parametros;
    }

    public List<NodoSentencia> getBloque() {
        return bloque;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        recolectar(ctx, false);
    }

    public void recolectar(ColeccionContext ctx, boolean esMain) {
        Simbolo simboloBase = crearSimbolo(ctx);
        Simbolo simbolo = esMain ? Simbolo.fMain(nombre) : simboloBase;
        boolean insertado = esMain
                ? ctx.tablaSimbolos().insertar(nombre, simbolo)
                : ctx.tablaSimbolos().insertarFuncion(nombre, simbolo);
        if (!insertado) {
            ctx.reportar(this, "Símbolo duplicado: " + nombre);
        }
        recolectarCuerpo(ctx, simboloBase);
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

        try (ScopeSemantico scope = ctx.abrirScope(nombre)) {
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

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String firma = generador.firma(nombre, parametros);
        String etiquetaFunc = generador.getClaseActual() == null
                ? firma
                : generador.getClaseActual() + "::" + firma;
        generador.setFuncionActual(etiquetaFunc);
        generador.emitir("func_begin", etiquetaFunc, null, null);
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            int indiceParametro = 0;
            if (generador.getClaseActual() != null) {
                String thisOperando = generador.declararVariable("this");
                generador.emitir("param_decl", Integer.toString(indiceParametro++), thisOperando, null);
            }
            for (int indice = 0; indice < parametros.size(); indice++) {
                NodoParametro param = parametros.get(indice);
                if (param != null) {
                    String variable = generador.declararVariable(param.getNombre());
                    generador.emitir("param_decl", Integer.toString(indiceParametro++), variable, null);
                }
            }
            for (NodoSentencia sentencia : bloque) {
                if (sentencia != null) {
                    sentencia.generarCodigo(generador);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        } finally {
            generador.emitir("func_end", etiquetaFunc, null, null);
            generador.setFuncionActual(null);
        }
    }
}
