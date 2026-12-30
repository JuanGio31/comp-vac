package org.giov.frontend.semantic.modulos;

import org.giov.frontend.ast.ModuloProyecto;
import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.NodoProyecto;
import org.giov.frontend.ast.nodos.declaraciones.NodoDeclaracionVar;
import org.giov.frontend.ast.nodos.declaraciones.NodoEstructuraOClase;
import org.giov.frontend.ast.nodos.declaraciones.NodoFuncion;
import org.giov.frontend.ast.nodos.declaraciones.NodoParametro;
import org.giov.frontend.ast.nodos.expresiones.NodoNuevoObjeto;
import org.giov.frontend.semantic.ErrorReporter;
import org.giov.util.Lenguaje;
import org.giov.util.Posicion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ValidadorModulos {
    public void validar(NodoProyecto proyecto, ErrorReporter errores) {
        Map<ModuloProyecto, Set<String>> tiposLocales = new IdentityHashMap<>();
        Map<ModuloProyecto, Set<String>> tiposExportados = new IdentityHashMap<>();
        Set<String> nombresTiposModulo = new HashSet<>();
        for (ModuloProyecto modulo : proyecto.getModulos()) {
            validarImports(modulo, proyecto, errores);
            if (modulo.getLenguaje() != Lenguaje.PIGLATIN) {
                Set<String> locales = recolectarTiposLocales(modulo);
                tiposLocales.put(modulo, locales);
                tiposExportados.put(modulo, modulo.getTipos().stream()
                        .map(NodoEstructuraOClase::getNombre)
                        .collect(java.util.stream.Collectors.toSet()));
                nombresTiposModulo.addAll(locales);
            }
        }
        for (ModuloProyecto modulo : proyecto.getModulos()) {
            if (modulo.getLenguaje() == Lenguaje.PIGLATIN) continue;
            Set<String> importados = recolectarTiposImportados(modulo, proyecto, tiposExportados);
            Set<String> locales = tiposLocales.getOrDefault(modulo, Set.of());
            for (NodoAST raiz : nodosRaiz(modulo)) {
                validarReferenciasTipo(raiz, modulo, locales, importados, nombresTiposModulo, errores);
            }
        }
    }

    private void validarImports(ModuloProyecto modulo, NodoProyecto proyecto, ErrorReporter errores) {
        Set<String> importsVistos = new HashSet<>();
        for (int indice = 0; indice < modulo.getImports().size(); indice++) {
            String ruta = modulo.getImports().get(indice);
            Posicion posicion = modulo.getPosicionImport(indice);
            if (!importsVistos.add(ruta)) {
                reportar(errores, posicion, "Import duplicado: " + ruta);
            }

            if (ruta.endsWith(".*")) {
                validarImportComodin(modulo, ruta.substring(0, ruta.length() - 2), proyecto, posicion, errores);
                continue;
            }

            String extension = extension(ruta);
            String extensionEsperada = extensionEsperada(modulo.getLenguaje());
            boolean tieneExt = ".y".equals(extension) || ".z".equals(extension);

            if (tieneExt) {
                if (extensionEsperada != null && !extensionEsperada.equals(extension)) {
                    reportar(errores, posicion,
                            "Los imports de módulos " + modulo.getLenguaje() + " deben ser de tipo "
                                    + extensionEsperada + ": " + ruta);
                    continue;
                }
                String archivoImportado = rutaAArchivo(ruta);
                ModuloProyecto destino = proyecto.getModulo(archivoImportado);
                if (destino == null) {
                    reportar(errores, posicion, "Import no encontrado: " + ruta);
                } else if (!extensionCoincideConLenguaje(extension, destino.getLenguaje())) {
                    reportar(errores, posicion,
                            "La extensión del import no corresponde al lenguaje del módulo: " + ruta);
                }
            } else {
                String base = ruta.replace('.', '/');
                ModuloProyecto destino = extensionEsperada != null
                        ? proyecto.getModulo(base + extensionEsperada)
                        : buscarModuloYOBZ(proyecto, base);
                if (destino == null) {
                    reportar(errores, posicion, "Import no encontrado: " + ruta);
                } else if (extensionEsperada != null && destino.getLenguaje() != modulo.getLenguaje()) {
                    reportar(errores, posicion,
                            "Los imports de módulos " + modulo.getLenguaje()
                                    + " deben corresponder al mismo lenguaje: " + ruta);
                } else if (extensionEsperada == null && destino.getLenguaje() == Lenguaje.PIGLATIN) {
                    reportar(errores, posicion,
                            "Los imports de PigLatin deben indicar un módulo .y o .z: " + ruta);
                }
            }
        }
    }

    private void validarImportComodin(ModuloProyecto modulo, String paquete,
                                      NodoProyecto proyecto, Posicion posicion, ErrorReporter errores) {
        Lenguaje lenguajeEsperado = modulo.getLenguaje();
        boolean hayModulosEnPaquete = proyecto.getModulos().stream()
                .anyMatch(candidato -> candidato.getLenguaje() == lenguajeEsperado
                        && paquete.equals(candidato.getPaquete()));
        if (!hayModulosEnPaquete) {
            reportar(errores, posicion,
                    "El import comodín no contiene módulos del paquete '" + paquete + "'");
        }
    }

    private Set<String> recolectarTiposLocales(ModuloProyecto modulo) {
        Set<String> tipos = new HashSet<>();
        for (NodoAST raiz : nodosRaiz(modulo)) {
            recolectarTiposDeclarados(raiz, tipos, new IdentityHashMap<>());
        }
        return tipos;
    }

    private void recolectarTiposDeclarados(NodoAST nodo, Set<String> tipos,
                                           Map<NodoAST, Boolean> visitados) {
        if (nodo == null || visitados.put(nodo, Boolean.TRUE) != null) return;
        if (nodo instanceof NodoEstructuraOClase tipo) {
            tipos.add(tipo.getNombre());
        }
        for (NodoAST hijo : nodo.hijos()) {
            recolectarTiposDeclarados(hijo, tipos, visitados);
        }
    }

    private List<NodoAST> nodosRaiz(ModuloProyecto modulo) {
        List<NodoAST> nodos = new ArrayList<>();
        nodos.addAll(modulo.getTipos());
        nodos.addAll(modulo.getVariablesGlobales());
        nodos.addAll(modulo.getFunciones());
        if (modulo.getFuncionMain() != null) nodos.add(modulo.getFuncionMain());
        return nodos;
    }

    private Set<String> recolectarTiposImportados(ModuloProyecto modulo, NodoProyecto proyecto,
                                                  Map<ModuloProyecto, Set<String>> tiposExportados) {
        Set<String> tipos = new HashSet<>();
        String extensionEsperada = extensionEsperada(modulo.getLenguaje());
        if (extensionEsperada == null) return tipos;

        for (String ruta : modulo.getImports()) {
            if (ruta.endsWith(".*")) {
                String paquete = ruta.substring(0, ruta.length() - 2);
                for (ModuloProyecto candidato : proyecto.getModulos()) {
                    if (candidato.getLenguaje() == modulo.getLenguaje()
                            && paquete.equals(candidato.getPaquete())) {
                        tipos.addAll(tiposExportados.getOrDefault(candidato, Set.of()));
                    }
                }
            } else if (ruta.endsWith(extensionEsperada)) {
                ModuloProyecto destino = proyecto.getModulo(rutaAArchivo(ruta));
                if (destino != null && destino.getLenguaje() == modulo.getLenguaje()) {
                    tipos.addAll(tiposExportados.getOrDefault(destino, Set.of()));
                }
            }
        }
        return tipos;
    }

    private void validarReferenciasTipo(NodoAST nodo, ModuloProyecto modulo, Set<String> locales,
                                        Set<String> importados, Set<String> nombresTiposModulo,
                                        ErrorReporter errores) {
        if (nodo == null) return;
        if (nodo instanceof NodoDeclaracionVar variable) {
            validarReferenciaTipo(variable, variable.getTipo(), modulo, locales,
                    importados, nombresTiposModulo, errores);
        } else if (nodo instanceof NodoParametro parametro) {
            validarReferenciaTipo(parametro, parametro.getTipo(), modulo, locales,
                    importados, nombresTiposModulo, errores);
        } else if (nodo instanceof NodoFuncion funcion) {
            validarReferenciaTipo(funcion, funcion.getTipoReturn(), modulo, locales,
                    importados, nombresTiposModulo, errores);
        } else if (nodo instanceof NodoNuevoObjeto nuevoObjeto) {
            validarReferenciaTipo(nuevoObjeto, nuevoObjeto.getNombreClase(), modulo, locales,
                    importados, nombresTiposModulo, errores);
        } else if (nodo instanceof NodoEstructuraOClase tipo) {
            validarReferenciaTipo(tipo, tipo.getNombreSuperClase(), modulo, locales,
                    importados, nombresTiposModulo, errores);
        }
        for (NodoAST hijo : nodo.hijos()) {
            validarReferenciasTipo(hijo, modulo, locales, importados, nombresTiposModulo, errores);
        }
    }

    private void validarReferenciaTipo(NodoAST nodo, String nombreTipo, ModuloProyecto modulo,
                                       Set<String> locales, Set<String> importados,
                                       Set<String> nombresTiposModulo, ErrorReporter errores) {
        if (nombreTipo == null || !nombresTiposModulo.contains(nombreTipo)
                || locales.contains(nombreTipo) || importados.contains(nombreTipo)) {
            return;
        }
        errores.error(nodo.pos(), "Tipo de módulo no importado: " + nombreTipo);
    }

    private String extension(String ruta) {
        int ultimoPunto = ruta.lastIndexOf('.');
        return ultimoPunto < 0 ? "" : ruta.substring(ultimoPunto);
    }

    private String extensionEsperada(Lenguaje lenguaje) {
        return switch (lenguaje) {
            case Y -> ".y";
            case ZETARIANO -> ".z";
            case PIGLATIN -> null;
        };
    }

    private boolean extensionCoincideConLenguaje(String extension, Lenguaje lenguaje) {
        return switch (lenguaje) {
            case Y -> ".y".equals(extension);
            case ZETARIANO -> ".z".equals(extension);
            case PIGLATIN -> false;
        };
    }

    private ModuloProyecto buscarModuloYOBZ(NodoProyecto proyecto, String base) {
        ModuloProyecto moduloY = proyecto.getModulo(base + ".y");
        return moduloY != null ? moduloY : proyecto.getModulo(base + ".z");
    }

    private String rutaAArchivo(String ruta) {
        int ultimoPunto = ruta.lastIndexOf('.');
        if (ultimoPunto < 0) {
            return ruta.replace('.', '/');
        }
        String rutaSinExtension = ruta.substring(0, ultimoPunto);
        return rutaSinExtension.replace('.', '/') + ruta.substring(ultimoPunto);
    }

    private void reportar(ErrorReporter errores, Posicion posicion, String mensaje) {
        errores.error(posicion, mensaje);
    }
}