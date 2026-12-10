package org.giov.ylang;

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

    /** Inicializa el lexer y establece el nivel base de indentación. */
    public YIndentLexer(CharStream input) {
        super(input);
        indentStack.push(0); // Nivel base de indentación
    }

    /** Obtiene el siguiente token y genera los tokens de indentación necesarios. */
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

            if (_input.LA(1) == IntStream.EOF) {
                return trackToken(next);
            }

            int indent = countIndent(spaces);
            int currentIndent = indentStack.peek();

            tokenQueue.add(next); // Mantener el NEWLINE para cerrar la sentencia anterior

            if (indent > currentIndent) {
                indentStack.push(indent);
                tokenQueue.add(createToken(LanguajeYLexer.INDENT, "<INDENT>", next));
            } else if (indent < currentIndent) {
                while (!indentStack.isEmpty() && indentStack.peek() > indent) {
                    indentStack.pop();
                    tokenQueue.add(createToken(LanguajeYLexer.DEDENT, "<DEDENT>", next));
                }
            }
            return trackToken(tokenQueue.poll());
        }

        return trackToken(next);
    }

    /** Registra el tipo del token y lo devuelve. */
    private Token trackToken(Token token) {
        if (token.getChannel() == Token.DEFAULT_CHANNEL && token.getType() != Token.EOF) {
            lastTokenType = token.getType();
        }
        return token;
    }

    /** Calcula la indentación, contando cada tabulación como cuatro espacios. */
    private int countIndent(String spaces) {
        int count = 0;
        for (char c : spaces.toCharArray()) {
            count += (c == '\t') ? 4 : 1; // 1 tabulación = 4 espacios
        }
        return count;
    }

    /** Crea un token sintético conservando la ubicación del token base. */
    private CommonToken createToken(int type, String text, Token base) {
        CommonToken token = new CommonToken(base);
        token.setType(type);
        token.setText(text);
        token.setLine(base.getLine());
        token.setCharPositionInLine(base.getCharPositionInLine());
        return token;
    }
}