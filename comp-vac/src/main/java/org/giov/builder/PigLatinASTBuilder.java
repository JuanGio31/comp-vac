package org.giov.builder;

import org.antlr.v4.runtime.ParserRuleContext;
import org.giov.ast.Nodo;
import org.giov.ast.NodoExpr;
import org.giov.ast.NodoSentencia;
import org.giov.piglatin.PigLatinParser;
import org.giov.piglatin.PigLatinParserBaseVisitor;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;

public class PigLatinASTBuilder extends PigLatinParserBaseVisitor<Nodo> {
    private Posicion pos(ParserRuleContext ctx) {
        return new Posicion(ctx.getStart().getLine(), ctx.getStart().getCharPositionInLine());
    }

    @Override
    public Nodo visitProgram(PigLatinParser.ProgramContext ctx) {
        List<Nodo.Importacion> importaciones = ctx.importar().stream()
                .map(imp -> (Nodo.Importacion) visit(imp))
                .toList();

        List<NodoSentencia.DeclaracionVar> varGlobales = ctx.seccionVariables().decl().stream()
                .map(d -> (NodoSentencia.DeclaracionVar) visit(d))
                .toList();

        List<NodoSentencia> main = construirListaBloques(ctx.seccionPrincipal().block());

        Posicion posMaior = new Posicion(
                ctx.seccionPrincipal().MAIOR().getSymbol().getLine(),
                ctx.seccionPrincipal().MAIOR().getSymbol().getCharPositionInLine()
        );
        Nodo.Funcion funcionMain = new Nodo.Funcion(posMaior, "main", "VOID", List.of(), main);

        return new Nodo.Programa(
                pos(ctx), "PIG", importaciones, List.of(), varGlobales, List.of(funcionMain)
        );
    }

    @Override
    public Nodo visitImportar(PigLatinParser.ImportarContext ctx) {
        return new Nodo.Importacion(pos(ctx), ctx.rutaImportacion().getText());
    }

    @Override
    public Nodo visitVarDecl(PigLatinParser.VarDeclContext ctx) {
        String nombre = ctx.ID().getText();
        String tipo;
        NodoExpr init = null;
        if (ctx.type() != null) {
            tipo = normalizarTipo(ctx.type().getText());
            if (ctx.inicializador() != null) {
                if (ctx.inicializador().expr() != null) {
                    init = (NodoExpr) visit(ctx.inicializador().expr());
                } else if (ctx.inicializador().arrInitializer() != null) {
                    init = (NodoExpr) visit(ctx.inicializador().arrInitializer());
                }
            }
        } else {
            init = (NodoExpr) visit(ctx.nuevoObjeto());
            tipo = ((NodoExpr.NuevoObjeto) init).nombreClase();
        }
        return new NodoSentencia.DeclaracionVar(pos(ctx), tipo, nombre, List.of(), init);
    }

    @Override
    public Nodo visitArrDecl(PigLatinParser.ArrDeclContext ctx) {
        String nombre = ctx.ID().getText();
        String tipo = normalizarTipo(ctx.type().getText());
        NodoExpr tam = (NodoExpr) visit(ctx.expr());
        NodoExpr init = ctx.arrInitializer() != null ? (NodoExpr) visit(ctx.arrInitializer()) : null;
        return new NodoSentencia.DeclaracionVar(pos(ctx), tipo, nombre, List.of(tam), init);
    }

    @Override
    public Nodo visitArrInitializer(PigLatinParser.ArrInitializerContext ctx) {
        List<NodoExpr> elementos = new ArrayList<>();
        for (var item : ctx.itemInitializer()) {
            elementos.add(item.expr() != null
                    ? (NodoExpr) visit(item.expr())
                    : (NodoExpr) visit(item.arrInitializer()));
        }
        return new NodoExpr.InitArreglo(pos(ctx), elementos);
    }

    @Override
    public Nodo visitAssign(PigLatinParser.AssignContext ctx) {
        return new NodoSentencia.Asignacion(
                pos(ctx), (NodoExpr) visit(ctx.accessVar()), "=", (NodoExpr) visit(ctx.expr()));
    }

    @Override
    public Nodo visitPostfixStmt(PigLatinParser.PostfixStmtContext ctx) {
        String op = ctx.INC() != null ? "++" : "--";
        NodoExpr unaria = new NodoExpr.ExprUnaria(pos(ctx), op, (NodoExpr) visit(ctx.accessVar()), true);
        return new NodoSentencia.SentenciaExpr(pos(ctx), unaria);
    }

