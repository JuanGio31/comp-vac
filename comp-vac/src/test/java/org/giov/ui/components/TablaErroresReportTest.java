package org.giov.ui.components;

import org.giov.api.IdeContext;
import org.junit.Test;

import javax.swing.SwingUtilities;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;

public class TablaErroresReportTest {
    @Test
    public void filtraPorArchivoYTipoYPermiteMostrarTodos() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            TablaErroresReport reporte = new TablaErroresReport();
            reporte.setErrores(List.of(
                    "[ERROR|PigLatin|a.pig|{1, 1}] Error sintáctico: falta un token",
                    "[ERROR|PigLatin|a.pig|{2, 1}] Error léxico: token no reconocido",
                    "[ERROR|Y|b.y|{3, 1}] Error sintáctico: falta una expresión",
                    "[ERROR|Y|b.y|{4, 1}] Símbolo duplicado: total"));

            assertEquals(4, reporte.getTabla().getRowCount());
            assertEquals("Sintáctico", reporte.getTabla().getValueAt(0, 1));
            assertEquals("falta un token", reporte.getTabla().getValueAt(0, 6));
            assertEquals("Léxico", reporte.getTabla().getValueAt(1, 1));
            assertEquals("token no reconocido", reporte.getTabla().getValueAt(1, 6));
            assertEquals("Semántico", reporte.getTabla().getValueAt(3, 1));

            reporte.getFiltroArchivo().setSelectedItem("a.pig");
            assertEquals(2, reporte.getTabla().getRowCount());

            reporte.getFiltroTipo().setSelectedItem("Sintáctico");
            assertEquals(1, reporte.getTabla().getRowCount());

            reporte.getFiltroArchivo().setSelectedItem("Todos los archivos");
            assertEquals(2, reporte.getTabla().getRowCount());

            reporte.getFiltroTipo().setSelectedItem("Todos los tipos");
            assertEquals(4, reporte.getTabla().getRowCount());
        });
    }

    @Test
    public void informaEnLaBarraDeEstadoCuantosErroresQuedanAlFiltrar() throws Exception {
        AtomicReference<String> estado = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            IdeContext contexto = new IdeContext();
            contexto.addStatusListener(estado::set);
            TablaErroresReport reporte = new TablaErroresReport(contexto);
            reporte.setErrores(List.of(
                    "[ERROR|PigLatin|a.pig|{1, 1}] Error sintáctico: falta un token",
                    "[ERROR|PigLatin|a.pig|{2, 1}] Error léxico: token no reconocido",
                    "[ERROR|Y|b.y|{3, 1}] Error sintáctico: falta una expresión",
                    "[ERROR|Y|b.y|{4, 1}] Símbolo duplicado: total"));

            reporte.getFiltroArchivo().setSelectedItem("a.pig");
            assertEquals("Mostrando 2 de 4 errores", estado.get());

            reporte.getFiltroTipo().setSelectedItem("Sintáctico");
            assertEquals("Mostrando 1 de 4 errores", estado.get());

            reporte.getFiltroArchivo().setSelectedItem("Todos los archivos");
            assertEquals("Mostrando 2 de 4 errores", estado.get());

            reporte.getFiltroTipo().setSelectedItem("Léxico");
            assertEquals("Mostrando 1 de 4 errores", estado.get());

            reporte.getFiltroArchivo().setSelectedItem("b.y");
            assertEquals("Mostrando 0 de 4 errores", estado.get());
        });
    }
}