package org.giov.intermediatecode.tac;

import org.giov.frontend.ast.NodoExpresion;
import org.giov.frontend.ast.nodos.expresiones.NodoAcceso;
import org.giov.frontend.ast.nodos.expresiones.NodoAcceso.FormaAcceso;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.compuestos.Arreglo;
import org.giov.frontend.types.Tipo;

import java.util.ArrayList;
import java.util.List;

/**
 * Genera el código de tres direcciones asociado a los nodos de acceso:
 * lugares asignables, expresiones, indexación aplanada y llamadas.
 */
public final class GeneradorAcceso {

    private GeneradorAcceso() {
    }

    public static GeneradorCuadruplas.Lugar generarLugar(GeneradorCuadruplas generador,
                                                          NodoAcceso acceso) {
        return switch (acceso.getForma()) {
            case IDENTIFICADOR -> {
                Simbolo simbolo = generador.contexto().getSimboloResuelto(acceso);
                if (esAtributoInstancia(simbolo)) {
                    yield generador.lugarCampo(generador.resolverVariable("this"),
                            acceso.getNombreMiembro());
                }
                yield generador.lugarDirecto(generador.resolverVariable(acceso.getNombreMiembro()));
            }
            case MIEMBRO -> {
                String baseOp = generador.generarExpresion(acceso.getBase());
                yield generador.lugarCampo(baseOp, acceso.getNombreMiembro());
            }
            case INDICE -> {
                AccesoArreglo indice = resolverAccesoArreglo(generador, acceso);
                yield generador.lugarDirecto(indice.operando());
            }
            default -> throw new UnsupportedOperationException(
                    "Lugar C3D no implementado para el acceso " + acceso.getForma());
        };
    }

    public static String generarExpresion(GeneradorCuadruplas generador, NodoAcceso acceso) {
        generador.verificarNodo(acceso);
        return switch (acceso.getForma()) {
            case IDENTIFICADOR -> {
                Simbolo simbolo = generador.contexto().getSimboloResuelto(acceso);
                if (esAtributoInstancia(simbolo)) {
                    String temp = generador.nuevoTemporal();
                    generador.emitir("get_field", generador.resolverVariable("this"),
                            acceso.getNombreMiembro(), temp);
                    yield temp;
                }
                yield generador.resolverVariable(acceso.getNombreMiembro());
            }
            case MIEMBRO -> {
                String baseOp = generador.generarExpresion(acceso.getBase());
                String temp = generador.nuevoTemporal();
                generador.emitir("get_field", baseOp, acceso.getNombreMiembro(), temp);
                yield temp;
            }
            case INDICE -> {
                AccesoArreglo indice = resolverAccesoArreglo(generador, acceso);
                String temp = generador.nuevoTemporal();
                generador.emitirAsignacion(indice.operando(), temp);
                yield temp;
            }
            case LLAMADA_GLOBAL -> generarLlamadaGlobal(generador, acceso);
            case LLAMADA_ENCADENADA -> generarLlamadaEncadenada(generador, acceso);
        };
    }

    private static boolean esAtributoInstancia(Simbolo simbolo) {
        return simbolo != null && simbolo.esVariable() && simbolo.getClaseDeclarante() != null;
    }

    /**
     * Aplana todos los índices de una cadena de accesos a un único índice
     * lineal y devuelve el operando clásico base[indice].
     */
    private static AccesoArreglo resolverAccesoArreglo(GeneradorCuadruplas generador,
                                                       NodoAcceso acceso) {
        List<NodoExpresion> todosIndices = new ArrayList<>();
        NodoExpresion raiz = recolectarIndices(acceso, todosIndices);
        BaseArreglo baseArreglo = generarBaseArreglo(generador, raiz);
        String baseOp = baseArreglo.operando();
        List<String> dimensiones = dimensionesArreglo(generador, raiz,
                baseArreglo.claveDimensiones());
        int dimensionesCabecera = dimensiones.size();
        if (dimensionesCabecera == 0 && !todosIndices.isEmpty()) {
            dimensionesCabecera = todosIndices.size();
        }

        String indiceLineal = "0";
        for (int k = 0; k < todosIndices.size(); k++) {
            NodoExpresion indice = todosIndices.get(k);
            String indiceOp = indice == null ? "0" : generador.generarExpresion(indice);
            String dimension = k < dimensiones.size() ? dimensiones.get(k) : null;
            if (k < dimensionesCabecera && baseOp != null
                    && !esDimensionConstante(dimension)) {
                // Para dimensiones dinámicas se consulta la cabecera real del arreglo,
                // que puede diferir del valor original usado al reservarlo.
                dimension = generador.nuevoTemporal();
                generador.emitirAsignacion(baseOp + "[" + k + "]", dimension);
            }
            if (dimension != null && !dimension.isBlank()) {
                generador.emitir("check_index", indiceOp, dimension, null);
            }
            if (k == 0) {
                indiceLineal = indiceOp;
                continue;
            }
            if (dimension != null && !dimension.isBlank() && !"0".equals(dimension)) {
                String producto = generador.nuevoTemporal();
                generador.emitir("*", indiceLineal, dimension, producto);
                indiceLineal = producto;
            }
            String suma = generador.nuevoTemporal();
            generador.emitir("+", indiceLineal, indiceOp, suma);
            indiceLineal = suma;
        }
        if (dimensionesCabecera > 0) {
            String desplazamiento = generador.nuevoTemporal();
            generador.emitir("+", indiceLineal, Integer.toString(dimensionesCabecera),
                    desplazamiento);
            indiceLineal = desplazamiento;
        }
        return new AccesoArreglo(baseOp, indiceLineal);
    }

