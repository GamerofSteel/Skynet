# SkyNet – Hypixel-SkyBlock-Mod (Fabric, MC 26.2, Java 25)

## Repo-Aufbau
- `src/main/java` – aktueller Quellcode (wird kompiliert).
- `src/decompiled-5.0.44` – restliche Klassen, aus 5.0.44 dekompiliert (Vineflower), nur zum Lesen. Beim Build kommen sie aus der Basis-JAR.
- `src/main/resources` – Ressourcen, `fabric.mod.json`, Mixins.
- `tools/` – Offline-Generatoren (Modelle, Join-Szene). `tests/` – Mini-Tests.

## Bauen
JDK 25 im PATH, Modrinth-Profil „Skynet“ (für Minecraft und die Libraries):
```powershell
.\build.ps1 -BaseJar <Pfad>\SkyNet-5.0.44.jar -Version 5.0.90
```
Ergebnis: `build\SkyNet-<Version>.jar`. Die gebündelten JARs (Skyblocker, Kotlin usw.) kommen aus der Basis-JAR und sind nicht im Repo.

---
# SkyNet – Projektordner (Claude)

Fabric-Client-Mod für Hypixel SkyBlock · MC **26.2** · Loader ≥ 0.19.5 · Java 25 · eine JAR. Immer nach Skill `skyblock-mod-dev` arbeiten. Diese Datei ersetzt Code-Erkundung: erst hier nachschauen, dann gezielt greppen.

