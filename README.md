# SkyNet

<p>
  <img alt="Minecraft" src="https://img.shields.io/badge/Minecraft-26.2-62B47A">
  <img alt="Fabric" src="https://img.shields.io/badge/Loader-Fabric%20%E2%89%A5%200.19.5-DBD0B4">
  <img alt="Java" src="https://img.shields.io/badge/Java-25-E76F00">
  <img alt="Version" src="https://img.shields.io/badge/Version-5.0.91-5865F2">
</p>

Hypixel-SkyBlock-Mod für Minecraft 26.2 (Fabric) – Slayer, Dungeons, Mining, Farming, Fishing und mehr in einer JAR.

## Installation

1. [Fabric Loader](https://fabricmc.net/use/installer/) (≥ 0.19.5) für Minecraft 26.2 installieren.
2. [Fabric API](https://modrinth.com/mod/fabric-api) in den `mods`-Ordner legen.
3. `SkyNet-<Version>.jar` in den `mods`-Ordner legen. Skyblocker ist bereits enthalten.

> Nie zwei SkyNet-JARs gleichzeitig im `mods`-Ordner. Für geteilte Party-Drops brauchen alle in der Party dieselbe Version.

## Features

<details>
<summary>Übersicht</summary>

- **Slayer:** Boss-HP-Leiste, Quest-Kasten mit Profit, Session-Chart, RNG-Drop-Spin mit Reveal, Party-Sync, Solver für Sven T5 und Voidgloom, Zealot-Tracker
- **Dungeons:** Solver, Karte, Score, Dungeon-Gambling, Drop-Liste, Floor-Kino
- **Fishing:** 60 Sea Creatures, „Fänge seit“, Drop-Animationen im Totem-Stil mit Original-Texturen
- **Mining / Farming:** Coins/h, Powder/h, Corpse-Loot, Pest-Strahlen, Plot-Karte
- **Money-Methoden:** Tracker für eigene Farm-Methoden mit HUD und Alerts
- **Experiments:** Chronomatron, Ultrasequencer, Superpairs
- **Allgemein:** Crystal Hollows, Diana, Musik-Player, zentrales Settings-Fenster, Join-Animation

</details>

Die vollständige Liste steht in [FEATURES.md](FEATURES.md).

## Befehle & Tasten

| Befehl / Taste | Funktion |
|---|---|
| `Rechts-Shift`, `/sns` | SkyNet Settings (Tasten, Module, alle Optionen) |
| `O` | Hauptmenü |
| `N` | Slayer-Menü |
| `J` | Dungeon-Drops |
| `K` | Crystal Hollows |
| `U` | Musik-Player |
| `M`, `/mm` | Money-Methoden |
| `/skynetmi`, `/skynetfa`, `/skynetfi`, `/skynetex` | Mining, Farming, Fishing, Experiments |
| `/skynetfi slot <Mob>` | Fishing-Drop-Animation testen |

Alle Tasten lassen sich in den SkyNet Settings umbelegen.

## Bauen

Voraussetzungen: JDK 25 im `PATH` und ein Modrinth-Profil „Skynet“ mit Minecraft 26.2 (liefert Minecraft und die Libraries).

```powershell
.\build.ps1 -BaseJar <Pfad>\SkyNet-5.0.44.jar -Version 5.0.91
```

Ergebnis: `build\SkyNet-<Version>.jar`. Die Basis-JAR liefert die gebündelten Abhängigkeiten (Skyblocker, Kotlin, Audio-Libs) und die Klassen aus `src/decompiled-5.0.44`.

## Projektstruktur

```
src/main/java            Quellcode (wird kompiliert)
src/main/resources       Assets, fabric.mod.json, Mixins
src/decompiled-5.0.44    übrige Klassen der Basis-Version, nur zum Lesen
tools/                   Generatoren (Item-Modelle, Join-Szene)
tests/                   Logik-Tests ohne Spiel
```

## Mitmachen

Fehler und Ideen bitte als [Issue](../../issues) melden. Bei Fehlern hilft `logs/latest.log`.

## Danksagung

- [Skyblocker](https://github.com/SkyblockerMod/Skyblocker) – gebündelt, u. a. für das NEU-Item-Repo
- [NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) – Item-Daten
- Hypixel – Original-Texturen aus dem offiziellen Server-Ressourcenpaket (werden zur Laufzeit genutzt, nicht mitgeliefert)
