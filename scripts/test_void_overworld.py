"""Synthetic region files for the void-overworld migration."""
from __future__ import annotations

import unittest
import zlib
from pathlib import Path
import tempfile

from void_overworld import has_terrain, is_void_overworld, migrate_void_overworld


def mca_with_many(payloads: list[bytes]) -> bytes:
    header = bytearray(8192)
    sectors = []
    next_sector = 2
    for index, payload in enumerate(payloads):
        compressed = zlib.compress(payload)
        body = (1 + len(compressed)).to_bytes(4, "big") + bytes([2]) + compressed
        count = max(1, (len(body) + 4095) // 4096)
        sectors.append(body + bytes(count * 4096 - len(body)))
        header[index * 4 : index * 4 + 4] = ((next_sector << 8) | count).to_bytes(4, "big")
        next_sector += count
    return bytes(header) + b"".join(sectors)


def mca_with(payload: bytes) -> bytes:
    return mca_with_many([payload])


class VoidOverworldTest(unittest.TestCase):
    def test_stone_is_terrain(self):
        self.assertTrue(has_terrain(b"blocks minecraft:stone more"))
        self.assertFalse(has_terrain(b"minecraft:air minecraft:light_gray_concrete"))

    def test_void_region_is_removed_and_players_stay(self):
        with tempfile.TemporaryDirectory() as tmp:
            level = Path(tmp)
            region = level / "dimensions" / "minecraft" / "overworld" / "region"
            region.mkdir(parents=True)
            (region / "r.0.0.mca").write_bytes(mca_with(b"minecraft:air"))
            players = level / "players" / "data"
            players.mkdir(parents=True)
            (players / "someone.dat").write_bytes(b"keep")
            nether = level / "dimensions" / "minecraft" / "the_nether" / "region"
            nether.mkdir(parents=True)
            (nether / "r.0.0.mca").write_bytes(b"nether-chunks")

            self.assertTrue(is_void_overworld(level))
            self.assertTrue(migrate_void_overworld(level))
            self.assertFalse((region / "r.0.0.mca").exists())
            self.assertEqual((players / "someone.dat").read_bytes(), b"keep")
            self.assertTrue((nether / "r.0.0.mca").exists())
            self.assertFalse(is_void_overworld(level))

    def test_one_stone_chunk_among_void_is_still_void(self):
        with tempfile.TemporaryDirectory() as tmp:
            level = Path(tmp)
            region = level / "dimensions" / "minecraft" / "overworld" / "region"
            region.mkdir(parents=True)
            payloads = [b"minecraft:stone"] + [b"minecraft:air"] * 7
            (region / "r.0.0.mca").write_bytes(mca_with_many(payloads))
            self.assertTrue(is_void_overworld(level))

    def test_real_terrain_is_kept(self):
        with tempfile.TemporaryDirectory() as tmp:
            level = Path(tmp)
            region = level / "dimensions" / "minecraft" / "overworld" / "region"
            region.mkdir(parents=True)
            payloads = [b"minecraft:stone minecraft:dirt"] * 4 + [b"minecraft:air"] * 4
            (region / "r.0.0.mca").write_bytes(mca_with_many(payloads))
            self.assertFalse(is_void_overworld(level))
            self.assertFalse(migrate_void_overworld(level))
            self.assertTrue((region / "r.0.0.mca").exists())


if __name__ == "__main__":
    unittest.main()
