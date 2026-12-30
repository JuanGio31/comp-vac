package org.giov.ui.components;

import org.giov.intermediatecode.tac.Cuadrupla;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class TablaCuadruplasPanel extends JPanel {

    private final Modelo model = new Modelo();

    public TablaCuadruplasPanel() {
        super(new BorderLayout());
        JTable tabla = new JTable(model);
        tabla.setFillsViewportHeight(true);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
    }

    public void setCuadruplas(List<Cuadrupla> cuadruplas) {
        model.setCuadruplas(cuadruplas);
    }

    private static class Modelo extends AbstractTableModel {
        private final String[] columnas = {"Operación", "Argumento 1", "Argumento 2", "Resultado"};
        private final List<Cuadrupla> cuadruplas = new ArrayList<>();

        void setCuadruplas(List<Cuadrupla> nuevas) {
            cuadruplas.clear();
            if (nuevas != null) cuadruplas.addAll(nuevas);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return cuadruplas.size();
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
            Cuadrupla cuadrupla = cuadruplas.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> cuadrupla.op();
                case 1 -> cuadrupla.arg1();
                case 2 -> cuadrupla.arg2();
                default -> cuadrupla.resultado();
            };
        }
    }
}