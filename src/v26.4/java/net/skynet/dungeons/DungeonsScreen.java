package net.skynet.dungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.UiScale;

public class DungeonsScreen extends Screen {
   private final List<DungeonsScreen.Hit> hits = new ArrayList<>();
   private float f = 1.0F;
   private int W;
   private int H;
   private static double setScroll = 0.0;
   private int setMax = 0;

   public DungeonsScreen() {
      super(Component.literal("SkyNet Dungeons"));
   }

   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      net.skynet.common.Chrome.background(g, this.width, this.height, AC);
   }

   private static final int AC = -5636096;
   private final long opened = System.currentTimeMillis();

   private net.skynet.common.Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new DungeonsScreen.Hit(x, y, w, h, r));
   }

   private boolean over(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private int pill(GuiGraphicsExtractor g, int x, int y, String label, boolean primary, int mx, int my, Runnable r) {
      return net.skynet.common.Chrome.pill(g, this.font, x, y, label, primary, AC, mx, my, this.adder(), r);
   }

   private int section(GuiGraphicsExtractor g, int x, int y, int w, String title, String icon) {
      g.text(this.font, icon, x, y, -18905, false);
      String t = title.toUpperCase(Locale.ROOT);
      g.text(this.font, t, x + this.font.width(icon) + 5, y, -10390, false);
      int lx = x + this.font.width(icon) + 5 + this.font.width(t) + 6;
      if (lx < x + w) {
         g.fill(lx, y + 4, x + w, y + 5, Theme.alpha(-13945515, 176));
      }

      return y + 14;
   }

   private void switchAt(GuiGraphicsExtractor g, int x, int y, boolean on, boolean enabled) {
      net.skynet.common.Chrome.switchAt(g, x + 1, y + 1, on, enabled, AC);
   }

   private int rowBase(GuiGraphicsExtractor g, int x, int y, int w, String label, String desc, boolean enabled, boolean hov, int ctrlW) {
      int h = 26;
      net.skynet.common.Chrome.rowBox(g, x - 4, y, w + 8, h - 2, false, hov && enabled, AC);

      int tw = w - ctrlW - 8;
      g.text(this.font, Theme.fit(this.font, label, tw), x + 2, y + 3, enabled ? -1446409 : -10656384, false);
      g.text(this.font, Theme.fit(this.font, desc, tw), x + 2, y + 14, enabled ? -10656384 : Theme.alpha(-10656384, 128), false);
      return h;
   }

   private int optRow(GuiGraphicsExtractor g, int x, int y, int w, String label, String desc, boolean on, boolean enabled, int mx, int my, Runnable r) {
      boolean hov = this.over(mx, my, x - 4, y, w + 8, 24);
      int h = this.rowBase(g, x, y, w, label, desc, enabled, hov, 26);
      this.switchAt(g, x + w - 24, y + 6, on, enabled);
      if (enabled) {
         this.hits.add(new DungeonsScreen.Hit(x - 4, y, w + 8, h - 2, () -> {
            r.run();
            Config.save();
         }));
      }

      return y + h;
   }

   private int segRow(GuiGraphicsExtractor g, int x, int y, int w, String label, String desc, String[] opts, int sel, IntConsumer on) {
      int sum = 0;

      for (String o : opts) {
         sum += this.font.width(o);
      }

      // schmale Spalte: Abstände verkleinern statt über den Rand zu laufen
      int pad = Math.max(2, Math.min(12, (w - 6 - sum) / opts.length));
      int sw = 4 + sum + pad * opts.length;

      boolean below = sw + Math.max(this.font.width(label), 60) + 16 > w;
      int h = this.rowBase(g, x, y, w, label, desc, true, false, below ? 0 : sw);
      int bx = below ? x + 2 : x + w - sw;
      int by = below ? y + h - 2 : y + 3;
      Theme.box(g, bx, by, sw, 18, -15393746, -14735552);
      int cx = bx + 2;

      for (int i = 0; i < opts.length; i++) {
         int ow = this.font.width(opts[i]) + pad;
         if (i == sel) {
            Theme.round(g, cx, by + 2, ow, 14, -18905);
         }

         g.text(this.font, opts[i], cx + pad / 2, by + 5, i == sel ? -16316145 : -7892824, false);
         int idx = i;
         this.hits.add(new DungeonsScreen.Hit(cx, by + 2, ow, 14, () -> {
            on.accept(idx);
            Config.save();
         }));
         cx += ow;
      }

      return y + h + (below ? 20 : 0);
   }

   private int stepRow(GuiGraphicsExtractor g, int x, int y, int w, String label, String desc, String val, int mx, int my, Runnable minus, Runnable plus) {
      int vw = Math.max(this.font.width(val), this.font.width("000")) + 8;
      int cw = 18 + vw + 18;
      int h = this.rowBase(g, x, y, w, label, desc, true, false, cw);
      int cx = x + w - cw;
      int cy = y + 3;
      Theme.box(g, cx, cy, cw, 18, -15393746, -14735552);

      for (int k = 0; k < 2; k++) {
         int bx = k == 0 ? cx : cx + cw - 18;
         boolean hv = this.over(mx, my, bx, cy, 18, 18);
         if (hv) {
            Theme.round(g, bx + 1, cy + 1, 16, 16, -13945515);
         }

         g.centeredText(this.font, k == 0 ? "−" : "+", bx + 9, cy + 5, hv ? -10390 : -7892824);
         Runnable rr = k == 0 ? minus : plus;
         this.hits.add(new DungeonsScreen.Hit(bx, cy, 18, 18, () -> {
            rr.run();
            Config.save();
         }));
      }

      g.centeredText(this.font, val, cx + cw / 2, cy + 5, -10390);
      return y + h;
   }

   private void card(GuiGraphicsExtractor g, int x, int y, int w, int h, String title, int accent) {
      net.skynet.common.Chrome.card(g, this.font, x, y, w, h, title, accent);
   }

   private void row(GuiGraphicsExtractor g, int x, int y, int w, String k, String v) {
      g.text(this.font, k, x, y, -7892824, false);
      g.text(this.font, v, x + w - this.font.width(v), y, -1446409, false);
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      net.skynet.common.Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - net.skynet.common.Chrome.ease(this.opened)) * 14.0F);
      Score.Parts p0 = Score.compute();
      net.skynet.common.Chrome.header(g, this.font, this.W, "dungeons", net.skynet.common.Chrome.stack(net.minecraft.world.item.Items.WITHER_SKELETON_SKULL),
         "Dungeons", "Catacombs · Secrets · Blood Rush · Score", AC,
         Dungeon.inDungeon ? Theme.tr("§a● Im Dungeon §7· Floor §f", "§a● In dungeon §7· Floor §f") + Dungeon.floor : Theme.tr("§7Nicht in den Catacombs", "§7Not in the Catacombs"),
         new String[][]{{"Score", p0.valid() ? p0.total() + " " + Score.rank(p0.total()) : "–"}, {Theme.tr("Tode", "Deaths"), String.valueOf(Dungeon.deaths)}},
         mx, my, this.adder());
      java.util.List<Object[]> foot = new java.util.ArrayList<>();
      foot.add(new Object[]{"◆ Drops", (Runnable)() -> this.minecraft.gui.setScreen(new DropsScreen(this))});
      foot.add(new Object[]{Theme.tr("✥ HUD bearbeiten", "✥ Edit HUD"), (Runnable)() -> this.minecraft.gui.setScreen(new HudEditScreen(this))});
      net.skynet.common.Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), "dungeons", foot, this::onClose);
      net.skynet.common.Chrome.Cols C = net.skynet.common.Chrome.cols(this.W, this.H);
      int top = C.top;
      int lw = C.lw;
      int rw = C.rw;
      int lx = C.lx;
      int rx = C.rx;
      int ch = C.ch;
      this.card(g, lx, top, lw, ch, Theme.tr("Live-Score", "Live score"), AC);
      int x = lx + 12;
      int y = top + 26;
      int iw = lw - 24;
      String st = Dungeon.inDungeon
         ? Theme.tr("§a● Im Dungeon §7· Floor §f", "§a● In dungeon §7· Floor §f") + Dungeon.floor
         : Theme.tr("§c● Nicht in den Catacombs", "§c● Not in the Catacombs");
      g.text(this.font, st, x, y, -1446409, false);
      y += 16;
      Score.Parts p = Score.compute();
      int rc = p.valid() ? Score.rankColor(p.total()) : -7892824;
      Theme.big(g, this.font, p.valid() ? String.valueOf(p.total()) : "–", x, y, 3.0F, rc);
      int sx0 = x + (p.valid() ? this.font.width(String.valueOf(p.total())) * 3 + 6 : 20);
      g.text(this.font, p.valid() ? Score.rank(p.total()) : "", sx0, y + 2, rc, true);
      g.text(this.font, Theme.tr("aktueller Score", "current score"), sx0, y + 14, -10656384, false);
      y += 34;
      this.row(g, x, y, iw, "Skill", p.skill() + " / 100");
      y += 12;
      this.row(g, x, y, iw, "Explore", p.explore() + " / 100");
      y += 12;
      this.row(
         g,
         x,
         y,
         iw,
         "Speed",
         p.speed()
            + " / 100"
            + (Dungeon.elapsedSec >= 0 ? " §8(" + Theme.time(Dungeon.elapsedSec * 1000L) + " / " + Theme.time(Score.timeLimit() * 1000L) + ")" : "")
      );
      y += 12;
      this.row(
         g,
         x,
         y,
         iw,
         "Bonus",
         p.bonus() + (Score.paul() ? " §8(Paul +10" + (Score.paulAuto ? Theme.tr(", automatisch erkannt", ", auto-detected") : "") + ")" : "")
      );
      g.text(this.font, Theme.fit(this.font, "§8" + Dungeon.debug, iw), x, top + ch - 14, -10656384, false);
      // Mitte: Run-Details
      this.card(g, C.mx, top, C.mw, ch, Theme.tr("Run-Details", "Run details"), -18905);
      x = C.mx + 12;
      y = top + 26;
      iw = C.mw - 24;
      this.row(
         g,
         x,
         y,
         iw,
         Theme.tr("Secrets gefunden", "Secrets found"),
         (Dungeon.secretsPct < 0.0 ? "–" : Dungeon.secretsPct + "%") + " §8/ " + (int)Score.requiredSecrets() + "%"
      );
      y += 12;
      this.row(g, x, y, iw, Theme.tr("Räume", "Rooms"), Math.max(0, Dungeon.completedRooms) + " / " + p.totalRooms());
      y += 12;
      this.row(g, x, y, iw, "Crypts", Math.min(5, Dungeon.crypts) + " / 5");
      y += 12;
      this.row(
         g, x, y, iw, "Puzzles", Dungeon.puzzlesDone + " / " + Dungeon.puzzlesTotal + (Dungeon.puzzlesFailed > 0 ? " §c(" + Dungeon.puzzlesFailed + " ✖)" : "")
      );
      y += 12;
      this.row(g, x, y, iw, Theme.tr("Tode", "Deaths"), String.valueOf(Dungeon.deaths));
      y += 12;
      this.row(g, x, y, iw, "Mimic / Prince", (Dungeon.mimicKilled ? "§a✔" : "§8–") + " §7/ " + (Dungeon.princeKilled ? "§a✔" : "§8–"));
      y += 16;
      this.row(
         g,
         x,
         y,
         iw,
         "Blood Room",
         Dungeon.bloodOpened
            ? Theme.tr("§aoffen", "§aopen")
            : (
               DungeonMap.bloodKnown
                  ? "§c"
                     + Math.max(0, DungeonMap.path.size() - 1)
                     + Theme.tr(" Räume entfernt", " rooms away")
                     + (DungeonMap.witherDoorsOnPath > 0 ? " §8· " + DungeonMap.witherDoorsOnPath + " Wither" : "")
                  : Theme.tr("§7noch nicht gefunden", "§7not found yet")
            )
      );
      y += 12;
      this.row(
         g,
         x,
         y,
         iw,
         Theme.tr("Blood-Tür", "Blood door"),
         Doors.blood != null
            ? "§a✔ " + Theme.tr("gefunden", "found")
            : (Dungeon.bloodOpened ? Theme.tr("§aoffen", "§aopen") : Theme.tr("§7wird gesucht…", "§7searching…"))
      );
      y += 12;
      this.row(g, x, y, iw, "Scan", DungeonMap.status());
      y += 12;
      this.row(g, x, y, iw, Theme.tr("Raum-Secrets", "Room secrets"), Secrets.roomLine());
      this.card(g, rx, top, rw, ch, Theme.tr("Einstellungen", "Settings"), -18905);
      int clipTop = top + 20;
      int clipBot = top + ch - 4;
      int hitStart = this.hits.size();
      g.enableScissor(rx + 1, clipTop, rx + rw - 1, clipBot);
      int sx = rx + 12;
      int sy = top + 26 - (int)setScroll;
      int sw = rw - 24 - (this.setMax > 0 ? 6 : 0);
      Config.Data D = Config.D;
      sy = this.section(g, sx, sy, sw, "Secrets", "◆");
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Secret-Marker", "Secret markers"),
         Theme.tr("Truhen, Essence, Hebel, Items, Bats im Raum", "Chests, essence, levers, items, bats in the room"),
         D.secrets,
         true,
         mx,
         my,
         () -> D.secrets = !D.secrets
      );
      boolean se = D.secrets;
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Eingesammelte zeigen", "Show collected"),
         Theme.tr("Abgeblendet mit ✔", "Dimmed with ✔"),
         D.showCollected,
         se,
         mx,
         my,
         () -> D.showCollected = !D.showCollected
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Auch Nachbar-Räume", "Nearby rooms too"),
         Theme.tr("Nicht nur der Raum, in dem du stehst", "Not only the room you're in"),
         D.secretsNearbyRooms,
         se,
         mx,
         my,
         () -> D.secretsNearbyRooms = !D.secretsNearbyRooms
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Alle Köpfe", "All skulls"),
         Theme.tr("Falls die Essence-Erkennung nicht greift", "In case essence detection misses one"),
         D.allSkulls,
         se,
         mx,
         my,
         () -> D.allSkulls = !D.allSkulls
      );
      sy = this.stepRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Reichweite", "Range"),
         Theme.tr("Für Nachbar-Räume", "For nearby rooms"),
         D.secretRange + "m",
         mx,
         my,
         () -> D.secretRange = Math.max(10, D.secretRange - 10),
         () -> D.secretRange = Math.min(120, D.secretRange + 10)
      );
      sy += 10;
      sy = this.section(g, sx, sy, sw, Theme.tr("Weg zum Secret", "Way to the secret"), "➜");
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Route anzeigen", "Show route"),
         Theme.tr("Laufweg am Boden zum nächsten Secret (aus = keine Route)", "Path on the floor to the next secret (off = no route)"),
         D.secretNav,
         se,
         mx,
         my,
         () -> D.secretNav = !D.secretNav
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Gefüllte Kästen", "Filled boxes"),
         Theme.tr("Jedes Secret als farbiger Kasten mit Nummer + Entfernung", "Every secret as a colored box with number + distance"),
         D.secretBoxes,
         se,
         mx,
         my,
         () -> D.secretBoxes = !D.secretBoxes
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Lichtstrahl", "Light beam"),
         Theme.tr("Strahl am nächsten Secret", "Beam on the nearest secret"),
         D.secretBeam,
         se,
         mx,
         my,
         () -> D.secretBeam = !D.secretBeam
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Linie", "Line"),
         Theme.tr("Vom Fadenkreuz, wenn kein Laufweg da ist", "From the crosshair when there's no route"),
         D.secretTracer,
         se,
         mx,
         my,
         () -> D.secretTracer = !D.secretTracer
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Secret-Klick", "Secret click"),
         Theme.tr("Ton + grüner Rahmen beim Anklicken", "Sound + green box when clicked"),
         D.secretClicked,
         true,
         mx,
         my,
         () -> D.secretClicked = !D.secretClicked
      );
      sy += 10;
      sy = this.section(g, sx, sy, sw, "Blood Rush", "☠");
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Blood-Tür leuchtet", "Blood door glow"),
         Theme.tr("Rahmen + Strahl durch Wände", "Frame + beam through walls"),
         D.bloodDoorGlow,
         true,
         mx,
         my,
         () -> D.bloodDoorGlow = !D.bloodDoorGlow
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Wither-Türen", "Wither doors"),
         Theme.tr("Nur die auf dem Weg kräftig", "Only those on the path stand out"),
         D.witherDoorGlow,
         true,
         mx,
         my,
         () -> D.witherDoorGlow = !D.witherDoorGlow
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Starred-Mobs markieren", "Highlight starred mobs"),
         Theme.tr("Mobs mit ✯ farbig hervorheben (die musst du töten)", "Color mobs with ✯ (the ones you must kill)"),
         D.starredMobs,
         true,
         mx,
         my,
         () -> D.starredMobs = !D.starredMobs
      );
      if (D.starredMobs) {
         sy = this.segRow(
            g,
            sx,
            sy,
            sw,
            Theme.tr("  Farbe", "  Color"),
            Theme.tr("Farbe der Starred-Mobs", "Color of starred mobs"),
            Extras.STAR_NAMES,
            D.starColor,
            i -> D.starColor = i
         );
         sy = this.segRow(
            g,
            sx,
            sy,
            sw,
            Theme.tr("  Stil", "  Style"),
            Theme.tr("Gefüllter Kasten oder nur Umriss", "Filled box or outline only"),
            new String[]{Theme.tr("Gefüllt", "Filled"), Theme.tr("Umrandet", "Outline")},
            D.starFill ? 0 : 1,
            i -> D.starFill = i == 0
         );
      }

      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Schlüssel markieren", "Highlight keys"),
         Theme.tr("Wither- und Blood-Key durch Wände", "Wither and blood key through walls"),
         D.keyHighlight,
         true,
         mx,
         my,
         () -> D.keyHighlight = !D.keyHighlight
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Weg zum Blood Room", "Path to blood room"),
         Theme.tr("Punktlinie am Boden", "Dotted line on the floor"),
         D.bloodPath,
         true,
         mx,
         my,
         () -> D.bloodPath = !D.bloodPath
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Ausblenden, wenn offen", "Hide once open"),
         Theme.tr("Weg weg, sobald Blood offen ist", "Path hides once blood is open"),
         D.hidePathWhenOpen,
         D.bloodPath,
         mx,
         my,
         () -> D.hidePathWhenOpen = !D.hidePathWhenOpen
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("„Blood fertig“-Meldung", "\"Blood done\" alert"),
         Theme.tr("Titel, sobald der Watcher besiegt ist", "Title once the Watcher is cleared"),
         D.bloodDoneAlert,
         true,
         mx,
         my,
         () -> D.bloodDoneAlert = !D.bloodDoneAlert
      );
      sy += 10;
      sy = this.section(g, sx, sy, sw, Theme.tr("Karte", "Map"), "▦");
      sy = this.optRow(
         g, sx, sy, sw, "Minimap", Theme.tr("Dungeon-Karte im HUD", "Dungeon map in the HUD"), D.minimap, true, mx, my, () -> D.minimap = !D.minimap
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Köpfe", "Heads"),
         Theme.tr("Mitspieler auf der Karte", "Teammates on the map"),
         D.mapHeads,
         D.minimap,
         mx,
         my,
         () -> D.mapHeads = !D.mapHeads
      );
      sy = this.stepRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Kartengröße", "Map size"),
         Theme.tr("Pixel (72–240)", "Pixels (72–240)"),
         String.valueOf(D.mapPx),
         mx,
         my,
         () -> D.mapPx = Math.max(72, D.mapPx - 12),
         () -> D.mapPx = Math.min(240, D.mapPx + 12)
      );
      sy += 10;
      sy = this.section(g, sx, sy, sw, "Score", "★");
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Score-Anzeige", "Score display"),
         Theme.tr("Kasten mit aktuellem Score", "Box with the current score"),
         D.score,
         true,
         mx,
         my,
         () -> D.score = !D.score
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Score.paulAuto ? Theme.tr("Paul (EZPZ) erkannt ✔", "Paul (EZPZ) detected ✔") : Theme.tr("Paul aktiv", "Paul active"),
         Theme.tr("+10 Bonus", "+10 bonus"),
         D.paul || Score.paulAuto,
         true,
         mx,
         my,
         () -> D.paul = !D.paul
      );
      sy = this.optRow(
         g, sx, sy, sw, "Spirit Pet", Theme.tr("Erster Tod zählt halb", "First death counts half"), D.spiritPet, true, mx, my, () -> D.spiritPet = !D.spiritPet
      );
      sy = this.optRow(g, sx, sy, sw, Theme.tr("Meldung 270", "Alert 270"), "§7" + D.msg270, D.alert270, true, mx, my, () -> D.alert270 = !D.alert270);
      sy = this.optRow(g, sx, sy, sw, Theme.tr("Meldung 300", "Alert 300"), "§7" + D.msg300, D.alert300, true, mx, my, () -> D.alert300 = !D.alert300);
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("In den Party-Chat", "To party chat"),
         Theme.tr("Sonst nur bei dir", "Otherwise only for you"),
         D.partyChat,
         true,
         mx,
         my,
         () -> D.partyChat = !D.partyChat
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Nur in einer Party", "Only in a party"),
         Theme.tr("Kein /pc ohne Party", "No /pc without a party"),
         D.onlyInParty,
         D.partyChat,
         mx,
         my,
         () -> D.onlyInParty = !D.onlyInParty
      );
      this.pill(g, sx, sy + 2, Theme.tr("▶ Meldungen testen", "▶ Test alerts"), true, mx, my, () -> {
         this.onClose();
         DungeonsClient.testAlerts();
      });
      g.text(
         this.font,
         Theme.fit(this.font, Theme.tr("§8Text: /skynetd msg270|msg300 <Text>", "§8Text: /skynetd msg270|msg300 <text>"), sw - 120),
         sx + 120,
         sy + 7,
         -10656384,
         false
      );
      sy += 30;
      sy = this.section(g, sx, sy, sw, Theme.tr("Solver & Helfer", "Solvers & helpers"), "✦");
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         "Puzzles",
         Theme.tr("Weirdos, Blaze, Creeper Beams, Maze, Ice Fill …", "Weirdos, blaze, creeper beams, maze, ice fill …"),
         D.puzzles,
         true,
         mx,
         my,
         () -> D.puzzles = !D.puzzles
      );
      sy = this.optRow(
         g, sx, sy, sw, "F7 Terminals", Theme.tr("Nur Markierungen", "Markings only"), D.terminals, true, mx, my, () -> D.terminals = !D.terminals
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Kisten-Profit", "Chest profit"),
         Theme.tr("Wert der Belohnungskisten", "Value of the reward chests"),
         D.chestProfit,
         true,
         mx,
         my,
         () -> D.chestProfit = !D.chestProfit
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         "Dungeon Gambling",
         Theme.tr("Spin, wenn eine Kiste einen seltenen Drop zeigt", "Spin when a chest shows a rare drop"),
         D.gamble,
         true,
         mx,
         my,
         () -> D.gamble = !D.gamble
      );
      if (D.gamble) {
         sy = this.segRow(
            g,
            sx,
            sy,
            sw,
            Theme.tr("Ab Seltenheit", "From rarity"),
            Theme.tr("Nur so seltene oder seltenere Drops drehen", "Only drops this rare or rarer spin"),
            new String[]{"RARE", "VERY", "CRAZY", "RNGESUS", "GOLDEN"},
            D.minRank - 1,
            ix -> D.minRank = ix + 1
         );
         sy = this.optRow(
            g,
            sx,
            sy,
            sw,
            Theme.tr("Bedrock-Kiste immer", "Bedrock chest always"),
            Theme.tr("S+-Kiste dreht auch ohne seltenen Drop", "S+ chest spins even without a rare drop"),
            D.gambleSPlus,
            true,
            mx,
            my,
            () -> D.gambleSPlus = !D.gambleSPlus
         );
      }
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Floor-Animation", "Floor animation"),
         Theme.tr("Kino mit Floor-Boss bei krassen Drops", "Cinematic with the floor boss on big drops"),
         D.gambleReveal,
         true,
         mx,
         my,
         () -> D.gambleReveal = !D.gambleReveal
      );
      sy = this.optRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Masken-Timer", "Mask timers"),
         Theme.tr("Bonzo, Spirit, Phoenix unter dem Fadenkreuz", "Bonzo, spirit, phoenix below the crosshair"),
         D.maskTimers,
         true,
         mx,
         my,
         () -> D.maskTimers = !D.maskTimers
      );
      sy += 10;
      sy = this.section(g, sx, sy, sw, "HUD", "▣");
      sy = this.segRow(
         g,
         sx,
         sy,
         sw,
         "Position",
         Theme.tr("Ecke für automatisch platzierte Kästen", "Corner for auto-placed boxes"),
         new String[]{"↖", "↗", "↙", "↘"},
         D.corner,
         i -> D.corner = i
      );
      sy = this.stepRow(
         g,
         sx,
         sy,
         sw,
         Theme.tr("Grundgröße", "Base size"),
         Theme.tr("Skalierung (1–4) · Mausrad im Editor", "Scale (1–4) · scroll in the editor"),
         String.valueOf(D.hudScale),
         mx,
         my,
         () -> D.hudScale = Math.max(1, D.hudScale - 1),
         () -> D.hudScale = Math.min(4, D.hudScale + 1)
      );
      sy += 8;
      g.text(this.font, Theme.fit(this.font, Theme.tr("§8Nur Anzeige · keine Automatisierung", "§8Display only · no automation"), sw), sx, sy, -10656384, false);
      sy += 14;
      g.disableScissor();
      this.setMax = Math.max(0, sy - 8 + (int)setScroll - clipBot);
      if (setScroll > this.setMax) {
         setScroll = this.setMax;
      }

      for (int i = this.hits.size() - 1; i >= hitStart; i--) {
         DungeonsScreen.Hit h = this.hits.get(i);
         if (h.y() < clipTop || h.y() + h.h() > clipBot) {
            this.hits.remove(i);
         }
      }

      if (this.setMax > 0) {
         int track = clipBot - clipTop - 8;
         int th = Math.max(16, track * track / (track + this.setMax));
         int ty = clipTop + 4 + (int)((track - th) * (setScroll / this.setMax));
         g.fill(rx + rw - 6, clipTop + 4, rx + rw - 4, clipBot - 4, Theme.alpha(-13945515, 96));
         g.fill(rx + rw - 6, ty, rx + rw - 4, ty + th, Theme.alpha(-18905, 170));
      }

      g.pose().popMatrix();
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      double mx = e.x() * this.f;
      double my = e.y() * this.f;

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         DungeonsScreen.Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }

      return super.mouseClicked(e, doubled);
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      setScroll = Math.max(0.0, Math.min(this.setMax, setScroll - v * 30.0));
      return true;
   }

   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
