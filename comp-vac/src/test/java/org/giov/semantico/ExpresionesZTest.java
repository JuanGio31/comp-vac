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

import static org.junit.Assert.assertTrue;

public class ExpresionesZTest {

    @Rule
    public TemporaryFolder carpetaTemporal = new TemporaryFolder();

    private void analizar(String codigoZ, ErrorReporter errores) throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("pruebas.z"), codigoZ);
        Files.writeString(raiz.resolve("principal.pig"), """
                import pruebas.z;
                MAIOR>
                FINIS;
                """);
        NodoProyecto proyecto = CargadorProyectoAST.cargar(raiz, errores);
        ColeccionContext ctx = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), errores);
        proyecto.recolectar(ctx);
        proyecto.analizarSemantica(ctx);
    }

    @Test
    public void aceptaEstructurasDeControlYCiclosZ() throws IOException {
        ErrorReporter errores = new ErrorReporter();
        analizar("""
                class Control {
                    public void condicionales() {
                        int edad = 18;
                        int opcion = 2;
                        if (edad > 18) {
                            println("Es mayor de edad.");
                        } else if (edad == 18) {
                            println("Justo tiene 18 años!");
                        } else {
                            println("Es menor de edad.");
                        }
                        if (edad >= 18)
                            println("Es adulto");
                        else
                            println("Es menor");
                        boolean condicion = true;
                        boolean otraCondicion = false;
                        if (condicion == true)
                            if (otraCondicion == false)
                                print("hola");
                    }

                    public void seleccion() {
                        int opcion = 2;
                        switch (opcion) {
                            case 1:
                                println("Opcion 1 seleccionada");
                                break;
                            case 2:
                                println("Opcion 2 seleccionada");
                            default:
                                println("Opcion no valida");
                                break;
                        }
                    }

                    public void ciclos() {
                        for (int i = 0; i < 5; i++) {
                            println("Iteracion numero: " + i);
                            if (i == 2) {
                                continue;
                            }
                            if (i == 4) {
                                break;
                            }
                        }
                        for ( ; ; ) {
                            println("Este bucle nunca termina a menos que use un break...");
                            break;
                        }
                        int contador = 0;
                        while (contador < 3) {
                            println("Contador while: " + contador);
                            contador++;
                            if (contador == 1) {
                                continue;
                            }
                        }
                        int intentos = 0;
                        do {
                            intentos++;
                            println("Intento numero: " + intentos);
                            if (intentos == 2) {
                                break;
                            }
                        } while (intentos < 5);
                    }

                    public void funcionesEspeciales() {
                        println("Imprimo con un salto de linea");
                        print("Imprimo sin un salto de linea");
                        readln();
                    }
                }
                """, errores);

        assertTrue(errores.getErrores().toString(), errores.getErrores().isEmpty());
    }

    @Test
    public void aceptaExpresionesYDeclaracionesZ() throws IOException {
        Path raiz = carpetaTemporal.getRoot().toPath();
        Files.writeString(raiz.resolve("pruebas.z"), """
                class Persona {
                    public String nombre;
                    public int edad;
                    public Persona(String n, int e) {
                        nombre = n;
                        edad = e;
                    }
                    public int obtenerEdad() {
                        return edad;
                    }

                    public void aritmetica() {
                        int a = 10;
                        int b = 3;
                        int suma = a + b;
                        int resta = a - b;
                        int multiplicacion = a * b;
                        int division = a / b;
                        int modulo = a % b;
                        a++;
                        b--;
                    }

                    public void logicas() {
                        int a = 10;
                        int b = 3;
                        boolean esMayor = (a > b);
                        boolean esIgual = (a == 10);
                        boolean condicionAnd = (a > 5 && b < 10);
                        boolean condicionOr = (a > 20 || b > 0);
                        boolean condicionNot = !(a == 10);
                        boolean esMenorOIgual = (b <= 5);
                        boolean esMayorOIgual = (a >= 10);
                        boolean esDiferente = (a != b);
                    }

                    public void compuestas() {
                        int x = 5;
                        x += 3;
                        x -= 2;
                        x *= 2;
                    }

                    public void ternarias() {
                        int edad = 20;
                        String mensaje = (edad >= 18) ? "Es mayor de edad" : "Es menor de edad";
                        int numero = 7;
                        int esParOImpar = (numero % 2 == 0) ? 0 : 1;
                    }

                    public void arreglos() {
                        int[] numeros = {10, 20, 30, 40, 50};
                        int resultado;
                        resultado = numeros[0] + numeros[1];
                        numeros[2] = numeros[0] * 3;
                    }

                    public void objetos() {
                        Persona p1 = new Persona("Carlos", 25);
                        Persona p2 = new Persona("Ana", 30);
                        int sumaEdades;
                        String mensajeClasificacion;
                        sumaEdades = p1.edad + p2.edad;
                        mensajeClasificacion = (p1.edad >= 18) ? "Adulto" : "Menor";
                        int anioNac = 2026 - p1.obtenerEdad();
                        if (p1 == null) {
                            print("Es posible comparar si un objeto es nulo");
                        }
                    }

                    public void literales() {
                        int edad = 25;
                        double altura = 1.75;
                        char inicial = 'A';
                        boolean esEstudiante = true;
                        int[] calificaciones = new int[5];
                        String[] nombres = {"Carlos", "Ana", "Pedro"};
                        int[][] matriz = new int[3][3];
                        Persona alumno1;
                        alumno1 = new Persona("Carlos", 20);
                        Persona profesor = new Persona("Ana", 45);
                    }
                }
                """);
        Files.writeString(raiz.resolve("principal.pig"), """
                import pruebas.z;
                MAIOR>
                FINIS;
                """);
        ErrorReporter errores = new ErrorReporter();
        NodoProyecto proyecto = CargadorProyectoAST.cargar(raiz, errores);
        ColeccionContext ctx = new ColeccionContext(
                new TablaTipos(), new TablaSimbolos(), errores);
        proyecto.recolectar(ctx);
        proyecto.analizarSemantica(ctx);

        assertTrue(errores.getErrores().toString(), errores.getErrores().isEmpty());
    }
}
