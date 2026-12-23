package net.skynet.foraging;

import net.skynet.gui.Boxes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.Fmt;
import net.skynet.common.ItemSession;
import net.skynet.common.SkillScreen;
import net.skynet.foraging.TreePlan.Kind;
import net.skynet.foraging.TreePlan.Plan;
import net.skynet.foraging.TreePlan.Tree;
import net.skynet.gui.Theme;

/** SkyNet Foraging-Menü (/skynetfo): Session, aktueller Baum mit Plan, Stämme pro Schlag, Farben. */
public class ForagingScreen extends SkillScreen {
   static final int ACCENT = 0xFFD6924A;
   private static final int SWEEP = 0xFF7FD77F;

   public ForagingScreen(Screen parent) {
      super("SkyNet Foraging", parent);
   }

   protected String id() {
      return "foraging";
   }

   protected String name() {
      return "Foraging";
   }

   protected String tagline() {
      return Fmt.tr("Sweep · Bäume · Solver", "Sweep · trees · solver");
   }

   protected int accent() {
      return ACCENT;
   }

   protected ItemStack icon() {
      return net.skynet.common.Chrome.stack(Items.GOLDEN_AXE);
   }

   protected String status() {
      if (Foraging.zone == Foraging.Zone.NONE) {
         return Fmt.tr("§7Nicht auf einer Holz-Insel", "§7Not at a foraging spot (Hub, Park, Moonglade Marsh, Torrhus Canyon)");
      }
      return Foraging.sweep < 0.0 ? Fmt.tr("§cSweep nicht gefunden – in der Tab-Liste anzeigen (/tab)", "§cSweep not found – show it in the tab list (/tab)")
         : "§7Sweep §a" + Foraging.fmt(Foraging.sweep) + (ForagingConfig.D.manualSweep > 0 ? " §8(set by hand)" : "");
   }

   protected String[][] chips() {
      ItemSession s = Foraging.SESSION;
      return new String[][]{
         {"Logs", ItemSession.num(s.items())},
         {Fmt.tr("Bäume", "Trees"), String.valueOf(Foraging.trees)},
         {Fmt.tr("Zeit", "Time"), ItemSession.time(s.activeMs)},
         {"Coins/h", ItemSession.coinsFmt(s.perHour(s.estCoins()))}
      };
   }

   protected void left(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      ItemSession s = Foraging.SESSION;
      double c = s.estCoins();
      int tw = (w - 6) / 2;
      tile(g, x, y, tw, 38, "Coins/h", ItemSession.coinsFmt(s.perHour(c)), -10390);
      tile(g, x + tw + 6, y, tw, 38, "Logs/h", ItemSession.num(s.perHour(s.estItems())), ACCENT);
      tile(g, x, y + 44, tw, 38, "Session", ItemSession.coinsFmt(c), -18905);
      tile(g, x + tw + 6, y + 44, tw, 38, Fmt.tr("Bäume gefällt", "Trees felled"), ItemSession.num(ForagingConfig.D.treesFelled), SWEEP);
      int yy = y + 92;
      g.text(this.font, Fmt.tr("§7TOP-ITEMS", "§7TOP ITEMS"), x, yy, -7892824, false);
      yy += 12;
      List<Map.Entry<String, Long>> top = s.top(10);
      if (top.isEmpty()) {
         g.text(this.font, Fmt.tr("§8Fälle einen Baum, um zu starten…", "§8Chop a tree to start…"), x, yy, -10656384, false);
      }
      long max = top.isEmpty() ? 1L : Math.max(1L, top.get(0).getValue());
      for (Map.Entry<String, Long> e : top) {
         if (yy > y + h - 12) {
            break;
         }
         double p = ItemSession.price(e.getKey());
         row(g, x, yy, w, "§f" + e.getKey() + " §7×" + ItemSession.num(e.getValue()), Double.isNaN(p) ? "–" : ItemSession.coinsFmt(p * e.getValue()), -10390);
         bar(g, x, yy + 10, w, e.getValue() / (float)max, ACCENT);
         yy += 16;
      }
   }

   protected String middleTitle() {
      return Fmt.tr("Aktueller Baum", "Current tree");
   }

