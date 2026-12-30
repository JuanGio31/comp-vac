package org.giov.frontend.parser.ylang;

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
import org.giov.frontend.ast.nodos.expresiones.NodoAcceso;
import org.giov.frontend.ast.nodos.expresiones.NodoInitArreglo;
import org.giov.frontend.ast.nodos.expresiones.NodoLiteral;
import org.giov.frontend.ast.nodos.sentencias.*;
import org.giov.util.Lenguaje;
import org.giov.util.Normalizar;
import org.giov.util.Posicion;
import org.giov.frontend.parser.ylang.LanguajeYParser;
import org.giov.frontend.parser.ylang.LanguajeYParserBaseVisitor;

import java.util.ArrayList;
import java.util.List;

import static org.giov.frontend.parser.AstBuilderUtils.*;

public class YASTBuilder extends LanguajeYParserBaseVisitor<NodoAST> {
    private final NodoProyecto raizUnica;
    private final String archivo;

    public YASTBuilder(NodoProyecto raizUnica) {
        this(raizUnica, null);
    }

    public YASTBuilder(NodoProyecto raizUnica, String archivo) {
        this.raizUnica = raizUnica;
        this.archivo = archivo;
    }

    private Posicion posDe(ParserRuleContext ctx) {
        return pos(ctx, archivo, Lenguaje.Y);
    }

    @Override
    public NodoAST visitPrograma(LanguajeYParser.ProgramaContext ctx) {
        List<NodoEstructuraOClase> structs = new ArrayList<>();
        if (ctx.seccionEstructuras() != null) {
            for (var est : ctx.seccionEstructuras().defEstructura()) {
                structs.add((NodoEstructuraOClase) visit(est));
            }
        }

        List<NodoFuncion> funciones = ctx.seccionFunciones() != null
                ? ctx.seccionFunciones().defFuncion().stream()
                .map(f -> (NodoFuncion) visit(f))
                .toList()
                : List.of();
        raizUnica.getTipos().addAll(structs);
        raizUnica.getFunciones().addAll(funciones);
        return raizUnica;
    }

    @Override
    public NodoAST visitDefEstructura(LanguajeYParser.DefEstructuraContext ctx) {
        List<NodoDeclaracionVar> atributos = new ArrayList<>();
        for (var miembro : ctx.miembroEstructura()) {
            String tipo = Normalizar.tipo(miembro.tipoBase().getText());
            String nombre = miembro.ID().getText();
            List<NodoExpresion> dimensiones = miembro.dimensionesExpr() != null
                    ? expresiones(miembro.dimensionesExpr().expresion(), this)
                    : List.of();
            atributos.add(new NodoDeclaracionVar(posDe(miembro), tipo, nombre,
                    dimensiones, null, true));
        }
        return new NodoEstructuraOClase(
                posDe(ctx), ctx.ID().getText(), false, atributos, List.of(), List.of());
    }

    @Override
    public NodoAST visitDefFuncion(LanguajeYParser.DefFuncionContext ctx) {
        String nombre = ctx.ID().getText();
        String tipoRetorno = ctx.tipoRetorno() != null ? Normalizar.tipo(ctx.tipoRetorno().getText()) : "VOID";

        List<NodoParametro> parametros = new ArrayList<>();
        if (ctx.listaParametros() != null) {
            for (var parametro : ctx.listaParametros().parametro()) {
                boolean esReferencia = parametro.LBRACKET() != null || parametro.LBRACE() != null;
                int dimensionesArreglo = parametro.LBRACKET() != null ? 1 : 0;
                String tipo = parametro.tipoBase() != null
                        ? Normalizar.tipo(parametro.tipoBase().getText()) : parametro.ID(0).getText();
                String nombreParametro = parametro.tipoBase() != null
                        ? parametro.ID(0).getText() : parametro.ID(1).getText();
                parametros.add(new NodoParametro(posDe(parametro), tipo, nombreParametro,
                        esReferencia, dimensionesArreglo));
            }
        }
        return new NodoFuncion(posDe(ctx), nombre, tipoRetorno, parametros, construirBloque(ctx.bloque()));
    }

    @Override
    public NodoAST visitDeclaracionVariable(LanguajeYParser.DeclaracionVariableContext ctx) {
        String tipo = Normalizar.tipo(ctx.tipoBase().getText());
        String nombre = ctx.ID().getText();
        List<NodoExpresion> dimensiones = ctx.dimensionesExpr() != null
                ? expresiones(ctx.dimensionesExpr().expresion(), this)
                : List.of();
        NodoExpresion inicializador = ctx.valorInicializacion() != null
                ? (NodoExpresion) visit(ctx.valorInicializacion())
                : null;
        return new NodoDeclaracionVar(posDe(ctx), tipo, nombre, dimensiones, inicializador);
    }

