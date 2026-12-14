package dev.funman.infinite.game;

import dev.funman.infinite.stack.StackWorlds;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/** First join, and anyone left in the old void, lands on solid ground. */
public final class SpawnListener implements Listener {
    private final StackWorlds worlds;

    public SpawnListener(StackWorlds worlds) {
        this.worlds = worlds;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!player.hasPlayedBefore()) {
            player.teleport(worlds.mainSpawn());
            return;
        }
        Location at = player.getLocation();
        if (worlds.isHub(at)) {
            return;
        }
        if (needsRescue(at)) {
            player.teleport(worlds.safeSpawnAt(at.getWorld(), at.getBlockX(), at.getBlockZ()));
        }
    }

    static boolean needsRescue(Location at) {
        World world = at.getWorld();
        if (world == null) {
            return false;
        }
        int x = at.getBlockX();
        int z = at.getBlockZ();
        int feet = at.getBlockY();
        boolean feetBlocked = world.getBlockAt(x, feet, z).getType().isSolid();
        boolean headBlocked = world.getBlockAt(x, feet + 1, z).getType().isSolid();
        boolean ground = false;
        int bottom = Math.max(world.getMinHeight(), feet - 6);
        for (int y = feet - 1; y >= bottom; y--) {
            if (world.getBlockAt(x, y, z).getType().isSolid()) {
                ground = true;
                break;
            }
        }
        return SafeStand.needsRescue(feetBlocked, headBlocked, ground);
    }
}
