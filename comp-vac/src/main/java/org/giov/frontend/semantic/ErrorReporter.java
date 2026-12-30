package org.giov.frontend.semantic;

import org.giov.util.Posicion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ErrorReporter {
    private final List<String> err;

    public ErrorReporter() {
        err = new ArrayList<>();
    }

    public void error(Posicion pos, String msg) {
        if (pos == null) {
            err.add("[ERROR] " + msg);
            return;
        }
        StringBuilder sb = new StringBuilder("[ERROR|");
        if (pos.lenguaje() != null) {
            sb.append(pos.lenguaje()).append('|');
        }
        if (pos.archivo() != null && !pos.archivo().isBlank()) {
            sb.append(pos.archivo()).append('|');
        }
        sb.append('{').append(pos.linea()).append(", ").append(pos.columna())
                .append("}] ").append(msg);
        err.add(sb.toString());
    }

    public List<String> getErrores() {
        return Collections.unmodifiableList(err);
    }

    public boolean hayErrores() {
        return !err.isEmpty();
    }

    public int cantidad() {
        return err.size();
    }
}
