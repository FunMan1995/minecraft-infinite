package dev.funman.infinite.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SpawnSearchTest {
    @Test
    void skipsDeepOceanAndAcceptsLandOrAShallowFloor() {
        assertTrue(SpawnSearch.standable(true, 0, false));
        assertFalse(SpawnSearch.standable(false, 8, true));
        assertTrue(SpawnSearch.standable(false, 1, true));
        assertFalse(SpawnSearch.standable(false, 0, false));
        assertEquals(48, SpawnSearch.RADIUS);
    }
}
