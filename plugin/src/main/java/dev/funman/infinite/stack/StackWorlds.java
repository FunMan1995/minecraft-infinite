package dev.funman.infinite.stack;

import dev.funman.infinite.config.InfiniteConfig;
import dev.funman.infinite.game.SpawnSearch;
import dev.funman.infinite.worldgen.BlankChunkGenerator;
import dev.funman.infinite.worldgen.HubPad;
import java.io.File;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * One vanilla world save per seed index. Overworld, Nether, and End live in
 * {@code <index>/dimensions/minecraft/{overworld,the_nether,the_end}} like
 * vanilla 26.x — not three sibling packs and not biomes in one dimension.
 */
public final class StackWorlds {
    private final JavaPlugin plugin;
    private final InfiniteConfig config;
    private final Map<String, World> cache = new ConcurrentHashMap<>();
    private long baseSeed;
    private World defaultOverworld;

    public StackWorlds(JavaPlugin plugin, InfiniteConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public void attachDefaultWorlds() {
        defaultOverworld = findLoaded(0, InfiniteDimension.OVERWORLD);
        if (defaultOverworld == null) {
            defaultOverworld = Bukkit.getWorlds().getFirst();
        }
        baseSeed = config.pinnedBaseSeed() != null ? config.pinnedBaseSeed() : defaultOverworld.getSeed();
        remember(0, InfiniteDimension.OVERWORLD, defaultOverworld);
        applyBorder(defaultOverworld, InfiniteDimension.OVERWORLD, 0);
        for (InfiniteDimension dim : new InfiniteDimension[] {InfiniteDimension.NETHER, InfiniteDimension.END}) {
            World extra = findLoaded(0, dim);
            if (extra != null) {
                remember(0, dim, extra);
                applyBorder(extra, dim, 0);
            }
        }
        anchorOverworldSpawn();
        prepareHub();
        plugin.getLogger().info(() -> "Seed pack 0 folder=" + packRoot(defaultOverworld)
                + " seed=" + baseSeed
                + " (vanilla overworld) worlds="
                + Bukkit.getWorlds().stream().map(w -> w.getName() + "/" + w.getEnvironment()).toList());
    }

    /** Highest solid block at the overworld spawn, saved before anyone can join. */
    public Location anchorOverworldSpawn() {
        return safeSpawn(worldFor(0, InfiniteDimension.OVERWORLD));
    }

    public Location safeSpawn(World world) {
        Location current = world.getSpawnLocation();
        Location safe = solidColumn(world, current.getBlockX(), current.getBlockZ());
        if (safe == null) {
            safe = new Location(world, current.getX(), Math.max(world.getMinHeight() + 2, current.getY()), current.getZ());
        }
        safe.setYaw(current.getYaw());
        safe.setPitch(current.getPitch());
        world.setSpawnLocation(safe);
        return safe;
    }

    public Location safeSpawnAt(World world, int blockX, int blockZ) {
        Location safe = solidColumn(world, blockX, blockZ);
        return safe != null ? safe : safeSpawn(world);
    }

    /** Highest solid block at x,z, or nearby if that column is empty. */
    private Location solidColumn(World world, int x, int z) {
        for (int radius = 0; radius <= SpawnSearch.RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius != 0 && Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    int cx = x + dx;
                    int cz = z + dz;
                    world.getChunkAt(cx >> 4, cz >> 4);
                    int y = world.getHighestBlockYAt(cx, cz);
                    Material top = world.getBlockAt(cx, y, cz).getType();
                    int water = 0;
                    boolean floor = false;
                    if (top == Material.WATER || top == Material.BUBBLE_COLUMN) {
                        for (int yy = y; yy > world.getMinHeight() && water < 12; yy--) {
                            Material at = world.getBlockAt(cx, yy, cz).getType();
                            if (at != Material.WATER && at != Material.BUBBLE_COLUMN) {
                                floor = at.isSolid();
                                break;
                            }
                            water++;
                        }
                    }
                    if (!SpawnSearch.standable(top.isSolid(), water, floor)) {
                        continue;
                    }
                    int stand = water > 0 ? y - water + 1 : y + 1;
                    return new Location(world, cx + 0.5, stand, cz + 0.5);
                }
            }
        }
        return null;
    }

    /** Blank lobby, separate from seed 0. The pad is real blocks, not only a generator promise. */
    public void prepareHub() {
        World hub = Bukkit.getWorld(SeedNames.HUB_WORLD);
        if (hub == null) {
            WorldCreator creator = new WorldCreator(SeedNames.HUB_WORLD);
            creator.environment(World.Environment.NORMAL);
            creator.type(WorldType.FLAT);
            creator.generateStructures(false);
            creator.generator(new BlankChunkGenerator());
            hub = creator.createWorld();
        }
        if (hub == null) {
            plugin.getLogger().warning("Hub world did not load; seed 0 overworld spawn is still solid ground.");
            return;
        }
        hub.getChunkAt(0, 0);
        for (int x = HubPad.MIN; x <= HubPad.MAX; x++) {
            for (int z = HubPad.MIN; z <= HubPad.MAX; z++) {
                Material type = (x == HubPad.CENTER && z == HubPad.CENTER)
                        ? Material.BEDROCK
                        : Material.LIGHT_GRAY_CONCRETE;
                hub.getBlockAt(x, HubPad.Y, z).setType(type, false);
            }
        }
        Location spawn = new Location(hub, HubPad.spawnX(), HubPad.spawnY(), HubPad.spawnZ());
        hub.setSpawnLocation(spawn);
        WorldBorder border = hub.getWorldBorder();
        border.setCenter(HubPad.spawnX(), HubPad.spawnZ());
        border.setSize(59_999_968);
        border.setDamageAmount(0);
        border.setWarningDistance(0);
        border.setWarningTime(0);
        hub.setPVP(false);
        hub.setDifficulty(Difficulty.PEACEFUL);
        hub.setHardcore(false);
    }

    public Location hubSpawn() {
        World hub = Bukkit.getWorld(SeedNames.HUB_WORLD);
        if (hub == null) {
            prepareHub();
            hub = Bukkit.getWorld(SeedNames.HUB_WORLD);
        }
        if (hub == null) {
            return anchorOverworldSpawn();
        }
        return new Location(hub, HubPad.spawnX(), HubPad.spawnY(), HubPad.spawnZ());
    }

    public long baseSeed() {
        return baseSeed;
    }

    public long seedFor(int index) {
        return baseSeed + (long) index;
    }

    public String packName(int seedIndex) {
        return Integer.toString(seedIndex);
    }

    public World worldFor(int seedIndex, InfiniteDimension dimension) {
        return cache.computeIfAbsent(key(seedIndex, dimension), ignored -> loadDimension(seedIndex, dimension));
    }

    public World find(int seedIndex, InfiniteDimension dimension) {
        World cached = cache.get(key(seedIndex, dimension));
        if (cached != null) {
            return cached;
        }
        return findLoaded(seedIndex, dimension);
    }

    public Located locate(Location location) {
        World world = location.getWorld();
        if (world == null) {
            return new Located(0, InfiniteDimension.OVERWORLD, defaultOverworld);
        }
        for (Map.Entry<String, World> entry : cache.entrySet()) {
            if (entry.getValue().equals(world)) {
                ParsedKey parsed = parseKey(entry.getKey());
                return new Located(parsed.index, parsed.dimension, world);
            }
        }
        int index = seedIndexOf(world);
        return new Located(index, InfiniteDimension.of(world.getEnvironment()), world);
    }

    public boolean isHub(Location location) {
        World world = location.getWorld();
        return world != null && SeedNames.isHubWorld(world.getName());
    }

    /** Safe surface of the vanilla seed-0 overworld. */
    public Location mainSpawn() {
        return safeSpawn(worldFor(0, InfiniteDimension.OVERWORLD));
    }

    /**
     * Bukkit name for one dimension of a seed. Paper 26.2 stores the region files
     * inside the main level; the name is what distinguishes seeds.
     * Seed 0 uses {@code 0}, {@code 0_nether}, and {@code 0_the_end} so they match
     * the level Paper loads from {@code level-name}.
     */
    public String worldName(int seedIndex, InfiniteDimension dimension) {
        String dim = switch (dimension) {
            case NETHER -> "nether";
            case END -> "end";
            case OVERWORLD -> "overworld";
        };
        return SeedNames.worldName(seedIndex, dim);
    }

    private World loadDimension(int seedIndex, InfiniteDimension dimension) {
        ensurePack(seedIndex);
        World loaded = findLoaded(seedIndex, dimension);
        if (loaded != null) {
            applyBorder(loaded, dimension, seedIndex);
            return loaded;
        }
        if (dimension == InfiniteDimension.OVERWORLD) {
            throw new IllegalStateException("Overworld missing from seed " + seedIndex);
        }
        return openDimension(seedIndex, dimension);
    }

    /** Nether or End that Paper did not already load with the main level. */
    private World openDimension(int seedIndex, InfiniteDimension dimension) {
        String name = worldName(seedIndex, dimension);
        plugin.getLogger().info("Opening " + name + " (" + dimension + ", seed " + seedFor(seedIndex) + ")");
        WorldCreator creator = new WorldCreator(name);
        creator.seed(seedFor(seedIndex));
        creator.environment(dimension.environment());
        creator.type(WorldType.NORMAL);
        creator.generateStructures(true);
        World created = creator.createWorld();
        if (created == null) {
            throw new IllegalStateException("Failed to open " + name);
        }
        remember(seedIndex, dimension, created);
        applyBorder(created, dimension, seedIndex);
        return created;
    }

    private void ensurePack(int seedIndex) {
        if (findLoaded(seedIndex, InfiniteDimension.OVERWORLD) != null) {
            return;
        }
        String pack = packName(seedIndex);
        plugin.getLogger().info("Loading seed pack " + pack + " (vanilla overworld+nether+end in one save)");
        WorldCreator creator = new WorldCreator(pack);
        creator.seed(seedFor(seedIndex));
        creator.environment(World.Environment.NORMAL);
        creator.type(WorldType.NORMAL);
        creator.generateStructures(true);
        World created = creator.createWorld();
        if (created == null) {
            throw new IllegalStateException("Failed to create seed pack " + pack);
        }
        remember(seedIndex, InfiniteDimension.OVERWORLD, created);
        applyBorder(created, InfiniteDimension.OVERWORLD, seedIndex);
    }

    private World findLoaded(int seedIndex, InfiniteDimension dimension) {
        for (World world : Bukkit.getWorlds()) {
            if (InfiniteDimension.of(world.getEnvironment()) != dimension) {
                continue;
            }
            if (seedIndexOf(world) == seedIndex) {
                remember(seedIndex, dimension, world);
                return world;
            }
        }
        return null;
    }

    private int seedIndexOf(World world) {
        File root = packRoot(world);
        String folder = root == null ? null : root.getName();
        return SeedNames.seedIndex(world.getName(), folder);
    }

    static File packRoot(World world) {
        File folder = world.getWorldFolder().getAbsoluteFile();
        File cursor = folder;
        for (int i = 0; i < 8 && cursor != null; i++) {
            if (new File(cursor, "level.dat").exists()) {
                return cursor;
            }
            cursor = cursor.getParentFile();
        }
        return folder;
    }

    private void remember(int seedIndex, InfiniteDimension dimension, World world) {
        cache.put(key(seedIndex, dimension), world);
    }

    public void applyBorder(World world, InfiniteDimension dimension, int seedIndex) {
        if (seedIndex == SeedNames.NOT_A_SEED || SeedNames.isHubWorld(world.getName())) {
            return;
        }
        WorldBorder border = world.getWorldBorder();
        // The playable rim is the plugin fold at half(), not this border.
        // A vanilla border here pushes and damages before the dragon message.
        border.setCenter(0.5, 0.5);
        border.setSize(59_999_968);
        border.setDamageAmount(0.0);
        border.setDamageBuffer(0);
        border.setWarningDistance(0);
        border.setWarningTime(0);
        if (config.hardcore()) {
            world.setHardcore(true);
            world.setDifficulty(Difficulty.HARD);
            world.setPVP(true);
        }
    }

    /** `0`, `0_nether`, `0_the_end`, and the same shape for every other seed. */
    public static Located parseWorldName(String name) {
        SeedNames.Parsed parsed = SeedNames.parse(name);
        if (parsed == null) {
            return null;
        }
        InfiniteDimension dim = switch (parsed.dimension()) {
            case "nether" -> InfiniteDimension.NETHER;
            case "end" -> InfiniteDimension.END;
            default -> InfiniteDimension.OVERWORLD;
        };
        return new Located(parsed.seedIndex(), dim, null);
    }

    private static String key(int seedIndex, InfiniteDimension dimension) {
        return seedIndex + ":" + dimension.name().toLowerCase(Locale.ROOT);
    }

    private static ParsedKey parseKey(String key) {
        int split = key.indexOf(':');
        int index = Integer.parseInt(key.substring(0, split));
        InfiniteDimension dim = InfiniteDimension.valueOf(key.substring(split + 1).toUpperCase(Locale.ROOT));
        return new ParsedKey(index, dim);
    }

    public record Located(int seedIndex, InfiniteDimension dimension, World world) {}

    private record ParsedKey(int index, InfiniteDimension dimension) {}
}
