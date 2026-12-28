parser grammar LanguajeYParser;

options {
	tokenVocab = LanguajeYLexer;
}

programa: NEWLINE* package NEWLINE* imports* NEWLINE* (seccionEstructuras (NEWLINE* seccionFunciones)? | seccionFunciones) EOF;

//package - imports
package: PACKAGE rutaImportacion NEWLINE
    ;

imports: IMPORT rutaImportacion (DOT TIMES)? NEWLINE
    ;

rutaImportacion
    : ID (DOT ID)*
    ;

//estructuras
seccionEstructuras: SEC_ESTRUCTURAS NEWLINE+ defEstructura+;

seccionFunciones: SEC_FUNCIONES NEWLINE+ defFuncion+;

defEstructura:
	ESTRUCTURA ID COLON NEWLINE INDENT miembroEstructura+ DEDENT;

miembroEstructura: tipoBase ID dimensionesExpr? NEWLINE;

// funciones
defFuncion:
	DEFINIR ID LPAREN listaParametros? RPAREN (
		ARROW tipoRetorno
	)? COLON bloque;

listaParametros: parametro (COMMA parametro)*;

parametro:
	tipoBase ID
	| LBRACKET RBRACKET tipoBase ID
	| LBRACE RBRACE ID ID;

tipoRetorno: tipoBase;

tipoBase:
	ENTERO
	| FLOTANTE
	| CADENA
	| CARACTER
	| BOOL
	| ID;

bloque: NEWLINE INDENT sentencia+ DEDENT;

// sentencias
sentencia:
	defEstructura
	| declaracionVariable NEWLINE
	| asignacion NEWLINE
	| llamadaFuncion NEWLINE
	| sentenciaSi
	| sentenciaElegir
	| sentenciaPara
	| sentenciaMientras
	| sentenciaHacerMientras
	| imprimirStmt NEWLINE
	| leerStmt NEWLINE
	| retornarStmt NEWLINE
	| ROMPER NEWLINE
	| CONTINUAR NEWLINE;

// Declaración de variables, arreglos y estructuras
declaracionVariable:
	tipoBase ID dimensionesExpr? (ASSIGN valorInicializacion)?;

dimensionesExpr: (LBRACKET expresion RBRACKET)+;

valorInicializacion:
	expresion
	| listaInicializacion;

listaInicializacion:
	LBRACE valorInicializacion (COMMA valorInicializacion)* RBRACE;

// Asignación y acceso a arreglos / atributos
asignacion:
	accesoVariable ASSIGN expresion
	| accesoVariable (INC | DEC);

accesoVariable: ID (LBRACKET expresion RBRACKET | (DOT | COLON) ID)*;

// condicionales
sentenciaSi:
	SI LPAREN expresion RPAREN ENTONCES bloque (
		SINO LPAREN expresion RPAREN ENTONCES bloque
	)* (CONTRARIO bloque)?;

sentenciaElegir:
	ELEGIR LPAREN expresion RPAREN COLON NEWLINE INDENT casoElegir+ casoSiempre? DEDENT;

casoElegir: CASO expresion COLON bloque;

casoSiempre: SIEMPRE COLON bloque;

sentenciaPara:
	PARA LPAREN initPara SEMI expresion SEMI actPara RPAREN COLON bloque;

initPara: declaracionVariable | asignacion;

actPara: asignacion;

sentenciaMientras:
	MIENTRAS LPAREN expresion RPAREN HACER bloque;

sentenciaHacerMientras:
	HACER COLON bloque MIENTRAS LPAREN expresion RPAREN NEWLINE;

// llamadas a funcion
llamadaFuncion: ID LPAREN listaArgumentos? RPAREN;

listaArgumentos: expresion (COMMA expresion)*;

imprimirStmt: IMPRIMIR LPAREN expresion RPAREN;

leerStmt: LEER LPAREN RPAREN;

retornarStmt: RETORNAR expresion?;

// expresiones
expresion:
	LPAREN expresion RPAREN											# ExprParentesis
	| (NOT | MINUS) expresion											# ExprUnaria
	| expresion (INC | DEC)												# ExprPostfijo
	| expresion (TIMES | DIV | MOD) expresion							# ExprMultiplicativa
	| expresion (PLUS | MINUS) expresion									# ExprAditiva
	| expresion (LT | GT | LTEQ | GTEQ) expresion	# ExprRelacional
	| expresion (EQ | NEQ) expresion							# ExprIgualdad
	| expresion AND expresion											# ExprAnd
	| expresion OR expresion											# ExprOr
	| llamadaFuncion													# ExprLlamada
	| leerStmt															# ExprLeer
	| accesoVariable													# ExprVariable
	| literal															# ExprLiteral;

literal:
	INT
	| FLOAT
	| STRING
	| CHAR
	| VERDADERO
	| FALSO;