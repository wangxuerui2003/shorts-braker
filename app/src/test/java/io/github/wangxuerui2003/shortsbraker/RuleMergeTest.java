package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public final class RuleMergeTest {
    private static Player player(String pager) {
        return new Player(Set.of(), pager, List.of("video_surface"), List.of(), null,
                List.of(), List.of(), null, null);
    }

    private static AppRule rule(String name, List<String> versions, List<Player> players) {
        return new AppRule("com.example.video", Map.of("en", name), Map.of("en", "Feed"), versions, players);
    }

    private static Evidence evidence(String version, int firstPage, int count) {
        List<Page> pages = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Map<String, Page.Node> nodes = new LinkedHashMap<>();
            nodes.put("page" + (firstPage + i), new Page.Node("page" + (firstPage + i), "android.view.View",
                    new Box(0, 0, 10, 10), Box.EMPTY, false, false));
            pages.add(new Page(Page.Kind.OTHER, 10, 10, nodes));
        }
        return new Evidence("com.example.video", version, Set.of("fresh"), pages);
    }

    @Test public void addPutsNewPlayerFirstAndMergesEvidence() {
        Player old = player("old_pager");
        Player fresh = player("fresh_pager");
        AppRule current = rule("Current", List.of("1.0"), List.of(old));
        Evidence stored = evidence("1.0", 0, 22);
        Evidence freshEvidence = evidence("2.0", 22, 4);
        RuleMerge.Merged merged = RuleMerge.merge(current, fresh, freshEvidence, stored,
                "Ignored", Lesson.Mode.ADD);
        assertEquals(List.of(fresh, old), merged.rule().players());
        assertEquals(List.of("1.0", "2.0"), merged.rule().testedVersions());
        assertEquals(24, merged.evidence().pages().size());
        assertEquals("page2", merged.evidence().pages().get(0).nodes().keySet().iterator().next());
        assertTrue(merged.evidence().scrolled().contains("fresh"));
    }

    @Test public void replaceUsesCurrentNamesAndOnlyNewPlayer() {
        Player fresh = player("fresh_pager");
        AppRule builtIn = rule("Built in", List.of("1.0"), List.of(player("old_pager")));
        RuleMerge.Merged merged = RuleMerge.merge(builtIn, fresh, evidence("2.0", 0, 1), null,
                "Ignored", Lesson.Mode.REPLACE);
        assertEquals("Built in", merged.rule().name().get("en"));
        assertEquals("Feed", merged.rule().scope().get("en"));
        assertEquals(List.of(fresh), merged.rule().players());
        assertEquals(List.of("2.0"), merged.rule().testedVersions());
    }

    @Test public void replaceWithoutRuleUsesAppLabel() {
        Player fresh = player("fresh_pager");
        RuleMerge.Merged merged = RuleMerge.merge(null, fresh, evidence("2.0", 0, 1), null,
                "Demo Feed", Lesson.Mode.REPLACE);
        assertEquals("Demo Feed", merged.rule().name().get("en"));
        assertTrue(merged.rule().scope().isEmpty());
    }
}
