package org.giov.ast;

import org.giov.ast.nodos.declaraciones.NodoDeclaracionVar;
import org.giov.ast.nodos.declaraciones.NodoEstructuraOClase;
import org.giov.ast.nodos.declaraciones.NodoFuncion;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ValidadorModulos;
import org.giov.tipos.Tipo;
import org.giov.tipos.compuestos.TipoCompuesto;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class NodoProyecto extends NodoAST {
    private final List<NodoEstructuraOClase> tipos = new ArrayList<>();
    private final List<NodoDeclaracionVar> variablesGlobales = new ArrayList<>();
    private final List<NodoFuncion> funciones = new ArrayList<>();
    private final Map<String, ModuloProyecto> modulos = new LinkedHashMap<>();
    private NodoFuncion funcionMain;

    public NodoProyecto() {
        this(0, 0);
    }

    public NodoProyecto(int linea, int columna) {
        super(new Posicion(linea, columna));
    }

    public List<NodoEstructuraOClase> getTipos() {
        return tipos;
    }

    public List<NodoDeclaracionVar> getVariablesGlobales() {
        return variablesGlobales;
    }

    public List<NodoFuncion> getFunciones() {
        return funciones;
    }

    public List<ModuloProyecto> getModulos() {
        return List.copyOf(modulos.values());
    }

    public ModuloProyecto getModulo(String archivo) {
        return modulos.get(archivo);
    }

    public void registrarModulo(ModuloProyecto modulo) {
        Objects.requireNonNull(modulo);
        if (modulos.putIfAbsent(modulo.getArchivo(), modulo) != null) {
            throw new IllegalArgumentException("Ya existe un módulo para el archivo: " + modulo.getArchivo());
        }
    }

    public NodoFuncion getFuncionMain() {
        return funcionMain;
    }

    public void setFuncionMain(NodoFuncion funcionMain) {
        this.funcionMain = funcionMain;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        List<TipoCompuesto> tiposDeclarados = new ArrayList<>(tipos.size());
        for (NodoEstructuraOClase tipo : tipos) {
            tiposDeclarados.add(tipo.predeclararTipo(ctx));
        }
        for (int i = 0; i < tipos.size(); i++) {
            tipos.get(i).recolectar(ctx, tiposDeclarados.get(i));
        }
        for (NodoDeclaracionVar variable : variablesGlobales) variable.recolectar(ctx);
        for (NodoFuncion funcion : funciones) funcion.recolectar(ctx);
        if (funcionMain != null) funcionMain.recolectar(ctx, true);
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        new ValidadorModulos().validar(this, ctx.errores());
        for (NodoEstructuraOClase tipo : tipos) {
            if (tipo != null) tipo.analizarSemantica(ctx);
        }
        for (NodoDeclaracionVar variable : variablesGlobales) {
            if (variable != null) variable.analizarSemantica(ctx);
        }
        for (NodoFuncion funcion : funciones) {
            if (funcion != null) funcion.analizarSemantica(ctx);
        }
        if (funcionMain != null) funcionMain.analizarSemantica(ctx);
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        resultado.addAll(tipos);
        resultado.addAll(variablesGlobales);
        resultado.addAll(funciones);
        if (funcionMain != null) resultado.add(funcionMain);
        return List.copyOf(resultado);
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        for (NodoDeclaracionVar variable : variablesGlobales) {
            if (variable != null) variable.generarCodigo(generador);
        }
        for (NodoEstructuraOClase tipo : tipos) {
            if (tipo != null) tipo.generarCodigo(generador);
        }
        for (NodoFuncion funcion : funciones) {
            if (funcion != null) funcion.generarCodigo(generador);
        }
        if (funcionMain != null) {
            funcionMain.generarCodigo(generador);
        }
    }
}