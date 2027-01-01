package org.giov.app;

import org.giov.frontend.ast.NodoProyecto;
import org.giov.project.CargadorProyectoAST;
import org.giov.backend.c.GeneradorC;
import org.giov.intermediatecode.format.Formateador3CD;
import org.giov.intermediatecode.tac.Cuadrupla;
import org.giov.intermediatecode.tac.GeneradorCuadruplas;
import org.giov.backend.riscv.generador.GeneradorRiscV;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.semantic.ErrorReporter;
import org.giov.frontend.symbols.tabla.TablaSimbolos;
import org.giov.frontend.types.TablaTipos;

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

    public List<Path> listarArchivosPig(Path directorio) throws IOException {
        return cargador.listarArchivosPig(directorio);
    }

    public NodoProyecto cargar(Path dirRaiz, ErrorReporter errores) throws IOException {
        return cargador.cargar(dirRaiz, errores);
    }

    public NodoProyecto cargar(Path dirRaiz, Path archivoPig, ErrorReporter errores) throws IOException {
        return cargador.cargar(dirRaiz, archivoPig, errores);
    }

    public ResultadoAnalisis analizar(Path directorioRaiz) throws IOException {
        return analizar(directorioRaiz, cargador.encontrarArchivoPig(directorioRaiz));
    }

    public ResultadoAnalisis analizar(Path directorioRaiz, Path archivoPig) throws IOException {
        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = cargar(directorioRaiz, archivoPig, errores);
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
            generador.generar(proyecto);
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
