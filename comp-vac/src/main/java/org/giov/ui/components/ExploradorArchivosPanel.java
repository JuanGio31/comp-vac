package org.giov.ui.components;

import org.giov.api.FileExplorerComponent;
import org.giov.api.IdeContext;

import javax.swing.*;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.ExpandVetoException;
import javax.swing.tree.TreePath;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Explorador de archivos con carga perezosa.
 * <p>
 * Solo lista el contenido inmediato de un directorio cuando este se expande.
 * El listado se realiza fuera del hilo de eventos de Swing para que abrir la
 * IDE en una carpeta con muchos archivos no congele la interfaz.
 */
public class ExploradorArchivosPanel extends JPanel implements FileExplorerComponent {

    private static final String TEXTO_CARGANDO = "Cargando…";
    private static final Comparator<File> POR_NOMBRE =
            Comparator.comparing(archivo -> archivo.getName().toLowerCase(Locale.ROOT));

    private final IdeContext context;
    private final DefaultTreeModel modelo = new DefaultTreeModel(new DefaultMutableTreeNode());
    private final JTree arbol = new JTree(modelo);
    private final AtomicInteger generacion = new AtomicInteger();
    private Path raiz;
    private boolean autoExpandir = true;

    public ExploradorArchivosPanel(IdeContext context) {
        super(new BorderLayout());
        this.context = context;

        arbol.setRootVisible(true);
        arbol.setShowsRootHandles(true);
        arbol.setCellRenderer(new DefaultTreeCellRenderer() {
            @Override
            public Component getTreeCellRendererComponent(JTree tree, Object value, boolean selected,
                                                          boolean expanded, boolean leaf, int row,
                                                          boolean hasFocus) {
                Component componente = super.getTreeCellRendererComponent(
                        tree, value, selected, expanded, leaf, row, hasFocus);
                if (componente instanceof JLabel etiqueta
                        && value instanceof DefaultMutableTreeNode nodo
                        && nodo.getUserObject() instanceof File archivo) {
                    String nombre = archivo.getName();
                    etiqueta.setText(nombre == null || nombre.isEmpty() ? archivo.getPath() : nombre);
                }
                return componente;
            }
        });
        arbol.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evento) {
                if (evento.getClickCount() != 2) return;
                TreePath ruta = arbol.getPathForLocation(evento.getX(), evento.getY());
                if (ruta == null) return;
                Object nodo = ruta.getLastPathComponent();
                if (nodo instanceof DefaultMutableTreeNode dmn
                        && dmn.getUserObject() instanceof File archivo
                        && archivo.isFile()) {
                    ExploradorArchivosPanel.this.context.fileOpened(archivo.toPath());
                }
            }
        });
        arbol.addTreeWillExpandListener(new TreeWillExpandListener() {
            @Override
            public void treeWillExpand(TreeExpansionEvent evento) throws ExpandVetoException {
                Object ultimo = evento.getPath().getLastPathComponent();
                if (ultimo instanceof NodoArchivo nodo) {
                    cargarHijos(nodo);
                }
            }

            @Override
            public void treeWillCollapse(TreeExpansionEvent evento) {
            }
        });
        add(new JScrollPane(arbol), BorderLayout.CENTER);
    }

    @Override
    public void setRoot(Path rootPath) {
        if (rootPath == null) return;
        Path normalizada = rootPath.toAbsolutePath().normalize();
        this.raiz = normalizada;
        generacion.incrementAndGet();

        File archivoRaiz = normalizada.toFile();
        boolean esDirectorio = archivoRaiz.isDirectory();
        NodoArchivo nodoRaiz = crearNodo(archivoRaiz, esDirectorio);
        modelo.setRoot(nodoRaiz);
        if (autoExpandir) {
            arbol.expandPath(new TreePath(nodoRaiz.getPath()));
        }
        cargarHijos(nodoRaiz);
    }

    @Override
    public void refresh() {
        if (raiz != null) setRoot(raiz);
    }

    @Override
    public Path getSelectedPath() {
        TreePath seleccion = arbol.getSelectionPath();
        if (seleccion == null) return null;
        Object nodo = seleccion.getLastPathComponent();
        if (nodo instanceof DefaultMutableTreeNode dmn
                && dmn.getUserObject() instanceof File archivo) {
            return archivo.toPath();
        }
        return null;
    }

    public void setAutoExpand(boolean expandir) {
        this.autoExpandir = expandir;
    }

    public boolean isAutoExpand() {
        return autoExpandir;
    }

    /** Colapsa todas las filas visibles del árbol. */
    public void collapseAll() {
        for (int i = arbol.getRowCount() - 1; i >= 0; i--) {
            arbol.collapseRow(i);
        }
    }

    /** Expande la raíz para mostrar su primer nivel de hijos. */
    public void expandAll() {
        if (modelo.getRoot() instanceof DefaultMutableTreeNode nodoRaiz) {
            arbol.expandPath(new TreePath(nodoRaiz.getPath()));
        }
    }

    JTree getArbol() {
        return arbol;
    }

    private NodoArchivo crearNodo(File archivo, boolean esDirectorio) {
        NodoArchivo nodo = new NodoArchivo(archivo, esDirectorio);
        if (esDirectorio) {
            DefaultMutableTreeNode marcador = new DefaultMutableTreeNode(TEXTO_CARGANDO);
            marcador.setAllowsChildren(false);
            nodo.add(marcador);
        }
        return nodo;
    }

    private void cargarHijos(NodoArchivo nodo) {
        if (nodo.cargado || nodo.cargando) return;
        if (!nodo.esDirectorio()) {
            nodo.cargado = true;
            return;
        }

        nodo.cargando = true;
        int gen = generacion.get();
        new SwingWorker<List<Hijo>, Void>() {
            @Override
            protected List<Hijo> doInBackground() {
                return listarHijos(nodo.archivo());
            }

            @Override
            protected void done() {
                if (generacion.get() != gen) return;
                nodo.cargando = false;

                List<Hijo> hijos;
                try {
                    hijos = get();
                } catch (Exception e) {
                    if (e instanceof InterruptedException) Thread.currentThread().interrupt();
                    hijos = List.of();
                }

                TreePath rutaNodo = new TreePath(nodo.getPath());
                boolean estabaExpandido = arbol.isExpanded(rutaNodo);
                nodo.removeAllChildren();
                for (Hijo hijo : hijos) {
                    nodo.add(crearNodo(hijo.archivo(), hijo.directorio()));
                }
                nodo.cargado = true;
                modelo.nodeStructureChanged(nodo);
                if (estabaExpandido) {
                    arbol.expandPath(new TreePath(nodo.getPath()));
                }
            }
        }.execute();
    }

    private static List<Hijo> listarHijos(File directorio) {
        File[] contenido = directorio.listFiles();
        if (contenido == null) return List.of();

        List<File> directorios = new ArrayList<>();
        List<File> archivos = new ArrayList<>();
        for (File hijo : contenido) {
            if (hijo.isDirectory()) {
                directorios.add(hijo);
            } else {
                archivos.add(hijo);
            }
        }
        directorios.sort(POR_NOMBRE);
        archivos.sort(POR_NOMBRE);

        List<Hijo> resultado = new ArrayList<>(contenido.length);
        for (File directorioHijo : directorios) {
            resultado.add(new Hijo(directorioHijo, true));
        }
        for (File archivoHijo : archivos) {
            resultado.add(new Hijo(archivoHijo, false));
        }
        return resultado;
    }

    private record Hijo(File archivo, boolean directorio) {
    }

    private static final class NodoArchivo extends DefaultMutableTreeNode {
        private final File archivo;
        private final boolean directorio;
        private boolean cargando;
        private boolean cargado;

        private NodoArchivo(File archivo, boolean directorio) {
            super(archivo);
            this.archivo = archivo;
            this.directorio = directorio;
            setAllowsChildren(directorio);
        }

        private File archivo() {
            return archivo;
        }

        private boolean esDirectorio() {
            return directorio;
        }
    }
}
