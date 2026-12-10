package org.giov.builder;

import org.antlr.v4.runtime.ParserRuleContext;
import org.giov.ast.Nodo;
import org.giov.ast.NodoExpr;
import org.giov.ast.NodoSentencia;
import org.giov.utils.Posicion;
import org.giov.ylang.LanguajeYParser;
import org.giov.ylang.LanguajeYParserBaseVisitor;

import java.util.ArrayList;
import java.util.List;

public class YLangASTBuilder extends LanguajeYParserBaseVisitor<Nodo> {
    private Posicion pos(ParserRuleContext ctx) {
        return new Posicion(ctx.getStart().getLine(), ctx.getStart().getCharPositionInLine());
    }

    @Override
    public Nodo visitPrograma(LanguajeYParser.ProgramaContext ctx) {
        List<NodoSentencia.EstructuraOClase> structs = new ArrayList<>();
        if (ctx.seccionEstructuras() != null) {
            for (var est : ctx.seccionEstructuras().defEstructura()) {
                structs.add((NodoSentencia.EstructuraOClase) visit(est));
            }
        }

        List<Nodo.Funcion> funciones = ctx.seccionFunciones().defFuncion().stream().map(
                f -> (Nodo.Funcion) visit(f)
        ).toList();
        return new Nodo.Programa(pos(ctx), "Y", List.of(), structs, List.of(), funciones);
    }

    @Override
    public Nodo visitDefEstructura(LanguajeYParser.DefEstructuraContext ctx) {
        List<NodoSentencia.DeclaracionVar> atributos = new ArrayList<>();
        for (var m : ctx.miembroEstructura()) {
            String tipo = normalizarTipo(m.tipoBase().getText());
            String nombre = m.ID().getText();
            List<NodoExpr> dims = new ArrayList<>();
            if (m.dimensionesConstantes() != null) {
                for (var lit : m.dimensionesConstantes().INT()) {
                    dims.add(new NodoExpr.Literal(pos(m), Integer.parseInt(lit.getText()), "INT"));
                }
            }
            atributos.add(new NodoSentencia.DeclaracionVar(pos(m), tipo, nombre, dims, null));
        }
        return new NodoSentencia.EstructuraOClase(
                pos(ctx), ctx.ID().getText(), false, atributos, List.of(), List.of());
    }

    @Override
    public Nodo visitDefFuncion(LanguajeYParser.DefFuncionContext ctx) {
        String nombre = ctx.ID().getText();
        String tipoRet = ctx.tipoRetorno() != null ? normalizarTipo(ctx.tipoRetorno().getText()) : "VOID";

        List<Nodo.Parametro> parametros = new ArrayList<>();
        if (ctx.listaParametros() != null) {
            for (var p : ctx.listaParametros().parametro()) {
                boolean esRef = p.LBRACKET() != null || p.LBRACE() != null;
                String pTipo = p.tipoBase() != null ? normalizarTipo(p.tipoBase().getText()) : p.ID(0).getText();
                String pNombre = p.tipoBase() != null ? p.ID(0).getText() : p.ID(1).getText();
                parametros.add(new Nodo.Parametro(pos(p), pTipo, pNombre, esRef));
            }
        }
        return new Nodo.Funcion(pos(ctx), nombre, tipoRet, parametros, construirBloque(ctx.bloque()));
    }

    @Override
    public Nodo visitDeclaracionVariable(LanguajeYParser.DeclaracionVariableContext ctx) {
        String tipo = normalizarTipo(ctx.tipoBase().getText());
        String nombre = ctx.ID().getText();
        List<NodoExpr> dims = ctx.dimensionesExpr() != null
                ? ctx.dimensionesExpr().expresion().stream().map(e -> (NodoExpr) visit(e)).toList()
                : List.of();
        NodoExpr init = ctx.valorInicializacion() != null
                ? (NodoExpr) visit(ctx.valorInicializacion())
                : null;

        return new NodoSentencia.DeclaracionVar(pos(ctx), tipo, nombre, dims, init);
    }

    @Override
    public Nodo visitListaInicializacion(LanguajeYParser.ListaInicializacionContext ctx) {
        List<NodoExpr> elems = ctx.valorInicializacion().stream()
                .map(v -> (NodoExpr) visit(v)).toList();
        return new NodoExpr.InitArreglo(pos(ctx), elems);
    }

