package org.giov.ui.components;

import javax.swing.*;
import java.awt.*;

public class BotonesEstilo {

    // Paleta pastel
    public static final Color PASTEL_NEUTRO   = new Color(0xDCE3EA);
    public static final Color PASTEL_VERDE    = new Color(0xD7EAD8);
    public static final Color PASTEL_AMBAR    = new Color(0xF6E3C5);
    public static final Color PASTEL_CORAL    = new Color(0xF2D6D6);

    public static final Color TEXTO_NEUTRO    = new Color(0x344054);
    public static final Color TEXTO_VERDE     = new Color(0x355E3B);
    public static final Color TEXTO_AMBAR     = new Color(0x74552A);
    public static final Color TEXTO_CORAL     = new Color(0x7A3E48);

    public static JButton crear(String texto, Color fondo, Color textoColor) {
        JButton btn = new JButton(texto);

        btn.setBackground(fondo);
        btn.setForeground(textoColor);
        btn.setFocusPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));

//        btn.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
//        btn.setBorderPainted(false);
//        btn.setContentAreaFilled(true);
//        btn.setOpaque(true);

        Dimension tamano = new Dimension(65, 30);
        btn.setPreferredSize(tamano);
        btn.setMaximumSize(tamano);
        btn.setMinimumSize(tamano);

        return btn;
    }


    public static JButton crear(String texto, Color fondo) {
        return crear(texto, fondo, TEXTO_NEUTRO);
    }
}