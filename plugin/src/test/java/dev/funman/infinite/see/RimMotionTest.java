package dev.funman.infinite.see;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RimMotionTest {
    @Test
    void crossingKeepsVelocityAndLookDirection() {
        RimMotion before = new RimMotion(0.4, -0.1, 0.2, 90f, 12f);
        RimMotion after = before.afterCross();
        assertEquals(before.vx(), after.vx());
        assertEquals(before.vy(), after.vy());
        assertEquals(before.vz(), after.vz());
        assertEquals(before.yaw(), after.yaw());
        assertEquals(before.pitch(), after.pitch());
    }
}
