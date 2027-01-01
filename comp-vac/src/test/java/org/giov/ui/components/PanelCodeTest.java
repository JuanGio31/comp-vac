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
    public void separaElCodigoRiscVDeLasPestanasDeCodigoIntermedio() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PanelCode panel = new PanelCode();
            assertEquals(2, panel.getTabs().getTabCount());
            assertEquals("C3D clásico", panel.getTabs().getTitleAt(0));
            assertEquals("Salida C", panel.getTabs().getTitleAt(1));
        });
    }

    private static Color colorEn(PanelCode panel, String texto, int desplazamiento) {
        int inicio = panel.getCodigoDerecha().getText().indexOf(texto);
        assertTrue("No se encontró el fragmento: " + texto, inicio >= 0);
        return StyleConstants.getForeground(panel.getCodigoDerecha().getStyledDocument()
                .getCharacterElement(inicio + desplazamiento).getAttributes());
    }

}