package org.giov.frontend.parser.zetariano;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ZetarianoPackageImportsTest {
    @Test
    public void aceptaPackageEImportsOpcionales() {
        assertEquals(0, erroresEn("""
                package app.main;
                import libreria.Una;
                import libreria.Dos;
                class Inicio {}
                """));

        assertEquals(0, erroresEn("""
                package app.main;
                class Inicio {}
                """));
    }

    @Test
    public void requierePackageAntesDeLaClase() {
        assertTrue(erroresEn("class Inicio {}") > 0);
    }

    private int erroresEn(String fuente) {
        ZetarianoParser parser = new ZetarianoParser(new CommonTokenStream(
                new ZetarianoLexer(CharStreams.fromString(fuente))));
        parser.removeErrorListeners();
        parser.programa();
        return parser.getNumberOfSyntaxErrors();
    }
}