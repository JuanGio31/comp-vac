package org.giov.semantico;

import org.giov.ast.NodoProyecto;
import org.giov.ast.nodos.expresiones.NodoAcceso;
import org.giov.ast.nodos.declaraciones.NodoDeclaracionVar;
import org.giov.ast.nodos.expresiones.NodoExprBinaria;
import org.giov.ast.nodos.expresiones.NodoLiteral;
import org.giov.core.CargadorProyectoAST;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.TablaTipos;
import org.giov.tipos.Tipo;
import org.giov.utils.Posicion;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class ValidarASTTest {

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
    public void validaConversionImplicitaYRechazaConversionInversa() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("principal.pig"), """
                MAIOR>
                esto a: numerus 1;
                esto b: decimalis a;
                esto c: numerus 2.5;
                >> b;
                FINIS;
                """);

        ColeccionContext ctx = analizar(raiz);

        assertEquals(1, ctx.errores().cantidad());
        assertTrue(ctx.errores().getErrores().get(0).contains("inicialización de c"));
        NodoProyecto proyecto = CargadorProyectoAST.cargar(raiz);
        ColeccionContext ctx2 = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), new ErrorReporter());
        proyecto.recolectar(ctx2);
        proyecto.analizarSemantica(ctx2);
        assertEquals(ctx2.tablaTipos().get("void"), ctx2.tiposNodos().get(
                proyecto.getFuncionMain()));
    }

    @Test
    public void validaClaseConstructorMetodoYMiembro() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.createDirectories(raiz.resolve("clases"));
        Files.writeString(raiz.resolve("clases/Persona.z"), """
                class Persona {
                    public int edad;
                    public Persona(int e) {
                        edad = e;
                    }
                    public double doble() {
                        return edad;
                    }
                }
                """);
        Files.writeString(raiz.resolve("principal.pig"), """
                import clases.Persona.z;
                MAIOR>
                esto p: novus Persona(5);
                esto d: decimalis p.doble();
                esto e: numerus p.edad;
                >> e;
                FINIS;
                """);

        ColeccionContext ctx = analizar(raiz);

        assertTrue(ctx.errores().getErrores().toString(), ctx.errores().getErrores().isEmpty());
    }

    @Test
    public void validaTiposEnExpresionesYGuardaTipoPorNodo() {
        ColeccionContext ctx = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), new ErrorReporter());
        NodoExprBinaria suma = new NodoExprBinaria(new Posicion(1, 1),
                new NodoLiteral(new Posicion(1, 1), 1, "INT"), "+",
                new NodoLiteral(new Posicion(1, 3), 2.0, "FLOAT"));
        Tipo tipo = suma.analizarSemantica(ctx);
        assertSame(ctx.tablaTipos().get("double"), tipo);
        assertSame(ctx.tablaTipos().get("double"), ctx.getTipo(suma));
        assertSame(ctx.tablaTipos().get("int"),
                ctx.getTipo(suma.getIzq()));
        assertTrue(ctx.errores().getErrores().isEmpty());

        NodoLiteral malo = new NodoLiteral(new Posicion(2, 1), "x", "NO_EXISTE");
        assertSame(ctx.error(), malo.analizarSemantica(ctx));
        assertEquals(1, ctx.errores().cantidad());
    }
}
