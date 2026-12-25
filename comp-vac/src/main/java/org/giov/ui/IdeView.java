package org.giov.ui;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import org.giov.api.EditorComponent;
import org.giov.api.IdeContext;
import org.giov.components.BottomDockPanel;
import org.giov.components.FileTreePanel;
import org.giov.components.StatusBar;
import org.giov.controller.Controlador;
import org.giov.controller.ResultadoAnalisis;
import org.giov.layout.IdeLayoutBuilder;
import org.giov.ui.components.BotonesEstilo;
import org.giov.ui.components.EditorTabbedPane;
import org.giov.ui.components.MiniConsolaPanel;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeCellRenderer;
import javax.swing.tree.TreePath;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public class IdeView {

    private final Controlador controlador;
    private final IdeContext context = new IdeContext();
    private final EditorTabbedPane editores;
    private final FileTreePanel explorador;
    private final TablaTiposPanel panelTipos = new TablaTiposPanel();
    private final TablaSimbolosPanel panelSimbolos = new TablaSimbolosPanel();
    private final TablaErroresReport tablaErrores = new TablaErroresReport();
    private final JFrame frame;
    private final BottomDockPanel panelInferior = new BottomDockPanel();
    private final MiniConsolaPanel terminal = new MiniConsolaPanel();
    private Path raizProyecto = Path.of(".").toAbsolutePath();

    public IdeView(Controlador controlador) {
        this.controlador = controlador;
        editores = new EditorTabbedPane(context);
        StatusBar barraEstado = new StatusBar(context);

        // se ejecuta después del listener interno de EditorTabbedPane,
        // por lo que el editor ya existe cuando instalamos el resaltado
        context.addFileOpenListener(path -> {
            EditorComponent editor = editores.openFile(path);
            SwingUtilities.invokeLater(() -> instalarResaltado(editor));
        });

        explorador = new FileTreePanel(context);
        instalarIconosArchivos(explorador);
        explorador.setRoot(raizProyecto);
        explorador.collapseAll();
        explorador.setAutoExpand(true);

        Icon iconoReporte = crearIcono("icons/report.svg", 20, 20, BotonesEstilo.TEXTO_CORAL);
        Icon iconoTerminal = crearIcono("icons/console.svg", 20, 20, BotonesEstilo.TEXTO_NEUTRO);
        Icon iconoTipos = crearIcono("icons/tipos.svg", 20, 20, new Color(0x3D7CC9));
        Icon iconoSimbolos = crearIcono("icons/simbolos.svg", 20, 20, new Color(0x8A63B8));
        panelInferior.addPanel("terminal", "Terminal", iconoTerminal, terminal);
        panelInferior.addPanel("errores", "Reporte", iconoReporte, tablaErrores);
        panelInferior.addPanel("tipos", "Tabla de Tipos", iconoTipos, panelTipos);
        panelInferior.addPanel("símbolos", "Tabla de Símbolos", iconoSimbolos, panelSimbolos);

        frame = new IdeLayoutBuilder("Code IDE")
                .toolBar(crearToolBar())
                .explorer(explorador)
                .editors(editores)
                .bottom(panelInferior)
                .statusBar(barraEstado)
                .build();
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

        JButton analizar = BotonesEstilo.crear("Analizar", BotonesEstilo.PASTEL_VERDE, BotonesEstilo.TEXTO_VERDE);
        configurarBotonToolbar(analizar, "icons/play.svg", 112);
        analizar.setToolTipText("Análisis Semántico");
        analizar.addActionListener(e -> recolectar());

        JButton guardar = BotonesEstilo.crear("Guardar", BotonesEstilo.PASTEL_AMBAR, BotonesEstilo.TEXTO_AMBAR);
        configurarBotonToolbar(guardar, "icons/save.svg", 104);
        guardar.setToolTipText("Guarda el archivo activo en disco");
        guardar.addActionListener(e -> guardar());

        JButton limpiar = BotonesEstilo.crear("Limpiar", BotonesEstilo.PASTEL_CORAL, BotonesEstilo.TEXTO_CORAL);
        configurarBotonToolbar(limpiar, "icons/clear.svg", 100);
        limpiar.setToolTipText("Limpia la salida de la terminal");
        limpiar.addActionListener(e -> terminal.limpiar());

        barra.add(abrir);
        barra.addSeparator();
        barra.add(analizar);
        barra.addSeparator();
        barra.add(guardar);
        barra.addSeparator();
        barra.add(limpiar);
        return barra;
    }

    private void configurarBotonToolbar(JButton boton, String rutaIcono, int ancho) {
        Color colorIcono = switch (rutaIcono) {
            case "icons/open.svg" -> BotonesEstilo.TEXTO_NEUTRO;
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

    private void guardar() {
        EditorComponent editor = editores.getActivateEditor();
        String ruta = editor != null ? editor.getFilePath() : null;
        if (ruta == null) {
            context.statusChanged("El archivo activo no tiene ruta asignada");
            return;
        }
        try {
            Files.writeString(Path.of(ruta), editor.getText(), StandardCharsets.UTF_8);
            context.statusChanged("Guardado: " + ruta);
        } catch (IOException e) {
            context.statusChanged("No se pudo guardar: " + e.getMessage());
        }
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
        context.fileOpened(archivo);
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

    private void recolectar() {
        tablaErrores.setErrores(List.of());
        panelTipos.setFilas(List.of());
        panelSimbolos.setFilas(List.of());
        context.statusChanged("Analizando....");
        Path ruta = rutaParaAnalizar();
        if (ruta == null) {
            actualizarReporte(List.of("No hay una ruta de proyecto para analizar."));
            context.statusChanged("Análisis cancelado");
            return;
        }
        try {
            ResultadoAnalisis resultado = controlador.analizar(ruta.toAbsolutePath());
            panelTipos.setFilas(resultado.filasTipos());
            panelSimbolos.setFilas(resultado.filasSimbolos());
            actualizarReporte(resultado.errores());
        } catch (IOException e) {
            String mensaje = "Error al cargar el proyecto: " + e.getMessage();
            actualizarReporte(List.of("[ERROR] " + mensaje));
            context.statusChanged("Error al analizar");
            return;
        }
        context.statusChanged("Análisis finalizado");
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
