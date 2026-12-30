package org.giov.frontend.parser.piglatin;

import org.antlr.v4.runtime.ParserRuleContext;
import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoProyecto;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.ast.nodos.declaraciones.*;
import org.giov.frontend.ast.nodos.control.*;
import org.giov.frontend.ast.nodos.sentencias.*;
import org.giov.frontend.ast.nodos.expresiones.*;
import org.giov.frontend.parser.piglatin.PigLatinParser;
import org.giov.frontend.parser.piglatin.PigLatinParserBaseVisitor;
import org.giov.util.Lenguaje;
import org.giov.util.Normalizar;
import org.giov.util.Posicion;

import java.util.ArrayList;
import java.util.List;

import static org.giov.frontend.parser.AstBuilderUtils.*;

public class PigLatinASTBuilder extends PigLatinParserBaseVisitor<NodoAST> {
    private final NodoProyecto raizUnica;
    private final String archivo;
    private List<String> rutasImportadas = List.of();

    public PigLatinASTBuilder(NodoProyecto raizUnica) {
        this(raizUnica, null);
    }

    public PigLatinASTBuilder(NodoProyecto raizUnica, String archivo) {
        this.raizUnica = raizUnica;
        this.archivo = archivo;
    }

    private Posicion posDe(ParserRuleContext ctx) {
        return pos(ctx, archivo, Lenguaje.PIGLATIN);
    }

    public List<String> construir(PigLatinParser.ProgramContext ctx) {
        visit(ctx);
        return rutasImportadas;
    }

    @Override
    public NodoAST visitProgram(PigLatinParser.ProgramContext ctx) {
        rutasImportadas = ctx.importar().stream()
                .map(imp -> imp.rutaImportacion().getText())
                .toList();

        List<NodoDeclaracionVar> varGlobales = ctx.seccionVariables() != null
                ? ctx.seccionVariables().decl().stream()
                .map(d -> (NodoDeclaracionVar) visit(d))
                .toList()
                : List.of();

        List<NodoSentencia> main = construirListaBloques(ctx.seccionPrincipal().block());

        Posicion posMaior = new Posicion(
                ctx.seccionPrincipal().MAIOR().getSymbol().getLine(),
                ctx.seccionPrincipal().MAIOR().getSymbol().getCharPositionInLine(),
                archivo, Lenguaje.PIGLATIN
        );
        NodoFuncion funcionMain = new NodoFuncion(posMaior, "main", "VOID", List.of(), main);
        raizUnica.getVariablesGlobales().addAll(varGlobales);
        raizUnica.setFuncionMain(funcionMain);
        return raizUnica;
    }

    @Override
    public NodoAST visitVarDecl(PigLatinParser.VarDeclContext ctx) {
        String nombre = ctx.ID().getText();
        String tipo;
        NodoExpresion init = null;
        if (ctx.nuevoObjeto() != null) {
            init = (NodoExpresion) visit(ctx.nuevoObjeto());
            tipo = ctx.type() != null
                    ? Normalizar.tipo(ctx.type().getText())
                    : ((NodoNuevoObjeto) init).getNombreClase();
        } else if (ctx.NULL() != null) {
            tipo = Normalizar.tipo(ctx.type().getText());
            init = new NodoLiteral(posDe(ctx), null, "NULL");
        } else {
            tipo = Normalizar.tipo(ctx.type().getText());
            if (ctx.inicializador() != null) {
                if (ctx.inicializador().expr() != null) {
                    init = (NodoExpresion) visit(ctx.inicializador().expr());
                } else if (ctx.inicializador().arrInitializer() != null) {
                    init = (NodoExpresion) visit(ctx.inicializador().arrInitializer());
                }
            }
        }
        return new NodoDeclaracionVar(posDe(ctx), tipo, nombre, List.of(), init);
    }

    @Override
    public NodoAST visitArrDecl(PigLatinParser.ArrDeclContext ctx) {
        String nombre = ctx.ID().getText();
        String tipo = Normalizar.tipo(ctx.type().getText());
        NodoExpresion tam = (NodoExpresion) visit(ctx.expr());
        NodoExpresion init = ctx.arrInitializer() != null ? (NodoExpresion) visit(ctx.arrInitializer()) : null;
        return new NodoDeclaracionVar(posDe(ctx), tipo, nombre, List.of(tam), init);
    }

    @Override
    public NodoAST visitArrInitializer(PigLatinParser.ArrInitializerContext ctx) {
        List<NodoExpresion> elementos = new ArrayList<>();
        for (var item : ctx.itemInitializer()) {
            elementos.add(item.expr() != null
                    ? (NodoExpresion) visit(item.expr())
                    : (NodoExpresion) visit(item.arrInitializer()));
        }
        return new NodoInitArreglo(posDe(ctx), elementos);
    }

