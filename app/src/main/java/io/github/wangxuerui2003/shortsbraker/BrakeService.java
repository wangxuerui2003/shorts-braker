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
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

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
    private boolean active;
    private final Runnable verifyOpening = this::inspect;
    private static BrakeService live;

    static BrakeService live() { return live; }
    static void trace(String event) {
        if (BuildConfig.DEBUG) Log.i("ShortsBraker", event);
    }

    @Override protected void onServiceConnected() {
        wm = getSystemService(WindowManager.class);
        store = RuleStore.get(this);
        rulebook = store.rules();
        subscribe();
        setCacheEnabled(false);
        active = true;
        live = this;
        trace("connected");
        refresh();
    }

    private void subscribe() {
        var info = getServiceInfo();
        info.packageNames = rulebook.packages().toArray(String[]::new);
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
        var rule = rulebook.find(event.getPackageName());
        if (rule == null) return;
        int type = event.getEventType();
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            CharSequence name = event.getClassName();
            if (name != null && opening(rule, name) != null && !session.owns(rule, event.getWindowId())) {
                session.enter(rule, event.getWindowId(), name.toString());
                openingUntil = SystemClock.uptimeMillis() + 750;
                main.removeCallbacks(verifyOpening);
                main.postDelayed(verifyOpening, 760);
                trace("player opening");
            } else if (name != null && (listsActivity(rule, name.toString())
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
            if (!main.hasCallbacks(inspectLater)) main.postDelayed(inspectLater, shield == null ? 16 : 100);
        }
    }

    private static boolean listsActivity(AppRule rule, String activity) {
        for (Player player : rule.players()) if (player.activities().contains(activity)) return true;
        return false;
    }

    private static Player opening(AppRule rule, CharSequence activity) {
        for (Player player : rule.players())
            if (player.openingActivity() != null && player.openingActivity().contentEquals(activity)) return player;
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
    private void refresh() {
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
        return PlayerReader.read(root, session, bounds.width(), bounds.height(), rulebook);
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
        if (!active) return;
        var root = getRootInActiveWindow();
        PlayerWindow player = current(root);
        if (player != null) openingUntil = 0;
        // The story activity can be focused before the animated pager reaches full width.
        // Block motion during that transition but never replay into an unverified player.
        if (player == null && root != null && SystemClock.uptimeMillis() < openingUntil) {
            var rule = rulebook.find(root.getPackageName());
            var rect = wm.getCurrentWindowMetrics().getBounds();
            String activity = rule == null ? null : session.activity(rule, root.getWindowId());
            Player opening = rule == null || activity == null ? null : opening(rule, activity);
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

    private void hide() {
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
        active = false;
        if (live == this) live = null;
        onInterrupt();
        return super.onUnbind(intent);
    }
    @Override public void onDestroy() {
        active = false;
        if (live == this) live = null;
        onInterrupt();
        super.onDestroy();
    }
}
