package org.giov;


import java.io.IOException;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) throws IOException {
        Driver driver = new Driver();

        var p = driver.cargar(Path.of("/home/giovanic/Descargas/proyecto_prueba_compi2/principal.pig"));
        PrintAST.imprimir(p);
    }
}