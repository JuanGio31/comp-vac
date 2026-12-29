package org.giov.ui.components;

import com.jediterm.terminal.ui.JediTermWidget;
import org.junit.Assume;
import org.junit.Test;
import javax.swing.SwingUtilities;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertTrue;

public class MiniConsolaPanelTest {

    @Test
    public void muestraRespuestaSinSaltoDeLineaMientrasElProcesoSigueActivo() throws Exception {
        Assume.assumeFalse(System.getProperty("os.name").toLowerCase().contains("win"));
        System.setProperty("java.awt.headless", "true");
        MiniConsolaPanel panel = enEdt(MiniConsolaPanel::new);
        JediTermWidget terminal = (JediTermWidget) campo(panel, "terminal");
        panel.ejecutarProceso(List.of("/bin/sh", "-c",
                "read linea; printf 'Recibido: %s' \"$linea\"; sleep 5"), new File("."));

        try {
            terminal.getTtyConnector().write("dato-teclado\r");

            long limiteRespuesta = System.currentTimeMillis() + 2000;
            while (System.currentTimeMillis() < limiteRespuesta
                    && !terminal.getTerminalTextBuffer().getScreenLines().contains("Recibido: dato-teclado")) {
                Thread.sleep(10);
            }

            assertTrue("La respuesta sin salto de línea debe mostrarse antes de que termine el proceso",
                    terminal.getTerminalTextBuffer().getScreenLines().contains("Recibido: dato-teclado"));
        } finally {
            try {
                terminal.getTtyConnector().write("\u0003");
            } catch (IOException ignored) {
            }
            panel.cerrar();
        }
    }

    private static Object campo(Object objeto, String nombre) throws Exception {
        Field campo = objeto.getClass().getDeclaredField(nombre);
        campo.setAccessible(true);
        return campo.get(objeto);
    }


    private static <T> T enEdt(java.util.concurrent.Callable<T> accion) throws Exception {
        AtomicReference<T> resultado = new AtomicReference<>();
        AtomicReference<Exception> error = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                resultado.set(accion.call());
            } catch (Exception ex) {
                error.set(ex);
            }
        });
        if (error.get() != null) throw error.get();
        return resultado.get();
    }
}