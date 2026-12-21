# SkyNet für Minecraft 26.4.1 (Test, noch nicht im Spiel geprüft)

Overlay über `src/main/java`, wie `v26.2`/`v26.3`: Dateien hier ersetzen die gleichnamigen aus main.
Stand: Port von 5.0.190 (Quellen + 16 aus der alten Dekompilierung rekonstruierte Klassen,
z. B. `DianaClient`, `Pet`, `gui/Icons`, `CaseScreen`, `RevealArt`).

## Bauen
- Minecraft 26.4.1, Fabric Loader ≥ 0.20.1, Fabric API 0.170.0+26.4.1, Java 25.
- Kompiliert ohne Access Widener gegen die unveränderte 26.4.1-Jar (private Felder nur per Reflection).
- `fabric.mod.json` für die Jar `+26.4`: `"minecraft": "~26.4.1"`, `"fabric-api": ">=0.170.0"`,
  **kein** Skyblocker und **kein** Fabric Language Kotlin in `jars` (gibt es für 26.4 nicht).

## Was anders ist als 26.3
- Texturen: `compat/Tex` ersetzt `DynamicTexture` (TextureResources + ExternalTextureProvider).
- GUI: `GuiPipeline.TEXTURED` statt `RenderPipelines.GUI_TEXTURED`; Render-Methoden nur noch `(g)`,
  Maus/Zeit über `g.mouseX()`, `g.mouseY()`, `g.partialTicks()`.
- Kisten: Slots sind `SlotWidget`s. `ContainerSlotMixin` hängt an `SlotWidget` (Kristalle, Zahlen, Lock),
  Storage-Vorschau zeichnet `ContainerOverlayMixin` am Ende, Tooltip wird im Slot unterdrückt.
- Sounds sind `Holder<SoundEvent>`, `Component.visitUnbounded`, `compat/Sugg` statt `SharedSuggestionProvider`,
  `compat/GuiState` für `guiRenderState`/`scissorStack`, `Minecraft.gui.screen()`.
- Ohne Skyblocker: Köpfe über eigenes NEU-Repo (`common/SbItems` → `NeuRepo`), Update-Check ohne Kotlin.

## Offen (im Spiel prüfen)
Slot-Overlays sitzen richtig? Storage-Vorschau ohne doppelten Tooltip? Icons/Köpfe/3D-Reveals, Sounds.
