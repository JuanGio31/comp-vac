package org.giov.frontend.ast.nodos.expresiones;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.semantic.resolucion.ValidadorLlamadas;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.compuestos.TipoCompuesto;
import org.giov.util.Posicion;

import java.util.List;

public class NodoNuevoObjeto extends NodoExpresion {
    private final String nombreClase;
    private final List<NodoExpresion> args;

    public NodoNuevoObjeto(Posicion posicion, String nombreClase, List<NodoExpresion> args) {
        super(posicion);
        this.nombreClase = nombreClase;
        this.args = listaInmutable(args);
    }

    public String getNombreClase() {
        return nombreClase;
    }

    public List<NodoExpresion> getArgs() {
        return args;
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipo = ctx.resolverTipo(this, nombreClase);
        List<Tipo> tiposArgs = ValidadorLlamadas.analizarArgumentos(ctx, args);

        if (tipo == null || tipo.esError()) {
            return registrarTipo(ctx, ctx.error());
        }
        if (!(tipo instanceof TipoCompuesto compuesto)) {
            ctx.reportar(this, "El tipo '" + nombreClase + "' no es una clase o estructura instanciable");
            return registrarTipo(ctx, ctx.error());
        }

        Tipo resultado = ValidadorLlamadas.invocarConstructor(ctx, compuesto, args, tiposArgs, this);
        return registrarTipo(ctx, resultado.esError() ? ctx.error() : tipo);
    }

    @Override
    public List<NodoAST> hijos() {
        return List.copyOf(args);
    }

}
