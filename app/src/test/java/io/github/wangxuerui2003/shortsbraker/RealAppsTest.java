package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public final class RealAppsTest {
    private static Player learn(String pkg, String scrolled, String firstFile, String secondFile,
            String commentsFile, String otherFile) {
        Lesson lesson = new Lesson(pkg, "test", pkg, Lesson.Mode.REPLACE);
        Problem problem = lesson.accept(TreePages.page(pkg, firstFile, Page.Kind.VIDEO));
        assertNull(String.valueOf(problem), problem);
        lesson.scrolled(scrolled);
        problem = lesson.accept(TreePages.page(pkg, secondFile, Page.Kind.VIDEO));
        assertNull(String.valueOf(problem), problem);
        problem = lesson.accept(TreePages.page(pkg, commentsFile, Page.Kind.COMMENTS));
        assertNull(String.valueOf(problem), problem);
        problem = lesson.accept(TreePages.page(pkg, otherFile, Page.Kind.OTHER));
        assertNull(String.valueOf(problem), problem);
        RuleLearner.Result result = lesson.finish();
        assertNull(String.valueOf(result.problem()), result.problem());
        assertNotNull(result.player());
        return result.player();
    }

    private static void matches(String pkg, Player player, String file, boolean expected) {
        Page page = TreePages.page(pkg, file, Page.Kind.VIDEO);
        assertEquals(file, expected, player.match(null, page.width(), page.height(), page) != null);
    }

    @Test public void xiaohongshu() {
        String pkg = "com.xingin.xhs";
        String pager = "class:androidx.recyclerview.widget.RecyclerView";
        Player player = learn(pkg, pager, "video-1", "video-2", "comments", "home");
        assertEquals(pager, player.pager());
        assertEquals(List.of("class:android.view.ViewGroup"), player.required());
        assertEquals(List.of(), player.excluded());
        assertEquals("class:com.xingin.redview.seekbar.VideoSeekBar", player.progress());
        matches(pkg, player, "video-1", true);
        matches(pkg, player, "video-2", true);
        matches(pkg, player, "note", false);
        matches(pkg, player, "photo", false);
        matches(pkg, player, "home", false);
        matches(pkg, player, "comments", false);
    }

    @Test public void facebook() {
        String pkg = "com.facebook.katana";
        String pager = "class:androidx.recyclerview.widget.RecyclerView";
        Player player = learn(pkg, pager, "video-1", "video-2", "share", "home");
        assertEquals(pager, player.pager());
        assertEquals(3, player.required().size());
        assertTrue(player.required().contains("class:android.view.ViewGroup"));
        assertTrue(player.required().contains("class:android.widget.Button"));
        assertTrue(player.required().contains("class:android.widget.FrameLayout"));
        assertEquals("class:android.widget.SeekBar", player.progress());
        matches(pkg, player, "video-3", true);
        matches(pkg, player, "home", false);
    }

    @Test public void twitter() {
        String pkg = "com.twitter.android";
        String pager = "class:android.view.View";
        Player player = learn(pkg, pager, "video-1", "video-2", "comments", "home");
        assertEquals(pager, player.pager());
        assertEquals(List.of("tag:VideoTab"), player.required());
        assertNull(player.progress());
        matches(pkg, player, "video-3", true);
        matches(pkg, player, "home", false);
    }
}
