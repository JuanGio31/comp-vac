package org.giov;

import com.formdev.flatlaf.FlatLightLaf;
import org.giov.controller.Controlador;
import org.giov.core.CargadorProyectoAST;
import org.giov.ui.IdeView;

import javax.swing.*;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        FlatLightLaf.setup();
        SwingUtilities.invokeLater(() -> {
            CargadorProyectoAST cargador = new CargadorProyectoAST();
            Controlador controlador = new Controlador(cargador);
            IdeView ide = new IdeView(controlador);
            if (args.length > 0) {
                ide.abrir(Path.of(args[0]));
            }
            ide.mostrar();
        });
    }
}