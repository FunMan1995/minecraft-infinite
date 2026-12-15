# Minecraft Infinite

Native **Paper 26.2** server (Java + Bedrock via Geyser/Floodgate) with stacked, non-Euclidean realms. No Docker. No custom terrain — vanilla generation plus edge/height portals.

Each seed is its own world, capped at a **float32-safe** size so Bedrock/Geyser and Java cameras do not drift. Walking off an edge does not wrap the same map; it enters the **next seed** of the same dimension.

## Topology

Minecraft **X/Z** = the ground plane (your “X and Y”). Minecraft **Y** = up (your “Z through the dimensions”).

```
        ↑  top of The End  →  Nether floor of seed+1   (see-through)
┌─────────────────────────┐
│  The End           ±B   │  same size as Overworld
├────── bedrock ──────────┤  walk through (see-through)
│  Overworld         ±B   │
├──── BLACK / PORTAL ─────┤  not walkable — vanilla nether portals only
│  Nether          ±B/8   │  8:1 so nether travel stays inside this seed
└─────────────────────────┘
        ↓  nether floor  →  End ceiling of seed−1      (see-through)
```

Horizontal helix (same dimension):

| Leave seed N | Enter |
| --- | --- |
| +X or +Z rim | −X or −Z of **seed N+1** |
| −X or −Z rim | +X or +Z of **seed N−1** |

See-through is server-side only. There is no client mod. Java players get the next seed's chunks streamed past the rim (the log line `See-through chunk remap bound` appears when someone first stands there, not at startup). Bedrock players get a resource pack with fog `infinite:rim` while they stand at the rim, and a short camera fade when they cross, so the world switch is covered. A resource pack cannot draw a second dimension the way Immersive Portals does. The Overworld floor and Nether ceiling stay black. Crossing keeps your look direction and velocity. There is no vanilla world border and no border damage. `/infinite rim` (operator) stands you just inside the +X edge. `/infinite bypass` (operator) opens sideways rims without a dragon.

**Sideways** seed travel (the ground plane — Minecraft X and Z) is locked until **that seed’s Ender Dragon is dead**, or you are holding a **dragon egg**. **Vertical** travel through the stack (Minecraft Y) stays open so a griefed End cannot trap you.

Hardcore is a **locked master rule**. Death is spectator. Items, armor, offhand, and XP go into one grave: a skeleton skull on solid ground, with the name, cause, time, and item count above it. Click the grave for a chest GUI. Sneak and use an empty hand to put items back in their old slots. The grave goes away when it is empty. It will not replace solid blocks, and it will not sit on a seed rim or on the black overworld/nether face. After a **wall-clock** wait (default **24h** on master, ticks while offline) you get a spectator **Reincarnate** item (`/reincarnate`). Subs may **shorten** that wait only for deaths on **their** claimed seeds. Deaths on master blocks, or visitors who transferred in from master, keep the 24h timer — same kind of lock as sideways seed travel without a dragon/egg. Delete AxGraves if it is in `plugins/`. This plugin turns it off so drops are not taken twice.

Paper 26.2 keeps every seed in the main level folder (`data/0/dimensions/`). Seed 0's overworld, nether, and End use vanilla generation. The blank lobby is a separate world named `hub` (a light-gray pad, no building except operators, no fall damage). `/hub` goes there. `/wild` works from the hub or from the seed 0 overworld. Claiming a sub or a kit records who owns the seed and where that tree's mods live. It does not move region files.

| Folder | What | Mods |
| --- | --- | --- |
| `data/0/` | Vanilla seed 0 (overworld, nether, End) plus every later seed | none extra |
| `hub` | Blank lobby inside that same level | none |
| `subs/<server-name>/` | Named subserver | `server-mods/` + `client-mods/` |
| `kits/<player-uuid>/` | Client-only kit | `client-mods/` only |

`/kit` is a personal client-mod loadout on your UUID: `/kit grab` from an area, `/kit toggle <jar>`, `/kit public` / `/kit private`. Private stays on your client (anarchy-scale: millions of seeds, you will not trip over people without TPA). Integral names in `integral-client-mods` are forced public and written into that kit world’s `applied-integral-mods.txt` so generation can apply them. Others only download your public/integral jars.

## Float cap

float32 ULP at magnitude `2^e` is `2^(e−23)`. We require ULP ≤ `1/16` block at the rim, so `|coord| < 2^19 = 524288`. Playable half-extent is that minus the see-through overhang, aligned to 8 (nether scale). Override with `border-half` in `plugin/src/main/resources/config.yml`.

## Run

```bash
cp .env.example .env          # EULA=true
./scripts/bootstrap.sh        # JDK 25 if needed, Paper + Geyser + Floodgate
./scripts/build.sh            # MinecraftInfinite.jar
./scripts/start.sh
```

In-game: `/infinite` prints seed index, dimension, and border.

### Windows

The server scripts are bash. Install [Temurin JDK 25](https://adoptium.net/) and Git for Windows, then from Git Bash in this folder:

```bash
cp .env.example .env          # set EULA=true
./scripts/bootstrap.sh        # Paper 26.2 + Geyser + Floodgate
./scripts/build.sh            # plugin/build/libs/MinecraftInfinite-0.1.0.jar
./scripts/start.sh
```

`gradlew.bat :plugin:test :plugin:jar` does the same build from Command Prompt or PowerShell. Copy `MinecraftInfinite-0.1.0.jar` into the Paper server's `plugins` folder if you are not using `scripts/build.sh`. The server is **Paper 26.2** (Minecraft Java **26.2**, Java **25**). Java clients join `127.0.0.1:25565`. Bedrock clients, including the Windows Bedrock app and a phone, add a server at `127.0.0.1` port `19132` (RakNet UDP). Geyser also listens on UDP `19133` for NetherNet. There is no `.mcpack` / `.mcaddon`; Bedrock joins through Geyser.

Paper creates `data/0` on first start and generates vanilla terrain for the seed 0 overworld. Spawn is moved onto the highest solid block before anyone can join. The blank pad is only in the `hub` world, and it is placed as real blocks on startup.

If a previous start left a void overworld (region files with no stone, dirt, water, or similar), the next `scripts/start.sh` deletes those overworld region files so Paper regenerates them with the same world seed. `players/` is kept, so inventories and stats stay. A player who logged out in the air is moved onto solid ground when they rejoin. Nether and End chunks are not deleted.

| Client | Address |
| --- | --- |
| Java | `IP:25565` TCP |
| Bedrock RakNet | `IP:19132` UDP |
| Bedrock NetherNet | `IP:19133` UDP |

## Layout

```
plugin/     Paper plugin (stack, portals, see-through, InfiniteApi)
config/     Paper / Geyser / Floodgate templates
scripts/    bootstrap, fetch, build, start, stop
data/       runtime (gitignored)
```

`InfiniteApi` is registered as a Bukkit service for the command pack.
