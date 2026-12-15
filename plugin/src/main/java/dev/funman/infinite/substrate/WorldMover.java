package dev.funman.infinite.substrate;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.bukkit.Bukkit;
import org.bukkit.World;

/**
 * Moves a standalone {@code vanilla/&lt;seed&gt;/level.dat} world into a sub or kit tree
 * and links it back. Paper 26.2 does not store seeds that way, so this is a no-op
 * unless that file is actually present.
 */
public final class WorldMover {
    private WorldMover() {}

    public static void relocate(File vanillaDir, int seed, File destWorldDir) throws IOException {
        String name = Integer.toString(seed);
        File vanillaWorld = new File(vanillaDir, name);
        // Paper 26.2 stores every seed inside the main level directory, not as
        // vanilla/<seed>/level.dat. Unloading here would drop a live dimension
        // and the following symlink would not point at its region files.
        if (!new File(vanillaWorld, "level.dat").isFile()) {
            return;
        }
        World loaded = Bukkit.getWorld(name);
        if (loaded != null) {
            loaded.save();
            Bukkit.unloadWorld(loaded, true);
        }
        destWorldDir.getParentFile().mkdirs();
        if (vanillaWorld.exists() && Files.isSymbolicLink(vanillaWorld.toPath())) {
            return;
        }
        if (vanillaWorld.exists() && !vanillaWorld.equals(destWorldDir)) {
            if (destWorldDir.exists() && !isNonEmpty(destWorldDir)) {
                Files.delete(destWorldDir.toPath());
            }
            if (!destWorldDir.exists()) {
                Files.move(vanillaWorld.toPath(), destWorldDir.toPath());
            }
        } else {
            destWorldDir.mkdirs();
        }
        link(vanillaWorld.toPath(), destWorldDir.toPath());
    }

    public static void link(Path link, Path target) throws IOException {
        Files.createDirectories(target);
        if (Files.exists(link, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            if (Files.isSymbolicLink(link)) {
                Files.delete(link);
            } else {
                return;
            }
        }
        Files.createDirectories(link.getParent());
        Files.createSymbolicLink(link, link.getParent().relativize(target));
    }

    private static boolean isNonEmpty(File dir) {
        String[] names = dir.list();
        return names != null && names.length > 0;
    }
}
