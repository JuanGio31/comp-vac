package org.giov.backend.c;

import java.util.regex.Pattern;

final class LiteralesC {

    private static final Pattern ENTERO = Pattern.compile("[-+]?\\d+");
    private static final Pattern DECIMAL = Pattern.compile(
            "[-+]?(?:(?:\\d+\\.\\d*)|(?:\\.\\d+)|(?:\\d+))(?:[eE][-+]?\\d+)?");

    private LiteralesC() {
    }

    static boolean esLiteral(String s) {
        if (s == null) return false;
        if (s.equals("true") || s.equals("false")) return true;
        if (esCadenaLiteral(s) || esCaracterLiteral(s)) return true;
        return esNumeroEntero(s) || esNumeroDecimal(s);
    }

    static boolean esNumeroEntero(String s) {
        return s != null && ENTERO.matcher(s).matches();
    }

    static boolean esNumeroDecimal(String s) {
        if (s == null || ENTERO.matcher(s).matches()) return false;
        return DECIMAL.matcher(s).matches() && s.matches(".*[.eE].*");
    }

    static boolean esCadenaLiteral(String s) {
        return s != null && s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"");
    }

    static boolean esCaracterLiteral(String s) {
        return s != null && s.length() >= 2 && s.startsWith("'") && s.endsWith("'");
    }

    static String aCodigoC(String s) {
        if (s.equals("true")) return "1";
        if (s.equals("false")) return "0";
        if (esCaracterLiteral(s)) {
            String caracter = decodificar(s);
            return caracter.isEmpty() ? "0" : Integer.toString(caracter.codePointAt(0));
        }
        return s;
    }

    static String decodificar(String literal) {
        String contenido = literal.substring(1, literal.length() - 1);
        StringBuilder resultado = new StringBuilder();
        for (int i = 0; i < contenido.length(); i++) {
            char caracter = contenido.charAt(i);
            if (caracter != '\\' || i + 1 >= contenido.length()) {
                resultado.append(caracter);
                continue;
            }
            char escapado = contenido.charAt(++i);
            switch (escapado) {
                case 'n' -> resultado.append('\n');
                case 'r' -> resultado.append('\r');
                case 't' -> resultado.append('\t');
                case 'b' -> resultado.append('\b');
                case 'f' -> resultado.append('\f');
                case '0' -> resultado.append('\0');
                case '\\' -> resultado.append('\\');
                case '"' -> resultado.append('"');
                case '\'' -> resultado.append('\'');
                case 'u' -> {
                    if (i + 4 < contenido.length()) {
                        int codigo = 0;
                        boolean esUnicode = true;
                        for (int j = 1; j <= 4; j++) {
                            int digito = Character.digit(contenido.charAt(i + j), 16);
                            if (digito < 0) {
                                esUnicode = false;
                                break;
                            }
                            codigo = codigo * 16 + digito;
                        }
                        if (esUnicode) {
                            resultado.append((char) codigo);
                            i += 4;
                        } else {
                            resultado.append(escapado);
                        }
                    } else {
                        resultado.append(escapado);
                    }
                }
                default -> resultado.append(escapado);
            }
        }
        return resultado.toString();
    }
}