## Stand
- **`SkyNet-5.0.90.jar` = aktuell und installiert** (alte JARs in `mods-backup`). Ältere JARs = Historie. (alte JARs in `mods-backup`). Ältere JARs = Historie.
- **`patch-5.0.90/`** (+ `resources/` Mixin-JSON + `fabric.mod.json`, `assets/` Lang-Dateien) (inkl. `tests/`) = alle gegenüber 5.0.44 geänderten/neuen Quellen (+ Fragment-Icons). Ältere `patch-*` sind darin enthalten.
- `claude-setup/` = Skill + globale `CLAUDE.md` für den anderen PC (`%USERPROFILE%\.claude\`).
- Installieren: JAR nach `%APPDATA%\ModrinthApp\profiles\Skynet\mods`, alte `SkyNet-<ver>.jar` nach `mods-backup` (**nicht** `skynet-voice-*.jar`, das ist eine eigene Mod). Nie zwei SkyNet-JARs gleichzeitig. Alle in der Party brauchen dieselbe Version.
- ⚠ Echter Quellcode liegt auf dem anderen PC, hier wird aus der dekompilierten 5.0.44 gebaut. Änderungen dort **von Hand** nachziehen.

## Architektur
Module mit eigenem `*Client`, abschaltbar in `config/skynet-modules.json`.

| Paket | Inhalt | Config |
|---|---|---|
| `net.skynet` | Hauptmenü (O), Preise (`Data` = Bazaar-`sellPrice`/LBIN, Fallback `common/Prices`), Profile, Alarme | `skynet.json` |
| `slayer` | Boss-Markierung `Entities`, Quest/Kosten `Slayer`, Drops+Roll `Drops`/`SpinScreen`/`RevealScreen`, HUD `Hud`+`BossBar`, Profit `Profit`, Menü (N), Fragments, MF Forge | `skynet-slayer.json` |
| `dungeons` | Solver, Karte, Score, Gambling `Gamble`/`DungeonSpin`, Drop-Liste (J) | `skynet-dungeons.json` |
| `hollows` / `diana` / `music` | Crystal Hollows (K) / Burrows / Player (U) | je eigene |
| `money` | Money-Methoden: `Tracker` (Sacks + Inventar), Menü `MoneyScreen` (`/skynetmm`, `/mm`, M), HUD `MoneyHud` | `skynet-money.json` |
| `mining` / `farming` / `fishing` | Overlays (`HudBox`), Pests, Sea Creatures + Slot (`FishSlot`) | `skynet-mining/-farming/-fishing.json` |
| `experiments` | Solver Chronomatron/Ultrasequencer/Superpairs | `skynet-experiments.json` |
| `gui.SkyNetSettings` | Zentrales Settings-Fenster (Rechts-Shift, `/sns`): Keybinds, Module, alle Optionen per Reflection, Suche | – |
| `common` | Icons (`ItemTex`), `Party`, `Prices`, `JsonFile`, neu: `World` (Sidebar/Tab/Area/Namensschilder), `Chat.isPlayer`, `ItemSession` (Sacks+Inventar je Bereich), `HudBox`/`HudMoveScreen`, `JsonCfg`, `Slots`, `Fx` | – |

- **Slayer-Chat** (`SlayerClient` GAME): `Party.onChat` → `Slayer.onChat` → `Drops.onChat` → `Profit.onChat` (Sacks).
- **Party-Sync:** `pc [SkyNet] RNG Drop: <Item> (<Slayer>) R<rang> #seed-mode-tease-sec-myst-reveal`, Roll deterministisch.
- **Regeln:** Handler immer in `Safe.run`. Speichern nur über `JsonFile.write` (atomar), Slayer-Config über `Config.save()` (gebündelt, max. alle 3 s). Chat-Erkennung schließt Spieler-/Party-/Guild-/Privat-Chat und Handel aus.

## Änderungen ab 5.0.44 (zum Nachziehen)
- **45:** Party-Roll als Mini-Fenster mit Reveal; Dye-Erkennung (`Drops.DYE_*`); Sven-Icons (`WebIcons.isPlaceholder`); toleranter Sync (5–11 Felder); Dyes oben.
- **46:** `Fragments` (Alert, eigene Liste, Profit); Matcha-Textur; MF Forge neu (`MfForge`, Debug `config/skynet/mf-forge-debug.txt`).
- **47:** Stabilität: `common/JsonFile` (atomar, `.broken-<Zeit>`-Backup), null-Reparatur der Config, `Safe.run` überall, gebündeltes Speichern, HUD-Cache, God Potion, Consumables per Klick abhaken. Cocoon: alle Drops bis zur nächsten Quest im Mini-Fenster (`Slayer.cocoonActive`).
- **48–51:** Dungeon Gambling (`Gamble`, Ränge aus Loot-Tabellen `FLOORS`/`MASTER`, `minRank`), Floor-Kino F1–F7 mit eigener Drop-Aktion (`RevealScreen.floorAct`, `Floors`), Drop-Liste (`DropsScreen`).
- **52:** Kiste auch über den Öffnen-Knopf erkannt; `/skynetd gamble debug`.
- **53:** `Party.onChat` prüft zeilenweise (Hypixel-Rahmen-Meldungen); Party-Drops beim Empfänger ungefiltert.
- **54:** `BossBar` oben mittig: Boss-HP aus dem Namensschild (Max = erster Wert ≤ 3 s nach Spawn, sonst `BossBar.MAX`), sonst Quest-Fortschritt. Schalter N → HUD → „Boss-Leiste oben“.
- **55: Profit überarbeitet** (`Profit.java`):
  - Quest-Kasten: Einnahmen **je Drop** (Anzahl, Coins, Anteil-Balken, Top 5 + Rest), dann Ausgaben und Profit. Das Stats-Panel rechts zeigt weiter nur die Anzahl, dadurch keine Doppelung.
  - Fixes: Mengen „2x …“ zählen jetzt (`Drop.count`, `Drops.amount`). Einnahmen sind **netto** (Bazaar −1,25 %, AH 1/2/2,5 % + 1 % ab 1 M). Fehlgeschlagene Quests zählen als Ausgabe (`Config.failedCost`). Ein Kill ohne gesehenen Quest-Start gilt nicht mehr als gratis.
  - Neu: Rang-0-Drops (Wolf Tooth, Revenant Flesh, Tarantula Web, Null Sphere, Derelict Ashe) aus dem Hover der `[Sacks]`-Meldung (`Config.common`). Debug: `/skynets sacks`.

- **56:** `Session` (neu): Profit-Verlauf der Sitzung als Chart-Panel unter dem Quest-Kasten (`Hud.drawChart`, Row-Typ 7), dazu Coins/h, Ø pro Boss, Bosse/h, Slayer-XP/h. Nur aktive Zeit zählt (`Slayer.idle`). Reset: `/skynets session`. Schalter N → HUD → „Session-Chart“.
- **57:**
  - **Preise:** `Profit.unit` = Bazaar live Sell-Offer (`quick_status.buyPrice`) −1,25 %, sonst eingefrorener Wert mit AH-Steuer. Shard-IDs in `Profit.BZ_ID` (Paragon → `SHARD_PARAGON`, war 1,7 M statt 1,2 M; Primordial, Packmaster, Burningsoul).
  - **Session ereignisbasiert:** `Session.add` bei Drop, Fragment, Sack-Drop (+) und Kill/fehlgeschlagener Quest (−). Vorher Differenz der Gesamtsumme, die durch Preisschwankungen und spät geladene Preise sprang.
  - **Boss-HP:** `Entities`: Rang-Präfix im „Spawned by“ entfernt, Toleranz größer, im Kampf Fallback auf den nächsten Boss des Slayers ohne fremden Besitzer. Debug `/skynets boss`.
  - **Quest-Kasten:** Mit Boss-Leiste keine HP-, Fortschritts- und XP-Zeilen mehr. Drops immer „Nx“, Summen unter der Liste.
  - **`Deco`:** Slayer-Deko pro Typ (Zombieköpfe, Netz + Spinne, Krallen + Pfoten, Enderaugen, Flammen, Blut). Schalter „Slayer-Deko“.
- **58:** Profit-Sprünge: Ausgaben als laufende Summe `Config.spentTotal` (alte Hochrechnung über die 500er-Kill-Liste sprang um Millionen). Bazaar-Preise stabil (`Profit.stable`: max. alle 10 min, gleitend, fehlendes Sell-Offer ignoriert).
- **59:** `Deco` neu: 3–9 Figuren je Slayer (Zombie, Spinne am Faden, Wolf, Enderman, Blaze, Fledermaus) fest-zufällig am Rand verteilt (`Deco.spots`, halb über den Rand, ≥ 14 px Abstand). Leuchtende Schleim-/Bluttropfen mit Glow (`drips`), Flammen mit Hof. Riftstalker-Icon `REDSTONE`.
- **60:** Revenant ohne Köpfe, dafür Schleimschicht unter dem Rand mit wachsenden Kugeltropfen (`Deco.goo`/`blob`, auch Riftstalker in Rot). Figuren der anderen Slayer: 2–5, nur oben/seitlich, ≥ 24 px Abstand.
- **61:** Drop-Reveal pro Slayer (`SlayerFx`): Beschwörungsszene (Zombiehände/Giftblasen, Netz + Spinnen, Mond + Wolfsaugen + Krallenhiebe, Void-Riss + Beacons + Glitch, Lavarisse + Feuersäulen, Blutregen + Herzschlag + Fledermäuse), eigene Aufdeck-Explosion und Sounds je Slayer. Item fliegt aus der Karte und dreht sich als 3D-Körper mit Partikel-Orbit (`RevealScreen.showItem`). Test: `/skynets spin <slayer>`.
- **62:** Slayer-Reveal neu (`RevealScreen.neo`, Dungeons unverändert). Ohne Sternschnuppe, Kiste und Klopfen. Ablauf: Arena → Boss steigt auf → Relikt-Kristall mit Lichtsäule (`relic`) → Hinweis-Panels links (Slayer, Sterne mit Seltenheitsfarbe, Wert-Spanne; `clues`) → Upgrade-Ladung zur nächsten Seltenheit als neues Bait (`chargeBar`: Gold gelingt, sonst bricht sie kurz vorm Ziel) → Boss zerbirst → Hero-Shot (`hero`: Lichtstrahlen, Sockel, Spiegelung). `Item3D`: echtes 3D-Item (Pixel-Extrusion mit Seitenwänden, Licht, Randlicht; Köpfe als Skin-Würfel mit Hut). Wird nie unsichtbar. Mesh getestet (`tests/i3`).
- **63:** Durchsichtiges 3D-Item gefixt: GPU verwirft gespiegelte Dreiecke (Rückseite, halbe Seitenwände, Spiegelung, flacher Fallback). `Item3D.fillN/texN` erzwingen positive Windung, Rückseite mit gespiegeltem u (`blit` mit negativem uWidth). `SpinTest`: Software-Rasterizer mit GPU-Culling, 3840 Spins (Schwert + Kopf, alle Winkel, Spiegelung) gegen echte Silhouette: 0 Fehler. Krasser: Slayer-Finale hinter dem Item (`SlayerFx.hero`: Schleim/Schädel, Netz + Spinnen, Mond + Krallen, Void-Portal, Feuertornado, Blutmond + Herzschlag), Lens-Flare, anamorpher Lichtstreifen, chromatische Ringe, Streifen bei jedem Stern, Speed-Lines während der Ladung.
- **64:** Wert-Panel aus den Hinweisen entfernt (verriet Golden/RNGesus). Wert nur noch nach dem Reveal (`price`). Ladung startet direkt nach den Sternen.
- **65:** Spoiler-Schutz: Ein eigener Spin-Drop bleibt verdeckt, bis der Reveal fertig ist (`Drops.VEILED`/`unveil` im Tick; Freigabe, sobald keine Queue, kein Cinematic und kein Mini-Fenster mehr läuft). Bis dahin fehlt er in Session-Chart/Profit, HUD-Einnahmen, Drop-Liste und „Letzter Drop“. In die Config wird er trotzdem sofort gespeichert.
- **66:** `Deco` ohne Figuren und Köpfe bei allen Slayern. Neu bei Sven: Krallenrisse über der rechten oberen Ecke (alle 7 s ein frischer Hieb mit Aufblitzen) und eine Pfotenspur über dem oberen Rand. **Sven-T5-Solver** (`SvenSolver`, `mixin/EntityGlowMixin`, Config `svenSolver`): Hypixel markiert den besetzten Alpha Chief nicht, man erkennt ihn nur am Verhalten. Deshalb gibt es Punkte je Wolf, die mit der Zeit zerfallen:
  - Teleport > 4 Blöcke = Explosive
  - Sprünge und +35 % Tempo = Warrior
  - Projektilsalven am Wolf = Ranger
  - Evoker-Fangs = Howling
  
  Der Spitzenreiter leuchtet grün, dazu kommt ein HUD-Hinweis über dem Fadenkreuz. Ab ≤ 20 M HP (Polterage) gibt es keine Besessenheit mehr, dann erscheint „Boss direkt schlagen“. `/skynets sven` zeigt Debug je Wolf (Score, Name, Flags), `/skynets sven toggle` schaltet den Solver an und aus. **Heuristik, im Spiel noch nicht getestet:** Schwellen und Chief-Namensschilder per `/skynets sven` prüfen.
- **67:** Fix für 66: Im JAR fehlte `Deco$1`, deshalb gab es jede Frame einen Fehler. Das Slayer-HUD (Profit-Teil) fehlte, und der verschobene Pose-Stack hat Skynet Music verzerrt. `Deco.draw` ist jetzt per try abgesichert. Build-Check: alle `out`-Klassen müssen im JAR sein.
  - T5-Boss heißt im Spiel „Packmaster Soul“, die Minibosse „Primal Soul“ und „Follower Soul“ (in `SlayerType` ergänzt).
  - Solver-Kandidaten: alle Wölfe sowie Mobs mit Soul/Chief/Typ im Namen, ohne Restless Spirit und Poltergeist.
  - Stärkstes Signal: Der Boss wird unsichtbar oder verschwindet neben einer Seele.
  - Die Zielseele bekommt Glow, eine grüne Partikelsäule und einen roten Ring mit 5 Blöcken Schadensradius.
  - Mitschnitt jede Sekunde nach `config/skynet/sven-log.txt`.
- **68:** Sven-Solver deterministisch, belegt durch den Mitschnitt. Wenn der Boss in eine Seele fährt, wird er unsichtbar und steht ≤ 0,1 Blöcke auf dem besetzten Chief.
  - Chiefs = Wölfe unter dem nächsten Schild „☠ Warrior/Ranger/Howling/Explosive Wolf“.
  - Ziel = sichtbarer Chief am unsichtbaren Wolf unter dem Schild „Packmaster Soul“.
  - Anzeige mit Vanilla-Gizmos (`mc.collectPerTickGizmos()`, Zeichnen im Client-Tick, `setAlwaysOnTop`):
    - roter Pfeilstrahl vom Spieler zum Ziel
    - grüne Lichtsäule, Box und Bodenkreis
    - roter Gefahrenkreis mit 5 Blöcken
    - „▼ DIESEN TÖTEN ▼“ über dem Ziel
    - andere Chiefs mit roter Box und „✖ NICHT TÖTEN“
    - Evoker-Fangs als rote Felder
  - HUD: Anweisung je Phase (Boss schlagen / grünen X-Wolf töten / Phase 3) und ein Tipp je Chief-Typ.
  - Heuristik-Scores und Partikel sind raus, Glow bleibt.
  - Gizmos laufen im Spiel (5.0.68 bestätigt).
- **69:** Mod komplett auf Englisch: `de()` in `common`/`dungeons`/`hollows`/`music`-`Theme` und `Fmt` liefert immer `false`. Einzelne deutsche Literale wurden ersetzt.
  - Miniboss-Strahl (`Markers`) ist aus, solange der eigene Boss lebt.
  - Sven-Solver-Fixes laut Mitschnitt:
    - Boss = Wolf unter dem Schild „Packmaster Soul“, ein unsichtbarer wird bevorzugt.
    - Chief-Typ nur aus Chief-Schildern bestimmt, fremde Chiefs („X's SLAYER BOSS“) werden ignoriert.
    - In Phase 1 (schlagbar, „Vulnerable (Ns)“-Schild) und Phase 3 (≤ 20 M) zeigt der Strahl auf den Boss.
    - Phase 4 „Boss is hiding“: Dematerialisierung, auch die Chiefs sind unsichtbar.
- **70:** Sven-Ränge (`SlayerType`): Overflux Capacitor wird Crazy Rare (3), Soul of the Omega wird Golden. `Drops.repairHistory` gleicht gespeicherte Ränge jetzt in beide Richtungen an, auch nach unten.
- **71:** Quest-Kosten (`Slayer.trackPurse`):
  - Exakt aus dem Scoreboard-Delta „Purse: X (-91,200)“.
  - Sonst größter Abfall von 5 s vor bis 8 s nach „QUEST STARTED“. Vorher galt eine Quest als gratis, wenn die Purse schon vor der Meldung sank.
  - Plausibel sind 30–105 % irgendeiner Stufe. Der gelernte Rabatt (`Config.costFactor`, z. B. 0,912 oder 0,5 bei Aatrox) gilt für alle Rückfallwerte.
  - Standard-Drops: Das [Sacks]-Muster ist toleranter. Rohmeldungen gehen nach `config/skynet/sacks-log.txt` (max. 40 je Start), weil `common.SVEN` bisher leer blieb. Format im Spiel prüfen.
- **72:** Standard-Drops werden jetzt wirklich gezählt. `Profit.onChat` nutzt pro Hover-Zeile `Theme.strip` statt `Theme.clean`. `clean` entfernte das „+“ (Mathe-Symbol), deshalb traf das Muster nie und `common.*` blieb leer. Das Hover-Format „Added items: / +98 Wolf Tooth (Slayer Sack)“ ist per `sacks-log.txt` bestätigt.
- **73:** Neue Features:
  - **Voidgloom-Solver** (`VoidSolver`, alle Tiers, `/skynets void [toggle]`):
    - Beacon im Boss-Block heißt „BEACON INCOMING“. Ein gelegter Beacon (Blockscan ±16) bekommt rote Box, Strahl, Pfeil und einen 5-s-Countdown „STAND ON IT“.
    - Nukekubi-Köpfe sind namenlose Kopf-Stands, die nach dem Boss erscheinen. Sie bekommen lila Boxen.
    - HUD zeigt Hitshield „N Hits“, Damage-Phase oder Laser-Phase (Boss sitzt).
    - Mitschnitt in `config/skynet/void-log.txt`. Im Spiel prüfen.
  - **Special-Zealot-Tracker** (`ZealotTracker`, sichtbar im End):
    - Anzeige: Kills seit dem letzten Special mit Balken (Schnitt 1/420), Chance bis jetzt, Zealots/h, Eyes/h, Session und Gesamt.
    - Specials (Endportal-Rahmen in der Hand) bekommen eine goldene Markierung.
    - Befehle: `/skynets zealot` zum Verschieben (Mausrad = Größe, R = Reset), `… toggle`, `… session`, `… since <n>`.
    - Einen echten Pity-Mechanismus gibt es auf Hypixel nicht, jeder Kill würfelt neu.
    - Ein Kill zählt bei eigenem Schlag (≤ 5 s) oder bei Tod im Umkreis von 12 Blöcken, wenn kein anderer Spieler näher steht. Ein Special zählt über die Chat-Meldung „A special Zealot has spawned nearby!“.
- **74:** Zealot-Erkennung wie in `Entities` (Slayer):
  - Als Namensschild zählt ein Armor Stand oder ein Text-Display mit „Zealot“. Das erfasst auch „Zealot Bruiser“.
  - Es darf bis 1,5 Blöcke seitlich und von −0,5 bis 4,5 Blöcke höher stehen. Gilt für jeden Mob, nicht nur Enderman.
  - Kein End-Zwang mehr: Der Tracker erscheint automatisch beim Schlagen oder Töten von Zealots und verschwindet 2 min nach dem letzten.
  - `/skynets zealot debug` zeigt die Namensschilder in der Nähe.
- **75:** Special Zealot:
  - Goldener Glow (`EntityGlowMixin`) und goldene Linie vom Fadenkreuz (`Markers.zealots`) wie bei Minibossen.
  - `Drops.handle` ignoriert ein „Summoning Eye“ in zwei Fällen: wenn in den letzten 3 min ein Special gespawnt oder zu sehen war, oder wenn gerade kein Voidgloom-Boss läuft. Dann gibt es kein Rad und keinen Slayer-Drop, nur die Hypixel-Meldung.
- **76:** Zealot-Fehlerkennung behoben (`ZealotTracker`):
  - Jedes Namensschild gehört nur noch zum nächsten Mob darunter. Ein Mob ist Zealot, wenn *sein* nächstes Schild „Zealot“ sagt.
  - Ausgeschlossen sind `Entities.targets` (Slayer-Bosse und -Minibosse, eigene und fremde) sowie Namen mit Voidgloom, Voidling oder Voidcrazed.
  - Die Zealot-Liste wird bei jedem Scan neu aufgebaut.
  - Markiert wird nur der eigene Special: der nächste Special beim Spieler, bis 6 s nach der eigenen Chat-Meldung. Specials anderer Spieler bleiben unmarkiert.
- **77:**
  - **3D-Drops wieder detailliert:**
    - Ursache: `ItemTex.make` setzt fehlende Hypixel-Modelle (ohne Ressourcenpaket) nicht mehr. Dadurch nahm `Item3D` die Textur des Vanilla-Grunditems.
    - Jetzt meldet `ItemTex.modelMissing` solche Items. Für sie lädt `Item3D` zuerst das echte Web-Bild (wartet bis 5 s) und nimmt erst danach Vanilla.
  - **Spin-Schwelle je Slayer:** `Config.minRankBy` mit `Config.minRank(type)`, genutzt in `Drops` beim Spin, beim Verdecken, beim Party-Teilen und beim Test. In den Settings unter „RNG-Spin“ → „Je Slayer“ gibt es eine Zeile pro Slayer: Global, RARE, VERY, CRAZY oder RNG.
  - **Settings:** Mehrere Bereiche können gleichzeitig offen sein (`OPEN`-Set). Die Bereiche haben Pixel-Icons statt Unicode-Zeichen, auch der Pfeil. Unter-Optionen bekommen eine Verbindungslinie statt „↳“. Neuer Bereich „Solver & Tracker“ (Sven, Voidgloom, Zealot und eine Taste zum Verschieben des Zealot-Fensters).
  - **Übersicht:** Slayer-Kopf mit Farbe und Status-Punkt, RNG Meter als Balken mit Item, Session-Kacheln (Profit, Coins/h, Bosse/h).
- **78:** Tierchen in `Deco`:
  - Es gibt genau eines, nur an der Oberkante. Es sitzt auf der Boss-Leiste (HP/XP), sonst auf dem Quest-Kasten (`barAt`).
  - **Spinne:** läuft zufällig hin und her, mit Pausen und Faden.
  - **Wolf:** schaut alle 8 s an einer zufälligen Stelle über die Kante, krallt sich mit den Pfoten fest und blickt links und rechts. Die Pfotenspur fällt weg, die Krallenrisse bleiben.
  - **Enderman:** teleportiert alle 2–5 s zwischen links, Mitte und rechts, mit Flackern und lila Partikeln.
  - **Vampir:** Ein Oberkiefer beißt alle 6,5 s in die Kante, danach laufen Blutspuren herunter.
- **79:** Neue Submod **SkyNet Money** (`net.skynet.money`, Entrypoint `MoneyClient`, Modul `money` in `Modules`/`SettingsPage`):
  - Bedienung: `/skynetmm` oder `/mm` oder Taste M öffnet das Menü. Weitere Befehle: `start <Name>`, `stop`, `reset`, `hud`.
  - **Methoden:** frei anlegen oder aus Presets (Red Sand, Gemstones, Mithril, Gravel & Flint, Glacite, Tungsten & Umber, Sand, Hard Stone, Mycelium, End Stone).
  - **Item-Muster:** Ein Teil des Namens zählt („Gemstone“ = alle Gemstones inkl. Pristine-Flawed), „=Name“ zählt exakt. Vorschläge kommen aus `ItemData.searchNames`.
  - **Zählen** (`Tracker`): „Added items“ aus den [Sacks]-Hovers und Zuwachs im Inventar (nur ohne offenes Menü). Kompaktieren im selben Schritt wird verrechnet. Coins kommen aus dem Bazaar-Preis (`Prices.value`). Die Zeit läuft nur, wenn in den letzten 90 s etwas reinkam.
  - **Auto-Erkennung:** Kommen 2× in 60 s Items einer gespeicherten Methode rein, startet sie automatisch.
  - **HUD:** transparentes Fenster mit Coins/h, Items/h, Session und Top-5-Items. Verschieben und Größe per „Move HUD“.
  - Lebenszeit-Werte pro Methode in `config/skynet-money.json`.
- **80:** Party nach Rejoin (`common.Party.tick`):
  - Vorher setzte ein Disconnect `in = false`. Hypixel meldet beim Rejoin nicht, dass man noch in der Party ist, deshalb wurden keine Drops mehr geteilt.
  - Jetzt bleibt der Zustand über den Disconnect erhalten (bis 30 min). 4 s nach dem Join fragt die Mod einmal still `/pl` ab.
  - Die Antwort („Party Members (…)“ oder „not currently in a party“) wird ausgeblendet (`ALLOW_GAME`) und setzt den Zustand.
- **81:** Money-Methoden:
  - `money.Compact`: Jedes Item bekommt automatisch alle Compact-Stufen als exakte Einträge, z. B. Red Sand → `=Enchanted Red Sand`, `=Enchanted Red Sand Cube`. Das gilt für Presets, neue Items und bestehende Methoden beim Öffnen. Es gibt feste Ketten, sonst wird „Enchanted X / X Block / X Cube / Refined X“ gesucht, wenn das Item existiert.
  - Sekündliche Anzeige: `Tracker.estCoins()/estItems()` zählen zwischen den gebündelten Sack-Meldungen weiter, höchstens für den üblichen Abstand zwischen zwei Meldungen. Dafür nehmen sie die Rate der letzten ~5 Bündel (`SNAP`). Session-Wert und /h laufen dadurch sichtbar mit. /h wird ab 20 s aktiver Zeit angezeigt. Bleibt das erwartete Bündel aus (> 1,5× Abstand), wird nichts mehr dazugeschätzt.
  - Doppelzählung behoben: Bisher wurden Items, die schon im Inventar gezählt waren, ein zweites Mal gezählt, sobald sie in den Sack kamen und die [Sacks]-Meldung erschien.
    - Ohne Menü wird ein Abgang ohne Zuwachs jetzt sofort abgezogen.
    - Nach einem Menü (z. B. Sack einlagern) werden die Abgänge in `DEPOSIT` gemerkt (120 s) und von der nächsten passenden [Sacks]-Meldung abgezogen.
- **82 (Slayer):**
  - 3D-Köpfe: `Item3D.drawHead` zeichnet die Hut-Schicht jetzt auch bei alten 64×32-Skins. Vorher fehlte sie, deshalb waren Shredded Sinew, Revenant Shard, Beheaded Horror, Sinful Dice, (High Class) Archfiend Dice und Guardian Lucky Block falsch.
    - Geprüft offline: Alle 109 Drops wurden mit dem echten Item3D-Code gerendert (`tests/i3/.../AllDrops.java`, Ergebnis `patch-5.0.82/drops-render-test.png`).
  - `SlayerType.coflIds`: Wiki-Fallback jetzt für alle Drops und zusätzlich als `.gif`. Ever Regenerating Heart gibt es nur als GIF.
  - Hotbar und Item-Name werden ausgeblendet, sobald ein Spin in der Warteschlange ist oder läuft (`Drops.spinSoon`, `replaceElement HOTBAR/HELD_ITEM_TOOLTIP`). Das HUD berechnet seine Zeilen nur 1× pro Sekunde (`MoneyHud.lines`-Cache).
  - `money.MoneyAlerts`: Alerts pro Methode, nur solange die Methode läuft. Sie zeigen einen großen Titel und spielen einen Ton. Auswahl: Ability ready, 60 s nichts gesammelt, Pet Level-up, Rare Drop, 2x Powder, Golden Goblin, Mineshaft, Inventar voll. Eigene Alerts lösen auf einen Chat-Text aus. Spieler- und Party-Chat wird ignoriert. Gespeichert in `Method.alerts`.

- **83: Großer Ausbau.**
  - **SkyNet Settings** (`gui/SkyNetSettings`, Taste Rechts-Shift, `/sns`, Knopf in Einstellungen): alle `key.skynet*`-Tasten umbelegen (Konflikt-Warnung, Reset, ✕, Maustasten ≥ 3), Module an/aus, alle Optionen aller Module automatisch aus `Config.D`/`Store.S` (bool, Zahlen nur mit Whitelist `RANGE`, float `*Scale`), Suche über alles, HUD-Positionen, Skyblocker-Seite.
  - **Mining** (`/skynetmi`): Coins/h, Gems/h, Powder/h (Tab „Mithril:/Gemstone:/Glacite:“-Delta), Top-Items, Corpse-Loot („X CORPSE LOOT!“ → „REWARDS“ → eingerückte Zeilen), Schlüssel-Kosten (Umber/Tungsten/Skeleton Key), Lebenszeit je Typ.
  - **Farming** (`/skynetfa`): Crops/h, Coins/h, Pests: Namensschild mit „ൠ“/Pest-Name → Strahl + Linie + Schild (`Markers.point`), Chat „Pest(s) … Plot - N“ → Titel; nicht geladene Pests → Strahl zur Plot-Mitte (`Farming.PLOTS`, 96er-Raster).
  - **Fishing** (`/skynetfi`, `slot <Mob>` zum Testen): 60 Sea Creatures (`SeaCreature`, Fang-Text, Seltenheit, Gebiet), Double Hook, „Fänge seit“, Bobber „!!!“-Ton, Strahl zu seltenen Mobs, Party-Share (aus). `FishSlot`: nicht blockierende Slot-Animation (3 Walzen, Mythic-Tease, Jackpot, Konfetti), `style` für spätere Animationen.
  - **Experiments** (`/skynetex`): Chronomatron (leuchtende Slots merken), Ultrasequencer (Stapelzahl = Reihenfolge), Superpairs (aufgedeckte Items merken, Paare grün). Klickt nie selbst.
  - **Weniger Skyblocker:** Corleone + Key Guardian jetzt selbst erkannt (`Hollows.NPCS`). Skyblocker bleibt gebündelt und optional (Bridge, Networth).
  - Tests: `tests/skills` (Chat-Filter, alle Fang-Texte eindeutig, Corpse-Parser, Plots, Pests, Settings-Felder) – alle grün.

- **84:** Mystery-Modus gilt für **jeden** Spin, nicht mehr erst ab Rang 4: Ein fehlendes ? hat sonst „nur Crazy Rare“ verraten (`slayer.SpinScreen`, `Drops.makeSync`, `DungeonSpin`). Nach dem Roll wird immer aufgedeckt (`common.SpinScreen.unveil`). Join-Animation (`gui.SkyBlockJoin`) = Discord-Profilbild als Ebenen in `assets/skynet/textures/gui/join` (Himmel+Logo 2048 breit, Insel, 2 Mini-Inseln, `logo_hi` für den Glanz). Insel steigt auf und schwebt, Mini-Inseln schweben, Sterne/Mond/Wasserfall/Blätter/Münzen animiert, Glanz übers Logo. Ebenen-Schnitt: `join/JoinCut.java` im Scratchpad.

- **85:**
  - **Skill-Menüs** (`common/SkillScreen` + `mining/MiningScreen`, `farming/FarmingScreen`, `fishing/FishingScreen`). Tasten: Standard unbelegt (alle Buchstaben sind schon belegt, H/V/Z von Skyblocker), Belegen in den SkyNet Settings.
    - Aufbau: Live-Kacheln, Tabs zwischen den Skills und eine scrollbare Einstellungs-Spalte mit Tooltips.
    - Mining: Corpse-Tabelle über die Lebenszeit.
    - Farming: Pest-Karte mit allen 24 Plots (befallen blinkt rot).
    - Fishing: Sea-Creature-Katalog je Gebiet; ein Klick testet die Drop-Animation des Mobs.
  - **Neue Optionen:**
    - Mining: `topItems`, `showLastCorpse`, `hideIdle`, `corpseTitle`.
    - Farming: `topItems`, `pestSound`, `pestLine`, `hideIdle`.
    - Fishing: `slotSound`, `showSince`, `sinceMinRarity`, `topCreatures`, `showBobber`, `hideIdle`.
  - **Join-Animation:**
    - Beim Laden schlägt der Spieler den Zombie: Spitzhacke schwingt um die Hand, der Zombie blinkt rot, Krit-Zahlen erscheinen.
    - Fertig geladen: Todesstoß, der Zombie kippt um und verpufft, Münzen fliegen.
    - Alles echte 3D (`gui/IslandScene` = Szene ohne MC-Klassen, offline renderbar; `JoinIsland3D` zeichnet sie): Insel wie im Bild aus Vanilla-Texturen, Spieler (eigener Skin) + Zombie als Box-Modelle, Spitzhacke, Fluss/Wasserfall animiert. Puff = Partikel-Sprites. Danach Drehung, Ausblenden (ca. 3 s). Gemalte Bilder werden nicht mehr gezeichnet.
    - Sprites aus `join/Sprites.java`: `zombie`, `zombie_hurt`, `pick`, `island_nopick`, `island_base`.
  - **Reveal:**
    - Landet der Spin auf „?“, kommt immer der große Reveal, auch unter Rang 4.
    - Sterne: Es gibt immer 5 Slots. Der nächste Stern blinkt gold bis zum Urteil, nur bei Golden leuchtet er auf (`RevealScreen.stars`). Vorher verrieten 4 oder 5 Slots den Golden Drop.
## Bauen (ohne Gradle)
Werkzeuge in `%TEMP%\claude\s\236851195652\scratchpad`: `jdk` (Temurin 25), `src` (dekompiliert), `work` (= patch), `stage` (entpackte 5.0.44), `build.ps1`.
1. `build.ps1` kompiliert `work/` (`javac --release 25 -proc:none`, Classpath in `cp.txt`).
2. `out/*` über `stage/` kopieren, Version in `stage/fabric.mod.json` setzen, `jar --create --file <jar> --manifest stage/META-INF/MANIFEST.MF -C stage .`
3. Lang-Dateien neuer Module liegen in `work-res/assets` (mit nach `stage` kopieren). Testklassen: `tests/skills` (Start: `net.skynet.mining.SkillsTest`), `tests/bb` (Package `net.skynet.slayer`, Classpath `out` + `cp.txt`). Achtung: Write-Tool kann ein BOM schreiben → javac-Fehler `﻿`.

## Im Spiel testen (offen)
- **86:** Fix 85: Ein beim Einfügen kaputter Block in `*Client.java` hat das Menü jeden Tick geöffnet (es ließ sich nicht schließen). Wiederhergestellt; keine Auto-Tasten mehr; `SkillScreen.keyPressed`: ESC oder die eigene Taste schließt.
- **87:** Join: kein Wirbel mehr, sanfter Zoom + Ausblenden (`SkyBlockJoin`, Ende 3 s). Farming: nur der nächste Pest hat Linie, die nächsten `maxBeams` (1–3) Strahlen, Pests ohne Namensschild über Kopf-Rüstungsständer; Pest-Plots nur als Schild (Strahl nur ohne geladenen Pest). `farming/SkyblockerHud`: Skyblockers Farming-HUD per Skala ausgeblendet (`hideSkyblockerHud`, Skyblocker bleibt). `common/DropLog`: Drop-Übersicht (RARE/PET DROP, CATCH) je Skill, Tab „Drops“ im Skill-Menü. Fishing: Test-Spin-Knöpfe. `common/ModuleTabs`: Modul-Tabs in Skill-Menüs + Leiste oben in Slayer/Dungeons/Hollows/Diana/Money.
- **88:** `common/Chrome`: gemeinsame Menü-Hülle (Kopf, Modul-Tabs, Karten, Fuß, Einblend-Animation); Slayer/Dungeons/Hollows/Diana/Money nutzen dasselbe 3-Spalten-Layout wie Mining/Farming/Fishing (alle Optionen erhalten, rechts scrollbar). `ModuleTabs.go` wechselt Screen→Screen direkt (Cursor springt nicht mehr). Join: Mini-Inseln + Nachbild raus, `sky.png` gesäubert (verschmierte Mitte neu gemalt), `gui/JoinIsland3D`: echte 3D-Blockinsel (Vanilla-Texturen, Perspektive, Tiefensortierung) dreht sich ab T_SPIN. Fishing: `FishSlot` gelöscht → `fishing/FishGamble`: Drop-Animation bei krassen Fishing-Drops (Trigger aus `DropLog`), eigene Szene je hoher Sea Creature (Tiki-Köpfe, Titanoboa-Sniper, Gewitter, Lava-Kiefer, Sense, Hai, Flutwelle, Eisblock), sonst Case-Walze; Test-Knöpfe je Szene, `/skynetfi slot <Mob>`. Config-Felder `slot*` weiterverwendet.
- **89:** Join komplett 3D (s. oben), keine Unschärfe mehr. Fishing-Gamble im Totem-Stil: `common/Pop3D` + `mixin/ScreenEffectRendererMixin` (3D-Items im Totem-Effekt-Pass), eigene Modelle `assets/skynet/items|models|textures/item` (Tiki-Totems ×4, Tiki Mask, Schlange, Hai-Flosse; Generator `join/ModelGen.java` im Scratchpad). Welt-Effekte nur clientseitig: Blitze, Evoker-Kiefer, Seelenfeuer, Feuerwerk, Totem-Partikel; Spyglass-Overlay beim Sniper.
- **89b:** Mystery zurück: „?“ nur als Köder um den Gewinn, gewonnen wird immer das echte Item (`common.SpinScreen.checkMystery`). Landen auf „?“ nur noch mit Option „Spin landet auf ?“ (`mysteryWin`, Standard aus).
- **90:** Lila-schwarze Modelle behoben (UVs außerhalb 0–16 → `ModelGen.face` setzt `uv [0,0,16,16]`). `common/SbItems`: Original-Texturen – erst Hypixels Server-Paket (`hypixel_skyblock:item/...`, per Dateiname), dann Skyblockers NEU-Repo (Köpfe, Reflection). Genutzt für Drop, Füller und Hai-Flosse.
- [ ] **90:** Tiki-Totems sichtbar? Drop (z. B. Tiki Mask) mit Original-Textur?
- [ ] **89:** Join: 3D-Insel, Skin, Schlag/Tod/Puff sauber? FPS ok? Gamble-Tests je Mob: Modelle laden (kein Lila-Schwarz), Größe/Position vor der Kamera, Blitze/Kiefer verschwinden wieder.
- [ ] **88:** Menüs aller Module gleich aufgebaut, nichts überlappt/abgeschnitten, Money-Eingabefelder tippbar. Tab-Wechsel ohne Cursor-Sprung. Join: 3D-Insel scharf und flüssig (FPS?). FishGamble: löst bei echtem Drop aus, Zuordnung Drop→Mob (Item-Namen laut Wiki, Fallback: zuletzt gefangener Mob <3 min).
- [ ] **87:** Skyblocker-HUD wirklich weg? Pest-Erkennung ohne Namensschild (keine Fehltreffer?), Drop-Zuordnung, Modul-Leiste klickbar und überdeckt nichts.
- [ ] **85/86:** Skill-Menüs öffnen nur per Taste oder Knopf und schließen mit ESC., Optionen speichern. Join: Schlag trifft den Zombie (Winkel), Tod, Drehung, Wirbel, kein Hänger. Reveal nach „?“ auch bei kleinen Drops, 5. Stern blinkt.
- [ ] **84:** Join-Animation (Auto-Join beim Start) sieht aus wie das Profilbild, keine Ränder/Lücken bei 16:9 und 21:9. Slayer-Spin mit Mystery an: auch Rang 1–3 zeigt ?, wird nach dem Roll aufgedeckt.
- [ ] **83:** Rechts-Shift öffnet Settings; Taste ändern (z. B. Slayer auf B) bleibt nach Neustart. Mining-Fenster in den Minen, Powder/h (sonst `/skynetmi debug`), Corpse-Zusammenfassung. Garden: Pest-Strahlen, Plot-Strahl richtig (Plot-Raster unbestätigt), `/skynetfa pests`. Fishing: Fang-Texte (`/skynetfi debug`), Slot bei Epic+, Bobber-Ton. Experiments: alle 3 Solver (Chronomatron-Leuchten = Terracotta/Glint unbestätigt).
- [ ] Start ohne Fehler (`logs/latest.log`, „SkyNet“).
- [ ] Boss-HP sichtbar? Sonst `/skynets boss` im Kampf und Chat schicken. Deko-Optik je Slayer.
- [ ] Boss-Leiste: startet voll, sinkt mit HP; stimmen die `BossBar.MAX`-Werte? Überdeckt sie eine Vanilla-Bossbar (Rift)?
- [ ] Profit: `/skynets sacks` an, Boss töten → Sack-Zeilen mit ✔ für Wolf Tooth usw. Sonst Hover-Format in `Profit.SACK` anpassen. Drop „2x …“ zählt doppelt.
- [ ] Session-Chart: wächst mit dem Profit, Coins/h ab 2 min aktiv; passt die linke Spalte auf den Bildschirm?
- [ ] Reveal je Slayer (`/skynets spin rev|tara|sven|void|inferno|rift`): Optik, FPS, Sounds; 3D-Item dreht sauber (Kopf-Items als Würfel, Skin lädt)? Panels/Ladebalken passend groß?
- [ ] Party-Mini-Roll, Dye-Drop, kein Mini-Spin ohne Cocoon, Fragment-Alert.
- [ ] MF Forge (sonst Debugdatei schicken), Dungeon Gambling `/skynetd gamble f1…m7`, Drop-Liste.
- [ ] Unbestätigt: Croesus-Titel, Bücher in Kisten, Fragment-Chat, Consumable-API-Felder, Habanero-MF.

## FPS
Profil „Skynet“ hat keine Performance-Mods. Sodium, Lithium, FerriteCore, ImmediatelyFast und EntityCulling (Modrinth, 26.2) bringen mehr als Optimierungen in SkyNet. Kein exklusiver Vollbildmodus.
