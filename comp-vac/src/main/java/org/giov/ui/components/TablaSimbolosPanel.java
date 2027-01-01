package org.giov.ui.components;

import org.giov.frontend.symbols.tabla.FilaSimbolo;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class TablaSimbolosPanel extends JPanel {

    private final Modelo model = new Modelo();

    public TablaSimbolosPanel() {
        super(new BorderLayout());
        JTable tabla = new JTable(model);
        tabla.setFillsViewportHeight(true);
        var columnaNumero = tabla.getColumnModel().getColumn(0);
        columnaNumero.setPreferredWidth(44);
        columnaNumero.setMinWidth(36);
        columnaNumero.setMaxWidth(56);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
    }

    public void setFilas(List<FilaSimbolo> filas) {
        model.setFilas(filas);
    }

    private static class Modelo extends AbstractTableModel {
        private final String[] columnas = {"N.º", "Ámbito", "Nombre", "Categoría", "Tipo", "Parámetros"};
        private final List<FilaSimbolo> filas = new ArrayList<>();

        void setFilas(List<FilaSimbolo> nuevas) {
            filas.clear();
            if (nuevas != null) filas.addAll(nuevas);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return filas.size();
        }

        @Override
        public int getColumnCount() {
            return columnas.length;
        }

        @Override
        public String getColumnName(int column) {
            return columnas[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            FilaSimbolo fila = filas.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> rowIndex + 1;
                case 1 -> fila.ambito();
                case 2 -> fila.nombre();
                case 3 -> fila.categoria();
                case 4 -> fila.tipo();
                default -> fila.parametros();
            };
        }
    }
}
