package org.giov.ui.components;

import org.giov.api.IdeContext;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ExploradorArchivosPanelTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void cargaHijosSoloAlExpandirYNoRecorreSubdirectorios() throws Exception {
        Path raiz = carpetaTemporal.newFolder("proyecto").toPath();
        Path sub = Files.createDirectory(raiz.resolve("sub"));
        Files.createFile(raiz.resolve("principal.pig"));
        Files.createFile(sub.resolve("profundo.pig"));

        ExploradorArchivosPanel panel = new ExploradorArchivosPanel(new IdeContext());
        SwingUtilities.invokeAndWait(() -> panel.setRoot(raiz));

        DefaultMutableTreeNode nodoRaiz = esperarCargaRaiz(panel);
        assertEquals(2, nodoRaiz.getChildCount());

        DefaultMutableTreeNode nodoSub = (DefaultMutableTreeNode) nodoRaiz.getChildAt(0);
        assertEquals("sub", ((File) nodoSub.getUserObject()).getName());
        assertEquals("Los subdirectorios deben cargarse de forma perezosa",
                1, nodoSub.getChildCount());
        assertTrue(((DefaultMutableTreeNode) nodoSub.getChildAt(0)).getUserObject() instanceof String);

        SwingUtilities.invokeAndWait(() ->
                panel.getArbol().expandPath(new TreePath(nodoSub.getPath())));
        esperarHijoArchivo(panel, nodoSub);

        assertEquals("profundo.pig",
                ((File) ((DefaultMutableTreeNode) nodoSub.getChildAt(0)).getUserObject()).getName());
    }

    private static DefaultMutableTreeNode esperarCargaRaiz(ExploradorArchivosPanel panel) throws Exception {
        long limite = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < limite) {
            DefaultMutableTreeNode[] resultado = new DefaultMutableTreeNode[1];
            SwingUtilities.invokeAndWait(() -> {
                DefaultMutableTreeNode raiz =
                        (DefaultMutableTreeNode) panel.getArbol().getModel().getRoot();
                if (raiz.getChildCount() == 0
                        || !(((DefaultMutableTreeNode) raiz.getChildAt(0)).getUserObject() instanceof String)) {
                    resultado[0] = raiz;
                }
            });
            if (resultado[0] != null) return resultado[0];
            Thread.sleep(20);
        }
        throw new AssertionError("El explorador no terminó de cargar la raíz");
    }

    private static void esperarHijoArchivo(ExploradorArchivosPanel panel,
                                           DefaultMutableTreeNode nodo) throws Exception {
        long limite = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < limite) {
            boolean[] cargado = new boolean[1];
            SwingUtilities.invokeAndWait(() -> {
                cargado[0] = nodo.getChildCount() == 1
                        && ((DefaultMutableTreeNode) nodo.getChildAt(0)).getUserObject() instanceof File;
            });
            if (cargado[0]) return;
            Thread.sleep(20);
        }
        throw new AssertionError("El explorador no terminó de cargar los hijos");
    }
}