    @Override
    public NodoAST visitListaInicializacion(LanguajeYParser.ListaInicializacionContext ctx) {
        return new NodoInitArreglo(posDe(ctx), expresiones(ctx.valorInicializacion(), this));
    }

    @Override
    public NodoAST visitAsignacion(LanguajeYParser.AsignacionContext ctx) {
        NodoExpresion destino = (NodoExpresion) visit(ctx.accesoVariable());
        if (ctx.ASSIGN() != null) {
            return new NodoAsignacion(posDe(ctx), destino, "=", (NodoExpresion) visit(ctx.expresion()));
        }
        String operador = ctx.INC() != null ? "++" : "--";
        return new NodoSentenciaExpr(posDe(ctx), unaria(posDe(ctx), operador, destino, true));
    }

    @Override
    public NodoAST visitAccesoVariable(LanguajeYParser.AccesoVariableContext ctx) {
        Posicion posicion = posDe(ctx);
        NodoAcceso actual = miembro(posicion, null, ctx.ID(0).getText());
        int indiceId = 1;
        int indiceExpresion = 0;
        for (int i = 1; i < ctx.getChildCount(); i++) {
            String token = ctx.getChild(i).getText();
            if (token.equals("[")) {
                actual = indice(posicion, actual, expresion(ctx.expresion(indiceExpresion++), this));
                i += 2;
            } else if (token.equals(":") || token.equals(".")) {
                actual = miembro(posicion, actual, ctx.ID(indiceId++).getText());
                i++;
            }
        }
        return actual;
    }

    @Override
    public NodoAST visitSentenciaSi(LanguajeYParser.SentenciaSiContext ctx) {
        int totalCondiciones = ctx.expresion().size();
        List<NodoSentencia> ramaFalsa = ctx.CONTRARIO() != null
                ? construirBloque(ctx.bloque(totalCondiciones))
                : null;

        for (int i = totalCondiciones - 1; i >= 1; i--) {
            ramaFalsa = List.of(new NodoSi(
                    posDe(ctx.expresion(i)), (NodoExpresion) visit(ctx.expresion(i)),
                    construirBloque(ctx.bloque(i)), ramaFalsa));
        }
        return new NodoSi(posDe(ctx), (NodoExpresion) visit(ctx.expresion(0)),
                construirBloque(ctx.bloque(0)), ramaFalsa);
    }

    @Override
    public NodoAST visitSentenciaElegir(LanguajeYParser.SentenciaElegirContext ctx) {
        List<NodoRamaCaso> casos = ctx.casoElegir().stream()
                .map(caso -> new NodoRamaCaso(posDe(caso), (NodoExpresion) visit(caso.expresion()),
                        construirBloque(caso.bloque())))
                .toList();
        List<NodoSentencia> ramaDefault = ctx.casoSiempre() != null
                ? construirBloque(ctx.casoSiempre().bloque()) : null;
        return new NodoSeleccion(posDe(ctx), (NodoExpresion) visit(ctx.expresion()), casos, ramaDefault);
    }

    @Override
    public NodoAST visitSentenciaPara(LanguajeYParser.SentenciaParaContext ctx) {
        NodoSentencia inicializacion = (NodoSentencia) visit(ctx.initPara());
        NodoExpresion condicion = (NodoExpresion) visit(ctx.expresion());
        NodoSentencia actualizacion = (NodoSentencia) visit(ctx.actPara());
        return new NodoPara(posDe(ctx), inicializacion, condicion, actualizacion, construirBloque(ctx.bloque()));
    }

    @Override
    public NodoAST visitSentenciaMientras(LanguajeYParser.SentenciaMientrasContext ctx) {
        return new NodoMientras(posDe(ctx), (NodoExpresion) visit(ctx.expresion()),
                construirBloque(ctx.bloque()), false);
    }

    @Override
    public NodoAST visitSentenciaHacerMientras(LanguajeYParser.SentenciaHacerMientrasContext ctx) {
        return new NodoMientras(posDe(ctx), (NodoExpresion) visit(ctx.expresion()),
                construirBloque(ctx.bloque()), true);
    }

    @Override
    public NodoAST visitLlamadaFuncion(LanguajeYParser.LlamadaFuncionContext ctx) {
        List<NodoExpresion> argumentos = ctx.listaArgumentos() != null
                ? expresiones(ctx.listaArgumentos().expresion(), this)
                : List.of();
        return NodoAcceso.llamadaGlobal(posDe(ctx), ctx.ID().getText(), argumentos);
    }

