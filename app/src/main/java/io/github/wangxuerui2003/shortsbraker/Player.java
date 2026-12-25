package io.github.wangxuerui2003.shortsbraker;

import java.util.List;
import java.util.Set;

record Player(Set<String> activities, String pager, List<String> required, List<String> excluded,
              String progress, List<String> clickTargets, List<String> skipButtons,
              String openingActivity, EventFeed events) {
    Player {
        if (pager == null || pager.isBlank() || required == null || required.isEmpty())
            throw new IllegalArgumentException("A pager and corroborating controls are required");
        if (events != null && (activities == null || activities.isEmpty() || required.size() != 1
                || excluded != null && !excluded.isEmpty() || progress != null || openingActivity != null))
            throw new IllegalArgumentException("Event feeds require an activity and one child ID");
        activities = activities == null ? Set.of() : Set.copyOf(activities);
        required = List.copyOf(required);
        excluded = excluded == null ? List.of() : List.copyOf(excluded);
        clickTargets = clickTargets == null ? List.of() : List.copyOf(clickTargets);
        skipButtons = skipButtons == null ? List.of() : List.copyOf(skipButtons);
    }

    boolean accepts(String activity) {
        return activities.isEmpty() || (activity != null && activities.contains(activity));
    }

    boolean skipsVideo(float x, float y, Nodes nodes) {
        for (String id : skipButtons) if (nodes.visible(id).contains(x, y)) return true;
        return false;
    }

    static boolean isBar(Box bar, int width, int height) {
        return bar.width() >= width * .45 && bar.height() <= height * .09
                && bar.top() >= height * .5 && bar.present();
    }

    // null: unprotected. Box.EMPTY: protect without a seek exception.
    Box match(String activity, int width, int height, Nodes nodes) {
        if (!accepts(activity) || height <= width || !nodes.visible(pager).fills(width, height))
            return null;
        for (String id : required) if (!nodes.visible(id).present()) return null;
        for (String id : excluded) if (nodes.visible(id).present()) return null;
        if (progress == null) return Box.EMPTY;
        Box bar = nodes.seekable(progress);
        return isBar(bar, width, height) ? bar : Box.EMPTY;
    }
}
