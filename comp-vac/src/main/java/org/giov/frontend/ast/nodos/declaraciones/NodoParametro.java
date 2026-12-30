package org.giov.frontend.ast.nodos.declaraciones;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.compuestos.Estructura;
import org.giov.frontend.types.Tipo;
import org.giov.util.Lenguaje;
import org.giov.util.Posicion;

import java.util.Collections;
import java.util.List;

public class NodoParametro extends NodoAST {
    private final String tipo;
    private final String nombre;
    private final boolean esReferencia;
    private final int dimensionesArreglo;

    public NodoParametro(Posicion posicion, String tipo, String nombre, boolean esReferencia) {
        this(posicion, tipo, nombre, esReferencia, 0);
    }

    public NodoParametro(Posicion posicion, String tipo, String nombre,
                         boolean esReferencia, int dimensionesArreglo) {
        super(posicion);
        this.tipo = tipo;
        this.nombre = nombre;
        this.esReferencia = esReferencia;
        this.dimensionesArreglo = Math.max(0, dimensionesArreglo);
    }

    public String getTipo() {
        return tipo;
    }

    public String getNombre() {
        return nombre;
    }

    public boolean isReferencia() {
        return esReferencia;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        recolectar(ctx, tipoResuelto(ctx));
    }

    public Tipo tipoResuelto(ColeccionContext ctx) {
        Tipo tipoBase = ctx.resolverTipo(this, tipo);
        if (dimensionesArreglo == 0 || tipoBase == null || tipoBase.esError()) return tipoBase;
        List<Integer> dimensiones = Collections.nCopies(dimensionesArreglo, 0);
        return ctx.registrarArreglo(tipoBase, dimensiones);
    }

    public void recolectar(ColeccionContext ctx, Tipo tipoParametro) {
        if (!ctx.tablaSimbolos().insertar(nombre, Simbolo.parametro(nombre, tipoParametro))) {
            ctx.reportar(this, "Símbolo duplicado: " + nombre);
        }
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipoParametro = tipoResuelto(ctx);
        if (pos().lenguaje() == Lenguaje.Y && tipoParametro != null && !tipoParametro.esError()) {
            validarPasoY(ctx, tipoParametro);
        }
        return registrarTipo(ctx, tipoParametro);
    }

    private void validarPasoY(ColeccionContext ctx, Tipo tipoParametro) {
        boolean esEstructura = tipoParametro instanceof Estructura;
        if (dimensionesArreglo > 0) {
            if (!esReferencia) {
                ctx.reportar(this,
                        "Los arreglos deben pasarse por referencia usando '[]'");
            }
            return;
        }
        if (esReferencia) {
            if (!esEstructura) {
                ctx.reportar(this,
                        "El paso por referencia '{}' solo se permite para estructuras, pero se encontró "
                                + tipoParametro.getNombre());
            }
        } else if (esEstructura) {
            ctx.reportar(this, "La estructura '" + tipoParametro.getNombre()
                    + "' debe pasarse por referencia usando '{}'");
        }
    }

    @Override
    public List<NodoAST> hijos() {
        return List.of();
    }
}
