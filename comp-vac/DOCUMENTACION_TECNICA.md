# Documentación técnica de comp-vac

## 1. Propósito y alcance

`comp-vac` es un compilador educativo con una IDE de escritorio Swing. Recibe proyectos escritos en PigLatin, Y y Zetariano; construye un AST común, realiza análisis semántico y, si no hay errores, genera cuádruplas TAC, una representación textual C3D, código C y ensamblador RISC-V. La IDE permite inspeccionar reportes y ejecutar el C generado o simular el RISC-V.

Esta guía describe la implementación observada en el código y en `pom.xml`; no es una especificación formal de los lenguajes.

## 2. Arquitectura y flujo de compilación

```text
Directorio del proyecto
        │
        ▼
CargadorProyectoAST ── ANTLR lexer/parser + AST builders
        │
        ▼
NodoProyecto / módulos
        │
        ├── recolección de declaraciones y símbolos
        ├── análisis semántico y comprobación de tipos
        │
        └── solo si no hay errores:
              AST → TAC (cuádruplas)
                       ├── Formateador3CD → texto C3D
                       ├── GeneradorC → código C
                       └── GeneradorRiscV → ensamblador RISC-V → RARS
```

1. `Main` inicializa el tema Swing, crea `Controlador` e `IdeView` y, opcionalmente, abre la ruta recibida como primer argumento.
2. `CargadorProyectoAST` busca recursivamente un único archivo `.pig` principal y carga los módulos importados `.y` y `.z`. Si no encuentra exactamente un `.pig`, devuelve un error de carga.
3. Las gramáticas ANTLR y sus builders producen módulos con nodos del AST compartido. Y cuenta con `YIndentLexer`, que emite tokens `INDENT` y `DEDENT` a partir de la indentación.
4. `Controlador.analizar()` recolecta declaraciones y analiza semántica con un contexto que reúne tablas de tipos y símbolos y un reporte de errores.
5. Si el reporte está vacío, el generador recorre el AST y produce TAC; después el controlador crea C3D y genera C y RISC-V. Los resultados se agrupan en `ResultadoAnalisis` para que la interfaz los presente.

El modelo de proyecto espera una carpeta, no un archivo individual: `.pig` es el punto de entrada, y los archivos `.y` y `.z` se cargan mediante las importaciones del proyecto.

## 3. Decisiones de diseño observables

- **Frontends separados y AST común.** PigLatin, Y y Zetariano tienen gramáticas y builders independientes; los resultados se expresan mediante nodos compartidos del paquete `org.giov.frontend.ast`.
- **Recolección previa al análisis.** `NodoProyecto.recolectar()` corre antes de `analizarSemantica()`, lo que permite separar el registro de declaraciones de su validación.
- **Contexto semántico central.** `ColeccionContext` agrupa tipos, símbolos, errores y datos asociados con nodos, sin modificar el AST para almacenar los resultados del análisis.
- **TAC como representación intermedia compartida.** La lista de cuádruplas desacopla el AST de los backends C y RISC-V. C3D es el formato textual de presentación de esas cuádruplas; no es otro backend.
- **Generación condicionada a errores.** El controlador no genera TAC, C3D, C ni RISC-V cuando el reporte de errores contiene diagnósticos del frontend, incluidos los de parsing y análisis semántico.
- **Separación entre interfaz y compilación.** `IdeView` presenta la aplicación y `Controlador` coordina las fases y devuelve un resultado de análisis; paneles específicos muestran errores, tablas, cuádruplas y código.
- **RARS integrado en proceso.** El simulador importa las clases Java de RARS (`Program`, `Options` y `Simulator`) y llama directamente a su API; no inicia `rars.jar` como proceso externo. Para entrada interactiva reemplaza por reflexión el lector interno de RARS con un flujo respaldado por cola bloqueante. Esto liga esa implementación a detalles internos de RARS y requiere revisión si cambia su versión.
- **Interfaz Swing no debe bloquearse durante simulaciones.** La vista RISC-V ejecuta operaciones prolongadas fuera del hilo de eventos de Swing y actualiza la vista con el estado del simulador.

## 4. Componentes y paquetes principales

