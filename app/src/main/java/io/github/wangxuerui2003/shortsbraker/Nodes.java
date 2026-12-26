package io.github.wangxuerui2003.shortsbraker;

interface Nodes {
    Box visible(String id);
    Box seekable(String id);
    default Box pager(String ref) { return visible(ref); }
}
