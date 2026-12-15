package dev.funman.infinite.game;

import dev.funman.infinite.game.grave.GraveRestore;
import dev.funman.infinite.game.grave.GraveSpot;
import dev.funman.infinite.stack.StackWorlds;
import dev.funman.infinite.stack.Topology;
import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Skull;
import org.bukkit.block.data.Rotatable;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * One grave per death, in the style of Universal Graves: a skull on solid
 * ground, a name hologram, a chest GUI for the full inventory and XP, and
 * shift-click to put items back in their old slots. AxGraves is turned off
 * so drops are not taken twice.
 */
public final class GraveService implements Listener {
    static final int STORAGE = 36;
    static final int ARMOR = 4;
    static final int SLOTS = 41;
    private static final int XP_GUI = 53;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    private final JavaPlugin plugin;
    private final StackWorlds worlds;
    private final Topology topology;
    private final NamespacedKey blockKey;
    private final NamespacedKey idKey;
    private final File file;
    private final Map<String, Grave> graves = new ConcurrentHashMap<>();

    public GraveService(JavaPlugin plugin, StackWorlds worlds, Topology topology) {
        this.plugin = plugin;
        this.worlds = worlds;
        this.topology = topology;
        this.blockKey = new NamespacedKey(plugin, "grave");
        this.idKey = new NamespacedKey(plugin, "grave_id");
        this.file = new File(plugin.getDataFolder(), "graves.yml");
        load();
        plugin.getServer().getScheduler().runTask(plugin, this::disableOtherGravePlugins);
    }

    public boolean isGraveBlock(Block block) {
        if (!(block.getState() instanceof Skull skull)) {
            return false;
        }
        Byte flag = skull.getPersistentDataContainer().get(blockKey, PersistentDataType.BYTE);
        return flag != null && flag == 1;
    }

    public boolean isGraveStand(Entity entity) {
        if (!(entity instanceof ArmorStand stand)) {
            return false;
        }
        String id = stand.getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
        return id != null && graves.containsKey(id);
    }

    public void shutdown() {
        for (Grave grave : graves.values()) {
            removeStands(grave);
        }
        save();
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        ItemStack[] storage = cloneAll(player.getInventory().getStorageContents(), STORAGE);
        ItemStack[] armor = cloneAll(player.getInventory().getArmorContents(), ARMOR);
        ItemStack offhand = cloneOne(player.getInventory().getItemInOffHand());
        int xp = player.getTotalExperience();
        int items = count(storage) + count(armor) + (offhand == null ? 0 : 1);
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setNewExp(0);
        event.setKeepLevel(false);
        event.setKeepInventory(false);
        if (items == 0 && xp == 0) {
            return;
        }
        String cause = "unknown";
        if (player.getLastDamageCause() != null) {
            cause = player.getLastDamageCause().getCause().name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        }
        Location death = player.getLocation();
        GraveSpot.Choice spot = choose(death);
        String id = UUID.randomUUID().toString();
        Grave grave = new Grave(id, player.getName(), player.getUniqueId(), cause, System.currentTimeMillis(),
                death.getWorld().getName(), spot.x(), spot.y(), spot.z(), spot.kind() == GraveSpot.Kind.ENTITY,
                storage, armor, offhand, xp);
        graves.put(id, grave);
        place(grave, death.getYaw());
        save();
        player.sendMessage(Component.text(
                "Grave at " + spot.x() + " " + spot.y() + " " + spot.z()
                        + (spot.kind() == GraveSpot.Kind.ENTITY ? " (marker, the ground was not safe)." : "."),
                NamedTextColor.GOLD
        ));
    }

    @EventHandler(ignoreCancelled = false)
    public void onBreak(BlockBreakEvent event) {
        if (!isGraveBlock(event.getBlock())) {
            return;
        }
        event.setCancelled(true);
        event.setDropItems(false);
        open(event.getPlayer(), graveId(event.getBlock()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onClickBlock(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND || !isGraveBlock(event.getClickedBlock())) {
            return;
        }
        event.setCancelled(true);
        String id = graveId(event.getClickedBlock());
        if (event.getPlayer().isSneaking() && emptyHand(event.getPlayer())) {
            quickPickup(event.getPlayer(), id);
        } else {
            open(event.getPlayer(), id);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onClickStand(PlayerInteractAtEntityEvent event) {
        if (!isGraveStand(event.getRightClicked())) {
            return;
        }
        event.setCancelled(true);
        String id = event.getRightClicked().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
        if (event.getPlayer().isSneaking() && emptyHand(event.getPlayer())) {
            quickPickup(event.getPlayer(), id);
        } else {
            open(event.getPlayer(), id);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onManipulate(PlayerArmorStandManipulateEvent event) {
        if (isGraveStand(event.getRightClicked())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onGuiClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GraveHolder holder)) {
            return;
        }
        Grave grave = graves.get(holder.id);
        if (grave == null) {
            event.setCancelled(true);
            return;
        }
        if (event.getRawSlot() == XP_GUI) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                grantXp(player, grave);
                paintXp(event.getInventory(), grave);
            }
        }
    }

    @EventHandler
    public void onGuiClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof GraveHolder holder)) {
            return;
        }
        Grave grave = graves.get(holder.id);
        if (grave == null || !(event.getPlayer() instanceof Player player)) {
            return;
        }
        readGui(event.getInventory(), grave);
        if (empty(grave)) {
            grantXp(player, grave);
            remove(grave);
            player.sendMessage(Component.text("The grave is empty.", NamedTextColor.GRAY));
        } else {
            save();
        }
    }

