package dev.funman.infinite.worldgen;

/**
 * Solid lobby floor. Placed with real blocks on startup so a player cannot
 * join above the void while chunk generation is still catching up.
 */
public final class HubPad {
    public static final int Y = 64;
    public static final int MIN = 4;
    public static final int MAX = 11;
    public static final int CENTER = 8;

    private HubPad() {}

    public static boolean floor(int x, int y, int z) {
        return y == Y && x >= MIN && x <= MAX && z >= MIN && z <= MAX;
    }

    /** Feet on the floor, with a little headroom, still inside the pad. */
    public static boolean standingOn(int blockX, int blockY, int blockZ) {
        return blockX >= MIN && blockX <= MAX
                && blockZ >= MIN && blockZ <= MAX
                && blockY >= Y && blockY <= Y + 3;
    }

    public static double spawnX() {
        return CENTER + 0.5;
    }

    public static double spawnY() {
        return Y + 1.0;
    }

    public static double spawnZ() {
        return CENTER + 0.5;
    }
}
