package org.giov.ast.nodos.declaraciones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoSentencia;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ScopeSemantico;
import org.giov.simbolos.modelo.Simbolo;
import org.giov.tipos.CategoriaTipo;
import org.giov.tipos.Tipo;
import org.giov.tipos.compuestos.Clase;
import org.giov.tipos.compuestos.Estructura;
import org.giov.tipos.compuestos.TipoCompuesto;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class NodoEstructuraOClase extends NodoSentencia {
    private final String nombre;
    private final String nombreSuperClase;
    private final boolean esClase;
    private final List<NodoDeclaracionVar> atributos;
    private final List<NodoFuncion> constructores;
    private final List<NodoFuncion> metodos;

    public NodoEstructuraOClase(Posicion posicion, String nombre, boolean esClase,
                                List<NodoDeclaracionVar> atributos, List<NodoFuncion> constructores,
                                List<NodoFuncion> metodos) {
        this(posicion, nombre, esClase, null, atributos, constructores, metodos);
    }

    public NodoEstructuraOClase(Posicion posicion, String nombre, boolean esClase, String nombreSuperClase,
                                List<NodoDeclaracionVar> atributos, List<NodoFuncion> constructores,
                                List<NodoFuncion> metodos) {
        super(posicion);
        this.nombre = nombre;
        this.esClase = esClase;
        this.nombreSuperClase = nombreSuperClase;
        this.atributos = listaInmutable(atributos);
        this.constructores = listaInmutable(constructores);
        this.metodos = listaInmutable(metodos);
    }

    public String getNombre() {
        return nombre;
    }

    public String getNombreSuperClase() {
        return nombreSuperClase;
    }

    public List<NodoDeclaracionVar> getAtributos() {
        return atributos;
    }

    public List<NodoFuncion> getConstructores() {
        return constructores;
    }

    public List<NodoFuncion> getMetodos() {
        return metodos;
    }

    public TipoCompuesto predeclararTipo(ColeccionContext ctx) {
        if (ctx.tablaTipos().get(nombre) != null) {
            ctx.reportar(this, "Tipo duplicado: " + nombre);
            return null;
        }

        TipoCompuesto tipo = esClase
                ? new Clase(nombre, CategoriaTipo.CLASE, Map.of(), paqueteDeArchivo())
                : new Estructura(nombre, CategoriaTipo.ESTRUCTURA, Map.of());
        if (esClase) {
            ctx.tablaTipos().registrarClase((Clase) tipo);
        } else {
            ctx.tablaTipos().registrarEstructura((Estructura) tipo);
        }
        return tipo;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        recolectar(ctx, predeclararTipo(ctx));
    }

    public void recolectar(ColeccionContext ctx, TipoCompuesto tipo) {
        if (tipo == null) return;
        configurarSuperClase(ctx, tipo);

        try (ScopeSemantico scope = ctx.abrirScope(nombre)) {
            for (NodoDeclaracionVar atributo : atributos) {
                Tipo campo = atributo.tipoResuelto(ctx);
                Simbolo simboloAtributo = crearSimboloAtributo(tipo, atributo, campo);
                if (!tipo.registrarCampo(atributo.getNombre(), campo, simboloAtributo)) {
                    ctx.reportar(atributo, "Atributo duplicado: " + atributo.getNombre());
                    continue;
                }
                if (!ctx.tablaSimbolos().insertar(atributo.getNombre(), simboloAtributo)) {
                    ctx.reportar(atributo, "Símbolo duplicado: " + atributo.getNombre());
                }
            }
            for (NodoFuncion constructor : constructores) {
                tipo.registrarConstructor(constructor.recolectarComoMiembro(
                        ctx, identificadorClase(tipo), paqueteDeArchivo()));
            }
            for (NodoFuncion metodo : metodos) {
                tipo.registrarMetodo(metodo.recolectarComoMiembro(
                        ctx, identificadorClase(tipo), paqueteDeArchivo()));
            }
        }
    }

    private void configurarSuperClase(ColeccionContext ctx, TipoCompuesto tipo) {
        if (nombreSuperClase == null || !(tipo instanceof Clase clase)) return;
        Tipo tipoPadre = ctx.tablaTipos().get(nombreSuperClase);
        if (!(tipoPadre instanceof Clase superClase)) {
            ctx.reportar(this, "La clase padre '" + nombreSuperClase + "' no está declarada");
            return;
        }
        if (superClase.esSubclaseDe(clase.getIdentificador())) {
            ctx.reportar(this, "Herencia circular entre '" + nombre + "' y '" + nombreSuperClase + "'");
            return;
        }
        clase.setSuperClase(superClase);
    }

    private Simbolo crearSimboloAtributo(TipoCompuesto tipo, NodoDeclaracionVar atributo, Tipo campo) {
        if (!(tipo instanceof Clase clase)) return Simbolo.variable(atributo.getNombre(), campo);
        return Simbolo.atributo(atributo.getNombre(), campo, atributo.getModificadorAcceso(),
                clase.getIdentificador(), clase.getPaquete());
    }

    private String identificadorClase(TipoCompuesto tipo) {
        return tipo instanceof Clase clase ? clase.getIdentificador() : null;
    }

    private String paqueteDeArchivo() {
        String archivo = pos().archivo();
        if (archivo == null) return "";
        int separador = archivo.lastIndexOf('/');
        if (separador < 0) return "";
        return archivo.substring(0, separador).replace('/', '.');
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipoDeclarado = ctx.tablaTipos().get(nombre);
        Clase claseActual = tipoDeclarado instanceof Clase clase ? clase : null;
        if (claseActual != null) ctx.entrarClase(claseActual);
        try {
            try (ScopeSemantico scope = ctx.abrirScope(nombre)) {
                insertarCamposHeredados(ctx, claseActual);
                insertarMetodosEnScope(ctx, claseActual);
                analizarMiembros(ctx);
            }
        } finally {
            if (claseActual != null) ctx.salirClase();
        }

        return registrarTipo(ctx, tipoDeclarado == null ? ctx.error() : tipoDeclarado);
    }

    private void insertarCamposHeredados(ColeccionContext ctx, Clase claseActual) {
        if (claseActual == null) return;
        for (String nombreCampo : claseActual.nombresCampos()) {
            Simbolo simbolo = claseActual.buscarSimboloCampo(nombreCampo);
            if (simbolo != null) ctx.tablaSimbolos().insertar(nombreCampo, simbolo);
        }
    }

    private void insertarMetodosEnScope(ColeccionContext ctx, Clase claseActual) {
        String claseDeclarante = claseActual == null ? null : claseActual.getIdentificador();
        String paqueteDeclarante = claseActual == null
                ? paqueteDeArchivo() : claseActual.getPaquete();
        for (NodoFuncion metodo : metodos) {
            if (metodo != null) {
                metodo.recolectarComoMiembro(ctx, claseDeclarante, paqueteDeclarante);
            }
        }
        if (claseActual == null || claseActual.getSuperClase() == null) return;
        for (String nombreMetodo : claseActual.getSuperClase().nombresMetodos()) {
            for (Simbolo metodo : claseActual.getSuperClase().buscarMetodos(nombreMetodo)) {
                ctx.tablaSimbolos().insertarFuncion(nombreMetodo, metodo);
            }
        }
    }

    private void analizarMiembros(ColeccionContext ctx) {
        for (NodoDeclaracionVar atributo : atributos) {
            if (atributo != null) atributo.analizarSemantica(ctx);
        }
        for (NodoFuncion constructor : constructores) {
            if (constructor != null) constructor.analizarSemantica(ctx);
        }
        for (NodoFuncion metodo : metodos) {
            if (metodo != null) metodo.analizarSemantica(ctx);
        }
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        resultado.addAll(atributos);
        resultado.addAll(constructores);
        resultado.addAll(metodos);
        return List.copyOf(resultado);
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String claseAnterior = generador.getClaseActual();
        TipoCompuesto tipoAnterior = generador.getTipoClaseActual();
        Tipo tipo = generador.contexto().tablaTipos().get(nombre);
        String etiquetaClase = tipo instanceof Clase clase ? clase.getIdentificador() : nombre;
        generador.setClaseActual(etiquetaClase);
        generador.setTipoClaseActual(tipo instanceof TipoCompuesto compuesto ? compuesto : null);
        try {
            for (NodoFuncion constructor : constructores) {
                if (constructor != null) constructor.generarCodigo(generador);
            }
            for (NodoFuncion metodo : metodos) {
                if (metodo != null) metodo.generarCodigo(generador);
            }
        } finally {
            generador.setClaseActual(claseAnterior);
            generador.setTipoClaseActual(tipoAnterior);
        }
    }
}