    @EventHandler
    public void onChunk(ChunkLoadEvent event) {
        for (Grave grave : graves.values()) {
            if (!grave.world.equals(event.getWorld().getName())) {
                continue;
            }
            int cx = grave.x >> 4;
            int cz = grave.z >> 4;
            if (cx == event.getChunk().getX() && cz == event.getChunk().getZ()) {
                place(grave, 0f);
            }
        }
    }

    private void quickPickup(Player player, String id) {
        Grave grave = graves.get(id);
        if (grave == null) {
            return;
        }
        moveStorage(player, grave);
        moveArmor(player, grave);
        if (GraveRestore.slotMoves(emptyItem(player.getInventory().getItemInOffHand()), grave.offhand != null)) {
            player.getInventory().setItemInOffHand(grave.offhand);
            grave.offhand = null;
        }
        if (empty(grave)) {
            grantXp(player, grave);
            remove(grave);
            player.sendMessage(Component.text("You take everything back.", NamedTextColor.GREEN));
        } else {
            save();
            player.sendMessage(Component.text("Some slots were full. The rest is still in the grave.", NamedTextColor.YELLOW));
        }
    }

    private void moveStorage(Player player, Grave grave) {
        ItemStack[] storage = player.getInventory().getStorageContents();
        for (int i = 0; i < STORAGE; i++) {
            if (GraveRestore.slotMoves(emptyItem(storage[i]), grave.storage[i] != null)) {
                storage[i] = grave.storage[i];
                grave.storage[i] = null;
            }
        }
        player.getInventory().setStorageContents(storage);
    }

    private void moveArmor(Player player, Grave grave) {
        ItemStack[] armor = player.getInventory().getArmorContents();
        for (int i = 0; i < ARMOR; i++) {
            if (GraveRestore.slotMoves(emptyItem(armor[i]), grave.armor[i] != null)) {
                armor[i] = grave.armor[i];
                grave.armor[i] = null;
            }
        }
        player.getInventory().setArmorContents(armor);
    }

    private void open(Player player, String id) {
        Grave grave = graves.get(id);
        if (grave == null) {
            return;
        }
        GraveHolder holder = new GraveHolder(id);
        Inventory gui = Bukkit.createInventory(holder, 54, Component.text(grave.playerName + "'s grave"));
        holder.inventory = gui;
        for (int i = 0; i < STORAGE; i++) {
            gui.setItem(i, grave.storage[i]);
        }
        for (int i = 0; i < ARMOR; i++) {
            gui.setItem(STORAGE + i, grave.armor[i]);
        }
        gui.setItem(40, grave.offhand);
        paintXp(gui, grave);
        player.openInventory(gui);
    }

    private void paintXp(Inventory gui, Grave grave) {
        if (grave.xp <= 0) {
            gui.setItem(XP_GUI, null);
            return;
        }
        ItemStack bottle = new ItemStack(Material.EXPERIENCE_BOTTLE);
        ItemMeta meta = bottle.getItemMeta();
        meta.displayName(Component.text(grave.xp + " experience", NamedTextColor.GREEN)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(Component.text("Take this to restore the experience.", NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false)));
        meta.getPersistentDataContainer().set(blockKey, PersistentDataType.BYTE, (byte) 1);
        bottle.setItemMeta(meta);
        gui.setItem(XP_GUI, bottle);
    }

    private void readGui(Inventory gui, Grave grave) {
        for (int i = 0; i < STORAGE; i++) {
            grave.storage[i] = cloneOne(gui.getItem(i));
        }
        for (int i = 0; i < ARMOR; i++) {
            grave.armor[i] = cloneOne(gui.getItem(STORAGE + i));
        }
        grave.offhand = cloneOne(gui.getItem(40));
    }

    private void grantXp(Player player, Grave grave) {
        if (grave.xp <= 0) {
            return;
        }
        player.giveExp(grave.xp);
        grave.xp = 0;
    }