| Área | Paquete / ubicación | Responsabilidad |
|---|---|---|
| Aplicación | `org.giov.app` | `Main`, coordinación (`Controlador`) y objeto de resultado (`ResultadoAnalisis`). |
| Carga de proyectos | `org.giov.project` | Localiza el `.pig` principal, resuelve importaciones y construye módulos. |
| Gramáticas y builders | `src/main/antlr4/org/giov/frontend/parser` y `org.giov.frontend.parser.*` | Léxico, parsing ANTLR y conversión a AST. |
| AST | `org.giov.frontend.ast` y `org.giov.frontend.ast.nodos.*` | Representa proyectos, declaraciones, expresiones y sentencias. |
| Semántica | `org.giov.frontend.semantic` | Contexto, comprobación de tipos, validación y reporte de errores. |
| Tipos y símbolos | `org.giov.frontend.types` y `org.giov.frontend.symbols.*` | Modelos y tablas utilizados por el análisis. |
| Código intermedio | `org.giov.intermediatecode.tac` y `org.giov.intermediatecode.format` | Genera cuádruplas TAC y las formatea como C3D. |
| Backends | `org.giov.backend.c`, `org.giov.backend.riscv.generador`, `org.giov.backend.memoria` | Traducción desde TAC a C o RISC-V y apoyo a memoria/stack. |
| Simulador | `org.giov.backend.riscv.simulador` | Ensamblado, ejecución por pasos/continua, estado visible y entrada interactiva con RARS. |
| Interfaz | `org.giov.ui`, `org.giov.ui.components`, `org.giov.ui.views` | Ventana Swing, editor, consola, reportes y vista del simulador. |
| Pruebas | `src/test/java` | Pruebas JUnit 4 de parsers, análisis, backends, integración e interfaz. |

También existe un diagrama de paquetes en [`docs/diagrama-paquetes.md`](docs/diagrama-paquetes.md).

### 4.1 Información de las tablas semánticas

La IDE muestra las filas producidas por `TablaTipos` y `TablaSimbolos` después del análisis:

| Tabla | Columnas | Qué representan |
|---|---|---|
| Tipos | Tipo, Categoría, Bytes, Alineación, Origen, Detalle | Tipos primitivos (`PRIMITIVO`), arreglos (`ARREGLO`), clases/estructuras (`CLASE`/`ESTRUCTURA`) y tipos internos registrados (`VOID`/`ERROR`). En arreglos, `Detalle` indica el tipo de elemento y sus dimensiones; el tamaño y la alineación se calculan a partir del modelo de tipos. El origen distingue `Built-in`, `Derivado`, `Usuario` y `System`. |
| Símbolos | Ámbito, Nombre, Categoría, Tipo, Parámetros | Variables, parámetros, funciones y `main`. En funciones, `Tipo` es el tipo de retorno y `Parámetros` lista sus tipos; las sobrecargas aparecen como filas distintas. La tabla recorre ámbitos anidados. |

El tipo interno `null` se usa durante la validación de expresiones, pero no se registra como fila en la tabla de tipos. La tabla de símbolos tampoco muestra modificadores de acceso ni las clases/paquetes declarantes que el modelo conserva para algunos miembros.

### 4.2 Especificación léxica y gramatical resumida

Las reglas completas son las gramáticas ANTLR indicadas en cada fila. Las palabras reservadas y los identificadores distinguen mayúsculas de minúsculas.

