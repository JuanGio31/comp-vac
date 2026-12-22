package org.giov.ui;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TablaErroresReport extends JPanel {
    private final Modelo modelo = new Modelo();
    private final JTable tabla = new JTable(modelo);

    public TablaErroresReport() {
        super(new BorderLayout());
        tabla.setFillsViewportHeight(true);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setAutoCreateRowSorter(true);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(180);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(120);
        tabla.getColumnModel().getColumn(5).setPreferredWidth(120);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
    }

    public void setErrores(List<String> errores) {
        modelo.setErrores(errores);
    }

    JTable getTabla() {
        return tabla;
    }

    private static class Modelo extends AbstractTableModel {
        private static final Pattern CABECERA = Pattern.compile("^\\[([^]]*)]\\s*(.*)$");
        private static final Pattern UBICACION = Pattern.compile("^\\{(\\d+),\\s*(\\d+)}$");
        private static final String[] COLUMNAS = {
                "N.º", "Tipo", "Lenguaje", "Archivo", "Fila", "Columna", "Descripción"
        };
        private final List<FilaError> filas = new ArrayList<>();

        void setErrores(List<String> errores) {
            filas.clear();
            if (errores != null) {
                for (String error : errores) {
                    filas.add(FilaError.desde(error));
                }
            }
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return filas.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNAS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNAS[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            FilaError fila = filas.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> rowIndex + 1;
                case 1 -> fila.tipo();
                case 2 -> fila.lenguaje();
                case 3 -> fila.archivo();
                case 4 -> fila.linea();
                case 5 -> fila.columna();
                default -> fila.descripcion();
            };
        }
    }

    private record FilaError(String tipo, String lenguaje, String archivo, String linea,
                             String columna, String descripcion) {
        private static FilaError desde(String error) {
            String texto = error == null ? "" : error;
            Matcher cabecera = Modelo.CABECERA.matcher(texto);
            if (!cabecera.matches()) {
                return new FilaError("ERROR", "", "", "", "", texto);
            }

            String[] partes = cabecera.group(1).split("\\|", -1);
            String tipo = partes.length == 0 || partes[0].isBlank() ? "ERROR" : partes[0];
            String lenguaje = "";
            String archivo = "";
            String linea = "";
            String columna = "";

            if (partes.length > 1) {
                int indiceUbicacion = partes.length - 1;
                Matcher ubicacion = Modelo.UBICACION.matcher(partes[indiceUbicacion]);
                if (ubicacion.matches()) {
                    linea = ubicacion.group(1);
                    columna = ubicacion.group(2);
                    indiceUbicacion--;
                }

                if (indiceUbicacion >= 1) {
                    String primerDato = partes[1];
                    if (esLenguaje(primerDato)) {
                        lenguaje = primerDato;
                        if (indiceUbicacion >= 2) archivo = partes[2];
                    } else {
                        archivo = primerDato;
                    }
                }
            }
            return new FilaError(tipo, lenguaje, archivo, linea, columna, cabecera.group(2));
        }

        private static boolean esLenguaje(String valor) {
            return valor.equalsIgnoreCase("PigLatin") || valor.equalsIgnoreCase("Y")
                    || valor.equalsIgnoreCase("Zetariano");
        }
    }
}
