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

public final class StructureTest {
    private static final int W = 1220, H = 2712;
    private static final Box FULL = new Box(0, 0, W, H);

    private static TreePages.Node node(String type, Box box, int ownWidth, int ownHeight,
            boolean visible, boolean scroll, TreePages.Node... children) {
        TreePages.Node node = new TreePages.Node(type, null, box, ownWidth, ownHeight, visible, scroll,
                false, -1, -1);
        for (TreePages.Node child : children) node.children.add(child);
        return node;
    }

    @Test public void tallListItemIsNotAPage() {
        TreePages.Node item = node("android.view.ViewGroup", FULL, W, 5200, true, false);
        TreePages.Node list = node("androidx.recyclerview.widget.RecyclerView", FULL, W, H, true, true, item);
        TreePages.Node root = node("android.widget.FrameLayout", FULL, W, H, true, false, list);
        Page.Node pager = Structure.read(root, W, H).get("class:androidx.recyclerview.widget.RecyclerView");
        assertTrue(pager == null || !pager.paged());
    }

    @Test public void horizontalPagerWithHiddenNeighbourIsNotAPage() {
        TreePages.Node page = node("android.view.ViewGroup", FULL, W, H, true, false);
        TreePages.Node neighbour = node("android.view.ViewGroup", new Box(W, 0, W * 2, H), W, H, false, false);
        TreePages.Node pager = node("androidx.viewpager.widget.ViewPager", FULL, W, H, true, true,
                page, neighbour);
        TreePages.Node root = node("android.widget.FrameLayout", FULL, W, H, true, false, pager);
        Page.Node found = Structure.read(root, W, H).get("class:androidx.viewpager.widget.ViewPager");
        assertTrue(found == null || !found.paged());
    }

    @Test public void pagerWithoutHiddenNeighbourIsAPage() {
        TreePages.Node page = node("android.view.ViewGroup", FULL, W, H, true, false);
        TreePages.Node pager = node("androidx.viewpager.widget.ViewPager", FULL, W, H, true, true, page);
        TreePages.Node root = node("android.widget.FrameLayout", FULL, W, H, true, false, pager);
        Page.Node found = Structure.read(root, W, H).get("class:androidx.viewpager.widget.ViewPager");
        assertNotNull(found);
        assertTrue(found.paged());
    }

    @Test public void commentSheetProducesOverReference() {
        TreePages.Node page = node("android.view.ViewGroup", FULL, W, H, true, false);
        TreePages.Node pager = node("androidx.recyclerview.widget.RecyclerView", FULL, W, H, true, true, page);
        TreePages.Node sheet = node("android.widget.LinearLayout", new Box(0, 900, W, H), W, H - 900,
                true, false);
        TreePages.Node root = node("android.widget.FrameLayout", FULL, W, H, true, false, pager, sheet);
        Map<String, Page.Node> nodes = Structure.read(root, W, H);
        assertNotNull(nodes.get("over:android.widget.LinearLayout"));
    }

    @Test public void unscrolledPagedClassReportsNoSwipe() {
        Map<String, Page.Node> nodes = new LinkedHashMap<>();
        nodes.put("class:androidx.recyclerview.widget.RecyclerView", new Page.Node(
                "class:androidx.recyclerview.widget.RecyclerView", "androidx.recyclerview.widget.RecyclerView",
                FULL, Box.EMPTY, true, false, true));
        nodes.put("class:android.view.ViewGroup", new Page.Node("class:android.view.ViewGroup",
                "android.view.ViewGroup", FULL, Box.EMPTY, false, false));
        Page first = new Page(Page.Kind.VIDEO, W, H, nodes);
        Page second = new Page(Page.Kind.VIDEO, W, H, nodes);
        Page home = new Page(Page.Kind.OTHER, W, H, Map.of());
        RuleLearner.Result result = RuleLearner.learn(new Evidence("com.example.video", "1",
                Set.of(), List.of(first, second, home)));
        assertEquals(Problem.NO_SWIPE, result.problem());
    }

    @Test public void pagedEvidenceRoundTrips() throws Exception {
        Page.Node paged = new Page.Node("class:pager.Type", "pager.Type", FULL, Box.EMPTY,
                true, false, true);
        Evidence evidence = new Evidence("com.example.video", "1", Set.of(),
                List.of(new Page(Page.Kind.VIDEO, W, H, Map.of(paged.id(), paged))));
        Evidence copy = ExportJson.readEvidence(ExportJson.writeEvidence(evidence));
        assertTrue(copy.pages().get(0).nodes().get(paged.id()).paged());
        assertTrue(ExportJson.write(null, evidence).toString().contains("paged"));
    }
}
