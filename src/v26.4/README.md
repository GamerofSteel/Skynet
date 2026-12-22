# SkyNet für Minecraft 26.4.1 (Test)

Overlay über `src/main/java`, wie `v26.2`/`v26.3`: Dateien hier ersetzen die gleichnamigen aus main.
Stand: Port von 5.0.192 (Quellen + aus der alten Dekompilierung rekonstruierte Klassen,
z. B. `DianaClient`, `Pet`, `gui/Icons`, `CaseScreen`, `RevealArt`, `FindNav`, `gui/CraftPanel`).

## Bauen
- `repo-dev/tools/all.sh` baut 26.2, 26.3 und 26.4 zusammen (Basis: letzte 26.4-Jar).
- Minecraft 26.4.1, Fabric Loader ≥ 0.20.1, Fabric API 0.170.0+26.4.1, Java 25.
- `fabric.mod.json` für die Jar `+26.4`: `"minecraft": "~26.4.1"`, `"fabric-api": ">=0.170.0"`,
  `"accessWidener": "skynet.classtweaker"` (Datei: `resources/skynet.classtweaker`),
  **kein** Skyblocker und **kein** Fabric Language Kotlin in `jars` (gibt es für 26.4 nicht).
- Der Class Tweaker öffnet `AbstractWidget.visible` (in 26.4.1 protected) für alte Klassen wie
  `PortfolioPage`/`ProfilePage`, die noch direkt darauf zugreifen.

## Was anders ist als 26.3
- Texturen: `compat/Tex` ersetzt `DynamicTexture` (TextureResources + ExternalTextureProvider).
- GUI: `GuiPipeline.TEXTURED` statt `RenderPipelines.GUI_TEXTURED`; Render-Methoden nur noch `(g)`,
  Maus/Zeit über `g.mouseX()`, `g.mouseY()`, `g.partialTicks()`.
- `ScreenEvents.afterExtract` hat nur noch `(screen, g)` (betraf auch `FindNav`, `CraftPanel`).
- Kisten: Slots sind `SlotWidget`s. `ContainerSlotMixin` hängt an `SlotWidget` (Kristalle, Zahlen, Lock),
  Storage-Vorschau zeichnet `ContainerOverlayMixin` am Ende, Tooltip wird im Slot unterdrückt.
- Sounds sind `Holder<SoundEvent>`, `Component.visitUnbounded`, `compat/Sugg` statt `SharedSuggestionProvider`,
  `compat/GuiState` für `guiRenderState`/`scissorStack`, `Minecraft.gui.screen()`.
- Ohne Skyblocker: Köpfe über eigenes NEU-Repo (`common/SbItems` → `NeuRepo`), Update-Check ohne Kotlin.

## Getestet (Einzelspieler, automatischer Rundgang, 21.12.2026)
Start ohne Fehler, Titelbildschirm, alle 18 SkyNet-Menüs, Einstellungen, Overlay-Editor, Inventar,
Kiste, Obsidian-Truhe mit Chest Profit, `/skynet search`, Slayer-/Hollows-/Dungeon-/Diana-Spin, Fishing-3D (Titanoboa). Keine Exceptions im Log.

## Offen (nur auf Hypixel prüfbar)
Slot-Kristalle/Lock auf SkyBlock-Items, Storage-Vorschau, Museum/Bazaar-Overlays, Chat-Erkennung, Sounds.
