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

public class PanelCodeTest {

    @Test
    public void coloreaLaSalidaCDeSoloLecturaSinCambiarLaVistaIzquierda() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PanelCode panel = new PanelCode();
            String codigoC = "#include <stdio.h>\n"
                    + "int main() { /* comentario */\n"
                    + "    printf(\"int return\"); return 42;\n"
                    + "}\n";

            panel.setCodigoIzquierda("t1 = a + b");
            panel.setCodigoDerecha(codigoC);

            assertEquals("t1 = a + b", panel.getCodigoIzquierda().getText());
            assertEquals(codigoC, panel.getCodigoDerecha().getText());
            assertFalse(panel.getCodigoDerecha().isEditable());

            Set<Color> colores = new HashSet<>();
            colores.add(colorEn(panel, "int main", 0));
            colores.add(colorEn(panel, "return 42", 0));
            colores.add(colorEn(panel, "\"int return\"", 1));
            colores.add(colorEn(panel, "42", 0));
            colores.add(colorEn(panel, "/* comentario */", 0));
            assertEquals("Cada categoría de C debe tener un color distinto", 5, colores.size());
            assertTrue(panel.getCodigoDerecha().getStyledDocument().getCharacterElement(0)
                    .getAttributes().isDefined(StyleConstants.Foreground));
        });
    }

    @Test
    public void coloreaLaSalidaRiscVDeSoloLectura() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PanelCode panel = new PanelCode();
            String codigoRiscV = ".text\n"
                    + ".globl main\n"
                    + "main:\n"
                    + "    li a7, 10 # terminar\n"
                    + "    ecall\n"
                    + "mensaje: .asciz \"hola\"\n";

            panel.setCodigoRiscV(codigoRiscV);

            assertEquals(codigoRiscV, panel.getCodigoRiscV().getText());
            assertFalse(panel.getCodigoRiscV().isEditable());

            Set<Color> colores = new HashSet<>();
            colores.add(colorEnRiscV(panel, ".text"));
            colores.add(colorEnRiscV(panel, "main:"));
            colores.add(colorEnRiscV(panel, "li a7"));
            colores.add(colorEnRiscV(panel, "a7"));
            colores.add(colorEnRiscV(panel, "10"));
            colores.add(colorEnRiscV(panel, "# terminar"));
            colores.add(colorEnRiscV(panel, "\"hola\""));
            assertEquals("Cada categoría de RISC-V debe tener un color distinto", 7, colores.size());
        });
    }

    private static Color colorEn(PanelCode panel, String texto, int desplazamiento) {
        int inicio = panel.getCodigoDerecha().getText().indexOf(texto);
        assertTrue("No se encontró el fragmento: " + texto, inicio >= 0);
        return StyleConstants.getForeground(panel.getCodigoDerecha().getStyledDocument()
                .getCharacterElement(inicio + desplazamiento).getAttributes());
    }

    private static Color colorEnRiscV(PanelCode panel, String texto) {
        int inicio = panel.getCodigoRiscV().getText().indexOf(texto);
        assertTrue("No se encontró el fragmento: " + texto, inicio >= 0);
        return StyleConstants.getForeground(panel.getCodigoRiscV().getStyledDocument()
                .getCharacterElement(inicio).getAttributes());
    }
}