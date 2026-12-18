package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ResolutorSobrecargas;
import org.giov.sym.Simbolo;
import org.giov.tipos.Tipo;
import org.giov.tipos.TipoCompuesto;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoNuevoObjeto extends NodoExpresion {
    private final String nombreClase;
    private final List<NodoExpresion> args;

    public NodoNuevoObjeto(Posicion posicion, String nombreClase, List<NodoExpresion> args) {
        super(posicion);
        this.nombreClase = nombreClase;
        this.args = listaInmutable(args);
    }

    public String getNombreClase() { return nombreClase; }
    public List<NodoExpresion> getArgs() { return args; }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        Tipo tipo = ctx.resolverTipo(this, nombreClase);

        List<Tipo> tiposArgs = new ArrayList<>(args.size());
        for (NodoExpresion arg : args) {
            tiposArgs.add(arg == null ? ctx.error() : arg.analizarSemantica(ctx));
        }

        if (tipo == null || tipo.esError()) {
            return registrarTipo(ctx, ctx.error());
        }
        if (!(tipo instanceof TipoCompuesto compuesto)) {
            ctx.reportar(this, "El tipo '" + nombreClase + "' no es una clase o estructura instanciable");
            return registrarTipo(ctx, ctx.error());
        }

        List<Simbolo> constructores = compuesto.constructores();
        if (constructores.isEmpty()) {
            if (!args.isEmpty()) {
                ctx.reportar(this, "El tipo '" + nombreClase
                        + "' no tiene un constructor con " + args.size() + " argumento(s)");
            }
        } else {
            List<Simbolo> constructoresAccesibles = constructores.stream().filter(ctx::puedeAcceder).toList();
            if (constructoresAccesibles.isEmpty()) {
                ctx.validarAcceso(this, constructores.getFirst());
            } else if (ResolutorSobrecargas.seleccionar(constructoresAccesibles, tiposArgs) == null) {
                ctx.reportar(this, "No hay un constructor de '" + nombreClase
                        + "' compatible con los argumentos proporcionados");
            }
        }

        return registrarTipo(ctx, tipo);
    }

    @Override
    public List<NodoAST> hijos() {
        return List.copyOf(args);
    }
}
