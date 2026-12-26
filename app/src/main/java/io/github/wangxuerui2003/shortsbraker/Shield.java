package io.github.wangxuerui2003.shortsbraker;

import android.accessibilityservice.AccessibilityService.GestureResultCallback;
import android.accessibilityservice.GestureDescription;
import android.annotation.SuppressLint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Region;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

@SuppressLint("ViewConstructor") // Created only by the service, never inflated.
final class Shield extends FrameLayout {
    private final BrakeService service;
    private final TouchTrace trace;
    private float startX, startY;
    private PlayerWindow original;
    PlayerWindow player;
    private boolean hinted;
    private int generation;
    private boolean replaying;
    private boolean replayHitShield;
    private long suppressBefore;
    private Runnable dispatchReplay;
    private Runnable timeout;

    static WindowManager.LayoutParams params() {
        var p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.setTitle("ShortsBraker");
        return p;
    }

    Shield(BrakeService service, PlayerWindow player) {
        super(service);
        this.service = service;
        this.player = player;
        trace = new TouchTrace(ViewConfiguration.get(service).getScaledTouchSlop());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        if (player.panel().present()) post(() -> region(false));
    }

    // Let only the starting point of the injected gesture through. Android retains the
    // target of DOWN until UP. Never disable touch handling for the entire surface.
    private void region(boolean open) {
        var surface = getRootSurfaceControl();
        if (surface == null) return;
        Region area = new Region(0, 0, getWidth(), getHeight());
        int[] origin = new int[2];
        getLocationOnScreen(origin);
        var panel = player.panel();
        if (panel.present()) area.op(0, Math.max(0, panel.top() - origin[1]), getWidth(), getHeight(),
                Region.Op.DIFFERENCE);
        if (open) {
            int x = Math.round(startX) - origin[0], y = Math.round(startY) - origin[1];
            int radius = Math.round(8 * getResources().getDisplayMetrics().density);
            area.op(x - radius, y - radius, x + radius + 1, y + radius + 1, Region.Op.DIFFERENCE);
        }
        surface.setTouchableRegion(area);
        requestLayout();
        invalidate();
    }

    @SuppressLint("ClickableViewAccessibility") // Transparent gesture filter, not a button.
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        float x = e.getRawX(), y = e.getRawY();
        if (action == MotionEvent.ACTION_DOWN) {
            if (replaying || e.getDownTime() < suppressBefore) {
                boolean sameStart = Math.abs(x - startX) <= 2 && Math.abs(y - startY) <= 2;
                if (e.getDownTime() < suppressBefore && sameStart) replayHitShield = true;
                BrakeService.trace("ignored replay");
                return true;
            }
            original = player;
            startX = x;
            startY = y;
            trace.begin(x, y, e.getEventTime(), original.bar().contains(x, y));
        }
        if (original == null) return true;
        if (e.getPointerCount() != 1 || action == MotionEvent.ACTION_CANCEL) trace.cancel();
        for (int i = 0; i < e.getHistorySize(); i++)
            trace.move(e.getHistoricalX(i) + x - e.getX(), e.getHistoricalY(i) + y - e.getY());
        if (action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) {
            trace.move(x, y);
            return true;
        }
        PlayerWindow down = original;
        original = null;
        DragRule.Action result = trace.finish(x, y, e.getEventTime(), down.bar().contains(x, y));
        if (action == MotionEvent.ACTION_CANCEL) return true;
        BrakeService.trace(result.name());
        if (result == DragRule.Action.BLOCK) {
            if (!hinted) hint();
        } else {
            boolean consumed = result == DragRule.Action.TAP
                    ? service.consumeTap(this, startX, startY)
                    : service.consumeSeek(this, startX, startY, x);
            if (!consumed) replay(down, x, result == DragRule.Action.SEEK);
        }
        return true;
    }

    private void hint() {
        hinted = true;
        TextView label = new TextView(service);
        label.setText(R.string.swipe_hint);
        label.setTextSize(14);
        label.setTextColor(0xffffffff);
        float dp = getResources().getDisplayMetrics().density;
        int pad = Math.round(10 * dp);
        label.setPadding(pad * 2, pad, pad * 2, pad);
        var bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(pad * 3);
        bg.setColor(0xea153b36);
        label.setBackground(bg);
        LayoutParams lp = new LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = 6 * pad;
        addView(label, lp);
        label.animate().alpha(0).setStartDelay(850).setDuration(200)
                .withEndAction(() -> removeView(label)).start();
    }

    private void replay(PlayerWindow down, float endX, boolean drag) {
        replay(down, endX, drag, 0);
    }

    private void replay(PlayerWindow down, float endX, boolean drag, int retry) {
        int token = ++generation;
        replaying = true;
        replayHitShield = false;
        Path path = new Path();
        path.moveTo(startX, startY);
        if (drag) path.lineTo(endX, startY);
        var gesture = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, drag ? 230 : 90))
                .build();
        Runnable complete = () -> {
            if (generation != token) return;
            boolean hitShield = replayHitShield;
            finish(token);
            if (hitShield && retry == 0 && isAttachedToWindow()) {
                BrakeService.trace("retry replay");
                postDelayed(() -> {
                    if (original == null && !replaying) replay(down, endX, drag, retry + 1);
                }, 120);
            }
        };
        timeout = complete;
        region(true);
        dispatchReplay = () -> {
            if (token != generation || !isAttachedToWindow()) return;
            if (!service.canReplay(this, down, drag)) { BrakeService.trace("page changed"); finish(token); return; }
            suppressBefore = SystemClock.uptimeMillis() + (drag ? 260 : 65);
            boolean sent = service.dispatchGesture(gesture, new GestureResultCallback() {
                @Override public void onCompleted(GestureDescription g) { complete.run(); }
                @Override public void onCancelled(GestureDescription g) { BrakeService.trace("cancelled"); complete.run(); }
            }, null);
            if (!sent) complete.run();
        };
        postDelayed(timeout, 1500);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        Runnable dispatch = dispatchReplay;
        if (dispatch != null) {
            dispatchReplay = null;
            postDelayed(dispatch, 160);
        }
    }

    private void finish(int token) {
        if (generation != token) return;
        generation++;
        if (timeout != null) removeCallbacks(timeout);
        timeout = null;
        replaying = false;
        replayHitShield = false;
        region(false);
    }

    @Override protected void onDetachedFromWindow() {
        generation++;
        if (timeout != null) removeCallbacks(timeout);
        timeout = null;
        super.onDetachedFromWindow();
    }
}
