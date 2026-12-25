package io.github.wangxuerui2003.shortsbraker;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;

/** Node references are confined to one inspection. Never inspect text or descriptions. */
final class PlayerReader {
    static Box bounds(AccessibilityNodeInfo node) {
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        return new Box(rect.left, rect.top, rect.right, rect.bottom);
    }

    private static Nodes nodes(AccessibilityNodeInfo root, AppRule rule) {
        return new Nodes() {
            @Override public Box visible(String id) {
                for (var node : root.findAccessibilityNodeInfosByViewId(rule.fullId(id))) {
                    if (!node.isVisibleToUser()) continue;
                    Box box = bounds(node);
                    if (box.present()) return box;
                }
                return Box.EMPTY;
            }

            @Override public Box seekable(String id) {
                for (var node : root.findAccessibilityNodeInfosByViewId(rule.fullId(id))) {
                    if (!node.isVisibleToUser()) continue;
                    // A progress ID can label a full-screen wrapper around an anonymous SeekBar.
                    for (int i = 0; i < Math.min(node.getChildCount(), 8); i++) {
                        var child = node.getChild(i);
                        if (child != null && child.isVisibleToUser()
                                && "android.widget.SeekBar".equals(child.getClassName())) return bounds(child);
                    }
                    Box box = bounds(node);
                    if (box.present()) return box;
                }
                return Box.EMPTY;
            }
        };
    }

    static PlayerWindow read(AccessibilityNodeInfo root, FeedSession session, int width, int height,
            Rulebook rulebook) {
        if (root == null) return null;
        AppRule rule = rulebook.find(root.getPackageName());
        if (rule == null) return null;
        return matchPlayers(rule, session.activity(rule, root.getWindowId()), root.getWindowId(),
                width, height, nodes(root, rule), session);
    }

    static PlayerWindow matchPlayers(AppRule rule, String activity, int windowId, int width, int height,
            Nodes nodes, FeedSession session) {
        for (Player player : rule.players()) {
            if (player.events() != null) {
                PlayerWindow window = session.match(rule, player, windowId, width, height);
                if (window != null) return window;
            } else {
                Box bar = player.match(activity, width, height, nodes);
                if (bar != null) return new PlayerWindow(rule, player, windowId, bar, Box.EMPTY);
            }
        }
        return null;
    }

    static boolean consumeTap(PlayerWindow player, AccessibilityNodeInfo root, float x, float y) {
        AppRule rule = player.rule();
        Player target = player.player();
        if (root == null || root.getWindowId() != player.id() || !rule.pkg().equals(root.getPackageName()))
            return true;
        if (target.skipsVideo(x, y, nodes(root, rule))) return true;
        for (String id : target.clickTargets()) {
            for (var node : root.findAccessibilityNodeInfosByViewId(rule.fullId(id))) {
                if (node.isVisibleToUser() && node.isClickable() && node.isEnabled()
                        && bounds(node).contains(x, y))
                    return node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            }
        }
        return false;
    }
}
