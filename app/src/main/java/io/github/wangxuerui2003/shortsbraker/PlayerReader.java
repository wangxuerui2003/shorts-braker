package io.github.wangxuerui2003.shortsbraker;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;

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
                AccessibilityNodeInfo node = firstVisible(root, rule.fullId(id));
                return node == null ? Box.EMPTY : bounds(node);
            }

            @Override public Box seekable(String id) {
                AccessibilityNodeInfo node = firstVisible(root, rule.fullId(id));
                if (node == null) return Box.EMPTY;
                Box seek = seekBarIn(node);
                return seek.present() ? seek : bounds(node);
            }
        };
    }

    private static AccessibilityNodeInfo firstVisible(AccessibilityNodeInfo root, String fullId) {
        for (var node : root.findAccessibilityNodeInfosByViewId(fullId)) {
            if (!node.isVisibleToUser()) continue;
            Box box = bounds(node);
            if (box.present()) return node;
        }
        return null;
    }

    private static Box seekBarIn(AccessibilityNodeInfo node) {
        // A progress ID can label a full-screen wrapper around an anonymous SeekBar.
        for (int i = 0; i < Math.min(node.getChildCount(), 8); i++) {
            var child = node.getChild(i);
            if (child != null && child.isVisibleToUser()
                    && "android.widget.SeekBar".equals(child.getClassName())) return bounds(child);
        }
        return Box.EMPTY;
    }

    static Page record(AccessibilityNodeInfo root, Page.Kind kind, String pkg, int width, int height) {
        LinkedHashMap<String, Page.Node> nodes = new LinkedHashMap<>();
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        collect(root, pkg, ids, 0, new int[1]);
        for (String id : ids) {
            AccessibilityNodeInfo node = firstVisible(root, resource(id, pkg));
            if (node == null) continue;
            Box box = bounds(node);
            if (!box.present()) continue;
            Box seek = seekBarIn(node);
            String type = String.valueOf(node.getClassName());
            nodes.put(id, new Page.Node(id, type, box, seek, node.isScrollable(), node.isClickable()));
        }
        return new Page(kind, width, height, nodes);
    }

    private static void collect(AccessibilityNodeInfo node, String pkg, Set<String> ids,
            int depth, int[] count) {
        if (node == null || depth > 80 || count[0] >= 2000) return;
        count[0]++;
        String resource = node.getViewIdResourceName();
        if (resource != null && RuleJson.validId(resource)) {
            String prefix = pkg + ":id/";
            ids.add(resource.startsWith(prefix) ? resource.substring(prefix.length()) : resource);
        }
        for (int i = 0; i < node.getChildCount() && count[0] < 2000; i++)
            collect(node.getChild(i), pkg, ids, depth + 1, count);
    }

    private static String resource(String id, String pkg) {
        return id.contains(":id/") ? id : pkg + ":id/" + id;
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
