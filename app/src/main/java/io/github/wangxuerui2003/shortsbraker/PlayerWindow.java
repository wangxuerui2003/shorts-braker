package io.github.wangxuerui2003.shortsbraker;

record PlayerWindow(AppRule rule, Player player, int id, Box bar, Box panel) {
    boolean samePage(PlayerWindow other) {
        return other != null && id == other.id && rule == other.rule && player == other.player
                && panel.equals(other.panel);
    }
}
