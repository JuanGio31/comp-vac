parser grammar PigLatinParser;

options {
    tokenVocab = PigLatinLexer;
}

program
    : importar* seccionVariables? seccionPrincipal EOF
    ;

importar
    : IMPORTAR rutaImportacion SEMI
    ;

rutaImportacion
    : ID (DOT ID)*
    ;

seccionVariables
    : VARIABILES (decl SEMI)*
    ;

seccionPrincipal
    : MAIOR block* FINISPL SEMI
    ;

// stmt (bloques)
block
    : decl SEMI
    | assign SEMI
    | postfixStmt SEMI
    | callStmt SEMI
    | siStmt
    | loops
    | input SEMI
    | output SEMI
    | PERGE SEMI
    | INTERRUMPE SEMI
    ;

// declaraciones
decl
    : varDecl
    | arrDecl
    ;

varDecl
    : ESTO ID COLON (type inicializador? | nuevoObjeto (COLON type)? | NULL COLON type)
    ;

arrDecl
    : SERIES ID LBRACKET expr RBRACKET COLON type (ASSIGN? arrInitializer)?
    ;

inicializador
    :  expr
    |  arrInitializer
    ;

arrInitializer
    : LBRACE (itemInitializer (COMMA itemInitializer)*)? RBRACE
    ;

itemInitializer
    : expr
    | arrInitializer
    ;

type
    : NUMERUS
    | TEXTUM
    | DECIMALIS
    | LITTERA
    | BOOL
    | ID
    ;

//asignaciones y acceso
assign
    : accessVar ASSIGN expr
    ;

postfixStmt
    : accessVar (INC | DEC)
    ;

callStmt
    : accessVar
    ;

accessVar
    : ID sufijoAcceso*
    ;

sufijoAcceso
    : LBRACKET expr RBRACKET
    | LPAREN argsList? RPAREN
    | DOT ID
    ;

argsList
    : expr (COMMA expr)*
    ;

//condicionales
siStmt
    : siSimple aliterWithAgs* aliter?
    ;

siSimple
    : SI LPAREN expr RPAREN LBRACE block* RBRACE
    ;

aliterWithAgs
    : ALITER LPAREN expr RPAREN LBRACE block* RBRACE
    ;

aliter
    : ALITER LBRACE block* RBRACE
    ;

//ciclos
loops
    : dum
    | facere
    | per
    ;

dum
    : DUM LPAREN expr RPAREN LBRACE block* RBRACE
    ;

facere
    : FACERE LBRACE block* RBRACE DUM LPAREN expr RPAREN SEMI
    ;

per
    : PER LPAREN initPer SEMI expr SEMI actPer RPAREN LBRACE block* RBRACE
    ;

initPer
    : varDecl
    | assign
    ;

actPer
    : assign
    | postfixStmt
    ;

//entrada/salida
input
    : INPUT
    | accessVar INPUT
    ;

output
    : OUTPUT expr (OUTPUT expr)*
    ;

//expresiones
expr
    : LPAREN expr RPAREN                            # parens
    | nuevoObjeto                                   # newObject
    | accessVar                                     # varOrCallExpr
    | expr (INC | DEC)                              # postIncDec
    | MINUS expr                                    # unaryMinus
    | NOT expr                                      # logicalNot
    | expr op=(TIMES | DIV | MOD) expr             # mult
    | expr op=(PLUS | MINUS) expr                   # add
    | expr op=(LT | GT | LTEQ | GTEQ) expr          # relational
    | expr op=(EQ | NEQ) expr                       # equality
    | expr AND expr                                 # logicalAnd
    | expr OR expr                                  # logicalOr
    | INT                                           # intLiteral
    | DOUBLE                                        # doubleLiteral
    | STRING                                        # textumLiteral
    | CHAR                                          # litteraLiteral
    | VERUM                                         # verum
    | FALSUS                                        # falsus
    | NULL                                          # nullLiteral
    ;

nuevoObjeto
    : NOVUS ID LPAREN argsList? RPAREN
    ;