    @Override
    public NodoAST visitAssign(PigLatinParser.AssignContext ctx) {
        return new NodoAsignacion(
                posDe(ctx), (NodoExpresion) visit(ctx.accessVar()), "=", (NodoExpresion) visit(ctx.expr()));
    }

    @Override
    public NodoAST visitPostfixStmt(PigLatinParser.PostfixStmtContext ctx) {
        String op = ctx.INC() != null ? "++" : "--";
        return new NodoSentenciaExpr(posDe(ctx), unaria(posDe(ctx), op, ctx.accessVar(), true, this));
    }

    @Override
    public NodoAST visitCallStmt(PigLatinParser.CallStmtContext ctx) {
        return new NodoSentenciaExpr(posDe(ctx), (NodoExpresion) visit(ctx.accessVar()));
    }

    @Override
    public NodoAST visitAccessVar(PigLatinParser.AccessVarContext ctx) {
        Posicion p = posDe(ctx);
        NodoAcceso actual = miembro(p, null, ctx.ID().getText());
        for (var suf : ctx.sufijoAcceso()) {
            if (suf.LBRACKET() != null) {
                actual = indice(p, actual, expresion(suf.expr(), this));
            } else if (suf.LPAREN() != null) {
                List<NodoExpresion> args = suf.argsList() != null
                        ? expresiones(suf.argsList().expr(), this)
                        : List.of();
                actual = llamada(p, actual, args);
            } else if (suf.DOT() != null) {
                actual = miembro(p, actual, suf.ID().getText());
            }
        }
        return actual;
    }

    @Override
    public NodoAST visitSiStmt(PigLatinParser.SiStmtContext ctx) {
        List<NodoSentencia> ramaFalsa = ctx.aliter() != null ? construirListaBloques(ctx.aliter().block()) : null;

        var elifs = ctx.aliterWithAgs();
        for (int i = elifs.size() - 1; i >= 0; i--) {
            var elif = elifs.get(i);
            NodoSi siAnidado = new NodoSi(
                    posDe(elif), (NodoExpresion) visit(elif.expr()), construirListaBloques(elif.block()), ramaFalsa);
            ramaFalsa = List.of(siAnidado);
        }
        var si = ctx.siSimple();
        return new NodoSi(
                posDe(ctx), (NodoExpresion) visit(si.expr()), construirListaBloques(si.block()), ramaFalsa);

    }

    @Override
    public NodoAST visitDum(PigLatinParser.DumContext ctx) {
        return new NodoMientras(
                posDe(ctx), (NodoExpresion) visit(ctx.expr()), construirListaBloques(ctx.block()), false);
    }

    @Override
    public NodoAST visitFacere(PigLatinParser.FacereContext ctx) {
        return new NodoMientras(
                posDe(ctx), (NodoExpresion) visit(ctx.expr()), construirListaBloques(ctx.block()), true);
    }

    @Override
    public NodoAST visitPer(PigLatinParser.PerContext ctx) {
        NodoSentencia init = (NodoSentencia) visitInitPer(ctx.initPer());
        NodoExpresion cond = (NodoExpresion) visit(ctx.expr());
        NodoSentencia upd = (NodoSentencia) visitActPer(ctx.actPer());
        return new NodoPara(posDe(ctx), init, cond, upd, construirListaBloques(ctx.block()));
    }

    @Override
    public NodoAST visitInitPer(PigLatinParser.InitPerContext ctx) {
        return ctx.varDecl() != null ? (NodoSentencia) visit(ctx.varDecl()) : (NodoSentencia) visit(ctx.assign());
    }

    @Override
    public NodoAST visitActPer(PigLatinParser.ActPerContext ctx) {
        return ctx.postfixStmt() != null ? (NodoSentencia) visit(ctx.postfixStmt()) : (NodoSentencia) visit(ctx.assign());
    }

    @Override
    public NodoAST visitBlock(PigLatinParser.BlockContext ctx) {
        if (ctx.PERGE() != null) return new NodoRomperContinuar(posDe(ctx), false);
        if (ctx.INTERRUMPE() != null) return new NodoRomperContinuar(posDe(ctx), true);
        if (ctx.decl() != null) return visit(ctx.decl());
        if (ctx.assign() != null) return visit(ctx.assign());
        if (ctx.postfixStmt() != null) return visit(ctx.postfixStmt());
        if (ctx.callStmt() != null) return visit(ctx.callStmt());
        if (ctx.siStmt() != null) return visit(ctx.siStmt());
        if (ctx.loops() != null) return visit(ctx.loops());
        if (ctx.input() != null) return visit(ctx.input());
        if (ctx.output() != null) return visit(ctx.output());
        return null;
    }

