package org.giov.controller;

import org.giov.ui.FilaSimbolo;
import org.giov.ui.FilaTipo;

import java.util.List;

public record ResultadoAnalisis(
        List<FilaTipo> filasTipos,
        List<FilaSimbolo> filasSimbolos,
        List<String> errores
) {
    public ResultadoAnalisis {
        filasTipos = List.copyOf(filasTipos);
        filasSimbolos = List.copyOf(filasSimbolos);
        errores = List.copyOf(errores);
    }
}