    private static boolean esDimensionConstante(String dimension) {
        if (dimension == null || dimension.isBlank() || "0".equals(dimension)) return false;
        try {
            Integer.parseInt(dimension.trim());
            return true;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private static NodoExpresion recolectarIndices(NodoAcceso acceso,
                                                   List<NodoExpresion> indices) {
        NodoExpresion raiz;
        NodoExpresion base = acceso.getBase();
        if (base instanceof NodoAcceso anidado
                && anidado.getForma() == FormaAcceso.INDICE) {
            raiz = recolectarIndices(anidado, indices);
        } else {
            raiz = base;
        }
        indices.addAll(acceso.getIndices());
        return raiz;
    }

    private static BaseArreglo generarBaseArreglo(GeneradorCuadruplas generador,
                                                  NodoExpresion raiz) {
        if (raiz instanceof NodoAcceso acceso
                && acceso.getForma() == FormaAcceso.MIEMBRO) {
            String objeto = generador.generarExpresion(acceso.getBase());
            String valor = generador.nuevoTemporal();
            generador.emitir("get_field", objeto, acceso.getNombreMiembro(), valor);
            return new BaseArreglo(valor, objeto + "." + acceso.getNombreMiembro());
        }
        String operando = raiz == null ? "0" : generador.generarExpresion(raiz);
        return new BaseArreglo(operando, operando);
    }

    private static List<String> dimensionesArreglo(GeneradorCuadruplas generador,
                                                   NodoExpresion raiz,
                                                   String claveDimensiones) {
        List<String> dimensiones = new ArrayList<>();
        Tipo tipoRaiz = generador.tipo(raiz);
        if (tipoRaiz instanceof Arreglo arreglo) {
            for (Integer dimension : arreglo.getDimensiones()) {
                dimensiones.add(dimension != null && dimension > 0
                        ? Integer.toString(dimension) : null);
            }
        }
        List<String> runtime = generador.dimensionesArreglo(claveDimensiones);
        if (runtime != null) {
            while (dimensiones.size() < runtime.size()) dimensiones.add(null);
            for (int i = 0; i < runtime.size() && i < dimensiones.size(); i++) {
                String dimension = runtime.get(i);
                if (dimension != null && !dimension.isBlank()) {
                    dimensiones.set(i, dimension);
                }
            }
        }
        return dimensiones;
    }

    private static String generarLlamadaGlobal(GeneradorCuadruplas generador,
                                               NodoAcceso acceso) {
        Simbolo simbolo = generador.contexto().getLlamadaResuelta(acceso);
        List<String> argumentos = new ArrayList<>();
        if (simbolo != null && simbolo.getClaseDeclarante() != null) {
            argumentos.add(generador.resolverVariable("this"));
        }
        for (NodoExpresion arg : acceso.getArgsLlamada()) {
            argumentos.add(generador.generarExpresion(arg));
        }
        return emitirLlamada(generador, simbolo, acceso.getNombreMiembro(), argumentos);
    }

    private static String generarLlamadaEncadenada(GeneradorCuadruplas generador,
                                                   NodoAcceso acceso) {
        Simbolo simbolo = generador.contexto().getLlamadaResuelta(acceso);
        List<String> argumentos = new ArrayList<>();
        String etiquetaRespaldo = acceso.getNombreMiembro();
        NodoExpresion base = acceso.getBase();
        if (base instanceof NodoAcceso objetivo) {
            etiquetaRespaldo = objetivo.getNombreMiembro();
            if (objetivo.getForma() == FormaAcceso.MIEMBRO) {
                argumentos.add(generador.generarExpresion(objetivo.getBase()));
            } else if (objetivo.getForma() == FormaAcceso.IDENTIFICADOR) {
                if (simbolo != null && simbolo.getClaseDeclarante() != null) {
                    argumentos.add(generador.resolverVariable("this"));
                }
            } else {
                argumentos.add(generador.generarExpresion(objetivo));
            }
        } else if (base != null) {
            argumentos.add(generador.generarExpresion(base));
        }
        for (NodoExpresion arg : acceso.getArgsLlamada()) {
            argumentos.add(generador.generarExpresion(arg));
        }
        return emitirLlamada(generador, simbolo, etiquetaRespaldo, argumentos);
    }

    private static String emitirLlamada(GeneradorCuadruplas generador, Simbolo simbolo,
                                        String etiquetaRespaldo, List<String> argumentos) {
        generador.emitirArgumentos(argumentos);
        String etiqueta = simbolo != null
                ? generador.nombreFuncion(simbolo)
                : (etiquetaRespaldo == null ? "funcion" : etiquetaRespaldo);
        String temp = generador.nuevoTemporal();
        generador.emitir("call", etiqueta, Integer.toString(argumentos.size()), temp);
        return temp;
    }

    private record AccesoArreglo(String base, String indice) {
        String operando() {
            return base + "[" + indice + "]";
        }
    }

    private record BaseArreglo(String operando, String claveDimensiones) {
    }
}
