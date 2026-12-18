package org.giov.semantico;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.nodos.expresiones.NodoAcceso;
import org.giov.sym.Simbolo;
import org.giov.tipos.Tipo;
import org.giov.tipos.TipoCompuesto;

import java.util.ArrayList;
import java.util.List;

/**
 * Utilidad semántica para validar llamadas a funciones globales y métodos de
 * tipos compuestos (resolución de sobrecargas y compatibilidad de argumentos).
 */
public final class ValidadorLlamadas {

    private ValidadorLlamadas() {
    }

    public static Tipo invocarGlobal(ColeccionContext ctx, String nombre,
                                     List<NodoExpresion> args, NodoAST nodoLlamada) {
        List<Simbolo> candidatos = ctx.tablaSimbolos().getTodos(nombre);
        if (candidatos.isEmpty()) {
            for (NodoExpresion arg : args) if (arg != null) arg.analizarSemantica(ctx);
            ctx.reportar(nodoLlamada, "Función no declarada: " + nombre);
            return ctx.error();
        }
        return invocarCandidatos(ctx, candidatos, args, nodoLlamada, nombre);
    }

    public static Tipo invocarMetodo(ColeccionContext ctx, NodoExpresion receptor,
                                     String nombreMetodo, List<NodoExpresion> args,
                                     NodoAST nodoLlamada, NodoAcceso nodoMiembro) {
        Tipo tipoReceptor = receptor != null ? receptor.analizarSemantica(ctx) : ctx.error();
        List<Tipo> tiposArgs = new ArrayList<>(args.size());
        for (NodoExpresion arg : args) {
            tiposArgs.add(arg == null ? ctx.error() : arg.analizarSemantica(ctx));
        }

        if (tipoReceptor == null || tipoReceptor.esError()) return ctx.error();
        if (!(tipoReceptor instanceof TipoCompuesto compuesto)) {
            ctx.reportar(nodoLlamada, "No se puede invocar el método '" + nombreMetodo
                    + "' sobre un valor de tipo " + tipoReceptor.getNombre());
            return ctx.error();
        }

        List<Simbolo> metodos = compuesto.buscarMetodos(nombreMetodo);
        if (metodos.isEmpty()) {
            ctx.reportar(nodoLlamada, "El método '" + nombreMetodo + "' no existe en el tipo "
                    + compuesto.getNombre());
            return ctx.error();
        }

        List<Simbolo> metodosAccesibles = metodos.stream().filter(ctx::puedeAcceder).toList();
        if (metodosAccesibles.isEmpty()) {
            ctx.validarAcceso(nodoLlamada, metodos.getFirst());
            return ctx.error();
        }

        Simbolo elegido = ResolutorSobrecargas.seleccionar(metodosAccesibles, tiposArgs);
        if (elegido == null) {
            ctx.reportar(nodoLlamada, "Argumentos incompatibles para la llamada al método '"
                    + nombreMetodo + "' de " + compuesto.getNombre());
            return ctx.error();
        }

        Tipo retorno = elegido.getTipo() == null ? ctx.voidType() : elegido.getTipo();
        if (nodoMiembro != null) ctx.registrarTipo(nodoMiembro, retorno);
        return retorno;
    }

    public static Tipo invocarCandidatos(ColeccionContext ctx, List<Simbolo> candidatos,
                                          List<NodoExpresion> args, NodoAST nodoLlamada, String nombre) {
        List<Simbolo> funciones = new ArrayList<>();
        for (Simbolo candidato : candidatos) {
            if (candidato.esFuncion() || candidato.esMain()) {
                funciones.add(candidato);
            }
        }
        if (funciones.isEmpty()) {
            for (NodoExpresion arg : args) if (arg != null) arg.analizarSemantica(ctx);
            ctx.reportar(nodoLlamada, "El símbolo '" + nombre + "' no es una función");
            return ctx.error();
        }

        List<Simbolo> funcionesAccesibles = funciones.stream().filter(ctx::puedeAcceder).toList();
        if (funcionesAccesibles.isEmpty()) {
            ctx.validarAcceso(nodoLlamada, funciones.getFirst());
            return ctx.error();
        }

        List<Tipo> tiposArgs = new ArrayList<>(args.size());
        for (NodoExpresion arg : args) {
            tiposArgs.add(arg == null ? ctx.error() : arg.analizarSemantica(ctx));
        }

        if (funcionesAccesibles.size() == 1) {
            return invocarSimboloConTipos(ctx, funcionesAccesibles.getFirst(), args, tiposArgs, nodoLlamada);
        }

        Simbolo elegido = ResolutorSobrecargas.seleccionar(funcionesAccesibles, tiposArgs);
        if (elegido == null) {
            ctx.reportar(nodoLlamada, "Argumentos incompatibles para la llamada a '" + nombre + "'");
            return ctx.error();
        }
        return elegido.getTipo() == null ? ctx.voidType() : elegido.getTipo();
    }

    private static Tipo invocarSimboloConTipos(ColeccionContext ctx, Simbolo simbolo,
                                               List<NodoExpresion> args, List<Tipo> tiposArgs,
                                               NodoAST nodoLlamada) {
        if (simbolo.esMain()) {
            if (!args.isEmpty()) {
                ctx.reportar(nodoLlamada, "main no recibe argumentos");
            }
            return ctx.voidType();
        }

        List<Tipo> parametros = simbolo.getTiposParametros();
        if (args.size() != parametros.size()) {
            ctx.reportar(nodoLlamada, "Número de argumentos incorrecto para "
                    + simbolo.getNombre() + ": se esperaban " + parametros.size()
                    + " y se recibieron " + args.size());
        }

        int comunes = Math.min(args.size(), parametros.size());
        for (int i = 0; i < comunes; i++) {
            NodoExpresion arg = args.get(i);
            if (arg == null) continue;
            ctx.comprobadorTipos().validarAsignacion(arg, parametros.get(i), tiposArgs.get(i),
                    "argumento " + (i + 1) + " de llamada a " + simbolo.getNombre());
        }

        return simbolo.getTipo() == null ? ctx.voidType() : simbolo.getTipo();
    }
}
