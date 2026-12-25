parser grammar ZetarianoParser;

options {
    tokenVocab = ZetarianoLexer;
}

programa
    : packageDeclaration importDeclaration* definicionClase EOF
    ;

packageDeclaration
    : PACKAGE rutaImportacion PUNTO_COMA
    ;

importDeclaration
    : IMPORT rutaImportacion (PUNTO MULT)? PUNTO_COMA
    ;

rutaImportacion
    : ID (PUNTO ID)*
    ;

definicionClase
    : modificadorAcceso? CLASS ID (EXTENDS ID)? LLAVE_IZQ miembroClase* LLAVE_DER
    ;

modificadorAcceso
    : PUBLIC
    | PRIVATE
    | PROTECTED
    ;

miembroClase
    : declaracionAtributo
    | declaracionConstructor
    | declaracionMetodo
    ;

//atributos, constructores y metodos
declaracionAtributo
    : modificadorAcceso? declaracionVariable PUNTO_COMA
    ;

declaracionConstructor
    : modificadorAcceso? ID PAR_IZQ listaParametros? PAR_DER bloque
    ;

declaracionMetodo
    : anotacionOverride? modificadorAcceso? tipoRetorno ID PAR_IZQ listaParametros? PAR_DER bloque
    ;

anotacionOverride
    : ARROBA OVERRIDE
    ;

listaParametros
    : parametro (COMA parametro)*
    ;

parametro
    : tipo ID
    ;

tipoRetorno
    : VOID
    | tipo
    ;

tipo
    : tipoBase (COR_IZQ COR_DER)*
    ;

tipoBase
    : INT
    | DOUBLE
    | CHAR
    | BOOLEAN
    | STRING
    | ID
    ;

//bloques/sentencias
bloque
    : LLAVE_IZQ sentencia* LLAVE_DER
    ;

cuerpoControl
    : bloque
    | sentencia
    ;

sentencia
    : bloque                                        # StmtBloque
    | declaracionVariable PUNTO_COMA                # StmtDeclaracion
    | asignacion PUNTO_COMA                         # StmtAsignacion
    | expresionPostfija PUNTO_COMA                  # StmtIncDec
    | accesoObjeto PUNTO_COMA                       # StmtLlamadaObjeto
    | sentenciaIf                                   # StmtIf
    | sentenciaSwitch                               # StmtSwitch
    | sentenciaFor                                  # StmtFor
    | sentenciaWhile                                # StmtWhile
    | sentenciaDoWhile                              # StmtDoWhile
    | imprimirStmt PUNTO_COMA                       # StmtImprimir
    | leerStmt PUNTO_COMA                           # StmtLeer
    | RETURN expresion? PUNTO_COMA                  # StmtReturn
    | BREAK PUNTO_COMA                              # StmtBreak
    | CONTINUE PUNTO_COMA                           # StmtContinue
    | PUNTO_COMA                                    # StmtVacia
    ;

//decl y asig
declaracionVariable
    : tipo declaradorVar (COMA declaradorVar)*
    ;

declaradorVar
    : ID (ASIGNACION inicializador)?
    ;

inicializador
    : expresion
    | inicializadorArreglo
    ;

inicializadorArreglo
    : LLAVE_IZQ (inicializador (COMA inicializador)*)? LLAVE_DER
    ;

asignacion
    : destinoAsignacion operadorAsignacion expresion
    ;

destinoAsignacion
    : (ID | THIS) (COR_IZQ expresion COR_DER | PUNTO ID)*
    ;

operadorAsignacion
    : ASIGNACION
    | MAS_IGUAL
    | MENOS_IGUAL
    | MULT_IGUAL
    | DIV_IGUAL
    ;

expresionPostfija
    : destinoAsignacion (INC | DEC)
    ;

//condicionales
sentenciaIf
    : IF PAR_IZQ expresion PAR_DER cuerpoControl (ELSE cuerpoControl)?
    ;

sentenciaSwitch
    : SWITCH PAR_IZQ expresion PAR_DER LLAVE_IZQ casoSwitch* casoDefault? LLAVE_DER
    ;

casoSwitch
    : CASE expresion DOS_PUNTOS sentencia*
    ;

casoDefault
    : DEFAULT DOS_PUNTOS sentencia*
    ;

//ciclos
sentenciaFor
    : FOR PAR_IZQ initFor? PUNTO_COMA expresion? PUNTO_COMA actFor? PAR_DER cuerpoControl
    ;

initFor
    : declaracionVariable
    | listaExpresionesFor
    ;

actFor
    : listaExpresionesFor
    ;

listaExpresionesFor
    : itemFor (COMA itemFor)*
    ;

itemFor
    : asignacion
    | expresionPostfija
    ;

sentenciaWhile
    : WHILE PAR_IZQ expresion PAR_DER cuerpoControl
    ;

sentenciaDoWhile
    : DO bloque WHILE PAR_IZQ expresion PAR_DER PUNTO_COMA
    ;

// func sistema
imprimirStmt
    : (PRINTLN | PRINT) PAR_IZQ expresion? PAR_DER
    ;

leerStmt
    : READLN PAR_IZQ PAR_DER
    ;

expresion
    : PAR_IZQ expresion PAR_DER                                 # ExprParentesis
    | NEW ID PAR_IZQ listaArgumentos? PAR_DER                   # ExprNuevoObjeto
    | NEW tipoBase (COR_IZQ expresion COR_DER)+                 # ExprNuevoArreglo
    | accesoObjeto                                              # ExprAcceso
    | expresion (INC | DEC)                                     # ExprPostIncDec
    | (NOT | MENOS | MAS | INC | DEC) expresion                 # ExprUnaria
    | expresion (MULT | DIV | MOD) expresion                    # ExprMultiplicativa
    | expresion (MAS | MENOS) expresion                         # ExprAditiva
    | expresion (MENOR | MAYOR | MENOR_IGUAL | MAYOR_IGUAL) expresion # ExprRelacional
    | expresion (IGUAL | DIFERENTE) expresion                   # ExprIgualdad
    | expresion AND expresion                                   # ExprAnd
    | expresion OR expresion                                    # ExprOr
    | <assoc=right> expresion INTERROGACION expresion DOS_PUNTOS expresion # ExprTernaria
    | leerStmt                                                  # ExprLeer
    | literal                                                   # ExprLiteral
    ;

accesoObjeto
    : (ID | THIS) sufijoAcceso*
    ;

sufijoAcceso
    : PAR_IZQ listaArgumentos? PAR_DER
    | COR_IZQ expresion COR_DER
    | PUNTO ID
    ;

listaArgumentos
    : expresion (COMA expresion)*
    ;

literal
    : INT_LIT
    | DOUBLE_LIT
    | STRING_LIT
    | CHAR_LIT
    | TRUE
    | FALSE
    | NULL
    ;