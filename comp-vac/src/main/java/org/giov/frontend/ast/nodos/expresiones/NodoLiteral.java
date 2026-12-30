package org.giov.frontend.ast.nodos.expresiones;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.types.Tipo;
import org.giov.util.Posicion;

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

    public String getTipoLiteral() {
        return tipoLiteral;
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

}
