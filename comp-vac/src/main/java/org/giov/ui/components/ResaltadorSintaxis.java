package org.giov.ui.components;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.Lexer;
import org.antlr.v4.runtime.Token;
import org.giov.piglatin.PigLatinLexer;
import org.giov.ylang.YIndentLexer;
import org.giov.zetariano.ZetarianoLexer;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.*;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ResaltadorSintaxis {

    private static final Color COLOR_KEYWORD = new Color(0x0000CC);
    private static final Color COLOR_TIPO = new Color(0x007777);
    private static final Color COLOR_NUMERO = new Color(0x098658);
    private static final Color COLOR_TEXTO = new Color(0xA31515);
    private static final Color COLOR_OPERADOR = new Color(0x666666);
    private static final Color COLOR_COMENTARIO = new Color(0x008000);
    private static final Color COLOR_CONSTANTE = new Color(0x795E26);

    private static final Map<String, ConfiguracionLexer> CONFIGURACIONES = Map.of(
            ".pig", configuracionPigLatin(),
            ".y", configuracionY(),
            ".z", configuracionZetariano()
    );
    private static final Map<Estilo, SimpleAttributeSet> ATRIBUTOS = new HashMap<>();

    private ResaltadorSintaxis() {
    }

    /**
     * Instala el resaltador de sintaxis en un {@link JTextPane}.
     * <p>
     * Es idempotente: si el panel ya tiene resaltador, no hace nada.
     *
     * @param pane        el editor de texto donde aplicar el resaltado
     * @param rutaArchivo ruta que determina el lexer según la extensión
     */
    public static void instalar(JTextPane pane, String rutaArchivo) {
        if (pane.getClientProperty("resaltador.instalado") != null) return;
        pane.putClientProperty("resaltador.instalado", Boolean.TRUE);
        ConfiguracionLexer configuracion = configuracionPara(rutaArchivo);

        Timer temporizador = new Timer(300, e -> resaltar(pane, configuracion));
        temporizador.setRepeats(false);

        // solo insert/remove disparan el re-coloreado; changedUpdate lo
        // dispararían nuestros propios setCharacterAttributes (bucle infinito)
        DocumentListener oyente = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                temporizador.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                temporizador.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        };
        pane.getDocument().addDocumentListener(oyente);

        resaltar(pane, configuracion);
    }

    private static ConfiguracionLexer configuracionPara(String rutaArchivo) {
        if (rutaArchivo == null || rutaArchivo.isBlank()) return null;
        String nombre = rutaArchivo.substring(Math.max(rutaArchivo.lastIndexOf('/'), rutaArchivo.lastIndexOf('\\')) + 1);
        int punto = nombre.lastIndexOf('.');
        if (punto < 0) return null;
        return CONFIGURACIONES.get(nombre.substring(punto).toLowerCase(Locale.ROOT));
    }

    private static void resaltar(JTextPane pane, ConfiguracionLexer configuracion) {
        StyledDocument doc = pane.getStyledDocument();
        String texto;
        try {
            texto = doc.getText(0, doc.getLength());
        } catch (BadLocationException e) {
            return;
        }

        // restablece el color por defecto en todo el documento
        SimpleAttributeSet base = new SimpleAttributeSet();
        StyleConstants.setForeground(base, pane.getForeground());
        StyleConstants.setItalic(base, false);
        doc.setCharacterAttributes(0, doc.getLength(), base, true);
        if (texto.isEmpty() || configuracion == null) return;

        Lexer lexer = configuracion.fabrica().crear(CharStreams.fromString(texto));
        lexer.removeErrorListeners();
        int cantidadPuntosCodigo = cantidadPuntosCodigo(texto);

        for (Token token : lexer.getAllTokens()) {
            Color color = configuracion.colores().get(token.getType());
            int inicio = token.getStartIndex();
            int fin = token.getStopIndex();
            if (color == null || token.getType() == Token.EOF || inicio < 0 || fin < inicio) continue;

            if (inicio >= cantidadPuntosCodigo) continue;
            int inicioCaracter = texto.offsetByCodePoints(0, inicio);
            int finCaracter = texto.offsetByCodePoints(0, Math.min(fin + 1, cantidadPuntosCodigo));
            if (finCaracter <= inicioCaracter) continue;

            boolean comentario = configuracion.comentarios().contains(token.getType());
            doc.setCharacterAttributes(inicioCaracter, finCaracter - inicioCaracter,
                    atributos(color, comentario), false);
        }
        if (configuracion.comentariosOmitidos()) resaltarComentariosOmitidos(doc, texto);
    }

    private static int cantidadPuntosCodigo(String texto) {
        return texto.codePointCount(0, texto.length());
    }

    private static void resaltarComentariosOmitidos(StyledDocument doc, String texto) {
        boolean enCadena = false;
        boolean enCaracter = false;
        boolean escapado = false;
        for (int i = 0; i < texto.length(); i++) {
            char actual = texto.charAt(i);
            if (enCadena || enCaracter) {
                if ((actual == '\n' || actual == '\r') && !escapado) {
                    enCadena = false;
                    enCaracter = false;
                } else if (escapado) {
                    escapado = false;
                } else if (actual == '\\') {
                    escapado = true;
                } else if (enCadena && actual == '"') {
                    enCadena = false;
                } else if (enCaracter && actual == '\'') {
                    enCaracter = false;
                }
                continue;
            }
            if (actual == '"') {
                enCadena = true;
                continue;
            }
            if (actual == '\'') {
                enCaracter = true;
                continue;
            }
            if (actual != '/' || i + 1 >= texto.length()) continue;

            char siguiente = texto.charAt(i + 1);
            if (siguiente == '/') {
                int fin = i + 2;
                while (fin < texto.length() && texto.charAt(fin) != '\n' && texto.charAt(fin) != '\r') fin++;
                doc.setCharacterAttributes(i, fin - i, atributos(COLOR_COMENTARIO, true), false);
                i = fin - 1;
            } else if (siguiente == '*') {
                int cierre = texto.indexOf("*/", i + 2);
                if (cierre >= 0) {
                    int fin = cierre + 2;
                    doc.setCharacterAttributes(i, fin - i, atributos(COLOR_COMENTARIO, true), false);
                    i = fin - 1;
                }
            }
        }
    }

    private static SimpleAttributeSet atributos(Color color, boolean comentario) {
        return ATRIBUTOS.computeIfAbsent(new Estilo(color, comentario), estilo -> {
            SimpleAttributeSet a = new SimpleAttributeSet();
            StyleConstants.setForeground(a, estilo.color());
            StyleConstants.setItalic(a, estilo.cursiva());
            return a;
        });
    }

    private static ConfiguracionLexer configuracionPigLatin() {
        Map<Integer, Color> colores = new HashMap<>();
        agregar(colores, COLOR_KEYWORD, PigLatinLexer.IMPORTAR, PigLatinLexer.VARIABILES,
                PigLatinLexer.MAIOR, PigLatinLexer.FINISPL, PigLatinLexer.ESTO, PigLatinLexer.SERIES,
                PigLatinLexer.NOVUS, PigLatinLexer.SI, PigLatinLexer.ALITER, PigLatinLexer.FINIS,
                PigLatinLexer.DUM, PigLatinLexer.FACERE, PigLatinLexer.PER, PigLatinLexer.PERGE,
                PigLatinLexer.INTERRUMPE);
        agregar(colores, COLOR_TIPO, PigLatinLexer.NUMERUS, PigLatinLexer.TEXTUM,
                PigLatinLexer.DECIMALIS, PigLatinLexer.LITTERA, PigLatinLexer.BOOL);
        agregar(colores, COLOR_CONSTANTE, PigLatinLexer.NULL, PigLatinLexer.VERUM, PigLatinLexer.FALSUS);
        agregar(colores, COLOR_NUMERO, PigLatinLexer.INT, PigLatinLexer.DOUBLE);
        agregar(colores, COLOR_TEXTO, PigLatinLexer.STRING, PigLatinLexer.CHAR);
        agregar(colores, COLOR_OPERADOR, PigLatinLexer.INC, PigLatinLexer.DEC, PigLatinLexer.GTEQ,
                PigLatinLexer.LTEQ, PigLatinLexer.EQ, PigLatinLexer.NEQ, PigLatinLexer.AND,
                PigLatinLexer.OR, PigLatinLexer.INPUT, PigLatinLexer.OUTPUT, PigLatinLexer.MINUS,
                PigLatinLexer.PLUS, PigLatinLexer.TIMES, PigLatinLexer.DIV, PigLatinLexer.MOD,
                PigLatinLexer.NOT, PigLatinLexer.LT, PigLatinLexer.GT, PigLatinLexer.SEMI,
                PigLatinLexer.COLON, PigLatinLexer.LPAREN, PigLatinLexer.RPAREN,
                PigLatinLexer.LBRACKET, PigLatinLexer.RBRACKET, PigLatinLexer.LBRACE,
                PigLatinLexer.RBRACE, PigLatinLexer.COMMA, PigLatinLexer.DOT, PigLatinLexer.ASSIGN);
        agregar(colores, COLOR_COMENTARIO, PigLatinLexer.COMMENT,
                PigLatinLexer.BLOCK_COMMENT, PigLatinLexer.LINE_COMMENT);
        return new ConfiguracionLexer(PigLatinLexer::new, Map.copyOf(colores),
                Set.of(PigLatinLexer.COMMENT, PigLatinLexer.BLOCK_COMMENT, PigLatinLexer.LINE_COMMENT), false);
    }

    private static ConfiguracionLexer configuracionY() {
        Map<Integer, Color> colores = new HashMap<>();
        agregar(colores, COLOR_KEYWORD, org.giov.ylang.LanguajeYLexer.SEC_ESTRUCTURAS,
                org.giov.ylang.LanguajeYLexer.SEC_FUNCIONES, org.giov.ylang.LanguajeYLexer.ESTRUCTURA,
                org.giov.ylang.LanguajeYLexer.DEFINIR,
                org.giov.ylang.LanguajeYLexer.RETORNAR, org.giov.ylang.LanguajeYLexer.SI,
                org.giov.ylang.LanguajeYLexer.ENTONCES, org.giov.ylang.LanguajeYLexer.SINO,
                org.giov.ylang.LanguajeYLexer.CONTRARIO, org.giov.ylang.LanguajeYLexer.ELEGIR,
                org.giov.ylang.LanguajeYLexer.CASO, org.giov.ylang.LanguajeYLexer.SIEMPRE,
                org.giov.ylang.LanguajeYLexer.PARA, org.giov.ylang.LanguajeYLexer.MIENTRAS,
                org.giov.ylang.LanguajeYLexer.HACER, org.giov.ylang.LanguajeYLexer.CONTINUAR,
                org.giov.ylang.LanguajeYLexer.ROMPER, org.giov.ylang.LanguajeYLexer.IMPRIMIR,
                org.giov.ylang.LanguajeYLexer.LEER);
        agregar(colores, COLOR_TIPO, org.giov.ylang.LanguajeYLexer.ENTERO,
                org.giov.ylang.LanguajeYLexer.FLOTANTE, org.giov.ylang.LanguajeYLexer.CADENA,
                org.giov.ylang.LanguajeYLexer.CARACTER, org.giov.ylang.LanguajeYLexer.BOOL);
        agregar(colores, COLOR_CONSTANTE, org.giov.ylang.LanguajeYLexer.VERDADERO,
                org.giov.ylang.LanguajeYLexer.FALSO);
        agregar(colores, COLOR_NUMERO, org.giov.ylang.LanguajeYLexer.FLOAT,
                org.giov.ylang.LanguajeYLexer.INT);
        agregar(colores, COLOR_TEXTO, org.giov.ylang.LanguajeYLexer.STRING,
                org.giov.ylang.LanguajeYLexer.CHAR);
        agregar(colores, COLOR_OPERADOR, org.giov.ylang.LanguajeYLexer.ARROW,
                org.giov.ylang.LanguajeYLexer.COLON, org.giov.ylang.LanguajeYLexer.SEMI,
                org.giov.ylang.LanguajeYLexer.COMMA, org.giov.ylang.LanguajeYLexer.DOT,
                org.giov.ylang.LanguajeYLexer.LPAREN, org.giov.ylang.LanguajeYLexer.RPAREN,
                org.giov.ylang.LanguajeYLexer.LBRACKET, org.giov.ylang.LanguajeYLexer.RBRACKET,
                org.giov.ylang.LanguajeYLexer.LBRACE, org.giov.ylang.LanguajeYLexer.RBRACE,
                org.giov.ylang.LanguajeYLexer.INC, org.giov.ylang.LanguajeYLexer.DEC,
                org.giov.ylang.LanguajeYLexer.EQ, org.giov.ylang.LanguajeYLexer.NEQ,
                org.giov.ylang.LanguajeYLexer.LTEQ, org.giov.ylang.LanguajeYLexer.GTEQ,
                org.giov.ylang.LanguajeYLexer.LT, org.giov.ylang.LanguajeYLexer.GT,
                org.giov.ylang.LanguajeYLexer.AND, org.giov.ylang.LanguajeYLexer.OR,
                org.giov.ylang.LanguajeYLexer.NOT, org.giov.ylang.LanguajeYLexer.ASSIGN,
                org.giov.ylang.LanguajeYLexer.PLUS, org.giov.ylang.LanguajeYLexer.MINUS,
                org.giov.ylang.LanguajeYLexer.TIMES, org.giov.ylang.LanguajeYLexer.DIV,
                org.giov.ylang.LanguajeYLexer.MOD);
        agregar(colores, COLOR_COMENTARIO, org.giov.ylang.LanguajeYLexer.COMMENT,
                org.giov.ylang.LanguajeYLexer.LINE_COMMENT);
        return new ConfiguracionLexer(YIndentLexer::new, Map.copyOf(colores),
                Set.of(org.giov.ylang.LanguajeYLexer.COMMENT, org.giov.ylang.LanguajeYLexer.LINE_COMMENT), false);
    }

    private static ConfiguracionLexer configuracionZetariano() {
        Map<Integer, Color> colores = new HashMap<>();
        agregar(colores, COLOR_KEYWORD, ZetarianoLexer.PUBLIC, ZetarianoLexer.PRIVATE,
                ZetarianoLexer.PROTECTED, ZetarianoLexer.OVERRIDE, ZetarianoLexer.CLASS,
                ZetarianoLexer.EXTENDS, ZetarianoLexer.THIS, ZetarianoLexer.NEW,
                ZetarianoLexer.RETURN, ZetarianoLexer.IF, ZetarianoLexer.ELSE,
                ZetarianoLexer.SWITCH, ZetarianoLexer.CASE, ZetarianoLexer.DEFAULT,
                ZetarianoLexer.FOR, ZetarianoLexer.WHILE, ZetarianoLexer.DO,
                ZetarianoLexer.BREAK, ZetarianoLexer.CONTINUE, ZetarianoLexer.PRINTLN,
                ZetarianoLexer.PRINT, ZetarianoLexer.READLN);
        agregar(colores, COLOR_TIPO, ZetarianoLexer.VOID, ZetarianoLexer.INT,
                ZetarianoLexer.DOUBLE, ZetarianoLexer.CHAR, ZetarianoLexer.BOOLEAN,
                ZetarianoLexer.STRING);
        agregar(colores, COLOR_CONSTANTE, ZetarianoLexer.NULL, ZetarianoLexer.TRUE,
                ZetarianoLexer.FALSE);
        agregar(colores, COLOR_NUMERO, ZetarianoLexer.DOUBLE_LIT, ZetarianoLexer.INT_LIT);
        agregar(colores, COLOR_TEXTO, ZetarianoLexer.STRING_LIT, ZetarianoLexer.CHAR_LIT);
        agregar(colores, COLOR_OPERADOR, ZetarianoLexer.LLAVE_IZQ, ZetarianoLexer.LLAVE_DER,
                ZetarianoLexer.PAR_IZQ, ZetarianoLexer.PAR_DER, ZetarianoLexer.COR_IZQ,
                ZetarianoLexer.COR_DER, ZetarianoLexer.PUNTO_COMA, ZetarianoLexer.COMA,
                ZetarianoLexer.PUNTO, ZetarianoLexer.ARROBA, ZetarianoLexer.INTERROGACION,
                ZetarianoLexer.DOS_PUNTOS, ZetarianoLexer.INC, ZetarianoLexer.DEC,
                ZetarianoLexer.MAS_IGUAL, ZetarianoLexer.MENOS_IGUAL, ZetarianoLexer.MULT_IGUAL,
                ZetarianoLexer.DIV_IGUAL, ZetarianoLexer.IGUAL, ZetarianoLexer.DIFERENTE,
                ZetarianoLexer.MENOR_IGUAL, ZetarianoLexer.MAYOR_IGUAL, ZetarianoLexer.MENOR,
                ZetarianoLexer.MAYOR, ZetarianoLexer.AND, ZetarianoLexer.OR,
                ZetarianoLexer.NOT, ZetarianoLexer.ASIGNACION, ZetarianoLexer.MAS,
                ZetarianoLexer.MENOS, ZetarianoLexer.MULT, ZetarianoLexer.DIV, ZetarianoLexer.MOD);
        return new ConfiguracionLexer(ZetarianoLexer::new, Map.copyOf(colores), Set.of(), true);
    }

    private static void agregar(Map<Integer, Color> colores, Color color, int... tipos) {
        for (int tipo : tipos) colores.put(tipo, color);
    }

    @FunctionalInterface
    private interface FabricaLexer {
        Lexer crear(CharStream entrada);
    }

    private record ConfiguracionLexer(FabricaLexer fabrica, Map<Integer, Color> colores,
                                      Set<Integer> comentarios, boolean comentariosOmitidos) {
    }

    private record Estilo(Color color, boolean cursiva) {
    }
}