    @Override
    public Nodo visitAsignacion(LanguajeYParser.AsignacionContext ctx) {
        NodoExpr destino = (NodoExpr) visit(ctx.accesoVariable());
        if (ctx.ASSIGN() != null) {
            return new NodoSentencia.Asignacion(pos(ctx), destino, "=", (NodoExpr) visit(ctx.expresion()));
        }
        String op = ctx.INC() != null ? "++" : "--";
        return new NodoSentencia.SentenciaExpr(pos(ctx), new NodoExpr.ExprUnaria(pos(ctx), op, destino, true));
    }

    @Override
    public Nodo visitAccesoVariable(LanguajeYParser.AccesoVariableContext ctx) {
        Posicion p = pos(ctx);
        NodoExpr.Acceso actual = new NodoExpr.Acceso(p, null, ctx.ID(0).getText(), null, null);
        int idIdx = 1;
        int exprIdx = 0;
        for (int i = 1; i < ctx.getChildCount(); i++) {
            String tok = ctx.getChild(i).getText();
            if (tok.equals("[")) {
                actual = new NodoExpr.Acceso(p, actual, null,
                        List.of((NodoExpr.Acceso) visit(ctx.expresion(exprIdx++))), null);
                i += 2;
            } else if (tok.equals(".")) {
                actual = new NodoExpr.Acceso(p, actual, ctx.ID(idIdx++).getText(), null, null);
                i += 1;
            }
        }
        return actual;
    }

    @Override
    public Nodo visitSentenciaSi(LanguajeYParser.SentenciaSiContext ctx) {
        int totalConds = ctx.expresion().size();
        List<NodoSentencia> ramaFalsa = ctx.CONTRARIO() != null
                ? construirBloque(ctx.bloque(totalConds))
                : null;

        for (int i = totalConds - 1; i >= 1; i--) {
            ramaFalsa = List.of(new NodoSentencia.Si(
                    pos(ctx.expresion(i)),
                    (NodoExpr) visit(ctx.expresion(i)),
                    construirBloque(ctx.bloque(i)),
                    ramaFalsa
            ));
        }
        return new NodoSentencia.Si(
                pos(ctx), (NodoExpr) visit(ctx.expresion(0)), construirBloque(ctx.bloque(0)), ramaFalsa);
    }

    @Override
    public Nodo visitSentenciaElegir(LanguajeYParser.SentenciaElegirContext ctx) {
        List<NodoSentencia.Seleccion.RamaCaso> casos = ctx.casoElegir().stream()
                .map(c -> new NodoSentencia.Seleccion.RamaCaso(
                        pos(c), (NodoExpr) visit(c.expresion()), construirBloque(c.bloque())))
                .toList();
        List<NodoSentencia> ramaDef = ctx.casoSiempre() != null ? construirBloque(ctx.casoSiempre().bloque()) : null;
        return new NodoSentencia.Seleccion(pos(ctx), (NodoExpr) visit(ctx.expresion()), casos, ramaDef);
    }

    @Override
    public Nodo visitSentenciaPara(LanguajeYParser.SentenciaParaContext ctx) {
        NodoSentencia init = (NodoSentencia) visit(ctx.initPara());
        NodoExpr cond = (NodoExpr) visit(ctx.expresion());
        NodoSentencia upd = (NodoSentencia) visit(ctx.actPara());
        return new NodoSentencia.Para(pos(ctx), init, cond, upd, construirBloque(ctx.bloque()));
    }

    @Override
    public Nodo visitSentenciaMientras(LanguajeYParser.SentenciaMientrasContext ctx) {
        return new NodoSentencia.Mientras(
                pos(ctx), (NodoExpr) visit(ctx.expresion()), construirBloque(ctx.bloque()), false);
    }

    @Override
    public Nodo visitSentenciaHacerMientras(LanguajeYParser.SentenciaHacerMientrasContext ctx) {
        return new NodoSentencia.Mientras(
                pos(ctx), (NodoExpr) visit(ctx.expresion()), construirBloque(ctx.bloque()), true);
    }

    @Override
    public Nodo visitLlamadaFuncion(LanguajeYParser.LlamadaFuncionContext ctx) {
        List<NodoExpr> args = ctx.listaArgumentos() != null
                ? ctx.listaArgumentos().expresion().stream().map(e -> (NodoExpr) visit(e)).toList()
                : List.of();
        return new NodoExpr.Acceso(pos(ctx), null, ctx.ID().getText(), null, args);
    }

