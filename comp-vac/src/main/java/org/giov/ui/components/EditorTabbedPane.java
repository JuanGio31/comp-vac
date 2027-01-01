package org.giov.ui.components;

import org.giov.api.EditorComponent;
import org.giov.api.IdeContext;

import javax.swing.*;
import javax.swing.event.CaretEvent;
import javax.swing.event.CaretListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.Element;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Panel de pestañas para editar múltiples archivos simultáneamente.
 * <p>
 * Cada pestaña contiene un editor con numeración de líneas en el margen
 * izquierdo. El contador se actualiza al insertar o eliminar líneas y ajusta
 * su ancho según la cantidad de dígitos necesarios.
 */
public class EditorTabbedPane extends JTabbedPane {

    private final IdeContext context;
    private final Map<String, EditorConNumeros> byPath = new HashMap<>();

    public EditorTabbedPane(IdeContext context) {
        this.context = context;
        context.addFileOpenListener(this::openFile);
    }

    public EditorComponent openFile(Path path) {
        String key = path.toString();
        EditorConNumeros existing = byPath.get(key);
        if (existing != null) {
            setSelectedComponent(existing);
            return existing;
        }

        EditorConNumeros editor = new EditorConNumeros();
        editor.setFilePath(path);
        editor.setContext(context);
        try {
            if (Files.exists(path) && Files.isRegularFile(path)) {
                editor.setText(Files.readString(path, StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
            // Si no se puede leer, el editor se abre vacío
        }

        editor.addChangedListener(() -> updateTitle(editor));
        byPath.put(key, editor);
        String title = path.getFileName().toString();
        addTab(title, editor);
        int idx = getTabCount() - 1;
        setTabComponentAt(idx, createTabComponent(title, editor));
        setSelectedComponent(editor);
        return editor;
    }

    private JPanel createTabComponent(String title, EditorConNumeros editor) {
        JPanel tab = new JPanel(new FlowLayout(FlowLayout.LEFT, 2, 0));
        tab.setOpaque(false);
        tab.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 0));
        JLabel label = new JLabel(title);
        JButton closeBtn = createCloseBtn(editor);
        tab.add(label);
        tab.add(closeBtn);
        editor.addPropertyChangeListener("dirty", evt -> updateTitle(editor, label));
        tab.putClientProperty("title-label", label);
        return tab;
    }

    private JButton createCloseBtn(EditorConNumeros editor) {
        JButton closeBtn = new JButton("×");
        closeBtn.setContentAreaFilled(false);
        closeBtn.setFocusPainted(false);
        closeBtn.setBorderPainted(false);
        closeBtn.setBorder(BorderFactory.createEmptyBorder());
        closeBtn.setFont(getFont());
        closeBtn.setPreferredSize(new Dimension(16, 16));
        closeBtn.setMaximumSize(new Dimension(16, 16));
        closeBtn.setMinimumSize(new Dimension(16, 16));
        closeBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        closeBtn.addActionListener(e -> closeTabComponent(editor));
        return closeBtn;
    }

    private void closeTabComponent(EditorConNumeros editor) {
        int idx = indexOfComponent(editor);
        if (idx >= 0) {
            closeTab(idx);
        }
    }

    private void updateTitle(EditorConNumeros editor) {
        updateTitle(editor, null);
    }

    private void updateTitle(EditorConNumeros editor, JLabel label) {
        int idx = indexOfComponent(editor);
        if (idx < 0) return;
        Component comp = getTabComponentAt(idx);
        if (comp instanceof JPanel tab && tab.getClientProperty("title-label") instanceof JLabel lbl) {
            if (label == null) label = lbl;
        }
        if (label != null) {
            String fp = editor.getFilePath();
            String base = fp != null ? Path.of(fp).getFileName().toString() : "Untitled";
            label.setText(editor.isDirty() ? " * " + base : base);
        }
    }

    public void closeTab(int index) {
        Component comp = getComponentAt(index);
        if (comp instanceof EditorConNumeros editor) {
            byPath.remove(editor.getFilePath().toString());
        }
        removeTabAt(index);
    }

    public EditorComponent getActivateEditor() {
        Component c = getSelectedComponent();
        return c instanceof EditorComponent ec ? ec : null;
    }

    public void goToLine(Path file, int line) {
        EditorConNumeros ed = byPath.get(file.toString());
        if (ed != null) {
            setSelectedComponent(ed);
            ed.goToLine(line);
        }
    }

    /**
     * Editor con un margen izquierdo que muestra el número de cada línea.
     */
    private static final class EditorConNumeros extends JPanel implements EditorComponent {
        private final JTextPane textPane = new JTextPane();
        private final LineNumberGutter gutter = new LineNumberGutter();
        private final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();
        private Path filePath;
        private boolean dirty;
        private boolean programmaticUpdate;
        private IdeContext context;

        EditorConNumeros() {
            super(new BorderLayout());
            textPane.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            gutter.setFont(textPane.getFont());

            JScrollPane scrollPane = new JScrollPane(textPane);
            scrollPane.setRowHeaderView(gutter);
            add(scrollPane, BorderLayout.CENTER);

            textPane.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    actualizarContadorLineas();
                    fireChanged();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    actualizarContadorLineas();
                    fireChanged();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    actualizarContadorLineas();
                    fireChanged();
                }
            });
            textPane.addCaretListener(new CaretListener() {
                @Override
                public void caretUpdate(CaretEvent e) {
                    updatePosition(e.getDot());
                }
            });
            actualizarContadorLineas();
        }

        private void actualizarContadorLineas() {
            int lineas = textPane.getDocument().getDefaultRootElement().getElementCount();
            gutter.setLineas(lineas);
        }

        private void updatePosition(int offset) {
            if (context == null) return;
            Document doc = textPane.getDocument();
            int line = doc.getDefaultRootElement().getElementIndex(offset) + 1;
            int lineStart = doc.getDefaultRootElement().getElement(line - 1).getStartOffset();
            int column = offset - lineStart + 1;
            context.positionChanged(line, column);
        }

        void setContext(IdeContext context) {
            this.context = context;
            updatePosition(textPane.getCaretPosition());
        }

        private void fireChanged() {
            if (programmaticUpdate) return;
            boolean antes = dirty;
            dirty = true;
            if (!antes) firePropertyChange("dirty", false, true);
            for (Runnable r : changeListeners) r.run();
        }

        @Override
        public String getText() {
            return textPane.getText();
        }

        @Override
        public void setText(String text) {
            programmaticUpdate = true;
            try {
                boolean antes = dirty;
                textPane.setText(text);
                dirty = false;
                if (antes) firePropertyChange("dirty", true, false);
            } finally {
                programmaticUpdate = false;
            }
        }

        @Override
        public String getFilePath() {
            return filePath == null ? null : filePath.toString();
        }

        void setFilePath(Path filePath) {
            this.filePath = filePath;
        }

        @Override
        public void addChangedListener(Runnable onChange) {
            changeListeners.add(onChange);
        }

        @Override
        public void goToLine(int line) {
            try {
                int idx = Math.max(0, line - 1);
                int offset = textPane.getDocument().getDefaultRootElement()
                        .getElement(idx).getStartOffset();
                textPane.setCaretPosition(offset);
                textPane.requestFocusInWindow();
            } catch (Exception ignored) {
            }
        }

        boolean isDirty() {
            return dirty;
        }

        private final class LineNumberGutter extends JComponent {
            private int lineas = 1;
            private int ancho = 32;

            LineNumberGutter() {
                setOpaque(true);
            }

            void setLineas(int nuevasLineas) {
                if (nuevasLineas < 1) nuevasLineas = 1;
                boolean cambioAncho = calcularAncho(nuevasLineas) != ancho;
                lineas = nuevasLineas;
                if (cambioAncho) {
                    ancho = calcularAncho(lineas);
                    revalidate();
                }
                repaint();
            }

            private int calcularAncho(int cantidadLineas) {
                int digitos = Math.max(2, String.valueOf(cantidadLineas).length());
                FontMetrics fm = textPane.getFontMetrics(textPane.getFont());
                return fm.charWidth('0') * digitos + 16;
            }

            @Override
            public Dimension getPreferredSize() {
                int alto = Math.max(textPane.getPreferredSize().height, textPane.getHeight());
                return new Dimension(ancho, alto);
            }

            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    Color fondo = UIManager.getColor("Panel.background");
                    if (fondo == null) fondo = new Color(245, 245, 245);
                    g2.setColor(fondo);
                    g2.fillRect(0, 0, getWidth(), getHeight());

                    Color borde = UIManager.getColor("Separator.foreground");
                    if (borde == null) borde = new Color(210, 210, 210);
                    g2.setColor(borde);
                    g2.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight());

                    Color colorNumero = UIManager.getColor("Label.disabledForeground");
                    if (colorNumero == null) colorNumero = new Color(120, 120, 120);
                    g2.setColor(colorNumero);
                    g2.setFont(textPane.getFont());
                    FontMetrics fm = g2.getFontMetrics();

                    Element root = textPane.getDocument().getDefaultRootElement();
                    int total = root.getElementCount();
                    if (total <= 0) return;

                    // Solo se pintan las líneas visibles. Sin este recorte, cada
                    // repintado (por ejemplo al arrastrar un divisor) recorría
                    // todo el documento llamando a modelToView2D por cada línea.
                    Rectangle clip = g.getClipBounds();
                    if (clip == null) {
                        Rectangle visible = textPane.getVisibleRect();
                        clip = visible.isEmpty() ? new Rectangle(0, 0, getWidth(), getHeight()) : visible;
                    }
                    int yInicio = clip.y;
                    int yFin = clip.y + clip.height;
                    int offsetInicio = textPane.viewToModel2D(new Point(0, Math.max(0, yInicio)));
                    int primeraLinea = Math.max(0, root.getElementIndex(Math.max(0, offsetInicio)));
                    for (int i = primeraLinea; i < total; i++) {
                        int offset = root.getElement(i).getStartOffset();
                        Rectangle2D r = textPane.modelToView2D(offset);
                        if (r == null) continue;
                        if (r.getY() > yFin) break;
                        if (r.getY() + r.getHeight() < yInicio) continue;
                        String numero = String.valueOf(i + 1);
                        int x = getWidth() - 8 - fm.stringWidth(numero);
                        int y = (int) r.getY() + fm.getAscent();
                        g2.drawString(numero, x, y);
                    }
                } catch (BadLocationException ignored) {
                } finally {
                    g2.dispose();
                }
            }
        }
    }
}
