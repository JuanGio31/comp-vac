package org.giov.ui.components;

import javax.swing.JTextPane;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.Color;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ResaltadorCodigoRiscV {

    private static final Set<String> INSTRUCCIONES = Set.of(
            "add", "addi", "and", "andi", "auipc", "beq", "beqz", "bge", "bgeu", "blt",
            "bltu", "bne", "bnez", "call", "div", "divu", "ecall", "fadd.s", "fadd.d",
            "fclass.s", "fclass.d", "fcvt.s.w", "fcvt.w.s", "fcvt.d.w", "fcvt.w.d", "fdiv.s",
            "fdiv.d", "feq.s", "feq.d", "fle.s", "fle.d", "flt.s", "flt.d", "fmul.s",
            "fmul.d", "fmv.s", "fmv.d", "fmv.w.x", "fmv.x.w", "fmv.d.x", "fmv.x.d",
            "fneg.s", "fneg.d", "fsgnj.s", "fsgnj.d", "fsub.s", "fsub.d", "j", "jal",
            "jalr", "jr", "lb", "lbu", "lh", "lhu", "li", "lla", "lw", "mv", "mul",
            "mulh", "mulhu", "neg", "nop", "not", "or", "ori", "rem", "remu", "ret",
            "sb", "seqz", "sgt", "sgtz", "sh", "sll", "slli", "slt", "slti", "sltiu",
            "sltu", "snez", "srai", "sra", "srl", "srli", "sub", "sw", "xori", "xor"
    );
    private static final Set<String> REGISTROS = Set.of(
            "zero", "ra", "sp", "gp", "tp", "fp",
            "a0", "a1", "a2", "a3", "a4", "a5", "a6", "a7",
            "s0", "s1", "s2", "s3", "s4", "s5", "s6", "s7", "s8", "s9", "s10", "s11",
            "t0", "t1", "t2", "t3", "t4", "t5", "t6",
            "ft0", "ft1", "ft2", "ft3", "ft4", "ft5", "ft6", "ft7", "ft8", "ft9", "ft10", "ft11",
            "fs0", "fs1", "fs2", "fs3", "fs4", "fs5", "fs6", "fs7", "fs8", "fs9", "fs10", "fs11",
            "fa0", "fa1", "fa2", "fa3", "fa4", "fa5", "fa6", "fa7"
    );
    private static final Pattern NUMERO = Pattern.compile(
            "(?:0[xX][0-9a-fA-F]+|(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?)"
    );

    private static final SimpleAttributeSet DIRECTIVA = estilo(new Color(0xC586C0), true);
    private static final SimpleAttributeSet ETIQUETA = estilo(new Color(0xDCDCAA), false);
    private static final SimpleAttributeSet INSTRUCCION = estilo(new Color(0x569CD6), true);
    private static final SimpleAttributeSet REGISTRO = estilo(new Color(0x4EC9B0), false);
    private static final SimpleAttributeSet NUMERO_ESTILO = estilo(new Color(0xB5CEA8), false);
    private static final SimpleAttributeSet CADENA = estilo(new Color(0xCE9178), false);
    private static final SimpleAttributeSet COMENTARIO = estilo(new Color(0x6A9955), false);

    private ResaltadorCodigoRiscV() {
    }

    static void resaltar(JTextPane pane) {
        StyledDocument documento = pane.getStyledDocument();
        String codigo = pane.getText();
        Matcher numeros = NUMERO.matcher(codigo);

        for (int linea = 0; linea < codigo.length();) {
            int finLinea = codigo.indexOf('\n', linea);
            if (finLinea < 0) finLinea = codigo.length();
            resaltarLinea(documento, codigo, linea, finLinea, numeros);
            linea = finLinea + 1;
        }
    }

    private static void resaltarLinea(StyledDocument documento, String codigo, int inicio, int fin,
                                      Matcher numeros) {
        boolean esperaInstruccion = true;
        for (int i = inicio; i < fin;) {
            char actual = codigo.charAt(i);
            if (Character.isWhitespace(actual)) {
                i++;
            } else if (actual == '#') {
                aplicar(documento, i, fin - i, COMENTARIO);
                return;
            } else if (actual == '"' || actual == '\'') {
                int cierre = finDeLiteral(codigo, i, fin, actual);
                aplicar(documento, i, cierre - i, CADENA);
                i = cierre;
                esperaInstruccion = false;
            } else if (Character.isDigit(actual)
                    || actual == '.' && i + 1 < fin && Character.isDigit(codigo.charAt(i + 1))) {
                numeros.region(i, fin);
                if (numeros.lookingAt()) {
                    int cierre = numeros.end();
                    aplicar(documento, i, cierre - i, NUMERO_ESTILO);
                    i = cierre;
                } else {
                    i++;
                }
                esperaInstruccion = false;
            } else if (esInicioIdentificador(actual)) {
                int cierre = i + 1;
                while (cierre < fin && esParteIdentificador(codigo.charAt(cierre))) cierre++;
                String token = codigo.substring(i, cierre);
                if (cierre < fin && codigo.charAt(cierre) == ':') {
                    aplicar(documento, i, cierre - i, ETIQUETA);
                    i = cierre + 1;
                } else if (token.startsWith(".")) {
                    aplicar(documento, i, cierre - i, DIRECTIVA);
                    i = cierre;
                    esperaInstruccion = false;
                } else {
                    if (esperaInstruccion && INSTRUCCIONES.contains(token)) {
                        aplicar(documento, i, cierre - i, INSTRUCCION);
                    } else if (esRegistro(token)) {
                        aplicar(documento, i, cierre - i, REGISTRO);
                    }
                    esperaInstruccion = false;
                    i = cierre;
                }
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

    private static int finDeLiteral(String codigo, int inicio, int limite, char delimitador) {
        boolean escape = false;
        for (int i = inicio + 1; i < limite; i++) {
            char actual = codigo.charAt(i);
            if (escape) {
                escape = false;
            } else if (actual == '\\') {
                escape = true;
            } else if (actual == delimitador) {
                return i + 1;
            }
        }
        return limite;
    }

    private static boolean esInicioIdentificador(char caracter) {
        return Character.isLetter(caracter) || caracter == '_' || caracter == '.';
    }

    private static boolean esParteIdentificador(char caracter) {
        return Character.isLetterOrDigit(caracter) || caracter == '_' || caracter == '.';
    }

    private static boolean esRegistro(String token) {
        if (REGISTROS.contains(token)) return true;
        return token.matches("x(?:[0-9]|[12][0-9]|3[01])")
                || token.matches("f(?:[0-9]|[12][0-9]|3[01])");
    }
}