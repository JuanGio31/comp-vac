package org.giov.ui.components;

import org.giov.api.IdeContext;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TablaErroresReport extends JPanel {
    private static final String TODOS_LOS_ARCHIVOS = "Todos los archivos";
    private static final String TODOS_LOS_TIPOS = "Todos los tipos";
    private static final String SIN_ARCHIVO = "(sin archivo)";
    private final IdeContext context;
    private final Modelo modelo = new Modelo();
    private final JTable tabla = new JTable(modelo);
    private final JComboBox<String> filtroArchivo = new JComboBox<>();
    private final JComboBox<String> filtroTipo = new JComboBox<>();
    private final TableRowSorter<Modelo> ordenador = new TableRowSorter<>(modelo);
    private final Timer temporizadorAjuste = new Timer(80, evento -> ajustarAlturaFilas());
    private int ultimoAnchoAjustado = -1;
    private boolean actualizandoOpcionesFiltro;

    public TablaErroresReport() {
        this(null);
    }

    public TablaErroresReport(IdeContext context) {
        super(new BorderLayout());
        this.context = context;
        tabla.setFillsViewportHeight(true);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setRowSorter(ordenador);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        tabla.setRowHeight(24);
        configurarAnchoColumna(0, 48, 40);
        configurarAnchoColumna(1, 90, 75);
        configurarAnchoColumna(2, 100, 85);
        configurarAnchoColumna(3, 170, 110);
        configurarAnchoColumna(4, 55, 45);
        configurarAnchoColumna(5, 65, 50);
        configurarAnchoColumna(6, 520, 280);
        tabla.getColumnModel().getColumn(6).setCellRenderer(new DescriptionRenderer());
        temporizadorAjuste.setRepeats(false);
        tabla.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                // Cambiar solo la altura (p. ej. al mover el divisor vertical)
                // no afecta el ajuste de líneas; y si el ancho cambia durante
                // un arrastre continuo se recalcula una sola vez al pausar.
                if (anchoDescripcion() != ultimoAnchoAjustado) {
                    temporizadorAjuste.restart();
                }
            }
        });
        add(crearFiltros(), BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
    }

    private JPanel crearFiltros() {
        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 5));
        filtroArchivo.addItem(TODOS_LOS_ARCHIVOS);
        filtroTipo.addItem(TODOS_LOS_TIPOS);
        filtroArchivo.setPreferredSize(new Dimension(260, 28));
        filtroTipo.setPreferredSize(new Dimension(200, 28));
        filtroArchivo.addActionListener(e -> {
            if (!actualizandoOpcionesFiltro) aplicarFiltros(true);
        });
        filtroTipo.addActionListener(e -> {
            if (!actualizandoOpcionesFiltro) aplicarFiltros(true);
        });
        filtros.add(new JLabel("Archivo:"));
        filtros.add(filtroArchivo);
        filtros.add(new JLabel("Tipo:"));
        filtros.add(filtroTipo);
        return filtros;
    }

    private void configurarAnchoColumna(int indice, int preferido, int minimo) {
        var columna = tabla.getColumnModel().getColumn(indice);
        columna.setMinWidth(minimo);
        columna.setPreferredWidth(preferido);
    }

    private int anchoDescripcion() {
        return tabla.getColumnModel().getColumn(6).getWidth();
    }

    private void ajustarAlturaFilas() {
        temporizadorAjuste.stop();
        int columnaDescripcion = 6;
        int ancho = anchoDescripcion();
        if (ancho <= 0) return;
        ultimoAnchoAjustado = ancho;
        for (int fila = 0; fila < tabla.getRowCount(); fila++) {
            Component componente = tabla.prepareRenderer(
                    tabla.getCellRenderer(fila, columnaDescripcion), fila, columnaDescripcion);
            componente.setSize(new Dimension(ancho, Integer.MAX_VALUE));
            int altura = Math.max(24, componente.getPreferredSize().height);
            if (tabla.getRowHeight(fila) != altura) {
                tabla.setRowHeight(fila, altura);
            }
        }
    }

    public void setErrores(List<String> errores) {
        modelo.setErrores(errores);
        actualizarOpcionesFiltros();
        aplicarFiltros();
    }

    JTable getTabla() {
        return tabla;
    }

    JComboBox<String> getFiltroArchivo() {
        return filtroArchivo;
    }

    JComboBox<String> getFiltroTipo() {
        return filtroTipo;
    }

    private void actualizarOpcionesFiltros() {
        actualizandoOpcionesFiltro = true;
        try {
            filtroArchivo.removeAllItems();
            filtroArchivo.addItem(TODOS_LOS_ARCHIVOS);
            for (String archivo : modelo.archivos()) {
                filtroArchivo.addItem(archivo);
            }
            filtroArchivo.setSelectedIndex(0);

            filtroTipo.removeAllItems();
            filtroTipo.addItem(TODOS_LOS_TIPOS);
            for (String tipo : modelo.tipos()) {
                filtroTipo.addItem(tipo);
            }
            filtroTipo.setSelectedIndex(0);
        } finally {
            actualizandoOpcionesFiltro = false;
        }
    }

    private void aplicarFiltros() {
        aplicarFiltros(false);
    }

    private void aplicarFiltros(boolean notificarEstado) {
        String archivoSeleccionado = (String) filtroArchivo.getSelectedItem();
        String tipoSeleccionado = (String) filtroTipo.getSelectedItem();
        ordenador.setRowFilter(new RowFilter<>() {
            @Override
            public boolean include(Entry<? extends Modelo, ? extends Integer> entry) {
                String archivo = entry.getStringValue(3);
                String tipo = entry.getStringValue(1);
                boolean coincideArchivo = TODOS_LOS_ARCHIVOS.equals(archivoSeleccionado)
                        || SIN_ARCHIVO.equals(archivoSeleccionado) && archivo.isBlank()
                        || archivoSeleccionado != null && archivoSeleccionado.equals(archivo);
                boolean coincideTipo = TODOS_LOS_TIPOS.equals(tipoSeleccionado)
                        || tipoSeleccionado != null && tipoSeleccionado.equals(tipo);
                return coincideArchivo && coincideTipo;
            }
        });
        SwingUtilities.invokeLater(this::ajustarAlturaFilas);
        if (notificarEstado) notificarEstadoFiltro();
    }

    private void notificarEstadoFiltro() {
        if (context == null) return;
        int mostrados = tabla.getRowCount();
        int total = modelo.getRowCount();
        String mensaje;
        if (total == 0) {
            mensaje = "No hay errores para mostrar";
        } else if (total == 1) {
            mensaje = mostrados == 1 ? "Mostrando 1 error" : "Mostrando 0 de 1 error";
        } else {
            mensaje = "Mostrando " + mostrados + " de " + total + " errores";
        }
        context.statusChanged(mensaje);
    }

    private static class DescriptionRenderer extends JTextArea implements TableCellRenderer {
        private DescriptionRenderer() {
            setLineWrap(true);
            setWrapStyleWord(true);
            setOpaque(true);
            setBorder(new EmptyBorder(3, 5, 3, 5));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            setText(value == null ? "" : value.toString());
            setFont(table.getFont());
            setForeground(isSelected ? table.getSelectionForeground() : table.getForeground());
            setBackground(isSelected ? table.getSelectionBackground() : table.getBackground());
            return this;
        }
    }

    private static class Modelo extends AbstractTableModel {
        private static final Pattern CABECERA = Pattern.compile("^\\[([^]]*)]\\s*(.*)$");
        private static final Pattern TIPO_DESCRIPCION = Pattern.compile(
                "^(?:Error\\s+)?(léxico|lexico|sintáctico|sintactico|semántico|semantico):\\s*",
                Pattern.CASE_INSENSITIVE);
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

        List<String> archivos() {
            TreeSet<String> archivos = new TreeSet<>();
            boolean hayErroresSinArchivo = false;
            for (FilaError fila : filas) {
                if (fila.archivo().isBlank()) {
                    hayErroresSinArchivo = true;
                } else {
                    archivos.add(fila.archivo());
                }
            }
            if (hayErroresSinArchivo) {
                archivos.add(SIN_ARCHIVO);
            }
            return List.copyOf(archivos);
        }

        List<String> tipos() {
            return filas.stream()
                    .map(FilaError::tipo)
                    .filter(tipo -> !tipo.isBlank())
                    .distinct()
                    .sorted()
                    .toList();
        }
    }

    private record FilaError(String tipo, String lenguaje, String archivo, String linea,
                             String columna, String descripcion) {
        private static FilaError desde(String error) {
            String texto = error == null ? "" : error;
            Matcher cabecera = Modelo.CABECERA.matcher(texto);
            if (!cabecera.matches()) {
                return new FilaError("General", "", "", "", "", texto);
            }

            String[] partes = cabecera.group(1).split("\\|", -1);
            String tipoCabecera = partes.length == 0 ? "" : partes[0];
            String descripcion = cabecera.group(2);
            Matcher tipoDescripcion = Modelo.TIPO_DESCRIPCION.matcher(descripcion);
            String tipo;
            if (tipoDescripcion.find()) {
                tipo = normalizarTipo(tipoDescripcion.group(1));
                descripcion = descripcion.substring(tipoDescripcion.end());
            } else {
                tipo = normalizarTipo(tipoCabecera);
                if (tipo == null) {
                    tipo = tipoCabecera.equalsIgnoreCase("ERROR")
                            && !descripcion.startsWith("Error al cargar el proyecto")
                            ? "Semántico" : "General";
                }
            }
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
            return new FilaError(tipo, lenguaje, archivo, linea, columna, descripcion);
        }

        private static String normalizarTipo(String tipo) {
            return switch (tipo.trim().toLowerCase(java.util.Locale.ROOT)) {
                case "léxico", "lexico", "error léxico", "error lexico" -> "Léxico";
                case "sintáctico", "sintactico", "error sintáctico", "error sintactico" -> "Sintáctico";
                case "semántico", "semantico", "error semántico", "error semantico" -> "Semántico";
                default -> null;
            };
        }

        private static boolean esLenguaje(String valor) {
            return valor.equalsIgnoreCase("PigLatin") || valor.equalsIgnoreCase("Y")
                    || valor.equalsIgnoreCase("Zetariano");
        }
    }
}
