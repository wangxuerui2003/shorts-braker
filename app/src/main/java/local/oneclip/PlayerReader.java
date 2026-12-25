package local.oneclip;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import local.oneclip.Platforms.Box;
import local.oneclip.Platforms.Profile;

/** Node references are confined to one inspection. Never inspect text or descriptions. */
final class PlayerReader {
    static Box bounds(AccessibilityNodeInfo node) {
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        return new Box(rect.left, rect.top, rect.right, rect.bottom);
    }

    private static Box visible(AccessibilityNodeInfo root, Profile profile, String id) {
        for (var node : root.findAccessibilityNodeInfosByViewId(profile.pkg() + ":id/" + id)) {
            if (!node.isVisibleToUser()) continue;
            // A progress ID can label a full-screen wrapper around an anonymous SeekBar.
            if (id.equals(profile.progress())) {
                for (int i = 0; i < Math.min(node.getChildCount(), 8); i++) {
                    var child = node.getChild(i);
                    if (child != null && child.isVisibleToUser()
                            && "android.widget.SeekBar".equals(child.getClassName())) return bounds(child);
                }
            }
            Box box = bounds(node);
            if (box.present()) return box;
        }
        return Box.EMPTY;
    }

    static PlayerWindow read(AccessibilityNodeInfo root, FeedSession session, int width, int height) {
        if (root == null) return null;
        Profile profile = Platforms.find(root.getPackageName());
        if (profile == null) return null;
        if (profile.events() != null) return session.match(profile, root.getWindowId(), width, height);
        Box bar = profile.match(session.activity(profile, root.getWindowId()), width, height,
                id -> visible(root, profile, id));
        return bar == null ? null : new PlayerWindow(profile, root.getWindowId(), bar, Box.EMPTY);
    }

    static boolean consumeTap(PlayerWindow player, AccessibilityNodeInfo root, float x, float y) {
        Profile profile = player.profile();
        if (root == null || root.getWindowId() != player.id() || !profile.pkg().equals(root.getPackageName()))
            return true;
        if (profile.skipsVideo(x, y, id -> visible(root, profile, id))) return true;
        for (String target : profile.clickTargets()) {
            for (var node : root.findAccessibilityNodeInfosByViewId(profile.pkg() + ":id/" + target)) {
                if (node.isVisibleToUser() && node.isClickable() && node.isEnabled()
                        && bounds(node).contains(x, y))
                    return node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
            }
        }
        return false;
    }

}
