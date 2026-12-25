package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public final class PlatformTest {
    private static final Box FULL = new Box(0, 0, 1220, 2560);
    private static final Box BAR = new Box(10, 2471, 1210, 2560);
    private static final String FINDER = "com.tencent.mm.plugin.finder.ui.FinderHomeAffinityUI";

    private static Nodes tree(Map<String, Box> ids) {
        return new Nodes() {
            @Override public Box visible(String id) { return ids.getOrDefault(id, Box.EMPTY); }
            @Override public Box seekable(String id) { return ids.getOrDefault(id, Box.EMPTY); }
        };
    }

    @Test public void packageMatching() throws Exception {
        List<AppRule> all = RuleAssets.all();
        Rulebook rules = new Rulebook(all, List.of());
        assertNull("missing package", rules.find(null));
        assertNull("no prefix matches", rules.find("tv.danmaku.bili.beta"));
        assertNotNull("stock YouTube", rules.find("com.google.android.youtube"));
        assertNull("exclude YouTube Music", rules.find("com.google.android.youtube.music"));
        assertNotNull("stock Instagram", rules.find("com.instagram.android"));
        assertNull("exclude Instagram Lite", rules.find("com.instagram.lite"));
        for (var rule : all) assertEquals("unique package", rule, rules.find(rule.pkg()));
    }

    @Test public void bilibiliStructure() throws Exception {
        Player bili = RuleAssets.rule("tv.danmaku.bili").players().get(0);
        var ids = new HashMap<String, Box>();
        Nodes tree = tree(ids);
        assertNull("ordinary player", bili.match(null, 1220, 2712, tree));
        ids.put("story_view_pager", FULL);
        assertNull("pager alone", bili.match(null, 1220, 2712, tree));
        ids.put("story_activity_root", FULL);
        assertEquals("hidden bar", Box.EMPTY, bili.match(null, 1220, 2712, tree));
        ids.put("story_ctrl_seekbar", BAR);
        assertEquals("real Bili structure", BAR, bili.match(null, 1220, 2712, tree));
        assertNull("landscape", bili.match(null, 2712, 1220, tree));
        ids.put("story_ctrl_seekbar", FULL);
        assertEquals("unbounded seek bar", Box.EMPTY, bili.match(null, 1220, 2712, tree));
        ids.put("story_bottom_pager", new Box(0, 1139, 1220, 2560));
        assertNull("comment sheet", bili.match(null, 1220, 2712, tree));
        ids.remove("story_bottom_pager");
        ids.put("story_view_pager", new Box(0, 680, 600, 1480));
        assertNull("floating player", bili.match(null, 1220, 2712, tree));
    }

    @Test public void eventFeedSession() throws Exception {
        AppRule app = RuleAssets.rule("com.tencent.mm");
        Player wx = app.players().get(0);
        AppRule biliApp = RuleAssets.rule("tv.danmaku.bili");
        Player bili = biliApp.players().get(0);
        var session = new FeedSession();
        session.enter(app, 9, "com.tencent.mm.ui.LauncherUI");
        session.observePager(FULL, true);
        assertNull("chat must not match", session.match(app, wx, 9, 1220, 2712));
        session.enter(app, 9, FINDER);
        assertNull("activity alone", session.match(app, wx, 9, 1220, 2712));
        session.observePager(FULL, false);
        assertNull("missing video child", session.match(app, wx, 9, 1220, 2712));
        session.observePager(new Box(915, 0, 2135, 2664), true);
        assertNull("sliding into view", session.match(app, wx, 9, 1220, 2712));
        session.observePager(new Box(0, 0, 1220, 2664), true);
        var video = session.match(app, wx, 9, 1220, 2712);
        assertNotNull(video);
        assertTrue("visible playback strip", video.bar().contains(560, 2412));
        assertFalse("exclude action buttons", video.bar().contains(560, 2470));
        assertNull("window switch", session.match(app, wx, 8, 1220, 2712));
        assertNull("app switch", session.match(biliApp, bili, 9, 1220, 2712));
        var panel = new Box(0, 859, 1220, 2491);
        session.observePanel(panel, 6, 2712);
        session.enter(app, 9, FINDER);
        var sheet = session.match(app, wx, 9, 1220, 2712);
        assertEquals("keep comment panel across duplicate activity events", panel, sheet.panel());
        assertFalse("pending tap invalid after panel switch", sheet.samePage(video));
        session.observePanel(new Box(0, 2660, 1220, 2712), 0, 2712);
        assertTrue("panel dismissed", video.samePage(session.match(app, wx, 9, 1220, 2712)));
        session.observePanel(panel, 6, 2712);
        assertTrue("second panel open", session.panelOpen());
        session.panelGone();
        assertTrue("missing panel close event", video.samePage(session.match(app, wx, 9, 1220, 2712)));
        session.enter(app, 9, "com.tencent.mm.plugin.finder.feed.ui.FinderLongVideoDetailUI");
        assertNull("long video", session.match(app, wx, 9, 1220, 2712));
        session.enter(app, 11, FINDER);
        session.observePager(FULL, true);
        session.reset();
        assertNull("leave app", session.match(app, wx, 11, 1220, 2712));
    }

    @Test public void youtubeStructure() throws Exception {
        Player yt = RuleAssets.rule("com.google.android.youtube").players().get(0);
        var ids = new HashMap<String, Box>();
        Nodes tree = tree(ids);
        // YouTube 21.15.291 retains a full-screen time bar wrapper on Home after leaving Shorts.
        ids.put("reel_time_bar", FULL);
        assertNull("YouTube home with stale time bar", yt.match(null, 1220, 2712, tree));
        Box reel = new Box(0, 104, 1220, 2520);
        ids.put("reel_watch_fragment_root", reel);
        ids.put("reel_recycler", reel);
        ids.put("reel_player_page_container", reel);
        assertNull("absent player", yt.match(null, 1220, 2712, tree));
        ids.put("reel_watch_player", reel);
        assertEquals("full wrapper is not a seek target", Box.EMPTY, yt.match(null, 1220, 2712, tree));
        Box seek = new Box(0, 2447, 1220, 2560);
        ids.put("reel_time_bar", seek);
        assertEquals("Shorts with child SeekBar", seek, yt.match(null, 1220, 2712, tree));
        ids.put("app_engagement_panel", new Box(0, 799, 1220, 2560));
        assertNull("Shorts comments retain underlying player", yt.match(null, 1220, 2712, tree));
        ids.remove("app_engagement_panel");
        ids.put("reel_generic_ghost_loader", new Box(48, 2169, 1172, 2448));
        assertNull("loading placeholder", yt.match(null, 1220, 2712, tree));
        ids.remove("reel_generic_ghost_loader");
        ids.put("reel_next_reel_button", new Box(538, 1208, 682, 1352));
        assertTrue("next button", yt.skipsVideo(600, 1300, tree));
        assertFalse("play button", yt.skipsVideo(600, 1140, tree));
        ids.remove("reel_next_reel_button");
        assertFalse("hidden next button", yt.skipsVideo(600, 1300, tree));
        ids.put("reel_recycler", new Box(0, 104, 1220, 903));
        assertNull("embedded Shorts preview", yt.match(null, 1220, 2712, tree));
    }

    @Test public void instagramStructure() throws Exception {
        Player ig = RuleAssets.rule("com.instagram.android").players().get(0);
        var ids = new HashMap<String, Box>();
        Nodes tree = tree(ids);
        // Instagram 425.0.0.47.61 keeps the Reels page off-screen and invisible on Home.
        ids.put("clips_viewer_view_pager", FULL);
        assertNull("Instagram pager alone", ig.match(null, 1220, 2712, tree));
        ids.put("clips_media_component", FULL);
        ids.put("clips_video_container", FULL);
        assertNull("Instagram video without overlay", ig.match(null, 1220, 2712, tree));
        ids.put("clips_item_overlay_component", FULL);
        assertEquals("Instagram without scrubber", Box.EMPTY, ig.match(null, 1220, 2712, tree));
        ids.put("scrubber", BAR);
        assertEquals("Instagram Reels", BAR, ig.match(null, 1220, 2712, tree));
        ids.put("bottom_sheet_container", new Box(0, 104, 1220, 2664));
        assertNull("Instagram comment sheet", ig.match(null, 1220, 2712, tree));
        ids.remove("bottom_sheet_container");
        ids.put("clips_viewer_view_pager", new Box(1220, 104, 1220, 2520));
        assertNull("Instagram home keeps off-screen Reels", ig.match(null, 1220, 2712, tree));
        ids.put("clips_viewer_view_pager", FULL);
        ids.put("scrubber", FULL);
        assertEquals("Instagram full-screen scrubber", Box.EMPTY, ig.match(null, 1220, 2712, tree));
        ids.put("scrubber", new Box(0, 1320, 1220, 2520));
        assertEquals("Instagram tall scrubber", Box.EMPTY, ig.match(null, 1220, 2712, tree));
    }

    @Test public void additionalApp() {
        // A new app is a data declaration, with no edits to the Android service or gesture engine.
        Player example = new Player(Set.of("example.Feed"), "pager", List.of("actions", "player"),
                List.of("sheet"), null, List.of(), List.of(), null, null);
        new AppRule("example.video", Map.of("en", "Example"), Map.of("en", "Feed"), List.of(), List.of(example));
        assertNull("wrong route", example.match("example.Search", 1220, 2712, tree(Map.of())));
        Nodes fullExceptSheet = new Nodes() {
            @Override public Box visible(String id) { return "sheet".equals(id) ? Box.EMPTY : FULL; }
            @Override public Box seekable(String id) { return visible(id); }
        };
        assertNotNull("additional app, no seek", example.match("example.Feed", 1220, 2712, fullExceptSheet));
    }
}