| Lenguaje | Palabras reservadas | Símbolos y operadores |
|---|---|---|
| PigLatin | `import`, `VARIABILES>`, `MAIOR>`, `FINIS`, `esto`, `series`, `novus`, `null`, `verum`, `falsus`, `numerus`, `textum`, `decimalis`, `littera`, `bool`, `si`, `aliter`, `finis`, `dum`, `facere`, `per`, `perge`, `interrumpe` | `++`, `--`, `>=`, `<=`, `==`, `!=`, `&&`, `||`, `<<`, `>>`, `-`, `+`, `*`, `/`, `%`, `!`, `<`, `>`, `;`, `:`, `(`, `)`, `[`, `]`, `{`, `}`, `,`, `.`, `=` |
| Y | `import`, `%estructuras`, `%funciones`, `estructura`, `definir`, `retornar`, `entero`, `flotante`, `cadena`, `caracter`, `bool`, `verdadero`, `falso`, `si`, `entonces`, `sino`, `contrario`, `elegir`, `caso`, `siempre`, `para`, `mientras`, `hacer`, `continuar`, `romper`, `imprimir`, `leer` | `->`, `:`, `;`, `,`, `.`, `(`, `)`, `[`, `]`, `{`, `}`, `++`, `--`, `==`, `!=`, `<=`, `>=`, `<`, `>`, `&&`, `||`, `!`, `=`, `+`, `-`, `*`, `/`, `%` |
| Zetariano | `package`, `import`, `public`, `private`, `protected`, `Override`, `class`, `extends`, `this`, `new`, `return`, `void`, `null`, `int`, `double`, `char`, `boolean`, `String`, `true`, `false`, `if`, `else`, `switch`, `case`, `default`, `for`, `while`, `do`, `break`, `continue`, `println`, `print`, `readln` | `{`, `}`, `(`, `)`, `[`, `]`, `;`, `,`, `.`, `@`, `?`, `:`, `++`, `--`, `+=`, `-=`, `*=`, `/=`, `==`, `!=`, `<=`, `>=`, `<`, `>`, `&&`, `||`, `!`, `=`, `+`, `-`, `*`, `/`, `%` |

Los tres lexers reconocen identificadores ASCII que comienzan con letra o `_`, seguidos de letras, dígitos o `_`, además de literales enteros, decimales, cadenas y caracteres. PigLatin y Y aceptan comentarios `//` y `## ... ##`; Zetariano acepta `//` y `/* ... */`. Y usa saltos de línea e indentación (`INDENT`/`DEDENT`) para delimitar bloques; PigLatin y Zetariano usan llaves.

Resumen de las producciones principales (no sustituye la gramática ANTLR):

- **PigLatin** — [`PigLatinLexer.g4`](src/main/antlr4/org/giov/frontend/parser/piglatin/PigLatinLexer.g4) y [`PigLatinParser.g4`](src/main/antlr4/org/giov/frontend/parser/piglatin/PigLatinParser.g4):
  ```text
  programa        ::= importar* seccionVariables? seccionPrincipal
  seccionVariables ::= "VARIABILES>" (declaracion ";")*
  seccionPrincipal ::= "MAIOR>" bloque* "FINIS" ";"
  declaracion     ::= "esto" ID ":" tipo [inicializador]
                    | "series" ID "[" expr "]" ":" tipo [inicializador]
  bloque          ::= declaracion | asignacion | si | bucle | entrada | salida | llamada
  ```
  `si`/`aliter` forman condicionales; `dum`, `facere ... dum` y `per` expresan ciclos. `<<` y `>>` representan entrada y salida.
- **Y** — [`LanguajeYLexer.g4`](src/main/antlr4/org/giov/frontend/parser/ylang/LanguajeYLexer.g4) y [`LanguajeYParser.g4`](src/main/antlr4/org/giov/frontend/parser/ylang/LanguajeYParser.g4):
  ```text
  programa    ::= import* (seccionEstructuras [seccionFunciones] | seccionFunciones)
  estructura  ::= "estructura" ID ":" bloqueIndentado
  funcion     ::= "definir" ID "(" parametros? ")" ["->" tipo] ":" bloqueIndentado
  declaracion ::= tipo ID [dimensiones] ["=" inicializador]
  ```
  Puede contener una sección de funciones sola o una sección de estructuras seguida de funciones. Los bloques se delimitan con indentación; las sentencias terminan en nueva línea.
- **Zetariano** — [`ZetarianoLexer.g4`](src/main/antlr4/org/giov/frontend/parser/zetariano/ZetarianoLexer.g4) y [`ZetarianoParser.g4`](src/main/antlr4/org/giov/frontend/parser/zetariano/ZetarianoParser.g4):
  ```text
  programa    ::= "package" ruta ";" import* definicionClase
  clase       ::= [modificador] "class" ID ["extends" ID] "{" miembro* "}"
  miembro     ::= atributo | constructor | metodo
  declaracion ::= tipo variable ("," variable)* ";"
  ```
  Los miembros pueden llevar modificadores de acceso; los métodos admiten `@Override`. Incluye condicionales, `switch`, ciclos, entrada/salida y expresión ternaria `condicion ? valor1 : valor2`.

