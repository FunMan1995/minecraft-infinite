package dev.funman.infinite.stack;

/**
 * Bukkit world names for a seed. Paper 26.2 keeps every dimension inside the
 * main level directory, so the folder that holds {@code level.dat} is not the
 * seed index.
 */
public final class SeedNames {
    /** Blank lobby. Not a stacked seed, even though it lives in the same level folder. */
    public static final String HUB_WORLD = "hub";
    /** Returned for the hub so it is never treated as seed 0. */
    public static final int NOT_A_SEED = Integer.MIN_VALUE;

    public record Parsed(int seedIndex, String dimension) {}

    private SeedNames() {}

    public static Parsed parse(String worldName) {
        if (worldName == null || worldName.isEmpty()) {
            return null;
        }
        String dimension = "overworld";
        String indexPart = worldName;
        if (worldName.endsWith("_the_end")) {
            dimension = "end";
            indexPart = worldName.substring(0, worldName.length() - "_the_end".length());
        } else if (worldName.endsWith("_nether")) {
            dimension = "nether";
            indexPart = worldName.substring(0, worldName.length() - "_nether".length());
        }
        if (indexPart.isEmpty()) {
            return null;
        }
        try {
            return new Parsed(Integer.parseInt(indexPart), dimension);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public static String worldName(int seedIndex, String dimension) {
        String base = Integer.toString(seedIndex);
        return switch (dimension) {
            case "nether" -> base + "_nether";
            case "end" -> base + "_the_end";
            default -> base;
        };
    }

    /**
     * Seed index for a loaded world. {@code levelDatFolderName} is only a
     * fallback for a world whose Bukkit name is not one of ours.
     */
    public static boolean isHubWorld(String worldName) {
        return HUB_WORLD.equals(worldName);
    }

    public static int seedIndex(String worldName, String levelDatFolderName) {
        if (isHubWorld(worldName)) {
            return NOT_A_SEED;
        }
        Parsed parsed = parse(worldName);
        if (parsed != null) {
            return parsed.seedIndex();
        }
        if (levelDatFolderName != null) {
            try {
                return Integer.parseInt(levelDatFolderName);
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        return 0;
    }
}
