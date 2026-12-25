package local.oneclip;

import java.util.List;
import java.util.Set;

/** All app-specific selectors live here. IDs are relative to the target package. */
final class Platforms {
    record Box(int left, int top, int right, int bottom) {
        static final Box EMPTY = new Box(0, 0, 0, 0);
        int width() { return right - left; }
        int height() { return bottom - top; }
        boolean present() { return width() > 0 && height() > 0; }
        boolean contains(float x, float y) {
            return x >= left && x < right && y >= top && y < bottom;
        }
        boolean fills(int w, int h) {
            return w > 0 && h > w && Math.abs(left) <= w * .05 && Math.abs(right - w) <= w * .05
                    && Math.abs(top) <= h * .12 && bottom >= h * .88 && bottom <= h * 1.05
                    && height() >= h * .82;
        }
    }

    interface Nodes { Box visible(String id); }

    record Profile(String pkg, String name, String scope, Set<String> activities,
                   String pager, List<String> required, List<String> excluded,
                   String progress, List<String> clickTargets, EventFeed events, String openingActivity,
                   List<String> skipButtons) {
        Profile {
            if (pkg.isBlank() || pager.isBlank() || required.isEmpty())
                throw new IllegalArgumentException("A package, a pager and corroborating controls are required");
            if (events != null && (activities.isEmpty() || required.size() != 1
                    || !excluded.isEmpty() || progress != null || openingActivity != null))
                throw new IllegalArgumentException("Event feeds require an activity and one child ID");
            activities = Set.copyOf(activities);
            required = List.copyOf(required);
            excluded = List.copyOf(excluded);
            clickTargets = List.copyOf(clickTargets);
            skipButtons = List.copyOf(skipButtons);
        }

        boolean accepts(String activity) {
            return activities.isEmpty() || (activity != null && activities.contains(activity));
        }

        boolean skipsVideo(float x, float y, Nodes nodes) {
            for (String id : skipButtons) if (nodes.visible(id).contains(x, y)) return true;
            return false;
        }

        // null: unprotected. Box.EMPTY: protect without a seek exception.
        Box match(String activity, int width, int height, Nodes nodes) {
            if (!accepts(activity) || height <= width || !nodes.visible(pager).fills(width, height))
                return null;
            for (String id : required) if (!nodes.visible(id).present()) return null;
            for (String id : excluded) if (nodes.visible(id).present()) return null;
            if (progress == null) return Box.EMPTY;
            Box bar = nodes.visible(progress);
            return bar.width() >= width * .45 && bar.height() <= height * .09
                    && bar.top() >= height * .5 && bar.present() ? bar : Box.EMPTY;
        }
    }

    static final Profile BILI = new Profile(
            "tv.danmaku.bili", "哔哩哔哩", "竖屏连播", Set.of(),
            "story_view_pager", List.of("story_activity_root"),
            List.of("story_bottom_pager", "story_comment_container"),
            "story_ctrl_seekbar", List.of("comment_layout", "container_top_back", "story_ctrl_play"), null,
            "com.bilibili.video.story.StoryVideoActivity", List.of());

    // Some players expose the pager only as an event source, never through the window root.
    record EventFeed(String panelClass, double seekPosition) {
        EventFeed {
            if (!(seekPosition >= 0 && seekPosition <= 1) || panelClass.isEmpty())
                throw new IllegalArgumentException("Invalid event feed");
        }
    }

    static final Profile CHANNELS = new Profile(
            "com.tencent.mm", "微信视频号", "从发现页进入的连播",
            Set.of("com.tencent.mm.plugin.finder.ui.FinderHomeAffinityUI"),
            "o8_", List.of("ums"), List.of(), null, List.of(),
            new EventFeed("androidx.recyclerview.widget.RecyclerView", .905), null, List.of());

    static final Profile YOUTUBE = new Profile(
            "com.google.android.youtube", "YouTube", "Shorts", Set.of(),
            "reel_recycler", List.of("reel_watch_fragment_root", "reel_player_page_container", "reel_watch_player"),
            List.of("app_engagement_panel", "reel_generic_ghost_loader"),
            "reel_time_bar", List.of("reel_play_pause_button"), null, null,
            List.of("reel_next_reel_button", "reel_prev_reel_button",
                    "reel_horizontal_next_reel_button", "reel_horizontal_prev_reel_button"));

    static final Profile INSTAGRAM = new Profile(
            "com.instagram.android", "Instagram", "Reels", Set.of(),
            "clips_viewer_view_pager",
            List.of("clips_media_component", "clips_video_container", "clips_item_overlay_component"),
            List.of("bottom_sheet_container"), "scrubber",
            List.of("comment_button", "like_button", "save_button", "direct_share_button",
                    "clips_ufi_more_button_component", "media_album_art_button"),
            null, null, List.of());

    static final List<Profile> ALL = List.of(BILI, CHANNELS, YOUTUBE, INSTAGRAM);

    static Profile find(CharSequence pkg) {
        if (pkg != null) for (Profile profile : ALL) if (profile.pkg().contentEquals(pkg)) return profile;
        return null;
    }

    private Platforms() {}
}
