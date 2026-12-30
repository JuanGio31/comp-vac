package org.giov.frontend.parser.zetariano;

import org.antlr.v4.runtime.ParserRuleContext;
import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.NodoProyecto;
import org.giov.frontend.ast.NodoSentencia;
import org.giov.frontend.ast.nodos.control.*;
import org.giov.frontend.ast.nodos.declaraciones.NodoDeclaracionVar;
import org.giov.frontend.ast.nodos.declaraciones.NodoEstructuraOClase;
import org.giov.frontend.ast.nodos.declaraciones.NodoFuncion;
import org.giov.frontend.ast.nodos.declaraciones.NodoParametro;
import org.giov.frontend.ast.nodos.expresiones.*;
import org.giov.frontend.ast.nodos.sentencias.*;
import org.giov.frontend.symbols.modelo.ModificadorAcceso;
import org.giov.util.Lenguaje;
import org.giov.util.Normalizar;
import org.giov.util.Posicion;
import org.giov.frontend.parser.zetariano.ZetarianoParser;
import org.giov.frontend.parser.zetariano.ZetarianoParserBaseVisitor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.giov.frontend.parser.AstBuilderUtils.*;

public class ZetarianoASTBuilder extends ZetarianoParserBaseVisitor<NodoAST> {
    private final NodoProyecto raizUnica;
    private final String archivo;

    public ZetarianoASTBuilder(NodoProyecto raizUnica) {
        this(raizUnica, null);
    }

    public ZetarianoASTBuilder(NodoProyecto raizUnica, String archivo) {
        this.raizUnica = raizUnica;
        this.archivo = archivo;
    }

    private Posicion posDe(ParserRuleContext ctx) {
        return pos(ctx, archivo, Lenguaje.ZETARIANO);
    }

    @Override
    public NodoAST visitPrograma(ZetarianoParser.ProgramaContext ctx) {
        NodoEstructuraOClase clase = (NodoEstructuraOClase) visit(ctx.definicionClase());
        raizUnica.getTipos().add(clase);
        return raizUnica;
    }

    @Override
    public NodoAST visitDefinicionClase(ZetarianoParser.DefinicionClaseContext ctx) {
        String nombreClase = ctx.ID(0).getText();
        String nombreSuperClase = ctx.ID().size() > 1 ? ctx.ID(1).getText() : null;
        List<NodoDeclaracionVar> atributos = new ArrayList<>();
        List<NodoFuncion> constructores = new ArrayList<>();
        List<NodoFuncion> metodos = new ArrayList<>();

        for (var miembro : ctx.miembroClase()) {
            if (miembro.declaracionAtributo() != null) {
                ZetarianoParser.DeclaracionAtributoContext atributoCtx = miembro.declaracionAtributo();
                NodoDeclaracionVar atributo = (NodoDeclaracionVar) visit(atributoCtx.declaracionVariable());
                ModificadorAcceso modificador = ModificadorAcceso.desdeTexto(
                        atributoCtx.modificadorAcceso() == null
                                ? null : atributoCtx.modificadorAcceso().getText());
                atributos.add(atributo.conModificadorAcceso(modificador));
            } else if (miembro.declaracionConstructor() != null) {
                constructores.add((NodoFuncion) visit(miembro.declaracionConstructor()));
            } else if (miembro.declaracionMetodo() != null) {
                metodos.add((NodoFuncion) visit(miembro.declaracionMetodo()));
            }
        }
        return new NodoEstructuraOClase(
                posDe(ctx), nombreClase, true, nombreSuperClase, atributos, constructores, metodos);
    }

    @Override
    public NodoAST visitDeclaracionConstructor(ZetarianoParser.DeclaracionConstructorContext ctx) {
        return new NodoFuncion(
                posDe(ctx), ctx.ID().getText(), ctx.ID().getText(),
                construirParams(ctx.listaParametros()), construirBloque(ctx.bloque()),
                modificadorAcceso(ctx.modificadorAcceso())
        );
    }

    @Override
    public NodoAST visitDeclaracionMetodo(ZetarianoParser.DeclaracionMetodoContext ctx) {
        String ret = Normalizar.tipo(ctx.tipoRetorno().getText());
        return new NodoFuncion(
                posDe(ctx), ctx.ID().getText(), ret,
                construirParams(ctx.listaParametros()), construirBloque(ctx.bloque()),
                modificadorAcceso(ctx.modificadorAcceso()), ctx.anotacionOverride() != null
        );
    }

    private ModificadorAcceso modificadorAcceso(ZetarianoParser.ModificadorAccesoContext ctx) {
        return ModificadorAcceso.desdeTexto(ctx == null ? null : ctx.getText());
    }

