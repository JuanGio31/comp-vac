package org.giov.sym;


import org.giov.tipos.CategoriaTipo;
import org.giov.tipos.Tipo;

import java.util.List;

public class Simbolo {

    private final String nombre;
    private final Tipo tipo;
    private final CategoriaSym categoria;

    private final List<Tipo> tiposParametros;
    private final ModificadorAcceso modificadorAcceso;
    private final String claseDeclarante;
    private final String paqueteDeclarante;

    public static Simbolo variable(String nombre, Tipo tipo) {
        return new Simbolo(nombre, tipo, CategoriaSym.VARIABLE, List.of(),
                ModificadorAcceso.PUBLIC, null, null);
    }

    public static Simbolo atributo(String nombre, Tipo tipo, ModificadorAcceso modificadorAcceso,
                                   String claseDeclarante, String paqueteDeclarante) {
        return new Simbolo(nombre, tipo, CategoriaSym.VARIABLE, List.of(), modificadorAcceso,
                claseDeclarante, paqueteDeclarante);
    }

    public static Simbolo parametro(String nombre, Tipo tipo) {
        return new Simbolo(nombre, tipo, CategoriaSym.PARAMETRO, List.of(),
                ModificadorAcceso.PUBLIC, null, null);
    }

    public static Simbolo funcion(String nombre, Tipo tipoRetorno, List<Tipo> params) {
        return new Simbolo(nombre, tipoRetorno, CategoriaSym.FUNCION, List.copyOf(params),
                ModificadorAcceso.PUBLIC, null, null);
    }

    public static Simbolo miembroFuncion(String nombre, Tipo tipoRetorno, List<Tipo> params,
                                         ModificadorAcceso modificadorAcceso,
                                         String claseDeclarante, String paqueteDeclarante) {
        return new Simbolo(nombre, tipoRetorno, CategoriaSym.FUNCION, List.copyOf(params),
                modificadorAcceso, claseDeclarante, paqueteDeclarante);
    }

    public static Simbolo fMain(String n) {
        return new Simbolo(n, null, CategoriaSym.MAIN, List.of(),
                ModificadorAcceso.PUBLIC, null, null);
    }

    private Simbolo(String nombre, Tipo tipo, CategoriaSym categoria, List<Tipo> tiposParametros,
                    ModificadorAcceso modificadorAcceso, String claseDeclarante, String paqueteDeclarante) {
        this.nombre = nombre;
        this.tipo = tipo;
        this.categoria = categoria;
        this.tiposParametros = tiposParametros;
        this.modificadorAcceso = modificadorAcceso;
        this.claseDeclarante = claseDeclarante;
        this.paqueteDeclarante = paqueteDeclarante;
    }

    public String getNombre() {
        return nombre;
    }

    public Tipo getTipo() {
        return tipo;
    }

    public CategoriaSym getCategoria() {
        return categoria;
    }

    public List<Tipo> getTiposParametros() {
        return tiposParametros;
    }

    public ModificadorAcceso getModificadorAcceso() {
        return modificadorAcceso;
    }

    public String getClaseDeclarante() {
        return claseDeclarante;
    }

    public String getPaqueteDeclarante() {
        return paqueteDeclarante;
    }

    public boolean esFuncion() {
        return categoria == CategoriaSym.FUNCION;
    }

    public boolean esVariable() {
        return categoria == CategoriaSym.VARIABLE;
    }

    public boolean esParametro() {
        return categoria == CategoriaSym.PARAMETRO;
    }

    public boolean esMain() {
        return categoria == CategoriaSym.MAIN;
    }
}