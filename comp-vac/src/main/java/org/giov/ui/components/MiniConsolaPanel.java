package org.giov.ui.components;

import javax.swing.*;
import java.awt.*;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;

public class MiniConsolaPanel extends JPanel {

    private final JTextArea areaHistorial;
    private final JTextField campoEntrada;
    private final JLabel etiquetaPrompt;

    private File directorioActual;
    private final File homeDir;
    private final String usuario;
    private final boolean esWindows;
    private volatile Process procesoActivo;
    private volatile BufferedWriter entradaProceso;

    public MiniConsolaPanel() {
        super(new BorderLayout());

        esWindows = System.getProperty("os.name").toLowerCase().contains("win");
        usuario = System.getProperty("user.name");
        homeDir = new File(System.getProperty("user.home"));
        directorioActual = new File(System.getProperty("user.dir"));

        // --- Historial (solo salida) ---
        areaHistorial = new JTextArea();
        areaHistorial.setEditable(false);
        areaHistorial.setFont(new Font("Monospaced", Font.PLAIN, 13));
//        areaHistorial.setBackground(new Color(30, 30, 30));
//        areaHistorial.setForeground(new Color(220, 220, 220));
        areaHistorial.setCaretColor(Color.WHITE);
        JScrollPane scroll = new JScrollPane(areaHistorial);

        // --- Línea de entrada: prompt + campo ---
        etiquetaPrompt = new JLabel();
        etiquetaPrompt.setFont(new Font("Monospaced", Font.BOLD, 13));
        etiquetaPrompt.setForeground(new Color(2, 221, 249));
        etiquetaPrompt.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 5));

        campoEntrada = new JTextField();
        campoEntrada.setFont(new Font("Monospaced", Font.PLAIN, 13));
        campoEntrada.setBackground(new Color(71, 85, 105));
        campoEntrada.setForeground(new Color(220, 220, 220));
        campoEntrada.setCaretColor(Color.WHITE);
        campoEntrada.setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));

        JPanel panelEntrada = new JPanel(new BorderLayout());
        panelEntrada.setBackground(new Color(71, 85, 105));
        panelEntrada.add(etiquetaPrompt, BorderLayout.WEST);
        panelEntrada.add(campoEntrada, BorderLayout.CENTER);

        add(scroll, BorderLayout.CENTER);
        add(panelEntrada, BorderLayout.SOUTH);

        // Acción al pulsar Enter
        campoEntrada.addActionListener(e -> ejecutarComando());

        // Bienvenida
        append("MiniConsola lista. Directorio inicial: " + directorioActual.getAbsolutePath());

        actualizarPrompt();
    }

    /**
     * Actualiza la etiqueta del prompt con formato usuario:~/ruta$
     */
    private void actualizarPrompt() {
        String simbolo = esWindows ? ">" : "$";
        etiquetaPrompt.setText(usuario + ":" + rutaCorta() + simbolo + " ");
    }

    /**
     * Devuelve la ruta actual sustituyendo home por "~"
     */
    private String rutaCorta() {
        String ruta = directorioActual.getAbsolutePath();
        String home = homeDir.getAbsolutePath();
        if (ruta.equals(home)) {
            return "~";
        }
        if (ruta.startsWith(home)) {
            return "~" + ruta.substring(home.length());
        }
        return ruta;
    }

    public void limpiar() {
        areaHistorial.setText("");
    }

    private void ejecutarComando() {
        String linea = campoEntrada.getText().trim();
        campoEntrada.setText("");

        // Eco del comando con el prompt
        append(etiquetaPrompt.getText() + linea);

        if (enviarEntradaProceso(linea)) {
            return;
        }

        if (linea.isEmpty()) {
            return;
        }

        // --- Comandos internos: cd, pwd ---
        if (linea.equals("cd") || linea.startsWith("cd ")) {
            manejarCd(linea);
            actualizarPrompt();
            return;
        }
        if (linea.equals("pwd")) {
            append(directorioActual.getAbsolutePath());
            return;
        }
        if (linea.equals("clear") || linea.equals("cls")) {
            areaHistorial.setText("");
            return;
        }

        // --- Resto: ProcessBuilder ---
        try {
            String[] cmdArray = esWindows
                    ? new String[]{"cmd.exe", "/c", linea}
                    : new String[]{"/bin/sh", "-c", linea};

            ProcessBuilder pb = new ProcessBuilder(cmdArray);
            pb.directory(directorioActual);
            pb.redirectErrorStream(true);

            Process p = pb.start();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String salida;
                while ((salida = reader.readLine()) != null) {
                    append(salida);
                }
            }
            int code = p.waitFor();
            if (code != 0) {
                append("[exit code: " + code + "]");
            }
        } catch (Exception ex) {
            append("Error: " + ex.getMessage());
        }

        // Scroll al final
        areaHistorial.setCaretPosition(areaHistorial.getDocument().getLength());
    }

    /**
     * Maneja cd con soporte para ~, ..., rutas absolutas y relativas
     */
    private void manejarCd(String linea) {
        String destino = linea.length() > 3 ? linea.substring(3).trim() : "";

        if (destino.isEmpty()) {
            // cd sin argumentos -> home
            directorioActual = homeDir;
            return;
        }
        // Reemplazar ~ por home
        if (destino.equals("~")) {
            directorioActual = homeDir;
            return;
        }
        if (destino.startsWith("~/")) {
            destino = homeDir.getAbsolutePath() + destino.substring(1);
        }

        File candidato = new File(destino);
        if (!candidato.isAbsolute()) {
            candidato = new File(directorioActual, destino);
        }
        candidato = candidato.toPath().normalize().toFile().getAbsoluteFile();

        if (candidato.isDirectory()) {
            directorioActual = candidato;
        } else {
            append("cd: no existe el directorio: " + destino);
        }
    }

    private void append(String texto) {
        areaHistorial.append(texto + "\n");
    }

    public void escribirSalida(String texto) {
        SwingUtilities.invokeLater(() -> {
            append(texto);
            areaHistorial.setCaretPosition(areaHistorial.getDocument().getLength());
        });
    }

    public void ejecutarProceso(List<String> comando, File directorio) {
        Process actual = procesoActivo;
        if (actual != null && actual.isAlive()) {
            escribirSalida("Ya hay un proceso en ejecución en la terminal.");
            return;
        }

        Thread hilo = new Thread(() -> {
            Process proceso = null;
            BufferedWriter entrada = null;
            try {
                proceso = new ProcessBuilder(comando)
                        .directory(directorio)
                        .redirectErrorStream(true)
                        .start();
                entrada = new BufferedWriter(new OutputStreamWriter(proceso.getOutputStream(), StandardCharsets.UTF_8));
                entradaProceso = entrada;
                procesoActivo = proceso;
                try (BufferedReader lector = new BufferedReader(
                        new InputStreamReader(proceso.getInputStream(), StandardCharsets.UTF_8))) {
                    String linea;
                    while ((linea = lector.readLine()) != null) escribirSalida(linea);
                }
                int codigoSalida = proceso.waitFor();
                if (codigoSalida != 0) escribirSalida("[exit code: " + codigoSalida + "]");
            } catch (IOException ex) {
                escribirSalida("Error al ejecutar el programa: " + ex.getMessage());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                escribirSalida("La ejecución del programa fue interrumpida.");
            } finally {
                if (procesoActivo == proceso) {
                    procesoActivo = null;
                    entradaProceso = null;
                }
                if (entrada != null) {
                    try {
                        entrada.close();
                    } catch (IOException ignored) {
                    }
                }
            }
        }, "ejecucion-programa-c");
        hilo.setDaemon(true);
        hilo.start();
    }

    private boolean enviarEntradaProceso(String linea) {
        Process proceso = procesoActivo;
        BufferedWriter entrada = entradaProceso;
        if (proceso == null || !proceso.isAlive() || entrada == null) return false;
        try {
            entrada.write(linea);
            entrada.newLine();
            entrada.flush();
        } catch (IOException ex) {
            escribirSalida("No se pudo enviar la entrada al programa: " + ex.getMessage());
        }
        return true;
    }

    /**
     * Enfoca el campo de entrada al mostrarse
     */
    @Override
    public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(campoEntrada::requestFocusInWindow);
    }
}