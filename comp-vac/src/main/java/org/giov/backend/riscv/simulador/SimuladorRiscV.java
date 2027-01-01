package org.giov.backend.riscv.simulador;

import rars.AssemblyException;
import rars.ProgramStatement;
import rars.SimulationException;
import rars.api.Options;
import rars.api.Program;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.Memory;
import rars.riscv.hardware.RegisterFile;
import rars.simulator.Simulator;
import rars.util.SystemIO.Data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/** Integra RARS para ensamblar y ejecutar programas RISC-V, con entrada interactiva. */
public final class SimuladorRiscV {

    private static final int MAX_INSTRUCCIONES = 100_000;
    private static final int CELDAS_MEMORIA_VISIBLES = 32;

    private final Options opciones = new Options();
    private Program programa;
    private List<Instruccion> instrucciones = List.of();
    private String entrada = "";
    private EntradaBloqueante entradaInteractiva;
    private Simulator.Reason motivo;
    private boolean ensamblado;
    private volatile boolean finalizado;

    public SimuladorRiscV() {
        opciones.startAtMain = true;
        opciones.maxSteps = 1;
    }

    /** Ensambla el código y prepara la entrada inicial que leerá el programa. */
    public Estado ensamblar(String codigo, String entrada) throws AssemblyException {
        if (entradaInteractiva != null) entradaInteractiva.close();
        programa = null;
        instrucciones = List.of();
        motivo = null;
        ensamblado = false;
        finalizado = false;

        Program nuevoPrograma = new Program(opciones);
        nuevoPrograma.assembleString(Objects.requireNonNullElse(codigo, ""));
        this.entrada = Objects.requireNonNullElse(entrada, "");
        nuevoPrograma.setup(new ArrayList<>(), "");
        entradaInteractiva = new EntradaBloqueante();
        agregarEntradaInicial(entradaInteractiva);
        conectarEntrada(nuevoPrograma, entradaInteractiva);

        programa = nuevoPrograma;
        instrucciones = cargarInstrucciones(programa.getMemory());
        ensamblado = true;
        return capturarEstado("Ensamblado correctamente");
    }

    /** Ejecuta hasta el límite indicado y devuelve el estado actualizado. */
    public Estado avanzar(int limitePasos) throws SimulationException {
        if (!ensamblado) throw new IllegalStateException("Primero debe ensamblarse el programa");
        if (limitePasos < 1) throw new IllegalArgumentException("El límite de pasos debe ser positivo");
        if (finalizado) return capturarEstado("La ejecución ya terminó");

        opciones.maxSteps = limitePasos;
        motivo = programa.simulate();
        finalizado = motivo != Simulator.Reason.MAX_STEPS && motivo != Simulator.Reason.BREAKPOINT;
        if (finalizado) entradaInteractiva.close();
        return capturarEstado(descripcion(motivo));
    }

    /** Añade texto a la entrada que el programa puede leer durante la ejecución. */
    public void enviarEntrada(String texto) {
        if (!ensamblado || finalizado) throw new IllegalStateException("No hay un programa esperando entrada");
        entradaInteractiva.agregar(Objects.requireNonNullElse(texto, ""));
    }

    /** Devuelve la salida acumulada del programa. */
    public String obtenerSalidaActual() {
        return programa == null ? "" : salidaActual();
    }

    /** Reinicia el programa y restaura la entrada inicial. */
    public Estado reiniciar() {
        if (!ensamblado) throw new IllegalStateException("Primero debe ensamblarse el programa");
        motivo = null;
        finalizado = false;
        opciones.maxSteps = 1;
        entradaInteractiva.close();
        programa.setup(new ArrayList<>(), "");
        entradaInteractiva = new EntradaBloqueante();
        agregarEntradaInicial(entradaInteractiva);
        conectarEntrada(programa, entradaInteractiva);
        return capturarEstado("Programa reiniciado");
    }

    /** Coloca la entrada inicial en el flujo que leerá el programa. */
    private void agregarEntradaInicial(EntradaBloqueante entradaBloqueante) {
        if (entrada.isEmpty()) return;
        entradaBloqueante.agregar(entrada);
        if (!entrada.endsWith("\n") && !entrada.endsWith("\r")) {
            entradaBloqueante.agregar("\n");
        }
    }

    /** Conecta el flujo interactivo a la entrada estándar de RARS. */
    private static void conectarEntrada(Program programa, EntradaBloqueante entrada) {
        try {
            Field campoFds = Program.class.getDeclaredField("fds");
            campoFds.setAccessible(true);
            Data datos = (Data) campoFds.get(programa);
            datos.inputReader = new BufferedReader(new InputStreamReader(entrada));
            datos.streams[0] = entrada;
        } catch (ReflectiveOperationException | RuntimeException e) {
            throw new IllegalStateException("No se pudo conectar la entrada interactiva de RARS", e);
        }
    }

