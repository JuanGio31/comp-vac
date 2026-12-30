package org.giov.controller;

import org.giov.ast.NodoProyecto;
import org.giov.core.CargadorProyectoAST;
import org.giov.ri.c.GeneradorC;
import org.giov.ri.c3d.Formateador3CD;
import org.giov.ri.cuadrupla.Cuadrupla;
import org.giov.ri.cuadrupla.GeneradorCuadruplas;
import org.giov.riscv.generador.GeneradorRiscV;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ErrorReporter;
import org.giov.simbolos.tabla.TablaSimbolos;
import org.giov.tipos.TablaTipos;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

public final class Controlador {
    private final CargadorProyectoAST cargador;

    public Controlador(CargadorProyectoAST cargador) {
        this.cargador = Objects.requireNonNull(cargador);
    }

    public Path findEntryPoint(Path directorio) throws IOException {
        return cargador.encontrarArchivoPig(directorio);
    }

    public NodoProyecto cargar(Path dirRaiz, ErrorReporter errores) throws IOException {
        return cargador.cargar(dirRaiz, errores);
    }

    public ResultadoAnalisis analizar(Path directorioRaiz) throws IOException {
        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = cargar(directorioRaiz, errores);
        ColeccionContext contexto = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), errores);
        proyecto.recolectar(contexto);
        proyecto.analizarSemantica(contexto);

        List<Cuadrupla> cuadruplas = List.of();
        String c3d = "";
        String salidaC = "";
        String salidaRiscV = "";
        if (!errores.hayErrores()) {
            GeneradorCuadruplas generador = new GeneradorCuadruplas(contexto);
            proyecto.generarCodigo(generador);
            cuadruplas = generador.listar();
            c3d = new Formateador3CD(cuadruplas).generar();
            salidaC = new GeneradorC(cuadruplas, contexto).traducir();
            salidaRiscV = new GeneradorRiscV(cuadruplas, contexto).traducir();
        }

        return new ResultadoAnalisis(
                contexto.tablaTipos().aFilaDeTabla(),
                contexto.tablaSimbolos().aFilaDeTabla(),
                contexto.errores().getErrores(),
                cuadruplas,
                c3d,
                salidaC,
                salidaRiscV);
    }
}