    @Override
    public NodoAST visitDeclaracionVariable(ZetarianoParser.DeclaracionVariableContext ctx) {
        String tipoBase = Normalizar.tipo(ctx.tipo().tipoBase().getText());
        int dimsArreglo = ctx.tipo().COR_IZQ().size();
        List<NodoExpresion> dims = Collections.nCopies(dimsArreglo, null);

        var decl = ctx.declaradorVar(0);
        NodoExpresion init = decl.inicializador() != null ? (NodoExpresion) visit(decl.inicializador()) : null;
        return new NodoDeclaracionVar(posDe(ctx), tipoBase, decl.ID().getText(), dims, init);
    }

    @Override
    public NodoAST visitInicializadorArreglo(ZetarianoParser.InicializadorArregloContext ctx) {
        List<NodoExpresion> items = ctx.inicializador().stream().map(i -> (NodoExpresion) visit(i)).toList();
        return new NodoInitArreglo(posDe(ctx), items);
    }

    @Override
    public NodoAST visitAsignacion(ZetarianoParser.AsignacionContext ctx) {
        return new NodoAsignacion(
                posDe(ctx),
                (NodoExpresion) visit(ctx.destinoAsignacion()),
                ctx.operadorAsignacion().getText(),
                (NodoExpresion) visit(ctx.expresion())
        );
    }

    @Override
    public NodoAST visitDestinoAsignacion(ZetarianoParser.DestinoAsignacionContext ctx) {
        Posicion p = posDe(ctx);
        boolean esThis = ctx.THIS() != null;
        NodoExpresion actual = esThis
                ? new NodoThis(p)
                : miembro(p, null, ctx.ID(0).getText());
        int idIdx = esThis ? 0 : 1, exprIdx = 0;
        for (int i = 1; i < ctx.getChildCount(); i++) {
            String tok = ctx.getChild(i).getText();
            if (tok.equals("[")) {
                actual = indice(p, actual, expresion(ctx.expresion(exprIdx++), this));
                i += 2;
            } else if (tok.equals(".")) {
                actual = miembro(p, actual, ctx.ID(idIdx++).getText());
                i += 1;
            }
        }
        return actual;
    }

    @Override
    public NodoAST visitAccesoObjeto(ZetarianoParser.AccesoObjetoContext ctx) {
        Posicion p = posDe(ctx);
        NodoExpresion actual = ctx.THIS() != null
                ? new NodoThis(p)
                : miembro(p, null, ctx.ID().getText());
        for (var suf : ctx.sufijoAcceso()) {
            if (suf.COR_IZQ() != null) {
                actual = indice(p, actual, expresion(suf.expresion(), this));
            } else if (suf.PAR_IZQ() != null) {
                List<NodoExpresion> args = suf.listaArgumentos() != null
                        ? expresiones(suf.listaArgumentos().expresion(), this)
                        : List.of();
                actual = llamada(p, actual, args);
            } else if (suf.PUNTO() != null) {
                actual = miembro(p, actual, suf.ID().getText());
            }
        }
        return actual;
    }

    @Override
    public NodoAST visitSentenciaIf(ZetarianoParser.SentenciaIfContext ctx) {
        List<NodoSentencia> ramaV = construirCuerpo(ctx.cuerpoControl(0));
        List<NodoSentencia> ramaF = ctx.ELSE() != null ? construirCuerpo(ctx.cuerpoControl(1)) : null;
        return new NodoSi(posDe(ctx), (NodoExpresion) visit(ctx.expresion()), ramaV, ramaF);
    }

    @Override
    public NodoAST visitSentenciaSwitch(ZetarianoParser.SentenciaSwitchContext ctx) {
        List<NodoRamaCaso> casos = ctx.casoSwitch().stream()
                .map(c -> new NodoRamaCaso(
                        posDe(c),
                        expresion(c.expresion(), this),
                        sentencias(c.sentencia(), this)
                )).toList();
        List<NodoSentencia> def = ctx.casoDefault() != null
                ? sentencias(ctx.casoDefault().sentencia(), this)
                : null;
        return new NodoSeleccion(posDe(ctx), (NodoExpresion) visit(ctx.expresion()), casos, def);
    }

    @Override
    public NodoAST visitSentenciaFor(ZetarianoParser.SentenciaForContext ctx) {
        NodoSentencia init = null;
        if (ctx.initFor() != null) {
            init = ctx.initFor().declaracionVariable() != null
                    ? (NodoSentencia) visit(ctx.initFor().declaracionVariable())
                    : (NodoSentencia) visit(ctx.initFor().listaExpresionesFor().itemFor(0));
        }
        NodoExpresion cond = ctx.expresion() != null ? (NodoExpresion) visit(ctx.expresion()) : null;
        NodoSentencia upd = ctx.actFor() != null
                ? (NodoSentencia) visit(ctx.actFor().listaExpresionesFor().itemFor(0))
                : null;
        return new NodoPara(posDe(ctx), init, cond, upd, construirCuerpo(ctx.cuerpoControl()));
    }

