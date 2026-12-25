package io.github.wangxuerui2003.shortsbraker;

record Box(int left, int top, int right, int bottom) {
    static final Box EMPTY = new Box(0, 0, 0, 0);
    int width() { return right - left; }
    int height() { return bottom - top; }
    boolean present() { return width() > 0 && height() > 0; }
    boolean contains(float x, float y) {
        return x >= left && x < right && y >= top && y < bottom;
    }
    boolean fills(int w, int h) {
        return w > 0 && h > w && Math.abs(left) <= w * .05 && Math.abs(right - w) <= w * .05
                && Math.abs(top) <= h * .12 && bottom >= h * .88 && bottom <= h * 1.05
                && height() >= h * .82;
    }
}
