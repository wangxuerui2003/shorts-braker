package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public final class AppRuleTest {
    private static final Box FULL = new Box(0, 0, 1220, 2560);
    private static final Box BAR = new Box(10, 2471, 1210, 2560);

    private static Player player(String required, String progress) {
        return new Player(Set.of(), "pager", List.of(required), List.of(), progress,
                List.of(), List.of(), null, null);
    }

    private static Nodes nodes(Map<String, Box> ids) {
        return new Nodes() {
            @Override public Box visible(String id) { return ids.getOrDefault(id, Box.EMPTY); }
            @Override public Box seekable(String id) { return ids.getOrDefault(id, Box.EMPTY); }
        };
    }

    @Test public void secondPlayerMatchesWhenFirstDoesNot() {
        Player first = player("missing", null);
        Player second = player("present", "bar");
        AppRule rule = new AppRule("com.example.video", Map.of("en", "Example"), Map.of(),
                List.of(), List.of(first, second));
        var ids = new HashMap<String, Box>();
        ids.put("pager", FULL);
        ids.put("present", FULL);
        ids.put("bar", BAR);
        PlayerWindow match = PlayerReader.matchPlayers(rule, null, 7, 1220, 2712, nodes(ids), new FeedSession());
        assertNotNull(match);
        assertEquals(second, match.player());
        assertEquals(BAR, match.bar());
    }

    @Test public void qualifiedIdsResolveUntouched() {
        AppRule rule = new AppRule("com.example.video", Map.of("en", "Example"), Map.of(),
                List.of(), List.of(player("player", null)));
        assertEquals("com.other:id/x", rule.fullId("com.other:id/x"));
        assertEquals("com.example.video:id/x", rule.fullId("x"));
    }

    @Test public void localizedFallsBackToEnglishThenFirstValue() {
        Map<String, String> text = new java.util.LinkedHashMap<>();
        text.put("zh", "中文");
        text.put("en", "English");
        assertEquals("English", AppRule.localized(text, "fr"));
        assertEquals("中文", AppRule.localized(text, "zh"));
        assertEquals("中文", AppRule.localized(Map.of("zh", "中文"), "fr"));
    }
}
