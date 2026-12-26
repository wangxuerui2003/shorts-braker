package io.github.wangxuerui2003.shortsbraker;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class TreePages {
    static final int WIDTH = 1220, HEIGHT = 2712;

    private TreePages() {}

    static final class Node implements Structure.Element {
        final String type, name;
        final Box box;
        final int ownWidth, ownHeight;
        final boolean visible, scroll, click;
        final int rows, columns;
        final List<Node> children = new ArrayList<>();

        Node(String type, String name, Box box, int ownWidth, int ownHeight, boolean visible,
                boolean scroll, boolean click, int rows, int columns) {
            this.type = type;
            this.name = name;
            this.box = box;
            this.ownWidth = ownWidth;
            this.ownHeight = ownHeight;
            this.visible = visible;
            this.scroll = scroll;
            this.click = click;
            this.rows = rows;
            this.columns = columns;
        }

        @Override public String type() { return type; }
        @Override public String name() { return name; }
        @Override public Box box() { return box; }
        @Override public int ownWidth() { return ownWidth; }
        @Override public int ownHeight() { return ownHeight; }
        @Override public boolean visible() { return visible; }
        @Override public boolean scroll() { return scroll; }
        @Override public boolean click() { return click; }
        @Override public int rows() { return rows; }
        @Override public int columns() { return columns; }
        @Override public int size() { return children.size(); }
        @Override public Structure.Element child(int i) { return children.get(i); }
    }

    static Node root(String pkg, String file) {
        String text;
        try (InputStream input = TreePages.class.getResourceAsStream("/trees/" + pkg + "/" + file + ".txt")) {
            if (input == null) throw new IllegalArgumentException("missing tree " + pkg + "/" + file);
            text = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        List<Node> stack = new ArrayList<>();
        Node root = null;
        for (String line : text.split("\\R")) {
            if (line.isBlank()) continue;
            int depth = 0;
            while (depth < line.length() && line.charAt(depth) == ' ') depth++;
            String[] parts = line.substring(depth).split(" ");
            if (parts.length < 4) throw new IllegalArgumentException("bad tree line: " + line);
            String type = parts[0];
            String name = "-".equals(parts[1]) ? null : parts[1];
            String[] boxParts = parts[2].split(",");
            Box box = new Box(Integer.parseInt(boxParts[0]), Integer.parseInt(boxParts[1]),
                    Integer.parseInt(boxParts[2]), Integer.parseInt(boxParts[3]));
            String[] own = parts[3].split("x");
            boolean hidden = false, scroll = false, click = false;
            int rows = -1, columns = -1;
            for (int i = 4; i < parts.length; i++) {
                if ("hidden".equals(parts[i])) hidden = true;
                else if ("scroll".equals(parts[i])) scroll = true;
                else if ("click".equals(parts[i])) click = true;
                else if (parts[i].startsWith("rows=")) rows = Integer.parseInt(parts[i].substring(5));
                else if (parts[i].startsWith("columns=")) columns = Integer.parseInt(parts[i].substring(8));
            }
            Node node = new Node(type, name, box, Integer.parseInt(own[0]), Integer.parseInt(own[1]),
                    !hidden, scroll, click, rows, columns);
            if (depth == 0) root = node;
            else {
                while (stack.size() > depth) stack.remove(stack.size() - 1);
                stack.get(depth - 1).children.add(node);
            }
            if (stack.size() == depth) stack.add(node);
            else stack.set(depth, node);
        }
        return root;
    }

    static Page page(String pkg, String file, Page.Kind kind) {
        Node root = root(pkg, file);
        Map<String, Page.Node> nodes = new LinkedHashMap<>();
        Map<String, Node> firstVisible = new LinkedHashMap<>();
        collectIds(pkg, root, firstVisible);
        for (var entry : firstVisible.entrySet()) {
            Node visible = entry.getValue();
            nodes.put(entry.getKey(), new Page.Node(entry.getKey(), visible.type, visible.box, Box.EMPTY,
                    visible.scroll, visible.click));
        }
        nodes.putAll(Structure.read(root, WIDTH, HEIGHT));
        return new Page(kind, WIDTH, HEIGHT, nodes);
    }

    private static void collectIds(String pkg, Node node, Map<String, Node> firstVisible) {
        String resource = node.name;
        if (resource != null && resource.contains(":id/") && RuleJson.validId(resource)) {
            String prefix = pkg + ":id/";
            String id = resource.startsWith(prefix) ? resource.substring(prefix.length()) : resource;
            if (node.visible && node.box.present() && !firstVisible.containsKey(id)) firstVisible.put(id, node);
        }
        for (Node child : node.children) collectIds(pkg, child, firstVisible);
    }
}
