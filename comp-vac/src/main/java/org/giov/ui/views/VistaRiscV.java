package org.giov.ui.views;

import org.giov.backend.riscv.simulador.SimuladorRiscV;
import rars.AssemblyException;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;
import java.util.concurrent.ExecutionException;

public final class VistaRiscV extends JPanel {

    private final SimuladorRiscV simulador = new SimuladorRiscV();
    private final JTextArea editor = new JTextArea();
    private final JTextArea contadorLineas = new JTextArea();
    private final JTextArea entrada = new JTextArea();
    private final JTextField entradaInteractiva = new JTextField();
    private final JTextArea salida = new JTextArea();
    private final JTextArea resultados = new JTextArea();
    private final StringBuilder historialConsola = new StringBuilder();
    private final JLabel estado = new JLabel("Listo para ensamblar");
    private final DefaultTableModel modeloInstrucciones = modeloNoEditable("PC", "Instrucción", "Código");
    private final DefaultTableModel modeloRegistros = modeloNoEditable("Registro", "Valor");
    private final DefaultTableModel modeloMemoria = modeloNoEditable("Dirección", "Palabra");
    private final JTable tablaInstrucciones = new JTable(modeloInstrucciones);
    private final JTable tablaRegistros = new JTable(modeloRegistros);
    private final JTable tablaMemoria = new JTable(modeloMemoria);
    private final JButton botonEnsamblar = new JButton("Ensamblar");
    private final JButton botonEjecutar = new JButton("Ejecutar");
    private final JButton botonPausar = new JButton("Pausar");
    private final JButton botonReiniciar = new JButton("Reiniciar");
    private final JButton botonPaso = new JButton("Paso a paso");
    private final JButton botonEnviar = new JButton("Enviar");
    private volatile boolean pausaSolicitada;
    private boolean ensamblado;
    private SimuladorRiscV.Estado ultimoEstado;
    private SwingWorker<Void, SimuladorRiscV.Estado> ejecucion;
    private Timer temporizadorSalida;
    private String ultimaSalidaPrograma = "";
    private List<SimuladorRiscV.Instruccion> instruccionesMostradas = List.of();

    public VistaRiscV() {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        add(crearControles(), BorderLayout.NORTH);

        JSplitPane editorEjecucion = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                crearEditor(), crearPanelEjecucion());
        configurarDivision(editorEjecucion, 0.32);