    @Override
    public Nodo visitSentencia(LanguajeYParser.SentenciaContext ctx) {
        if (ctx.llamadaFuncion() != null)
            return new NodoSentencia.SentenciaExpr(pos(ctx), (NodoExpr) visit(ctx.llamadaFuncion()));
        if (ctx.leerStmt() != null) return new NodoSentencia.SentenciaExpr(pos(ctx), new NodoExpr.Leer(pos(ctx)));
        if (ctx.ROMPER() != null) return new NodoSentencia.RomperContinuar(pos(ctx), true);
        if (ctx.CONTINUAR() != null) return new NodoSentencia.RomperContinuar(pos(ctx), false);
        return super.visitSentencia(ctx);
    }

    @Override
    public Nodo visitImprimirStmt(LanguajeYParser.ImprimirStmtContext ctx) {
        return new NodoSentencia.Imprimir(pos(ctx), List.of((NodoExpr) visit(ctx.expresion())), true);
    }

    @Override
    public Nodo visitLeerStmt(LanguajeYParser.LeerStmtContext ctx) {
        return new NodoExpr.Leer(pos(ctx));
    }

    @Override
    public Nodo visitRetornarStmt(LanguajeYParser.RetornarStmtContext ctx) {
        NodoExpr val = ctx.expresion() != null ? (NodoExpr) visit(ctx.expresion()) : null;
        return new NodoSentencia.Retornar(pos(ctx), val);
    }

    @Override
    public Nodo visitExprParentesis(LanguajeYParser.ExprParentesisContext ctx) {
        return visit(ctx.expresion());
    }

    @Override
    public Nodo visitExprUnaria(LanguajeYParser.ExprUnariaContext ctx) {
        return new NodoExpr.ExprUnaria(
                pos(ctx), ctx.getChild(0).getText(), (NodoExpr) visit(ctx.expresion()), false);
    }

    @Override
    public Nodo visitExprPostfijo(LanguajeYParser.ExprPostfijoContext ctx) {
        return new NodoExpr.ExprUnaria(
                pos(ctx), ctx.getChild(1).getText(), (NodoExpr) visit(ctx.expresion()), true);
    }

    @Override
    public Nodo visitExprMultiplicativa(LanguajeYParser.ExprMultiplicativaContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)),
                ctx.getChild(1).getText(), (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprAditiva(LanguajeYParser.ExprAditivaContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)),
                ctx.getChild(1).getText(), (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprRelacional(LanguajeYParser.ExprRelacionalContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)),
                ctx.getChild(1).getText(), (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprIgualdad(LanguajeYParser.ExprIgualdadContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)),
                ctx.getChild(1).getText(), (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprAnd(LanguajeYParser.ExprAndContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)),
                "&&", (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprOr(LanguajeYParser.ExprOrContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)),
                "||", (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitLiteral(LanguajeYParser.LiteralContext ctx) {
        if (ctx.INT() != null) return new NodoExpr.Literal(
                pos(ctx), Integer.parseInt(ctx.getText()), "INT");
        if (ctx.FLOAT() != null) return new NodoExpr.Literal(
                pos(ctx), Double.parseDouble(ctx.getText()), "FLOAT");
        if (ctx.STRING() != null)
            return new NodoExpr.Literal(
                    pos(ctx), ctx.getText().substring(1, ctx.getText().length() - 1), "STRING");
        if (ctx.CHAR() != null) return new NodoExpr.Literal(pos(ctx), ctx.getText().charAt(1), "CHAR");
        if (ctx.VERDADERO() != null) return new NodoExpr.Literal(pos(ctx), true, "BOOL");
        return new NodoExpr.Literal(pos(ctx), false, "BOOL");
    }

    private List<NodoSentencia> construirBloque(LanguajeYParser.BloqueContext ctx) {
        return ctx.sentencia().stream().map(s -> (NodoSentencia) visit(s)).toList();
    }

    private String normalizarTipo(String raw) {
        return switch (raw) {
            case "entero" -> "INT";
            case "flotante" -> "FLOAT";
            case "cadena" -> "STRING";
            case "caracter" -> "CHAR";
            case "bool" -> "BOOL";
            default -> raw;
        };
    }
}
