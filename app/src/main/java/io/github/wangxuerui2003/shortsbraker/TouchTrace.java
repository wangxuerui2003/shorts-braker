package io.github.wangxuerui2003.shortsbraker;

public final class TouchTrace {
    private static final long MAX_TAP_MS = 450L;

    private enum State { IDLE, TRACKING, INVALID }

    private final float slop;
    private final boolean usable;
    private State state = State.IDLE;
    private float startX;
    private float startY;
    private float maxAbsX;
    private float maxAbsY;
    private long startTimeMs;
    private boolean startsInBar;
    private final ReversalWatch horizontal = new ReversalWatch();
    private final ReversalWatch vertical = new ReversalWatch();

    public TouchTrace(float slop) {
        this.slop = slop;
        usable = finite(slop) && slop > 0.0f;
    }

    public void begin(float x, float y, long timeMs, boolean startsInBar) {
        boolean malformed = state != State.IDLE;
        reset(x, y, timeMs, startsInBar);
        state = malformed || !usable || !finite(x) || !finite(y) ? State.INVALID : State.TRACKING;
    }

    public void move(float x, float y) {
        if (state != State.TRACKING) return;
        if (!sample(x, y)) state = State.INVALID;
    }

    public void cancel() {
        if (state == State.TRACKING) state = State.INVALID;
    }

    public DragRule.Action finish(float x, float y, long timeMs, boolean endsInBar) {
        if (state == State.IDLE) return DragRule.Action.BLOCK;
        if (state == State.INVALID) {
            state = State.IDLE;
            return DragRule.Action.BLOCK;
        }

        boolean valid = finite(x) && finite(y) && timeMs >= startTimeMs && sample(x, y);
        DragRule.Action result = DragRule.Action.BLOCK;
        if (valid) {
            result = DragRule.classify(x - startX, y - startY, maxAbsX, maxAbsY,
                    slop, startsInBar && endsInBar);
            if (result == DragRule.Action.SEEK
                    && (horizontal.reversed() || vertical.reversed() || maxAbsY > verticalSeekLimit())) {
                result = DragRule.Action.BLOCK;
            }
            if (result == DragRule.Action.TAP && overTapDuration(timeMs, startTimeMs)) {
                result = DragRule.Action.BLOCK;
            }
        }
        state = State.IDLE;
        return result;
    }

    private void reset(float x, float y, long timeMs, boolean inBar) {
        startX = x;
        startY = y;
        startTimeMs = timeMs;
        startsInBar = inBar;
        maxAbsX = 0.0f;
        maxAbsY = 0.0f;
        horizontal.reset();
        vertical.reset();
    }

    private boolean sample(float x, float y) {
        if (!finite(x) || !finite(y)) return false;
        float dx = x - startX;
        float dy = y - startY;
        if (!finite(dx) || !finite(dy)) return false;
        maxAbsX = Math.max(maxAbsX, Math.abs(dx));
        maxAbsY = Math.max(maxAbsY, Math.abs(dy));
        horizontal.sample(dx, slop);
        vertical.sample(dy, slop);
        return true;
    }

    private float verticalSeekLimit() {
        return slop >= Float.MAX_VALUE / 2.0f ? Float.MAX_VALUE : slop * 2.0f;
    }

    private static boolean overTapDuration(long endMs, long startMs) {
        if (endMs < startMs) return true;
        try {
            return Math.subtractExact(endMs, startMs) > MAX_TAP_MS;
        } catch (ArithmeticException overflow) {
            return true;
        }
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    private static final class ReversalWatch {
        private float bestProgress;
        private boolean reversed;
        private int direction;

        void reset() {
            bestProgress = 0.0f;
            reversed = false;
            direction = 0;
        }

        void sample(float displacement, float slop) {
            if (direction == 0) {
                if (displacement > slop) {
                    direction = 1;
                    bestProgress = displacement;
                } else if (displacement < -slop) {
                    direction = -1;
                    bestProgress = -displacement;
                }
                return;
            }

            float progress = direction > 0 ? displacement : -displacement;
            if (progress >= bestProgress) {
                bestProgress = progress;
            } else if (bestProgress - progress > slop) {
                reversed = true;
            }
        }

        boolean reversed() {
            return reversed;
        }
    }
}
