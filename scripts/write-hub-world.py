#!/usr/bin/env python3
"""Paper 26.2 must create the seed-0 save itself.

A hand-written level.dat has no world_gen_settings.dat. Paper migrates the
old file, then hangs on startup (Overworld settings missing). Do not write
one. bukkit.yml sets world "0" to MinecraftInfinite:blank, so the hub stays
void after Paper creates the save.
"""
from __future__ import annotations

import sys


def main() -> None:
    print(
        "Not writing worlds/0/level.dat. Start the server and let Paper create data/0. "
        "The MinecraftInfinite:blank generator keeps that overworld void.",
        file=sys.stderr,
    )
    raise SystemExit(1)


if __name__ == "__main__":
    main()
