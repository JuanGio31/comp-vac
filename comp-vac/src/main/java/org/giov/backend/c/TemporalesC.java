package org.giov.backend.c;

import org.giov.intermediatecode.tac.Cuadrupla;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TemporalesC {

    private static final Pattern TEMPORAL_EN_OPERANDO =
            Pattern.compile("(?<![\\w$])t\\d+(?![\\w$])");

    private final Set<String> temporales = new LinkedHashSet<>();
    private final Set<String> direcciones = new LinkedHashSet<>();
    private int siguienteDireccion;
    private int siguienteTemporal;

    void reiniciar(Collection<Cuadrupla> cuadruplas) {
        temporales.clear();
        direcciones.clear();
        siguienteDireccion = 0;
        for (Cuadrupla cuadrupla : cuadruplas) {
            registrar(cuadrupla.resultado());
            registrar(cuadrupla.arg1());
            registrar(cuadrupla.arg2());
        }
        siguienteTemporal = temporales.stream()
                .mapToInt(nombre -> parseInt(nombre.substring(1)))
                .max()
                .orElse(0);
    }

    List<String> temporales() {
        return new ArrayList<>(temporales);
    }

    List<String> direcciones() {
        return new ArrayList<>(direcciones);
    }

    String nuevoTemporal() {
        String temporal;
        do {
            temporal = "t" + (++siguienteTemporal);
        } while (temporales.contains(temporal));
        temporales.add(temporal);
        return temporal;
    }

    String nuevaDireccion() {
        String direccion = "d" + (++siguienteDireccion);
        direcciones.add(direccion);
        return direccion;
    }

    private void registrar(String operando) {
        if (operando == null) return;
        Matcher matcher = TEMPORAL_EN_OPERANDO.matcher(operando);
        while (matcher.find()) temporales.add(matcher.group());
    }

    private int parseInt(String valor) {
        try {
            return Integer.parseInt(valor.trim());
        } catch (Exception e) {
            return 0;
        }
    }
}