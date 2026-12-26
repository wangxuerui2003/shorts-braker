package io.github.wangxuerui2003.shortsbraker;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Structural page facts that do not depend on usable control ids. Pure Java for tests. */
final class Structure {
    interface Element {
        String type();
        String name();
        Box box();
        int ownWidth();
        int ownHeight();
        boolean visible();
        boolean scroll();
        boolean click();
        int rows();
        int columns();
        int size();
        Element child(int i);
    }

    private static final class Item {
        final Element element;
        final Item parent;
        final List<Item> children = new ArrayList<>();
        Item page;

        Item(Element element, Item parent) {
            this.element = element;
            this.parent = parent;
        }
    }

    private Structure() {}

    static Map<String, Page.Node> read(Element root, int width, int height) {
        LinkedHashMap<String, Page.Node> out = new LinkedHashMap<>();
        if (root == null || width <= 0 || height <= 0) return out;
        List<Item> walked = new ArrayList<>();
        int[] count = new int[1];
        walk(new Item(root, null), width, height, 0, count, walked);

        Item pager = null;
        for (Item item : walked) {
            Item page = pageChild(item, width, height);
            if (page != null) {
                pager = item;
                pager.page = page;
            }
        }

        for (Item item : walked) {
            String name = item.element.name();
            if (name != null && !name.contains(":id/") && Refs.valid("tag:" + name, Refs.Kind.TAG))
                put(out, "tag:" + name, item, false);
            if (bar(item.element, width, height)) {
                String simple = simpleName(item.element.type()).toLowerCase(Locale.ROOT);
                if (simple.contains("seekbar") || simple.contains("scrub") || simple.contains("timebar"))
                    put(out, "class:" + item.element.type(), item, false);
            }
        }

        if (pager != null) {
            put(out, "class:" + pager.element.type(), pager, true);
            for (Item item : walked) {
                if (!insideOrSame(pager.page, item)) continue;
                if (covers(item.element.box(), width, height))
                    put(out, "class:" + item.element.type(), item, false);
            }
            for (Item item : walked) {
                if (insideOrSame(pager, item) || insideOrSame(item, pager)) continue;
                if (covers(item.element.box(), width, height))
                    put(out, "over:" + item.element.type(), item, false);
            }
        }
        return out;
    }

    private static void walk(Item item, int width, int height, int depth, int[] count, List<Item> walked) {
        if (item.element == null || depth > 80 || count[0] >= 600) return;
        count[0]++;
        walked.add(item);
        if (depth == 80) return;
        int size = Math.min(item.element.size(), 600);
        for (int i = 0; i < size && count[0] < 600; i++) {
            Element child = item.element.child(i);
            if (child == null) continue;
            Item next = new Item(child, item);
            item.children.add(next);
            if (descend(child, width, height)) walk(next, width, height, depth + 1, count, walked);
        }
    }

    private static boolean descend(Element element, int width, int height) {
        if (!element.visible()) return false;
        Box box = element.box();
        if (area(box) >= width * height * .2) return true;
        return box.width() >= width * .45 && box.bottom() > height * .5;
    }

    private static Item pageChild(Item scroller, int width, int height) {
        Element host = scroller.element;
        if (!host.visible() || !host.scroll() || !host.box().fills(width, height)) return null;
        String type = host.type();
        if (type != null && type.endsWith("HorizontalScrollView")) return null;
        if (host.rows() == 1 && host.columns() > 1) return null;
        int hostHeight = host.ownHeight() > 0 ? host.ownHeight() : host.box().height();
        for (Item child : scroller.children) {
            Box box = child.element.box();
            int childHeight = child.element.ownHeight() > 0 ? child.element.ownHeight() : box.height();
            if (childHeight >= hostHeight * .85
                    && (box.right() <= host.box().left() || box.left() >= host.box().right())) return null;
        }
        for (Item child : scroller.children) {
            if (!child.element.visible()) continue;
            Box box = child.element.box();
            if (child.element.ownWidth() > 0 && child.element.ownHeight() > 0 && host.ownWidth() > 0
                    && host.ownHeight() > 0) {
                if (!near(child.element.ownWidth(), host.ownWidth(), .02)
                        || !near(child.element.ownHeight(), host.ownHeight(), .02)) continue;
                if (!coversWithin(box, host.box(), width * .02, height * .02)) continue;
                return child;
            }
            if (host.rows() != 1 && host.columns() == 1
                    && box.width() >= host.box().width() * .98 && box.height() >= host.box().height() * .85)
                return child;
        }
        return null;
    }

    private static boolean coversWithin(Box box, Box host, double xTolerance, double yTolerance) {
        return box.left() <= host.left() + xTolerance && box.right() >= host.right() - xTolerance
                && box.top() <= host.top() + yTolerance && box.bottom() >= host.bottom() - yTolerance;
    }

    private static boolean near(int value, int expected, double fraction) {
        return Math.abs(value - expected) <= Math.max(2, expected * fraction);
    }

    private static boolean bar(Element element, int width, int height) {
        return element.visible() && Player.isBar(element.box(), width, height);
    }

    private static boolean covers(Box box, int width, int height) {
        return area(box) >= width * height * .2;
    }

    private static int area(Box box) {
        return Math.max(0, box.width()) * Math.max(0, box.height());
    }

    private static boolean insideOrSame(Item ancestor, Item item) {
        for (Item at = item; at != null; at = at.parent) if (at == ancestor) return true;
        return false;
    }

    private static void put(Map<String, Page.Node> out, String key, Item item, boolean paged) {
        Element e = item.element;
        Page.Node next = new Page.Node(key, String.valueOf(e.type()), e.box(), Box.EMPTY,
                e.scroll(), e.click(), paged);
        Page.Node old = out.get(key);
        if (old == null) {
            out.put(key, next);
            return;
        }
        if (old.paged() && !paged) return;
        if (old.paged() == paged && area(old.box()) >= area(next.box())) return;
        out.put(key, next);
    }

    private static String simpleName(String type) {
        if (type == null) return "";
        int dot = type.lastIndexOf('.');
        return dot < 0 ? type : type.substring(dot + 1);
    }
}
