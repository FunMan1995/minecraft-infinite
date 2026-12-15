package dev.funman.infinite.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.funman.infinite.InfiniteApi;
import dev.funman.infinite.game.CombatTag;
import dev.funman.infinite.game.DragonGate;
import dev.funman.infinite.game.HomeStore;
import dev.funman.infinite.game.Reincarnation;
import dev.funman.infinite.game.TpaService;
import dev.funman.infinite.substrate.KitLoadout;
import dev.funman.infinite.substrate.Substrate;
import dev.funman.infinite.stack.InfiniteDimension;
import dev.funman.infinite.stack.StackCoord;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class InfiniteCommands {
    private InfiniteCommands() {}

    public static void register(
            JavaPlugin plugin,
            InfiniteApi api,
            CombatTag combat,
            HomeStore homes,
            TpaService tpa,
            Substrate substrate,
            Reincarnation reincarnation,
            KitLoadout kits,
            DragonGate dragonGate
    ) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            var registrar = event.registrar();
            registrar.register(
                    Commands.literal("infinite")
                            .executes(ctx -> {
                                Player player = player(ctx.getSource().getExecutor());
                                if (player == null) {
                                    ctx.getSource().getSender().sendMessage("Players only.");
                                    return 0;
                                }
                                if (api.worlds().isHub(player.getLocation())) {
                                    player.sendMessage(Component.text("Minecraft Infinite hub", NamedTextColor.AQUA));
                                    player.sendMessage(Component.text(
                                            "Blank lobby. Seed 0 overworld is vanilla terrain. /wild to leave.",
                                            NamedTextColor.GRAY
                                    ));
                                    return 1;
                                }
                                StackCoord at = api.locate(player.getLocation());
                                player.sendMessage(Component.text("Minecraft Infinite", NamedTextColor.AQUA));
                                player.sendMessage(Component.text(
                                        "seedIndex=" + at.seedIndex()
                                                + " worldSeed=" + api.seedFor(at.seedIndex())
                                                + " dim=" + at.dimension()
                                                + " half=" + api.borderHalf(at.dimension())
                                                + " pos=" + (int) at.x() + " " + (int) at.y() + " " + (int) at.z(),
                                        NamedTextColor.GRAY
                                ));
                                return 1;
                            })
                            .then(Commands.literal("rim")
                                    .requires(src -> src.getSender().isOp())
                                    .executes(ctx -> rim(api, player(ctx.getSource().getExecutor()), dragonGate)))
                            .then(Commands.literal("bypass")
                                    .requires(src -> src.getSender().isOp())
                                    .executes(ctx -> bypass(player(ctx.getSource().getExecutor()), dragonGate)))
                            .build(),
                    "Show current stack position"
            );

            registrar.register(
                    Commands.literal("sethome")
                            .executes(ctx -> sethome(player(ctx.getSource().getExecutor()), combat, homes, "home"))
                            .then(Commands.argument("name", StringArgumentType.word())
                                    .executes(ctx -> sethome(
                                            player(ctx.getSource().getExecutor()),
                                            combat,
                                            homes,
                                            StringArgumentType.getString(ctx, "name")
                                    )))
                            .build(),
                    "Set a home (blocked in combat)"
            );

            registrar.register(
                    Commands.literal("home")
                            .executes(ctx -> home(player(ctx.getSource().getExecutor()), combat, homes, "home"))
                            .then(Commands.argument("name", StringArgumentType.word())
                                    .executes(ctx -> home(
                                            player(ctx.getSource().getExecutor()),
                                            combat,
                                            homes,
                                            StringArgumentType.getString(ctx, "name")
                                    )))
                            .build(),
                    "Go home (blocked in combat)"
            );

            registrar.register(
                    Commands.literal("tpa")
                            .then(Commands.argument("player", StringArgumentType.word())
                                    .executes(ctx -> {
                                        Player player = player(ctx.getSource().getExecutor());
                                        if (player == null) {
                                            return 0;
                                        }
                                        Player target = Bukkit.getPlayerExact(StringArgumentType.getString(ctx, "player"));
                                        if (target == null || !target.isOnline()) {
                                            player.sendMessage(Component.text("Player not found.", NamedTextColor.RED));
                                            return 0;
                                        }
                                        tpa.request(player, target);
                                        return 1;
                                    }))
                            .build(),
                    "Request teleport (blocked in combat)"
            );

            registrar.register(
                    Commands.literal("tpaccept")
                            .executes(ctx -> tpaccept(player(ctx.getSource().getExecutor()), tpa))
                            .build(),
                    "Accept a TPA request"
            );
            registrar.register(
                    Commands.literal("tpdeny")
                            .executes(ctx -> {
                                Player player = player(ctx.getSource().getExecutor());
                                if (player == null) {
                                    return 0;
                                }
                                if (tpa.take(player) == null) {
                                    player.sendMessage(Component.text("No TPA request.", NamedTextColor.RED));
                                    return 0;
                                }
                                player.sendMessage(Component.text("TPA denied.", NamedTextColor.YELLOW));
                                return 1;
                            })
                            .build(),
                    "Deny a TPA request"
            );

            registrar.register(
                    Commands.literal("hub")
                            .executes(ctx -> {
                                Player player = player(ctx.getSource().getExecutor());
                                if (player == null) {
                                    return 0;
                                }
                                player.teleport(api.worlds().hubSpawn(), PlayerTeleportEvent.TeleportCause.PLUGIN);
                                player.sendMessage(Component.text("Hub lobby.", NamedTextColor.GREEN));
                                return 1;
                            })
                            .build(),
                    "Go to the blank hub lobby"
            );

            registrar.register(
                    Commands.literal("wild")
                            .executes(ctx -> wild(plugin, api, combat, player(ctx.getSource().getExecutor())))
                            .build(),
                    "Random seed from the hub or seed 0",
                    List.of("rtp")
            );

            registrar.register(
                    Commands.literal("reincarnate")
                            .executes(ctx -> {
                                Player p = player(ctx.getSource().getExecutor());
                                if (p == null) {
                                    return 0;
                                }
                                reincarnation.reincarnate(p);
                                return 1;
                            })
                            .build(),
                    "Use Reincarnate when the wait is over"
            );

            registrar.register(
                    Commands.literal("address")
                            .then(Commands.literal("grab")
                                    .then(Commands.argument("name", StringArgumentType.word())
                                            .executes(ctx -> grab(
                                                    player(ctx.getSource().getExecutor()),
                                                    api,
                                                    substrate,
                                                    StringArgumentType.getString(ctx, "name")
                                            ))))
                            .build(),
                    "Claim a unique subserver address"
            );

            registrar.register(
                    Commands.literal("sub")
                            .then(Commands.literal("import")
                                    .then(Commands.argument("address", StringArgumentType.word())
                                            .then(Commands.argument("kind", StringArgumentType.word())
                                                    .executes(ctx -> subImport(
                                                            player(ctx.getSource().getExecutor()),
                                                            api,
                                                            substrate,
                                                            StringArgumentType.getString(ctx, "address"),
                                                            StringArgumentType.getString(ctx, "kind")
                                                    )))))
                            .then(Commands.literal("upload")
                                    .then(Commands.argument("address", StringArgumentType.word())
                                            .executes(ctx -> subUpload(
                                                    player(ctx.getSource().getExecutor()),
                                                    substrate,
                                                    StringArgumentType.getString(ctx, "address")
                                            ))))
                            .then(Commands.literal("timeout")
                                    .then(Commands.argument("seconds", IntegerArgumentType.integer(60))
                                            .executes(ctx -> subTimeout(
                                                    player(ctx.getSource().getExecutor()),
                                                    substrate,
                                                    IntegerArgumentType.getInteger(ctx, "seconds")
                                            ))))
                            .build(),
                    "Subserver handshake with master"
            );

            registrar.register(
                    Commands.literal("kit")
                            .then(Commands.literal("claim")
                                    .executes(ctx -> kitClaim(player(ctx.getSource().getExecutor()), api, substrate)))
                            .then(Commands.literal("list")
                                    .executes(ctx -> kitList(player(ctx.getSource().getExecutor()), kits)))
                            .then(Commands.literal("grab")
                                    .executes(ctx -> kitGrab(player(ctx.getSource().getExecutor()), api, kits)))
                            .then(Commands.literal("toggle")
                                    .then(Commands.argument("file", StringArgumentType.greedyString())
                                            .executes(ctx -> kitToggle(
                                                    player(ctx.getSource().getExecutor()),
                                                    kits,
                                                    StringArgumentType.getString(ctx, "file")
                                            ))))
                            .then(Commands.literal("public")
                                    .then(Commands.argument("file", StringArgumentType.greedyString())
                                            .executes(ctx -> kitVis(
                                                    player(ctx.getSource().getExecutor()),
                                                    kits,
                                                    StringArgumentType.getString(ctx, "file"),
                                                    true
                                            ))))
                            .then(Commands.literal("private")
                                    .then(Commands.argument("file", StringArgumentType.greedyString())
                                            .executes(ctx -> kitVis(
                                                    player(ctx.getSource().getExecutor()),
                                                    kits,
                                                    StringArgumentType.getString(ctx, "file"),
                                                    false
                                            ))))
                            .build(),
                    "Personal client-mod kit (toggle, grab, public/private)"
            );
        });
    }

    private static int sethome(Player player, CombatTag combat, HomeStore homes, String name) {
        if (player == null) {
            return 0;
        }
        if (combat.denyIfTagged(player, "set home")) {
            return 0;
        }
        if (!homes.has(player.getUniqueId(), name) && homes.count(player.getUniqueId()) >= homes.maxHomes()) {
            player.sendMessage(Component.text("Home limit reached (" + homes.maxHomes() + ").", NamedTextColor.RED));
            return 0;
        }
        homes.set(player, name, player.getLocation());
        player.sendMessage(Component.text("Home set: " + name, NamedTextColor.GREEN));
        return 1;
    }

    private static int home(Player player, CombatTag combat, HomeStore homes, String name) {
        if (player == null) {
            return 0;
        }
        if (combat.denyIfTagged(player, "home")) {
            return 0;
        }
        Location dest = homes.get(player.getUniqueId(), name);
        if (dest == null) {
            player.sendMessage(Component.text("No home named " + name + ".", NamedTextColor.RED));
            return 0;
        }
        player.teleport(dest, PlayerTeleportEvent.TeleportCause.PLUGIN);
        player.sendMessage(Component.text("Welcome home.", NamedTextColor.GREEN));
        return 1;
    }

    private static int tpaccept(Player player, TpaService tpa) {
        if (player == null) {
            return 0;
        }
        if (tpa.combat().denyIfTagged(player, "accept TPA")) {
            return 0;
        }
        TpaService.Request req = tpa.take(player);
        if (req == null) {
            player.sendMessage(Component.text("No TPA request.", NamedTextColor.RED));
            return 0;
        }
        Player from = Bukkit.getPlayer(req.from());
        if (from == null || !from.isOnline()) {
            player.sendMessage(Component.text("That player is offline.", NamedTextColor.RED));
            return 0;
        }
        if (tpa.combat().denyIfTagged(from, "TPA")) {
            player.sendMessage(Component.text(from.getName() + " is combat tagged.", NamedTextColor.RED));
            return 0;
        }
        from.teleport(player.getLocation(), PlayerTeleportEvent.TeleportCause.PLUGIN);
        from.sendMessage(Component.text("TPA accepted.", NamedTextColor.GREEN));
        player.sendMessage(Component.text(from.getName() + " arrived.", NamedTextColor.GREEN));
        return 1;
    }

    private static int rim(InfiniteApi api, Player player, DragonGate dragonGate) {
        if (player == null) {
            return 0;
        }
        if (api.worlds().isHub(player.getLocation())) {
            player.sendMessage(Component.text("Leave the hub first. The rim is on a seed.", NamedTextColor.RED));
            return 0;
        }
        StackCoord at = api.locate(player.getLocation());
        int half = api.borderHalf(at.dimension());
        int x = half - 4;
        World world = player.getWorld();
        Location dest = api.worlds().safeSpawnAt(world, x, 0);
        dest.setYaw(-90f);
        dest.setPitch(0f);
        player.teleport(dest, PlayerTeleportEvent.TeleportCause.PLUGIN);
        player.sendMessage(Component.text(
                "At the +X rim of seed " + at.seedIndex() + " (" + at.dimension()
                        + ", half " + half + "). Walk east to cross. Dragon lock bypass is "
                        + (dragonGate.testBypass() ? "on." : "off. /infinite bypass toggles it."),
                NamedTextColor.YELLOW
        ));
        return 1;
    }

    private static int bypass(Player player, DragonGate dragonGate) {
        if (player == null) {
            return 0;
        }
        boolean on = dragonGate.toggleTestBypass();
        player.sendMessage(Component.text(
                on ? "Dragon lock bypass is on. Sideways rims are open for testing."
                        : "Dragon lock bypass is off.",
                on ? NamedTextColor.GREEN : NamedTextColor.YELLOW
        ));
        return 1;
    }

    private static int wild(JavaPlugin plugin, InfiniteApi api, CombatTag combat, Player player) {
        if (player == null) {
            return 0;
        }
        if (combat.denyIfTagged(player, "wild")) {
            return 0;
        }
        boolean fromHub = api.worlds().isHub(player.getLocation());
        StackCoord at = api.locate(player.getLocation());
        if (!fromHub && (at.seedIndex() != 0 || at.dimension() != InfiniteDimension.OVERWORLD)) {
            player.sendMessage(Component.text("Use /wild from the hub or seed 0 overworld.", NamedTextColor.RED));
            return 0;
        }
        int range = api.config().wildSeedRange();
        int seed;
        do {
            seed = ThreadLocalRandom.current().nextInt(-range, range + 1);
        } while (seed == 0);
        player.sendMessage(Component.text("Opening seed " + seed + "...", NamedTextColor.YELLOW));
        int chosen = seed;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            World world = api.worlds().worldFor(chosen, InfiniteDimension.OVERWORLD);
            player.teleport(api.worlds().safeSpawn(world), PlayerTeleportEvent.TeleportCause.PLUGIN);
            player.sendMessage(Component.text("Wild: seed " + chosen, NamedTextColor.GREEN));
        });
        return 1;
    }

    private static int kitList(Player player, KitLoadout kits) {
        if (player == null) {
            return 0;
        }
        var entries = kits.list(player.getUniqueId());
        if (entries.isEmpty()) {
            player.sendMessage(Component.text("No client-mods in your kit yet. /kit grab or drop jars in kits/<uuid>/client-mods/", NamedTextColor.GRAY));
            return 1;
        }
        player.sendMessage(Component.text("Your kit (client " + player.getUniqueId() + "):", NamedTextColor.AQUA));
        for (var e : entries) {
            player.sendMessage(Component.text(
                    "  " + (e.enabled() ? "ON " : "off")
                            + " " + (e.integral() ? "integral/public" : e.pub() ? "public" : "private")
                            + "  " + e.file(),
                    e.enabled() ? NamedTextColor.GREEN : NamedTextColor.DARK_GRAY
            ));
        }
        return 1;
    }

    private static int kitGrab(Player player, InfiniteApi api, KitLoadout kits) {
        if (player == null) {
            return 0;
        }
        int seed = api.locate(player.getLocation()).seedIndex();
        try {
            int n = kits.grab(player.getUniqueId(), seed);
            player.sendMessage(Component.text("Grabbed " + n + " public/integral client-mod(s) from this seed. /kit toggle to enable.", NamedTextColor.GREEN));
        } catch (IllegalStateException ex) {
            player.sendMessage(Component.text(ex.getMessage(), NamedTextColor.RED));
            return 0;
        }
        return 1;
    }

    private static int kitToggle(Player player, KitLoadout kits, String file) {
        if (player == null) {
            return 0;
        }
        var e = kits.toggle(player.getUniqueId(), file);
        player.sendMessage(Component.text(e.file() + " is " + (e.enabled() ? "ON" : "off"), NamedTextColor.YELLOW));
        return 1;
    }

    private static int kitVis(Player player, KitLoadout kits, String file, boolean pub) {
        if (player == null) {
            return 0;
        }
        try {
            var e = kits.setPublic(player.getUniqueId(), file, pub);
            player.sendMessage(Component.text(e.file() + " is " + (e.pub() ? "public" : "private"), NamedTextColor.YELLOW));
        } catch (IllegalStateException ex) {
            player.sendMessage(Component.text(ex.getMessage(), NamedTextColor.RED));
            return 0;
        }
        return 1;
    }

    private static int kitClaim(Player player, InfiniteApi api, Substrate substrate) {
        if (player == null) {
            return 0;
        }
        int seed = api.locate(player.getLocation()).seedIndex();
        try {
            Substrate.Kit kit = substrate.claimKit(player.getUniqueId(), seed);
            player.sendMessage(Component.text(
                    "Kit claimed for your client id on seed " + kit.spawnSeed()
                            + ". Drop client-only jars in kits/" + player.getUniqueId() + "/client-mods/",
                    NamedTextColor.GREEN
            ));
        } catch (IllegalStateException ex) {
            player.sendMessage(Component.text(ex.getMessage(), NamedTextColor.RED));
            return 0;
        }
        return 1;
    }

    private static int grab(Player player, InfiniteApi api, Substrate substrate, String name) {
        if (player == null) {
            return 0;
        }
        int seed = api.locate(player.getLocation()).seedIndex();
        try {
            String key = substrate.request(player.getUniqueId(), name, Substrate.Kind.VANILLA, List.of(), seed);
            substrate.setLoginHome(player.getUniqueId(), name.toLowerCase());
            player.sendMessage(Component.text(
                    "Address " + name.toLowerCase() + " claimed on seed " + seed + ". Import key (save it): " + key,
                    NamedTextColor.GREEN
            ));
        } catch (IllegalStateException ex) {
            player.sendMessage(Component.text(ex.getMessage(), NamedTextColor.RED));
            return 0;
        }
        return 1;
    }

    private static int subImport(Player player, InfiniteApi api, Substrate substrate, String address, String kindRaw) {
        if (player == null) {
            return 0;
        }
        Substrate.Kind kind;
        try {
            kind = Substrate.Kind.valueOf(kindRaw.toUpperCase());
        } catch (IllegalArgumentException ex) {
            player.sendMessage(Component.text("Kind must be vanilla or modded.", NamedTextColor.RED));
            return 0;
        }
        int seed = api.locate(player.getLocation()).seedIndex();
        List<String> mods = kind == Substrate.Kind.MODDED ? snapshotMods(api) : List.of();
        try {
            String key = substrate.request(player.getUniqueId(), address, kind, mods, seed);
            substrate.setLoginHome(player.getUniqueId(), address.toLowerCase());
            player.sendMessage(Component.text(
                    "Master granted " + address + " (" + kind + ") seed " + seed + ". Key: " + key,
                    NamedTextColor.GREEN
            ));
            player.sendMessage(Component.text(
                    "The seed stays in the main level save. Mods for this address go in subs/"
                            + address.toLowerCase() + "/",
                    NamedTextColor.GRAY
            ));
        } catch (IllegalStateException ex) {
            player.sendMessage(Component.text(ex.getMessage(), NamedTextColor.RED));
            return 0;
        }
        return 1;
    }

    private static int subUpload(Player player, Substrate substrate, String address) {
        if (player == null) {
            return 0;
        }
        Substrate.Sub sub = substrate.sub(address);
        if (sub == null || !sub.owner().equals(player.getUniqueId())) {
            player.sendMessage(Component.text("You do not operate that address.", NamedTextColor.RED));
            return 0;
        }
        try {
            substrate.upload(address, sub.mods());
            player.sendMessage(Component.text("Uploaded pack info for " + address + " back to master.", NamedTextColor.GREEN));
        } catch (IllegalStateException ex) {
            player.sendMessage(Component.text(ex.getMessage(), NamedTextColor.RED));
            return 0;
        }
        return 1;
    }

    private static int subTimeout(Player player, Substrate substrate, int seconds) {
        if (player == null) {
            return 0;
        }
        String home = substrate.loginHome(player.getUniqueId());
        if (Substrate.MASTER.equals(home)) {
            player.sendMessage(Component.text("Claim a sub address first.", NamedTextColor.RED));
            return 0;
        }
        try {
            substrate.setSubTimeout(home, player.getUniqueId(), seconds);
            player.sendMessage(Component.text(
                    "Local reincarnate wait is " + seconds + "s for deaths on your seeds. Master deaths stay "
                            + substrate.masterTimeoutSeconds() + "s.",
                    NamedTextColor.GREEN
            ));
        } catch (IllegalStateException ex) {
            player.sendMessage(Component.text(ex.getMessage(), NamedTextColor.RED));
            return 0;
        }
        return 1;
    }

    private static List<String> snapshotMods(InfiniteApi api) {
        java.io.File dir = api.worlds().worldFor(0, InfiniteDimension.OVERWORLD).getWorldFolder();
        for (int i = 0; i < 8 && dir != null; i++) {
            java.io.File mods = new java.io.File(dir, "mods");
            if (mods.isDirectory()) {
                String[] names = mods.list((folder, name) -> name.endsWith(".jar"));
                return names == null ? List.of() : List.of(names);
            }
            dir = dir.getParentFile();
        }
        return List.of();
    }

    private static Player player(Object executor) {
        return executor instanceof Player p ? p : null;
    }
}
