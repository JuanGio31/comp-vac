package org.giov.integration;

import org.giov.app.Controlador;
import org.giov.app.ResultadoAnalisis;
import org.giov.project.CargadorProyectoAST;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ValidacionSemanticaIntegracionTest {
    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void aceptaProgramaTipadoConControlDeFlujoEnCiclo() throws Exception {
        ResultadoAnalisis resultado = analizar("""
                VARIABILES>
                    esto total: numerus;
                    esto activo: bool;
                MAIOR>
                    total = 3 + 4;
                    activo = total > 0;
                    dum (activo) { interrumpe; }
                    dum (activo) { perge; }
                FINIS;
                """);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
        assertFalse(resultado.cuadruplas().isEmpty());
        assertFalse(resultado.salidaC().isEmpty());
    }

    @Test
    public void reportaAsignacionConTiposIncompatibles() throws Exception {
        ResultadoAnalisis resultado = analizar("""
                VARIABILES> esto total: numerus;
                MAIOR> total = "texto"; FINIS;
                """);

        assertError(resultado, "Tipo incompatible");
    }

    @Test
    public void permiteModuloEnteroYDivisionDecimal() throws Exception {
        ResultadoAnalisis resultado = analizar("""
                VARIABILES>
                    esto entero: numerus;
                    esto decimal: decimalis;
                MAIOR>
                    entero = 9 % 2;
                    decimal = 9.0 / 2.0;
                FINIS;
                """);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void rechazaModuloConOperandosDecimales() throws Exception {
        ResultadoAnalisis resultado = analizar("""
                VARIABILES> esto decimal: decimalis;
                MAIOR> decimal = 5.5 % 2.0; FINIS;
                """);

        assertError(resultado, "requiere operandos de tipo int");
    }

    @Test
    public void rechazaModuloConOperandosDeTiposDiferentes() throws Exception {
        ResultadoAnalisis resultado = analizar("""
                VARIABILES>
                    esto entero: numerus;
                    esto decimal: decimalis;
                MAIOR> decimal = entero % decimal; FINIS;
                """);

        assertError(resultado, "requiere operandos de tipo int");
    }

    @Test
    public void rechazaModuloConCaracter() throws Exception {
        ResultadoAnalisis resultado = analizar("""
                VARIABILES> esto entero: numerus; esto letra: littera;
                MAIOR> entero = letra % 2; FINIS;
                """);

        assertError(resultado, "requiere operandos de tipo int");
    }

    @Test
    public void reportaIdentificadoresNoDeclarados() throws Exception {
        ResultadoAnalisis resultado = analizar("MAIOR> fantasma; FINIS;");

        assertError(resultado, "Símbolo no declarado: fantasma");
    }

    @Test
    public void noPermiteUsarFueraDelBloqueUnaVariableLocal() throws Exception {
        ResultadoAnalisis resultado = analizar("""
                MAIOR>
                    si (verum) { esto local: numerus; }
                    local;
                FINIS;
                """);

        assertError(resultado, "Símbolo no declarado: local");
    }

    @Test
    public void reportaDeclaracionesDuplicadasEnElMismoAmbito() throws Exception {
        ResultadoAnalisis resultado = analizar("""
                VARIABILES>
                    esto valor: numerus;
                    esto valor: numerus;
                MAIOR> FINIS;
                """);

        assertError(resultado, "Símbolo duplicado: valor");
    }

    @Test
    public void rechazaRomperYContinuarFueraDeUnCiclo() throws Exception {
        ResultadoAnalisis resultado = analizar("MAIOR> interrumpe; perge; FINIS;");

        assertError(resultado, "Sentencia romper fuera de un ciclo o selección");
        assertError(resultado, "Sentencia continuar fuera de un ciclo");
    }

    @Test
    public void reportaCodigoInalcanzableLuegoDeRetornarEnModuloZ() throws Exception {
        ResultadoAnalisis resultado = analizarModuloZ("lib.Reglas.z", """
                package lib;
                class Reglas {
                    public int calcular() {
                        return 1;
                        println(2);
                    }
                }
                """);

        assertError(resultado, "Código inalcanzable después de retornar");
    }

    @Test
    public void deniegaAccesoDesdeOtraClaseAUnAtributoPrivado() throws Exception {
        Path raiz = crearProyecto("import lib.Consumidor.z;\nMAIOR> FINIS;\n");
        escribir(raiz, "lib/Caja.z", """
                package lib;
                class Caja {
                    private int secreto;
                    private Caja() {}
                    private int calcular() { return secreto; }
                }
                """);
        escribir(raiz, "lib/Consumidor.z", """
                package lib;
                import lib.Caja.z;
                class Consumidor {
                    public int leer(Caja caja) {
                        return caja.secreto;
                    }
                    public int calcular(Caja caja) {
                        return caja.calcular();
                    }
                    public Caja crear() { return new Caja(); }
                }
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertError(resultado, "El miembro 'secreto' no es accesible");
        assertError(resultado, "El miembro 'calcular' no es accesible");
        assertError(resultado, "El miembro 'Caja' no es accesible");
    }

    @Test
    public void permiteAccesoPrivadoDentroDeLaClaseDeclarante() throws Exception {
        ResultadoAnalisis resultado = analizarModuloZ("lib.Caja.z", """
                package lib;
                class Caja {
                    private int secreto;
                    private Caja() {}
                    private int calcular() { return secreto; }
                    public int validar() {
                        Caja copia = new Caja();
                        copia.secreto = 1;
                        return copia.calcular();
                    }
                }
                """);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void permiteAccesoPublicoDesdeOtroPaqueteAtributosMetodosYConstructores() throws Exception {
        Path raiz = crearProyecto("import app.Consumidor.z;\nMAIOR> FINIS;\n");
        escribir(raiz, "lib/Caja.z", """
                package lib;
                class Caja {
                    public int valor;
                    public Caja() {}
                    public int leer() { return valor; }
                }
                """);
        escribir(raiz, "app/Consumidor.z", """
                package app;
                import lib.Caja.z;
                class Consumidor {
                    public int consultar(Caja caja) {
                        caja.valor = 7;
                        return caja.leer();
                    }
                    public Caja crear() { return new Caja(); }
                }
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void permiteAccesoProtectedDesdeOtraClaseDelMismoPaquete() throws Exception {
        Path raiz = crearProyecto("import lib.Consumidor.z;\nMAIOR> FINIS;\n");
        escribir(raiz, "lib/Caja.z", """
                package lib;
                class Caja {
                    protected int valor;
                    protected Caja() {}
                    protected int leer() { return valor; }
                }
                """);
        escribir(raiz, "lib/Consumidor.z", """
                package lib;
                import lib.Caja.z;
                class Consumidor {
                    public int consultar(Caja caja) {
                        caja.valor = 7;
                        return caja.leer();
                    }
                    public Caja crear() { return new Caja(); }
                }
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void permiteAccesoProtectedDesdeSubclaseDeOtroPaquete() throws Exception {
        Path raiz = crearProyecto("import app.Hija.z;\nMAIOR> FINIS;\n");
        escribir(raiz, "lib/Caja.z", """
                package lib;
                class Caja {
                    protected int valor;
                    protected Caja() {}
                    protected int leer() { return valor; }
                }
                """);
        escribir(raiz, "app/Hija.z", """
                package app;
                import lib.Caja.z;
                class Hija extends Caja {
                    public int consultar() {
                        this.valor = 7;
                        return this.leer();
                    }
                    public Caja crearBase() { return new Caja(); }
                }
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void deniegaAccesoProtectedDesdeOtraClaseDeOtroPaquete() throws Exception {
        Path raiz = crearProyecto("import app.Consumidor.z;\nMAIOR> FINIS;\n");
        escribir(raiz, "lib/Caja.z", """
                package lib;
                class Caja {
                    protected int valor;
                    protected Caja() {}
                    protected int leer() { return valor; }
                }
                """);
        escribir(raiz, "app/Consumidor.z", """
                package app;
                import lib.Caja.z;
                class Consumidor {
                    public int consultar(Caja caja) {
                        caja.valor = 7;
                        return caja.leer();
                    }
                    public Caja crear() { return new Caja(); }
                }
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertError(resultado, "El miembro 'valor' no es accesible");
        assertError(resultado, "El miembro 'leer' no es accesible");
        assertError(resultado, "El miembro 'Caja' no es accesible");
    }

    @Test
    public void permiteAccesoDesdeOtroPaqueteAMiembrosSinModificador() throws Exception {
        Path raiz = crearProyecto("import app.Consumidor.z;\nMAIOR> FINIS;\n");
        escribir(raiz, "lib/Caja.z", """
                package lib;
                class Caja {
                    int valor;
                    Caja() {}
                    int leer() { return valor; }
                }
                """);
        escribir(raiz, "app/Consumidor.z", """
                package app;
                import lib.Caja.z;
                class Consumidor {
                    public int consultar(Caja caja) {
                        caja.valor = 7;
                        return caja.leer();
                    }
                    public Caja crear() { return new Caja(); }
                }
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    @Test
    public void permiteLlamarMetodoHeredadoDesdeSubclasesHermanas() throws Exception {
        Path raiz = crearProyecto("import app.Hija.z;\nimport app.Otra.z;\nMAIOR> FINIS;\n");
        escribir(raiz, "lib/Base.z", """
                package lib;
                public class Base {
                    public String valor;
                    public Base() {}
                    public void guardar(String nuevo) { valor = nuevo; }
                }
                """);
        escribir(raiz, "app/Hija.z", """
                package app;
                import lib.Base.z;
                public class Hija extends Base {
                    public Hija() {}
                    public void escribir() { guardar("hija"); }
                }
                """);
        escribir(raiz, "app/Otra.z", """
                package app;
                import lib.Base.z;
                public class Otra extends Base {
                    public Otra() {}
                    public void escribir() { guardar("otra"); }
                }
                """);

        ResultadoAnalisis resultado = analizar(raiz);

        assertTrue(resultado.errores().toString(), resultado.errores().isEmpty());
    }

    private ResultadoAnalisis analizar(String fuentePig) throws Exception {
        return analizar(crearProyecto(fuentePig));
    }

    private ResultadoAnalisis analizarModuloZ(String importacion, String fuenteZ) throws Exception {
        Path raiz = crearProyecto("import " + importacion + ";\nMAIOR> FINIS;\n");
        String ruta = importacion.substring(0, importacion.length() - 2).replace('.', '/') + ".z";
        escribir(raiz, ruta, fuenteZ);
        return analizar(raiz);
    }

    private Path crearProyecto(String fuentePig) throws Exception {
        Path raiz = carpetaTemporal.newFolder().toPath();
        Files.writeString(raiz.resolve("programa.pig"), fuentePig);
        return raiz;
    }

    private void escribir(Path raiz, String ruta, String contenido) throws Exception {
        Path archivo = raiz.resolve(ruta);
        Files.createDirectories(archivo.getParent());
        Files.writeString(archivo, contenido);
    }

    private ResultadoAnalisis analizar(Path raiz) throws Exception {
        return new Controlador(new CargadorProyectoAST()).analizar(raiz);
    }

    private void assertError(ResultadoAnalisis resultado, String mensaje) {
        assertTrue(resultado.errores().toString(), resultado.errores().stream()
                .anyMatch(error -> error.contains(mensaje)));
    }
}