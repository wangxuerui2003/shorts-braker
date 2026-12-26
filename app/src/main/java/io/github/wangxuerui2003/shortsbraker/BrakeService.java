package io.github.wangxuerui2003.shortsbraker;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.LinkedHashSet;

/** Only a focused, positively recognized player may own a touch overlay. */
public final class BrakeService extends AccessibilityService {
    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private Shield shield;
    private final FeedSession session = new FeedSession();
    private RuleStore store;
    private Rulebook rulebook;
    private AccessibilityNodeInfo commentList;
    private int retries;
    private long openingUntil;
    private long restUntil;
    private boolean active;
    private LessonRunner lessons;
    private final Runnable verifyOpening = this::inspect;
    private static BrakeService live;
    private static int ownScreens;

    static BrakeService live() { return live; }
    static void trace(String event) {
        if (BuildConfig.DEBUG) Log.i("ShortsBraker", event);
    }

    @Override protected void onServiceConnected() {
        wm = getSystemService(WindowManager.class);
        store = RuleStore.get(this);
        rulebook = store.rules();
        lessons = new LessonRunner(this, wm);
        lessons.ownScreens(ownScreens);
        subscribe();
        setCacheEnabled(false);
        active = true;
        live = this;
        trace("connected");
        refresh();
    }

    void subscribe() {
        var info = getServiceInfo();
        var packages = new LinkedHashSet<>(rulebook.packages());
        if (lessons != null && lessons.lesson() != null) packages.add(lessons.lesson().pkg());
        info.packageNames = packages.toArray(String[]::new);
        setServiceInfo(info);
    }