    @Override
    public NodoAST visitItemFor(ZetarianoParser.ItemForContext ctx) {
        return ctx.asignacion() != null
                ? visit(ctx.asignacion())
                : new NodoSentenciaExpr(posDe(ctx), (NodoExpresion) visit(ctx.expresionPostfija()));
    }

    @Override
    public NodoAST visitSentenciaWhile(ZetarianoParser.SentenciaWhileContext ctx) {
        return new NodoMientras(posDe(ctx), (NodoExpresion) visit(ctx.expresion()), construirCuerpo(ctx.cuerpoControl()), false);
    }

    @Override
    public NodoAST visitSentenciaDoWhile(ZetarianoParser.SentenciaDoWhileContext ctx) {
        return new NodoMientras(posDe(ctx), (NodoExpresion) visit(ctx.expresion()), construirBloque(ctx.bloque()), true);
    }

    @Override
    public NodoAST visitStmtIncDec(ZetarianoParser.StmtIncDecContext ctx) {
        return new NodoSentenciaExpr(posDe(ctx), (NodoExpresion) visit(ctx.expresionPostfija()));
    }

    @Override
    public NodoAST visitStmtLlamadaObjeto(ZetarianoParser.StmtLlamadaObjetoContext ctx) {
        return new NodoSentenciaExpr(posDe(ctx), (NodoExpresion) visit(ctx.accesoObjeto()));
    }

    @Override
    public NodoAST visitStmtReturn(ZetarianoParser.StmtReturnContext ctx) {
        return new NodoRetornar(posDe(ctx), ctx.expresion() != null ? (NodoExpresion) visit(ctx.expresion()) : null);
    }

    @Override
    public NodoAST visitStmtBreak(ZetarianoParser.StmtBreakContext ctx) {
        return new NodoRomperContinuar(posDe(ctx), true);
    }

    @Override
    public NodoAST visitStmtContinue(ZetarianoParser.StmtContinueContext ctx) {
        return new NodoRomperContinuar(posDe(ctx), false);
    }

    @Override
    public NodoAST visitImprimirStmt(ZetarianoParser.ImprimirStmtContext ctx) {
        List<NodoExpresion> lista = ctx.expresion() != null
                ? List.of((NodoExpresion) visit(ctx.expresion())) : List.of();
        return new NodoImprimir(posDe(ctx), lista, ctx.PRINTLN() != null);
    }

    @Override
    public NodoAST visitLeerStmt(ZetarianoParser.LeerStmtContext ctx) {
        return new NodoLeer(posDe(ctx));
    }

    @Override
    public NodoAST visitStmtBloque(ZetarianoParser.StmtBloqueContext ctx) {
        return new NodoBloque(posDe(ctx), construirBloque(ctx.bloque()));
    }

    @Override
    public NodoAST visitStmtDeclaracion(ZetarianoParser.StmtDeclaracionContext ctx) {
        return visit(ctx.declaracionVariable());
    }

    @Override
    public NodoAST visitStmtAsignacion(ZetarianoParser.StmtAsignacionContext ctx) {
        return visit(ctx.asignacion());
    }

    @Override
    public NodoAST visitStmtIf(ZetarianoParser.StmtIfContext ctx) {
        return visit(ctx.sentenciaIf());
    }

    @Override
    public NodoAST visitStmtSwitch(ZetarianoParser.StmtSwitchContext ctx) {
        return visit(ctx.sentenciaSwitch());
    }

    @Override
    public NodoAST visitStmtFor(ZetarianoParser.StmtForContext ctx) {
        return visit(ctx.sentenciaFor());
    }

    @Override
    public NodoAST visitStmtWhile(ZetarianoParser.StmtWhileContext ctx) {
        return visit(ctx.sentenciaWhile());
    }

    @Override
    public NodoAST visitStmtDoWhile(ZetarianoParser.StmtDoWhileContext ctx) {
        return visit(ctx.sentenciaDoWhile());
    }

    @Override
    public NodoAST visitStmtImprimir(ZetarianoParser.StmtImprimirContext ctx) {
        return visit(ctx.imprimirStmt());
    }

    @Override
    public NodoAST visitStmtLeer(ZetarianoParser.StmtLeerContext ctx) {
        return new NodoSentenciaExpr(posDe(ctx), (NodoExpresion) visit(ctx.leerStmt()));
    }

    @Override
    public NodoAST visitStmtVacia(ZetarianoParser.StmtVaciaContext ctx) {
        return null;
    }

