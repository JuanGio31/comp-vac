package org.giov.ui.components;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Panel lateral de notificaciones estilo IntelliJ (info, éxito, advertencia, error).
 */
public final class PanelNotificaciones extends JPanel {

    public enum Tipo {
        INFO(new Color(0x3D7CC9), new Color(0xEBF3FC)),
        EXITO(new Color(0x2E8B57), new Color(0xEBF7F0)),
        ADVERTENCIA(new Color(0xD9822B), new Color(0xFDF4EB)),
        ERROR(new Color(0xC94F4F), new Color(0xFCEEEE));

        private final Color acento;
        private final Color fondo;

        Tipo(Color acento, Color fondo) {
            this.acento = acento;
            this.fondo = fondo;
        }
    }

    private static final int ANCHO_PANEL = 290;
    private static final int MAX_NOTIFICACIONES = 6;
    private final JPanel lista = new JPanel();

    public PanelNotificaciones() {
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(new EmptyBorder(8, 6, 8, 8));
        setPreferredSize(new Dimension(ANCHO_PANEL, 0));

        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);

        JScrollPane scroll = new JScrollPane(lista);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);

        setVisible(false);
    }

    public void notificar(Tipo tipo, String titulo, String mensaje) {
        Runnable accion = () -> agregarTarjeta(tipo, titulo, mensaje);
        if (SwingUtilities.isEventDispatchThread()) {
            accion.run();
        } else {
            SwingUtilities.invokeLater(accion);
        }
    }

    private void agregarTarjeta(Tipo tipo, String titulo, String mensaje) {
        while (lista.getComponentCount() >= MAX_NOTIFICACIONES) {
            lista.remove(lista.getComponentCount() - 1);
        }
        JPanel tarjeta = crearTarjeta(tipo, titulo, mensaje);
        lista.add(tarjeta, 0);
        setVisible(true);
        revalidate();
        repaint();

        if (tipo != Tipo.ERROR) {
            Timer timer = new Timer(5000, e -> removerTarjeta(tarjeta));
            timer.setRepeats(false);
            timer.start();
        }
    }

    private JPanel crearTarjeta(Tipo tipo, String titulo, String mensaje) {
        JPanel tarjeta = new JPanel(new BorderLayout(8, 4));
        tarjeta.setBackground(tipo.fondo);
        tarjeta.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 6, 0, new Color(0, 0, 0, 0)),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(1, 4, 1, 1, tipo.acento),
                        new EmptyBorder(8, 10, 8, 8)
                )
        ));
        tarjeta.setMaximumSize(new Dimension(ANCHO_PANEL - 20, Integer.MAX_VALUE));
        tarjeta.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);

        JLabel etiquetaTitulo = new JLabel(titulo);
        etiquetaTitulo.setFont(etiquetaTitulo.getFont().deriveFont(Font.BOLD, 12f));
        etiquetaTitulo.setForeground(tipo.acento.darker());

        JButton cerrar = new JButton("×");
        cerrar.setBorder(new EmptyBorder(0, 4, 0, 4));
        cerrar.setContentAreaFilled(false);
        cerrar.setFocusPainted(false);
        cerrar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cerrar.addActionListener(e -> removerTarjeta(tarjeta));

        cabecera.add(etiquetaTitulo, BorderLayout.CENTER);
        cabecera.add(cerrar, BorderLayout.EAST);

        JTextArea cuerpo = new JTextArea(mensaje == null ? "" : mensaje);
        cuerpo.setEditable(false);
        cuerpo.setLineWrap(true);
        cuerpo.setWrapStyleWord(true);
        cuerpo.setOpaque(false);
        cuerpo.setFont(cuerpo.getFont().deriveFont(11.5f));
        cuerpo.setBorder(null);

        tarjeta.add(cabecera, BorderLayout.NORTH);
        tarjeta.add(cuerpo, BorderLayout.CENTER);
        return tarjeta;
    }

    private void removerTarjeta(JPanel tarjeta) {
        lista.remove(tarjeta);
        if (lista.getComponentCount() == 0) {
            setVisible(false);
        }
        revalidate();
        repaint();
    }
}