   protected int middle(GuiGraphicsExtractor g, int x, int y, int w) {
      int y0 = y;
      Tree t = Foraging.tree;
      if (t == null) {
         Theme.box(g, x, y, w, 60, -15789022, -14735552);
         String a = Fmt.tr("Stell dich mit der Axt an einen Baum", "Stand next to a tree with your axe");
         g.text(this.font, a, x + w / 2 - this.font.width(a) / 2, y + 26, -7892824, false);
         y += 68;
      } else {
         y += this.drawTree(g, t, x, y, w) + 8;
      }
      g.text(this.font, Fmt.tr("§7STÄMME PRO SCHLAG", "§7LOGS PER HIT"), x, y, -7892824, false);
      y += 13;
      double sw = Foraging.sweep;
      for (Kind k : Kind.values()) {
         int max = k == Kind.PLAIN ? TreePlan.PLAIN_MAX : TreePlan.table(k).length;
         int n = sw < 0.0 ? 0 : TreePlan.logs(k, sw);
         int next = sw < 0.0 ? -1 : TreePlan.nextAt(k, sw);
         String name = k == Kind.PLAIN ? "Hub & Park" : k.label;
         boolean cur = t != null && t.kind == k;
         row(g, x, y, w, (cur ? "§6▸ §f" : "§f") + name + " §8" + TreePlan.technique(k),
            sw < 0.0 ? "?" : n + "/" + max + (next > 0 ? " §8+1 at " + next : " §8max"), SWEEP);
         bar(g, x, y + 11, w, n / (float)max, cur ? ACCENT : Theme.mix(ACCENT, -15789022, 0.45F));
         y += 21;
      }
      return y - y0 + 4;
   }

   private static int partColor(Tree t, int i) {
      if (t.kind == Kind.HELIX) {
         return t.part[i] == TreePlan.TRUNK ? 0xFFD9C08A : 0xFFA8453A;
      }
      return t.part[i] == TreePlan.TRUNK ? 0xFF8A6238 : t.part[i] == TreePlan.BRANCH ? 0xFFB98B55 : 0xFF6B4A3A;
   }

