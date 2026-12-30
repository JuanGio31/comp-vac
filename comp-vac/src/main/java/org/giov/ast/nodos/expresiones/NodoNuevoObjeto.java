package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ValidadorLlamadas;
import org.giov.simbolos.modelo.Simbolo;
import org.giov.tipos.Tipo;
import org.giov.tipos.compuestos.TipoCompuesto;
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

    @Override
    public String generarExpresion(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String objeto = generador.nuevoTemporal();
        generador.emitir("new", nombreClase, null, objeto);

        Simbolo constructor = generador.contexto().getLlamadaResuelta(this);
        if (constructor != null) {
            List<String> argsOp = new ArrayList<>();
            argsOp.add(objeto);
            for (NodoExpresion arg : args) {
                argsOp.add(arg.generarExpresion(generador));
            }
            generador.emitirArgumentos(argsOp);
            generador.emitir("call", generador.nombreFuncion(constructor),
                    Integer.toString(argsOp.size()), null);
        }
        return objeto;
    }
}
