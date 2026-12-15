#!/usr/bin/env bash
# Copy committed configs into data/ and refresh ports/MOTD from .env.
set -euo pipefail
# shellcheck source=common.sh
. "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/common.sh"
load_env

mkdir -p "$DATA/plugins/Geyser-Spigot" "$DATA/plugins/floodgate" "$DATA/logs"

python3 - "$ROOT" "$DATA" "$JAVA_PORT" "$BEDROCK_PORT" "$MAX_PLAYERS" \
  "$MOTD" "$VIEW_DISTANCE" "$SIMULATION_DISTANCE" "$ONLINE_MODE" <<'PY'
import importlib.util
import pathlib, re, shutil, sys, uuid

root, data, java_port, bedrock_port, max_players, motd, view, sim, online = sys.argv[1:]
cfg = pathlib.Path(root) / "config"
dest = pathlib.Path(data)

def upsert_props(path, updates):
    existing = {}
    order = []
    if path.exists():
        for line in path.read_text(encoding="utf-8").splitlines():
            if line.strip() and not line.lstrip().startswith("#") and "=" in line:
                k, _, v = line.partition("=")
                existing[k] = v
                order.append(("kv", k))
            else:
                order.append(("raw", line))
    for k, v in updates.items():
        if k not in existing:
            order.append(("kv", k))
        existing[k] = v
    out = []
    seen = set()
    for kind, val in order:
        if kind == "raw":
            out.append(val)
        else:
            if val in seen:
                continue
            seen.add(val)
            out.append(f"{val}={existing[val]}")
    path.write_text("\n".join(out) + "\n", encoding="utf-8")

# server.properties: seed once from template, then keep .env keys current.
props = dest / "server.properties"
if not props.exists():
    props.write_text((cfg / "server.properties").read_text(encoding="utf-8"), encoding="utf-8")
upsert_props(props, {
    "server-port": java_port,
    "max-players": max_players,
    "motd": motd,
    "view-distance": view,
    "simulation-distance": sim,
    "online-mode": online.lower(),
    "hardcore": "true",
    "difficulty": "hard",
    "gamemode": "survival",
    "level-name": "0",
    "pvp": "true",
    "spawn-protection": "0",
})

geyser_dst = dest / "plugins" / "Geyser-Spigot" / "config.yml"
if not geyser_dst.exists():
    src = (cfg / "geyser.yml").read_text(encoding="utf-8")
    src = re.sub(r"(?m)^(  uuid: ).*", rf"\g<1>{uuid.uuid4()}", src)
    geyser_dst.write_text(src, encoding="utf-8")

def ensure_signaling_hybrid(text):
    if re.search(r"(?m)^  signaling:\n", text):
        if re.search(r"(?m)^    mode:", text):
            return re.sub(r"(?m)^    mode:.*$", "    mode: hybrid", text, count=1)
        return re.sub(r"(?m)^  signaling:\n", "  signaling:\n    mode: hybrid\n", text, count=1)
    return re.sub(
        r"(?m)^(  webrtc-port: .*\n)",
        r"\1  signaling:\n    mode: hybrid\n",
        text,
        count=1,
    )

def set_bedrock(text, key, value):
    """Set one indented key under bedrock:, inserting it after port if absent."""
    pat = re.compile(rf"(?m)^(  {re.escape(key)}: ).*$")
    if pat.search(text):
        return pat.sub(rf"\g<1>{value}", text, count=1)
    port_line = re.compile(r"(?m)^(  port: .*\n)")
    if port_line.search(text):
        return port_line.sub(rf"\1  {key}: {value}\n", text, count=1)
    return re.sub(r"(?m)^bedrock:\n", f"bedrock:\n  {key}: {value}\n", text, count=1)

# RakNet stays on BEDROCK_PORT. Geyser 2.12's default transport is NetherNet
# only, which does not answer plain RakNet. "both" needs a second UDP port.
webrtc_port = int(bedrock_port) + 1
text = geyser_dst.read_text(encoding="utf-8")
text = re.sub(r"(?m)^(  port: )\d+", rf"\g<1>{bedrock_port}", text, count=1)
text = set_bedrock(text, "transport", "both")
text = set_bedrock(text, "webrtc-port", str(webrtc_port))
text = ensure_signaling_hybrid(text)
text = re.sub(r'(?m)^(  motd1: ).*', rf'\1"{motd}"', text, count=1)
text = re.sub(r"(?m)^(  auth-type: ).*", r"\1floodgate", text, count=1)
text = re.sub(r"(?m)^(  clone-remote-port: ).*", r"\1false", text, count=1)
if re.search(r"(?m)^  address:", text):
    text = re.sub(r"(?m)^  address:.*", "  address: 0.0.0.0", text, count=1)
else:
    text = re.sub(r"(?m)^bedrock:\n", "bedrock:\n  address: 0.0.0.0\n", text, count=1)
geyser_dst.write_text(text, encoding="utf-8")

flood_dst = dest / "plugins" / "floodgate" / "config.yml"
if not flood_dst.exists():
    flood_dst.write_text((cfg / "floodgate.yml").read_text(encoding="utf-8"), encoding="utf-8")

bukkit_src = cfg / "bukkit.yml"
if bukkit_src.exists():
    shutil.copy(bukkit_src, dest / "bukkit.yml")

def incomplete_level(path: pathlib.Path) -> bool:
    """True for the old hand-written hub: level.dat and no 26.2 world-gen file or chunks.

    Paper migrates that level.dat, then hangs because world_gen_settings.dat
    was never written. A played world has region files, so it is left alone.
    """
    if not (path / "level.dat").is_file():
        return False
    has_settings = any(path.rglob("world_gen_settings.dat"))
    has_regions = any(path.rglob("*.mca"))
    return not has_settings and not has_regions

hub_dst = dest / "0"
if incomplete_level(hub_dst):
    shutil.rmtree(hub_dst)
    print(
        "Removed incomplete seed-0 world (no world_gen_settings.dat). "
        "Paper will create a 26.2 save with vanilla overworld terrain."
    )
spec = importlib.util.spec_from_file_location(
    "void_overworld", str(pathlib.Path(root) / "scripts" / "void_overworld.py")
)
void_overworld = importlib.util.module_from_spec(spec)
spec.loader.exec_module(void_overworld)
if void_overworld.migrate_void_overworld(hub_dst):
    print(
        "Seed 0 overworld had no vanilla terrain. Removed its region files so Paper "
        "regenerates them with the existing world seed. players/ is kept (inventories "
        "and stats). Anyone who logged out in the air is moved onto solid ground on "
        "join. Nether and End chunks are unchanged."
    )
for extra in ("subs", "kits"):
    (dest / extra).mkdir(parents=True, exist_ok=True)

pack_src = pathlib.Path(root) / "bedrock" / "infinite-rim"
pack_dst = dest / "plugins" / "Geyser-Spigot" / "packs" / "infinite-rim"
if pack_src.is_dir():
    shutil.copytree(pack_src, pack_dst, dirs_exist_ok=True)
    print(f"Bedrock rim pack -> {pack_dst}")

print(
    f"Config applied: Java TCP {java_port}, "
    f"Bedrock RakNet UDP {bedrock_port}, NetherNet UDP {webrtc_port}"
)
PY
