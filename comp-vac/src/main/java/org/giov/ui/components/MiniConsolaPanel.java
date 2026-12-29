package org.giov.ui.components;

import com.jediterm.pty.PtyProcessTtyConnector;
import com.jediterm.terminal.TtyConnector;
import com.jediterm.terminal.ui.JediTermWidget;
import com.jediterm.terminal.ui.settings.DefaultSettingsProvider;
import com.pty4j.PtyProcess;
import com.pty4j.PtyProcessBuilder;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

public class MiniConsolaPanel extends JPanel {

    private final JediTermWidget terminal;
    private final boolean esWindows;

    public MiniConsolaPanel() {
        super(new BorderLayout());

        esWindows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
        terminal = new JediTermWidget(80, 24, new DefaultSettingsProvider());
        try {
            terminal.setTtyConnector(crearConector(new File(System.getProperty("user.dir"))));
            terminal.start();
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo iniciar el emulador de terminal", ex);
        }
        add(terminal, BorderLayout.CENTER);
    }

    private TtyConnector crearConector(File directorio) throws IOException {
        Map<String, String> entorno = new HashMap<>(System.getenv());
        String[] comando;
        if (esWindows) {
            comando = new String[]{"cmd.exe"};
        } else {
            entorno.put("TERM", "xterm-256color");
            String shell = System.getenv("SHELL");
            if (shell == null || shell.isBlank() || !new File(shell).canExecute()) {
                shell = new File("/bin/bash").canExecute() ? "/bin/bash" : "/bin/sh";
            }
            comando = new String[]{shell, "-i"};
        }

        PtyProcess proceso = new PtyProcessBuilder()
                .setCommand(comando)
                .setEnvironment(entorno)
                .setDirectory(directorio.getAbsolutePath())
                .start();
        return new PtyProcessTtyConnector(proceso, StandardCharsets.UTF_8);
    }

    public void limpiar() {
        terminal.getTerminal().clearScreen();
    }

    public void escribirSalida(String texto) {
        if (texto == null || texto.isEmpty()) return;
        Runnable escritura = () -> {
            terminal.getTerminal().nextLine();
            String[] lineas = texto.split("\\R", -1);
            for (int i = 0; i < lineas.length; i++) {
                terminal.getTerminal().writeCharacters(lineas[i]);
                if (i < lineas.length - 1) terminal.getTerminal().nextLine();
            }
            terminal.getTerminal().nextLine();
        };
        if (SwingUtilities.isEventDispatchThread()) {
            escritura.run();
        } else {
            SwingUtilities.invokeLater(escritura);
        }
    }

    public void ejecutarProceso(List<String> comando, File directorio) {
        if (comando == null || comando.isEmpty()) return;
        TtyConnector conector = terminal.getTtyConnector();
        if (conector == null || !conector.isConnected()) {
            escribirSalida("La sesión de terminal ya no está disponible.");
            return;
        }

        String comandoEscapado = comando.stream()
                .map(this::escaparArgumento)
                .collect(Collectors.joining(" "));
        String cambiarDirectorio = esWindows ? "cd /d " : "cd ";
        String linea = cambiarDirectorio + escaparArgumento(directorio.getAbsolutePath())
                + " && " + comandoEscapado + "\r";
        try {
            conector.write(linea);
        } catch (IOException ex) {
            escribirSalida("Error al ejecutar el programa: " + ex.getMessage());
        }
    }

    private String escaparArgumento(String argumento) {
        if (esWindows) return "\"" + argumento.replace("\"", "\\\"") + "\"";
        return "'" + argumento.replace("'", "'\\''") + "'";
    }

    public void cerrar() {
        terminal.close();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(terminal::requestFocusInWindow);
    }
}