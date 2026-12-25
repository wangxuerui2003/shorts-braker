package local.oneclip;

record PlayerWindow(Platforms.Profile profile, int id, Platforms.Box bar, Platforms.Box panel) {
    boolean samePage(PlayerWindow other) {
        return other != null && id == other.id && profile == other.profile && panel.equals(other.panel);
    }
}
