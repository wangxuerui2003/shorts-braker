package local.oneclip;

import local.oneclip.Platforms.Box;
import local.oneclip.Platforms.Profile;

/** Structural evidence only, scoped to a single named activity and window. */
final class FeedSession {
    private Profile profile;
    private int window = -1;
    private String activity;
    private Box pager = Box.EMPTY;
    private Box panel = Box.EMPTY;

    void reset() {
        profile = null;
        window = -1;
        activity = null;
        panel = pager = Box.EMPTY;
    }

    void enter(Profile target, int id, String name) {
        if (profile == target && window == id && name.equals(activity)) return;
        reset();
        if (!target.accepts(name)) return;
        profile = target;
        window = id;
        activity = name;
    }

    boolean owns(Profile target, int id) {
        return profile != null && profile == target && window == id;
    }

    String activity(Profile target, int id) {
        return owns(target, id) ? activity : null;
    }

    void observePager(Box area, boolean hasChild) {
        if (profile == null) return;
        if (hasChild && area.present()) pager = area;
        else panel = pager = Box.EMPTY;
    }

    void observePanel(Box area, int children, int height) {
        if (profile == null || !pager.present()) return;
        if (children == 0 && (area.top() >= height * .92 || !area.present())) panel = Box.EMPTY;
        else if (children > 0 && area.width() >= pager.width() * .8 && area.height() > height * .25
                && area.top() > height * .12 && area.bottom() > height * .7) panel = area;
    }

    boolean panelOpen() { return panel.present(); }

    void panelGone() { panel = Box.EMPTY; }

    PlayerWindow match(Profile target, int id, int width, int height) {
        if (!owns(target, id) || target.events() == null || !pager.fills(width, height)) return null;
        // Only horizontal drags in this narrow playback strip can be replayed.
        if (profile.events().seekPosition() == 0)
            return new PlayerWindow(profile, id, Box.EMPTY, panel);
        int center = (int) Math.round(pager.top() + pager.height() * profile.events().seekPosition());
        int half = height / 80;
        return new PlayerWindow(profile, id, new Box(0, center - half, width, center + half), panel);
    }
}
