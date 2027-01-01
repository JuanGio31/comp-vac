package org.giov.backend.riscv.generador;

import org.giov.intermediatecode.tac.Cuadrupla;
import org.giov.frontend.semantic.ColeccionContext;
import org.giov.frontend.semantic.ErrorReporter;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.symbols.tabla.TablaSimbolos;
import org.giov.frontend.types.TablaTipos;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertTrue;

public class GeneradorRiscVTest {

    @Test
    public void traduceAritmeticaRamasYSalida() {
        List<Cuadrupla> cuadruplas = List.of(
                new Cuadrupla("+", "1", "2", "t1"),
                new Cuadrupla("ifTrue", "t1", null, "L1"),
                new Cuadrupla("print", "t1", null, null),
                new Cuadrupla("label", null, null, "L1")
        );

        String ensamblador = new GeneradorRiscV(cuadruplas).traducir();

        assertTrue(ensamblador.contains("fadd.s ft2, ft0, ft1"));
        assertTrue(ensamblador.contains("feq.s t0, ft0, ft1"));
        assertTrue(ensamblador.contains("beqz t0, L1"));
        assertTrue(ensamblador.contains("li a7, 1"));
    }

    @Test
    public void traduceFuncionesYLlamadasConMarcoDePila() {
        List<Cuadrupla> cuadruplas = List.of(
                new Cuadrupla("func_begin", "doblar", null, null),
                new Cuadrupla("param_decl", "0", "valor", null),
                new Cuadrupla("*", "valor", "2", "t1"),
                new Cuadrupla("return", "t1", null, null),
                new Cuadrupla("func_end", "doblar", null, null),
                new Cuadrupla("arg", "0", "5", null),
                new Cuadrupla("call", "doblar", "1", "t2"),
                new Cuadrupla("print", "t2", null, null)
        );

        String ensamblador = new GeneradorRiscV(cuadruplas).traducir();

        assertTrue(ensamblador.contains("fn_doblar:"));
        assertTrue(ensamblador.contains("jal ra, fn_doblar"));
        assertTrue(ensamblador.contains("sw ra, 12(sp)"));
        assertTrue(ensamblador.contains("ret"));
    }

    @Test
    public void traduceCadenasYConcatenacionNumerica() {
        List<Cuadrupla> cuadruplas = List.of(
                new Cuadrupla("concat", "\"valor=\"", "3.5", "t1"),
                new Cuadrupla("concat", "t1", "\"!\"", "t2"),
                new Cuadrupla("print", "t2", null, null)
        );

        String ensamblador = new GeneradorRiscV(cuadruplas).traducir();

        assertTrue(ensamblador.contains("__append_float_string:"));
        assertTrue(ensamblador.contains("jal ra, __append_float_string"));
        assertTrue(ensamblador.contains("__concat_copia_"));
        assertTrue(ensamblador.contains("__print_heap_inicio_"));
    }

    @Test
    public void representaNullComoReferenciaVaciaEnCadenas() {
        List<Cuadrupla> cuadruplas = List.of(
                new Cuadrupla("concat", "null", "\"hola\"", "t1"),
                new Cuadrupla("==", "t1", "null", "t2"),
                new Cuadrupla("!=", "t1", "null", "t3")
        );

        String ensamblador = new GeneradorRiscV(cuadruplas).traducir();

        assertTrue(ensamblador.contains("li s1, 1"));
        assertTrue(ensamblador.contains("fmv.w.x ft1, zero"));
        assertTrue(ensamblador.contains("__igual_cadena_"));
    }

    @Test
    public void usaElTipoDeRetornoSemanticoAlConcatenarUnaLlamada() {
        TablaTipos tablaTipos = new TablaTipos();
        ColeccionContext contexto = new ColeccionContext(
                tablaTipos, new TablaSimbolos(), new ErrorReporter());
        contexto.tablaSimbolos().getScopeGlobal().insertarFuncion("numero",
                Simbolo.funcion("numero", tablaTipos.get("int"), List.of()));
        List<Cuadrupla> cuadruplas = List.of(
                new Cuadrupla("func_begin", "numero", null, null),
                new Cuadrupla("func_end", "numero", null, null),
                new Cuadrupla("call", "numero", "0", "t1"),
                new Cuadrupla("concat", "\"resultado=\"", "t1", "t2")
        );

        String ensamblador = new GeneradorRiscV(cuadruplas, contexto).traducir();

        assertTrue(ensamblador.contains("jal ra, __append_float_string"));
        assertTrue(!ensamblador.contains("__concat_copia_"));
    }
}