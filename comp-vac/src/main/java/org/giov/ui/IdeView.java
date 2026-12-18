package org.giov.ui;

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
import org.giov.ui.components.EditorTabbedPane;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class IdeView {

    private final IdeContext context = new IdeContext();
    private final ConsolePanel consola = new ConsolePanel();
    private final org.giov.ui.components.EditorTabbedPane editores;
    private final FileTreePanel explorador;
    private final EastToolWindowBar barraLateral = new EastToolWindowBar();
    private final TablaTiposPanel panelTipos = new TablaTiposPanel();
    private final TablaSimbolosPanel panelSimbolos = new TablaSimbolosPanel();
    private final JFrame frame;
    private Path raizProyecto = Path.of(".").toAbsolutePath();

    public IdeView() {
        editores = new EditorTabbedPane(context);
        StatusBar barraEstado = new StatusBar(context);

        context.addFileOpenListener(path -> {
            EditorComponent editor = editores.openFile(path);
            // resaltado de sintaxis
        });

        explorador = new FileTreePanel(context);
        explorador.setRoot(raizProyecto);
        explorador.collapseAll();

        barraLateral.addToolWindow("tipos", "Tabla de Tipos", iconoTexto("T"), panelTipos)
                .addToolWindow("simbolos", "Tabla de Símbolos", iconoTexto("S"), panelSimbolos)
                .setExpandedWidth(480);

        BottomDockPanel inferior = new BottomDockPanel()
                .addPanel("consola", "Consola", null, consola);

        frame = new IdeLayoutBuilder("Code IDE")
                .toolBar(crearToolBar())
                .explorer(explorador)
                .editors(editores)
                .bottom(inferior)
                .put(BorderLayout.EAST, barraLateral)
                .statusBar(barraEstado)
                .build();
    }

    private Icon iconoTexto(String texto) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(c.getForeground());
                g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
                FontMetrics fm = g2.getFontMetrics();
                int tx = x + (getIconWidth() - fm.stringWidth(texto)) / 2;
                int ty = y + (getIconHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(texto, tx, ty);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return 16;
            }

            @Override
            public int getIconHeight() {
                return 16;
            }
        };
    }

    private JToolBar crearToolBar() {
        JToolBar barra = new JToolBar();
        barra.setFloatable(false);

        JButton abrir = new JButton("Abrir");
        abrir.setToolTipText("Abre un archivo desde disco");
        abrir.addActionListener(e -> abrirArchivo());

        JButton analizar = new JButton("Analizar");
        analizar.setToolTipText("Análisis Semántico");
        analizar.addActionListener(e -> recolectar());

        JButton guardar = new JButton("Guardar");
        guardar.setToolTipText("Guarda el archivo activo en disco");
        guardar.addActionListener(e -> guardar());

        JButton limpiar = new JButton("Limpiar");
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
        selector.setFileFilter(new FileNameExtensionFilter(
                "PigLatin (*.pig)", "pig", "y", "z"));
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
            barraLateral.open("tipos");

            if (ctx.errores().hayErrores()) {
                for (String error : ctx.errores().getErrores()) {
                    consola.append(error + "\n");
                }
            }
        } catch (IOException e) {
            consola.append("Error al cargar el proyecto: " + e.getMessage() + "\n");
            context.statusChanged("Error al analizar");
            return;
        }
        context.statusChanged("Análisis finalizado");
    }

    public void mostrar() {
        frame.setVisible(true);
    }
}
