package io.github.wangxuerui2003.shortsbraker;

record EventFeed(String panelClass, double seekPosition) {
    EventFeed {
        if (!(seekPosition >= 0 && seekPosition <= 1) || panelClass == null || panelClass.isEmpty())
            throw new IllegalArgumentException("Invalid event feed");
    }
}
