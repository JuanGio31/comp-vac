package org.giov.ui.components;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Panel de solo lectura para mostrar el ensamblador RISC-V generado.
 */
public class PanelCodigoRiscV extends JPanel {

    private final JTextPane codigo = new JTextPane();

    public PanelCodigoRiscV() {
        super(new BorderLayout());
        codigo.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        codigo.setEditable(false);
        codigo.setBackground(new Color(0x1E1E1E));
        codigo.setForeground(new Color(0xD4D4D4));
        codigo.setCaretColor(Color.WHITE);
        codigo.setBorder(new EmptyBorder(8, 8, 8, 8));

        JScrollPane scroll = new JScrollPane(codigo);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(codigo.getBackground());
        add(scroll, BorderLayout.CENTER);
    }

    /** Actualiza el código RISC-V mostrado y aplica su resaltado de sintaxis. */
    public void setCodigo(String codigoRiscV) {
        codigo.setText(codigoRiscV == null ? "" : codigoRiscV);
        ResaltadorCodigoRiscV.resaltar(codigo);
        codigo.setCaretPosition(0);
    }

    /** Devuelve el componente de texto con el código RISC-V. */
    public JTextPane getCodigo() {
        return codigo;
    }
}
