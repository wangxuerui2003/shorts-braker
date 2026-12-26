package io.github.wangxuerui2003.shortsbraker.demo;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class DemoState {
    public static final AtomicInteger page = new AtomicInteger();
    public static final AtomicInteger progress = new AtomicInteger();
    public static final AtomicInteger homeScroll = new AtomicInteger();
    public static final AtomicInteger commentScroll = new AtomicInteger();
    public static final AtomicBoolean paused = new AtomicBoolean();
    public static final AtomicBoolean commentsOpen = new AtomicBoolean();
    public static final AtomicBoolean feedOpen = new AtomicBoolean();
    public static final AtomicBoolean nameless = new AtomicBoolean();

    private DemoState() {}
}
