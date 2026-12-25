package org.giov.controller;

import org.giov.ast.NodoProyecto;
import org.giov.core.CargadorProyectoAST;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ErrorReporter;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.TablaTipos;

import java.io.IOException;
import java.nio.file.Path;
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

        return new ResultadoAnalisis(
                contexto.tablaTipos().aFilaDeTabla(),
                contexto.tablaSimbolos().aFilaDeTabla(),
                contexto.errores().getErrores());
    }
}
