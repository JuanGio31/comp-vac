package org.giov.semantico;

import org.giov.ast.NodoProyecto;
import org.giov.core.CargadorProyectoAST;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.TablaTipos;
import org.junit.Test;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.Assert.assertTrue;

public class ProyectoEvaluacionTest {

    @Test
    public void proyectoDeEvaluacionSeAnalizaSinErrores() throws IOException {
        Path raiz = Path.of("ejemplos", "proyecto-evaluacion");
        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = CargadorProyectoAST.cargar(raiz, errores);
        ColeccionContext contexto = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), errores);

        proyecto.recolectar(contexto);
        proyecto.analizarSemantica(contexto);

        assertTrue(errores.getErrores().toString(), errores.getErrores().isEmpty());
    }
}