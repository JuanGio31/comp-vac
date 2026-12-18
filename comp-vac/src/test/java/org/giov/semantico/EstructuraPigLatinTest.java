package org.giov.semantico;

import org.giov.ast.NodoProyecto;
import org.giov.core.CargadorProyectoAST;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.Estructura;
import org.giov.tipos.TablaTipos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class EstructuraPigLatinTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    private ColeccionContext analizar(Path raiz) throws IOException {
        NodoProyecto proyecto = CargadorProyectoAST.cargar(raiz);
        ColeccionContext ctx = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), new ErrorReporter());
        proyecto.recolectar(ctx);
        proyecto.analizarSemantica(ctx);
        return ctx;
    }

    @Test
    public void aceptaEstructuraEnYInicializadorPosicionalEnPigLatin() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("direccion.y"), """
                %estructuras
                estructura Direccion:
                    cadena calle
                    entero numero
                """);
        Files.writeString(raiz.resolve("principal.pig"), """
                import direccion.y;
                MAIOR>
                esto mi_direccion : Direccion {"Calle Real", 42};
                >> mi_direccion.calle;
                >> mi_direccion.numero;
                FINIS;
                """);

        ColeccionContext ctx = analizar(raiz);

        assertTrue(ctx.errores().getErrores().toString(), ctx.errores().getErrores().isEmpty());
        assertTrue(ctx.tablaTipos().get("Direccion") instanceof Estructura);
        Estructura direccion = (Estructura) ctx.tablaTipos().get("Direccion");
        assertEquals(ctx.tablaTipos().get("String"), direccion.buscarCampo("calle"));
        assertEquals(ctx.tablaTipos().get("int"), direccion.buscarCampo("numero"));
    }

    @Test
    public void aceptaEstructurasAnidadasEnElInicializador() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("modelo.y"), """
                %estructuras
                estructura Direccion:
                    cadena calle
                    entero numero
                estructura Persona:
                    cadena nombre
                    Direccion direccion
                """);
        Files.writeString(raiz.resolve("principal.pig"), """
                import modelo.y;
                MAIOR>
                esto persona : Persona {"Ana", {"Calle Real", 42}};
                >> persona.direccion.numero;
                FINIS;
                """);

        ColeccionContext ctx = analizar(raiz);

        assertTrue(ctx.errores().getErrores().toString(), ctx.errores().getErrores().isEmpty());
    }

    @Test
    public void rechazaCampoConTipoIncompatibleEnInicializadorDeEstructura() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("direccion.y"), """
                %estructuras
                estructura Direccion:
                    cadena calle
                    entero numero
                """);
        Files.writeString(raiz.resolve("principal.pig"), """
                import direccion.y;
                MAIOR>
                esto mala : Direccion {"Calle Real", "no es entero"};
                FINIS;
                """);

        ColeccionContext ctx = analizar(raiz);

        assertTrue(ctx.errores().getErrores().toString(),
                ctx.errores().getErrores().stream()
                        .anyMatch(error -> error.contains("campo 'numero' de Direccion")));
    }
}
