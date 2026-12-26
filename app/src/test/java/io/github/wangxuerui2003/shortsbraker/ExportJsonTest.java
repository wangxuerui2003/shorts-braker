package io.github.wangxuerui2003.shortsbraker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONObject;
import org.junit.Test;

public final class ExportJsonTest {
    private static Evidence evidence() {
        Map<String, Page.Node> nodes = new LinkedHashMap<>();
        nodes.put("feed_pager", new Page.Node("feed_pager", "androidx.viewpager2.widget.ViewPager2",
                new Box(0, 0, 1080, 2400), Box.EMPTY, true, false));
        nodes.put("seek_bar", new Page.Node("seek_bar", "android.widget.SeekBar",
                new Box(20, 2250, 1060, 2310), Box.EMPTY, false, false));
        return new Evidence("com.example.video", "1.0", Set.of("feed_pager"),
                List.of(new Page(Page.Kind.VIDEO, 1080, 2400, nodes)));
    }

    private static AppRule rule() {
        Player player = new Player(Set.of(), "feed_pager", List.of("video_surface"), List.of(),
                "seek_bar", List.of(), List.of(), null, null);
        return new AppRule("com.example.video", Map.of("en", "Example"), Map.of(), List.of("1.0"), List.of(player));
    }

    @Test public void writeAndReadExport() throws Exception {
        JSONObject export = ExportJson.write(rule(), evidence());
        ExportJson.Export copyExport = ExportJson.read(export.toString());
        assertEquals(rule(), copyExport.rule());
        assertEquals(evidence(), copyExport.evidence());
        Evidence copy = ExportJson.readEvidence(export.getJSONObject("evidence"));
        assertEquals(evidence(), copy);
        String text = export.getJSONObject("evidence").getJSONArray("pages")
                .getJSONObject(0).getJSONArray("nodes").getJSONObject(0).toString();
        assertTrue(text.contains("\"scroll\":true"));
        assertTrue(!text.contains("click"));
    }

    @Test public void plainRuleStillReads() throws Exception {
        ExportJson.Export plain = ExportJson.read(RuleJson.write(rule()).toString());
        assertEquals(rule(), plain.rule());
        assertEquals(null, plain.evidence());
    }

    @Test public void failedLessonExportHasNoRule() throws Exception {
        try {
            ExportJson.read(ExportJson.write(null, evidence()).toString());
            fail("accepted an export without a rule");
        } catch (RuleException expected) {
            assertTrue(expected.getMessage().contains("did not succeed"));
        }
    }
    @Test public void mismatchedEvidencePackageIsRejected() throws Exception {
        JSONObject export = ExportJson.write(rule(), evidence());
        export.getJSONObject("evidence").put("package", "com.example.other");
        try {
            ExportJson.read(export.toString());
            fail("accepted evidence for another package");
        } catch (RuleException expected) {
            assertTrue(expected.getMessage().contains("differs"));
        }
    }

    @Test public void evidenceRejectsPathLikePackage() {
        try {
            new Evidence("../evil", "1.0", Set.of(), List.of());
            fail("accepted a path-like package");
        } catch (IllegalArgumentException expected) {
        }
    }

}