   /** Seitenansicht: vorderster Stamm je Feld, dazu die Stämme des nächsten Schlags und die Nummern des Solvers. */
   private int drawTree(GuiGraphicsExtractor g, Tree t, int x, int y, int w) {
      int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
      int[] hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
      for (int i = 0; i < t.n; i++) {
         int[] p = {t.x[i], t.y[i], t.z[i]};
         for (int k = 0; k < 3; k++) {
            lo[k] = Math.min(lo[k], p[k]);
            hi[k] = Math.max(hi[k], p[k]);
         }
      }
      boolean alongX = hi[0] - lo[0] >= hi[2] - lo[2];
      int cols = (alongX ? hi[0] - lo[0] : hi[2] - lo[2]) + 1;
      int rows = hi[1] - lo[1] + 1;
      int cell = Math.max(2, Math.min(12, Math.min((w - 120) / cols, 170 / rows)));
      int boxH = Math.max(86, Math.min(184, rows * cell + 14));
      Theme.box(g, x, y, w, boxH, 0xFF0D1410, -14735552);
      int gx = x + 10;
      int gy = y + boxH - 7;
      Map<Long, Integer> front = new HashMap<>();
      for (int i = 0; i < t.n; i++) {
         int u = alongX ? t.x[i] - lo[0] : t.z[i] - lo[2];
         int depth = alongX ? t.z[i] : t.x[i];
         long key = (long)u << 32 | t.y[i] - lo[1];
         Integer o = front.get(key);
         if (o == null || depth > (alongX ? t.z[o] : t.x[o])) {
            front.put(key, i);
         }
      }
      Plan p = Foraging.plan();
      Set<Integer> hit = new HashSet<>();
      if (p != null && !p.steps().isEmpty()) {
         for (int i : p.steps().get(0).logs()) {
            hit.add(i);
         }
      }
      ForagingConfig.Data d = ForagingConfig.D;
      int visible = Math.min(rows, (boxH - 10) / cell);
      for (Map.Entry<Long, Integer> e : front.entrySet()) {
         int row = (int)(e.getKey() & 0xFFFFFFFFL);
         if (row >= visible) {
            continue;
         }
         int i = e.getValue();
         int px = gx + (int)(e.getKey() >> 32) * cell;
         int py = gy - (row + 1) * cell;
         int c = partColor(t, i);
         if (hit.contains(i)) {
            c = Theme.mix(c, 0xFF000000 | d.previewColor, 0.65F);
         }
         g.fill(px, py, px + cell, py + cell, c);
         if (cell >= 5) {
            g.fill(px, py + cell - 1, px + cell, py + cell, Theme.mix(c, -16777216, 0.35F));
            g.fill(px + cell - 1, py, px + cell, py + cell, Theme.mix(c, -16777216, 0.25F));
         }
      }
      // gezählte Zielblöcke
      int show = p == null ? 0 : d.treeSolver ? Math.min(d.solverSteps, p.steps().size()) : 1;
      for (int s = show - 1; s >= 0; s--) {
         int b = p.steps().get(s).block();
         int row = t.y[b] - lo[1];
         if (row >= visible) {
            continue;
         }
         int px = gx + (alongX ? t.x[b] - lo[0] : t.z[b] - lo[2]) * cell;
         int py = gy - (row + 1) * cell;
         int bc = 0xFF000000 | d.bestColor;
         g.fill(px - 1, py - 1, px + cell + 1, py + cell + 1, s == 0 ? bc : Theme.mix(bc, 0xFF0D1410, 0.45F));
         if (d.treeSolver && cell >= 7) {
            String n = String.valueOf(s + 1);
            g.text(this.font, n, px + cell / 2 - this.font.width(n) / 2 + 1, py + cell / 2 - 3, -16316145, false);
         }
      }
      // rechts: Infos
      int tx = Math.max(gx + cols * cell + 10, x + w - 112);
      int ty = y + 8;
      g.text(this.font, "§l" + t.kind.label, tx, ty, ACCENT, false);
      ty += 13;
      g.text(this.font, "§f" + t.n + " §7logs", tx, ty, -1, false);
      ty += 11;
      g.text(this.font, "§f" + TreePlan.logs(t.kind, Foraging.sweep) + " §7per hit", tx, ty, -1, false);
      ty += 11;
      if (p != null && d.treeSolver) {
         g.text(this.font, "§e~" + p.hits() + " §7hits left", tx, ty, -1, false);
         ty += 11;
      }
      String next = Foraging.nextPart(t);
      if (!next.isEmpty()) {
         ty += 4;
         g.text(this.font, "§7Now:", tx, ty, -1, false);
         g.text(this.font, "§e" + next, tx, ty + 11, -1, false);
      }
      return boxH;
   }

