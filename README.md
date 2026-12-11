<div align="center">

<img src="docs/logo.png" alt="SkyNet" width="128">

# SkyNet

<img alt="Minecraft" src="https://img.shields.io/badge/Minecraft-26.2-62B47A">
<img alt="Fabric" src="https://img.shields.io/badge/Loader-Fabric%20%E2%89%A5%200.19.5-DBD0B4">
<img alt="Java" src="https://img.shields.io/badge/Java-25-E76F00">
<img alt="Version" src="https://img.shields.io/badge/Version-5.0.92-5865F2">

Hypixel SkyBlock mod for Minecraft 26.2: Slayer, Dungeons, Mining, Farming, Fishing and more in one jar.

[![Download](https://img.shields.io/badge/Download-SkyNet--5.0.92.jar-5865F2?style=for-the-badge&logo=github)](https://github.com/GamerofSteel/Skynet/raw/main/download/SkyNet-5.0.92.jar)

</div>

## Installation

1. Install the [Fabric Loader](https://fabricmc.net/use/installer/) (≥ 0.19.5) for Minecraft 26.2.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) into your `mods` folder.
3. [Download `SkyNet-5.0.92.jar`](https://github.com/GamerofSteel/Skynet/raw/main/download/SkyNet-5.0.92.jar) and put it into your `mods` folder. Skyblocker is already included.

> [!NOTE]
> Never keep two SkyNet jars in `mods` at the same time. Shared party drops need the same version for the whole party.

## Features

<details>
<summary><b>Slayer</b></summary>

- Boss highlight, boss HP bar, minibosses with beacon beam
- Quest box: income per drop (after tax), quest cost from your purse, profit
- Standard drops from `[Sacks]` messages
- Session chart with coins/h, bosses/h and XP/h
- RNG drop spin (cards, wheel, plinko) with a big reveal per slayer
- "?" bait in the spin only for PRAY TO RNGESUS and GOLDEN DROP
- RNG meter per slayer (never mixed up with Experimentation Table or Dungeons)
- Party sync: everyone sees the same roll
- **Sven T5 solver:** beam to the right chief, danger circle, phase hints
- **Voidgloom solver:** beacon countdown, Nukekubi heads, hitshield and laser phase
- **Special Zealot tracker:** kills since the last special, chance, zealots/h

</details>

<details>
<summary><b>Dungeons</b></summary>

- Solvers, map, score
- Dungeon gambling with ranks from the loot tables (F1–F7, M1–M7)
- Floor cinematic with its own drop scene per floor
- Drop list

</details>

<details>
<summary><b>Fishing</b></summary>

- 60 sea creatures with catch message, rarity and area
- Double Hook, "catches since", bobber sound on "!!!"
- Beam to rare mobs
- **Totem-style drop animations** with original SkyBlock textures, played in the world around you. Every rare creature has its own:
  - Wiki Tiki: tower of the three original Tiki totems
  - Titanoboa: burrows through the blocks, then in a spyglass scope
  - Great White Shark: fin follows the terrain (prefers water within 4 blocks), leaps over steps, then bites
  - Lord Jawbus: ground breaks open, evoker fangs
  - Thunder: lightning storm · Ragnarok: meteor impact
  - Alligator: death roll · Plhlegblast: lava geyser · Fiery Scuttler: scuttles and burrows
  - Grim Reaper: scythe · Phantom Fisher: haunting teleports
  - Blue Ringed Octopus: ink splash · Water Hydra: three heads
  - Sea Emperor: tide · Yeti: ice block · Reindrake: dive from the sky
  - Everything else: 3D reel
- Sea creature catalog with a test button per animation

</details>

<details>
<summary><b>Mining</b></summary>

- Coins/h, gems/h, powder/h, top items
- Corpse loot with key cost and lifetime table

</details>

<details>
<summary><b>Farming</b></summary>

- Crops/h, coins/h
- Pests: beam, line and title
- Pest map of all 24 plots

</details>

<details>
<summary><b>Money methods</b></summary>

- Your own methods or presets (Red Sand, Gemstones, Mithril, Glacite …)
- Counts sacks and inventory, compact tiers automatically, auto start
- HUD with coins/h and items/h, alerts per method

</details>

<details>
<summary><b>Experiments</b></summary>

- Chronomatron, Ultrasequencer, Superpairs (never clicks for you)

</details>

<details>
<summary><b>More</b></summary>

- Crystal Hollows, Diana burrows, music player
- SkyNet Settings: every key, module and option in one place, with search
- Unified menus with module tabs
- Join animation: the SkyBlock island as a real 3D scene

</details>

All features on one page: [FEATURES.md](FEATURES.md) · Changes: [CHANGELOG.md](CHANGELOG.md)

## Commands & keys

| Command / key | Action |
|---|---|
| `Right Shift`, `/sns` | SkyNet Settings (keys, modules, all options) |
| `O` | Main menu |
| `N` | Slayer menu |
| `J` | Dungeon drops |
| `K` | Crystal Hollows |
| `U` | Music player |
| `M`, `/mm` | Money methods |
| `/skynetmi`, `/skynetfa`, `/skynetfi`, `/skynetex` | Mining, Farming, Fishing, Experiments |
| `/skynetfi slot <mob>` | Test a fishing drop animation |

Every key can be rebound in SkyNet Settings.

## Contributing

Report bugs and ideas as an [issue](../../issues). For bugs, `logs/latest.log` helps a lot.

<details>
<summary>Building from source (developers only)</summary>

Needs JDK 25 on `PATH` and a Modrinth profile "Skynet" with Minecraft 26.2.

```powershell
.\build.ps1 -BaseJar <path>\SkyNet-5.0.44.jar -Version 5.0.92
```

Output: `build\SkyNet-<version>.jar`. The base jar provides the bundled dependencies and the classes in `src/decompiled-5.0.44`.

```
src/main/java            source code
src/main/resources       assets, fabric.mod.json, mixins
src/decompiled-5.0.44    remaining classes of the base version, read-only
tools/                   generators (item models, heads, join scene)
tests/                   logic tests without the game
download/                ready-to-use jar
```

</details>

## License

All Rights Reserved (see `fabric.mod.json`).
