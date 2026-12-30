package org.giov.frontend.ast;

import org.giov.frontend.ast.nodos.declaraciones.NodoDeclaracionVar;
import org.giov.frontend.ast.nodos.declaraciones.NodoEstructuraOClase;
import org.giov.frontend.ast.nodos.declaraciones.NodoFuncion;
import org.giov.util.Lenguaje;
import org.giov.util.Posicion;

import java.util.List;
import java.util.Objects;

public final class ModuloProyecto {
    private final String archivo;
    private final Lenguaje lenguaje;
    private final String paquete;
    private final List<String> imports;
    private final Posicion posicionPaquete;
    private final List<Posicion> posicionesImports;
    private final List<NodoEstructuraOClase> tipos;
    private final List<NodoDeclaracionVar> variablesGlobales;
    private final List<NodoFuncion> funciones;
    private final NodoFuncion funcionMain;

    public ModuloProyecto(String archivo, Lenguaje lenguaje, String paquete, List<String> imports,
                      List<NodoEstructuraOClase> tipos, List<NodoDeclaracionVar> variablesGlobales,
                      List<NodoFuncion> funciones, NodoFuncion funcionMain) {
        this(archivo, lenguaje, paquete, imports,
                new Posicion(1, 0, archivo, lenguaje),
                imports.stream().map(imp -> new Posicion(1, 0, archivo, lenguaje)).toList(),
                tipos, variablesGlobales, funciones, funcionMain);
    }

    public ModuloProyecto(String archivo, Lenguaje lenguaje, String paquete, List<String> imports,
                      Posicion posicionPaquete, List<Posicion> posicionesImports,
                      List<NodoEstructuraOClase> tipos, List<NodoDeclaracionVar> variablesGlobales,
                      List<NodoFuncion> funciones, NodoFuncion funcionMain) {
        this.archivo = Objects.requireNonNull(archivo);
        this.lenguaje = Objects.requireNonNull(lenguaje);
        this.paquete = paquete;
        this.imports = List.copyOf(imports);
        this.posicionPaquete = Objects.requireNonNull(posicionPaquete);
        this.posicionesImports = List.copyOf(posicionesImports);
        this.tipos = List.copyOf(tipos);
        this.variablesGlobales = List.copyOf(variablesGlobales);
        this.funciones = List.copyOf(funciones);
        this.funcionMain = funcionMain;
    }

    public String getArchivo() {
        return archivo;
    }

    public Lenguaje getLenguaje() {
        return lenguaje;
    }

    public String getPaquete() {
        return paquete;
    }

    public List<String> getImports() {
        return imports;
    }

    public Posicion getPosicionPaquete() {
        return posicionPaquete;
    }

    public Posicion getPosicionImport(int indice) {
        return posicionesImports.get(indice);
    }

    public List<NodoEstructuraOClase> getTipos() {
        return tipos;
    }

    public List<NodoDeclaracionVar> getVariablesGlobales() {
        return variablesGlobales;
    }

    public List<NodoFuncion> getFunciones() {
        return funciones;
    }

    public NodoFuncion getFuncionMain() {
        return funcionMain;
    }
}