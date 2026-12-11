<div align="center">

<img src="src/main/resources/assets/skynet/icon.png" alt="SkyNet" width="128">

# SkyNet

<img alt="Minecraft" src="https://img.shields.io/badge/Minecraft-26.2-62B47A">
<img alt="Fabric" src="https://img.shields.io/badge/Loader-Fabric%20%E2%89%A5%200.19.5-DBD0B4">
<img alt="Java" src="https://img.shields.io/badge/Java-25-E76F00">
<img alt="Version" src="https://img.shields.io/badge/Version-5.0.91-5865F2">

Hypixel-SkyBlock-Mod für Minecraft 26.2 – Slayer, Dungeons, Mining, Farming, Fishing und mehr in einer JAR.

</div>

## Installation

1. [Fabric Loader](https://fabricmc.net/use/installer/) (≥ 0.19.5) für Minecraft 26.2 installieren.
2. [Fabric API](https://modrinth.com/mod/fabric-api) in den `mods`-Ordner legen.
3. `SkyNet-<Version>.jar` in den `mods`-Ordner legen. Skyblocker ist bereits enthalten.

> [!NOTE]
> Nie zwei SkyNet-JARs gleichzeitig im `mods`-Ordner. Für geteilte Party-Drops braucht die ganze Party dieselbe Version.

## Features

<details>
<summary><b>Slayer</b></summary>

- Boss-Markierung, Boss-HP-Leiste oben mittig, Minibosse mit Strahl
- Quest-Kasten: Einnahmen je Drop (netto nach Steuern), Quest-Kosten aus der Purse, Profit
- Standard-Drops aus den `[Sacks]`-Meldungen
- Session-Chart mit Coins/h, Bosse/h und XP/h
- RNG-Drop-Spin (Karten, Rad, Plinko) mit großem Reveal je Slayer
- „?“-Köder im Spin nur bei PRAY TO RNGESUS und GOLDEN DROP
- Party-Sync: alle sehen denselben Roll
- **Sven-T5-Solver:** Strahl zum richtigen Chief, Gefahrenkreis, Phasen-Anweisungen
- **Voidgloom-Solver:** Beacon-Countdown, Nukekubi-Köpfe, Hitshield- und Laser-Phase
- **Special-Zealot-Tracker:** Kills seit dem letzten Special, Chance, Zealots/h

</details>

<details>
<summary><b>Dungeons</b></summary>

- Solver, Karte, Score
- Dungeon-Gambling mit Rängen aus den Loot-Tabellen (F1–F7, M1–M7)
- Floor-Kino mit eigener Drop-Szene je Floor
- Drop-Liste

</details>

<details>
<summary><b>Fishing</b></summary>

- 60 Sea Creatures mit Fang-Text, Seltenheit und Gebiet
- Double Hook, „Fänge seit“, Bobber-Ton bei „!!!“
- Strahl zu seltenen Mobs
- **Drop-Animationen im Totem-Stil** mit Original-SkyBlock-Texturen und Szenen in der Welt um dich:
  - Wiki Tiki: Turm aus drei Original-Tiki-Totems
  - Titanoboa: gräbt sich durch die Blöcke, dann im Zielfernrohr
  - Hai: Flosse zieht durch den Boden und springt dich an
  - Jawbus & Co.: Boden bricht auf, Evoker-Kiefer
  - Gewitter, Sense, Flut, Eisblock; sonst eine 3D-Walze
- Sea-Creature-Katalog mit Test-Knopf je Animation

</details>

<details>
<summary><b>Mining</b></summary>

- Coins/h, Gems/h, Powder/h, Top-Items
- Corpse-Loot mit Schlüssel-Kosten und Lebenszeit-Tabelle

</details>

<details>
<summary><b>Farming</b></summary>

- Crops/h, Coins/h
- Pests: Strahl, Linie und Titel
- Pest-Karte aller 24 Plots

</details>

<details>
<summary><b>Money-Methoden</b></summary>

- Eigene Methoden oder Presets (Red Sand, Gemstones, Mithril, Glacite …)
- Zählt Sacks und Inventar, Compact-Stufen automatisch, Auto-Start
- HUD mit Coins/h und Items/h, Alerts je Methode

</details>

<details>
<summary><b>Experiments</b></summary>

- Chronomatron, Ultrasequencer, Superpairs (klickt nie selbst)

</details>

<details>
<summary><b>Weitere</b></summary>

- Crystal Hollows, Diana-Burrows, Musik-Player
- SkyNet Settings: alle Tasten, Module und Optionen an einem Ort, mit Suche
- Einheitliche Menüs mit Modul-Tabs
- Join-Animation: die SkyBlock-Insel als echte 3D-Szene

</details>

Alle Features auf einer Seite: [FEATURES.md](FEATURES.md) · Änderungen: [CHANGELOG.md](CHANGELOG.md)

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

<details>
<summary>Projektstruktur</summary>

```
src/main/java            Quellcode (wird kompiliert)
src/main/resources       Assets, fabric.mod.json, Mixins
src/decompiled-5.0.44    übrige Klassen der Basis-Version, nur zum Lesen
tools/                   Generatoren (Item-Modelle, Join-Szene)
tests/                   Logik-Tests ohne Spiel
```

</details>

## Mitmachen

Fehler und Ideen bitte als [Issue](../../issues) melden. Bei Fehlern hilft `logs/latest.log`.

## Danksagung

- [Skyblocker](https://github.com/SkyblockerMod/Skyblocker) – gebündelt, u. a. für das NEU-Item-Repo
- [NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) – Item-Daten
- Hypixel – Original-Texturen aus dem offiziellen Server-Ressourcenpaket (werden zur Laufzeit genutzt, nicht mitgeliefert)

## Lizenz

All Rights Reserved (siehe `fabric.mod.json`).
