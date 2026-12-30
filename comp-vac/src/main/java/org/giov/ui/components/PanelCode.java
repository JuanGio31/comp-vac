package org.giov.ui.components;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class PanelCode extends JPanel {

    private final JTabbedPane tabs;
    private final JTextPane codigoIzquierda;
    private final JTextPane codigoDerecha;
    private final JTextPane codigoRiscV;

    public PanelCode() {
        setLayout(new BorderLayout());

        tabs = new JTabbedPane();

        codigoIzquierda = crearTextPane();
        codigoDerecha = crearTextPane();
        codigoRiscV = crearTextPane();

        // Cada pestaña: JTextPane dentro de un JScrollPane
        tabs.addTab("C3D clásico", envolverEnScroll(codigoIzquierda));
        tabs.addTab("Salida C", envolverEnScroll(codigoDerecha));
        tabs.addTab("RISC-V", envolverEnScroll(codigoRiscV));

        add(tabs, BorderLayout.CENTER);
    }

    /**
     * Crea un JTextPane configurado para mostrar código.
     */
    private JTextPane crearTextPane() {
        JTextPane pane = new JTextPane();
        pane.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        pane.setEditable(false);          // solo lectura (quítalo si quieres editar)
        pane.setBackground(new Color(0x1E1E1E)); // fondo tipo IDE
        pane.setForeground(new Color(0xD4D4D4));
        pane.setCaretColor(Color.WHITE);
        pane.setBorder(new EmptyBorder(8, 8, 8, 8));
        return pane;
    }

    /**
     * Envuelve el textPane en un JScrollPane con scroll vertical/horizontal.
     */
    private JScrollPane envolverEnScroll(JTextPane pane) {
        JScrollPane scroll = new JScrollPane(pane);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        // Evita que el JTextPane "salte" de tamaño con el contenido
        scroll.getViewport().setBackground(pane.getBackground());
        return scroll;
    }

    // ---------- API pública para actualizar el contenido ----------

    public void setCodigoIzquierda(String codigo) {
        codigoIzquierda.setText(codigo);
        codigoIzquierda.setCaretPosition(0);
    }

    public void setCodigoDerecha(String codigo) {
        codigoDerecha.setText(codigo == null ? "" : codigo);
        ResaltadorCodigoC.resaltar(codigoDerecha);
        codigoDerecha.setCaretPosition(0);
    }

    public void setCodigoRiscV(String codigo) {
        codigoRiscV.setText(codigo == null ? "" : codigo);
        ResaltadorCodigoRiscV.resaltar(codigoRiscV);
        codigoRiscV.setCaretPosition(0);
    }

    /**
     * Acceso directo al JTextPane por si luego aplicas resaltado de sintaxis.
     */
    public JTextPane getCodigoIzquierda() {
        return codigoIzquierda;
    }

    public JTextPane getCodigoDerecha() {
        return codigoDerecha;
    }

    public JTextPane getCodigoRiscV() {
        return codigoRiscV;
    }

    public JTabbedPane getTabs() {
        return tabs;
    }
}