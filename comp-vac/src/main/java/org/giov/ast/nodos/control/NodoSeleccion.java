package org.giov.ast.nodos.control;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.NodoSentencia;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoSeleccion extends NodoSentencia {
    private final NodoExpresion selector;
    private final List<NodoRamaCaso> casos;
    private final List<NodoSentencia> ramaDefault;

    public NodoSeleccion(Posicion posicion, NodoExpresion selector, List<NodoRamaCaso> casos,
                         List<NodoSentencia> ramaDefault) {
        super(posicion);
        this.selector = selector;
        this.casos = listaInmutable(casos);
        this.ramaDefault = listaInmutable(ramaDefault);
    }

    public NodoExpresion getSelector() {
        return selector;
    }

    public List<NodoRamaCaso> getCasos() {
        return casos;
    }

    public List<NodoSentencia> getRamaDefault() {
        return ramaDefault;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // Las ramas locales se analizan en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipoSelector = selector != null ? selector.analizarSemantica(ctx) : ctx.error();
        if (selector != null && tipoSelector != null && !tipoSelector.esError() && !esSelectorValido(tipoSelector)) {
            ctx.reportar(selector, "El selector de selección debe ser int, char, String o bool, pero es "
                    + tipoSelector.getNombre());
        }

        ctx.entrarSeleccion();
        try {
            for (NodoRamaCaso caso : casos) {
                if (caso != null) caso.validar(ctx, tipoSelector);
            }
            analizarEnScope(ctx, "seleccion-default@" + getLinea() + ":" + getColumna(), ramaDefault);
        } finally {
            ctx.salirSeleccion();
        }
        return registrarTipo(ctx, ctx.voidType());
    }

    private boolean esSelectorValido(Tipo tipo) {
        if (tipo == null) return false;
        String nombre = tipo.getNombre();
        return "int".equals(nombre) || "char".equals(nombre)
                || "String".equals(nombre) || "bool".equals(nombre);
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        if (selector != null) resultado.add(selector);
        resultado.addAll(casos);
        resultado.addAll(ramaDefault);
        return List.copyOf(resultado);
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String sel = selector.generarExpresion(generador);
        String lFin = generador.nuevaEtiqueta();
        String lDefault = ramaDefault.isEmpty() ? lFin : generador.nuevaEtiqueta();
        List<String> lCasos = new ArrayList<>(casos.size());

        for (NodoRamaCaso caso : casos) {
            String lCaso = generador.nuevaEtiqueta();
            lCasos.add(lCaso);
            if (caso != null && caso.getValor() != null) {
                String valCaso = caso.getValor().generarExpresion(generador);
                String cmp = generador.nuevoTemporal();
                generador.emitir("==", sel, valCaso, cmp);
                generador.emitirSiVerdadero(cmp, lCaso);
            }
        }
        generador.emitirSalto(lDefault);

        generador.apilarSalida(lFin);
        try {
            for (int i = 0; i < casos.size(); i++) {
                NodoRamaCaso caso = casos.get(i);
                generador.emitirEtiqueta(lCasos.get(i));
                if (caso != null) {
                    caso.generarCodigo(generador);
                }
            }
            if (!ramaDefault.isEmpty()) {
                generador.emitirEtiqueta(lDefault);
                try (AutoCloseable ignored = generador.abrirAmbito()) {
                    for (NodoSentencia sentencia : ramaDefault) {
                        if (sentencia != null) {
                            sentencia.generarCodigo(generador);
                        }
                    }
                } catch (Exception e) {
                    throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
                }
            }
            generador.emitirEtiqueta(lFin);
        } finally {
            generador.desapilarSalida();
        }
    }
}
