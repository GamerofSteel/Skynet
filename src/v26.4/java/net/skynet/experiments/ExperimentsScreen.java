package net.skynet.experiments;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.Fmt;
import net.skynet.UiScale;
import net.skynet.common.Chrome;
import net.skynet.gui.Theme;

/**
 * Experiments-Menü im Modul-Look: links Übersicht der Superpairs-Runs, Mitte alle bisher aufgedeckten Belohnungen je
 * Stufe mit deiner eigenen Quote (in wie vielen Runs gefunden / gesehen), rechts die Solver-Schalter.
 * Die Quoten stammen nur aus deinen Runs ({@link ExpConfig.Run}), nicht aus offiziellen Tabellen.
 */
public class ExperimentsScreen extends Screen {
   private static final int AC = -3703297;
   private final List<Hit> hits = new ArrayList<>();
   private final long opened = System.currentTimeMillis();
   private static int tierSel = 0;
   private double scroll;
   private int maxScroll;
   private float f = 1.0F;
   private int W;
   private int H;
   private static final Map<String, ItemStack> ICONS = new HashMap<>();

   public ExperimentsScreen() {
      super(Component.literal("SkyNet Experiments"));
   }

   @Override
   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      Chrome.background(g, this.width, this.height, AC);
   }

   private Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r));
   }

   /** Gruppen-Name: Mengenangaben vorne/hinten weg („+25,000 Enchanting Exp“ → „Enchanting Exp“). */
   static String norm(String n) {
      String s = n.replaceAll("^\\+?[\\d.,]+[kKmM]?\\s+", "").replaceAll("\\s+x?\\d+x?$", "").trim();
      return s.isEmpty() ? n : s;
   }

   private static ItemStack icon(String id) {
      String key = id == null ? "" : id;
      ItemStack r = ICONS.computeIfAbsent(key, k -> {
         try {
            Identifier rid = Identifier.withDefaultNamespace(k);
            if (!k.isEmpty() && BuiltInRegistries.ITEM.containsKey(rid)) {
               return net.skynet.common.Chrome.stack((Item)BuiltInRegistries.ITEM.getValue(rid));
            }
         } catch (RuntimeException ignored) {
         }
         return net.skynet.common.Chrome.stack(Items.EXPERIENCE_BOTTLE);
      });
      if (r.isEmpty()) {
         ICONS.remove(key);
      }
      return r;
   }

   /** Stufen in der Reihenfolge ihres ersten Auftretens. */
   private static List<String> tiers(List<ExpConfig.Run> runs) {
      Set<String> s = new LinkedHashSet<>();
      for (ExpConfig.Run r : runs) {
         s.add(r.tier == null || r.tier.isEmpty() ? "?" : r.tier);
      }
      return new ArrayList<>(s);
   }

   /** name → {gefunden in Runs, gesehen in Runs}, dazu Icon-ID. */
   private static Map<String, int[]> rates(List<ExpConfig.Run> runs, Map<String, String> ids) {
      Map<String, int[]> m = new LinkedHashMap<>();
      for (ExpConfig.Run r : runs) {
         Set<String> won = new LinkedHashSet<>(), seen = new LinkedHashSet<>();
         for (String n : r.won) {
            if (!Experiments.powerUp(n)) {
               won.add(norm(n));
            }
         }
         for (String n : r.seen) {
            if (!Experiments.powerUp(n)) {
               seen.add(norm(n));
               if (r.ids != null && r.ids.get(n) != null) {
                  ids.putIfAbsent(norm(n), r.ids.get(n));
               }
            }
         }
         for (String n : seen) {
            int[] a = m.computeIfAbsent(n, k -> new int[2]);
            a[1]++;
            if (won.contains(n)) {
               a[0]++;
            }
         }
      }
      return m;
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - Chrome.ease(this.opened)) * 14.0F);
      List<ExpConfig.Run> all = ExpConfig.D.runs == null ? List.of() : ExpConfig.D.runs;
      List<String> tiers = tiers(all);
      String[] tabs = new String[tiers.size() + 1];
      tabs[0] = Fmt.tr("Alle", "All");
      for (int i = 0; i < tiers.size(); i++) {
         tabs[i + 1] = tiers.get(i);
      }
      tierSel = Math.max(0, Math.min(tierSel, tabs.length - 1));
      List<ExpConfig.Run> runs = new ArrayList<>();
      for (ExpConfig.Run r : all) {
         if (tierSel == 0 || tabs[tierSel].equals(r.tier == null || r.tier.isEmpty() ? "?" : r.tier)) {
            runs.add(r);
         }
      }
      long wonAll = 0L;
      for (ExpConfig.Run r : all) {
         for (String n : r.won) {
            if (!Experiments.powerUp(n)) {
               wonAll++;
            }
         }
      }
      Chrome.header(g, this.font, this.W, "experiments", net.skynet.common.Chrome.stack(Items.ENCHANTING_TABLE), "Experiments",
         Fmt.tr("Superpairs · Chronomatron · Ultrasequencer", "Superpairs · Chronomatron · Ultrasequencer"), AC,
         all.isEmpty()
            ? Fmt.tr("§7Noch keine Superpairs-Runs – spiel eins am Experimentation Table", "§7No Superpairs runs yet – play one at the Experimentation Table")
            : Fmt.tr("§7Quoten aus deinen eigenen Runs", "§7Rates from your own runs"),
         new String[][]{{"Runs", String.valueOf(all.size())}, {Fmt.tr("Belohnungen", "Rewards"), String.valueOf(wonAll)}},
         mx, my, this.adder());
      Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), "experiments", null, this::onClose);
      Chrome.Cols C = Chrome.cols(this.W, this.H);
      this.overview(g, C.lx, C.top, C.lw, C.ch, all, tiers);
      this.drops(g, C.mx, C.top, C.mw, C.ch, runs, tabs, mx, my);
      this.solver(g, C.rx, C.top, C.rw, C.ch, mx, my);
      g.pose().popMatrix();
   }

   private void row(GuiGraphicsExtractor g, int x, int y, int w, String k, String v, int vc) {
      g.text(this.font, net.skynet.common.Theme.fit(this.font, k, w - this.font.width(v) - 8), x, y, -7892824, false);
      g.text(this.font, v, x + w - this.font.width(v), y, vc, false);
   }

   private void overview(GuiGraphicsExtractor g, int x, int y, int w, int h, List<ExpConfig.Run> all, List<String> tiers) {
      Chrome.card(g, this.font, x, y, w, h, Fmt.tr("Übersicht", "Overview"), AC);
      int ix = x + 12, iw = w - 24, ry = y + 28;
      this.row(g, ix, ry, iw, Fmt.tr("Superpairs-Runs", "Superpairs runs"), String.valueOf(all.size()), -1446409);
      ry += 12;
      for (String t : tiers) {
         int n = 0;
         for (ExpConfig.Run r : all) {
            if (t.equals(r.tier == null || r.tier.isEmpty() ? "?" : r.tier)) {
               n++;
            }
         }
         this.row(g, ix + 8, ry, iw - 8, t, String.valueOf(n), -1446409);
         ry += 12;
      }
      if (all.isEmpty()) {
         g.text(this.font, Fmt.tr("Sobald du Superpairs spielst,", "Once you play Superpairs,"), ix, ry + 6, -10656384, false);
         g.text(this.font, Fmt.tr("landen hier deine Belohnungen.", "your rewards show up here."), ix, ry + 18, -10656384, false);
         return;
      }
      ExpConfig.Run last = all.get(all.size() - 1);
      ry += 8;
      g.text(this.font, Fmt.tr("LETZTER RUN", "LAST RUN"), ix, ry, -10390, false);
      ry += 12;
      this.row(g, ix, ry, iw, (last.tier == null ? "?" : last.tier), new SimpleDateFormat("dd.MM. HH:mm").format(new Date(last.at)), -1446409);
      ry += 14;
      for (String n : last.won) {
         if (Experiments.powerUp(n) || ry > y + h - 16) {
            continue;
         }
         g.item(icon(last.ids == null ? null : last.ids.get(n)), ix, ry - 4);
         g.text(this.font, net.skynet.common.Theme.fit(this.font, n, iw - 20), ix + 20, ry, -1446409, false);
         ry += 18;
      }
      if (last.won.stream().allMatch(Experiments::powerUp)) {
         g.text(this.font, Fmt.tr("Keine Paare gefunden", "No pairs found"), ix, ry, -10656384, false);
      }
   }

   private void drops(GuiGraphicsExtractor g, int x, int y, int w, int h, List<ExpConfig.Run> runs, String[] tabs, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, Fmt.tr("Drops & Quoten", "Drops & rates"), AC);
      Chrome.subTabs(g, this.font, x + w, y, tabs, tierSel, AC, mx, my, this.adder(), i -> {
         tierSel = i;
         this.scroll = 0.0;
      });
      Map<String, String> ids = new HashMap<>();
      Map<String, int[]> m = rates(runs, ids);
      List<Map.Entry<String, int[]>> list = new ArrayList<>(m.entrySet());
      list.sort((a, b) -> b.getValue()[0] != a.getValue()[0] ? Integer.compare(b.getValue()[0], a.getValue()[0]) : Integer.compare(b.getValue()[1], a.getValue()[1]));
      int top = y + 26, viewH = h - 32, rh = 26;
      if (list.isEmpty()) {
         g.text(this.font, Fmt.tr("Noch keine Drops in dieser Auswahl", "No drops in this selection yet"), x + 12, top + 4, -10656384, false);
         return;
      }
      int used = list.size() * rh;
      this.maxScroll = Math.max(0, used - viewH);
      this.scroll = Math.max(0.0, Math.min(this.scroll, this.maxScroll));
      g.enableScissor(x + 1, top, x + w - 1, top + viewH);
      int n = Math.max(1, runs.size());
      for (int i = 0; i < list.size(); i++) {
         int ry = top + i * rh - (int)this.scroll;
         if (ry + rh < top || ry > top + viewH) {
            continue;
         }
         String name = list.get(i).getKey();
         int won = list.get(i).getValue()[0], seen = list.get(i).getValue()[1];
         double pw = won / (double)n, ps = seen / (double)n;
         Theme.box(g, x + 8, ry, w - 22, rh - 3, -15393746, -14735552);
         g.item(icon(ids.get(name)), x + 12, ry + 3);
         String pct = String.format(java.util.Locale.ROOT, "%.1f%%", pw * 100.0);
         int pctW = this.font.width(pct);
         g.text(this.font, net.skynet.common.Theme.fit(this.font, name, w - 70 - pctW), x + 32, ry + 3, -1446409, false);
         g.text(this.font, pct, x + w - 18 - pctW, ry + 3, won > 0 ? -11741571 : -10656384, false);
         String sub = Fmt.tr(won + "× gefunden · gesehen in " + Math.round(ps * 100) + "% der Runs",
            won + "× found · seen in " + Math.round(ps * 100) + "% of runs");
         g.text(this.font, net.skynet.common.Theme.fit(this.font, sub, w - 120), x + 32, ry + 13, -10656384, false);
         // Balken: gefunden (Akzent) über gesehen (grau)
         int bx = x + w - 90, bw = 70, by = ry + 15;
         Theme.round(g, bx, by, bw, 3, Theme.alpha(-13945515, 200));
         Theme.round(g, bx, by, Math.max(2, (int)(bw * ps)), 3, Theme.alpha(-7892824, 150));
         if (won > 0) {
            Theme.round(g, bx, by, Math.max(2, (int)(bw * pw)), 3, AC);
         }
      }
      g.disableScissor();
      Chrome.scrollbar(g, x + w - 6, top, viewH, this.scroll, used, AC);
   }

   private void solver(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, "Solver", AC);
      ExpConfig.Data d = ExpConfig.D;
      int ix = x + 12, iw = w - 24, ry = y + 28;
      Object[][] rows = {
         {"Chronomatron", Fmt.tr("Reihenfolge merken, nächsten Slot markieren", "Remember the order, mark the next slot"), d.chronomatron, (Runnable)() -> d.chronomatron = !d.chronomatron},
         {"Ultrasequencer", Fmt.tr("Zahlen merken, Reihenfolge anzeigen", "Remember numbers, show the order"), d.ultrasequencer, (Runnable)() -> d.ultrasequencer = !d.ultrasequencer},
         {"Superpairs", Fmt.tr("Aufgedeckte Items merken, Paare markieren", "Remember revealed items, mark pairs"), d.superpairs, (Runnable)() -> d.superpairs = !d.superpairs},
         {Fmt.tr("Töne", "Sounds"), Fmt.tr("Ton zum richtigen Klick-Zeitpunkt", "Sound when it's time to click"), d.sounds, (Runnable)() -> d.sounds = !d.sounds}
      };
      for (Object[] r : rows) {
         boolean on = (Boolean)r[2];
         boolean hov = mx >= ix - 4 && mx < ix + iw + 4 && my >= ry - 3 && my < ry + 25;
         Chrome.rowBox(g, ix - 4, ry - 3, iw + 8, 28, on, hov, AC);
         g.text(this.font, (String)r[0], ix + 2, ry + 1, -1446409, false);
         g.text(this.font, net.skynet.common.Theme.fit(this.font, (String)r[1], iw - 34), ix + 2, ry + 12, -10656384, false);
         Chrome.switchAt(g, ix + iw - 22, ry + 6, on, true, AC);
         Runnable act = (Runnable)r[3];
         this.hits.add(new Hit(ix - 4, ry - 3, iw + 8, 28, () -> {
            act.run();
            ExpConfig.save();
         }));
         ry += 32;
      }
      // Vorschau: wie viele kommende Klicks markiert werden
      boolean hov = mx >= ix - 4 && mx < ix + iw + 4 && my >= ry - 3 && my < ry + 25;
      Chrome.rowBox(g, ix - 4, ry - 3, iw + 8, 28, true, hov, AC);
      g.text(this.font, Fmt.tr("Vorschau", "Lookahead"), ix + 2, ry + 1, -1446409, false);
      g.text(this.font, net.skynet.common.Theme.fit(this.font, Fmt.tr("Markierte kommende Klicks (Klick = ändern)", "Upcoming clicks marked (click to change)"), iw - 34), ix + 2, ry + 12, -10656384, false);
      String lv = String.valueOf(Math.max(1, Math.min(3, d.lookahead)));
      g.text(this.font, lv, ix + iw - 6 - this.font.width(lv), ry + 6, -10390, false);
      this.hits.add(new Hit(ix - 4, ry - 3, iw + 8, 28, () -> {
         d.lookahead = d.lookahead % 3 + 1;
         ExpConfig.save();
      }));
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      double mx = e.x() * this.f;
      double my = e.y() * this.f;
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }
      return super.mouseClicked(e, doubled);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.scroll = Math.max(0.0, Math.min(this.maxScroll, this.scroll - v * 30.0));
      return true;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
