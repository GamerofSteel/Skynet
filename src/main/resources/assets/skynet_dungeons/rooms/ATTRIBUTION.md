# Room data attribution

The files in this folder (`rooms.bin`, `secrets.json`) are converted from the dungeon room data of
**Skyblocker** — https://github.com/SkyblockerMod/Skyblocker
(`src/main/resources/assets/skyblocker/dungeons/catacombs/`), licensed under the
**GNU Lesser General Public License v3.0** (see `LICENSE-Skyblocker.txt`).

Skyblocker states that many of the room secret waypoints and room `.skeleton` files are derived from
**DungeonRoomsMod** — https://github.com/Quantizr/DungeonRoomsMod — under the following terms:

```
Copyright 2021 Quantizr(_risk)
GPL-3.0 License <https://www.gnu.org/licenses/>
```

Changes made for SkyNet Dungeons: the `.skeleton` files (Java-serialized `int[]`) were re-encoded into one
zlib-compressed `rooms.bin` (same sorted integer values), and the per-room `.json` files were combined into
`secrets.json` without changing their contents. The converter is `tools/ConvertRooms.java` in the source folder.

`watertimes.json` (Water Board lever timings) is copied unchanged from Skyblocker
(`src/main/resources/assets/skyblocker/dungeons/watertimes.json`, LGPL-3.0). The puzzle solvers in SkyNet Dungeons
are an independent implementation; board positions follow the facts used by Skyblocker's solvers.

Quiz answers are not bundled: the mod downloads them at runtime from the public Skytils data repository
(https://github.com/Skytils/SkytilsMod-Data, `solvers/oruotrivia.json`, AGPL-3.0), like Skytils itself does.

These data files remain under their original licenses. They are not covered by the license of the rest of SkyNet Dungeons.
