package org.giov.semantico;

import org.giov.ast.NodoProyecto;
import org.giov.core.CargadorProyectoAST;
import org.giov.sym.TablaSimbolos;
import org.giov.tipos.TablaTipos;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.Assert.assertTrue;

public class EncapsulamientoZTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    @Test
    public void rechazaAccesoExternoAMiembrosPrivados() throws IOException {
        ErrorReporter errores = analizar(Map.of(
                "privado/Secreto.z", """
                        class Secreto {
                            private int numero;
                            private int oculto() { return numero; }
                            public int leerPropio() {
                                Secreto otro = new Secreto();
                                return otro.numero + otro.oculto();
                            }
                        }
                        """,
                "externo/Usa.z", """
                        class Usa {
                            public int leerCampo() {
                                Secreto secreto = new Secreto();
                                return secreto.numero;
                            }
                            public int llamarMetodo() {
                                Secreto secreto = new Secreto();
                                return secreto.oculto();
                            }
                        }
                        """
        ));

        assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                .filter(error -> error.contains("no es accesible")).count() >= 2);
    }

    @Test
    public void permiteProtectedEnSubclaseYLoRechazaEnClaseAjena() throws IOException {
        ErrorReporter errores = analizar(Map.of(
                "base/Padre.z", """
                        class Padre {
                            protected int dato;
                            protected int valor() { return 1; }
                            public int publico;
                            public int visible() { return 2; }
                        }
                        """,
                "base/Vecina.z", """
                        class Vecina {
                            public int leer(Padre padre) { return padre.dato; }
                            public int llamar(Padre padre) { return padre.valor(); }
                        }
                        """,
                "hija/Hija.z", """
                        class Hija extends Padre {
                            public int leer(Padre padre) { return padre.dato; }
                            public int llamar(Padre padre) { return padre.valor(); }
                            public int leerHeredado() { return dato; }
                            public int llamarHeredado() { return valor(); }
                        }
                        """,
                "externo/Usa.z", """
                        class Usa {
                            public int leer(Padre padre) { return padre.dato; }
                            public int llamar(Padre padre) { return padre.valor(); }
                            public int publico(Padre padre) { return padre.publico; }
                            public int metodoPublico(Padre padre) { return padre.visible(); }
                        }
                        """
        ));

        assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                .filter(error -> error.contains("no es accesible")).count() >= 2);
        assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                .noneMatch(error -> error.contains("hija/Hija.z")));
        assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                .noneMatch(error -> error.contains("base/Vecina.z")));
        assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                .noneMatch(error -> error.contains("El campo 'publico'")));
        assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                .noneMatch(error -> error.contains("El miembro 'visible'")));
    }

    @Test
    public void defaultSoloEsAccesibleDentroDelMismoPaquete() throws IOException {
        ErrorReporter errores = analizar(Map.of(
                "paquete/Paquete.z", """
                        class Paquete {
                            int dato;
                            int oculto() { return dato; }
                        }
                        """,
                "paquete/Misma.z", """
                        class Misma {
                            public int leer(Paquete paquete) { return paquete.dato; }
                            public int llamar(Paquete paquete) { return paquete.oculto(); }
                        }
                        """,
                "externo/Usa.z", """
                        class Usa {
                            public int leer(Paquete paquete) { return paquete.dato; }
                            public int llamar(Paquete paquete) { return paquete.oculto(); }
                        }
                        """
        ));

        assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                .filter(error -> error.contains("no es accesible")).count() >= 2);
        assertTrue(errores.getErrores().toString(), errores.getErrores().stream()
                .noneMatch(error -> error.contains("paquete/Misma.z")));
    }

    @Test
    public void subclaseEnElMismoPaquetePuedeUsarCampoDefaultHeredado() throws IOException {
        ErrorReporter errores = analizar(Map.of(
                "animales/Animal.z", """
                        public class Animal {
                            String nombre;

                            public void comer() {
                                println(nombre + " está comiendo.");
                            }
                        }
                        """,
                "animales/Perro.z", """
                        public class Perro extends Animal {
                            public void ladrar() {
                                println(nombre + " está ladrando: ¡Guau, guau!");
                            }
                        }
                        """
        ));

        assertTrue(errores.getErrores().toString(), errores.getErrores().isEmpty());
    }

    private ErrorReporter analizar(Map<String, String> fuentes) throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        String imports = fuentes.keySet().stream()
                .map(ruta -> "import " + ruta.replace('/', '.') + ";")
                .reduce("", (acumulado, actual) -> acumulado + actual + "\n");
        Files.writeString(raiz.resolve("principal.pig"), imports + "MAIOR>\nFINIS;\n");
        for (Map.Entry<String, String> fuente : fuentes.entrySet()) {
            Path archivo = raiz.resolve(fuente.getKey());
            Files.createDirectories(archivo.getParent());
            Files.writeString(archivo, fuente.getValue());
        }

        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = CargadorProyectoAST.cargar(raiz, errores);
        ColeccionContext contexto = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), errores);
        proyecto.recolectar(contexto);
        proyecto.analizarSemantica(contexto);
        return errores;
    }
}