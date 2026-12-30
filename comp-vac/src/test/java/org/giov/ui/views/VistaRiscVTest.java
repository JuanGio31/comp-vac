package org.giov.ui.views;

import org.junit.Test;

import javax.swing.JButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class VistaRiscVTest {

    @Test
    public void permiteEnsamblarDesdeLaVistaRiscV() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            VistaRiscV vista = new VistaRiscV();
            JButton ensamblar = buscarBoton(vista, "Ensamblar");

            assertNotNull("Debe existir el control Ensamblar", ensamblar);
            assertTrue("El control Ensamblar debe estar disponible", ensamblar.isEnabled());
        });
    }

    @Test
    public void muestraYActualizaElContadorDeLineasDelEditor() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            VistaRiscV vista = new VistaRiscV();
            JTextArea contador = buscarContadorLineas(vista);

            assertNotNull("El editor debe mostrar un contador de líneas", contador);
            vista.getEditor().setText(".text\nmain:\n    ecall\n");

            assertEquals("1\n2\n3\n4", contador.getText());
        });
    }

    @Test
    public void ensamblaYAvanzaUnaInstruccionDesdeLosControles() throws Exception {
        AtomicReference<VistaRiscV> referenciaVista = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            VistaRiscV vista = new VistaRiscV();
            vista.getEditor().setText(".text\n.globl main\nmain:\n    li t0, 7\n    li a7, 10\n    ecall\n");

            buscarBoton(vista, "Ensamblar").doClick();
            assertTrue(buscarBoton(vista, "Paso a paso").isEnabled());
            buscarBoton(vista, "Paso a paso").doClick();
            referenciaVista.set(vista);
        });

        AtomicBoolean pasoEjecutado = new AtomicBoolean();
        for (int intento = 0; intento < 100 && !pasoEjecutado.get(); intento++) {
            SwingUtilities.invokeAndWait(() -> pasoEjecutado.set(
                    "0x00000007".equals(referenciaVista.get().getTablaRegistros().getValueAt(5, 1))));
            if (!pasoEjecutado.get()) Thread.sleep(10);
        }
        assertTrue("El paso debe actualizar los registros después de ejecutarse", pasoEjecutado.get());
    }

    @Test
    public void ejecutaEnSegundoPlanoYPermitePausar() throws Exception {
        AtomicReference<VistaRiscV> referenciaVista = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            VistaRiscV vista = new VistaRiscV();
            vista.getEditor().setText(".text\n.globl main\nmain:\nbucle:\n    j bucle\n");
            buscarBoton(vista, "Ensamblar").doClick();
            vista.getBotonEjecutar().doClick();
            assertTrue(vista.getBotonPausar().isEnabled());
            referenciaVista.set(vista);
        });

        Thread.sleep(25);
        SwingUtilities.invokeAndWait(() -> referenciaVista.get().getBotonPausar().doClick());

        AtomicBoolean ejecucionPausada = new AtomicBoolean();
        for (int intento = 0; intento < 100 && !ejecucionPausada.get(); intento++) {
            SwingUtilities.invokeAndWait(() -> ejecucionPausada.set(
                    referenciaVista.get().getBotonEjecutar().isEnabled()));
            if (!ejecucionPausada.get()) Thread.sleep(10);
        }

        assertTrue("La ejecución debe detenerse al pulsar Pausar", ejecucionPausada.get());
        SwingUtilities.invokeAndWait(() -> assertTrue(
                referenciaVista.get().getEstado().contains("pausada")));
    }

    @Test
    public void enviaEntradaInteractivaMientrasElProgramaEstaEnEjecucion() throws Exception {
        AtomicReference<VistaRiscV> referenciaVista = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            VistaRiscV vista = new VistaRiscV();
            vista.getEditor().setText(".text\n.globl main\nmain:\n"
                    + "    li a7, 5\n    ecall\n    li a7, 10\n    ecall\n");
            buscarBoton(vista, "Ensamblar").doClick();
            vista.getBotonEjecutar().doClick();
            referenciaVista.set(vista);
        });

        Thread.sleep(150);
        SwingUtilities.invokeAndWait(() -> {
            VistaRiscV vista = referenciaVista.get();
            assertTrue("El envío debe seguir disponible durante la ejecución", vista.getBotonEnviar().isEnabled());
            vista.getEntradaInteractiva().setText("42");
            vista.getBotonEnviar().doClick();
        });

        AtomicBoolean ejecucionFinalizada = new AtomicBoolean();
        for (int intento = 0; intento < 100 && !ejecucionFinalizada.get(); intento++) {
            SwingUtilities.invokeAndWait(() -> ejecucionFinalizada.set(
                    !referenciaVista.get().getBotonEnviar().isEnabled()));
            if (!ejecucionFinalizada.get()) Thread.sleep(10);
        }

        assertTrue("El programa debe terminar después de recibir la entrada; estado: "
                + referenciaVista.get().getEstado(), ejecucionFinalizada.get());
        SwingUtilities.invokeAndWait(() -> assertEquals(
                "0x0000002A", referenciaVista.get().getTablaRegistros().getValueAt(10, 1)));
    }

    private static JButton buscarBoton(Container contenedor, String texto) {
        for (Component componente : contenedor.getComponents()) {
            if (componente instanceof JButton boton && texto.equals(boton.getText())) return boton;
            if (componente instanceof Container hijo) {
                JButton encontrado = buscarBoton(hijo, texto);
                if (encontrado != null) return encontrado;
            }
        }
        return null;
    }

    private static JTextArea buscarContadorLineas(Container contenedor) {
        for (Component componente : contenedor.getComponents()) {
            if (componente instanceof JScrollPane scroll
                    && scroll.getRowHeader() != null
                    && scroll.getRowHeader().getView() instanceof JTextArea contador) {
                return contador;
            }
            if (componente instanceof Container hijo) {
                JTextArea encontrado = buscarContadorLineas(hijo);
                if (encontrado != null) return encontrado;
            }
        }
        return null;
    }
}