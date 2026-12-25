package io.github.wangxuerui2003.shortsbraker;

/** Structural evidence only, scoped to a single named activity and window. */
final class FeedSession {
    private AppRule rule;
    private int window = -1;
    private String activity;
    private Box pager = Box.EMPTY;
    private Box panel = Box.EMPTY;

    void reset() {
        rule = null;
        window = -1;
        activity = null;
        panel = pager = Box.EMPTY;
    }

    void enter(AppRule target, int id, String name) {
        if (rule == target && window == id && name.equals(activity)) return;
        reset();
        if (!target.accepts(name)) return;
        rule = target;
        window = id;
        activity = name;
    }

    boolean owns(AppRule target, int id) {
        return rule != null && rule == target && window == id;
    }

    String activity(AppRule target, int id) {
        return owns(target, id) ? activity : null;
    }

    void observePager(Box area, boolean hasChild) {
        if (rule == null) return;
        if (hasChild && area.present()) pager = area;
        else panel = pager = Box.EMPTY;
    }

    void observePanel(Box area, int children, int height) {
        if (rule == null || !pager.present()) return;
        if (children == 0 && (area.top() >= height * .92 || !area.present())) panel = Box.EMPTY;
        else if (children > 0 && area.width() >= pager.width() * .8 && area.height() > height * .25
                && area.top() > height * .12 && area.bottom() > height * .7) panel = area;
    }

    boolean panelOpen() { return panel.present(); }

    void panelGone() { panel = Box.EMPTY; }

    PlayerWindow match(AppRule target, Player player, int id, int width, int height) {
        if (!owns(target, id) || player.events() == null || !player.accepts(activity)
                || !pager.fills(width, height)) return null;
        // Only horizontal drags in this narrow playback strip can be replayed.
        if (player.events().seekPosition() == 0)
            return new PlayerWindow(target, player, id, Box.EMPTY, panel);
        int center = (int) Math.round(pager.top() + pager.height() * player.events().seekPosition());
        int half = height / 80;
        return new PlayerWindow(target, player, id, new Box(0, center - half, width, center + half), panel);
    }
}
