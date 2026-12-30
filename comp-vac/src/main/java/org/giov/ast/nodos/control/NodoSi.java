package org.giov.ast.nodos.control;

import org.giov.ast.NodoAST;
import org.giov.ast.NodoExpresion;
import org.giov.ast.NodoSentencia;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.semantico.ColeccionContext;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;

import java.util.ArrayList;
import java.util.List;

public class NodoSi extends NodoSentencia {
    private final NodoExpresion condicion;
    private final List<NodoSentencia> ramaVerdadera;
    private final List<NodoSentencia> ramaFalsa;

    public NodoSi(Posicion posicion, NodoExpresion condicion, List<NodoSentencia> ramaVerdadera,
                  List<NodoSentencia> ramaFalsa) {
        super(posicion);
        this.condicion = condicion;
        this.ramaVerdadera = listaInmutable(ramaVerdadera);
        this.ramaFalsa = listaInmutable(ramaFalsa);
    }

    public NodoExpresion getCondicion() {
        return condicion;
    }

    public List<NodoSentencia> getRamaVerdadera() {
        return ramaVerdadera;
    }

    public List<NodoSentencia> getRamaFalsa() {
        return ramaFalsa;
    }

    @Override
    public void recolectar(ColeccionContext ctx) {
        // Las ramas locales se analizan en la segunda pasada.
    }

    @Override
    public Tipo analizarSemantica(ColeccionContext ctx) {
        if (condicion != null) {
            Tipo tipoCondicion = condicion.analizarSemantica(ctx);
            ctx.comprobadorTipos().verificarBooleano(condicion, tipoCondicion, "si");
        }
        analizarEnScope(ctx, "si-verdadero@" + getLinea() + ":" + getColumna(), ramaVerdadera);
        analizarEnScope(ctx, "si-falso@" + getLinea() + ":" + getColumna(), ramaFalsa);
        return registrarTipo(ctx, ctx.voidType());
    }

    @Override
    public List<NodoAST> hijos() {
        List<NodoAST> resultado = new ArrayList<>();
        if (condicion != null) resultado.add(condicion);
        resultado.addAll(ramaVerdadera);
        resultado.addAll(ramaFalsa);
        return List.copyOf(resultado);
    }

    @Override
    public void generarCodigo(GeneradorCuadruplas generador) {
        generador.verificarNodo(this);
        String cond = condicion.generarExpresion(generador);
        if (ramaFalsa.isEmpty()) {
            String lFin = generador.nuevaEtiqueta();
            generador.emitirSiFalso(cond, lFin);
            generarBloque(generador, ramaVerdadera);
            generador.emitirEtiqueta(lFin);
            return;
        }
        String lFalso = generador.nuevaEtiqueta();
        String lFin = generador.nuevaEtiqueta();
        generador.emitirSiFalso(cond, lFalso);
        generarBloque(generador, ramaVerdadera);
        generador.emitirSalto(lFin);
        generador.emitirEtiqueta(lFalso);
        generarBloque(generador, ramaFalsa);
        generador.emitirEtiqueta(lFin);
    }

    private void generarBloque(GeneradorCuadruplas generador, List<NodoSentencia> sentencias) {
        try (AutoCloseable ignored = generador.abrirAmbito()) {
            for (NodoSentencia sentencia : sentencias) {
                if (sentencia != null) {
                    sentencia.generarCodigo(generador);
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Error al cerrar ámbito de generación C3D", e);
        }
    }
}
