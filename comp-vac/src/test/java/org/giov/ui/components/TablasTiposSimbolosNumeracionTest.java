package org.giov.ui.components;

import org.giov.frontend.symbols.tabla.FilaSimbolo;
import org.giov.frontend.types.FilaTipo;
import org.junit.Test;

import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class TablasTiposSimbolosNumeracionTest {

    @Test
    public void numeraLasFilasDeTiposYSimbolosConUnaColumnaEstrecha() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            TablaTiposPanel tipos = new TablaTiposPanel();
            tipos.setFilas(List.of(
                    new FilaTipo("entero", "Primitivo", 4, 4, "Built-in", "int"),
                    new FilaTipo("cadena", "Referencia", 8, 8, "Usuario", "char*")));
            JTable tablaTipos = (JTable) ((JScrollPane) tipos.getComponent(0)).getViewport().getView();
            assertEquals(7, tablaTipos.getColumnCount());
            assertEquals("N.º", tablaTipos.getColumnName(0));
            assertEquals(1, tablaTipos.getValueAt(0, 0));
            assertEquals(2, tablaTipos.getValueAt(1, 0));
            assertEquals("entero", tablaTipos.getValueAt(0, 1));
            assertTrue(tablaTipos.getColumnModel().getColumn(0).getMaxWidth() <= 60);

            TablaSimbolosPanel simbolos = new TablaSimbolosPanel();
            simbolos.setFilas(List.of(
                    new FilaSimbolo("Global", "contador", "Variable", "entero", ""),
                    new FilaSimbolo("Global", "main", "Función", "entero", "()")));
            JTable tablaSimbolos = (JTable) ((JScrollPane) simbolos.getComponent(0)).getViewport().getView();
            assertEquals(6, tablaSimbolos.getColumnCount());
            assertEquals("N.º", tablaSimbolos.getColumnName(0));
            assertEquals(1, tablaSimbolos.getValueAt(0, 0));
            assertEquals(2, tablaSimbolos.getValueAt(1, 0));
            assertEquals("contador", tablaSimbolos.getValueAt(0, 2));
            assertTrue(tablaSimbolos.getColumnModel().getColumn(0).getMaxWidth() <= 60);
        });
    }
}
