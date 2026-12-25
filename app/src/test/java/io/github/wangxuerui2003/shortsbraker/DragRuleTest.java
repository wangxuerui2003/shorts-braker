package io.github.wangxuerui2003.shortsbraker;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public final class DragRuleTest {
    private static final float SLOP = 20.0f;


    @Test public void tapCases() {
        expect("stationary touch", DragRule.Action.TAP,
                0, 0, 0, 0, true);
        expect("small movement inside slop", DragRule.Action.TAP,
                8, 6, 10, 7, false);
        expect("movement exactly at slop", DragRule.Action.TAP,
                SLOP, 0, SLOP, 0, true);
        expect("small final point but path crossed slop", DragRule.Action.BLOCK,
                2, 1, 30, 1, true);
    }

    @Test public void blockingCases() {
        expect("horizontal drag outside seek bar", DragRule.Action.BLOCK,
                100, 0, 100, 0, false);
        expect("vertical swipe outside seek bar", DragRule.Action.BLOCK,
                0, 100, 0, 100, false);
        expect("vertical swipe inside seek bar", DragRule.Action.BLOCK,
                0, 100, 4, 100, true);
        expect("diagonal drag inside seek bar", DragRule.Action.BLOCK,
                100, 60, 100, 60, true);
        expect("vertical loop hidden by horizontal end point", DragRule.Action.BLOCK,
                100, 0, 100, 50, true);
        expect("large horizontal reversal", DragRule.Action.BLOCK,
                70, 0, 100, 0, true);
        expect("large vertical correction", DragRule.Action.BLOCK,
                100, 0, 100, 45, true);
    }

    @Test public void seekCases() {
        expect("clean rightward seek", DragRule.Action.SEEK,
                100, 0, 100, 0, true);
        expect("clean leftward seek", DragRule.Action.SEEK,
                -80, 0, 80, 0, true);
        expect("seek just beyond slop", DragRule.Action.SEEK,
                SLOP + 1, 0, SLOP + 1, 0, true);
        expect("shallow mostly horizontal drag", DragRule.Action.SEEK,
                100, 40, 100, 40, true);
        expect("small horizontal correction", DragRule.Action.SEEK,
                80, 0, 95, 0, true);
        expect("small vertical correction", DragRule.Action.SEEK,
                100, 5, 100, 25, true);
    }

    @Test public void invalidInputCases() {
        expect("zero slop fails closed", DragRule.Action.BLOCK,
                0, 0, 0, 0, 0, true);
        expect("negative slop fails closed", DragRule.Action.BLOCK,
                0, 0, 0, 0, -1, true);
        expect("NaN displacement fails closed", DragRule.Action.BLOCK,
                Float.NaN, 0, 0, 0, SLOP, true);
        expect("infinite displacement fails closed", DragRule.Action.BLOCK,
                Float.POSITIVE_INFINITY, 0, 0, 0, SLOP, true);
        expect("negative horizontal maximum fails closed", DragRule.Action.BLOCK,
                0, 0, -1, 0, SLOP, true);
        expect("negative vertical maximum fails closed", DragRule.Action.BLOCK,
                0, 0, 0, -1, SLOP, true);
    }

    private static void expect(String name, DragRule.Action expected,
            float dx, float dy, float maxAbsX, float maxAbsY, boolean inSeekBar) {
        expect(name, expected, dx, dy, maxAbsX, maxAbsY, SLOP, inSeekBar);
    }

    private static void expect(String name, DragRule.Action expected,
            float dx, float dy, float maxAbsX, float maxAbsY, float slop, boolean inSeekBar) {
        assertEquals(name, expected, DragRule.classify(dx, dy, maxAbsX, maxAbsY, slop, inSeekBar));
    }
}
