package org.giov.ui.components;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import org.giov.intermediatecode.tac.Cuadrupla;
import org.junit.Test;

import javax.swing.*;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class TablaCuadruplasPanelTest {
    @Test
    public void muestraLosCamposDeLasCuadruplasYActualizaLasFilas() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            TablaCuadruplasPanel panel = new TablaCuadruplasPanel();
            panel.setCuadruplas(List.of(new Cuadrupla("+", "a", "b", "t1")));

            JTable tabla = (JTable) ((JScrollPane) panel.getComponent(0)).getViewport().getView();
            assertEquals(5, tabla.getColumnCount());
            assertEquals("N.º", tabla.getColumnName(0));
            assertEquals("Operación", tabla.getColumnName(1));
            assertEquals("Argumento 1", tabla.getColumnName(2));
            assertEquals("Argumento 2", tabla.getColumnName(3));
            assertEquals("Resultado", tabla.getColumnName(4));
            assertEquals(1, tabla.getValueAt(0, 0));
            assertEquals("+", tabla.getValueAt(0, 1));
            assertEquals("a", tabla.getValueAt(0, 2));
            assertEquals("b", tabla.getValueAt(0, 3));
            assertEquals("t1", tabla.getValueAt(0, 4));
            assertTrue("La columna de numeración debe ser estrecha",
                    tabla.getColumnModel().getColumn(0).getMaxWidth() <= 60);

            panel.setCuadruplas(List.of(new Cuadrupla("-", "x", "y", "t2"), new Cuadrupla("*", "x", "y", "t3")));
            assertEquals(1, tabla.getValueAt(0, 0));
            assertEquals(2, tabla.getValueAt(1, 0));

            panel.setCuadruplas(List.of());
            assertEquals(0, tabla.getRowCount());
        });
    }

    @Test
    public void elIconoDeCuadruplasConservaSusColores() {
        FlatSVGIcon icono = new FlatSVGIcon("icons/cuadrupla.svg", 20, 20);
        BufferedImage imagen = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graficos = imagen.createGraphics();
        try {
            icono.paintIcon(null, graficos, 0, 0);
        } finally {
            graficos.dispose();
        }

        Set<Integer> colores = new HashSet<>();
        for (int y = 0; y < imagen.getHeight(); y++) {
            for (int x = 0; x < imagen.getWidth(); x++) {
                int pixel = imagen.getRGB(x, y);
                if ((pixel >>> 24) != 0) colores.add(pixel);
            }
        }
        assertTrue("El SVG debe renderizar varios colores, no un cuadro uniforme", colores.size() > 2);
    }
}