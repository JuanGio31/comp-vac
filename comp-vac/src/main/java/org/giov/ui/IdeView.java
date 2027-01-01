package org.giov.ui;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import org.giov.api.EditorComponent;
import org.giov.api.IdeContext;
import org.giov.app.Controlador;
import org.giov.app.ResultadoAnalisis;
import org.giov.components.BottomDockPanel;
import org.giov.components.StatusBar;
import org.giov.layout.IdeLayoutBuilder;
import org.giov.ui.components.*;
import org.giov.ui.views.PanelVistas;
import org.giov.ui.views.VistaRiscV;
import org.giov.util.ArchivoC;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeCellRenderer;
import javax.swing.tree.TreePath;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public class IdeView {

    private final Controlador controlador;
    private final IdeContext context = new IdeContext();
    private final EditorTabbedPane editores;
    private final ExploradorArchivosPanel explorador;
    private final TablaTiposPanel panelTipos = new TablaTiposPanel();
    private final TablaSimbolosPanel panelSimbolos = new TablaSimbolosPanel();
    private final TablaCuadruplasPanel panelCuadruplas = new TablaCuadruplasPanel();
    private final TablaErroresReport tablaErrores = new TablaErroresReport(context);
    private final JFrame frame;
    private final BottomDockPanel panelInferior = new BottomDockPanel();
    private final MiniConsolaPanel terminal = new MiniConsolaPanel();
    private final VistaRiscV vistaRiscV;
    private final PanelNotificaciones notificaciones = new PanelNotificaciones();
    private Path raizProyecto = Path.of(".").toAbsolutePath();
    private final PanelCode c3d = new PanelCode();
    private final PanelCodigoRiscV codigoRiscV = new PanelCodigoRiscV();
    private ResultadoAnalisis ultimoResultado;
    private JSplitPane splitExplorador;
    private JSplitPane splitInferior;
    private JButton botonExplorador;
    private JButton botonPanelInferior;
    private boolean exploradorVisible = true;
    private boolean panelInferiorExpandido = false;
    private int divisorExplorador = -1;
    private int alturaInferiorAntesDeExpandir = -1;

    public IdeView(Controlador controlador) {
        this.controlador = controlador;
        vistaRiscV = new VistaRiscV();
        editores = new EditorTabbedPane(context);
        StatusBar barraEstado = new StatusBar(context);

        // se ejecuta después del listener interno de EditorTabbedPane,
        // por lo que el editor ya existe cuando instalamos el resaltado
        context.addFileOpenListener(path -> {
            EditorComponent editor = editores.openFile(path);
            SwingUtilities.invokeLater(() -> instalarResaltado(editor));
        });

        explorador = new ExploradorArchivosPanel(context);
        instalarIconosArchivos(explorador);
        explorador.setRoot(raizProyecto);
        explorador.collapseAll();
        explorador.setAutoExpand(true);

        Icon iconoReporte = crearIcono("icons/report.svg", 20, 20, BotonesEstilo.TEXTO_CORAL);
        Icon iconoTerminal = crearIcono("icons/console.svg", 20, 20, BotonesEstilo.TEXTO_NEUTRO);
        Icon iconoTipos = crearIcono("icons/tipos.svg", 20, 20, new Color(0x3D7CC9));
        Icon iconoSimbolos = crearIcono("icons/simbolos.svg", 20, 20, new Color(0x8A63B8));
        Icon iconoCuadruplas = new FlatSVGIcon("icons/cuadrupla.svg", 20, 20);
        Icon iconoCode = new FlatSVGIcon("icons/code.svg", 20, 20);
        Icon iconoRiscV = new FlatSVGIcon("icons/riscv.svg", 20, 20);

        panelInferior.addPanel("terminal", "Terminal", iconoTerminal, terminal);
        panelInferior.addPanel("errores", "Reporte", iconoReporte, tablaErrores);
        panelInferior.addPanel("tipos", "Tabla de Tipos", iconoTipos, panelTipos);
        panelInferior.addPanel("símbolos", "Tabla de Símbolos", iconoSimbolos, panelSimbolos);
        panelInferior.addPanel("cuádruplas", "Cuádruplas", iconoCuadruplas, panelCuadruplas);
        panelInferior.addPanel("código intermedio", "Código Intermedio", iconoCode, c3d);
        panelInferior.addPanel("riscv", "RISC-V", iconoRiscV, codigoRiscV);
        frame = new IdeLayoutBuilder("Code IDE")
                .toolBar(crearToolBar())
                .explorer(explorador)
                .editors(editores)
                .bottom(panelInferior)
                .statusBar(barraEstado)
                .build();
        splitExplorador = buscarSplitConComponente(frame.getContentPane(), explorador);
        splitInferior = buscarSplitConComponente(frame.getContentPane(), panelInferior);
        frame.getContentPane().add(notificaciones, BorderLayout.EAST);
        frame.setContentPane(new PanelVistas(frame.getContentPane(), vistaRiscV));
        instalarAtajosDeTeclado();
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                terminal.cerrar();
            }
        });
    }

    private void instalarIconosArchivos(Component componente) {
        if (componente instanceof JTree tree) {
            TreeCellRenderer rendererOriginal = tree.getCellRenderer();
            tree.setCellRenderer((arbol, valor, seleccionado, expandido, hoja, fila, tieneFoco) -> {
                Component celda = rendererOriginal.getTreeCellRendererComponent(arbol, valor, seleccionado, expandido, hoja, fila, tieneFoco);
                if (celda instanceof JLabel etiqueta) {
                    if (fila == 0) {
                        etiqueta.setIcon(expandido ? iconoRaizAbierta : iconoRaiz);
                    } else if (valor instanceof DefaultMutableTreeNode nodo && nodo.getUserObject() instanceof File archivo) {
                        Icon icono = archivo.isDirectory()
                                ? (expandido ? iconoCarpetaAbierta : iconoCarpeta)
                                : iconoArchivo(archivo);
                        if (icono != null) etiqueta.setIcon(icono);
                    }
                }
                return celda;
            });
            instalarMenuContextual(tree);
            return;
        }
        if (componente instanceof Container contenedor) {
            for (Component hijo : contenedor.getComponents()) {
                instalarIconosArchivos(hijo);
            }
        }
    }

    private void instalarMenuContextual(JTree tree) {
        tree.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evento) {
                mostrarMenuContextual(evento);
            }

            @Override
            public void mouseReleased(MouseEvent evento) {
                mostrarMenuContextual(evento);
            }

            private void mostrarMenuContextual(MouseEvent evento) {
                if (!evento.isPopupTrigger()) return;
                TreePath ruta = tree.getPathForLocation(evento.getX(), evento.getY());
                if (ruta == null || !(ruta.getLastPathComponent() instanceof DefaultMutableTreeNode nodo)) return;

                Path carpeta;
                if (ruta.getPathCount() == 1) {
                    carpeta = raizProyecto;
                } else if (nodo.getUserObject() instanceof File archivo && archivo.isDirectory()) {
                    carpeta = archivo.toPath();
                } else {
                    return;
                }
                if (!Files.isDirectory(carpeta)) return;

                tree.setSelectionPath(ruta);
                JPopupMenu menu = new JPopupMenu();
                JMenuItem nuevoArchivo = new JMenuItem("Nuevo archivo...");
                nuevoArchivo.addActionListener(e -> crearArchivo(carpeta));
                menu.add(nuevoArchivo);
                menu.show(tree, evento.getX(), evento.getY());
            }
        });
    }

    private void crearArchivo(Path carpeta) {
        String nombre = JOptionPane.showInputDialog(frame, "Nombre del archivo:", "Nuevo archivo",
                JOptionPane.QUESTION_MESSAGE);
        if (nombre == null) return;

        try {
            Path archivo = CreadorArchivo.crear(carpeta, nombre);
            explorador.refresh();
            abrir(archivo);
            context.statusChanged("Archivo creado: " + archivo);
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            JOptionPane.showMessageDialog(frame, "No se pudo crear el archivo: " + e.getMessage(),
                    "Error al crear archivo", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void instalarResaltado(EditorComponent editor) {
        if (!(editor instanceof JComponent component)) return;
        for (Component c : component.getComponents()) {
            if (c instanceof JScrollPane scroll
                    && scroll.getViewport().getView() instanceof
                    JTextPane pane) {
                ResaltadorSintaxis.instalar(pane, editor.getFilePath());
            }
        }
    }

    private Icon iconoArchivo(File archivo) {
        String nombre = archivo.getName();
        int punto = nombre.lastIndexOf('.');
        if (punto < 0) return null;
        return switch (nombre.substring(punto).toLowerCase(Locale.ROOT)) {
            case ".pig" -> iconoPig;
            case ".y" -> iconoYlang;
            case ".z" -> iconoZetariano;
            default -> null;
        };
    }

    private JToolBar crearToolBar() {
        JToolBar barra = new JToolBar();
        barra.setFloatable(false);

        JButton abrir = BotonesEstilo.crear("Abrir", BotonesEstilo.PASTEL_NEUTRO, BotonesEstilo.TEXTO_NEUTRO);
        configurarBotonToolbar(abrir, "icons/open.svg", 96);
        abrir.setToolTipText("Abre un archivo desde disco");
        abrir.addActionListener(e -> abrirArchivo());

        JButton guardar = BotonesEstilo.crear("Guardar", BotonesEstilo.PASTEL_AMBAR, BotonesEstilo.TEXTO_AMBAR);
        configurarBotonToolbar(guardar, "icons/save.svg", 104);
        guardar.setToolTipText("Guarda el archivo activo en disco (Ctrl+S)");
        guardar.addActionListener(e -> guardar());

        JButton analizar = BotonesEstilo.crear("Analizar", BotonesEstilo.PASTEL_VERDE, BotonesEstilo.TEXTO_VERDE);
        configurarBotonToolbar(analizar, "icons/play.svg", 112);
        analizar.setToolTipText("Analiza el proyecto y genera IR, C y RISC-V");
        analizar.addActionListener(e -> recolectar(analizar));

        JButton runC = BotonesEstilo.crear("Run C", BotonesEstilo.PASTEL_NEUTRO, BotonesEstilo.TEXTO_NEUTRO);
        configurarBotonToolbar(runC, "icons/c.svg", 100);
        runC.setToolTipText("Compila y ejecuta el código C generado");
        runC.addActionListener(e -> ejecutarC(runC));

        JButton limpiar = BotonesEstilo.crear("Limpiar", BotonesEstilo.PASTEL_CORAL, BotonesEstilo.TEXTO_CORAL);
        configurarBotonToolbar(limpiar, "icons/clear.svg", 100);
        limpiar.setToolTipText("Limpia la salida de la terminal");
        limpiar.addActionListener(e -> terminal.limpiar());

        botonExplorador = BotonesEstilo.crear("Ocultar árbol", BotonesEstilo.PASTEL_NEUTRO, BotonesEstilo.TEXTO_NEUTRO);
        configurarBotonToolbar(botonExplorador, "icons/sidebar.svg", 120);
        botonExplorador.setToolTipText("Ocultar el árbol de directorios");
        botonExplorador.addActionListener(e -> alternarExplorador());

        botonPanelInferior = BotonesEstilo.crear("Expandir panel", BotonesEstilo.PASTEL_NEUTRO, BotonesEstilo.TEXTO_NEUTRO);
        configurarBotonToolbar(botonPanelInferior, "icons/panel-bottom.svg", 126);
        botonPanelInferior.setToolTipText("Expandir el panel inferior");
        botonPanelInferior.addActionListener(e -> alternarPanelInferior());

        barra.add(abrir);
        barra.add(guardar);
        barra.addSeparator();
        barra.add(analizar);
        barra.add(runC);
        barra.addSeparator();
        barra.add(limpiar);
        barra.add(Box.createHorizontalGlue());
        barra.addSeparator();
        barra.add(botonExplorador);
        barra.add(botonPanelInferior);
        return barra;
    }

    private static JSplitPane buscarSplitConComponente(Container raiz, Component componente) {
        for (Component hijo : raiz.getComponents()) {
            if (hijo instanceof JSplitPane split
                    && (split.getLeftComponent() == componente || split.getRightComponent() == componente)) {
                return split;
            }
            if (hijo instanceof Container contenedor) {
                JSplitPane encontrado = buscarSplitConComponente(contenedor, componente);
                if (encontrado != null) return encontrado;
            }
        }
        return null;
    }

    private void alternarExplorador() {
        if (splitExplorador == null) return;
        if (exploradorVisible) {
            int ubicacion = splitExplorador.getDividerLocation();
            if (ubicacion > 0) divisorExplorador = ubicacion;
            splitExplorador.setDividerLocation(0);
            explorador.setVisible(false);
            exploradorVisible = false;
            botonExplorador.setText("Mostrar árbol");
            botonExplorador.setToolTipText("Mostrar el árbol de directorios");
        } else {
            explorador.setVisible(true);
            int destino = divisorExplorador;
            if (destino <= 0) {
                destino = (int) Math.round(splitExplorador.getWidth() * 0.22);
            }
            splitExplorador.setDividerLocation(destino);
            exploradorVisible = true;
            botonExplorador.setText("Ocultar árbol");
            botonExplorador.setToolTipText("Ocultar el árbol de directorios");
        }
        splitExplorador.revalidate();
        splitExplorador.repaint();
    }

    private void alternarPanelInferior() {
        if (splitInferior == null) return;
        int total = splitInferior.getHeight();
        if (!panelInferiorExpandido) {
            int altura = panelInferior.getHeight();
            if (altura <= 0 && total > 0) {
                int ubicacion = splitInferior.getDividerLocation();
                if (ubicacion >= 0) {
                    altura = Math.max(1, total - splitInferior.getDividerSize() - ubicacion);
                }
            }
            if (altura > 0) alturaInferiorAntesDeExpandir = altura;
            splitInferior.setDividerLocation(0);
            panelInferiorExpandido = true;
            botonPanelInferior.setText("Restaurar panel");
            botonPanelInferior.setToolTipText("Restaurar la altura anterior del panel inferior");
        } else {
            int destino;
            if (alturaInferiorAntesDeExpandir > 0 && total > 0) {
                destino = Math.max(0, total - splitInferior.getDividerSize() - alturaInferiorAntesDeExpandir);
            } else {
                destino = (int) Math.round(total * 0.72);
            }
            splitInferior.setDividerLocation(destino);
            panelInferiorExpandido = false;
            botonPanelInferior.setText("Expandir panel");
            botonPanelInferior.setToolTipText("Expandir el panel inferior");
        }
        splitInferior.revalidate();
        splitInferior.repaint();
    }

    private void configurarBotonToolbar(JButton boton, String rutaIcono, int ancho) {
        Color colorIcono = switch (rutaIcono) {
            case "icons/play.svg" -> BotonesEstilo.TEXTO_VERDE;
            case "icons/save.svg" -> BotonesEstilo.TEXTO_AMBAR;
            case "icons/clear.svg" -> BotonesEstilo.TEXTO_CORAL;
            default -> BotonesEstilo.TEXTO_NEUTRO;
        };
        boton.setIcon(crearIcono(rutaIcono, 16, 16, colorIcono));
        boton.setIconTextGap(6);
        Dimension tamano = new Dimension(ancho, 34);
        boton.setPreferredSize(tamano);
        boton.setMinimumSize(tamano);
        boton.setMaximumSize(tamano);
    }

    private static FlatSVGIcon crearIcono(String ruta, int ancho, int alto, Color color) {
        FlatSVGIcon.ColorFilter filtro = new FlatSVGIcon.ColorFilter(colorOriginal ->
                new Color(color.getRed(), color.getGreen(), color.getBlue(), colorOriginal.getAlpha()));
        return new FlatSVGIcon(ruta, ancho, alto).setColorFilter(filtro);
    }

    /** Registra el atajo de guardado (Ctrl+S o Cmd+S en macOS) en toda la ventana. */
    private void instalarAtajosDeTeclado() {
        KeyStroke atajo = KeyStroke.getKeyStroke(
                KeyEvent.VK_S, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        JRootPane root = frame.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(atajo, "guardarArchivo");
        root.getActionMap().put("guardarArchivo", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evento) {
                guardar();
            }
        });
    }

    private void guardar() {
        EditorComponent editor = editores.getActivateEditor();

        if (editor == null || editor.getFilePath() == null) {
            notificarAdvertencia("El archivo activo no tiene ruta asignada");
            return;
        }

        Path ruta = Path.of(editor.getFilePath());

        try {
            Files.writeString(ruta, editor.getText(), StandardCharsets.UTF_8);
            notificarExito(ruta);
        } catch (IOException e) {
            notificarError(e);
        }
    }

    private void notificarAdvertencia(String mensaje) {
        context.statusChanged(mensaje);
        notificaciones.notificar(
                PanelNotificaciones.Tipo.ADVERTENCIA,
                "Guardar",
                mensaje
        );
    }

    private void notificarExito(Path ruta) {
        context.statusChanged("Guardado: " + ruta);
        notificaciones.notificar(
                PanelNotificaciones.Tipo.EXITO,
                "Archivo guardado",
                ruta.getFileName().toString()
        );
    }

    private void notificarError(IOException e) {
        String mensaje = e.getMessage();

        context.statusChanged("No se pudo guardar: " + mensaje);
        notificaciones.notificar(
                PanelNotificaciones.Tipo.ERROR,
                "Error al guardar",
                mensaje
        );
    }

    private void ejecutarC(JButton boton) {
        Path ruta = rutaParaAnalizar();
        if (ruta == null) {
            context.statusChanged("No hay una ruta de proyecto para compilar.");
            notificaciones.notificar(PanelNotificaciones.Tipo.ADVERTENCIA,
                    "Run C", "No hay una ruta de proyecto para compilar.");
            return;
        }
        if (ultimoResultado == null) {
            context.statusChanged("Primero analiza el proyecto.");
            notificaciones.notificar(PanelNotificaciones.Tipo.ADVERTENCIA,
                    "Run C", "Primero ejecuta Analizar para generar el código C.");
            return;
        }
        if (!ultimoResultado.errores().isEmpty()) {
            context.statusChanged("No se generó C porque el análisis encontró errores.");
            notificaciones.notificar(PanelNotificaciones.Tipo.ERROR,
                    "Run C", "Corrige los errores del análisis antes de ejecutar C.");
            return;
        }

        String codigoC = ultimoResultado.salidaC();
        boton.setEnabled(false);
        terminal.escribirSalida("Compilando el código C generado...");
        new SwingWorker<Void, Void>() {
            private Path archivoC;
            private Path ejecutable;
            private String salidaCompilacion = "";

            @Override
            protected Void doInBackground() throws Exception {
                Path directorioSalida = ruta.toAbsolutePath().resolve("target").resolve("generated-c");
                archivoC = ArchivoC.crearArchivo(codigoC, directorioSalida);
                String sufijoEjecutable = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")
                        ? ".exe" : "";
                ejecutable = directorioSalida.resolve("programa_generado" + sufijoEjecutable);

                ResultadoProceso compilacion = ejecutarProceso(
                        List.of("gcc", archivoC.toString(), "-o", ejecutable.toString()), directorioSalida);
                salidaCompilacion = compilacion.salida();
                if (compilacion.codigoSalida() != 0) {
                    throw new IOException("gcc terminó con código " + compilacion.codigoSalida());
                }
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    terminal.escribirSalida("Archivo C generado: " + archivoC);
                    if (!salidaCompilacion.isBlank()) terminal.escribirSalida(salidaCompilacion.stripTrailing());
                    terminal.escribirSalida("Compilación exitosa. Ejecutando el programa...");
                    terminal.ejecutarProceso(List.of(ejecutable.toString()), ejecutable.getParent().toFile());
                    context.statusChanged("Programa C ejecutándose");
                    notificaciones.notificar(PanelNotificaciones.Tipo.EXITO,
                            "Compilación exitosa", "Ejecutando programa C.");
                } catch (Exception ex) {
                    if (!salidaCompilacion.isBlank()) terminal.escribirSalida(salidaCompilacion.stripTrailing());
                    Throwable causa = ex.getCause() != null ? ex.getCause() : ex;
                    terminal.escribirSalida("Error al compilar o ejecutar C: " + causa.getMessage());
                    context.statusChanged("Error al compilar el código C");
                    notificaciones.notificar(PanelNotificaciones.Tipo.ERROR,
                            "Error de compilación", causa.getMessage());
                } finally {
                    boton.setEnabled(true);
                }
            }
        }.execute();
    }

    private static ResultadoProceso ejecutarProceso(List<String> comando, Path directorio)
            throws IOException, InterruptedException {
        Process proceso = new ProcessBuilder(comando)
                .directory(directorio.toFile())
                .redirectErrorStream(true)
                .start();
        StringBuilder salida = new StringBuilder();
        try (BufferedReader lector = new BufferedReader(
                new InputStreamReader(proceso.getInputStream(), StandardCharsets.UTF_8))) {
            String linea;
            while ((linea = lector.readLine()) != null) {
                salida.append(linea).append(System.lineSeparator());
            }
        }
        return new ResultadoProceso(proceso.waitFor(), salida.toString());
    }

    private record ResultadoProceso(int codigoSalida, String salida) {
    }

    private void abrirArchivo() {
        JFileChooser selector = new JFileChooser(Path.of(".").toAbsolutePath().toFile());
        selector.setDialogTitle("Abrir archivo o Proyecto");
        selector.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
        selector.setFileFilter(new FileNameExtensionFilter("PigLatin (*.pig)", "pig", "y", "z"));
        if (selector.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;

        Path ruta = selector.getSelectedFile().toPath();
        if (Files.isDirectory(ruta)) {
            raizProyecto = ruta.toAbsolutePath();
            explorador.setRoot(ruta);
            context.statusChanged("Explorador: " + ruta);

        } else {
            abrir(ruta);
        }
    }

    public void abrir(Path archivo) {
        if (archivo == null) return;
        if (Files.isDirectory(archivo)) {
            raizProyecto = archivo.toAbsolutePath().normalize();
            explorador.setRoot(raizProyecto);
            context.statusChanged("Explorador: " + raizProyecto);
        } else {
            context.fileOpened(archivo);
        }
    }

    private Path rutaParaAnalizar() {
        Path seleccionado = explorador.getSelectedPath();
        if (seleccionado != null) {
            return Files.isDirectory(seleccionado) ? seleccionado : seleccionado.getParent();
        }
        EditorComponent editor = editores.getActivateEditor();
        String rutaEditor = editor != null ? editor.getFilePath() : null;
        if (rutaEditor != null) {
            Path archivo = Path.of(rutaEditor);
            return archivo.getParent() != null ? archivo.getParent() : raizProyecto;
        }
        return raizProyecto;
    }

    private void recolectar(JButton boton) {
        Path ruta = rutaParaAnalizar();
        if (ruta == null) {
            limpiarResultadosAnalisis();
            actualizarReporte(List.of("No hay una ruta de proyecto para analizar."));
            context.statusChanged("Análisis cancelado");
            notificaciones.notificar(PanelNotificaciones.Tipo.ADVERTENCIA,
                    "Análisis", "No hay una ruta de proyecto para analizar.");
            return;
        }
        Path archivoPig;
        try {
            archivoPig = elegirArchivoPig(ruta);
        } catch (IOException e) {
            limpiarResultadosAnalisis();
            String mensaje = "Error al cargar el proyecto: " + e.getMessage();
            actualizarReporte(List.of("[ERROR] " + mensaje));
            context.statusChanged("Error al analizar");
            notificaciones.notificar(PanelNotificaciones.Tipo.ERROR, "Error al analizar", mensaje);
            return;
        }
        if (archivoPig == null) {
            context.statusChanged("Análisis cancelado");
            return;
        }
        limpiarResultadosAnalisis();
        context.statusChanged("Analizando....");
        final Path archivoSeleccionado = archivoPig;
        boton.setEnabled(false);
        new SwingWorker<ResultadoAnalisis, Void>() {
            @Override
            protected ResultadoAnalisis doInBackground() throws Exception {
                return controlador.analizar(ruta.toAbsolutePath(), archivoSeleccionado);
            }

            @Override
            protected void done() {
                try {
                    ResultadoAnalisis resultado = get();
                    actualizarResultadoAnalisis(resultado);
                    context.statusChanged("Análisis finalizado");
                    if (resultado.errores().isEmpty()) {
                        notificaciones.notificar(PanelNotificaciones.Tipo.EXITO,
                                "Análisis exitoso", "IR, C y RISC-V listos.");
                    } else {
                        notificaciones.notificar(PanelNotificaciones.Tipo.ERROR,
                                "Errores en el análisis",
                                "Se encontraron " + resultado.errores().size() + " error(es). Revisa el reporte.");
                    }
                } catch (Exception e) {
                    Throwable causa = e.getCause() != null ? e.getCause() : e;
                    String mensaje = "Error al cargar el proyecto: " + causa.getMessage();
                    actualizarReporte(List.of("[ERROR] " + mensaje));
                    context.statusChanged("Error al analizar");
                    notificaciones.notificar(PanelNotificaciones.Tipo.ERROR, "Error al analizar", mensaje);
                } finally {
                    boton.setEnabled(true);
                }
            }
        }.execute();
    }

    private void limpiarResultadosAnalisis() {
        ultimoResultado = null;
        tablaErrores.setErrores(List.of());
        panelTipos.setFilas(List.of());
        panelSimbolos.setFilas(List.of());
        panelCuadruplas.setCuadruplas(List.of());
    }

    private Path elegirArchivoPig(Path ruta) throws IOException {
        Path raiz = ruta.toAbsolutePath().normalize();
        List<Path> archivosPig = controlador.listarArchivosPig(raiz);
        if (archivosPig.isEmpty()) {
            throw new IOException("No se encontró ningún archivo .pig en: " + raiz);
        }
        if (archivosPig.size() == 1) {
            return archivosPig.getFirst();
        }

        String[] opciones = archivosPig.stream()
                .map(archivo -> raiz.relativize(archivo).toString().replace('\\', '/'))
                .toArray(String[]::new);
        String seleccionado = (String) JOptionPane.showInputDialog(
                frame,
                "Se encontraron varios archivos .pig. Selecciona cuál deseas analizar:",
                "Seleccionar archivo Pig",
                JOptionPane.QUESTION_MESSAGE,
                null,
                opciones,
                opcionArchivoPigPreferido(raiz, archivosPig));
        if (seleccionado == null) return null;
        for (int i = 0; i < opciones.length; i++) {
            if (opciones[i].equals(seleccionado)) return archivosPig.get(i);
        }
        return null;
    }

    private String opcionArchivoPigPreferido(Path raiz, List<Path> archivosPig) {
        Path candidato = null;
        Path seleccionado = explorador.getSelectedPath();
        if (seleccionado != null && !Files.isDirectory(seleccionado)) {
            candidato = seleccionado.toAbsolutePath().normalize();
        }
        if (candidato == null) {
            EditorComponent editor = editores.getActivateEditor();
            String rutaEditor = editor != null ? editor.getFilePath() : null;
            if (rutaEditor != null) {
                candidato = Path.of(rutaEditor).toAbsolutePath().normalize();
            }
        }
        if (candidato != null) {
            for (Path archivo : archivosPig) {
                if (archivo.equals(candidato)) {
                    return raiz.relativize(archivo).toString().replace('\\', '/');
                }
            }
        }
        return raiz.relativize(archivosPig.getFirst()).toString().replace('\\', '/');
    }

    private void actualizarResultadoAnalisis(ResultadoAnalisis resultado) {
        ultimoResultado = resultado;
        panelTipos.setFilas(resultado.filasTipos());
        panelSimbolos.setFilas(resultado.filasSimbolos());
        panelCuadruplas.setCuadruplas(resultado.cuadruplas());
        c3d.setCodigoIzquierda(resultado.c3d());
        c3d.setCodigoDerecha(resultado.salidaC());
        codigoRiscV.setCodigo(resultado.salidaRiscV());
        vistaRiscV.setCodigoRiscV(resultado.salidaRiscV());
        actualizarReporte(resultado.errores());
        if (resultado.errores().isEmpty()) panelInferior.show("cuadruplas");
    }

    private void actualizarReporte(List<String> errores) {
        tablaErrores.setErrores(errores);
        if (errores != null && !errores.isEmpty()) {
            panelInferior.show("errores");
        }
    }

    public void mostrar() {
        frame.setVisible(true);
    }


    private final Icon iconoPig = new FlatSVGIcon("icons/pig.svg", 16, 16);
    private final Icon iconoYlang = new FlatSVGIcon("icons/ylang.svg", 16, 16);
    private final Icon iconoZetariano = new FlatSVGIcon("icons/zetariano.svg", 16, 16);
    private final Icon iconoRaiz = new FlatSVGIcon("icons/src.svg", 16, 16);
    private final Icon iconoRaizAbierta = new FlatSVGIcon("icons/src-open.svg", 16, 16);
    private final Icon iconoCarpeta = new FlatSVGIcon("icons/folder-app.svg", 16, 16);
    private final Icon iconoCarpetaAbierta = new FlatSVGIcon("icons/folder-app-open.svg", 16, 16);
}