   protected void settings(Opts o) {
      ForagingConfig.Data d = ForagingConfig.D;
      Runnable save = ForagingConfig::save;
      o.head(Fmt.tr("Vorschau", "Preview"));
      o.toggle(Fmt.tr("Mitgefällte Stämme", "Logs broken with it"), Fmt.tr("Färbt alles ein, was der anvisierte Schlag mitnimmt", "Colors everything your next hit takes along"),
         d.sweepPreview, () -> d.sweepPreview = !d.sweepPreview, save);
      o.toggle(Fmt.tr("Geworfene Axt", "Thrown axe"), Fmt.tr("Dasselbe am Wurfziel", "Same preview where a thrown axe lands"), d.throwPreview, () -> d.throwPreview = !d.throwPreview, save);
      o.color(Fmt.tr("Farbe", "Color"), () -> d.previewColor, c -> d.previewColor = c, save);
      o.stepper(Fmt.tr("Deckkraft", "Opacity"), null, () -> d.previewOpacity + "%", () -> d.previewOpacity = clampI(d.previewOpacity - 5, 10, 100),
         () -> d.previewOpacity = clampI(d.previewOpacity + 5, 10, 100), save);
      o.head(Fmt.tr("Bester Block", "Best block"));
      o.toggle(Fmt.tr("Besten Block markieren", "Highlight best block"), Fmt.tr("Bringt von deinem Platz aus am meisten", "Most efficient block you can hit from where you stand"),
         d.bestBlock, () -> d.bestBlock = !d.bestBlock, save);
      o.toggle(Fmt.tr("Baumsolver", "Tree solver"), Fmt.tr("Plant den ganzen Baum", "Plans the whole tree: right technique, fewest hits, no leftovers"),
         d.treeSolver, () -> d.treeSolver = !d.treeSolver, save);
      o.stepper(Fmt.tr("Gezeigte Schläge", "Hits shown"), Fmt.tr("Nummern 1 bis 3 am Baum", "Numbers 1 to 3 on the tree"), () -> String.valueOf(d.solverSteps),
         () -> d.solverSteps = clampI(d.solverSteps - 1, 1, 3), () -> d.solverSteps = clampI(d.solverSteps + 1, 1, 3), save);
      o.color(Fmt.tr("Farbe", "Color"), () -> d.bestColor, c -> d.bestColor = c, save);
      o.stepper(Fmt.tr("Deckkraft", "Opacity"), null, () -> d.bestOpacity + "%", () -> d.bestOpacity = clampI(d.bestOpacity - 5, 10, 100),
         () -> d.bestOpacity = clampI(d.bestOpacity + 5, 10, 100), save);
      o.toggle(Fmt.tr("Beschriftung", "Labels"), null, d.blockLabels, () -> d.blockLabels = !d.blockLabels, save);
      o.head(Fmt.tr("Allgemein", "General"));
      o.toggle(Fmt.tr("Durch Blätter sichtbar", "See through leaves"), null, d.seeThrough, () -> d.seeThrough = !d.seeThrough, save);
      o.toggle(Fmt.tr("Nur mit Axt", "Only with an axe"), null, d.onlyWithAxe, () -> d.onlyWithAxe = !d.onlyWithAxe, save);
      o.stepper("Sweep", Fmt.tr("Auto = aus der Tab-Liste", "Auto = read from the tab list"), () -> d.manualSweep == 0 ? "Auto" : String.valueOf(d.manualSweep),
         () -> d.manualSweep = clampI(d.manualSweep - 10, 0, 2500), () -> d.manualSweep = clampI(d.manualSweep + 10, 0, 2500), save);
      o.head(Fmt.tr("Fenster", "Window"));
      o.toggle(Fmt.tr("Foraging-Fenster", "Foraging window"), null, d.hud, () -> d.hud = !d.hud, save);
      o.toggle(Fmt.tr("Inventar mitzählen", "Count inventory"), null, d.inventory, () -> d.inventory = !d.inventory, save);
      o.stepper(Fmt.tr("Top-Items", "Top items"), null, () -> String.valueOf(d.topItems), () -> d.topItems = clampI(d.topItems - 1, 0, 10),
         () -> d.topItems = clampI(d.topItems + 1, 0, 10), save);
      o.toggle(Fmt.tr("Ausblenden ohne Hacken", "Hide when not chopping"), Fmt.tr("Nach 45 s ohne Stamm", "After 45s without a log"), d.autoHide, () -> d.autoHide = !d.autoHide, save);
      o.note("§8/skynetfo solver = solver on/off");
      o.note("§8Reset: /skynetfo reset, or open chat and click ↺");
   }

   protected void resetSession() {
      Foraging.reset();
   }

   protected void particles(GuiGraphicsExtractor g, long now, Random r) {
      int[] cols = {0xFF6FBF4A, 0xFFD6924A, 0xFF9AD05A, 0xFFE0B15A};
      for (int i = 0; i < 34; i++) {
         float sx = r.nextFloat() * this.width;
         float sp = 6.0F + r.nextFloat() * 10.0F;
         float ph = r.nextFloat() * 1000.0F;
         float y = (now % 3600000L / 1000.0F * sp + ph * 3.0F) % (this.height + 20) - 10;
         int x = (int)(sx + Math.sin(now / 1100.0 + ph) * 18.0);
         int c = Theme.alpha(cols[i % cols.length], (int)(45.0 + 55.0 * Math.abs(Math.sin(now / 800.0 + ph))));
         Boxes.add(x + 1, (int)y, x + 4, (int)y + 1, c);
         Boxes.add(x, (int)y + 1, x + 4, (int)y + 3, c);
         Boxes.add(x, (int)y + 3, x + 2, (int)y + 4, c);
      }
      Boxes.flush(g);
   }
}
