package dev.funman.infinite.see;

/**
 * A seed rim is a translation of the player into the next seed, the same idea
 * as a server-side portal that does not rotate the traveler. Velocity and
 * look direction stay in world axes so the cross does not stop or spin them.
 */
public record RimMotion(double vx, double vy, double vz, float yaw, float pitch) {
    public RimMotion afterCross() {
        return new RimMotion(vx, vy, vz, yaw, pitch);
    }
}
