package dev.prism.lockstudio;

import java.nio.FloatBuffer;
import org.junit.Test;
import static org.junit.Assert.*;

public class MaskAlgorithmsTest {
    @Test public void confidenceKeepsSoftEdgesAndRejectsInvalidValues() {
        FloatBuffer input = FloatBuffer.wrap(new float[]{0, .15f, .5f, .85f, 1, Float.NaN});
        byte[] alpha = MaskAlgorithms.confidenceAlpha(input, 3, 2);
        assertEquals(0, alpha[0] & 255); assertEquals(0, alpha[1] & 255);
        assertEquals(128, alpha[2] & 255); assertEquals(255, alpha[3] & 255);
        assertEquals(255, alpha[4] & 255); assertEquals(0, alpha[5] & 255);
        assertEquals("Conversion does not consume the caller's buffer", 0, input.position());
    }
    @Test public void rejectsIncompleteModelResult() {
        assertThrows(IllegalArgumentException.class, () -> MaskAlgorithms.confidenceAlpha(FloatBuffer.allocate(3), 2, 2));
    }
    @Test public void colorSelectionCannotCrossAContrastingBoundaryOrJumpToDisconnectedIsland() {
        int white = 0xffeeeeee, black = 0xff111111;
        int[] colors = {white, white, black, white, white, black, black, white, black, black, black, white};
        byte[] region = MaskAlgorithms.colorRegion(colors, 4, 3, 0, 0, 20);
        assertEquals(255, region[0] & 255); assertEquals(255, region[1] & 255); assertEquals(255, region[4] & 255);
        assertEquals(0, region[2]); assertEquals("Disconnected matching colors must stay unselected", 0, region[3]);
        assertEquals(0, region[7]);
    }
    @Test public void colorSelectionDoesNotDriftAlongAGradient() {
        byte[] region = MaskAlgorithms.colorRegion(new int[]{0xff101010, 0xff202020, 0xff303030, 0xff404040}, 4, 1, 0, 0, 20);
        assertEquals(255, region[1] & 255); assertEquals(0, region[2]);
    }
    @Test public void historyRestoresEditsAndDropsRedoAfterNewPainting() {
        MaskHistory history = new MaskHistory(12);
        history.checkpoint(new byte[]{0, 0}); history.checkpoint(new byte[]{1, 0});
        assertArrayEquals(new byte[]{1, 0}, history.undo(new byte[]{1, 1}));
        assertArrayEquals(new byte[]{0, 0}, history.undo(new byte[]{1, 0}));
        assertArrayEquals(new byte[]{1, 0}, history.redo(new byte[]{0, 0}));
        history.checkpoint(new byte[]{1, 0}); assertFalse(history.canRedo());
    }
    @Test public void historyEnforcesCombinedBudget() {
        MaskHistory history = new MaskHistory(8);
        for (int i = 0; i < 100; i++) history.checkpoint(new byte[4]);
        assertEquals(8, history.bytes()); history.undo(new byte[4]); assertEquals(8, history.bytes());
        history.undo(new byte[4]); assertFalse(history.canUndo()); assertTrue(history.canRedo());
        history.redo(new byte[4]); assertEquals(8, history.bytes());
    }
}
