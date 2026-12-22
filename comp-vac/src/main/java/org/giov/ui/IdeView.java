package org.giov.ui;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import org.giov.api.EditorComponent;
import org.giov.api.IdeContext;
import org.giov.ast.NodoProyecto;
import org.giov.components.*;
import org.giov.core.CargadorProyectoAST;
import org.giov.layout.IdeLayoutBuilder;
import org.giov.semantico.ColeccionContext;
import org.giov.semantico.ErrorReporter;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.TablaTipos;
import org.giov.ui.components.BotonesEstilo;
import org.giov.ui.components.EditorTabbedPane;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreeCellRenderer;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public class IdeView {

    private final IdeContext context = new IdeContext();
    private final ConsolePanel consola = new ConsolePanel();
    private final EditorTabbedPane editores;
    private final FileTreePanel explorador;
    private final TablaTiposPanel panelTipos = new TablaTiposPanel();
    private final TablaSimbolosPanel panelSimbolos = new TablaSimbolosPanel();
    private final TablaErroresReport tablaErrores = new TablaErroresReport();
    private final JFrame frame;
    private Path raizProyecto = Path.of(".").toAbsolutePath();

    public IdeView() {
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

        Icon iconoTipos = new FlatSVGIcon("icons/tipos.svg", 24, 24);
        Icon iconoSimbolos = new FlatSVGIcon("icons/simbolos.svg", 24, 24);
        Icon iconoCuadruplas = new FlatSVGIcon("icons/cuadruplas.svg", 24, 24);
        EastToolWindowBar barraLateral = new EastToolWindowBar();
        barraLateral.addToolWindow("tipos", "Tabla de Tipos", iconoTipos, panelTipos)
                .addToolWindow("símbolos", "Tabla de Símbolos", iconoSimbolos, panelSimbolos)
                .setExpandedWidth(600);

        BottomDockPanel inferior = new BottomDockPanel().addPanel("consola", "Consola", null, consola);
        inferior.addPanel("errores", "Reporte", null, tablaErrores);

        frame = new IdeLayoutBuilder("Code IDE")
                .toolBar(crearToolBar())
                .explorer(explorador)
                .editors(editores)
                .bottom(inferior)
                .put(BorderLayout.EAST, barraLateral)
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
                        etiqueta.setIcon(iconoFolder);
                    } else if (valor instanceof DefaultMutableTreeNode nodo && nodo.getUserObject() instanceof File archivo) {
                        Icon icono = archivo.isDirectory() ? iconoFolder : iconoArchivo(archivo);
                        if (icono != null) etiqueta.setIcon(icono);
                    }
                }
                return celda;
            });
            return;
        }
        if (componente instanceof Container contenedor) {
            for (Component hijo : contenedor.getComponents()) {
                instalarIconosArchivos(hijo);
            }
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
        abrir.setToolTipText("Abre un archivo desde disco");
        abrir.addActionListener(e -> abrirArchivo());

        JButton analizar = BotonesEstilo.crear("Analizar", BotonesEstilo.PASTEL_VERDE, BotonesEstilo.TEXTO_VERDE);
        analizar.setToolTipText("Análisis Semántico");
        analizar.addActionListener(e -> recolectar());

        JButton guardar = BotonesEstilo.crear("Guardar", BotonesEstilo.PASTEL_AMBAR, BotonesEstilo.TEXTO_AMBAR);
        guardar.setToolTipText("Guarda el archivo activo en disco");
        guardar.addActionListener(e -> guardar());

        JButton limpiar = BotonesEstilo.crear("Limpiar", BotonesEstilo.PASTEL_CORAL, BotonesEstilo.TEXTO_CORAL);
        limpiar.setToolTipText("Limpia la consola de salida");
        limpiar.addActionListener(e -> consola.clear());


        barra.add(abrir);
        barra.addSeparator();
        barra.add(analizar);
        barra.addSeparator();
        barra.add(guardar);
        barra.addSeparator();
        barra.add(limpiar);
        return barra;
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

    private EditorComponent editorActivo() {
        EditorComponent editor = editores.getActivateEditor();
        if (editor == null) context.statusChanged("Abre o crea un archivo primero");
        return editor;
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

    private Path rutaParaAnalizar(EditorComponent editor) {
        Path seleccionado = explorador.getSelectedPath();
        if (seleccionado != null) {
            return Files.isDirectory(seleccionado) ? seleccionado : seleccionado.getParent();
        }
        String rutaEditor = editor.getFilePath();
        if (rutaEditor != null) {
            Path archivo = Path.of(rutaEditor);
            return archivo.getParent() != null ? archivo.getParent() : raizProyecto;
        }
        return raizProyecto;
    }

    private void recolectar() {
        EditorComponent editor = editorActivo();
        if (editor == null) return;
        consola.clear();
        tablaErrores.setErrores(List.of());
        context.statusChanged("Analizando....");
        Path ruta = rutaParaAnalizar(editor);
        if (ruta == null) {
            consola.append("No hay una ruta de proyecto para analizar.\n");
            context.statusChanged("Análisis cancelado");
            return;
        }
        try {
            ErrorReporter errores = new ErrorReporter();
            NodoProyecto proyecto = CargadorProyectoAST.cargar(ruta.toAbsolutePath(), errores);
            ColeccionContext ctx = new ColeccionContext(new TablaTipos(), new TablaSimbolos(), errores);
            proyecto.recolectar(ctx);
            proyecto.analizarSemantica(ctx);

            List<FilaTipo> filasTipos = ctx.tablaTipos().aFilaDeTabla();
            panelTipos.setFilas(filasTipos);
            panelSimbolos.setFilas(ctx.tablaSimbolos().aFilaDeTabla());

            List<String> erroresEncontrados = ctx.errores().getErrores();
            tablaErrores.setErrores(erroresEncontrados);
            if (!erroresEncontrados.isEmpty()) {
                for (String error : erroresEncontrados) {
                    consola.append(error + "\n");
                }
            }
        } catch (IOException e) {
            String mensaje = "Error al cargar el proyecto: " + e.getMessage();
            consola.append(mensaje + "\n");
            tablaErrores.setErrores(List.of("[ERROR] " + mensaje));
            context.statusChanged("Error al analizar");
            return;
        }
        context.statusChanged("Análisis finalizado");
    }

    public void mostrar() {
        frame.setVisible(true);
    }


    private final Icon iconoPig = new FlatSVGIcon("icons/pig.svg", 16, 16);
    private final Icon iconoYlang = new FlatSVGIcon("icons/ylang.svg", 16, 16);
    private final Icon iconoZetariano = new FlatSVGIcon("icons/zetariano.svg", 16, 16);
    private final Icon iconoFolder = new FlatSVGIcon("icons/folder.svg", 16, 16);
}
