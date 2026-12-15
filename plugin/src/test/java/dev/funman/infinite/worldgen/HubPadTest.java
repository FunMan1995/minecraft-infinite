package dev.funman.infinite.worldgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HubPadTest {
    @Test
    void spawnStandsOnTheCenterOfTheFloor() {
        int x = (int) Math.floor(HubPad.spawnX());
        int y = (int) Math.floor(HubPad.spawnY()) - 1;
        int z = (int) Math.floor(HubPad.spawnZ());
        assertTrue(HubPad.floor(x, y, z));
        assertTrue(HubPad.standingOn(x, (int) HubPad.spawnY(), z));
        assertEquals(65.0, HubPad.spawnY());
    }

    @Test
    void walkingOffThePadIsNotStandingOnIt() {
        assertFalse(HubPad.standingOn(0, 65, 8));
        assertFalse(HubPad.standingOn(8, 63, 8));
        assertFalse(HubPad.floor(3, 64, 8));
    }
}
