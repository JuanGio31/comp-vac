package org.giov.ylang;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.RecognitionException;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class YIndentLexerTest {
    @Test
    public void aceptaComentariosAntesDeFuncionesYEntreDefiniciones() {
        String fuente = """
                package prueba.indentacion
                %funciones
                    // comentario anterior a la primera función
                ## comentario de bloque
                   previo a la función ##
                definir primero():
                    retornar
                // comentario entre funciones
                definir segundo():
                    retornar
                """;
        List<String> errores = new ArrayList<>();
        LanguajeYParser parser = new LanguajeYParser(new CommonTokenStream(
                new YIndentLexer(CharStreams.fromString(fuente))));
        parser.removeErrorListeners();
        parser.addErrorListener(new BaseErrorListener() {
            @Override
            public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                                   int line, int charPositionInLine, String message,
                                   RecognitionException exception) {
                errores.add("línea " + line + ": " + message);
            }
        });

        LanguajeYParser.ProgramaContext programa = parser.programa();

        assertEquals(errores.toString(), 0, errores.size());
        assertEquals(2, programa.seccionFunciones().defFuncion().size());
    }

    @Test
    public void cierraElBloqueTrasRetornarAntesDeLaSiguienteFuncion() {
        String fuente = """
                package prueba.indentacion
                %funciones
                definir obtener():
                    retornar
                definir ejecutar():
                    imprimir(1)
                    retornar
                """;
        List<String> errores = new ArrayList<>();
        LanguajeYParser parser = new LanguajeYParser(new CommonTokenStream(
                new YIndentLexer(CharStreams.fromString(fuente))));
        parser.removeErrorListeners();
        parser.addErrorListener(new BaseErrorListener() {
            @Override
            public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                                   int line, int charPositionInLine, String message,
                                   RecognitionException exception) {
                errores.add("línea " + line + ": " + message);
            }
        });

        LanguajeYParser.ProgramaContext programa = parser.programa();

        assertEquals(errores.toString(), 0, errores.size());
        assertEquals(2, programa.seccionFunciones().defFuncion().size());
        assertEquals(1, programa.seccionFunciones().defFuncion(0).bloque().sentencia().size());
        assertEquals(2, programa.seccionFunciones().defFuncion(1).bloque().sentencia().size());
    }
}