    void reloadRules() {
        rulebook = store.reload();
        subscribe();
        openingUntil = 0;
        commentList = null;
        hide();
        session.reset();
        refresh();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!active) return;
        if (lessons != null && lessons.teaching()) {
            lessons.onEvent(event);
            return;
        }
        var rule = rulebook.find(event.getPackageName());
        if (rule == null) return;
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            CharSequence name = event.getClassName();
            if (name != null && rule.opening(name.toString()) != null && !session.owns(rule, event.getWindowId())) {
                session.enter(rule, event.getWindowId(), name.toString());
                openingUntil = SystemClock.uptimeMillis() + 750;
                main.removeCallbacks(verifyOpening);
                main.postDelayed(verifyOpening, 760);
                trace("player opening");
            } else if (name != null && (rule.lists(name.toString())
                    || name.toString().startsWith(rule.pkg() + "."))) {
                session.enter(rule, event.getWindowId(), name.toString());
            }
            if (!rule.accepts(session.activity(rule, event.getWindowId()))) {
                if (shield != null) hide();
                retries = 0;
                main.removeCallbacks(inspectLater);
                return;
            }
            refresh();
        } else if (rule.accepts(session.activity(rule, event.getWindowId()))) {
            String activity = session.activity(rule, event.getWindowId());
            Player feed = rule.feed(activity);
            if (feed != null) observe(rule, feed, event);
            // Merge bursts of progress updates without delaying the first frame indefinitely.
            if (!main.hasCallbacks(inspectLater)) main.postDelayed(inspectLater,
                    shield == null ? Math.max(16, restUntil - SystemClock.uptimeMillis()) : 100);
        }
    }

    void startLesson(Lesson next) {
        lessons.start(next);
    }

    static void ownScreen(boolean resumed) {
        ownScreens = Math.max(0, ownScreens + (resumed ? 1 : -1));
        if (live != null && live.lessons != null) live.lessons.ownScreens(ownScreens);
    }

    RuleStore store() { return store; }
    Rulebook rulebook() { return rulebook; }
    void resetSession() { session.reset(); }

    AccessibilityNodeInfo focusedApplicationRoot() {
        for (AccessibilityWindowInfo window : getWindows()) {
            if (window.isFocused() && window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION)
                return window.getRoot();
        }
        return null;
    }

    private void observe(AppRule rule, Player player, AccessibilityEvent event) {
        if (!session.owns(rule, event.getWindowId())) return;
        var node = event.getSource();
        if (node == null || !rule.pkg().equals(node.getPackageName())) return;
        if (rule.fullId(player.pager()).equals(node.getViewIdResourceName())) {
            boolean found = false;
            String childId = rule.fullId(player.required().get(0));
            for (int i = 0; i < Math.min(node.getChildCount(), 8); i++) {
                var child = node.getChild(i);
                if (child != null && childId.equals(child.getViewIdResourceName())) {
                    found = true;
                    break;
                }
            }
            session.observePager(PlayerReader.bounds(node), found);
        } else if (player.events().panelClass().equals(event.getClassName())) {
            session.observePanel(PlayerReader.bounds(node), node.getChildCount(),
                    wm.getCurrentWindowMetrics().getBounds().height());
            if (!session.panelOpen()) commentList = null;
            else if (node.getChildCount() > 0) commentList = node;
        }
    }

    // Some versions don't emit a final scroll event when the comment sheet closes.
    // Keep just the list container while open and recheck it, never visit its rows.
    private void checkPanel() {
        if (commentList == null || !session.panelOpen()) {
            commentList = null;
            return;
        }
        if (commentList.getWindowId() == shield.player.id() && commentList.refresh()
                && commentList.isVisibleToUser() && commentList.getChildCount() > 0) {
            var bounds = PlayerReader.bounds(commentList);
            int height = wm.getCurrentWindowMetrics().getBounds().height();
            if (bounds.present() && bounds.top() < height * .9 && bounds.bottom() > height * .7) return;
        }
        trace("panel closed");
        commentList = null;
        session.panelGone();
        inspect();
    }

    private final Runnable inspectLater = this::inspect;
    void refresh() {
        retries = 3;
        inspect();
    }

    private boolean focused(int windowId) {
        if (!getSystemService(PowerManager.class).isInteractive()
                || getSystemService(KeyguardManager.class).isKeyguardLocked()) return false;
        for (AccessibilityWindowInfo window : getWindows()) {
            if (window.isFocused()) {
                return window.getId() == windowId && !window.isInPictureInPictureMode()
                        && window.getType() == AccessibilityWindowInfo.TYPE_APPLICATION;
            }
        }
        return false;
    }

    private PlayerWindow current(AccessibilityNodeInfo root) {
        if (root == null || !focused(root.getWindowId())) return null;
        var bounds = wm.getCurrentWindowMetrics().getBounds();
        return PlayerReader.read(root, session, bounds.width(), bounds.height(), rulebook, this);
    }

    private final Runnable checkFocus = new Runnable() {
        @Override public void run() {
            // We intentionally don't subscribe to other apps' events.
            if (shield == null) return;
            if (!focused(shield.player.id())) {
                hide();
                session.reset();
            } else {
                checkPanel();
                if (shield != null && !main.hasCallbacks(this)) main.postDelayed(this, 120);
            }
        }
    };

    private void inspect() {
        main.removeCallbacks(inspectLater);
        if (!active || (lessons != null && lessons.teaching())) return;
        long started = SystemClock.uptimeMillis();
        var root = getRootInActiveWindow();
        PlayerWindow player = current(root);
        // Big pages are slow to read. Rest in proportion, so scrolling a normal page stays cheap.
        long read = SystemClock.uptimeMillis();
        restUntil = read + Math.min(250, 3 * (read - started));
        if (player != null) openingUntil = 0;
        // The story activity can be focused before the animated pager reaches full width.
        // Block motion during that transition but never replay into an unverified player.
        if (player == null && root != null && SystemClock.uptimeMillis() < openingUntil) {
            var rule = rulebook.find(root.getPackageName());
            var rect = wm.getCurrentWindowMetrics().getBounds();
            String activity = rule == null ? null : session.activity(rule, root.getWindowId());
            Player opening = rule == null || activity == null ? null : rule.opening(activity);
            if (opening != null && rect.height() > rect.width() && focused(root.getWindowId())) {
                player = new PlayerWindow(rule, opening, root.getWindowId(), Box.EMPTY, Box.EMPTY);
            }
        }
        if (!session.panelOpen()) commentList = null;
        if (shield != null && !shield.player.samePage(player)) hide();
        if (player == null) {
            if (retries > 0) {
                long delay = switch (retries--) { case 3 -> 40; case 2 -> 110; default -> 260; };
                main.postDelayed(inspectLater, delay);
            }
            return;
        }
        retries = 0;
        if (shield != null) {
            shield.player = player;
            return;
        }
        Shield view = new Shield(this, player);
        try {
            wm.addView(view, Shield.params());
            shield = view;
            if (lessons != null) lessons.shieldAttached();
            main.postDelayed(checkFocus, 120);
            trace("guard on");
        } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException ignored) {
            trace("window unavailable");
        }
    }

    boolean canReplay(Shield owner, PlayerWindow original, boolean seek) {
        if (shield != owner || !focused(original.id())) return false;
        PlayerWindow now = current(getRootInActiveWindow());
        return original.samePage(now) && (!seek || original.bar().equals(now.bar()));
    }

    boolean consumeTap(Shield owner, float x, float y) {
        if (shield != owner || !focused(owner.player.id())) return true;
        var root = getRootInActiveWindow();
        return !owner.player.samePage(current(root)) || PlayerReader.consumeTap(owner.player, root, x, y);
    }

    boolean consumeSeek(Shield owner, float x, float y, float endX) {
        if (shield != owner || !focused(owner.player.id())) return true;
        var root = getRootInActiveWindow();
        boolean rtl = getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        return !owner.player.samePage(current(root))
                || PlayerReader.consumeSeek(owner.player, root, x, y, endX, rtl);
    }

    void hide() {
        main.removeCallbacks(checkFocus);
        if (shield == null) return;
        Shield old = shield;
        shield = null;
        wm.removeViewImmediate(old);
        trace("guard off");
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        hide();
        if (active) refresh();
    }

    @Override public void onInterrupt() {
        main.removeCallbacksAndMessages(null);
        openingUntil = 0;
        retries = 0;
        commentList = null;
        session.reset();
        hide();
    }

    @Override public boolean onUnbind(Intent intent) {
        shutdown();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        shutdown();
        super.onDestroy();
    }

    private void shutdown() {
        active = false;
        if (live == this) live = null;
        main.removeCallbacksAndMessages(null);
        openingUntil = 0;
        retries = 0;
        commentList = null;
        if (lessons != null) lessons.shutdown();
        session.reset();
        hide();
    }
}
