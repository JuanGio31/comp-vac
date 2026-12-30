package org.giov.frontend.semantic.resolucion;

import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.Tipo;

import java.util.List;
import java.util.Objects;

/**
 * Utilidad para seleccionar la mejor sobrecarga de función, método o constructor
 * dada una lista de candidatos y los tipos de los argumentos.
 */
public final class ResolutorSobrecargas {

    private ResolutorSobrecargas() {
    }

    /**
     * Elige la sobrecarga cuyos tipos de parámetros coinciden exactamente con
     * los argumentos. Si no hay coincidencia exacta, devuelve la primera
     * sobrecarga compatible mediante conversiones implícitas.
     */
    public static Simbolo seleccionar(List<Simbolo> candidatos, List<Tipo> tiposArgs) {
        Simbolo compatible = null;
        for (Simbolo candidato : candidatos) {
            if (candidato == null) continue;
            List<Tipo> parametros = candidato.getTiposParametros();
            if (parametros.size() != tiposArgs.size()) continue;
            boolean exacta = true;
            boolean asignable = true;
            for (int i = 0; i < parametros.size(); i++) {
                Tipo parametro = parametros.get(i);
                Tipo argumento = tiposArgs.get(i);
                if (!mismoTipo(parametro, argumento)) {
                    exacta = false;
                }
                if (parametro == null || argumento == null || !parametro.esAsignableDesde(argumento)) {
                    asignable = false;
                    break;
                }
            }
            if (!asignable) continue;
            if (exacta) return candidato;
            if (compatible == null) compatible = candidato;
        }
        return compatible;
    }

    private static boolean mismoTipo(Tipo a, Tipo b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return Objects.equals(a.getNombre(), b.getNombre());
    }
}
