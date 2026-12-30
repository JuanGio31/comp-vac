lexer grammar PigLatinLexer;

// KEYWORDS
IMPORTAR    : 'import' ;
VARIABILES  : 'VARIABILES>' ;
MAIOR       : 'MAIOR>' ;
FINISPL     : 'FINIS' ;
ESTO        : 'esto' ;
SERIES      : 'series' ;
NOVUS       : 'novus' ;
NULL        : 'null' ;
VERUM       : 'verum' ;
FALSUS      : 'falsus' ;
NUMERUS     : 'numerus' ;
TEXTUM      : 'textum' ;
DECIMALIS   : 'decimalis' ;
LITTERA     : 'littera' ;
BOOL        : 'bool' ;
SI          : 'si' ;
ALITER      : 'aliter' ;
FINIS       : 'finis' ;
DUM         : 'dum' ;
FACERE      : 'facere' ;
PER         : 'per' ;
PERGE       : 'perge' ;
INTERRUMPE  : 'interrumpe' ;

//symbols
INC         : '++' ;
DEC         : '--' ;
GTEQ        : '>=' ;
LTEQ        : '<=' ;
EQ          : '==' ;
NEQ         : '!=' ;
AND         : '&&' ;
OR          : '||' ;
INPUT       : '<<' ;
OUTPUT      : '>>' ;

MINUS       : '-' ;
PLUS        : '+' ;
TIMES       : '*' ;
DIV         : '/' ;
MOD         : '%' ;
NOT         : '!' ;
LT          : '<' ;
GT          : '>' ;
SEMI        : ';' ;
COLON       : ':' ;
LPAREN      : '(' ;
RPAREN      : ')' ;
LBRACKET    : '[' ;
RBRACKET    : ']' ;
LBRACE      : '{' ;
RBRACE      : '}' ;
COMMA       : ',' ;
DOT         : '.' ;
ASSIGN      : '=' ;

//id/lit
ID          : LETTER (LETTER | DIGIT)* ;
DOUBLE      : (DIGIT)+ '.' (DIGIT)+ ;
INT         : (DIGIT)+ ;
STRING      : '"' ( ESC_SEQ | ~["\\\r\n] )* '"' ;
CHAR        : '\'' ( ESC_SEQ | ~['\\\r\n] ) '\'' ;

fragment LETTER : [a-zA-Z_] ;
fragment DIGIT  : [0-9] ;

fragment ESC_SEQ
    : '\\' [btnfr"'\\]
    | '\\' 'u' HEX_DIGIT HEX_DIGIT HEX_DIGIT HEX_DIGIT
    ;

fragment HEX_DIGIT : [0-9a-fA-F] ;
//ws comentarios
WS           : [ \t\r\n\u000C]+ -> skip ;
COMMENT      : '##' .*? '##' -> channel(HIDDEN) ;
BLOCK_COMMENT: '/*' .*? '*/' -> channel(HIDDEN) ;
LINE_COMMENT : '//' ~[\r\n]* -> channel(HIDDEN) ;