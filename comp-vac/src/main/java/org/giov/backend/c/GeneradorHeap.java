package org.giov.backend.c;

import org.giov.intermediatecode.tac.Cuadrupla;
import org.giov.frontend.semantic.ColeccionContext;

import java.util.ArrayList;
import java.util.List;

public class GeneradorHeap {

    private final List<Block> blocks = new ArrayList<>();
    private final TiposCompuestosC tiposCompuestos;

    public GeneradorHeap(List<Cuadrupla> cuadruplas, ColeccionContext contexto) {
        this(cuadruplas, new TiposCompuestosC(contexto));
    }

    GeneradorHeap(List<Cuadrupla> cuadruplas, TiposCompuestosC tiposCompuestos) {
        this.tiposCompuestos = tiposCompuestos;
        // La celda 0 queda reservada para representar null.
        int h = 1;
        for (Cuadrupla c : cuadruplas) {
            if ("new_array_init".equals(c.op()) || "new_array".equals(c.op())) {
                Block b = new Block();
                b.target = c.resultado();
                b.offset = h;
                b.size = parseInt(c.arg1());
                h += Math.max(b.size, 1);
                blocks.add(b);
            } else if ("new".equals(c.op())) {
                Block b = new Block();
                b.target = c.resultado();
                b.offset = h;

                b.size = c.arg2() == null ? sizeOf(c.arg1()) : parseInt(c.arg2());
                h += Math.max(b.size, 1);
                blocks.add(b);
            }
        }
    }

    public List<Block> getBlocks() {
        return blocks;
    }

    public int sizeOf(String clase) {
        return tiposCompuestos.tamanoEnCeldas(clase);
    }

    private int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    public String emitirPlan() {
        StringBuilder sb = new StringBuilder();
        sb.append("/* --- Heap plan --- */\n");
        for (Block b : blocks) {
            sb.append(String.format("/*  heap[%3d]  %-12s (%d) */\n", b.offset, b.target, b.size));
        }
        return sb.toString();
    }

    public static class Block {
        public String target;
        public int offset;
        public int size;
    }
}