    @Override
    public NodoAST visitExpresionPostfija(ZetarianoParser.ExpresionPostfijaContext ctx) {
        return unaria(posDe(ctx), ctx.INC() != null ? "++" : "--", ctx.destinoAsignacion(), true, this);
    }

    @Override
    public NodoAST visitExprParentesis(ZetarianoParser.ExprParentesisContext ctx) {
        return visit(ctx.expresion());
    }

    @Override
    public NodoAST visitExprNuevoObjeto(ZetarianoParser.ExprNuevoObjetoContext ctx) {
        List<NodoExpresion> args = ctx.listaArgumentos() != null
                ? expresiones(ctx.listaArgumentos().expresion(), this)
                : List.of();
        return new NodoNuevoObjeto(posDe(ctx), ctx.ID().getText(), args);
    }

    @Override
    public NodoAST visitExprNuevoArreglo(ZetarianoParser.ExprNuevoArregloContext ctx) {
        return new NodoNuevoArreglo(posDe(ctx), Normalizar.tipo(ctx.tipoBase().getText()),
                expresiones(ctx.expresion(), this));
    }

    @Override
    public NodoAST visitExprPostIncDec(ZetarianoParser.ExprPostIncDecContext ctx) {
        return unaria(posDe(ctx), ctx.getChild(1).getText(), ctx.expresion(), true, this);
    }

    @Override
    public NodoAST visitExprUnaria(ZetarianoParser.ExprUnariaContext ctx) {
        return unaria(posDe(ctx), ctx.getChild(0).getText(), ctx.expresion(), false, this);
    }

    @Override
    public NodoAST visitExprMultiplicativa(ZetarianoParser.ExprMultiplicativaContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), ctx.getChild(1).getText(), ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprAditiva(ZetarianoParser.ExprAditivaContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), ctx.getChild(1).getText(), ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprRelacional(ZetarianoParser.ExprRelacionalContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), ctx.getChild(1).getText(), ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprIgualdad(ZetarianoParser.ExprIgualdadContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), ctx.getChild(1).getText(), ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprAnd(ZetarianoParser.ExprAndContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), "&&", ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprOr(ZetarianoParser.ExprOrContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), "||", ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprTernaria(ZetarianoParser.ExprTernariaContext ctx) {
        return new NodoExprTernaria(posDe(ctx), (NodoExpresion) visit(ctx.expresion(0)),
                (NodoExpresion) visit(ctx.expresion(1)), (NodoExpresion) visit(ctx.expresion(2)));
    }

    @Override
    public NodoAST visitLiteral(ZetarianoParser.LiteralContext ctx) {
        if (ctx.INT_LIT() != null) return new NodoLiteral(posDe(ctx), Integer.parseInt(ctx.getText()), "INT");
        if (ctx.DOUBLE_LIT() != null) return new NodoLiteral(posDe(ctx), Double.parseDouble(ctx.getText()), "FLOAT");
        if (ctx.STRING_LIT() != null)
            return new NodoLiteral(posDe(ctx), ctx.getText().substring(1, ctx.getText().length() - 1), "STRING");
        if (ctx.CHAR_LIT() != null) return new NodoLiteral(posDe(ctx), ctx.getText().charAt(1), "CHAR");
        if (ctx.TRUE() != null) return new NodoLiteral(posDe(ctx), true, "BOOL");
        if (ctx.FALSE() != null) return new NodoLiteral(posDe(ctx), false, "BOOL");
        return new NodoLiteral(posDe(ctx), null, "NULL");
    }

    private List<NodoParametro> construirParams(ZetarianoParser.ListaParametrosContext ctx) {
        if (ctx == null) return List.of();
        return ctx.parametro().stream().map(p -> {
            int dimensionesArreglo = p.tipo().COR_IZQ().size();
            boolean esRef = dimensionesArreglo > 0 || !esPrimitivo(p.tipo().tipoBase().getText());
            return new NodoParametro(posDe(p), Normalizar.tipo(p.tipo().tipoBase().getText()),
                    p.ID().getText(), esRef, dimensionesArreglo);
        }).toList();
    }

    private List<NodoSentencia> construirBloque(ZetarianoParser.BloqueContext ctx) {
        return sentencias(ctx.sentencia(), this);
    }

    private List<NodoSentencia> construirCuerpo(ZetarianoParser.CuerpoControlContext ctx) {
        if (ctx.bloque() != null) return construirBloque(ctx.bloque());
        return List.of((NodoSentencia) visit(ctx.sentencia()));
    }

    private boolean esPrimitivo(String t) {
        return List.of("int", "double", "char", "boolean", "String").contains(t);
    }
}
