package org.giov.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class CreadorArchivo {

    private CreadorArchivo() {
    }

    static Path crear(Path carpeta, String nombre) throws IOException {
        String nombreArchivo = nombre == null ? "" : nombre.trim();
        if (nombreArchivo.isEmpty() || nombreArchivo.equals(".") || nombreArchivo.equals("..")
                || nombreArchivo.contains("/") || nombreArchivo.contains("\\")) {
            throw new IllegalArgumentException("Ingresa un nombre de archivo válido, sin rutas.");
        }

        Path directorio = carpeta.toAbsolutePath().normalize();
        if (!Files.isDirectory(directorio)) {
            throw new IOException("La carpeta seleccionada no existe o no es accesible.");
        }
        return Files.createFile(directorio.resolve(nombreArchivo));
    }
}