package dev.funman.infinite.game.grave;

/**
 * Where a grave may sit. Never replaces solid ground, never sits on the
 * black overworld/nether face, and never sits on the seed rim.
 */
public final class GraveSpot {
    public enum Kind {
        BLOCK,
        ENTITY
    }

    public enum Dimension {
        OVERWORLD,
        NETHER,
        END
    }

    public record Choice(int x, int y, int z, Kind kind) {}

    public interface Column {
        boolean replaceable(int x, int y, int z);

        boolean solid(int x, int y, int z);
    }

    private GraveSpot() {}

    public static boolean forbidden(int x, int y, int z, int half, int minY, int maxY, Dimension dimension) {
        if (half > 0 && (Math.abs(x) >= half - 4 || Math.abs(z) >= half - 4)) {
            return true;
        }
        if (y <= minY + 1 || y >= maxY - 2) {
            return true;
        }
        if (dimension == Dimension.OVERWORLD && y <= minY + 6) {
            return true;
        }
        if (dimension == Dimension.NETHER && y >= maxY - 8) {
            return true;
        }
        return false;
    }

    public static Choice find(int ox, int oy, int oz, int half, int minY, int maxY, Dimension dimension, Column column) {
        for (int radius = 0; radius <= 6; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius != 0 && Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    for (int dy = 0; dy <= 4; dy++) {
                        Choice spot = blockAt(ox + dx, oy + dy, oz + dz, half, minY, maxY, dimension, column);
                        if (spot != null) {
                            return spot;
                        }
                    }
                    for (int dy = 1; dy <= 4; dy++) {
                        Choice spot = blockAt(ox + dx, oy - dy, oz + dz, half, minY, maxY, dimension, column);
                        if (spot != null) {
                            return spot;
                        }
                    }
                }
            }
        }
        int limit = Math.max(1, half - 5);
        int x = clamp(ox, -limit, limit);
        int z = clamp(oz, -limit, limit);
        int low = minY + (dimension == Dimension.OVERWORLD ? 8 : 2);
        int high = maxY - (dimension == Dimension.NETHER ? 10 : 3);
        int y = clamp(oy, low, Math.max(low, high));
        return new Choice(x, y, z, Kind.ENTITY);
    }

    private static Choice blockAt(
            int x, int y, int z, int half, int minY, int maxY, Dimension dimension, Column column
    ) {
        if (forbidden(x, y, z, half, minY, maxY, dimension)) {
            return null;
        }
        if (!column.replaceable(x, y, z) || !column.solid(x, y - 1, z)) {
            return null;
        }
        return new Choice(x, y, z, Kind.BLOCK);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
