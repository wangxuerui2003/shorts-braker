package local.oneclip;

public final class TouchTraceTest {
    private static final float SLOP = 20.0f;
    private static final long START_TIME = 1000L;
    private static int checks;

    public static void main(String[] args) {
        tapCases();
        longPressCases();
        seekCases();
        reversalCases();
        stateCases();
        invalidInputCases();
        generatedCases();
        System.out.println("TouchTraceTest: " + checks + " checks passed");
    }

    private static void tapCases() {
        expect("stationary short tap", DragRule.Action.TAP,
                runTrace(SLOP, 120, false, false,
                        100, 200, 100, 200));
        expect("small jitter short tap", DragRule.Action.TAP,
                runTrace(SLOP, 300, false, false,
                        100, 200, 101, 199,
                        105, 197, 92, 204));
        expect("movement exactly at slop", DragRule.Action.TAP,
                runTrace(SLOP, 450, true, true,
                        100, 200, 120, 220));
        expect("zero duration tap", DragRule.Action.TAP,
                runTrace(SLOP, 0, false, false,
                        100, 200, 100, 200));
        expect("horizontal path beyond slop then returns", DragRule.Action.BLOCK,
                runTrace(SLOP, 200, false, false,
                        100, 200, 101, 200,
                        121, 200));
        expect("vertical path beyond slop then returns", DragRule.Action.BLOCK,
                runTrace(SLOP, 200, false, false,
                        100, 200, 101, 200,
                        100, 221));
    }

    private static void longPressCases() {
        expect("stationary press over 450 ms", DragRule.Action.BLOCK,
                runTrace(SLOP, 451, false, false,
                        100, 200, 100, 200));
        expect("small jitter press over 450 ms", DragRule.Action.BLOCK,
                runTrace(SLOP, 451, false, false,
                        100, 200, 105, 205,
                        103, 198));
        expect("press exactly 450 ms remains tap", DragRule.Action.TAP,
                runTrace(SLOP, 450, false, false,
                        100, 200, 100, 200));
    }

