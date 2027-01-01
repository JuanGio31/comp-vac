package org.giov.ui.components;

import org.junit.Test;

import javax.swing.SwingUtilities;
import javax.swing.text.StyleConstants;
import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PanelCodigoRiscVTest {

    @Test
    public void coloreaLaSalidaRiscVDeSoloLectura() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PanelCodigoRiscV panel = new PanelCodigoRiscV();
            String codigoRiscV = ".text\n"
                    + ".globl main\n"
                    + "main:\n"
                    + "    li a7, 10 # terminar\n"
                    + "    ecall\n"
                    + "mensaje: .asciz \"hola\"\n";

            panel.setCodigo(codigoRiscV);

            assertEquals(codigoRiscV, panel.getCodigo().getText());
            assertFalse(panel.getCodigo().isEditable());

            Set<Color> colores = new HashSet<>();
            colores.add(colorEn(panel, ".text"));
            colores.add(colorEn(panel, "main:"));
            colores.add(colorEn(panel, "li a7"));
            colores.add(colorEn(panel, "a7"));
            colores.add(colorEn(panel, "10"));
            colores.add(colorEn(panel, "# terminar"));
            colores.add(colorEn(panel, "\"hola\""));
            assertEquals("Cada categoría de RISC-V debe tener un color distinto", 7, colores.size());
        });
    }

    private static Color colorEn(PanelCodigoRiscV panel, String texto) {
        int inicio = panel.getCodigo().getText().indexOf(texto);
        assertTrue("No se encontró el fragmento: " + texto, inicio >= 0);
        return StyleConstants.getForeground(panel.getCodigo().getStyledDocument()
                .getCharacterElement(inicio).getAttributes());
    }
}