En los tres lenguajes, los operadores de expresión comparten el orden de precedencia multiplicativos (`*`, `/`, `%`), aditivos (`+`, `-`), relacionales, igualdad, `&&` y `||`; los paréntesis permiten agrupar. Zetariano añade el ternario, con asociación a la derecha.

### 4.3 Tipos canónicos y compatibilidad

Los builders normalizan los nombres de tipos de cada lenguaje al mismo modelo semántico. Por eso las reglas de la tabla siguiente son comunes a PigLatin, Y y Zetariano:

| Tipo canónico | PigLatin | Y | Zetariano |
|---|---|---|---|
| `int` | `numerus` | `entero` | `int` |
| `double` | `decimalis` | `flotante` | `double` |
| `String` | `textum` | `cadena` | `String` |
| `char` | `littera` | `caracter` | `char` |
| `bool` | `bool` | `bool` | `boolean` |

`char`, `int` y `double` cuentan como numéricos. La tabla expresa tipos de resultado y compatibilidad estática comprobados por el analizador; una conversión implícita de asignación no es lo mismo que concatenar valores.

| Operación | Compatibilidad y tipo resultante |
|---|---|
| `String + int` (y `int + String`) | Válida; el resultado es `String`. Si `+` recibe un `String` y otro tipo primitivo, se tipa como concatenación. TAC selecciona la operación `concat`; el backend C convierte operandos numéricos a texto. |
| `String + String` | Válida; resultado `String`. |
| `char + char` | Válida; resultado `String` (concatenación de caracteres). |
| `char`/`int` con `char`/`int` mediante `+`, `-`, `*` o `/` | Válida; resultado `int` (salvo `char + char`, que da `String`). |
| `+`, `-`, `*` o `/` entre operandos numéricos, con al menos un `double` | Válida; resultado `double`. |
| `%` | Solo `int % int`; resultado `int`. Aunque `char` se considera numérico en otras operaciones, no satisface esta regla. |
| `<`, `>`, `<=`, `>=` | Solo operandos numéricos; resultado `bool`. |
| `==`, `!=` | Válida para tipos asignables entre sí (incluye pares numéricos compatibles); resultado `bool`. |
| `&&`, `||`, `!` | Requieren operandos `bool`; el resultado también es `bool`. |

En asignaciones y argumentos se permiten conversiones numéricas de ampliación: `char → int`, `char → double` e `int → double`; no se permiten conversiones numéricas de reducción ni conversiones entre `String` y números. El ternario de Zetariano obtiene un tipo común: para ramas numéricas aplica la promoción anterior. Los arreglos aceptan `null`; las clases y estructuras no lo aceptan según la validación actual.

## 5. Requisitos de desarrollo y ejecución

- **JDK 21 o compatible con Java 21.** `pom.xml` define `maven.compiler.source` y `maven.compiler.target` en `21`.
- **Apache Maven.** Se usa para resolver dependencias, generar fuentes ANTLR, ejecutar pruebas y empaquetar.
- **Entorno gráfico compatible con Swing** para utilizar la IDE.
- **GCC** si se desea compilar y ejecutar desde la IDE el código C generado. No es requisito para generar TAC/C3D/RISC-V ni para abrir la aplicación.
- **Shell del sistema** para la consola de la IDE: en Windows usa `cmd.exe`; en otros sistemas intenta `$SHELL` y luego `/bin/bash` o `/bin/sh`.
- **Dependencias Maven disponibles**, en especial los artefactos `org.giov:ide-ui:1.0.0` y `org.giov.vendor:rars:1.6` descritos abajo.

### Construcción, pruebas y arranque

Desde la raíz del proyecto:

```bash
mvn test
mvn package
java -jar target/comp-vac-1.0-SNAPSHOT.jar [directorio-del-proyecto]
```

