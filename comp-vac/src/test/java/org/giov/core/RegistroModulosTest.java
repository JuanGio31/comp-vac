package org.giov.core;

import org.giov.ast.ModuloProyecto;
import org.giov.ast.NodoProyecto;
import org.giov.semantico.ErrorReporter;
import org.giov.utils.Lenguaje;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class RegistroModulosTest {
    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void registraCadaArchivoYYSusEstructurasConImportsTransitivos() throws Exception {
        Path raiz = carpetaTemporal.getRoot().toPath();
        escribir(raiz, "programa.pig", """
                import demo.types.Publicos.y;
                MAIOR> FINIS;
                """);
        escribir(raiz, "demo/types/Publicos.y", """
                package demo.types
                import demo.shared.Base.y
                %estructuras
                estructura Registro:
                        entero id
                """);
        escribir(raiz, "demo/shared/Base.y", """
                package demo.shared
                %estructuras
                estructura Base:
                        entero codigo
                """);

        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = new CargadorProyectoAST().cargar(raiz, errores);

        assertTrue(errores.getErrores().toString(), errores.getErrores().isEmpty());
        assertEquals(3, proyecto.getModulos().size());
        ModuloProyecto moduloPig = proyecto.getModulo("programa.pig");
        assertNotNull(moduloPig);
        assertEquals(Lenguaje.PIGLATIN, moduloPig.getLenguaje());
        assertEquals("demo.types.Publicos.y", moduloPig.getImports().getFirst());
        ModuloProyecto moduloY = proyecto.getModulo("demo/types/Publicos.y");
        assertNotNull(moduloY);
        assertEquals(Lenguaje.Y, moduloY.getLenguaje());
        assertEquals("demo.types", moduloY.getPaquete());
        assertEquals(1, moduloY.getImports().size());
        assertEquals("demo.shared.Base.y", moduloY.getImports().getFirst());
        assertEquals("Registro", moduloY.getTipos().getFirst().getNombre());

        ModuloProyecto moduloImportado = proyecto.getModulo("demo/shared/Base.y");
        assertNotNull(moduloImportado);
        assertEquals("demo.shared", moduloImportado.getPaquete());
        assertEquals("Base", moduloImportado.getTipos().getFirst().getNombre());
        assertEquals(2, proyecto.getTipos().size());
    }

    private void escribir(Path raiz, String ruta, String contenido) throws Exception {
        Path archivo = raiz.resolve(ruta);
        Files.createDirectories(archivo.getParent());
        Files.writeString(archivo, contenido);
    }
}