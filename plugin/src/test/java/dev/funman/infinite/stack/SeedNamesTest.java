package dev.funman.infinite.stack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SeedNamesTest {
    @Test
    void seedComesFromTheWorldNameWhenEveryDimensionSharesTheMainLevelFolder() {
        assertEquals(1, SeedNames.seedIndex("1", "0"));
        assertEquals(1, SeedNames.seedIndex("1_nether", "0"));
        assertEquals(2, SeedNames.seedIndex("2_the_end", "0"));
        assertEquals(-3, SeedNames.seedIndex("-3", "0"));
        assertEquals(-3, SeedNames.seedIndex("-3_nether", "0"));
        assertEquals(0, SeedNames.seedIndex("0", "0"));
        assertEquals(0, SeedNames.seedIndex("0_nether", "0"));
        assertEquals(0, SeedNames.seedIndex("0_the_end", "0"));
    }

    @Test
    void unknownWorldNamesFallBackToTheLevelFolder() {
        assertEquals(4, SeedNames.seedIndex("plots", "4"));
        assertEquals(0, SeedNames.seedIndex("plots", "hub"));
        assertNull(SeedNames.parse("plots"));
    }

    @Test
    void hubIsNotSeedZeroEvenThoughItSharesTheLevelFolder() {
        assertTrue(SeedNames.isHubWorld("hub"));
        assertFalse(SeedNames.isHubWorld("0"));
        assertEquals(SeedNames.NOT_A_SEED, SeedNames.seedIndex("hub", "0"));
        assertNull(SeedNames.parse("hub"));
    }

    @Test
    void worldNamesRoundTrip() {
        for (int seed : new int[] {-2, 0, 1, 64}) {
            for (String dimension : new String[] {"overworld", "nether", "end"}) {
                SeedNames.Parsed parsed = SeedNames.parse(SeedNames.worldName(seed, dimension));
                assertEquals(seed, parsed.seedIndex());
                assertEquals(dimension, parsed.dimension());
            }
        }
    }
}
