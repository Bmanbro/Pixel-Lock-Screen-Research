package dev.prism.lockstudio;

import java.util.ArrayDeque;

/** Alpha-only snapshots have a strict combined history budget, independent of image content. */
final class MaskHistory {
    private final int byteBudget;
    private final ArrayDeque<byte[]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    MaskHistory(int byteBudget) { this.byteBudget = Math.max(0, byteBudget); }
    void checkpoint(byte[] alpha) { redo.clear(); undo.addLast(alpha); trim(); }
    boolean canUndo() { return !undo.isEmpty(); }
    boolean canRedo() { return !redo.isEmpty(); }
    byte[] undo(byte[] current) {
        if (undo.isEmpty()) return null;
        byte[] previous = undo.removeLast(); redo.addLast(current); trim(); return previous;
    }
    byte[] redo(byte[] current) {
        if (redo.isEmpty()) return null;
        byte[] next = redo.removeLast(); undo.addLast(current); trim(); return next;
    }
    int bytes() {
        int sum = 0;
        for (byte[] item : undo) sum += item.length;
        for (byte[] item : redo) sum += item.length;
        return sum;
    }
    private void trim() {
        while (bytes() > byteBudget || undo.size() + redo.size() > 16) {
            if (!undo.isEmpty()) undo.removeFirst(); else if (!redo.isEmpty()) redo.removeFirst(); else break;
        }
    }
    void clear() { undo.clear(); redo.clear(); }
}
