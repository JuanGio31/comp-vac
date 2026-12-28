package org.giov.ast.nodos.expresiones;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.List;
import java.util.Locale;

public class NodoLiteral extends NodoExpresion {
    private final Object valor;
    private final String tipoLiteral;

    public NodoLiteral(Posicion posicion, Object valor, String tipoLiteral) {
        super(posicion);
        this.valor = valor;
        this.tipoLiteral = tipoLiteral;
    }

    public Object getValor() {
        return valor;
    }


    @Override
    public List<NodoAST> hijos() {
        return List.of();
    }


    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        String clave = tipoLiteral == null ? "" : tipoLiteral.toUpperCase(Locale.ROOT);
        Tipo tipo = switch (clave) {
            case "INT" -> ctx.getTipo("int");
            case "FLOAT", "DOUBLE" -> ctx.getTipo("double");
            case "STRING" -> ctx.getTipo("String");
            case "CHAR" -> ctx.getTipo("char");
            case "BOOL", "BOOLEAN" -> ctx.getTipo("bool");
            case "NULL" -> ctx.nuloType();
            default -> ctx.getTipo(tipoLiteral);
        };
        if (tipo == null) {
            ctx.reportar(this, "Tipo de literal no reconocido: " + tipoLiteral);
            return registrarTipo(ctx, ctx.error());
        }
        return registrarTipo(ctx, tipo);
    }

    @Override
    public String generarExpresion(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        if (valor == null) return "null";
        if ("STRING".equalsIgnoreCase(tipoLiteral)) {
            return "\"" + valor + "\"";
        }
        if ("CHAR".equalsIgnoreCase(tipoLiteral)) {
            return "'" + valor + "'";
        }
        return String.valueOf(valor);
    }
}