    /** Construye una instantánea con registros, memoria y salida actuales. */
    private Estado capturarEstado(String mensaje) {
        int pc = RegisterFile.getProgramCounter();
        List<Registro> registros = new ArrayList<>(32);
        for (int i = 0; i < 32; i++) {
            int valor = programa.getRegisterValue("x" + i);
            registros.add(new Registro("x" + i, formatoHex(valor)));
        }

        List<CeldaMemoria> memoria = new ArrayList<>(CELDAS_MEMORIA_VISIBLES);
        Memory memoriaPrograma = programa.getMemory();
        for (int i = 0; i < CELDAS_MEMORIA_VISIBLES; i++) {
            int direccion = Memory.dataSegmentBaseAddress + i * Memory.WORD_LENGTH_BYTES;
            try {
                Integer valor = memoriaPrograma.getRawWordOrNull(direccion);
                memoria.add(new CeldaMemoria(formatoHex(direccion),
                        valor == null ? "—" : formatoHex(valor)));
            } catch (AddressErrorException e) {
                break;
            }
        }

        String salida = salidaActual();
        return new Estado(pc, instrucciones, registros, memoria, salida,
                mensaje, finalizado, motivo == Simulator.Reason.BREAKPOINT, programa.getExitCode());
    }

    /** Devuelve la salida estándar y los errores acumulados por el programa. */
    private String salidaActual() {
        String salida = programa.getSTDOUT();
        String errores = programa.getSTDERR();
        if (errores != null && !errores.isBlank()) salida += errores;
        return salida;
    }

    /** Extrae las instrucciones ensambladas de la memoria del programa. */
    private static List<Instruccion> cargarInstrucciones(Memory memoria) {
        List<Instruccion> resultado = new ArrayList<>();
        int limite = Memory.textLimitAddress;
        for (int direccion = Memory.textBaseAddress;
             direccion <= limite && resultado.size() < MAX_INSTRUCCIONES;
             direccion += Memory.WORD_LENGTH_BYTES) {
            try {
                ProgramStatement instruccion = memoria.getStatementNoNotify(direccion);
                if (instruccion == null) break;
                resultado.add(new Instruccion(direccion,
                        instruccion.getPrintableBasicAssemblyStatement(),
                        formatoHex(instruccion.getBinaryStatement())));
            } catch (AddressErrorException e) {
                break;
            }
        }
        return List.copyOf(resultado);
    }

    /** Traduce el motivo de parada de RARS a un mensaje legible. */
    private static String descripcion(Simulator.Reason motivo) {
        return switch (motivo) {
            case BREAKPOINT -> "Pausado en ebreak";
            case MAX_STEPS -> "Límite de pasos alcanzado";
            case NORMAL_TERMINATION -> "Ejecución finalizada";
            case CLIFF_TERMINATION -> "Fin del programa";
            case EXCEPTION -> "Excepción de simulación";
            case PAUSE -> "Ejecución pausada";
            case STOP -> "Ejecución detenida";
        };
    }

    /** Formatea un entero como dirección de 32 bits en hexadecimal. */
    private static String formatoHex(int valor) {
        return String.format(Locale.ROOT, "0x%08X", valor);
    }

    /** Instrucción ensamblada y su dirección y codificación. */
    public record Instruccion(int direccion, String instruccion, String codigo) {
    }

    /** Nombre y valor actual de un registro. */
    public record Registro(String nombre, String valor) {
    }

    /** Dirección y contenido de una celda de memoria. */
    public record CeldaMemoria(String direccion, String valor) {
    }

    /** Instantánea del estado visible de la simulación. */
    public record Estado(int pc,
                         List<Instruccion> instrucciones,
                         List<Registro> registros,
                         List<CeldaMemoria> memoria,
                         String salida,
                         String mensaje,
                         boolean finalizado,
                         boolean breakpoint,
                         int codigoSalida) {
        public Estado {
            instrucciones = List.copyOf(instrucciones);
            registros = List.copyOf(registros);
            memoria = List.copyOf(memoria);
        }
    }

    /** Flujo de entrada que espera nuevos bytes hasta recibirlos o cerrarse. */
    private static final class EntradaBloqueante extends InputStream {
        private static final int FIN = -1;

        private final BlockingQueue<Integer> bytes = new LinkedBlockingQueue<>();
        private boolean cerrada;
        private boolean finLeido;

        /** Añade texto para que lo lea el programa. */
        private synchronized void agregar(String texto) {
            if (cerrada) throw new IllegalStateException("La entrada del programa ya está cerrada");
            for (byte valor : texto.getBytes()) bytes.add(valor & 0xFF);
        }

        /** Lee un byte y espera si todavía no hay entrada disponible. */
        @Override
        public int read() throws IOException {
            if (finLeido) return -1;
            int valor;
            try {
                valor = bytes.take();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Lectura de entrada interrumpida", e);
            }
            if (valor == FIN) finLeido = true;
            return valor;
        }

        /** Lee varios bytes, esperando solo por el primero disponible. */
        @Override
        public int read(byte[] destino, int desplazamiento, int longitud) throws IOException {
            Objects.checkFromIndexSize(desplazamiento, longitud, destino.length);
            if (longitud == 0) return 0;
            int primerByte = read();
            if (primerByte == FIN) return -1;
            destino[desplazamiento] = (byte) primerByte;
            int leidos = 1;
            while (leidos < longitud) {
                Integer siguiente = bytes.poll();
                if (siguiente == null) break;
                if (siguiente == FIN) {
                    finLeido = true;
                    break;
                }
                destino[desplazamiento + leidos++] = (byte) (int) siguiente;
            }
            return leidos;
        }

        /** Cierra el flujo y despierta cualquier lectura pendiente. */
        @Override
        public synchronized void close() {
            if (!cerrada) {
                cerrada = true;
                bytes.offer(FIN);
            }
        }
    }
}