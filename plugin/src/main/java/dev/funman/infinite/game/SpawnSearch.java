package dev.funman.infinite.game;

/** How far to look for a spawn column, and which columns count as ground. */
public final class SpawnSearch {
    public static final int RADIUS = 48;

    private SpawnSearch() {}

    /**
     * Deep water is ocean and is skipped. Shallow water is accepted only when
     * there is a solid floor under it. Dry land needs a solid surface.
     */
    public static boolean standable(boolean surfaceSolid, int waterDepth, boolean floorUnderWater) {
        if (waterDepth > 2) {
            return false;
        }
        if (waterDepth > 0) {
            return floorUnderWater;
        }
        return surfaceSolid;
    }
}
