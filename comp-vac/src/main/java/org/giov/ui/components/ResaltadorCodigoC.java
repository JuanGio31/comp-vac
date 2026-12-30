package org.giov.ui.components;

import javax.swing.JTextPane;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.Color;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ResaltadorCodigoC {

    private static final Set<String> TIPOS = Set.of(
            "char", "double", "float", "int", "long", "short", "signed", "unsigned", "void"
    );
    private static final Set<String> PALABRAS_RESERVADAS = Set.of(
            "auto", "break", "case", "const", "continue", "default", "do", "else", "enum",
            "extern", "for", "goto", "if", "inline", "register", "restrict", "return", "sizeof",
            "static", "struct", "switch", "typedef", "union", "volatile", "while"
    );
    private static final Pattern NUMERO = Pattern.compile(
            "(?:0[xX][0-9a-fA-F']+|0[bB][01']+|(?:[0-9][0-9']*(?:\\.[0-9']*)?|\\.[0-9][0-9']*)(?:[eE][+-]?[0-9][0-9']*)?)[uUlLfF]*"
    );

    private static final SimpleAttributeSet TIPO = estilo(new Color(0x4EC9B0), true);
    private static final SimpleAttributeSet PALABRA = estilo(new Color(0x569CD6), true);
    private static final SimpleAttributeSet CADENA = estilo(new Color(0xCE9178), false);
    private static final SimpleAttributeSet CARACTER = estilo(new Color(0xD7BA7D), false);
    private static final SimpleAttributeSet NUMERO_ESTILO = estilo(new Color(0xB5CEA8), false);
    private static final SimpleAttributeSet COMENTARIO = estilo(new Color(0x6A9955), false);
    private static final SimpleAttributeSet DIRECTIVA = estilo(new Color(0xC586C0), true);
    private static final SimpleAttributeSet FUNCION = estilo(new Color(0xDCDCAA), false);

    private ResaltadorCodigoC() {
    }

    static void resaltar(JTextPane pane) {
        StyledDocument documento = pane.getStyledDocument();
        String codigo = pane.getText();
        Matcher numeros = NUMERO.matcher(codigo);

        for (int i = 0; i < codigo.length();) {
            char actual = codigo.charAt(i);
            if (Character.isWhitespace(actual)) {
                i++;
            } else if (esInicioDirectiva(codigo, i)) {
                int fin = finDeLinea(codigo, i);
                aplicar(documento, i, fin - i, DIRECTIVA);
                i = fin;
            } else if (actual == '/' && i + 1 < codigo.length() && codigo.charAt(i + 1) == '/') {
                int fin = finDeLinea(codigo, i);
                aplicar(documento, i, fin - i, COMENTARIO);
                i = fin;
            } else if (actual == '/' && i + 1 < codigo.length() && codigo.charAt(i + 1) == '*') {
                int cierre = codigo.indexOf("*/", i + 2);
                int fin = cierre < 0 ? codigo.length() : cierre + 2;
                aplicar(documento, i, fin - i, COMENTARIO);
                i = fin;
            } else if (actual == '"' || actual == '\'') {
                int fin = finDeLiteral(codigo, i, actual);
                aplicar(documento, i, fin - i, actual == '"' ? CADENA : CARACTER);
                i = fin;
            } else if (Character.isDigit(actual)
                    || actual == '.' && i + 1 < codigo.length() && Character.isDigit(codigo.charAt(i + 1))) {
                numeros.region(i, codigo.length());
                if (numeros.lookingAt()) {
                    int fin = numeros.end();
                    aplicar(documento, i, fin - i, NUMERO_ESTILO);
                    i = fin;
                } else {
                    i++;
                }
            } else if (esInicioIdentificador(actual)) {
                int fin = i + 1;
                while (fin < codigo.length() && esParteIdentificador(codigo.charAt(fin))) fin++;
                String identificador = codigo.substring(i, fin);
                if (TIPOS.contains(identificador)) {
                    aplicar(documento, i, fin - i, TIPO);
                } else if (PALABRAS_RESERVADAS.contains(identificador)) {
                    aplicar(documento, i, fin - i, PALABRA);
                } else if ("true".equals(identificador) || "false".equals(identificador)) {
                    aplicar(documento, i, fin - i, NUMERO_ESTILO);
                } else if (esLlamada(codigo, fin)) {
                    aplicar(documento, i, fin - i, FUNCION);
                }
                i = fin;
            } else {
                i++;
            }
        }
    }

    private static SimpleAttributeSet estilo(Color color, boolean negrita) {
        SimpleAttributeSet atributos = new SimpleAttributeSet();
        StyleConstants.setForeground(atributos, color);
        StyleConstants.setBold(atributos, negrita);
        return atributos;
    }

    private static void aplicar(StyledDocument documento, int inicio, int longitud,
                                SimpleAttributeSet atributos) {
        documento.setCharacterAttributes(inicio, longitud, atributos, false);
    }

    private static boolean esInicioDirectiva(String codigo, int indice) {
        if (codigo.charAt(indice) != '#') return false;
        for (int i = indice - 1; i >= 0 && codigo.charAt(i) != '\n'; i--) {
            if (!Character.isWhitespace(codigo.charAt(i))) return false;
        }
        return true;
    }

    private static int finDeLinea(String codigo, int inicio) {
        int fin = codigo.indexOf('\n', inicio);
        return fin < 0 ? codigo.length() : fin;
    }

    private static int finDeLiteral(String codigo, int inicio, char delimitador) {
        boolean escape = false;
        for (int i = inicio + 1; i < codigo.length(); i++) {
            char actual = codigo.charAt(i);
            if (escape) {
                escape = false;
            } else if (actual == '\\') {
                escape = true;
            } else if (actual == delimitador) {
                return i + 1;
            }
        }
        return codigo.length();
    }

    private static boolean esInicioIdentificador(char caracter) {
        return Character.isLetter(caracter) || caracter == '_';
    }

    private static boolean esParteIdentificador(char caracter) {
        return Character.isLetterOrDigit(caracter) || caracter == '_';
    }

    private static boolean esLlamada(String codigo, int indice) {
        while (indice < codigo.length() && Character.isWhitespace(codigo.charAt(indice))) indice++;
        return indice < codigo.length() && codigo.charAt(indice) == '(';
    }
}