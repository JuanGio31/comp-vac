package org.giov.utils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

public final class ArchivoC {

    private ArchivoC() {
    }

    public static Path crearArchivo(String contenido, Path directorio) throws IOException {
        Objects.requireNonNull(contenido);
        Objects.requireNonNull(directorio);
        Files.createDirectories(directorio);
        return Files.writeString(directorio.resolve("programa_generado.c"), contenido, StandardCharsets.UTF_8);
    }
}