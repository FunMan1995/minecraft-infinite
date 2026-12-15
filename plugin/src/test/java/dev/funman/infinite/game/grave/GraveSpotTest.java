package dev.funman.infinite.game.grave;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GraveSpotTest {
    @Test
    void placesOnAirAboveSolidGround() {
        GraveSpot.Choice spot = GraveSpot.find(10, 70, 10, 500, -64, 320, GraveSpot.Dimension.OVERWORLD, new GraveSpot.Column() {
            @Override
            public boolean replaceable(int x, int y, int z) {
                return x == 10 && y == 70 && z == 10;
            }

            @Override
            public boolean solid(int x, int y, int z) {
                return x == 10 && y == 69 && z == 10;
            }
        });
        assertEquals(GraveSpot.Kind.BLOCK, spot.kind());
        assertEquals(10, spot.x());
        assertEquals(70, spot.y());
    }

    @Test
    void doesNotReplaceSolidGroundAndStepsAside() {
        Set<Long> solid = new HashSet<>();
        solid.add(key(4, 64, 4));
        solid.add(key(5, 63, 4));
        GraveSpot.Column column = new GraveSpot.Column() {
            @Override
            public boolean replaceable(int x, int y, int z) {
                return !solid.contains(key(x, y, z));
            }

            @Override
            public boolean solid(int x, int y, int z) {
                return solid.contains(key(x, y, z));
            }
        };
        GraveSpot.Choice spot = GraveSpot.find(4, 64, 4, 500, -64, 320, GraveSpot.Dimension.OVERWORLD, column);
        assertEquals(GraveSpot.Kind.BLOCK, spot.kind());
        assertEquals(4, spot.x());
        assertEquals(65, spot.y());
        assertEquals(4, spot.z());
    }

    @Test
    void rejectsTheBlackOverworldFloorAndTheRim() {
        assertTrue(GraveSpot.forbidden(0, -60, 0, 500, -64, 320, GraveSpot.Dimension.OVERWORLD));
        assertTrue(GraveSpot.forbidden(496, 80, 0, 500, -64, 320, GraveSpot.Dimension.OVERWORLD));
        assertTrue(GraveSpot.forbidden(0, 250, 0, 80, 0, 256, GraveSpot.Dimension.NETHER));
    }

    @Test
    void usesAnEntityWhenEveryBlockSpotIsIllegal() {
        GraveSpot.Choice spot = GraveSpot.find(490, 80, 0, 500, -64, 320, GraveSpot.Dimension.OVERWORLD, new GraveSpot.Column() {
            @Override
            public boolean replaceable(int x, int y, int z) {
                return false;
            }

            @Override
            public boolean solid(int x, int y, int z) {
                return false;
            }
        });
        assertEquals(GraveSpot.Kind.ENTITY, spot.kind());
        assertTrue(Math.abs(spot.x()) < 500 - 4);
    }

    private static long key(int x, int y, int z) {
        return (((long) x) << 42) ^ (((long) y) << 21) ^ z;
    }
}