    @Override
    public NodoAST visitInput(PigLatinParser.InputContext ctx) {
        NodoLeer leer = new NodoLeer(posDe(ctx));
        if (ctx.accessVar() != null) {
            return new NodoAsignacion(posDe(ctx), (NodoExpresion) visit(ctx.accessVar()), "=", leer);
        }
        return new NodoSentenciaExpr(posDe(ctx), leer);
    }

    @Override
    public NodoAST visitOutput(PigLatinParser.OutputContext ctx) {
        return new NodoImprimir(posDe(ctx), expresiones(ctx.expr(), this), true);
    }

    @Override
    public NodoAST visitParens(PigLatinParser.ParensContext ctx) {
        return visit(ctx.expr());
    }

    @Override
    public NodoAST visitNullLiteral(PigLatinParser.NullLiteralContext ctx) {
        return new NodoLiteral(posDe(ctx), null, "NULL");
    }

    @Override
    public NodoAST visitNewObject(PigLatinParser.NewObjectContext ctx) {
        return visit(ctx.nuevoObjeto());
    }

    @Override
    public NodoAST visitNuevoObjeto(PigLatinParser.NuevoObjetoContext ctx) {
        List<NodoExpresion> args = ctx.argsList() != null
                ? expresiones(ctx.argsList().expr(), this)
                : List.of();
        return new NodoNuevoObjeto(posDe(ctx), ctx.ID().getText(), args);
    }

    @Override
    public NodoAST visitPostIncDec(PigLatinParser.PostIncDecContext ctx) {
        return unaria(posDe(ctx), ctx.INC() != null ? "++" : "--", ctx.expr(), true, this);
    }

    @Override
    public NodoAST visitUnaryMinus(PigLatinParser.UnaryMinusContext ctx) {
        return unaria(posDe(ctx), "-", ctx.expr(), false, this);
    }

    @Override
    public NodoAST visitLogicalNot(PigLatinParser.LogicalNotContext ctx) {
        return unaria(posDe(ctx), "!", ctx.expr(), false, this);
    }

    @Override
    public NodoAST visitMult(PigLatinParser.MultContext ctx) {
        return binaria(posDe(ctx), ctx.expr(0), ctx.op.getText(), ctx.expr(1), this);
    }

    @Override
    public NodoAST visitAdd(PigLatinParser.AddContext ctx) {
        return binaria(posDe(ctx), ctx.expr(0), ctx.op.getText(), ctx.expr(1), this);
    }

    @Override
    public NodoAST visitRelational(PigLatinParser.RelationalContext ctx) {
        return binaria(posDe(ctx), ctx.expr(0), ctx.op.getText(), ctx.expr(1), this);
    }

    @Override
    public NodoAST visitEquality(PigLatinParser.EqualityContext ctx) {
        return binaria(posDe(ctx), ctx.expr(0), ctx.op.getText(), ctx.expr(1), this);
    }

    @Override
    public NodoAST visitLogicalAnd(PigLatinParser.LogicalAndContext ctx) {
        return binaria(posDe(ctx), ctx.expr(0), "&&", ctx.expr(1), this);
    }

    @Override
    public NodoAST visitLogicalOr(PigLatinParser.LogicalOrContext ctx) {
        return binaria(posDe(ctx), ctx.expr(0), "||", ctx.expr(1), this);
    }

    @Override
    public NodoAST visitIntLiteral(PigLatinParser.IntLiteralContext ctx) {
        return new NodoLiteral(posDe(ctx), Integer.parseInt(ctx.INT().getText()), "INT");
    }

    @Override
    public NodoAST visitDoubleLiteral(PigLatinParser.DoubleLiteralContext ctx) {
        return new NodoLiteral(posDe(ctx), Double.parseDouble(ctx.DOUBLE().getText()), "FLOAT");
    }

    @Override
    public NodoAST visitTextumLiteral(PigLatinParser.TextumLiteralContext ctx) {
        String raw = ctx.STRING().getText();
        return new NodoLiteral(posDe(ctx), raw.substring(1, raw.length() - 1), "STRING");
    }

    @Override
    public NodoAST visitLitteraLiteral(PigLatinParser.LitteraLiteralContext ctx) {
        String raw = ctx.CHAR().getText();
        return new NodoLiteral(posDe(ctx), raw.charAt(1), "CHAR");
    }

    @Override
    public NodoAST visitVerum(PigLatinParser.VerumContext ctx) {
        return new NodoLiteral(posDe(ctx), true, "BOOL");
    }

    @Override
    public NodoAST visitFalsus(PigLatinParser.FalsusContext ctx) {
        return new NodoLiteral(posDe(ctx), false, "BOOL");
    }

    private List<NodoSentencia> construirListaBloques(List<PigLatinParser.BlockContext> bloques) {
        return sentencias(bloques, this);
    }
}
