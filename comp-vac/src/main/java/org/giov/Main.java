package org.giov;

import com.formdev.flatlaf.themes.FlatMacLightLaf;
import org.giov.ui.IdeView;

import javax.swing.*;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        FlatMacLightLaf.setup();
        SwingUtilities.invokeLater(() -> {
            IdeView ide = new IdeView();
            if (args.length > 0) {
                ide.abrir(Path.of(args[0]));
            }
            ide.mostrar();
        });
    }
}