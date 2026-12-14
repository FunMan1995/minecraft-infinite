package dev.funman.infinite.game;

/** Join-time check: inside a block, or with no floor close under the feet. */
public final class SafeStand {
    private SafeStand() {}

    public static boolean needsRescue(boolean feetBlocked, boolean headBlocked, boolean groundBelow) {
        return feetBlocked || headBlocked || !groundBelow;
    }
}
