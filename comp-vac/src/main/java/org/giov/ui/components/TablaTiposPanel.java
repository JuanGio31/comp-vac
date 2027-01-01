package org.giov.ui.components;

import org.giov.frontend.types.FilaTipo;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class TablaTiposPanel extends JPanel {

    private final Modelo model = new Modelo();

    public TablaTiposPanel() {
        super(new BorderLayout());
        JTable tabla = new JTable(model);
        tabla.setFillsViewportHeight(true);
        var columnaNumero = tabla.getColumnModel().getColumn(0);
        columnaNumero.setPreferredWidth(44);
        columnaNumero.setMinWidth(36);
        columnaNumero.setMaxWidth(56);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
    }

    public void setFilas(List<FilaTipo> filas) {
        model.setFilas(filas);
    }

    private static class Modelo extends AbstractTableModel {
        private final String[] columnas = {"N.º", "Tipo", "Categoría", "Bytes", "Alineación", "Origen", "Detalle"};
        private final List<FilaTipo> filas = new ArrayList<>();

        void setFilas(List<FilaTipo> nuevas) {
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
            FilaTipo fila = filas.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> rowIndex + 1;
                case 1 -> fila.tipo();
                case 2 -> fila.categoria();
                case 3 -> fila.bytes();
                case 4 -> fila.alineacion();
                case 5 -> fila.origen();
                default -> fila.detalle();
            };
        }
    }
}
