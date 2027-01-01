package org.giov.intermediatecode.tac;

import org.giov.frontend.ast.NodoAST;
import org.giov.frontend.ast.nodos.declaraciones.NodoParametro;
import org.giov.frontend.symbols.modelo.Simbolo;
import org.giov.frontend.types.compuestos.Clase;
import org.giov.frontend.types.Tipo;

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
                .map(resolvedorTipo)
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

    /**
     * Devuelve el nombre canónico del tipo; las clases incluyen su paquete.
     */
    static String nombreTipo(Tipo tipo) {
        if (tipo == null) return "";
        return tipo instanceof Clase clase ? clase.getIdentificador() : tipo.getNombre();
    }

    /**
     * Codifica un tipo para usarlo dentro de firmas de funciones.
     */
    static String tokenTipo(Tipo tipo) {
        String nombre = nombreTipo(tipo);
        return nombre.replace("_", "__")
                .replace(".", "_p_").replace("[", "_l_")
                .replace("]", "_r_").replace(",", "_c_");
    }
}