    @Override
    public Nodo visitCallStmt(PigLatinParser.CallStmtContext ctx) {
        return new NodoSentencia.SentenciaExpr(pos(ctx), (NodoExpr) visit(ctx.accessVar()));
    }

    @Override
    public Nodo visitAccessVar(PigLatinParser.AccessVarContext ctx) {
        Posicion p = pos(ctx);
        NodoExpr.Acceso actual = new NodoExpr.Acceso(p, null, ctx.ID().getText(), null, null);
        for (var suf : ctx.sufijoAcceso()) {
            if (suf.LBRACKET() != null) {
                actual = new NodoExpr.Acceso(p, actual, null, List.of((NodoExpr) visit(suf.expr())), null);
            } else if (suf.LPAREN() != null) {
                List<NodoExpr> args = suf.argsList() != null
                        ? suf.argsList().expr().stream().map(e -> (NodoExpr) visit(e)).toList()
                        : List.of();
                actual = new NodoExpr.Acceso(p, actual, null, null, args);
            } else if (suf.DOT() != null) {
                actual = new NodoExpr.Acceso(p, actual, suf.ID().getText(), null, null);
            }
        }
        return actual;
    }

    @Override
    public Nodo visitSiStmt(PigLatinParser.SiStmtContext ctx) {
        List<NodoSentencia> ramaFalsa = ctx.aliter() != null ? construirListaBloques(ctx.aliter().block()) : null;

        var elifs = ctx.aliterWithAgs();
        for (int i = elifs.size() - 1; i >= 0; i--) {
            var elif = elifs.get(i);
            NodoSentencia.Si siAnidado = new NodoSentencia.Si(
                    pos(elif), (NodoExpr) visit(elif.expr()), construirListaBloques(elif.block()), ramaFalsa);
            ramaFalsa = List.of(siAnidado);
        }
        var si = ctx.siSimple();
        return new NodoSentencia.Si(
                pos(ctx), (NodoExpr) visit(si.expr()), construirListaBloques(si.block()), ramaFalsa);

    }

    @Override
    public Nodo visitDum(PigLatinParser.DumContext ctx) {
        return new NodoSentencia.Mientras(
                pos(ctx), (NodoExpr) visit(ctx.expr()), construirListaBloques(ctx.block()), false);
    }

    @Override
    public Nodo visitFacere(PigLatinParser.FacereContext ctx) {
        return new NodoSentencia.Mientras(
                pos(ctx), (NodoExpr) visit(ctx.expr()), construirListaBloques(ctx.block()), true);
    }

    @Override
    public Nodo visitPer(PigLatinParser.PerContext ctx) {
        NodoSentencia init = (NodoSentencia) visitInitPer(ctx.initPer());
        NodoExpr cond = (NodoExpr) visit(ctx.expr());
        NodoSentencia upd = (NodoSentencia) visitActPer(ctx.actPer());
        return new NodoSentencia.Para(pos(ctx), init, cond, upd, construirListaBloques(ctx.block()));
    }

    @Override
    public Nodo visitInitPer(PigLatinParser.InitPerContext ctx) {
        return ctx.varDecl() != null ? (NodoSentencia) visit(ctx.varDecl()) : (NodoSentencia) visit(ctx.assign());
    }

    @Override
    public Nodo visitActPer(PigLatinParser.ActPerContext ctx) {
        return ctx.postfixStmt() != null ? (NodoSentencia) visit(ctx.postfixStmt()) : (NodoSentencia) visit(ctx.assign());
    }

    @Override
    public Nodo visitBlock(PigLatinParser.BlockContext ctx) {
        if (ctx.PERGE() != null) return new NodoSentencia.RomperContinuar(pos(ctx), false);
        if (ctx.INTERRUMPE() != null) return new NodoSentencia.RomperContinuar(pos(ctx), true);
        if (ctx.decl() != null) return visit(ctx.decl());
        return super.visitBlock(ctx);
    }

    @Override
    public Nodo visitInput(PigLatinParser.InputContext ctx) {
        NodoExpr.Leer leer = new NodoExpr.Leer(pos(ctx));
        if (ctx.accessVar() != null) {
            return new NodoSentencia.Asignacion(pos(ctx), (NodoExpr) visit(ctx.accessVar()), "=", leer);
        }
        return new NodoSentencia.SentenciaExpr(pos(ctx), leer);
    }

    @Override
    public Nodo visitOutput(PigLatinParser.OutputContext ctx) {
        List<NodoExpr> exprs = ctx.expr().stream().map(e -> (NodoExpr) visit(e)).toList();
        return new NodoSentencia.Imprimir(pos(ctx), exprs, true);
    }

