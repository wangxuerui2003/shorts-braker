package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public final class LessonTest {
    private static final int W = 1080, H = 2400;
    private static final Box FULL = new Box(0, 0, W, H);

    private static Page.Node node(String id, Box box, boolean scroll) {
        return new Page.Node(id, "android.view.View", box, Box.EMPTY, scroll, false);
    }

    private static Page page(Page.Kind kind, String extra) {
        Map<String, Page.Node> nodes = new LinkedHashMap<>();
        nodes.put("feed_pager", node("feed_pager", FULL, true));
        nodes.put("video_surface", node("video_surface", new Box(0, 100, W, 2200), false));
        if (extra != null) nodes.put(extra, node(extra, new Box(0, 700, W, 1700), false));
        return new Page(kind, W, H, nodes);
    }

    private static Page video() { return page(Page.Kind.VIDEO, "video_controls"); }
    private static Page comments() {
        Map<String, Page.Node> nodes = new LinkedHashMap<>(video().nodes());
        nodes.put("comment_panel", node("comment_panel", new Box(0, 900, W, 2300), false));
        return new Page(Page.Kind.COMMENTS, W, H, nodes);
    }

    private static Page other() {
        Map<String, Page.Node> nodes = new LinkedHashMap<>();
        nodes.put("home_list", node("home_list", FULL, true));
        nodes.put("home_content", node("home_content", new Box(0, 100, W, 2200), false));
        return new Page(Page.Kind.OTHER, W, H, nodes);
    }

    private static Lesson lesson() {
        return new Lesson("com.example.video", "1.0", "Example", Lesson.Mode.REPLACE);
    }

    @Test public void stepOrderAndFinish() {
        Lesson lesson = lesson();
        assertEquals(Lesson.Step.VIDEO, lesson.step());
        assertNull(lesson.accept(video()));
        assertEquals(Lesson.Step.NEXT_VIDEO, lesson.step());
        lesson.scrolled("feed_pager");
        assertNull(lesson.accept(video()));
        assertEquals(Lesson.Step.COMMENTS, lesson.step());
        assertNull(lesson.accept(comments()));
        assertEquals(Lesson.Step.OTHER, lesson.step());
        assertNull(lesson.accept(other()));
        assertEquals(1, lesson.otherPages());
        assertNull(lesson.finish().problem());
        assertTrue(lesson.evidence().scrolled().contains("feed_pager"));
    }

    @Test public void rejectionStaysOnStep() {
        Lesson lesson = lesson();
        Map<String, Page.Node> empty = new LinkedHashMap<>();
        assertEquals(Problem.NO_STRUCTURE, lesson.accept(new Page(Page.Kind.VIDEO, W, H, empty)));
        assertEquals(Lesson.Step.VIDEO, lesson.step());
        assertNull(lesson.accept(video()));
        Page strange = page(Page.Kind.VIDEO, null);
        Map<String, Page.Node> nodes = new LinkedHashMap<>();
        nodes.put("different_pager", node("different_pager", FULL, true));
        nodes.put("different_surface", node("different_surface", new Box(0, 100, W, 2200), false));
        strange = new Page(Page.Kind.VIDEO, W, H, nodes);
        assertEquals(Problem.VIDEOS_DIFFER, lesson.accept(strange));
        assertEquals(Lesson.Step.NEXT_VIDEO, lesson.step());
    }

    @Test public void skipComments() {
        Lesson lesson = lesson();
        lesson.accept(video());
        lesson.accept(video());
        lesson.skipComments();
        assertEquals(Lesson.Step.OTHER, lesson.step());
        lesson.accept(other());
        assertNull(lesson.finish().problem());
    }

    @Test public void upToThreeOtherPages() {
        Lesson lesson = lesson();
        lesson.accept(video());
        lesson.accept(video());
        lesson.skipComments();
        lesson.accept(other());
        assertEquals(Lesson.Step.OTHER, lesson.step());
        lesson.accept(other());
        assertEquals(Lesson.Step.OTHER, lesson.step());
        lesson.accept(other());
        assertEquals(Lesson.Step.DONE, lesson.step());
        try {
            lesson.accept(other());
            fail("accepted a fourth normal page");
        } catch (IllegalStateException expected) {
        }
    }

    @Test public void scrolledOnlyBetweenVideoCaptures() {
        Lesson lesson = lesson();
        lesson.scrolled("early");
        lesson.accept(video());
        lesson.scrolled("feed_pager");
        lesson.accept(video());
        lesson.scrolled("late");
        assertEquals(Set.of("feed_pager"), lesson.evidence().scrolled());
    }
}
