package org.giov.ui.views;

import javax.swing.*;
import java.awt.*;

public final class PanelVistas extends JPanel {

    private static final String VISTA_IDE = "ide";
    private static final String VISTA_RISCV = "riscv";

    private final CardLayout tarjetasLayout = new CardLayout();
    private final JPanel tarjetas = new JPanel(tarjetasLayout);
    private final JToggleButton botonIde = new JToggleButton("IDE");
    private final JToggleButton botonRiscV = new JToggleButton("RISC-V");

    public PanelVistas(Component vistaIde, Component vistaRiscV) {
        super(new BorderLayout());

        ButtonGroup grupoVistas = new ButtonGroup();
        grupoVistas.add(botonIde);
        grupoVistas.add(botonRiscV);
        botonIde.setSelected(true);
        configurarBoton(botonIde);
        configurarBoton(botonRiscV);

        JPanel selector = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        selector.add(new JLabel("Vista:"));
        selector.add(botonIde);
        selector.add(botonRiscV);
        selector.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0,
                UIManager.getColor("Component.borderColor")));

        tarjetas.add(vistaIde, VISTA_IDE);
        tarjetas.add(vistaRiscV, VISTA_RISCV);
        botonIde.addActionListener(evento -> tarjetasLayout.show(tarjetas, VISTA_IDE));
        botonRiscV.addActionListener(evento -> tarjetasLayout.show(tarjetas, VISTA_RISCV));

        add(selector, BorderLayout.NORTH);
        add(tarjetas, BorderLayout.CENTER);
    }

    JToggleButton getBotonIde() {
        return botonIde;
    }

    JToggleButton getBotonRiscV() {
        return botonRiscV;
    }

    private static void configurarBoton(JToggleButton boton) {
        boton.setFocusPainted(false);
        boton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        boton.setPreferredSize(new Dimension(90, 30));
    }
}