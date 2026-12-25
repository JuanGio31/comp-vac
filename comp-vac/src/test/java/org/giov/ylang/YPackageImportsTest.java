package org.giov.ylang;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class YPackageImportsTest {
    @Test
    public void aceptaPackageEImportsOpcionales() {
        assertEquals(0, erroresEn("""
                package app.main
                import libreria.una
                import libreria.dos
                %funciones
                definir inicio():
                    retornar
                """));

        assertEquals(0, erroresEn("""
                package app.main
                %funciones
                definir inicio():
                    retornar
                """));
    }

    @Test
    public void requierePackageAntesDeLasSecciones() {
        assertTrue(erroresEn("""
                %funciones
                definir inicio():
                    retornar
                """) > 0);
    }

    private int erroresEn(String fuente) {
        LanguajeYParser parser = new LanguajeYParser(new CommonTokenStream(
                new YIndentLexer(CharStreams.fromString(fuente))));
        parser.removeErrorListeners();
        parser.programa();
        return parser.getNumberOfSyntaxErrors();
    }
}