package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONObject;
import org.junit.Test;

public final class RecordedPagesTest {
    static List<String> mismatches(AppRule rule, Evidence evidence) {
        List<String> result = new ArrayList<>();
        int number = 1;
        for (Page page : evidence.pages()) {
            boolean matches = false;
            for (Player player : rule.players())
                if (player.match(null, page.width(), page.height(), page) != null) matches = true;
            String kind = page.kind().name().toLowerCase(Locale.ROOT);
            if (page.kind() == Page.Kind.VIDEO && !matches)
                result.add("page " + number + " (" + kind + ") should match");
            if (page.kind() != Page.Kind.VIDEO && matches)
                result.add("page " + number + " (" + kind + ") should not match");
            number++;
        }
        return result;
    }

    @Test public void helperAcceptsSyntheticMatch() {
        Map<String, Page.Node> nodes = new LinkedHashMap<>();
        nodes.put("feed_pager", new Page.Node("feed_pager", "android.view.View",
                new Box(0, 0, 1080, 2400), Box.EMPTY, true, false));
        nodes.put("video_surface", new Page.Node("video_surface", "android.view.View",
                new Box(0, 100, 1080, 2200), Box.EMPTY, false, false));
        Page video = new Page(Page.Kind.VIDEO, 1080, 2400, nodes);
        Player player = new Player(Set.of(), "feed_pager", List.of("video_surface"), List.of(), null,
                List.of(), List.of(), null, null);
        AppRule rule = new AppRule("com.example.video", Map.of("en", "Example"), Map.of(), List.of(), List.of(player));
        assertTrue(mismatches(rule, new Evidence("com.example.video", "", Set.of(), List.of(video))).isEmpty());
        assertFalse(mismatches(rule, new Evidence("com.example.video", "", Set.of(),
                List.of(new Page(Page.Kind.OTHER, 1080, 2400, nodes)))).isEmpty());
    }

    @Test public void checkedInPagesMatchTheirBuiltInRule() throws Exception {
        Path dir = Path.of("src/test/resources/pages");
        if (!Files.isDirectory(dir)) return;
        try (var stream = Files.list(dir)) {
            for (Path file : stream.filter(path -> path.getFileName().toString().endsWith(".json")).toList()) {
                String pkg = file.getFileName().toString().substring(0, file.getFileName().toString().length() - 5);
                String text = new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.UTF_8);
                Evidence evidence = ExportJson.readEvidence(new JSONObject(text));
                List<String> problems = mismatches(RuleAssets.rule(pkg), evidence);
                assertTrue(pkg + ": " + problems, problems.isEmpty());
            }
        }
    }
}
