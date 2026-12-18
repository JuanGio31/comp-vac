package org.giov.semantico;

import org.giov.ast.NodoProyecto;
import org.giov.core.CargadorProyectoAST;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.TablaTipos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertTrue;

public class ErroresOrigenTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    private ColeccionContext analizar(Path raiz, ErrorReporter errores) throws IOException {
        NodoProyecto proyecto = CargadorProyectoAST.cargar(raiz, errores);
        ColeccionContext ctx = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), errores);
        proyecto.recolectar(ctx);
        proyecto.analizarSemantica(ctx);
        return ctx;
    }

    private void assertErrorContiene(ErrorReporter errores, String... partes) {
        String todos = errores.getErrores().toString();
        for (String error : errores.getErrores()) {
            boolean coincide = true;
            for (String parte : partes) {
                if (!error.contains(parte)) {
                    coincide = false;
                    break;
                }
            }
            if (coincide) return;
        }
        throw new AssertionError("No se encontró error con " + String.join(" / ", partes)
                + " en " + todos);
    }

    @Test
    public void errorSemanticoDePigLatinIndicaLenguajeYArchivo() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("principal.pig"), """
                MAIOR>
                esto c: numerus 2.5;
                FINIS;
                """);
        ErrorReporter errores = new ErrorReporter();

        analizar(raiz, errores);

        assertErrorContiene(errores, "[ERROR|PigLatin|principal.pig|", "inicialización de c");
    }

    @Test
    public void errorSemanticoEnYIndicaLenguajeYArchivoImportado() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("principal.pig"), """
                import modelo.y;
                MAIOR>
                FINIS;
                """);
        Files.writeString(raiz.resolve("modelo.y"), """
                %estructuras
                estructura Mala:
                    desconocido campo
                """);
        ErrorReporter errores = new ErrorReporter();

        analizar(raiz, errores);

        assertErrorContiene(errores, "[ERROR|Y|modelo.y|", "Tipo no declarado: desconocido");
    }

    @Test
    public void errorSemanticoEnZetarianoIndicaLenguajeYArchivoImportado() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("principal.pig"), """
                import clases.Persona.z;
                MAIOR>
                FINIS;
                """);
        Path archivoZ = raiz.resolve("clases/Persona.z");
        Files.createDirectories(archivoZ.getParent());
        Files.writeString(archivoZ, """
                class Persona {
                    public int edad;
                    public double doble() {
                        return desconocida;
                    }
                }
                """);
        ErrorReporter errores = new ErrorReporter();

        analizar(raiz, errores);

        assertErrorContiene(errores, "[ERROR|Zetariano|clases/Persona.z|",
                "Símbolo no declarado: desconocida");
    }

    @Test
    public void errorDeSintaxisIndicaLenguajeArchivoYPosicion() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("principal.pig"), """
                MAIOR>
                esto x: numerus 1
                FINIS;
                """);
        ErrorReporter errores = new ErrorReporter();

        CargadorProyectoAST.cargar(raiz, errores);

        assertErrorContiene(errores, "[ERROR|PigLatin|principal.pig|", "Error sintáctico");
    }
}
