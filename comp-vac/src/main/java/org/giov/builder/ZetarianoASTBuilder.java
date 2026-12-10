package org.giov.builder;

import org.antlr.v4.runtime.ParserRuleContext;
import org.giov.ast.Nodo;
import org.giov.ast.NodoExpr;
import org.giov.ast.NodoSentencia;
import org.giov.utils.Posicion;
import org.giov.zetariano.ZetarianoParser;
import org.giov.zetariano.ZetarianoParserBaseVisitor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ZetarianoASTBuilder extends ZetarianoParserBaseVisitor<Nodo> {
    private Posicion pos(ParserRuleContext ctx) {
        return new Posicion(ctx.getStart().getLine(), ctx.getStart().getCharPositionInLine());
    }

    @Override
    public Nodo visitPrograma(ZetarianoParser.ProgramaContext ctx) {
        NodoSentencia.EstructuraOClase clase = (NodoSentencia.EstructuraOClase) visit(ctx.definicionClase());
        return new Nodo.Programa(pos(ctx), "Z", List.of(), List.of(clase), List.of(), List.of());
    }

    @Override
    public Nodo visitDefinicionClase(ZetarianoParser.DefinicionClaseContext ctx) {
        String nombreClase = ctx.ID().getText();
        List<NodoSentencia.DeclaracionVar> atributos = new ArrayList<>();
        List<Nodo.Funcion> constructores = new ArrayList<>();
        List<Nodo.Funcion> metodos = new ArrayList<>();

        for (var miembro : ctx.miembroClase()) {
            if (miembro.declaracionAtributo() != null) {
                atributos.add((NodoSentencia.DeclaracionVar)
                        visit(miembro.declaracionAtributo().declaracionVariable()));
            } else if (miembro.declaracionConstructor() != null) {
                constructores.add((Nodo.Funcion) visit(miembro.declaracionConstructor()));
            } else if (miembro.declaracionMetodo() != null) {
                metodos.add((Nodo.Funcion) visit(miembro.declaracionMetodo()));
            }
        }
        return new NodoSentencia.EstructuraOClase(
                pos(ctx), nombreClase, true, atributos, constructores, metodos);
    }

    @Override
    public Nodo visitDeclaracionConstructor(ZetarianoParser.DeclaracionConstructorContext ctx) {
        return new Nodo.Funcion(
                pos(ctx), ctx.ID().getText(), ctx.ID().getText(),
                construirParams(ctx.listaParametros()), construirBloque(ctx.bloque())
        );
    }

    @Override
    public Nodo visitDeclaracionMetodo(ZetarianoParser.DeclaracionMetodoContext ctx) {
        String ret = normalizarTipo(ctx.tipoRetorno().getText());
        return new Nodo.Funcion(
                pos(ctx), ctx.ID().getText(), ret,
                construirParams(ctx.listaParametros()), construirBloque(ctx.bloque())
        );
    }

    @Override
    public Nodo visitDeclaracionVariable(ZetarianoParser.DeclaracionVariableContext ctx) {
        String tipoBase = normalizarTipo(ctx.tipo().tipoBase().getText());
        int dimsArreglo = ctx.tipo().COR_IZQ().size();
        List<NodoExpr> dims = Collections.nCopies(dimsArreglo, null);

        var decl = ctx.declaradorVar(0);
        NodoExpr init = decl.inicializador() != null ? (NodoExpr) visit(decl.inicializador()) : null;
        return new NodoSentencia.DeclaracionVar(pos(ctx), tipoBase, decl.ID().getText(), dims, init);
    }

    @Override
    public Nodo visitInicializadorArreglo(ZetarianoParser.InicializadorArregloContext ctx) {
        List<NodoExpr> items = ctx.inicializador().stream().map(i -> (NodoExpr) visit(i)).toList();
        return new NodoExpr.InitArreglo(pos(ctx), items);
    }

    @Override
    public Nodo visitAsignacion(ZetarianoParser.AsignacionContext ctx) {
        return new NodoSentencia.Asignacion(
                pos(ctx),
                (NodoExpr) visit(ctx.destinoAsignacion()),
                ctx.operadorAsignacion().getText(),
                (NodoExpr) visit(ctx.expresion())
        );
    }

    @Override
    public Nodo visitDestinoAsignacion(ZetarianoParser.DestinoAsignacionContext ctx) {
        Posicion p = pos(ctx);
        NodoExpr.Acceso actual = new NodoExpr.Acceso(p, null, ctx.ID(0).getText(), null, null);
        int idIdx = 1, exprIdx = 0;
        for (int i = 1; i < ctx.getChildCount(); i++) {
            String tok = ctx.getChild(i).getText();
            if (tok.equals("[")) {
                actual = new NodoExpr.Acceso(p, actual, null, List.of((NodoExpr) visit(ctx.expresion(exprIdx++))), null);
                i += 2;
            } else if (tok.equals(".")) {
                actual = new NodoExpr.Acceso(p, actual, ctx.ID(idIdx++).getText(), null, null);
                i += 1;
            }
        }
        return actual;
    }

    @Override
    public Nodo visitAccesoObjeto(ZetarianoParser.AccesoObjetoContext ctx) {
        Posicion p = pos(ctx);
        NodoExpr.Acceso actual = new NodoExpr.Acceso(p, null, ctx.ID().getText(), null, null);
        for (var suf : ctx.sufijoAcceso()) {
            if (suf.COR_IZQ() != null) {
                actual = new NodoExpr.Acceso(p, actual, null, List.of((NodoExpr) visit(suf.expresion())), null);
            } else if (suf.PAR_IZQ() != null) {
                List<NodoExpr> args = suf.listaArgumentos() != null
                        ? suf.listaArgumentos().expresion().stream().map(e -> (NodoExpr) visit(e)).toList()
                        : List.of();
                actual = new NodoExpr.Acceso(p, actual, null, null, args);
            } else if (suf.PUNTO() != null) {
                actual = new NodoExpr.Acceso(p, actual, suf.ID().getText(), null, null);
            }
        }
        return actual;
    }

    @Override
    public Nodo visitSentenciaIf(ZetarianoParser.SentenciaIfContext ctx) {
        List<NodoSentencia> ramaV = construirCuerpo(ctx.cuerpoControl(0));
        List<NodoSentencia> ramaF = ctx.ELSE() != null ? construirCuerpo(ctx.cuerpoControl(1)) : null;
        return new NodoSentencia.Si(pos(ctx), (NodoExpr) visit(ctx.expresion()), ramaV, ramaF);
    }

    @Override
    public Nodo visitSentenciaSwitch(ZetarianoParser.SentenciaSwitchContext ctx) {
        List<NodoSentencia.Seleccion.RamaCaso> casos = ctx.casoSwitch().stream()
                .map(c -> new NodoSentencia.Seleccion.RamaCaso(
                        pos(c),
                        (NodoExpr) visit(c.expresion()),
                        c.sentencia().stream().map(s -> (NodoSentencia) visit(s)).toList()
                )).toList();
        List<NodoSentencia> def = ctx.casoDefault() != null
                ? ctx.casoDefault().sentencia().stream().map(s -> (NodoSentencia) visit(s)).toList()
                : null;
        return new NodoSentencia.Seleccion(pos(ctx), (NodoExpr) visit(ctx.expresion()), casos, def);
    }

    @Override
    public Nodo visitSentenciaFor(ZetarianoParser.SentenciaForContext ctx) {
        NodoSentencia init = null;
        if (ctx.initFor() != null) {
            init = ctx.initFor().declaracionVariable() != null
                    ? (NodoSentencia) visit(ctx.initFor().declaracionVariable())
                    : (NodoSentencia) visit(ctx.initFor().listaExpresionesFor().itemFor(0));
        }
        NodoExpr cond = ctx.expresion() != null ? (NodoExpr) visit(ctx.expresion()) : null;
        NodoSentencia upd = ctx.actFor() != null
                ? (NodoSentencia) visit(ctx.actFor().listaExpresionesFor().itemFor(0))
                : null;
        return new NodoSentencia.Para(pos(ctx), init, cond, upd, construirCuerpo(ctx.cuerpoControl()));
    }

    @Override
    public Nodo visitItemFor(ZetarianoParser.ItemForContext ctx) {
        return ctx.asignacion() != null
                ? visit(ctx.asignacion())
                : new NodoSentencia.SentenciaExpr(pos(ctx), (NodoExpr) visit(ctx.expresionPostfija()));
    }

    @Override
    public Nodo visitSentenciaWhile(ZetarianoParser.SentenciaWhileContext ctx) {
        return new NodoSentencia.Mientras(pos(ctx), (NodoExpr) visit(ctx.expresion()), construirCuerpo(ctx.cuerpoControl()), false);
    }

    @Override
    public Nodo visitSentenciaDoWhile(ZetarianoParser.SentenciaDoWhileContext ctx) {
        return new NodoSentencia.Mientras(pos(ctx), (NodoExpr) visit(ctx.expresion()), construirBloque(ctx.bloque()), true);
    }

    @Override
    public Nodo visitStmtIncDec(ZetarianoParser.StmtIncDecContext ctx) {
        return new NodoSentencia.SentenciaExpr(pos(ctx), (NodoExpr) visit(ctx.expresionPostfija()));
    }

    @Override
    public Nodo visitStmtLlamadaObjeto(ZetarianoParser.StmtLlamadaObjetoContext ctx) {
        return new NodoSentencia.SentenciaExpr(pos(ctx), (NodoExpr) visit(ctx.accesoObjeto()));
    }

    @Override
    public Nodo visitStmtReturn(ZetarianoParser.StmtReturnContext ctx) {
        return new NodoSentencia.Retornar(pos(ctx), ctx.expresion() != null ? (NodoExpr) visit(ctx.expresion()) : null);
    }

    @Override
    public Nodo visitStmtBreak(ZetarianoParser.StmtBreakContext ctx) {
        return new NodoSentencia.RomperContinuar(pos(ctx), true);
    }

    @Override
    public Nodo visitStmtContinue(ZetarianoParser.StmtContinueContext ctx) {
        return new NodoSentencia.RomperContinuar(pos(ctx), false);
    }

    @Override
    public Nodo visitImprimirStmt(ZetarianoParser.ImprimirStmtContext ctx) {
        List<NodoExpr> lista = ctx.expresion() != null ? List.of((NodoExpr) visit(ctx.expresion())) : List.of();
        return new NodoSentencia.Imprimir(pos(ctx), lista, ctx.PRINTLN() != null);
    }

    @Override
    public Nodo visitLeerStmt(ZetarianoParser.LeerStmtContext ctx) {
        return new NodoExpr.Leer(pos(ctx));
    }

    @Override
    public Nodo visitExpresionPostfija(ZetarianoParser.ExpresionPostfijaContext ctx) {
        return new NodoExpr.ExprUnaria(pos(ctx), ctx.INC() != null ? "++" : "--", (NodoExpr) visit(ctx.destinoAsignacion()), true);
    }

    @Override
    public Nodo visitExprParentesis(ZetarianoParser.ExprParentesisContext ctx) {
        return visit(ctx.expresion());
    }

    @Override
    public Nodo visitExprNuevoObjeto(ZetarianoParser.ExprNuevoObjetoContext ctx) {
        List<NodoExpr> args = ctx.listaArgumentos() != null
                ? ctx.listaArgumentos().expresion().stream().map(e -> (NodoExpr) visit(e)).toList()
                : List.of();
        return new NodoExpr.NuevoObjeto(pos(ctx), ctx.ID().getText(), args);
    }

    @Override
    public Nodo visitExprNuevoArreglo(ZetarianoParser.ExprNuevoArregloContext ctx) {
        List<NodoExpr> dims = ctx.expresion().stream().map(e -> (NodoExpr) visit(e)).toList();
        return new NodoExpr.NuevoArreglo(pos(ctx), normalizarTipo(ctx.tipoBase().getText()), dims);
    }

    @Override
    public Nodo visitExprPostIncDec(ZetarianoParser.ExprPostIncDecContext ctx) {
        return new NodoExpr.ExprUnaria(pos(ctx), ctx.getChild(1).getText(), (NodoExpr) visit(ctx.expresion()), true);
    }

    @Override
    public Nodo visitExprUnaria(ZetarianoParser.ExprUnariaContext ctx) {
        return new NodoExpr.ExprUnaria(pos(ctx), ctx.getChild(0).getText(), (NodoExpr) visit(ctx.expresion()), false);
    }

    @Override
    public Nodo visitExprMultiplicativa(ZetarianoParser.ExprMultiplicativaContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)), ctx.getChild(1).getText(), (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprAditiva(ZetarianoParser.ExprAditivaContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)), ctx.getChild(1).getText(), (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprRelacional(ZetarianoParser.ExprRelacionalContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)), ctx.getChild(1).getText(), (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprIgualdad(ZetarianoParser.ExprIgualdadContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)), ctx.getChild(1).getText(), (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprAnd(ZetarianoParser.ExprAndContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)), "&&", (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprOr(ZetarianoParser.ExprOrContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)), "||", (NodoExpr) visit(ctx.expresion(1)));
    }

    @Override
    public Nodo visitExprTernaria(ZetarianoParser.ExprTernariaContext ctx) {
        return new NodoExpr.ExprTernaria(pos(ctx), (NodoExpr) visit(ctx.expresion(0)), (NodoExpr) visit(ctx.expresion(1)), (NodoExpr) visit(ctx.expresion(2)));
    }

    @Override
    public Nodo visitLiteral(ZetarianoParser.LiteralContext ctx) {
        if (ctx.INT_LIT() != null) return new NodoExpr.Literal(pos(ctx), Integer.parseInt(ctx.getText()), "INT");
        if (ctx.DOUBLE_LIT() != null) return new NodoExpr.Literal(pos(ctx), Double.parseDouble(ctx.getText()), "FLOAT");
        if (ctx.STRING_LIT() != null)
            return new NodoExpr.Literal(pos(ctx), ctx.getText().substring(1, ctx.getText().length() - 1), "STRING");
        if (ctx.CHAR_LIT() != null) return new NodoExpr.Literal(pos(ctx), ctx.getText().charAt(1), "CHAR");
        if (ctx.TRUE() != null) return new NodoExpr.Literal(pos(ctx), true, "BOOL");
        if (ctx.FALSE() != null) return new NodoExpr.Literal(pos(ctx), false, "BOOL");
        return new NodoExpr.Literal(pos(ctx), null, "NULL");
    }

    private List<Nodo.Parametro> construirParams(ZetarianoParser.ListaParametrosContext ctx) {
        if (ctx == null) return List.of();
        return ctx.parametro().stream().map(p -> {
            boolean esRef = !p.tipo().COR_IZQ().isEmpty() || !esPrimitivo(p.tipo().tipoBase().getText());
            return new Nodo.Parametro(pos(p), normalizarTipo(p.tipo().tipoBase().getText()), p.ID().getText(), esRef);
        }).toList();
    }

    private List<NodoSentencia> construirBloque(ZetarianoParser.BloqueContext ctx) {
        return ctx.sentencia().stream().map(s -> (NodoSentencia) visit(s)).toList();
    }

    private List<NodoSentencia> construirCuerpo(ZetarianoParser.CuerpoControlContext ctx) {
        if (ctx.bloque() != null) return construirBloque(ctx.bloque());
        return List.of((NodoSentencia) visit(ctx.sentencia()));
    }

    private boolean esPrimitivo(String t) {
        return List.of("int", "double", "char", "boolean", "String").contains(t);
    }

    private String normalizarTipo(String raw) {
        return switch (raw) {
            case "int" -> "INT";
            case "double" -> "FLOAT";
            case "String" -> "STRING";
            case "char" -> "CHAR";
            case "boolean" -> "BOOL";
            case "void" -> "VOID";
            default -> raw;
        };
    }
}
