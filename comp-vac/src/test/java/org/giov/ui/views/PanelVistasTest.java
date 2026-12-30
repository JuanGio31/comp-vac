package org.giov.ui.views;

import org.junit.Test;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PanelVistasTest {

    @Test
    public void alternaEntreLasTarjetasIdeYRiscV() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel vistaIde = new JPanel();
            VistaRiscV vistaRiscV = new VistaRiscV();
            PanelVistas panel = new PanelVistas(vistaIde, vistaRiscV);

            assertTrue(vistaIde.isVisible());
            assertFalse(vistaRiscV.isVisible());
            assertTrue(panel.getBotonIde().isSelected());

            panel.getBotonRiscV().doClick();
            assertFalse(vistaIde.isVisible());
            assertTrue(vistaRiscV.isVisible());
            assertTrue(panel.getBotonRiscV().isSelected());

            panel.getBotonIde().doClick();
            assertTrue(vistaIde.isVisible());
            assertFalse(vistaRiscV.isVisible());
            assertTrue(panel.getBotonIde().isSelected());
        });
    }
}