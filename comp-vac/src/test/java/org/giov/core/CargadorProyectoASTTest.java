package org.giov.core;

import org.giov.ast.NodoProyecto;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;

public class CargadorProyectoASTTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void encuentraArchivoPigDentroDelDirectorio() throws IOException {
        Path directorioRaiz = carpetaTemporal.getRoot().toPath();
        Path archivoPig = Files.createDirectories(directorioRaiz.resolve("src"))
                .resolve("principal.pig");
        Files.writeString(archivoPig, "MAIOR> FINIS;");
        Files.createFile(directorioRaiz.resolve("notas.txt"));

        assertEquals(archivoPig.toAbsolutePath().normalize(),
                CargadorProyectoAST.encontrarArchivoPig(directorioRaiz));
    }

    @Test
    public void cargarAceptaElDirectorioRaizDelProyecto() throws IOException {
        Path directorioRaiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(directorioRaiz.resolve("principal.pig"), "MAIOR> FINIS;");

        NodoProyecto proyecto = CargadorProyectoAST.cargar(directorioRaiz);

        assertNotNull(proyecto.getFuncionMain());
    }

    @Test
    public void fallaSiNoEncuentraArchivosPig() {
        Path directorioRaiz = carpetaTemporal.getRoot().toPath();

        assertThrows(IOException.class, () -> CargadorProyectoAST.encontrarArchivoPig(directorioRaiz));
    }

    @Test
    public void fallaSiEncuentraMasDeUnArchivoPig() throws IOException {
        Path directorioRaiz = carpetaTemporal.getRoot().toPath();
        Files.createFile(directorioRaiz.resolve("principal.pig"));
        Files.createFile(directorioRaiz.resolve("secundario.pig"));

        assertThrows(IOException.class, () -> CargadorProyectoAST.encontrarArchivoPig(directorioRaiz));
    }
}