    private static void seekCases() {
        expect("clean rightward seek", DragRule.Action.SEEK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 260, 498,
                        150, 505, 220, 495));
        expect("clean leftward seek", DragRule.Action.SEEK,
                runTrace(SLOP, 600, true, true,
                        500, 500, 340, 498,
                        450, 505, 380, 495));
        expect("slow seek is not a long press", DragRule.Action.SEEK,
                runTrace(SLOP, 1200, true, true,
                        100, 500, 220, 500,
                        160, 500));
        expect("vertical deviation exactly twice slop", DragRule.Action.SEEK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 260, 540,
                        180, 520));
        expect("vertical deviation beyond twice slop", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 300, 541));
        expect("horizontal displacement just beyond slop", DragRule.Action.SEEK,
                runTrace(SLOP, 300, true, true,
                        100, 500, 121, 500));
        expect("horizontal displacement exactly at slop", DragRule.Action.TAP,
                runTrace(SLOP, 300, true, true,
                        100, 500, 120, 500));
        expect("horizontal dominance boundary", DragRule.Action.SEEK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 180, 540));
        expect("just below horizontal dominance boundary", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 179, 540));
        expect("seek starting outside bar", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, false, true,
                        100, 500, 220, 500));
        expect("seek ending outside bar", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, false,
                        100, 500, 220, 500));
        expect("seek with both ends outside bar", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, false, false,
                        100, 500, 220, 500));
        expect("vertical swipe inside bar", DragRule.Action.BLOCK,
                runTrace(SLOP, 300, true, true,
                        100, 500, 100, 600));
        expect("diagonal drag inside bar", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 200, 560));
        expect("negative absolute coordinates", DragRule.Action.SEEK,
                runTrace(SLOP, 600, true, true,
                        -300, -500, -180, -505,
                        -250, -498));
    }

    private static void reversalCases() {
        expect("horizontal reversal hidden by final maximum", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 200, 500,
                        200, 500, 170, 500, 200, 500));
        expect("horizontal retreat beyond slop", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 175, 500,
                        200, 500));
        expect("horizontal retreat exactly slop", DragRule.Action.SEEK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 180, 500,
                        200, 500));
        expect("horizontal reversal across the start", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 40, 500,
                        160, 500));
        expect("initial opposite movement beyond slop", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 200, 500,
                        79, 500, 150, 500));
        expect("initial opposite movement exactly slop", DragRule.Action.SEEK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 200, 500,
                        80, 500, 150, 500));
        expect("zigzag inside slop before seek", DragRule.Action.SEEK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 200, 500,
                        119, 500, 81, 500, 110, 500));
        expect("leftward reversal hidden by final maximum", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        500, 500, 400, 500,
                        400, 500, 430, 500, 400, 500));
        expect("vertical loop inside twice slop", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 200, 500,
                        150, 530));
        expect("vertical correction exactly slop", DragRule.Action.SEEK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 200, 505,
                        150, 525));
        expect("vertical reversal across the start", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 200, 470,
                        150, 530));
        expect("vertical zigzag exactly inside slop", DragRule.Action.SEEK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 200, 480,
                        150, 520));
        expect("vertical excursion beyond twice slop then return", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 200, 500,
                        150, 541));
        expect("upward deviation beyond twice slop", DragRule.Action.BLOCK,
                runTrace(SLOP, 600, true, true,
                        100, 500, 300, 459));
    }

    private static void stateCases() {
        TouchTrace idle = new TouchTrace(SLOP);
        expect("finish without begin", DragRule.Action.BLOCK,
                idle.finish(100, 200, 1100, false));

        TouchTrace repeatedTap = new TouchTrace(SLOP);
        repeatedTap.begin(100, 200, START_TIME, false);
        expect("first lift after tap", DragRule.Action.TAP,
                repeatedTap.finish(100, 200, 1100, false));
        expect("repeated lift after tap", DragRule.Action.BLOCK,
                repeatedTap.finish(100, 200, 1101, false));

        TouchTrace repeatedSeek = new TouchTrace(SLOP);
        repeatedSeek.begin(100, 500, START_TIME, true);
        repeatedSeek.move(160, 500);
        expect("first lift after seek", DragRule.Action.SEEK,
                repeatedSeek.finish(220, 500, 1300, true));
        expect("repeated lift after seek", DragRule.Action.BLOCK,
                repeatedSeek.finish(220, 500, 1301, true));

        TouchTrace cancelled = new TouchTrace(SLOP);
        cancelled.begin(100, 500, START_TIME, true);
        cancelled.move(160, 500);
        cancelled.cancel();
        cancelled.move(220, 500);
        expect("cancelled seek remains blocked", DragRule.Action.BLOCK,
                cancelled.finish(260, 500, 1300, true));
        cancelled.begin(100, 200, 2000, false);
        expect("trace recovers after cancelled finish", DragRule.Action.TAP,
                cancelled.finish(100, 200, 2100, false));

        TouchTrace immediateCancel = new TouchTrace(SLOP);
        immediateCancel.begin(100, 200, START_TIME, false);
        immediateCancel.cancel();
        expect("immediately cancelled tap", DragRule.Action.BLOCK,
                immediateCancel.finish(100, 200, 1100, false));

        TouchTrace idleCancel = new TouchTrace(SLOP);
        idleCancel.cancel();
        idleCancel.begin(100, 200, START_TIME, false);
        expect("idle cancel does not poison next gesture", DragRule.Action.TAP,
                idleCancel.finish(100, 200, 1100, false));

        TouchTrace idleMove = new TouchTrace(SLOP);
        idleMove.move(1000, 1000);
        idleMove.begin(100, 200, START_TIME, false);
        expect("idle move is ignored", DragRule.Action.TAP,
                idleMove.finish(100, 200, 1100, false));

        TouchTrace repeatedBegin = new TouchTrace(SLOP);
        repeatedBegin.begin(100, 500, START_TIME, true);
        repeatedBegin.begin(100, 500, 1100, true);
        expect("repeated begin invalidates the gesture", DragRule.Action.BLOCK,
                repeatedBegin.finish(220, 500, 1200, true));
        repeatedBegin.begin(100, 200, 2000, false);
        expect("trace recovers after repeated begin", DragRule.Action.TAP,
                repeatedBegin.finish(100, 200, 2100, false));

        TouchTrace cancelAfterFinish = new TouchTrace(SLOP);
        cancelAfterFinish.begin(100, 200, START_TIME, false);
        cancelAfterFinish.finish(100, 200, 1100, false);
        cancelAfterFinish.cancel();
        cancelAfterFinish.begin(100, 200, 2000, false);
        expect("cancel after finish does not poison next gesture", DragRule.Action.TAP,
                cancelAfterFinish.finish(100, 200, 2100, false));

        TouchTrace first = new TouchTrace(SLOP);
        TouchTrace second = new TouchTrace(SLOP);
        first.begin(100, 500, START_TIME, true);
        second.begin(100, 200, START_TIME, false);
        first.cancel();
        expect("independent instance remains valid", DragRule.Action.TAP,
                second.finish(100, 200, 1100, false));
        expect("cancelled independent instance", DragRule.Action.BLOCK,
                first.finish(220, 500, 1100, true));
    }

    private static void invalidInputCases() {
        expect("zero slop fails closed", DragRule.Action.BLOCK,
                runTrace(0, 600, true, true,
                        100, 500, 220, 500));
        expect("negative slop fails closed", DragRule.Action.BLOCK,
                runTrace(-1, 600, true, true,
                        100, 500, 220, 500));
        expect("NaN slop fails closed", DragRule.Action.BLOCK,
                runTrace(Float.NaN, 600, true, true,
                        100, 500, 220, 500));
        expect("infinite slop fails closed", DragRule.Action.BLOCK,
                runTrace(Float.POSITIVE_INFINITY, 600, true, true,
                        100, 500, 220, 500));

        TouchTrace badBegin = new TouchTrace(SLOP);
        badBegin.begin(Float.NaN, 200, START_TIME, true);
        expect("NaN begin coordinate", DragRule.Action.BLOCK,
                badBegin.finish(220, 500, 1300, true));

        TouchTrace badMove = new TouchTrace(SLOP);
        badMove.begin(100, 500, START_TIME, true);
        badMove.move(Float.NaN, 500);
        expect("NaN move poisons the gesture", DragRule.Action.BLOCK,
                badMove.finish(220, 500, 1300, true));
        badMove.begin(100, 200, 2000, false);
        expect("trace recovers after invalid finish", DragRule.Action.TAP,
                badMove.finish(100, 200, 2100, false));

        TouchTrace badFinish = new TouchTrace(SLOP);
        badFinish.begin(100, 500, START_TIME, true);
        badFinish.move(160, 500);
        expect("NaN finish coordinate", DragRule.Action.BLOCK,
                badFinish.finish(Float.NaN, 500, 1300, true));

        TouchTrace overflow = new TouchTrace(SLOP);
        overflow.begin(-Float.MAX_VALUE, 0, START_TIME, true);
        expect("coordinate subtraction overflow", DragRule.Action.BLOCK,
                overflow.finish(Float.MAX_VALUE, 0, 1300, true));

        expect("finish before begin time", DragRule.Action.BLOCK,
                runTrace(SLOP, -1, true, true,
                        100, 500, 220, 500));

        TouchTrace overflowingTime = new TouchTrace(SLOP);
        overflowingTime.begin(100, 200, Long.MIN_VALUE, false);
        expect("tap duration overflow fails closed", DragRule.Action.BLOCK,
                overflowingTime.finish(100, 200, Long.MAX_VALUE, false));
    }

    private static void generatedCases() {
        for (int i = 0; i < 30; i++) {
            float horizontalDirection = (i & 1) == 0 ? 1.0f : -1.0f;
            float verticalDirection = (i & 2) == 0 ? 1.0f : -1.0f;
            float vertical = (i % 7) * 5.0f;
            float horizontal = 60.0f + i * 3.0f;
            float startX = 500.0f;
            float startY = 500.0f;
            float endX = startX + horizontalDirection * horizontal;
            float endY = startY + verticalDirection * vertical;
            expect("generated clean seek " + i, DragRule.Action.SEEK,
                    runTrace(SLOP, 500 + i, true, true,
                            startX, startY, endX, endY,
                            (startX + endX) / 2.0f, (startY + endY) / 2.0f));
        }

        for (int i = 0; i < 20; i++) {
            float startX = 500.0f;
            float peak = 80.0f + i;
            float peakX = startX + peak;
            float retreatX = peakX - (SLOP + 1.0f + i % 5);
            expect("generated hidden horizontal reversal " + i, DragRule.Action.BLOCK,
                    runTrace(SLOP, 600, true, true,
                            startX, 500, peakX, 500,
                            peakX, 500, retreatX, 500, peakX, 500));
        }

        for (int i = 0; i < 20; i++) {
            float overshoot = SLOP * 2.0f + 1.0f + i;
            float horizontal = overshoot * 2.0f + 20.0f;
            expect("generated vertical cap " + i, DragRule.Action.BLOCK,
                    runTrace(SLOP, 600, true, true,
                            500, 500, 500 + horizontal, 500 + overshoot,
                            500 + horizontal / 2.0f, 500 + overshoot));
        }
    }

    private static DragRule.Action runTrace(float slop, long durationMs,
            boolean startsInBar, boolean endsInBar,
            float startX, float startY, float endX, float endY, float... moves) {
        if ((moves.length & 1) != 0) throw new IllegalArgumentException("moves must be x/y pairs");
        TouchTrace trace = new TouchTrace(slop);
        trace.begin(startX, startY, START_TIME, startsInBar);
        for (int i = 0; i < moves.length; i += 2) {
            trace.move(moves[i], moves[i + 1]);
        }
        return trace.finish(endX, endY, START_TIME + durationMs, endsInBar);
    }

    private static void expect(String name, DragRule.Action expected, DragRule.Action actual) {
        checks++;
        if (actual != expected) {
            throw new AssertionError(name + ": expected " + expected + " but got " + actual);
        }
    }
}
