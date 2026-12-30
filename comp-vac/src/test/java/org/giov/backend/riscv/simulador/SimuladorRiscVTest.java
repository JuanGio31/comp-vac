package org.giov.backend.riscv.simulador;

import org.junit.Test;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SimuladorRiscVTest {

    @Test
    public void ejecutaCapturaLaSalidaYPermiteReiniciar() throws Exception {
        SimuladorRiscV simulador = new SimuladorRiscV();
        String codigo = ".data\nmensaje: .asciz \"hola RISC-V\\n\"\n"
                + ".text\n.globl main\nmain:\n"
                + "    la a0, mensaje\n    li a7, 4\n    ecall\n"
                + "    li a7, 10\n    ecall\n";

        SimuladorRiscV.Estado estado = simulador.ensamblar(codigo, "");
        assertFalse(estado.instrucciones().isEmpty());

        for (int i = 0; i < 10 && !estado.finalizado(); i++) {
            estado = simulador.avanzar(64);
        }

        assertTrue(estado.finalizado());
        assertTrue(estado.salida().contains("hola RISC-V"));

        estado = simulador.reiniciar();
        assertEquals("", estado.salida());
        assertEquals("0x00000000", estado.registros().get(10).valor());
    }

    @Test
    public void esperaEntradaCuandoElProgramaLeeDeStdin() throws Exception {
        SimuladorRiscV simulador = new SimuladorRiscV();
        String codigo = ".text\n.globl main\nmain:\n"
                + "    li a7, 5\n    ecall\n"
                + "    li a7, 10\n    ecall\n";
        simulador.ensamblar(codigo, "");
        ExecutorService ejecutor = Executors.newSingleThreadExecutor();
        Future<SimuladorRiscV.Estado> ejecucion = ejecutor.submit(() -> simulador.avanzar(64));

        try {
            try {
                ejecucion.get(150, TimeUnit.MILLISECONDS);
                throw new AssertionError("El programa debe esperar entrada interactiva");
            } catch (TimeoutException esperado) {
                assertFalse(ejecucion.isDone());
            }
            simulador.enviarEntrada("42\n");
            SimuladorRiscV.Estado estado = ejecucion.get(2, TimeUnit.SECONDS);
            assertTrue(estado.finalizado());
            assertEquals("0x0000002A", estado.registros().get(10).valor());
        } finally {
            ejecucion.cancel(true);
            ejecutor.shutdownNow();
        }
    }
}