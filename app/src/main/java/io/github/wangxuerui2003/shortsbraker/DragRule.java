package io.github.wangxuerui2003.shortsbraker;

public final class DragRule {
    private static final float HORIZONTAL_DOMINANCE = 2.0f;

    public enum Action { BLOCK, TAP, SEEK }

    private DragRule() {}

    public static Action classify(float dx, float dy, float maxAbsX, float maxAbsY,
            float slop, boolean inSeekBar) {
        if (!finite(dx) || !finite(dy) || !finite(maxAbsX) || !finite(maxAbsY) || !finite(slop)
                || slop <= 0.0f || maxAbsX < 0.0f || maxAbsY < 0.0f) {
            return Action.BLOCK;
        }

        float endX = Math.abs(dx);
        float endY = Math.abs(dy);
        float pathX = Math.max(maxAbsX, endX);
        float pathY = Math.max(maxAbsY, endY);

        if (pathX <= slop && pathY <= slop) return Action.TAP;
        if (!inSeekBar) return Action.BLOCK;

        boolean significantHorizontal = endX > slop && endX >= pathY * HORIZONTAL_DOMINANCE;
        boolean noHorizontalReversal = pathX - endX <= slop;
        boolean noVerticalReversal = pathY - endY <= slop;
        return significantHorizontal && noHorizontalReversal && noVerticalReversal
                ? Action.SEEK : Action.BLOCK;
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
