lexer grammar LanguajeYLexer;

tokens {
	INDENT,
	DEDENT
}

// keywords
PACKAGE: 'package';
IMPORT: 'import';
SEC_ESTRUCTURAS: '%estructuras';
SEC_FUNCIONES: '%funciones';
ESTRUCTURA: 'estructura';
DEFINIR: 'definir';
RETORNAR: 'retornar';
ENTERO: 'entero';
FLOTANTE: 'flotante';
CADENA: 'cadena';
CARACTER: 'caracter';
BOOL: 'bool';
VERDADERO: 'verdadero';
FALSO: 'falso';
SI: 'si';
ENTONCES: 'entonces';
SINO: 'sino';
CONTRARIO: 'contrario';
ELEGIR: 'elegir';
CASO: 'caso';
SIEMPRE: 'siempre';
PARA: 'para';
MIENTRAS: 'mientras';
HACER: 'hacer';
CONTINUAR: 'continuar';
ROMPER: 'romper';
IMPRIMIR: 'imprimir';
LEER: 'leer';

// simbolos
ARROW: '->';
COLON: ':';
SEMI: ';';
COMMA: ',';
DOT: '.';
LPAREN: '(';
RPAREN: ')';
LBRACKET: '[';
RBRACKET: ']';
LBRACE: '{';
RBRACE: '}';
INC: '++';
DEC: '--';
EQ: '==';
NEQ: '!=';
LTEQ: '<=';
GTEQ: '>=';
LT: '<';
GT: '>';
AND: '&&';
OR: '||';
NOT: '!';
ASSIGN: '=';
PLUS: '+';
MINUS: '-';
TIMES: '*';
DIV: '/';
MOD: '%';

// id y literales
FLOAT: DIGIT+ '.' DIGIT+;
INT: DIGIT+;
STRING: '"' ( ESC_SEQ | ~["\\\r\n])* '"';
CHAR: '\'' (~['\\\r\n] | '\\' .) '\'';
ID: LETTER (LETTER | DIGIT)*;

// comentarios
COMMENT: '##' .*? '##' -> channel(HIDDEN);
LINE_COMMENT: '//' ~[\r\n]* -> channel(HIDDEN);

NEWLINE: ('\r'? '\n' [ \t]*)+;
WS: [ \t]+ -> skip;

fragment LETTER: [a-zA-Z_];
fragment DIGIT: [0-9];

fragment ESC_SEQ:
	'\\' [btnfr"'\\] // Escapes simples: \b \t \n \f \r \" \' \\
	| '\\' 'u' HEX_DIGIT HEX_DIGIT HEX_DIGIT HEX_DIGIT; // Unicode: \uXXXX

fragment HEX_DIGIT: [0-9a-fA-F];