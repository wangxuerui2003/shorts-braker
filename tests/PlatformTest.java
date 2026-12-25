package local.oneclip;

import java.util.HashMap;
import java.util.List;
import java.util.Set;
import local.oneclip.Platforms.Box;
import local.oneclip.Platforms.Profile;

public final class PlatformTest {
    private static final Box FULL = new Box(0, 0, 1220, 2560);
    private static final Box BAR = new Box(10, 2471, 1210, 2560);
    private static final Profile BILI = Platforms.BILI;
    private static final Profile WX = Platforms.CHANNELS;
    private static final String FINDER = "com.tencent.mm.plugin.finder.ui.FinderHomeAffinityUI";
    private static int checks;

    private static void check(boolean pass, String reason) {
        if (!pass) throw new AssertionError(reason);
        checks++;
    }

    public static void main(String[] args) {
        check(Platforms.find(null) == null, "missing package");
        check(Platforms.find("tv.danmaku.bili.beta") == null, "no prefix matches");
        check(Platforms.find("com.google.android.youtube") == Platforms.YOUTUBE, "stock YouTube");
        check(Platforms.find("com.google.android.youtube.music") == null, "exclude YouTube Music");
        check(Platforms.find("com.instagram.android") == Platforms.INSTAGRAM, "stock Instagram");
        check(Platforms.find("com.instagram.lite") == null, "exclude Instagram Lite");
        for (var p : Platforms.ALL) check(Platforms.find(p.pkg()) == p, "unique package");
        var ids = new HashMap<String, Box>();
        Platforms.Nodes tree = key -> ids.getOrDefault(key, Box.EMPTY);
        check(BILI.match(null, 1220, 2712, tree) == null, "ordinary player");
        ids.put("story_view_pager", FULL);
        check(BILI.match(null, 1220, 2712, tree) == null, "pager alone");
        ids.put("story_activity_root", FULL);
        check(Box.EMPTY.equals(BILI.match(null, 1220, 2712, tree)), "hidden bar");
        ids.put("story_ctrl_seekbar", BAR);
        check(BAR.equals(BILI.match(null, 1220, 2712, tree)), "real Bili structure");
        check(BILI.match(null, 2712, 1220, tree) == null, "landscape");
        ids.put("story_ctrl_seekbar", FULL);
        check(Box.EMPTY.equals(BILI.match(null, 1220, 2712, tree)), "unbounded seek bar");
        ids.put("story_bottom_pager", new Box(0, 1139, 1220, 2560));
        check(BILI.match(null, 1220, 2712, tree) == null, "comment sheet");
        ids.remove("story_bottom_pager");
        ids.put("story_view_pager", new Box(0, 680, 600, 1480));
        check(BILI.match(null, 1220, 2712, tree) == null, "floating player");

        var session = new FeedSession();
        session.enter(WX, 9, "com.tencent.mm.ui.LauncherUI");
        session.observePager(FULL, true);
        check(session.match(WX, 9, 1220, 2712) == null, "chat must not match");
        session.enter(WX, 9, FINDER);
        check(session.match(WX, 9, 1220, 2712) == null, "activity alone");
        session.observePager(FULL, false);
        check(session.match(WX, 9, 1220, 2712) == null, "missing video child");
        session.observePager(new Box(915, 0, 2135, 2664), true);
        check(session.match(WX, 9, 1220, 2712) == null, "sliding into view");
        session.observePager(new Box(0, 0, 1220, 2664), true);
        var video = session.match(WX, 9, 1220, 2712);
        check(video != null && video.bar().contains(560, 2412), "visible playback strip");
        check(!video.bar().contains(560, 2470), "exclude action buttons");
        check(session.match(WX, 8, 1220, 2712) == null, "window switch");
        check(session.match(BILI, 9, 1220, 2712) == null, "app switch");
        var panel = new Box(0, 859, 1220, 2491);
        session.observePanel(panel, 6, 2712);
        session.enter(WX, 9, FINDER);
        var sheet = session.match(WX, 9, 1220, 2712);
        check(panel.equals(sheet.panel()), "keep comment panel across duplicate activity events");
        check(!sheet.samePage(video), "pending tap invalid after panel switch");
        session.observePanel(new Box(0, 2660, 1220, 2712), 0, 2712);
        check(video.samePage(session.match(WX, 9, 1220, 2712)), "panel dismissed");
        session.observePanel(panel, 6, 2712);
        check(session.panelOpen(), "second panel open");
        session.panelGone();
        check(video.samePage(session.match(WX, 9, 1220, 2712)), "missing panel close event");
        session.enter(WX, 9, "com.tencent.mm.plugin.finder.feed.ui.FinderLongVideoDetailUI");
        check(session.match(WX, 9, 1220, 2712) == null, "long video");
        session.enter(WX, 11, FINDER);
        session.observePager(FULL, true);
        session.reset();
        check(session.match(WX, 11, 1220, 2712) == null, "leave app");

        // YouTube 21.15.291 retains a full-screen time bar wrapper on Home after leaving Shorts.
        var yt = Platforms.YOUTUBE;
        ids.clear();
        ids.put("reel_time_bar", FULL);
        check(yt.match(null, 1220, 2712, tree) == null, "YouTube home with stale time bar");
        Box reel = new Box(0, 104, 1220, 2520);
        ids.put("reel_watch_fragment_root", reel);
        ids.put("reel_recycler", reel);
        ids.put("reel_player_page_container", reel);
        check(yt.match(null, 1220, 2712, tree) == null, "absent player");
        ids.put("reel_watch_player", reel);
        check(Box.EMPTY.equals(yt.match(null, 1220, 2712, tree)), "full wrapper is not a seek target");
        Box seek = new Box(0, 2447, 1220, 2560);
        ids.put("reel_time_bar", seek);
        check(seek.equals(yt.match(null, 1220, 2712, tree)), "Shorts with child SeekBar");
        ids.put("app_engagement_panel", new Box(0, 799, 1220, 2560));
        check(yt.match(null, 1220, 2712, tree) == null, "Shorts comments retain underlying player");
        ids.remove("app_engagement_panel");
        ids.put("reel_generic_ghost_loader", new Box(48, 2169, 1172, 2448));
        check(yt.match(null, 1220, 2712, tree) == null, "loading placeholder");
        ids.remove("reel_generic_ghost_loader");
        ids.put("reel_next_reel_button", new Box(538, 1208, 682, 1352));
        check(yt.skipsVideo(600, 1300, tree), "next button");
        check(!yt.skipsVideo(600, 1140, tree), "play button");
        ids.remove("reel_next_reel_button");
        check(!yt.skipsVideo(600, 1300, tree), "hidden next button");
        ids.put("reel_recycler", new Box(0, 104, 1220, 903));
        check(yt.match(null, 1220, 2712, tree) == null, "embedded Shorts preview");

        // Instagram 425.0.0.47.61 keeps the Reels page off-screen and invisible on Home.
        var ig = Platforms.INSTAGRAM;
        ids.clear();
        ids.put("clips_viewer_view_pager", FULL);
        check(ig.match(null, 1220, 2712, tree) == null, "Instagram pager alone");
        ids.put("clips_media_component", FULL);
        ids.put("clips_video_container", FULL);
        check(ig.match(null, 1220, 2712, tree) == null, "Instagram video without overlay");
        ids.put("clips_item_overlay_component", FULL);
        check(Box.EMPTY.equals(ig.match(null, 1220, 2712, tree)), "Instagram without scrubber");
        ids.put("scrubber", BAR);
        check(BAR.equals(ig.match(null, 1220, 2712, tree)), "Instagram Reels");
        ids.put("bottom_sheet_container", new Box(0, 104, 1220, 2664));
        check(ig.match(null, 1220, 2712, tree) == null, "Instagram comment sheet");
        ids.remove("bottom_sheet_container");
        ids.put("clips_viewer_view_pager", new Box(1220, 104, 1220, 2520));
        check(ig.match(null, 1220, 2712, tree) == null, "Instagram home keeps off-screen Reels");
        ids.put("clips_viewer_view_pager", FULL);
        ids.put("scrubber", FULL);
        check(Box.EMPTY.equals(ig.match(null, 1220, 2712, tree)), "Instagram full-screen scrubber");
        ids.put("scrubber", new Box(0, 1320, 1220, 2520));
        check(Box.EMPTY.equals(ig.match(null, 1220, 2712, tree)), "Instagram tall scrubber");

        // A new app is a data declaration, with no edits to the Android service or gesture engine.
        var example = new Profile("example.video", "Example", "Feed", Set.of("example.Feed"),
                "pager", List.of("actions", "player"), List.of("sheet"), null, List.of(), null, null, List.of());
        check(example.match("example.Search", 1220, 2712, id -> FULL) == null, "wrong route");
        check(example.match("example.Feed", 1220, 2712,
                id -> "sheet".equals(id) ? Box.EMPTY : FULL) != null, "additional app, no seek");
        System.out.println("PlatformTest: " + checks + " checks passed");
    }
}