    @Override
    public NodoAST visitSentencia(LanguajeYParser.SentenciaContext ctx) {
        if (ctx.defEstructura() != null) return visit(ctx.defEstructura());
        if (ctx.declaracionVariable() != null) return visit(ctx.declaracionVariable());
        if (ctx.asignacion() != null) return visit(ctx.asignacion());
        if (ctx.llamadaFuncion() != null) {
            return new NodoSentenciaExpr(posDe(ctx), (NodoExpresion) visit(ctx.llamadaFuncion()));
        }
        if (ctx.sentenciaSi() != null) return visit(ctx.sentenciaSi());
        if (ctx.sentenciaElegir() != null) return visit(ctx.sentenciaElegir());
        if (ctx.sentenciaPara() != null) return visit(ctx.sentenciaPara());
        if (ctx.sentenciaMientras() != null) return visit(ctx.sentenciaMientras());
        if (ctx.sentenciaHacerMientras() != null) return visit(ctx.sentenciaHacerMientras());
        if (ctx.imprimirStmt() != null) return visit(ctx.imprimirStmt());
        if (ctx.leerStmt() != null) {
            return new NodoSentenciaExpr(posDe(ctx), new NodoLeer(posDe(ctx)));
        }
        if (ctx.retornarStmt() != null) return visit(ctx.retornarStmt());
        if (ctx.ROMPER() != null) return new NodoRomperContinuar(posDe(ctx), true);
        if (ctx.CONTINUAR() != null) return new NodoRomperContinuar(posDe(ctx), false);
        return null;
    }

    @Override
    public NodoAST visitImprimirStmt(LanguajeYParser.ImprimirStmtContext ctx) {
        return new NodoImprimir(posDe(ctx), List.of((NodoExpresion) visit(ctx.expresion())), true);
    }

    @Override
    public NodoAST visitLeerStmt(LanguajeYParser.LeerStmtContext ctx) {
        return new NodoLeer(posDe(ctx));
    }

    @Override
    public NodoAST visitRetornarStmt(LanguajeYParser.RetornarStmtContext ctx) {
        NodoExpresion valor = ctx.expresion() != null ? (NodoExpresion) visit(ctx.expresion()) : null;
        return new NodoRetornar(posDe(ctx), valor);
    }

    @Override
    public NodoAST visitExprParentesis(LanguajeYParser.ExprParentesisContext ctx) {
        return visit(ctx.expresion());
    }

    @Override
    public NodoAST visitExprLlamada(LanguajeYParser.ExprLlamadaContext ctx) {
        return visit(ctx.llamadaFuncion());
    }

    @Override
    public NodoAST visitExprLeer(LanguajeYParser.ExprLeerContext ctx) {
        return new NodoLeer(posDe(ctx));
    }

    @Override
    public NodoAST visitExprVariable(LanguajeYParser.ExprVariableContext ctx) {
        return visit(ctx.accesoVariable());
    }

    @Override
    public NodoAST visitExprLiteral(LanguajeYParser.ExprLiteralContext ctx) {
        return visit(ctx.literal());
    }

    @Override
    public NodoAST visitExprUnaria(LanguajeYParser.ExprUnariaContext ctx) {
        return unaria(posDe(ctx), ctx.getChild(0).getText(), ctx.expresion(), false, this);
    }

    @Override
    public NodoAST visitExprPostfijo(LanguajeYParser.ExprPostfijoContext ctx) {
        return unaria(posDe(ctx), ctx.getChild(1).getText(), ctx.expresion(), true, this);
    }

    @Override
    public NodoAST visitExprMultiplicativa(LanguajeYParser.ExprMultiplicativaContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), ctx.getChild(1).getText(), ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprAditiva(LanguajeYParser.ExprAditivaContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), ctx.getChild(1).getText(), ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprRelacional(LanguajeYParser.ExprRelacionalContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), ctx.getChild(1).getText(), ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprIgualdad(LanguajeYParser.ExprIgualdadContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), ctx.getChild(1).getText(), ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprAnd(LanguajeYParser.ExprAndContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), "&&", ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitExprOr(LanguajeYParser.ExprOrContext ctx) {
        return binaria(posDe(ctx), ctx.expresion(0), "||", ctx.expresion(1), this);
    }

    @Override
    public NodoAST visitLiteral(LanguajeYParser.LiteralContext ctx) {
        if (ctx.INT() != null) {
            return new NodoLiteral(posDe(ctx), Integer.parseInt(ctx.getText()), "INT");
        }
        if (ctx.FLOAT() != null) {
            return new NodoLiteral(posDe(ctx), Double.parseDouble(ctx.getText()), "FLOAT");
        }
        if (ctx.STRING() != null) {
            return new NodoLiteral(posDe(ctx), ctx.getText().substring(1, ctx.getText().length() - 1), "STRING");
        }
        if (ctx.CHAR() != null) return new NodoLiteral(posDe(ctx), ctx.getText().charAt(1), "CHAR");
        if (ctx.VERDADERO() != null) return new NodoLiteral(posDe(ctx), true, "BOOL");
        return new NodoLiteral(posDe(ctx), false, "BOOL");
    }

    private List<NodoSentencia> construirBloque(LanguajeYParser.BloqueContext ctx) {
        return sentencias(ctx.sentencia(), this);
    }
}