El primer argumento opcional abre el directorio indicado en la IDE. `mvn package` ejecuta el plugin Shade para crear un JAR ejecutable cuya clase principal es `org.giov.app.Main`. La generación de parsers ANTLR se asocia a la fase `generate-sources`.

## 6. Bibliotecas y herramientas

Las versiones son las declaradas actualmente en `pom.xml`.

| Biblioteca / herramienta | Versión | Uso |
|---|---:|---|
| Java | 21 | Lenguaje y runtime objetivo del proyecto. |
| ANTLR runtime y `antlr4-maven-plugin` | 4.13.2 | Runtime y generación de lexers/parsers a partir de las gramáticas `.g4`. |
| JUnit | 4.13.2 | Pruebas automatizadas; dependencia de alcance `test`. |
| FlatLaf | 3.7.2 | Look and feel Swing. |
| FlatLaf Extras | 3.7.2 | Recursos complementarios; se usa, entre otros, para iconos SVG. |
| `org.giov:ide-ui` | 1.0.0 | Componentes Swing reutilizables para la IDE: `EditorComponent`, `IdeContext`, árbol de archivos, paneles acoplables, barra de estado y constructor de layout. [Código fuente en GitHub](https://github.com/JuanGio31/ide-ui). |
| JediTerm UI | 3.57 | Widget de terminal usado por la consola integrada. |
| JediTerm PTY | 2.69 | Conector entre JediTerm y un pseudo-terminal. |
| Pty4j | 0.14.0 | Creación del pseudo-terminal y proceso de shell. |
| RARS | 1.6 | Ensamblador y simulador RISC-V integrado mediante sus clases Java. |
| Maven Shade Plugin | 3.6.0 | Ensambla dependencias en el JAR ejecutable. |

### Disponibilidad de dependencias externas

- **`ide-ui`:** el artefacto se declara en `pom.xml`, y sus clases son usadas por la interfaz. El repositorio GitHub contiene el código fuente, pero clonar el repositorio no equivale a instalar el artefacto Maven. El `pom.xml` de `comp-vac` no declara GitHub Packages/JitPack como repositorio para `ide-ui`; en un entorno donde Maven no lo resuelva, hay que construir e instalar `ide-ui` en el repositorio local de Maven (`mvn install` desde su repositorio) o configurar un repositorio Maven publicado que lo contenga.
- **RARS:** el proyecto declara un repositorio Maven local en `lib/maven-repository` y contiene allí el descriptor `rars-1.6.pom`. En el árbol revisado no está el JAR `rars-1.6.jar`; una instalación limpia requiere que ese artefacto esté disponible en el repositorio local de Maven o que se añada al repositorio local del proyecto con sus coordenadas `org.giov.vendor:rars:1.6`.
- **Repositorios Maven configurados:** el proyecto declara el repositorio de dependencias de IntelliJ de JetBrains y el repositorio local de RARS. La dependencia GitHub de `ide-ui` no se descarga directamente desde GitHub por estar mencionada en el `pom.xml`.

## 7. Pruebas

Las pruebas están en `src/test/java` y usan JUnit 4. Para ejecutar la suite completa se usa `mvn test`. Algunas áreas cubiertas incluyen carga y parsing de módulos, validación semántica, generación C y RISC-V, simulación RARS y comportamiento de la vista. Las dependencias externas descritas en la sección anterior deben estar resueltas antes de que Maven pueda compilar y ejecutar la suite.

## 8. Puntos de mantenimiento

- Al modificar una gramática, revisar su builder y las pruebas del lenguaje correspondiente; ANTLR regenera fuentes durante el build.
- Al agregar semántica o nodos, actualizar su análisis y la generación TAC antes de adaptar cada backend.
- Al cambiar la estructura de `Cuadrupla`, revisar el formateador C3D, `GeneradorC`, `GeneradorRiscV` y sus pruebas.
- Al actualizar RARS, validar ensamblado, ejecución por pasos, entrada interactiva y reinicio; la conexión de entrada usa reflexión sobre miembros internos.
- Mantener sincronizadas las coordenadas/versiones de `ide-ui` y el mecanismo de publicación o instalación Maven usado por el equipo.