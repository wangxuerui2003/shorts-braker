package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public final class RuleLearnerTest {
    private static final int W = 1080, H = 2400;
    private static final Box FULL = new Box(0, 0, W, H);
    private static final String PKG = "com.example.video";

    private static Page.Node node(String id, int left, int top, int right, int bottom) {
        return new Page.Node(id, "android.view.View", new Box(left, top, right, bottom), Box.EMPTY, false, false);
    }

    private static Page.Node node(String id, Box box) {
        return new Page.Node(id, "android.view.View", box, Box.EMPTY, false, false);
    }

    private static Page.Node scroll(String id, Box box) {
        return new Page.Node(id, "androidx.viewpager2.widget.ViewPager2", box, Box.EMPTY, true, false);
    }

    private static Page.Node click(String id, int left, int top, int right, int bottom) {
        return new Page.Node(id, "android.widget.Button", new Box(left, top, right, bottom), Box.EMPTY, false, true);
    }

    private static Page.Node seek(int left, int top, int right, int bottom) {
        return new Page.Node("seek_bar", "android.widget.SeekBar", new Box(left, top, right, bottom),
                Box.EMPTY, false, false);
    }

    private static Page page(Page.Kind kind, Page.Node... nodes) {
        Map<String, Page.Node> map = new LinkedHashMap<>();
        for (Page.Node node : nodes) map.put(node.id(), node);
        return new Page(kind, W, H, map);
    }

    private static Page video(boolean paused) {
        return video(paused, true);
    }

    private static Page video(boolean paused, boolean withSeek) {
        Map<String, Page.Node> map = new LinkedHashMap<>();
        for (Page.Node node : new Page.Node[] {
                scroll("feed_host", FULL), scroll("feed_pager", FULL),
                node("video_surface", 0, 100, W, 2200), node("video_controls", 0, 700, W, 1700),
                click("like_button", 930, 1450, 1030, 1550), node("video_title", 30, 1900, 800, 1990)}) {
            map.put(node.id(), node);
        }
        if (withSeek) map.put("seek_bar", seek(20, 2250, 1060, 2310));
        if (paused) map.put("pause_icon", node("pause_icon", 500, 1100, 580, 1180));
        return new Page(Page.Kind.VIDEO, W, H, map);
    }

    private static Page other() {
        return page(Page.Kind.OTHER, scroll("home_list", FULL), node("home_feed", 0, 0, W, 2100),
                node("search_button", 900, 80, 1040, 180));
    }

    private static Page comments(boolean panelId, boolean dropLike) {
        Map<String, Page.Node> map = new LinkedHashMap<>(video(false).nodes());
        if (dropLike) map.remove("like_button");
        if (panelId) map.put("comment_panel", node("comment_panel", 0, 900, W, 2300));
        return new Page(Page.Kind.COMMENTS, W, H, map);
    }

    private static Page asKind(Page page, Page.Kind kind) {
        return new Page(kind, page.width(), page.height(), page.nodes());
    }

    private static RuleLearner.Result learn(List<Page> pages) {
        return RuleLearner.learn(new Evidence(PKG, "1.0", Set.of("feed_pager"), pages));
    }

    private static Player learned(List<Page> pages) {
        RuleLearner.Result result = learn(pages);
        assertNull(String.valueOf(result.problem()), result.problem());
        assertNotNull(result.player());
        assertRoundtrip(result.player());
        return result.player();
    }

    private static void assertRoundtrip(Player player) {
        try {
            AppRule rule = new AppRule(PKG, Map.of("en", "Example"), Map.of(), List.of(), List.of(player));
            AppRule copy = RuleJson.parse(RuleJson.write(rule).toString());
            assertEquals(player, copy.players().get(0));
        } catch (RuleException e) {
            throw new AssertionError(e);
        }
    }

    private static void problem(Problem expected, List<Page> pages) {
        assertEquals(expected, learn(pages).problem());
    }

    @Test public void youtubeLikeStructure() {
        Page first = video(false);
        Page second = video(true);
        Map<String, Page.Node> home = new LinkedHashMap<>(other().nodes());
        home.put("reel_time_bar", node("reel_time_bar", FULL));
        Player player = learned(List.of(first, second, comments(true, false),
                new Page(Page.Kind.OTHER, W, H, home)));
        assertEquals("feed_pager", player.pager());
        assertEquals("seek_bar", player.progress());
        assertTrue(player.excluded().contains("comment_panel"));
    }

    @Test public void instagramLikeHomeWithoutPager() {
        Player player = learned(List.of(video(false), video(true), other()));
        Box bar = new Box(20, 2250, 1060, 2310);
        assertEquals(bar, player.match(null, W, H, video(false)));
        assertNull(player.match(null, W, H, other()));
    }

    @Test public void bilibiliLikeStructure() {
        Map<String, Page.Node> first = new LinkedHashMap<>(video(false).nodes());
        first.put("story_activity_root", node("story_activity_root", FULL));
        first.put("story_ctrl_seekbar", seek(20, 2250, 1060, 2310));
        Player player = learned(List.of(new Page(Page.Kind.VIDEO, W, H, first), video(true), other()));
        assertNotNull(player.match(null, W, H, new Page(Page.Kind.VIDEO, W, H, first)));
    }

    @Test public void commentsSheetIdBecomesExcluded() {
        Player player = learned(List.of(video(false), video(true), comments(true, false), other()));
        assertEquals(List.of("comment_panel"), player.excluded());
    }

    @Test public void disappearingSharedControlBecomesRequired() {
        Page first = page(Page.Kind.VIDEO, scroll("feed_host", FULL), scroll("feed_pager", FULL),
                node("video_surface", 0, 100, W, 2200), node("large_overlay", 0, 300, W, 1800),
                node("middle_overlay", 0, 500, W, 1600), click("like_button", 930, 1450, 1030, 1550),
                seek(20, 2250, 1060, 2310));
        Page second = page(Page.Kind.VIDEO, scroll("feed_host", FULL), scroll("feed_pager", FULL),
                node("video_surface", 0, 100, W, 2200), node("large_overlay", 0, 300, W, 1800),
                node("middle_overlay", 0, 500, W, 1600), click("like_button", 930, 1450, 1030, 1550),
                seek(20, 2250, 1060, 2310));
        Page sheet = page(Page.Kind.COMMENTS, scroll("feed_host", FULL), scroll("feed_pager", FULL),
                node("video_surface", 0, 100, W, 2200), node("large_overlay", 0, 300, W, 1800),
                node("middle_overlay", 0, 500, W, 1600), seek(20, 2250, 1060, 2310));
        Player player = learned(List.of(first, second, sheet, other()));
        assertTrue(player.required().contains("like_button"));
    }

    @Test public void pausedOnlySeekBarAndPauseIcon() {
        Player player = learned(List.of(video(false, false), video(true, true), other()));
        assertEquals("seek_bar", player.progress());
        assertFalse(player.required().contains("pause_icon"));
    }

    @Test public void nextAndPreviousButtons() {
        Page first = page(Page.Kind.VIDEO, scroll("feed_host", FULL), scroll("feed_pager", FULL),
                node("video_surface", 0, 100, W, 2200), node("video_controls", 0, 700, W, 1700),
                click("next_video", 900, 1100, 1030, 1230), click("previous_video", 900, 1250, 1030, 1380),
                seek(20, 2250, 1060, 2310));
        Player player = learned(List.of(first, first, other()));
        assertEquals(List.of("next_video", "previous_video"), player.skipButtons());
    }

    @Test public void noStructure() {
        problem(Problem.NO_STRUCTURE, List.of(page(Page.Kind.VIDEO), other()));
    }

    @Test public void landscapeOrDifferentSecondVideo() {
        Map<String, Page.Node> rotatedNodes = new LinkedHashMap<>();
        Box wide = new Box(0, 0, 2400, 1080);
        rotatedNodes.put("feed_host", scroll("feed_host", wide));
        rotatedNodes.put("feed_pager", scroll("feed_pager", wide));
        rotatedNodes.put("video_surface", node("video_surface", new Box(0, 40, 2400, 1000)));
        Page rotated = new Page(Page.Kind.VIDEO, 2400, 1080, rotatedNodes);
        problem(Problem.VIDEOS_DIFFER, List.of(video(false), rotated, other()));
        Page different = page(Page.Kind.VIDEO, scroll("other_pager", FULL), node("strange", 0, 0, W, H));
        problem(Problem.VIDEOS_DIFFER, List.of(video(false), different, other()));
    }

    @Test public void identicalHomeIsRejected() {
        problem(Problem.OTHER_LOOKS_LIKE_VIDEO, List.of(video(false), video(true), asKind(video(false), Page.Kind.OTHER)));
    }

    @Test public void identicalCommentsAreRejected() {
        problem(Problem.COMMENTS_LOOK_LIKE_VIDEO, List.of(video(false), video(true), asKind(video(true), Page.Kind.COMMENTS), other()));
    }

    @Test public void commentsCanBeSkipped() {
        assertNotNull(learned(List.of(video(false), video(true), other())));
    }

    @Test public void foreignPackageIds() {
        Page first = page(Page.Kind.VIDEO, scroll("feed_pager", FULL),
                node("com.other.lib:id/player", 0, 100, W, 2200), node("video_controls", 0, 700, W, 1700),
                seek(20, 2250, 1060, 2310));
        Player player = learned(List.of(first, first, other()));
        assertTrue(player.required().contains("com.other.lib:id/player"));
    }

    @Test public void scrolledIdWinsOverOuterContainer() {
        Player player = learned(List.of(video(false), video(true), other()));
        assertEquals("feed_pager", player.pager());
    }

    @Test public void demoLikeStructureRequiresOnlyVideoSurface() {
        Page first = page(Page.Kind.VIDEO, scroll("feed_pager", FULL),
                node("video_surface", 0, 0, W, H), seek(30, 2300, 1050, 2340),
                click("comment_button", 930, 1500, 1030, 1600));
        Page second = page(Page.Kind.VIDEO, scroll("feed_pager", FULL),
                node("video_surface", 0, 0, W, H), seek(30, 2300, 1050, 2340),
                click("comment_button", 930, 1500, 1030, 1600),
                node("pause_icon", 500, 1100, 580, 1180));
        Player player = learned(List.of(first, second, other()));
        assertEquals(List.of("video_surface"), player.required());
    }

    @Test public void smallControlsCanStillDiscriminateVideoPages() {
        Page first = page(Page.Kind.VIDEO, scroll("feed_pager", FULL),
                node("title_badge", 30, 2050, 500, 2110), click("comment_button", 930, 1500, 1030, 1600),
                seek(30, 2300, 1050, 2340));
        Page second = page(Page.Kind.VIDEO, scroll("feed_pager", FULL),
                node("title_badge", 30, 2050, 500, 2110), click("comment_button", 930, 1500, 1030, 1600),
                seek(30, 2300, 1050, 2340));
        Player player = learned(List.of(first, second, other()));
        assertEquals(List.of("title_badge"), player.required());
    }

    @Test public void landscapeFirstVideoIsVideosDiffer() {
        Map<String, Page.Node> rotatedNodes = new LinkedHashMap<>();
        Box wide = new Box(0, 0, 2400, 1080);
        rotatedNodes.put("feed_host", scroll("feed_host", wide));
        rotatedNodes.put("feed_pager", scroll("feed_pager", wide));
        rotatedNodes.put("video_surface", node("video_surface", new Box(0, 40, 2400, 1000)));
        Page rotated = new Page(Page.Kind.VIDEO, 2400, 1080, rotatedNodes);
        assertEquals(Problem.VIDEOS_DIFFER, RuleLearner.structureProblem(rotated));
    }

    @Test public void obfuscatedPlatformIdIsGeneric() {
        Page first = page(Page.Kind.VIDEO, scroll("feed_pager", FULL), node("video_surface", 0, 100, W, 2200),
                node("0_resource_name_obfuscated", 0, 0, W, H), seek(20, 2250, 1060, 2310));
        Player player = learned(List.of(first, first, other()));
        assertEquals("feed_pager", player.pager());
    }
}
