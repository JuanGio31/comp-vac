package org.giov.frontend.parser.ylang;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CommonToken;
import org.antlr.v4.runtime.IntStream;
import org.antlr.v4.runtime.Token;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedList;

public class YIndentLexer extends LanguajeYLexer {
    private final LinkedList<Token> tokenQueue = new LinkedList<>();
    private final Deque<Integer> indentStack = new ArrayDeque<>();
    private int lastTokenType = Token.INVALID_TYPE;
    private boolean lineaActualTieneCodigo;
    private boolean ignorarSaltoDespuesComentario;

    /**
     * Inicializa el lexer y establece el nivel base de indentación.
     */
    public YIndentLexer(CharStream input) {
        super(input);
        indentStack.push(0); // Nivel base de indentación
    }

    /**
     * Obtiene el siguiente token y genera los tokens de indentación necesarios.
     */
    @Override
    public Token nextToken() {
        if (!tokenQueue.isEmpty()) {
            return trackToken(tokenQueue.poll());
        }

        Token next = super.nextToken();

        // Al llegar al EOF, cerrar todos los bloques abiertos con DEDENT
        if (next.getType() == Token.EOF) {
            if (lastTokenType != LanguajeYLexer.NEWLINE && lastTokenType != LanguajeYLexer.DEDENT) {
                tokenQueue.add(createToken(LanguajeYLexer.NEWLINE, "\n", next));
            }
            while (indentStack.peek() > 0) {
                indentStack.pop();
                tokenQueue.add(createToken(LanguajeYLexer.DEDENT, "<DEDENT>", next));
            }
            tokenQueue.add(next);
            return trackToken(tokenQueue.poll());
        }

        // Procesar saltos de línea seguidos de espacios/tabulaciones
        if (next.getType() == LanguajeYLexer.NEWLINE) {
            String text = next.getText();
            int lastNewline = text.lastIndexOf('\n');
            String spaces = text.substring(lastNewline + 1);

            if (_input.LA(1) == IntStream.EOF && !ignorarSaltoDespuesComentario) {
                return trackToken(next);
            }

            int indent = countIndent(spaces);
            boolean siguienteLineaEsComentario = empiezaComentario();

            if (ignorarSaltoDespuesComentario) {
                ignorarSaltoDespuesComentario = false;
                if (!siguienteLineaEsComentario) {
                    agregarCambiosIndentacion(indent, next);
                }
                return tokenQueue.isEmpty() ? nextToken() : trackToken(tokenQueue.poll());
            }

            tokenQueue.add(next); // Mantener el NEWLINE para cerrar la sentencia anterior
            if (!siguienteLineaEsComentario) {
                agregarCambiosIndentacion(indent, next);
            }
            return trackToken(tokenQueue.poll());
        }

        return trackToken(next);
    }

    /**
     * Registra el tipo del token y lo devuelve.
     */
    private Token trackToken(Token token) {
        if (token.getChannel() == Token.DEFAULT_CHANNEL) {
            if (token.getType() == LanguajeYLexer.NEWLINE) {
                lineaActualTieneCodigo = false;
            } else if (token.getType() != LanguajeYLexer.INDENT
                    && token.getType() != LanguajeYLexer.DEDENT
                    && token.getType() != Token.EOF) {
                lineaActualTieneCodigo = true;
            }
            if (token.getType() != Token.EOF) {
                lastTokenType = token.getType();
            }
        } else if (token.getType() == LanguajeYLexer.COMMENT
                || token.getType() == LanguajeYLexer.LINE_COMMENT) {
            ignorarSaltoDespuesComentario = !lineaActualTieneCodigo;
        }
        return token;
    }

    private boolean empiezaComentario() {
        return _input.LA(1) == '/' && _input.LA(2) == '/'
                || _input.LA(1) == '#' && _input.LA(2) == '#';
    }

    private void agregarCambiosIndentacion(int indent, Token base) {
        int currentIndent = indentStack.peek();
        if (indent > currentIndent) {
            indentStack.push(indent);
            tokenQueue.add(createToken(LanguajeYLexer.INDENT, "<INDENT>", base));
        } else if (indent < currentIndent) {
            while (!indentStack.isEmpty() && indentStack.peek() > indent) {
                indentStack.pop();
                tokenQueue.add(createToken(LanguajeYLexer.DEDENT, "<DEDENT>", base));
            }
        }
    }

    /**
     * Calcula la indentación, contando cada tabulación como cuatro espacios.
     */
    private int countIndent(String spaces) {
        int count = 0;
        for (char c : spaces.toCharArray()) {
            count += (c == '\t') ? 4 : 1; // 1 tabulación = 4 espacios
        }
        return count;
    }

    /**
     * Crea un token sintético conservando la ubicación del token base.
     */
    private CommonToken createToken(int type, String text, Token base) {
        CommonToken token = new CommonToken(base);
        token.setType(type);
        token.setText(text);
        token.setLine(base.getLine());
        token.setCharPositionInLine(base.getCharPositionInLine());
        return token;
    }
}