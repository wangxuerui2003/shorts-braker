package io.github.wangxuerui2003.shortsbraker;

import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Node references are confined to one inspection. Never inspect text or descriptions. */
final class PlayerReader {
    static Box bounds(AccessibilityNodeInfo node) {
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        return new Box(rect.left, rect.top, rect.right, rect.bottom);
    }

    private static final class StructureState {
        Map<String, Page.Node> nodes;
    }

    private static Nodes nodes(AccessibilityNodeInfo root, AppRule rule, int width, int height) {
        StructureState structure = new StructureState();
        return new Nodes() {
            @Override public Box visible(String id) {
                if (Refs.reference(id)) {
                    Page.Node node = structure(root, structure, width, height).get(id);
                    return node == null ? Box.EMPTY : node.box();
                }
                AccessibilityNodeInfo node = firstVisible(root, rule.fullId(id));
                return node == null ? Box.EMPTY : bounds(node);
            }

            @Override public Box seekable(String id) {
                if (Refs.reference(id)) {
                    Page.Node node = structure(root, structure, width, height).get(id);
                    return node == null ? Box.EMPTY : node.box();
                }
                AccessibilityNodeInfo node = firstVisible(root, rule.fullId(id));
                if (node == null) return Box.EMPTY;
                Box seek = seekBarIn(node);
                return seek.present() ? seek : bounds(node);
            }

            @Override public Box pager(String ref) {
                if (Refs.kind(ref) != Refs.Kind.CLASS) return visible(ref);
                Page.Node node = structure(root, structure, width, height).get(ref);
                return node == null || !node.paged() ? Box.EMPTY : node.box();
            }
        };
    }

    private static Map<String, Page.Node> structure(AccessibilityNodeInfo root, StructureState state,
            int width, int height) {
        if (state.nodes == null) state.nodes = Structure.read(element(root), width, height);
        return state.nodes;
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
        nodes.putAll(Structure.read(element(root), width, height));
        return new Page(kind, width, height, nodes);
    }

    private static void collect(AccessibilityNodeInfo node, String pkg, Set<String> ids,
            int depth, int[] count) {
        if (node == null || depth > 80 || count[0] >= 2000) return;
        count[0]++;
        String resource = node.getViewIdResourceName();
        if (resource != null && resource.contains(":id/") && RuleJson.validId(resource)) {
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
            Rulebook rulebook, BrakeService service) {
        if (root == null) return null;
        AppRule rule = rulebook.find(root.getPackageName());
        if (rule == null) return null;
        boolean cache = service != null && rule.usesStructure();
        long started = SystemClock.uptimeMillis();
        if (cache) service.setCacheEnabled(true);
        try {
            return matchPlayers(rule, session.activity(rule, root.getWindowId()), root.getWindowId(),
                    width, height, nodes(root, rule, width, height), session);
        } finally {
            if (cache) service.setCacheEnabled(false);
            long took = SystemClock.uptimeMillis() - started;
            if (cache && took > 30) BrakeService.trace("structure read " + took + " ms");
        }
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
        // Skip buttons are plain ids by rule validation, so a lightweight id-only lookup is enough.
        Nodes nodes = new Nodes() {
            @Override public Box visible(String id) {
                AccessibilityNodeInfo node = firstVisible(root, rule.fullId(id));
                return node == null ? Box.EMPTY : bounds(node);
            }
            @Override public Box seekable(String id) { return visible(id); }
        };
        if (target.skipsVideo(x, y, nodes)) return true;
        for (String id : target.clickTargets()) {
            for (var node : root.findAccessibilityNodeInfosByViewId(rule.fullId(id))) {
                if (node.isVisibleToUser() && node.isClickable() && node.isEnabled()
                        && bounds(node).contains(x, y))
                    return node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            }
        }
        return false;
    }

    static boolean consumeSeek(PlayerWindow player, AccessibilityNodeInfo root,
            float x, float y, float endX, boolean rtl) {
        AppRule rule = player.rule();
        if (root == null || root.getWindowId() != player.id() || !rule.pkg().equals(root.getPackageName()))
            return true;
        int action = AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId();
        AccessibilityNodeInfo node = actionAt(root, x, y, action, new int[1]);
        if (node == null) return false;
        var range = node.getRangeInfo();
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        if (range == null || range.getMax() <= range.getMin() || rect.width() <= 0) return false;
        float distance = rtl ? rect.right - endX : endX - rect.left;
        float portion = Math.max(0, Math.min(1, distance / (float) rect.width()));
        float value = range.getMin() + portion * (range.getMax() - range.getMin());
        Bundle arguments = new Bundle();
        arguments.putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, value);
        boolean done = node.performAction(action, arguments);
        if (done) BrakeService.trace("direct seek");
        return done;
    }

    private static AccessibilityNodeInfo actionAt(AccessibilityNodeInfo node, float x, float y,
            int action, int[] count) {
        if (node == null || count[0] >= 1200 || !node.isVisibleToUser()) return null;
        count[0]++;
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        if (!rect.contains((int) x, (int) y)) return null;
        for (int i = node.getChildCount() - 1; i >= 0; i--) {
            AccessibilityNodeInfo found = actionAt(node.getChild(i), x, y, action, count);
            if (found != null) return found;
        }
        return node.isEnabled() && supports(node, action) ? node : null;
    }

    private static boolean supports(AccessibilityNodeInfo node, int action) {
        for (var available : node.getActionList()) if (available.getId() == action) return true;
        return false;
    }

    private static Structure.Element element(AccessibilityNodeInfo node) {
        return new Structure.Element() {
            @Override public String type() { return String.valueOf(node.getClassName()); }
            @Override public String name() { return node.getViewIdResourceName(); }
            @Override public Box box() { return bounds(node); }
            @Override public int ownWidth() { return parentBounds().width(); }
            @Override public int ownHeight() { return parentBounds().height(); }
            @Override public boolean visible() { return node.isVisibleToUser(); }
            @Override public boolean scroll() { return node.isScrollable(); }
            @Override public boolean click() { return node.isClickable(); }
            @Override public int rows() {
                var collection = node.getCollectionInfo();
                return collection == null ? -1 : collection.getRowCount();
            }
            @Override public int columns() {
                var collection = node.getCollectionInfo();
                return collection == null ? -1 : collection.getColumnCount();
            }
            @Override public int size() { return node.getChildCount(); }
            @Override public Structure.Element child(int i) {
                AccessibilityNodeInfo child = node.getChild(i);
                return child == null ? null : element(child);
            }

            @SuppressWarnings("deprecation")
            private Box parentBounds() {
                Rect rect = new Rect();
                node.getBoundsInParent(rect);
                return new Box(rect.left, rect.top, rect.right, rect.bottom);
            }
        };
    }
}