        JSplitPane areaCompleta = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                editorEjecucion, crearPanelInferior());
        configurarDivision(areaCompleta, 0.68);
        add(areaCompleta, BorderLayout.CENTER);
        add(estado, BorderLayout.SOUTH);
        configurarCambiosDeDocumento(editor, this::invalidarEnsamblado);
        configurarCambiosDeDocumento(entrada, this::invalidarEnsamblado);
        actualizarControles();
    }

    private JToolBar crearControles() {
        JToolBar controles = new JToolBar();
        controles.setFloatable(false);
        controles.add(new JLabel("Simulador RISC-V  "));
        controles.addSeparator();
        controles.add(botonEnsamblar);
        controles.add(botonEjecutar);
        controles.add(botonPausar);
        controles.add(botonReiniciar);
        controles.add(botonPaso);
        botonEnsamblar.addActionListener(evento -> ensamblarCodigo());
        botonEjecutar.addActionListener(evento -> ejecutar());
        botonPausar.addActionListener(evento -> pausar());
        botonReiniciar.addActionListener(evento -> reiniciar());
        botonPaso.addActionListener(evento -> ejecutarPaso());
        return controles;
    }

    private JComponent crearEditor() {
        editor.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        editor.setTabSize(4);
        editor.setText("# Escribe aquí el programa RISC-V\n");

        contadorLineas.setEditable(false);
        contadorLineas.setFocusable(false);
        contadorLineas.setLineWrap(false);
        contadorLineas.setFont(editor.getFont());
        contadorLineas.setForeground(UIManager.getColor("Label.disabledForeground"));
        contadorLineas.setBackground(editor.getBackground());
        contadorLineas.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
        configurarCambiosDeDocumento(editor, this::actualizarContadorLineas);
        actualizarContadorLineas();

        JScrollPane scroll = new JScrollPane(editor);
        scroll.setRowHeaderView(contadorLineas);
        return panelConTitulo("Editor ensamblador", scroll);
    }

    private void actualizarContadorLineas() {
        int cantidadLineas = editor.getLineCount();
        int digitos = Integer.toString(cantidadLineas).length();
        StringBuilder numeros = new StringBuilder();
        for (int linea = 1; linea <= cantidadLineas; linea++) {
            if (linea > 1) numeros.append('\n');
            numeros.append(String.format(java.util.Locale.ROOT, "%" + digitos + "d", linea));
        }
        contadorLineas.setText(numeros.toString());
        contadorLineas.setRows(cantidadLineas);
        contadorLineas.setColumns(digitos);
        contadorLineas.revalidate();
    }

    private JComponent crearPanelEjecucion() {
        tablaInstrucciones.setFillsViewportHeight(true);
        tablaInstrucciones.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        cargarRegistrosIniciales();

        JSplitPane instruccionesRegistros = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                panelConTitulo("Instrucciones", new JScrollPane(tablaInstrucciones)),
                panelConTitulo("Registros", new JScrollPane(tablaRegistros)));
        configurarDivision(instruccionesRegistros, 0.68);
        return instruccionesRegistros;
    }

    /**
     * Configura un divisor que conserva su proporción al redimensionar y fija
     * la posición inicial cuando el panel ya tiene un tamaño real. Sin esto,
     * los JSplitPane ocultos en la tarjeta RISC-V arrancaban con un divisor
     * calculado por tamaños preferidos (a veces en -1 o fuera de proporción).
     */
    private static void configurarDivision(JSplitPane split, double proporcion) {
        split.setResizeWeight(proporcion);
        split.setContinuousLayout(true);
        split.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent evento) {
                if (Boolean.TRUE.equals(split.getClientProperty("divisionInicialAplicada"))) return;
                int tamano = split.getOrientation() == JSplitPane.HORIZONTAL_SPLIT
                        ? split.getWidth() : split.getHeight();
                if (tamano <= split.getDividerSize()) return;
                split.putClientProperty("divisionInicialAplicada", Boolean.TRUE);
                split.setDividerLocation(proporcion);
            }
        });
    }

    private void cargarRegistrosIniciales() {
        for (int i = 0; i < 32; i++) {
            modeloRegistros.addRow(new Object[]{"x" + i, "0x00000000"});
        }
    }

    private JTabbedPane crearPanelInferior() {
        JTabbedPane panel = new JTabbedPane();
        tablaMemoria.setFillsViewportHeight(true);
        panel.addTab("Memoria", new JScrollPane(tablaMemoria));
        panel.addTab("Consola", crearPanelConsola());
        resultados.setEditable(false);
        resultados.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        panel.addTab("Resultados", new JScrollPane(resultados));
        return panel;
    }

    private JComponent crearPanelConsola() {
        entrada.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        salida.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        salida.setEditable(false);
        entradaInteractiva.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        entradaInteractiva.addActionListener(evento -> enviarEntrada());
        botonEnviar.addActionListener(evento -> enviarEntrada());
        JSplitPane consola = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                panelConTitulo("Entrada inicial (stdin)", new JScrollPane(entrada)),
                panelConTitulo("Salida", new JScrollPane(salida)));
        configurarDivision(consola, 0.4);
        JPanel controlesEntrada = new JPanel(new BorderLayout(4, 0));
        controlesEntrada.add(new JLabel("Entrada interactiva:"), BorderLayout.WEST);
        controlesEntrada.add(entradaInteractiva, BorderLayout.CENTER);
        controlesEntrada.add(botonEnviar, BorderLayout.EAST);
        JPanel panelConsola = new JPanel(new BorderLayout(4, 4));
        panelConsola.add(consola, BorderLayout.CENTER);
        panelConsola.add(controlesEntrada, BorderLayout.SOUTH);
        return panelConsola;
    }

    private JPanel panelConTitulo(String titulo, JComponent contenido) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder(titulo));
        panel.add(contenido, BorderLayout.CENTER);
        return panel;
    }

    private static DefaultTableModel modeloNoEditable(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int fila, int columna) {
                return false;
            }
        };
    }

    private void ensamblarCodigo() {
        if (ejecucion != null) return;
        limpiarHistorialConsola();
        try {
            SimuladorRiscV.Estado estadoInicial = simulador.ensamblar(editor.getText(), entrada.getText());
            ensamblado = true;
            actualizarEstado(estadoInicial);
        } catch (AssemblyException e) {
            ensamblado = false;
            limpiarTablas();
            salida.setText(e.errors().generateErrorAndWarningReport());
            resultados.setText("Error de ensamblado");
            estado.setText("No se pudo ensamblar el programa");
        } catch (RuntimeException e) {
            ensamblado = false;
            limpiarTablas();
            mostrarError("Error al ensamblar", e);
        }
        actualizarControles();
    }

    private void ejecutarPaso() {
        if (!ensamblado || ejecucion != null) return;
        iniciarEjecucion(false);
    }

    private void ejecutar() {
        if (!ensamblado || ejecucion != null || ultimoEstado == null || ultimoEstado.finalizado()) return;
        iniciarEjecucion(true);
    }

    private void iniciarEjecucion(boolean continua) {
        pausaSolicitada = false;
        ejecucion = new SwingWorker<>() {
            private SimuladorRiscV.Estado ultimo;

            @Override
            protected Void doInBackground() throws Exception {
                long ultimoEnvio = 0L;
                do {
                    ultimo = simulador.avanzar(continua ? 128 : 1);
                    long ahora = System.nanoTime();
                    if (!continua || ultimo.finalizado() || ultimo.breakpoint()
                            || ahora - ultimoEnvio >= 50_000_000L) {
                        publish(ultimo);
                        ultimoEnvio = ahora;
                    }
                } while (continua && !pausaSolicitada && !ultimo.finalizado() && !ultimo.breakpoint());
                return null;
            }

            @Override
            protected void process(List<SimuladorRiscV.Estado> estados) {
                if (!estados.isEmpty()) actualizarEstado(estados.getLast());
            }

            @Override
            protected void done() {
                try {
                    get();
                    if (ultimo != null) actualizarEstado(ultimo);
                    if (pausaSolicitada && ultimo != null && !ultimo.finalizado()) {
                        estado.setText("Ejecución pausada");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mostrarError("La ejecución fue interrumpida", e);
                } catch (ExecutionException e) {
                    Throwable causa = e.getCause() == null ? e : e.getCause();
                    mostrarError("Error durante la simulación", causa);
                } finally {
                    if (temporizadorSalida != null) {
                        temporizadorSalida.stop();
                        temporizadorSalida = null;
                    }
                    ejecucion = null;
                    actualizarControles();
                }
            }
        };
        actualizarControles();
        ejecucion.execute();
        temporizadorSalida = new Timer(100, evento -> actualizarSalida(simulador.obtenerSalidaActual()));
        temporizadorSalida.start();
    }

    private void pausar() {
        if (ejecucion == null) return;
        pausaSolicitada = true;
        botonPausar.setEnabled(false);
        estado.setText("Pausando ejecución...");
    }

    private void reiniciar() {
        if (!ensamblado || ejecucion != null) return;
        try {
            limpiarHistorialConsola();
            actualizarEstado(simulador.reiniciar());
        } catch (RuntimeException e) {
            mostrarError("No se pudo reiniciar", e);
        }
        actualizarControles();
    }

    private void actualizarEstado(SimuladorRiscV.Estado nuevoEstado) {
        ultimoEstado = nuevoEstado;
        List<SimuladorRiscV.Instruccion> instrucciones = nuevoEstado.instrucciones();
        if (instrucciones != instruccionesMostradas) {
            instruccionesMostradas = instrucciones;
            modeloInstrucciones.setRowCount(0);
            for (SimuladorRiscV.Instruccion instruccion : instrucciones) {
                modeloInstrucciones.addRow(new Object[]{formatoHex(instruccion.direccion()),
                        instruccion.instruccion(), instruccion.codigo()});
            }
        }
        int filaActual = -1;
        for (int i = 0; i < instrucciones.size(); i++) {
            if (instrucciones.get(i).direccion() == nuevoEstado.pc()) {
                filaActual = i;
                break;
            }
        }
        if (filaActual >= 0) {
            tablaInstrucciones.setRowSelectionInterval(filaActual, filaActual);
            tablaInstrucciones.scrollRectToVisible(tablaInstrucciones.getCellRect(filaActual, 0, true));
        } else {
            tablaInstrucciones.clearSelection();
        }

        List<SimuladorRiscV.Registro> registros = nuevoEstado.registros();
        if (modeloRegistros.getRowCount() != registros.size()) {
            modeloRegistros.setRowCount(0);
            for (SimuladorRiscV.Registro registro : registros) {
                modeloRegistros.addRow(new Object[]{registro.nombre(), registro.valor()});
            }
        } else {
            for (int i = 0; i < registros.size(); i++) {
                SimuladorRiscV.Registro registro = registros.get(i);
                if (!registro.nombre().equals(modeloRegistros.getValueAt(i, 0))) {
                    modeloRegistros.setValueAt(registro.nombre(), i, 0);
                }
                if (!registro.valor().equals(modeloRegistros.getValueAt(i, 1))) {
                    modeloRegistros.setValueAt(registro.valor(), i, 1);
                }
            }
        }

        List<SimuladorRiscV.CeldaMemoria> memoria = nuevoEstado.memoria();
        if (modeloMemoria.getRowCount() != memoria.size()) {
            modeloMemoria.setRowCount(0);
            for (SimuladorRiscV.CeldaMemoria celda : memoria) {
                modeloMemoria.addRow(new Object[]{celda.direccion(), celda.valor()});
            }
        } else {
            for (int i = 0; i < memoria.size(); i++) {
                SimuladorRiscV.CeldaMemoria celda = memoria.get(i);
                if (!celda.direccion().equals(modeloMemoria.getValueAt(i, 0))) {
                    modeloMemoria.setValueAt(celda.direccion(), i, 0);
                }
                if (!celda.valor().equals(modeloMemoria.getValueAt(i, 1))) {
                    modeloMemoria.setValueAt(celda.valor(), i, 1);
                }
            }
        }
        actualizarSalida(nuevoEstado.salida());
        resultados.setText("Estado: " + nuevoEstado.mensaje()
                + "\nPC: " + formatoHex(nuevoEstado.pc())
                + "\nCódigo de salida: " + nuevoEstado.codigoSalida());
        estado.setText(nuevoEstado.mensaje());
    }

    private void actualizarSalida(String salidaPrograma) {
        if (salidaPrograma.equals(ultimaSalidaPrograma)) return;
        if (salidaPrograma.startsWith(ultimaSalidaPrograma)) {
            historialConsola.append(salidaPrograma.substring(ultimaSalidaPrograma.length()));
        } else {
            historialConsola.setLength(0);
            historialConsola.append(salidaPrograma);
        }
        ultimaSalidaPrograma = salidaPrograma;
        salida.setText(historialConsola.toString());
        salida.setCaretPosition(salida.getDocument().getLength());
    }

    private void invalidarEnsamblado() {
        if (!ensamblado) return;
        ensamblado = false;
        ultimoEstado = null;
        limpiarTablas();
        limpiarHistorialConsola();
        salida.setText("");
        resultados.setText("");
        estado.setText("El código cambió; vuelve a ensamblarlo");
        actualizarControles();
    }

    private void limpiarTablas() {
        modeloInstrucciones.setRowCount(0);
        instruccionesMostradas = List.of();
        modeloMemoria.setRowCount(0);
        modeloRegistros.setRowCount(0);
        cargarRegistrosIniciales();
    }

    private void mostrarError(String titulo, Throwable error) {
        String mensaje = error.getMessage();
        salida.setText(titulo + ": " + (mensaje == null ? error.getClass().getSimpleName() : mensaje));
        estado.setText(titulo);
    }

    private void actualizarControles() {
        boolean ejecutando = ejecucion != null;
        botonEnsamblar.setEnabled(!ejecutando);
        botonEjecutar.setEnabled(ensamblado && !ejecutando
                && ultimoEstado != null && !ultimoEstado.finalizado());
        botonPausar.setEnabled(ejecutando && !pausaSolicitada);
        botonReiniciar.setEnabled(ensamblado && !ejecutando);
        botonPaso.setEnabled(ensamblado && !ejecutando
                && ultimoEstado != null && !ultimoEstado.finalizado());
        entrada.setEnabled(!ejecutando);
        boolean entradaDisponible = ensamblado && ultimoEstado != null && !ultimoEstado.finalizado();
        entradaInteractiva.setEnabled(entradaDisponible);
        botonEnviar.setEnabled(entradaDisponible);
    }

    private void enviarEntrada() {
        if (!ensamblado || ultimoEstado == null || ultimoEstado.finalizado()) return;
        String texto = entradaInteractiva.getText();
        try {
            actualizarSalida(simulador.obtenerSalidaActual());
            simulador.enviarEntrada(texto + System.lineSeparator());
            historialConsola.append(texto).append(System.lineSeparator());
            salida.setText(historialConsola.toString());
            salida.setCaretPosition(salida.getDocument().getLength());
            entradaInteractiva.setText("");
            estado.setText("Entrada enviada al programa");
        } catch (RuntimeException e) {
            mostrarError("No se pudo enviar la entrada", e);
        }
    }

    private void limpiarHistorialConsola() {
        historialConsola.setLength(0);
        ultimaSalidaPrograma = "";
        salida.setText("");
    }

    private static void configurarCambiosDeDocumento(JTextArea area, Runnable cambio) {
        area.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent evento) {
                cambio.run();
            }

            @Override
            public void removeUpdate(DocumentEvent evento) {
                cambio.run();
            }

            @Override
            public void changedUpdate(DocumentEvent evento) {
                cambio.run();
            }
        });
    }

    public void setCodigoRiscV(String codigo) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> setCodigoRiscV(codigo));
            return;
        }
        editor.setText(codigo == null ? "" : codigo);
        editor.setCaretPosition(0);
    }

    JTextArea getEditor() {
        return editor;
    }

    JTable getTablaRegistros() {
        return tablaRegistros;
    }

    JButton getBotonEjecutar() {
        return botonEjecutar;
    }

    JButton getBotonPausar() {
        return botonPausar;
    }

    JTextField getEntradaInteractiva() {
        return entradaInteractiva;
    }

    JButton getBotonEnviar() {
        return botonEnviar;
    }

    String getEstado() {
        return estado.getText();
    }

    private static String formatoHex(int valor) {
        return String.format(java.util.Locale.ROOT, "0x%08X", valor);
    }
}