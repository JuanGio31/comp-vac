package org.giov.ui;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CreadorArchivoTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void creaArchivoEnLaCarpetaYRecortaEspacios() throws Exception {
        Path carpeta = carpetaTemporal.newFolder().toPath();

        Path archivo = CreadorArchivo.crear(carpeta, "  nuevo.pig  ");

        assertEquals(carpeta.resolve("nuevo.pig").toAbsolutePath().normalize(), archivo);
        assertTrue(Files.isRegularFile(archivo));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rechazaNombresVaciosORutas() throws Exception {
        CreadorArchivo.crear(carpetaTemporal.newFolder().toPath(), "../fuera.pig");
    }

    @Test(expected = FileAlreadyExistsException.class)
    public void noSobrescribeUnArchivoExistente() throws Exception {
        Path carpeta = carpetaTemporal.newFolder().toPath();
        Files.createFile(carpeta.resolve("existente.pig"));

        CreadorArchivo.crear(carpeta, "existente.pig");
    }
}