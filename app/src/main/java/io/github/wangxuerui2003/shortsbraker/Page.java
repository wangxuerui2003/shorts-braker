package io.github.wangxuerui2003.shortsbraker;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

record Page(Kind kind, int width, int height, Map<String, Node> nodes) implements Nodes {
    enum Kind { VIDEO, COMMENTS, OTHER }

    record Node(String id, String type, Box box, Box seek, boolean scroll, boolean click, boolean paged) {
        Node(String id, String type, Box box, Box seek, boolean scroll, boolean click) {
            this(id, type, box, seek, scroll, click, false);
        }

        public Node {
            if (id == null || id.isBlank() || type == null || type.isBlank() || box == null)
                throw new IllegalArgumentException("A recorded node needs an id, a type and a box");
            seek = seek == null ? Box.EMPTY : seek;
        }
    }

    Page {
        if (kind == null || width <= 0 || height <= 0 || nodes == null)
            throw new IllegalArgumentException("A recorded page needs a kind, a size and nodes");
        nodes = Collections.unmodifiableMap(new LinkedHashMap<>(nodes));
    }

    @Override public Box visible(String id) {
        Node node = nodes.get(id);
        return node == null ? Box.EMPTY : node.box();
    }

    @Override public Box seekable(String id) {
        Node node = nodes.get(id);
        if (node == null) return Box.EMPTY;
        return node.seek().present() ? node.seek() : node.box();
    }

    @Override public Box pager(String ref) {
        Node node = nodes.get(ref);
        if (node == null) return Box.EMPTY;
        return Refs.kind(ref) == Refs.Kind.CLASS && !node.paged() ? Box.EMPTY : node.box();
    }
}
