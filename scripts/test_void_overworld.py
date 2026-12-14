"""Synthetic region files for the void-overworld migration."""
from __future__ import annotations

import unittest
import zlib
from pathlib import Path
import tempfile

from void_overworld import has_terrain, is_void_overworld, migrate_void_overworld


def mca_with(payload: bytes) -> bytes:
    compressed = zlib.compress(payload)
    # Length includes the compression-type byte.
    body = (1 + len(compressed)).to_bytes(4, "big") + bytes([2]) + compressed
    sector = body + bytes(4096 - len(body))
    header = bytearray(8192)
    # offset 2 sectors (header occupies 2), size 1 sector. entry = offset<<8 | size
    offset_sectors = 2
    header[0:4] = ((offset_sectors << 8) | 1).to_bytes(4, "big")
    return bytes(header) + sector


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

    def test_real_terrain_is_kept(self):
        with tempfile.TemporaryDirectory() as tmp:
            level = Path(tmp)
            region = level / "dimensions" / "minecraft" / "overworld" / "region"
            region.mkdir(parents=True)
            (region / "r.0.0.mca").write_bytes(mca_with(b"minecraft:stone minecraft:dirt"))
            self.assertFalse(is_void_overworld(level))
            self.assertFalse(migrate_void_overworld(level))
            self.assertTrue((region / "r.0.0.mca").exists())


if __name__ == "__main__":
    unittest.main()
