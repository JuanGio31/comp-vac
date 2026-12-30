# UML de clases y estructura del compilador

El siguiente diagrama UML de clases está escrito en Mermaid. Los espacios agrupan clases de estos paquetes: `app` (`org.giov.app`), `ui` (`org.giov.ui`), `project` (`org.giov.project`), `ast` (`org.giov.frontend.ast`), `ast_declaraciones` (`org.giov.frontend.ast.nodos.declaraciones`), `semantic` (`org.giov.frontend.semantic`), `types` (`org.giov.frontend.types`), `symbols` (`org.giov.frontend.symbols.tabla`), `tac` (`org.giov.intermediatecode.tac`), `format` (`org.giov.intermediatecode.format`), `backend_c` (`org.giov.backend.c`) y `backend_riscv` (`org.giov.backend.riscv.generador`).

```mermaid
classDiagram
    direction LR

    namespace app {
        class Main {
            +main(String[]) void
        }
        class Controlador {
            -cargador: CargadorProyectoAST
            +analizar(directorioRaiz) ResultadoAnalisis
        }
        class ResultadoAnalisis {
            -errores: List~String~
            -filasTipos: List~FilaTipo~
            -filasSimbolos: List~FilaSimbolo~
            -cuadruplas: List~Cuadrupla~
            -c3d: String
            -salidaC: String
            -salidaRiscV: String
            +errores() List~String~
            +filasTipos() List~FilaTipo~
            +filasSimbolos() List~FilaSimbolo~
            +cuadruplas() List~Cuadrupla~
            +c3d() String
            +salidaC() String
            +salidaRiscV() String
        }
    }

    namespace ui {
        class IdeView
    }

    namespace project {
        class CargadorProyectoAST {
            +cargar(directorioRaiz, errores) NodoProyecto
        }
    }

    namespace ast {
        class NodoAST
        class NodoProyecto {
            +recolectar(ColeccionContext) void
            +analizarSemantica(ColeccionContext) Tipo
        }
        class ModuloProyecto
        class NodoSentencia
    }

    namespace ast_declaraciones {
        class NodoFuncion
        class NodoDeclaracionVar
        class NodoEstructuraOClase
    }

    namespace semantic {
        class ColeccionContext {
            -tablaTipos: TablaTipos
            -tablaSimbolos: TablaSimbolos
            -errores: ErrorReporter
        }
        class ErrorReporter
    }

    namespace types {
        class TablaTipos
        class FilaTipo
    }

    namespace symbols {
        class TablaSimbolos
        class FilaSimbolo
    }

    namespace tac {
        class GeneradorCuadruplas {
            +generar(NodoProyecto) void
            +listar() List~Cuadrupla~
        }
        class Cuadrupla {
            +op: String
            +arg1: String
            +arg2: String
            +resultado: String
        }
    }

    namespace format {
        class Formateador3CD {
            +generar() String
        }
    }

    namespace backend_c {
        class GeneradorC {
            +traducir() String
        }
    }

    namespace backend_riscv {
        class GeneradorRiscV {
            +traducir() String
        }
    }

    Main ..> IdeView : crea
    Main ..> Controlador : crea
    Main ..> CargadorProyectoAST : crea
    IdeView --> Controlador : solicita análisis
    IdeView --> ResultadoAnalisis : presenta

    Controlador --> CargadorProyectoAST : usa
    Controlador ..> NodoProyecto : carga
    Controlador ..> ColeccionContext : crea contexto
    Controlador ..> GeneradorCuadruplas : coordina
    Controlador ..> Formateador3CD : coordina
    Controlador ..> GeneradorC : coordina
    Controlador ..> GeneradorRiscV : coordina
    Controlador ..> ResultadoAnalisis : devuelve

    CargadorProyectoAST ..> NodoProyecto : construye
    CargadorProyectoAST ..> ErrorReporter : registra errores
    NodoProyecto --|> NodoAST
    NodoFuncion --|> NodoAST
    NodoSentencia --|> NodoAST
    NodoDeclaracionVar --|> NodoSentencia
    NodoEstructuraOClase --|> NodoSentencia
    NodoProyecto "1" *-- "0..*" ModuloProyecto : contiene

    ColeccionContext --> ErrorReporter : acumula diagnósticos
    ColeccionContext ..> TablaTipos : consulta y registra
    ColeccionContext ..> TablaSimbolos : consulta y registra
    GeneradorCuadruplas ..> NodoProyecto : recorre
    GeneradorCuadruplas ..> ColeccionContext : consulta
    GeneradorCuadruplas ..> Cuadrupla : emite

    Formateador3CD ..> Cuadrupla : formatea
    GeneradorC ..> Cuadrupla : traduce
    GeneradorC ..> ColeccionContext : consulta tipos
    GeneradorRiscV ..> Cuadrupla : traduce
    GeneradorRiscV ..> ColeccionContext : consulta tipos
    ResultadoAnalisis o-- Cuadrupla : conserva
    ResultadoAnalisis o-- FilaTipo : conserva
    ResultadoAnalisis o-- FilaSimbolo : conserva
```

## Cómo leer el diagrama

- La flecha de línea discontinua (`..>`) indica dependencia o uso; la flecha continua (`-->`) indica asociación.
- El rombo negro (`*--`) muestra composición: `NodoProyecto` contiene sus módulos. El rombo blanco (`o--`) representa la relación de `ResultadoAnalisis` con las cuádruplas entregadas a la IDE.
- La flecha de triángulo (`--|>`) representa herencia desde `NodoAST`.
- `Controlador` coordina el análisis: carga el proyecto, construye el contexto semántico y, si no hay errores, genera TAC y las salidas C3D, C y RISC-V. La IDE presenta el `ResultadoAnalisis`.
- La interfaz también utiliza la dependencia `ide-ui` declarada en `pom.xml`; se omite del UML para mantener el foco en las clases propias del compilador.