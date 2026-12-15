"""Detect a seed-0 overworld that was generated as void and drop its chunks.

Player data, the nether, and the End stay. Paper then fills the overworld
with vanilla terrain for the existing world seed.
"""
from __future__ import annotations

import gzip
import shutil
import zlib
from pathlib import Path

TERRAIN_MARKERS = (
    b"minecraft:stone",
    b"minecraft:deepslate",
    b"minecraft:dirt",
    b"minecraft:grass_block",
    b"minecraft:water",
    b"minecraft:sand",
    b"minecraft:oak_log",
    b"minecraft:snow_block",
    b"minecraft:snow",
)


def has_terrain(payload: bytes) -> bool:
    return any(marker in payload for marker in TERRAIN_MARKERS)


def chunk_payloads(mca: bytes):
    if len(mca) < 8192:
        return
    for index in range(1024):
        entry = int.from_bytes(mca[index * 4 : index * 4 + 4], "big")
        if entry == 0:
            continue
        offset = (entry >> 8) * 4096
        if offset + 5 > len(mca):
            continue
        length = int.from_bytes(mca[offset : offset + 4], "big")
        if length < 1 or offset + 4 + length > len(mca):
            continue
        kind = mca[offset + 4]
        data = mca[offset + 5 : offset + 4 + length]
        try:
            if kind == 1:
                yield gzip.decompress(data)
            elif kind == 2:
                yield zlib.decompress(data)
            elif kind == 3:
                yield data
        except (OSError, EOFError, zlib.error):
            continue


def overworld_dirs(level: Path) -> list[Path]:
    modern = level / "dimensions" / "minecraft" / "overworld"
    found = []
    if modern.is_dir():
        found.append(modern)
    return found


# A handful of leftover stone chunks must not keep a void world.
MIN_TERRAIN_SHARE = 0.25


def terrain_share(level: Path) -> tuple[int, int]:
    terrain = 0
    total = 0
    for folder in overworld_dirs(level):
        region = folder / "region"
        if not region.is_dir():
            continue
        for mca in region.glob("*.mca"):
            for payload in chunk_payloads(mca.read_bytes()):
                total += 1
                if has_terrain(payload):
                    terrain += 1
    return terrain, total


def is_void_overworld(level: Path) -> bool:
    """True when region files exist and only a small share of chunks have terrain."""
    terrain, total = terrain_share(level)
    if total == 0:
        return False
    return terrain / total < MIN_TERRAIN_SHARE


def migrate_void_overworld(level: Path) -> bool:
    """Delete void overworld chunks. Returns True when a migration ran."""
    if not is_void_overworld(level):
        return False
    for folder in overworld_dirs(level):
        for name in ("region", "entities", "poi"):
            path = folder / name
            if path.is_dir():
                shutil.rmtree(path)
        world_yml = folder / "paper-world.yml"
        if world_yml.is_file() and "MinecraftInfinite" in world_yml.read_text(encoding="utf-8", errors="replace"):
            lines = [
                line
                for line in world_yml.read_text(encoding="utf-8", errors="replace").splitlines()
                if "MinecraftInfinite" not in line
            ]
            world_yml.write_text("\n".join(lines) + "\n", encoding="utf-8")
    return True