    @Override
    public Nodo visitParens(PigLatinParser.ParensContext ctx) {
        return visit(ctx.expr());
    }

    @Override
    public Nodo visitNewObject(PigLatinParser.NewObjectContext ctx) {
        return visit(ctx.nuevoObjeto());
    }

    @Override
    public Nodo visitNuevoObjeto(PigLatinParser.NuevoObjetoContext ctx) {
        List<NodoExpr> args = ctx.argsList() != null
                ? ctx.argsList().expr().stream().map(e -> (NodoExpr) visit(e)).toList() :
                List.of();
        return new NodoExpr.NuevoObjeto(pos(ctx), ctx.ID().getText(), args);
    }

    @Override
    public Nodo visitPostIncDec(PigLatinParser.PostIncDecContext ctx) {
        return new NodoExpr.ExprUnaria(
                pos(ctx), ctx.INC() != null ? "++" : "--", (NodoExpr) visit(ctx.expr()), true);
    }

    @Override
    public Nodo visitUnaryMinus(PigLatinParser.UnaryMinusContext ctx) {
        return new NodoExpr.ExprUnaria(pos(ctx), "--", (NodoExpr) visit(ctx.expr()), false);
    }

    @Override
    public Nodo visitLogicalNot(PigLatinParser.LogicalNotContext ctx) {
        return new NodoExpr.ExprUnaria(pos(ctx), "!", (NodoExpr) visit(ctx.expr()), true);
    }

    @Override
    public Nodo visitMult(PigLatinParser.MultContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expr(0)),
                ctx.op.getText(), (NodoExpr) visit(ctx.expr(1)));
    }

    @Override
    public Nodo visitAdd(PigLatinParser.AddContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expr(0)),
                ctx.op.getText(), (NodoExpr) visit(ctx.expr(1)));
    }

    @Override
    public Nodo visitRelational(PigLatinParser.RelationalContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expr(0)),
                ctx.op.getText(), (NodoExpr) visit(ctx.expr(1)));
    }

    @Override
    public Nodo visitEquality(PigLatinParser.EqualityContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expr(0)),
                ctx.op.getText(), (NodoExpr) visit(ctx.expr(1)));
    }

    @Override
    public Nodo visitLogicalAnd(PigLatinParser.LogicalAndContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expr(0)),
                "&&", (NodoExpr) visit(ctx.expr(1)));
    }

    @Override
    public Nodo visitLogicalOr(PigLatinParser.LogicalOrContext ctx) {
        return new NodoExpr.ExprBinaria(pos(ctx), (NodoExpr) visit(ctx.expr(0)),
                "||", (NodoExpr) visit(ctx.expr(1)));
    }

    @Override
    public Nodo visitIntLiteral(PigLatinParser.IntLiteralContext ctx) {
        return new NodoExpr.Literal(pos(ctx), Integer.parseInt(ctx.INT().getText()), "INT");
    }

    @Override
    public Nodo visitDoubleLiteral(PigLatinParser.DoubleLiteralContext ctx) {
        return new NodoExpr.Literal(pos(ctx), Integer.parseInt(ctx.DOUBLE().getText()), "FLOAT");
    }

    @Override
    public Nodo visitTextumLiteral(PigLatinParser.TextumLiteralContext ctx) {
        String raw = ctx.STRING().getText();
        return new NodoExpr.Literal(pos(ctx), raw.substring(1, raw.length() - 1), "STRING");
    }

    @Override
    public Nodo visitLitteraLiteral(PigLatinParser.LitteraLiteralContext ctx) {
        String raw = ctx.CHAR().getText();
        return new NodoExpr.Literal(pos(ctx), raw.charAt(1), "CHAR");
    }

    @Override
    public Nodo visitVerum(PigLatinParser.VerumContext ctx) {
        return new NodoExpr.Literal(pos(ctx), true, "BOOL");
    }

    @Override
    public Nodo visitFalsus(PigLatinParser.FalsusContext ctx) {
        return new NodoExpr.Literal(pos(ctx), false, "BOOL");
    }

    private List<NodoSentencia> construirListaBloques(List<PigLatinParser.BlockContext> bloques) {
        List<NodoSentencia> lista = new ArrayList<>();
        for (var b : bloques) {
            NodoSentencia s = (NodoSentencia) visit(b);
            if (s != null) lista.add(s);
        }
        return lista;
    }

    private String normalizarTipo(String raw) {
        return switch (raw) {
            case "numerus" -> "INT";
            case "decimalis" -> "FLOAT";
            case "textum" -> "STRING";
            case "littera" -> "CHAR";
            case "bool" -> "BOOL";
            default -> raw;
        };
    }
}
