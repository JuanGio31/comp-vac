package org.giov.frontend.semantic.resolucion;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.nodos.expresiones.NodoAcceso;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.Tipo;
import org.giov.frontend.types.compuestos.TipoCompuesto;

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
            analizarArgumentos(ctx, args);
            ctx.reportar(nodoLlamada, "Función no declarada: " + nombre);
            return ctx.error();
        }
        return invocarCandidatos(ctx, candidatos, args, nodoLlamada, nombre);
    }

    public static Tipo invocarMetodo(ColeccionContext ctx, NodoExpresion receptor,
                                     String nombreMetodo, List<NodoExpresion> args,
                                     NodoAST nodoLlamada, NodoAcceso nodoMiembro) {
        Tipo tipoReceptor = receptor != null ? receptor.analizarSemantica(ctx) : ctx.error();
        List<Tipo> tiposArgs = analizarArgumentos(ctx, args);

        if (tipoInvalido(tipoReceptor) || hayTipoError(tiposArgs)) {
            return ctx.error();
        }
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

        List<Simbolo> metodosAccesibles = filtrarAccesibles(ctx, metodos);
        if (metodosAccesibles.isEmpty()) {
            ctx.validarAcceso(nodoLlamada, metodos.getFirst());
            return ctx.error();
        }

        Simbolo elegido = seleccionarSobrecarga(ctx, metodosAccesibles, tiposArgs,
                nodoLlamada, "Argumentos incompatibles para la llamada al método '"
                        + nombreMetodo + "' de " + compuesto.getNombre());
        if (elegido == null) return ctx.error();

        Tipo retorno = tipoRetorno(ctx, elegido);
        ctx.registrarLlamada(nodoLlamada, elegido);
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
            analizarArgumentos(ctx, args);
            ctx.reportar(nodoLlamada, "El símbolo '" + nombre + "' no es una función");
            return ctx.error();
        }

        List<Simbolo> funcionesAccesibles = filtrarAccesibles(ctx, funciones);
        if (funcionesAccesibles.isEmpty()) {
            ctx.validarAcceso(nodoLlamada, funciones.getFirst());
            return ctx.error();
        }

        List<Tipo> tiposArgs = analizarArgumentos(ctx, args);
        if (hayTipoError(tiposArgs)) return ctx.error();

        if (funcionesAccesibles.size() == 1) {
            Simbolo elegido = funcionesAccesibles.getFirst();
            Tipo retorno = invocarSimboloConTipos(ctx, elegido, args, tiposArgs, nodoLlamada);
            if (retorno.esError()) return retorno;
            ctx.registrarLlamada(nodoLlamada, elegido);
            return retorno;
        }

        Simbolo elegido = seleccionarSobrecarga(ctx, funcionesAccesibles, tiposArgs,
                nodoLlamada, "Argumentos incompatibles para la llamada a '" + nombre + "'");
        if (elegido == null) return ctx.error();
        ctx.registrarLlamada(nodoLlamada, elegido);
        return tipoRetorno(ctx, elegido);
    }

    /**
     * Valida una creación de objeto ya tipada y registra el constructor elegido
     * si la llamada es válida.
     */
    public static Tipo invocarConstructor(ColeccionContext ctx, TipoCompuesto compuesto,
                                          List<NodoExpresion> args, List<Tipo> tiposArgs,
                                          NodoAST nodoLlamada) {
        if (hayTipoError(tiposArgs)) return ctx.error();

        List<Simbolo> constructores = compuesto.constructores();
        if (constructores.isEmpty()) {
            if (!args.isEmpty()) {
                ctx.reportar(nodoLlamada, "El tipo '" + compuesto.getNombre()
                        + "' no tiene un constructor con " + args.size() + " argumento(s)");
                return ctx.error();
            }
            return compuesto;
        }

        List<Simbolo> accesibles = filtrarAccesibles(ctx, constructores);
        if (accesibles.isEmpty()) {
            ctx.validarAcceso(nodoLlamada, constructores.getFirst());
            return ctx.error();
        }

        Simbolo elegido = seleccionarSobrecarga(ctx, accesibles, tiposArgs, nodoLlamada,
                "No hay un constructor de '" + compuesto.getNombre()
                        + "' compatible con los argumentos proporcionados");
        if (elegido == null) return ctx.error();
        ctx.registrarLlamada(nodoLlamada, elegido);
        return compuesto;
    }

    public static List<Tipo> analizarArgumentos(ColeccionContext ctx,
                                                List<NodoExpresion> args) {
        List<Tipo> tipos = new ArrayList<>(args.size());
        for (NodoExpresion arg : args) {
            tipos.add(arg == null ? ctx.error() : arg.analizarSemantica(ctx));
        }
        return tipos;
    }

    private static List<Simbolo> filtrarAccesibles(ColeccionContext ctx, List<Simbolo> simbolos) {
        List<Simbolo> accesibles = new ArrayList<>();
        for (Simbolo simbolo : simbolos) {
            if (ctx.puedeAcceder(simbolo)) accesibles.add(simbolo);
        }
        return accesibles;
    }

    private static Simbolo seleccionarSobrecarga(ColeccionContext ctx,
                                                 List<Simbolo> candidatos,
                                                 List<Tipo> tiposArgs,
                                                 NodoAST nodoLlamada,
                                                 String mensajeError) {
        Simbolo elegido = ResolutorSobrecargas.seleccionar(candidatos, tiposArgs);
        if (elegido == null) ctx.reportar(nodoLlamada, mensajeError);
        return elegido;
    }

    private static Tipo tipoRetorno(ColeccionContext ctx, Simbolo simbolo) {
        return simbolo.getTipo() == null ? ctx.voidType() : simbolo.getTipo();
    }

    private static boolean tipoInvalido(Tipo tipo) {
        return tipo == null || tipo.esError();
    }

    private static boolean hayTipoError(List<Tipo> tipos) {
        return tipos.stream().anyMatch(tipo -> tipo == null || tipo.esError());
    }

    private static Tipo invocarSimboloConTipos(ColeccionContext ctx, Simbolo simbolo,
                                               List<NodoExpresion> args, List<Tipo> tiposArgs,
                                               NodoAST nodoLlamada) {
        if (simbolo.esMain()) {
            if (!args.isEmpty()) {
                ctx.reportar(nodoLlamada, "main no recibe argumentos");
                return ctx.error();
            }
            return ctx.voidType();
        }

        List<Tipo> parametros = simbolo.getTiposParametros();
        boolean valido = true;
        if (args.size() != parametros.size()) {
            ctx.reportar(nodoLlamada, "Número de argumentos incorrecto para "
                    + simbolo.getNombre() + ": se esperaban " + parametros.size()
                    + " y se recibieron " + args.size());
            valido = false;
        }

        int comunes = Math.min(args.size(), parametros.size());
        for (int i = 0; i < comunes; i++) {
            NodoExpresion arg = args.get(i);
            if (arg == null) continue;
            Tipo tipoValidado = ctx.comprobadorTipos().validarAsignacion(
                    arg, parametros.get(i), tiposArgs.get(i),
                    "argumento " + (i + 1) + " de llamada a " + simbolo.getNombre());
            if (tipoValidado == null || tipoValidado.esError()) valido = false;
        }

        if (!valido) return ctx.error();
        return tipoRetorno(ctx, simbolo);
    }
}