    private GraveSpot.Choice choose(Location death) {
        org.bukkit.World world = death.getWorld();
        StackWorlds.Located located = worlds.locate(death);
        int half = worlds.isHub(death) ? 0 : topology.half(located.dimension());
        GraveSpot.Dimension dim = switch (located.dimension()) {
            case NETHER -> GraveSpot.Dimension.NETHER;
            case END -> GraveSpot.Dimension.END;
            default -> GraveSpot.Dimension.OVERWORLD;
        };
        return GraveSpot.find(death.getBlockX(), death.getBlockY(), death.getBlockZ(), half,
                world.getMinHeight(), world.getMaxHeight(), dim, new GraveSpot.Column() {
                    @Override
                    public boolean replaceable(int x, int y, int z) {
                        Material type = world.getBlockAt(x, y, z).getType();
                        return type.isAir() || type.isReplaceable();
                    }

                    @Override
                    public boolean solid(int x, int y, int z) {
                        return world.getBlockAt(x, y, z).getType().isSolid();
                    }
                });
    }

    private void place(Grave grave, float yaw) {
        org.bukkit.World world = Bukkit.getWorld(grave.world);
        if (world == null) {
            return;
        }
        Location at = new Location(world, grave.x, grave.y, grave.z);
        if (!grave.entity) {
            Block block = at.getBlock();
            if (block.getType().isAir() || block.getType() == Material.SKELETON_SKULL || block.getType().isReplaceable()) {
                block.setType(Material.SKELETON_SKULL, false);
                if (block.getBlockData() instanceof Rotatable rotatable) {
                    rotatable.setRotation(face(yaw));
                    block.setBlockData(rotatable);
                }
                if (block.getState() instanceof Skull skull) {
                    skull.getPersistentDataContainer().set(blockKey, PersistentDataType.BYTE, (byte) 1);
                    skull.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, grave.id);
                    skull.update(true, false);
                }
            } else {
                grave.entity = true;
            }
        }
        removeStands(grave);
        spawnStand(grave, at.clone().add(0.5, 0.9, 0.5), grave.playerName, true);
        spawnStand(grave, at.clone().add(0.5, 0.55, 0.5), infoLine(grave), false);
    }

    private void spawnStand(Grave grave, Location at, String text, boolean clickable) {
        org.bukkit.World world = at.getWorld();
        if (world == null) {
            return;
        }
        ArmorStand stand = world.spawn(at, ArmorStand.class, entity -> {
            entity.setInvisible(true);
            entity.setMarker(!clickable);
            entity.setSmall(true);
            entity.setGravity(false);
            entity.setInvulnerable(true);
            entity.setPersistent(true);
            entity.setCollidable(false);
            entity.setCustomNameVisible(true);
            entity.customName(Component.text(text, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
            entity.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, grave.id);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                entity.addEquipmentLock(slot, ArmorStand.LockType.ADDING_OR_CHANGING);
            }
        });
        grave.stands.add(stand.getUniqueId());
    }

    private void remove(Grave grave) {
        graves.remove(grave.id);
        org.bukkit.World world = Bukkit.getWorld(grave.world);
        if (world != null && !grave.entity) {
            Block block = world.getBlockAt(grave.x, grave.y, grave.z);
            if (isGraveBlock(block)) {
                block.setType(Material.AIR, false);
            }
        }
        removeStands(grave);
        save();
    }

    private void removeStands(Grave grave) {
        org.bukkit.World world = Bukkit.getWorld(grave.world);
        if (world == null) {
            grave.stands.clear();
            return;
        }
        for (UUID id : grave.stands) {
            Entity entity = Bukkit.getEntity(id);
            if (entity != null) {
                entity.remove();
            }
        }
        grave.stands.clear();
        for (Entity entity : world.getNearbyEntities(new Location(world, grave.x, grave.y, grave.z), 2, 3, 2)) {
            if (isGraveStand(entity) && grave.id.equals(entity.getPersistentDataContainer().get(idKey, PersistentDataType.STRING))) {
                entity.remove();
            }
        }
    }

    private void disableOtherGravePlugins() {
        for (Plugin other : Bukkit.getPluginManager().getPlugins()) {
            if (other.getName().equalsIgnoreCase("AxGraves") && other.isEnabled()) {
                Bukkit.getPluginManager().disablePlugin(other);
                plugin.getLogger().warning("Disabled AxGraves. Delete its jar from plugins/. Minecraft Infinite is the only grave system.");
            }
        }
    }

    private String graveId(Block block) {
        if (!(block.getState() instanceof Skull skull)) {
            return null;
        }
        return skull.getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    private static String infoLine(Grave grave) {
        int items = count(grave.storage) + count(grave.armor) + (grave.offhand == null ? 0 : 1);
        return grave.cause + " · " + CLOCK.format(Instant.ofEpochMilli(grave.time)) + " · " + items + " items";
    }

    private static boolean empty(Grave grave) {
        return count(grave.storage) + count(grave.armor) + (grave.offhand == null ? 0 : 1) == 0;
    }

    private static boolean emptyHand(Player player) {
        return emptyItem(player.getInventory().getItemInMainHand());
    }

    private static boolean emptyItem(ItemStack stack) {
        return stack == null || stack.getType() == Material.AIR;
    }

    private static int count(ItemStack[] stacks) {
        int n = 0;
        if (stacks == null) {
            return 0;
        }
        for (ItemStack stack : stacks) {
            if (!emptyItem(stack)) {
                n++;
            }
        }
        return n;
    }

    private static ItemStack[] cloneAll(ItemStack[] source, int size) {
        ItemStack[] copy = new ItemStack[size];
        if (source == null) {
            return copy;
        }
        for (int i = 0; i < size && i < source.length; i++) {
            copy[i] = cloneOne(source[i]);
        }
        return copy;
    }

    private static ItemStack cloneOne(ItemStack stack) {
        if (emptyItem(stack)) {
            return null;
        }
        return stack.clone();
    }

    private static BlockFace face(float yaw) {
        float rot = (yaw % 360 + 360) % 360;
        int index = Math.round(rot / 45f) & 7;
        return switch (index) {
            case 0 -> BlockFace.SOUTH;
            case 1 -> BlockFace.SOUTH_WEST;
            case 2 -> BlockFace.WEST;
            case 3 -> BlockFace.NORTH_WEST;
            case 4 -> BlockFace.NORTH;
            case 5 -> BlockFace.NORTH_EAST;
            case 6 -> BlockFace.EAST;
            default -> BlockFace.SOUTH_EAST;
        };
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("graves");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) {
                continue;
            }
            ItemStack[] storage = new ItemStack[STORAGE];
            ItemStack[] armor = new ItemStack[ARMOR];
            for (int i = 0; i < STORAGE; i++) {
                storage[i] = section.getItemStack("storage." + i);
            }
            for (int i = 0; i < ARMOR; i++) {
                armor[i] = section.getItemStack("armor." + i);
            }
            UUID owner;
            try {
                owner = UUID.fromString(section.getString("owner", ""));
            } catch (IllegalArgumentException ex) {
                continue;
            }
            graves.put(id, new Grave(
                    id,
                    section.getString("name", "unknown"),
                    owner,
                    section.getString("cause", "unknown"),
                    section.getLong("time"),
                    section.getString("world", "0"),
                    section.getInt("x"),
                    section.getInt("y"),
                    section.getInt("z"),
                    section.getBoolean("entity"),
                    storage,
                    armor,
                    section.getItemStack("offhand"),
                    section.getInt("xp")
            ));
        }
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Grave grave : graves.values()) {
            String path = "graves." + grave.id;
            yaml.set(path + ".name", grave.playerName);
            yaml.set(path + ".owner", grave.owner.toString());
            yaml.set(path + ".cause", grave.cause);
            yaml.set(path + ".time", grave.time);
            yaml.set(path + ".world", grave.world);
            yaml.set(path + ".x", grave.x);
            yaml.set(path + ".y", grave.y);
            yaml.set(path + ".z", grave.z);
            yaml.set(path + ".entity", grave.entity);
            yaml.set(path + ".xp", grave.xp);
            yaml.set(path + ".offhand", grave.offhand);
            for (int i = 0; i < STORAGE; i++) {
                if (grave.storage[i] != null) {
                    yaml.set(path + ".storage." + i, grave.storage[i]);
                }
            }
            for (int i = 0; i < ARMOR; i++) {
                if (grave.armor[i] != null) {
                    yaml.set(path + ".armor." + i, grave.armor[i]);
                }
            }
        }
        try {
            yaml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not save graves.yml", ex);
        }
    }

    private static final class GraveHolder implements InventoryHolder {
        private final String id;
        private Inventory inventory;

        private GraveHolder(String id) {
            this.id = id;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static final class Grave {
        private final String id;
        private final String playerName;
        private final UUID owner;
        private final String cause;
        private final long time;
        private final String world;
        private final int x;
        private final int y;
        private final int z;
        private boolean entity;
        private final ItemStack[] storage;
        private final ItemStack[] armor;
        private ItemStack offhand;
        private int xp;
        private final List<UUID> stands = new ArrayList<>();

        private Grave(String id, String playerName, UUID owner, String cause, long time, String world,
                      int x, int y, int z, boolean entity, ItemStack[] storage, ItemStack[] armor,
                      ItemStack offhand, int xp) {
            this.id = id;
            this.playerName = playerName;
            this.owner = owner;
            this.cause = cause;
            this.time = time;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.entity = entity;
            this.storage = storage;
            this.armor = armor;
            this.offhand = offhand;
            this.xp = xp;
        }
    }
}
