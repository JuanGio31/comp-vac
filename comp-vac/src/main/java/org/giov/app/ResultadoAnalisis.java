package org.giov.app;

import org.giov.intermediatecode.tac.Cuadrupla;
import org.giov.frontend.symbols.tabla.FilaSimbolo;
import org.giov.frontend.types.FilaTipo;

import java.util.List;
import java.util.Objects;

public final class ResultadoAnalisis {
    private final List<FilaTipo> filasTipos;
    private final List<FilaSimbolo> filasSimbolos;
    private final List<String> errores;
    private final List<Cuadrupla> cuadruplas;
    private final String c3d;
    private final String salidaC;
    private final String salidaRiscV;

    public ResultadoAnalisis(List<FilaTipo> filasTipos,
                             List<FilaSimbolo> filasSimbolos,
                             List<String> errores,
                             List<Cuadrupla> cuadruplas,
                             String c3d,
                             String salidaC
    ) {
        this(filasTipos, filasSimbolos, errores, cuadruplas, c3d, salidaC, "");
    }

    public ResultadoAnalisis(List<FilaTipo> filasTipos,
                             List<FilaSimbolo> filasSimbolos,
                             List<String> errores,
                             List<Cuadrupla> cuadruplas,
                             String c3d,
                             String salidaC,
                             String salidaRiscV
    ) {
        this.filasTipos = List.copyOf(filasTipos);
        this.filasSimbolos = List.copyOf(filasSimbolos);
        this.errores = List.copyOf(errores);
        this.cuadruplas = List.copyOf(cuadruplas);

        this.c3d = c3d;
        this.salidaC = salidaC;
        this.salidaRiscV = salidaRiscV;
    }

    public List<FilaTipo> filasTipos() {
        return filasTipos;
    }

    public List<FilaSimbolo> filasSimbolos() {
        return filasSimbolos;
    }

    public List<String> errores() {
        return errores;
    }

    public List<Cuadrupla> cuadruplas() {
        return cuadruplas;
    }

    public String c3d() {
        return c3d;
    }

    public String salidaC() {
        return salidaC;
    }

    public String salidaRiscV() {
        return salidaRiscV;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) return true;
        if (obj == null || obj.getClass() != this.getClass()) return false;
        var that = (ResultadoAnalisis) obj;
        return Objects.equals(this.filasTipos, that.filasTipos) &&
                Objects.equals(this.filasSimbolos, that.filasSimbolos) &&
                Objects.equals(this.errores, that.errores) &&
                Objects.equals(this.cuadruplas, that.cuadruplas) &&
                Objects.equals(this.c3d, that.c3d) &&
                Objects.equals(this.salidaC, that.salidaC) &&
                Objects.equals(this.salidaRiscV, that.salidaRiscV);
    }

    @Override
    public int hashCode() {
        return Objects.hash(filasTipos, filasSimbolos, errores, cuadruplas, c3d, salidaC, salidaRiscV);
    }

    @Override
    public String toString() {
        return "ResultadoAnalisis[" +
                "filasTipos=" + filasTipos + ", " +
                "filasSimbolos=" + filasSimbolos + ", " +
                "errores=" + errores + ", " +
                "cuadruplas=" + cuadruplas + ", " +
                "c3d=" + c3d + ", " +
                "salidaC=" + salidaC + ", " +
                "salidaRiscV=" + salidaRiscV + ']';
    }

}