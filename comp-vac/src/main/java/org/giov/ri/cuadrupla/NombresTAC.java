package org.giov.ri.cuadrupla;

import org.giov.ast.NodoAST;
import org.giov.ast.nodos.declaraciones.NodoParametro;
import org.giov.simbolos.modelo.Simbolo;
import org.giov.tipos.compuestos.Clase;
import org.giov.tipos.Tipo;

import java.util.List;
import java.util.function.Function;

/**
 * Construye firmas, nombres de funciones y tokens de tipo usados en TAC.
 */
final class NombresTAC {

    private NombresTAC() {
    }

    static String firma(String nombre, List<NodoParametro> parametros,
                        Function<NodoAST, Tipo> resolvedorTipo) {
        if (parametros.isEmpty()) return nombre;
        List<String> tipos = parametros.stream()
                .map(parametro -> resolvedorTipo.apply(parametro))
                .map(NombresTAC::tokenTipo)
                .toList();
        return nombre + "_" + String.join("_", tipos);
    }

    static String nombreFuncion(Simbolo simbolo) {
        String firma = firma(simbolo);
        return simbolo.getClaseDeclarante() == null
                ? firma : simbolo.getClaseDeclarante() + "::" + firma;
    }

    static String firma(Simbolo simbolo) {
        if (simbolo.getTiposParametros().isEmpty()) return simbolo.getNombre();
        return simbolo.getNombre() + "_" + simbolo.getTiposParametros().stream()
                .map(NombresTAC::tokenTipo)
                .reduce((izquierda, derecha) -> izquierda + "_" + derecha)
                .orElse("");
    }

    static String tokenTipo(Tipo tipo) {
        String nombre = tipo instanceof Clase clase
                ? clase.getIdentificador() : tipo.getNombre();
        return nombre.replace("_", "__")
                .replace(".", "_p_").replace("[", "_l_")
                .replace("]", "_r_").replace(",", "_c_");
    }
}
