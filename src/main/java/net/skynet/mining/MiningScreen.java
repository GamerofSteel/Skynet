package net.skynet.mining;

import net.skynet.gui.Boxes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.Fmt;
import net.skynet.common.ItemSession;
import net.skynet.common.SkillScreen;
import net.skynet.common.World;
import net.skynet.gui.Theme;

/** SkyNet Mining-Menü (Taste H / /skynetmi menu). */
public class MiningScreen extends SkillScreen {
   private static final int[] GEMS = {-43691, -5636096, -16733696, -11141121, -22016, -256, -16711681, -1};

   public MiningScreen(Screen parent) {
      super("SkyNet Mining", parent);
   }

   protected String id() {
      return "mining";
   }

   protected String name() {
      return "Mining";
   }

   protected String tagline() {
      return Fmt.tr("Gemstones · Powder · Corpses", "Gemstones · Powder · Corpses");
   }

   protected int accent() {
      return -11141121;
   }

   protected ItemStack icon() {
      return net.skynet.common.Chrome.stack(Items.DIAMOND_PICKAXE);
   }

   protected String status() {
      return World.inMines()
         ? Fmt.tr("§aDu bist in den Minen", "§aYou are in the mines") + " §7· " + World.area() + (Mining.SESSION.idle() ? " §8· pausiert" : " §a· läuft")
         : Fmt.tr("§7Nicht in den Minen – das Fenster erscheint dort automatisch", "§7Not in the mines – the window appears there automatically");
   }

   protected String[][] chips() {
      ItemSession s = Mining.SESSION;
      return new String[][]{
         {"Gems", ItemSession.num(s.items(Mining::isGem))},
         {"Corpses", String.valueOf(Mining.sessionCorpses)},
         {net.skynet.Fmt.tr("Zeit", "Time"), ItemSession.time(s.activeMs)},
         {"Coins/h", ItemSession.coinsFmt(s.perHour(s.estCoins()))}
      };
   }

   protected void left(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      ItemSession s = Mining.SESSION;
      double c = s.estCoins();
      long gems = s.items(Mining::isGem);
      int tw = (w - 6) / 2;
      tile(g, x, y, tw, 38, "Coins/h", ItemSession.coinsFmt(s.perHour(c)), -10390);
      tile(g, x + tw + 6, y, tw, 38, "Gems/h", ItemSession.num(s.perHour(gems)), -43521);
      tile(g, x, y + 44, tw, 38, Fmt.tr("Session", "Session"), ItemSession.coinsFmt(c), -18905);
      tile(g, x + tw + 6, y + 44, tw, 38, Fmt.tr("Aktiv", "Active"), ItemSession.time(s.activeMs), -1446409);
      int yy = y + 92;
      if (!Mining.POWDER.isEmpty()) {
         g.text(this.font, "§7POWDER / H", x, yy, -7892824, false);
         yy += 12;
         for (Map.Entry<String, Long> e : Mining.POWDER.entrySet()) {
            int col = e.getKey().equals("Mithril") ? -16733696 : (e.getKey().equals("Gemstone") ? -43521 : -11141121);
            row(g, x, yy, w, e.getKey(), ItemSession.num(s.perHour(e.getValue())), col);
            bar(g, x, yy + 10, w, (float)Math.min(1.0, s.perHour(e.getValue()) / 400_000.0), col);
            yy += 17;
         }
         yy += 4;
      }
      g.text(this.font, Fmt.tr("§7TOP-ITEMS", "§7TOP ITEMS"), x, yy, -7892824, false);
      yy += 12;
      List<Map.Entry<String, Long>> top = s.top(8);
      if (top.isEmpty()) {
         g.text(this.font, Fmt.tr("§8Bau etwas ab, um zu starten…", "§8Mine something to start…"), x, yy, -10656384, false);
      }
      long max = top.isEmpty() ? 1L : Math.max(1L, top.get(0).getValue());
      for (Map.Entry<String, Long> e : top) {
         if (yy > y + h - 12) {
            break;
         }
         double p = ItemSession.price(e.getKey());
         int col = Mining.isGem(e.getKey()) ? GEMS[Math.abs(e.getKey().hashCode()) % GEMS.length] : -1446409;
         row(g, x, yy, w, "§f" + e.getKey() + " §7×" + ItemSession.num(e.getValue()), Double.isNaN(p) ? "–" : ItemSession.coinsFmt(p * e.getValue()), -10390);
         bar(g, x, yy + 10, w, e.getValue() / (float)max, col);
         yy += 16;
      }
   }

   protected String middleTitle() {
      return Fmt.tr("Corpses · Lebenszeit", "Corpses · lifetime");
   }

   protected int middle(GuiGraphicsExtractor g, int x, int y, int w) {
      int y0 = y;
      int tw = (w - 6) / 2;
      tile(g, x, y, tw, 36, Fmt.tr("Corpses (Session)", "Corpses (session)"), String.valueOf(Mining.sessionCorpses), -11141121);
      tile(g, x + tw + 6, y, tw, 36, Fmt.tr("Profit (Session)", "Profit (session)"), Mining.sign(Mining.sessionCorpseProfit), Mining.sessionCorpseProfit >= 0 ? -11141291 : -43691);
      y += 44;
      if (!Mining.lastCorpse.isEmpty()) {
         g.text(this.font, Fmt.tr("§7Zuletzt: ", "§7Last: ") + Mining.lastCorpse, x, y, -1, false);
         y += 14;
      }
      g.text(this.font, Fmt.tr("§7TYP          ANZAHL   SCHLÜSSEL        PROFIT", "§7TYPE         COUNT    KEY              PROFIT"), x, y, -7892824, false);
      y += 12;
      String[] types = {"Lapis", "Umber", "Tungsten", "Vanguard"};
      List<String> all = new ArrayList<>(List.of(types));
      for (String k : MiningConfig.D.corpses.keySet()) {
         if (!all.contains(k)) {
            all.add(k);
         }
      }
      double sum = 0.0;
      long cnt = 0L;
      for (String t : all) {
         long n = MiningConfig.D.corpses.getOrDefault(t, 0L);
         double p = MiningConfig.D.corpseProfit.getOrDefault(t, 0.0);
         sum += p;
         cnt += n;
         boolean hov = over(x - 4, y - 3, w + 8, 16);
         if (hov) {
            g.fill(x - 4, y - 3, x + w + 4, y + 12, Theme.alpha(accent(), 30));
         }
         g.text(this.font, Mining.color(t) + t, x, y, -1, false);
         g.text(this.font, "§f" + n, x + 78, y, -1, false);
         String key = Mining.keyFor(t);
         g.text(this.font, key == null ? "§8—" : "§7" + key, x + 126, y, -1, false);
         String ps = Mining.sign(p);
         g.text(this.font, (p >= 0 ? "§6" : "§c") + ps, x + w - this.font.width(ps), y, -1, false);
         if (n > 0 && hov) {
            this.tip = List.of(
               net.minecraft.network.chat.Component.literal(t + " Corpse"),
               net.minecraft.network.chat.Component.literal("§7Ø " + Fmt.tr("pro Corpse: ", "per corpse: ") + "§6" + Mining.sign(p / n))
            );
         }
         y += 16;
      }
      g.fill(x, y, x + w, y + 1, Theme.alpha(-1, 30));
      y += 5;
      g.text(this.font, "§fΣ " + cnt, x + 78, y, -1, false);
      String ss = Mining.sign(sum);
      g.text(this.font, "§6" + ss, x + w - this.font.width(ss), y, -1, false);
      y += 20;
      g.text(this.font, Fmt.tr("§7SO FUNKTIONIERT'S", "§7HOW IT WORKS"), x, y, -7892824, false);
      y += 12;
      for (String l : new String[]{
         Fmt.tr("§8• Sack-Meldungen + Inventar zählen jedes Item", "§8• Sack messages + inventory count every item"),
         Fmt.tr("§8• Preise: Bazaar/AH, alle 5 min aktualisiert", "§8• Prices: bazaar/AH, refreshed every 5 min"),
         Fmt.tr("§8• Corpse: Loot-Wert minus Schlüssel = Profit", "§8• Corpse: loot value minus key = profit"),
         Fmt.tr("§8• Powder/h aus der Tab-Liste (nur in den Minen)", "§8• Powder/h from the tab list (mines only)")
      }) {
         g.text(this.font, net.skynet.common.Theme.fit(this.font, l, w), x, y, -1, false);
         y += 11;
      }
      return y - y0 + 6;
   }

   protected void settings(Opts o) {
      MiningConfig.Data d = MiningConfig.D;
      Runnable save = MiningConfig::save;
      o.head(Fmt.tr("Fenster", "Window"));
      o.toggle(Fmt.tr("Mining-Fenster", "Mining window"), Fmt.tr("Coins/h, Gems/h, Powder und Top-Items im HUD", "Coins/h, gems/h, powder and top items on the HUD"), d.hud, () -> d.hud = !d.hud, save);
      o.toggle(Fmt.tr("Nur Gemstones zählen", "Count gemstones only"), Fmt.tr("Erz, Kobblestone usw. ignorieren", "Ignore ores, cobblestone etc."), d.gemstonesOnly, () -> d.gemstonesOnly = !d.gemstonesOnly, save);
      o.toggle("Powder/h", Fmt.tr("Mithril-, Gemstone- und Glacite-Powder pro Stunde", "Mithril, gemstone and glacite powder per hour"), d.powder, () -> d.powder = !d.powder, save);
      o.toggle(Fmt.tr("Inventar mitzählen", "Count inventory"), Fmt.tr("Neben Sack-Meldungen auch Items im Inventar zählen", "Also count inventory items besides sack messages"), d.inventory, () -> d.inventory = !d.inventory, save);
      o.stepper(Fmt.tr("Top-Items", "Top items"), Fmt.tr("Wie viele Items das Fenster zeigt (0 = keine)", "How many items the window lists (0 = none)"),
         () -> String.valueOf(d.topItems), () -> d.topItems = clampI(d.topItems - 1, 0, 10), () -> d.topItems = clampI(d.topItems + 1, 0, 10), save);
      o.toggle(Fmt.tr("Pausiert ausblenden", "Hide while paused"), Fmt.tr("Fenster weg, wenn du gerade nicht minst", "Hide the window while you are not mining"), d.hideIdle, () -> d.hideIdle = !d.hideIdle, save);
      o.head(Fmt.tr("Helfer", "Helpers"));
      o.toggle(Fmt.tr("Commission-Orte", "Commission locations"), Fmt.tr("Dwarven Mines und Glacite Tunnels, fertig: Emissaries", "Dwarven Mines and Glacite Tunnels, emissaries when done"), d.commissionMarks, () -> d.commissionMarks = !d.commissionMarks, save);
      o.toggle(Fmt.tr("Fossil-Solver", "Fossil solver"), Fmt.tr("Zeigt im Fossil Excavator die Chance je Feld", "Shows the chance of every tile in the Fossil Excavator"), d.fossilSolver, () -> d.fossilSolver = !d.fossilSolver, save);
      o.toggle(Fmt.tr("Corpses markieren", "Mark corpses"), Fmt.tr("Im Mineshaft, sobald du sie siehst oder jemand sie teilt", "In the Mineshaft, once you see them or someone shares them"), d.corpseFinder, () -> d.corpseFinder = !d.corpseFinder, save);
      o.toggle(Fmt.tr("Teppiche markieren", "Mark carpets"), Fmt.tr("Dwarven Mines, im Umkreis von 15 Blöcken", "Dwarven Mines, within 15 blocks"), d.carpets, () -> d.carpets = !d.carpets, save);
      o.toggle(Fmt.tr("Schatztruhen markieren", "Mark treasure chests"), Fmt.tr("Crystal Hollows, mit Zielpunkt fürs Schloss", "Crystal Hollows, with the aim point for the lock"), d.chestFinder, () -> d.chestFinder = !d.chestFinder, save);
      o.head("Corpses");
      o.toggle(Fmt.tr("Corpse-Tracker", "Corpse tracker"), Fmt.tr("Loot jedes geöffneten Corpses auswerten", "Evaluate the loot of every opened corpse"), d.corpseTracker, () -> d.corpseTracker = !d.corpseTracker, save);
      o.toggle(Fmt.tr("Schlüsselkosten abziehen", "Subtract key cost"), "Umber/Tungsten/Skeleton Key", d.corpseKeyCost, () -> d.corpseKeyCost = !d.corpseKeyCost, save);
      o.toggle(Fmt.tr("Zusammenfassung im Chat", "Summary in chat"), null, d.corpseChat, () -> d.corpseChat = !d.corpseChat, save);
      o.toggle(Fmt.tr("Großer Titel", "Big title"), Fmt.tr("Titel + Ton mit dem Profit beim Öffnen", "Title + sound with the profit when opened"), d.corpseTitle, () -> d.corpseTitle = !d.corpseTitle, save);
      o.toggle(Fmt.tr("Letzten Corpse zeigen", "Show last corpse"), null, d.showLastCorpse, () -> d.showLastCorpse = !d.showLastCorpse, save);
      o.note(Fmt.tr("§8/skynetmi debug = Erkennung prüfen", "§8/skynetmi debug = check detection"));
   }

   protected void resetSession() {
      Mining.reset();
   }

   protected void particles(GuiGraphicsExtractor g, long now, Random r) {
      for (int i = 0; i < 40; i++) {
         float sx = r.nextFloat() * this.width;
         float sp = 8.0F + r.nextFloat() * 16.0F;
         float ph = r.nextFloat() * 1000.0F;
         float y = (now % 3600000L / 1000.0F * sp + ph * 3.0F) % (this.height + 20) - 10;
         int c = GEMS[i % GEMS.length];
         int a = (int)(40.0 + 80.0 * Math.abs(Math.sin(now / 500.0 + ph)));
         int x = (int)(sx + Math.sin(now / 1500.0 + ph) * 4.0);
         Boxes.add(x, (int)y, x + 2, (int)y + 2, Theme.alpha(c, a));
         Boxes.add(x - 1, (int)y + 1, x + 3, (int)y + 1 + 1, Theme.alpha(c, a / 2));
      }
      Boxes.flush(g);
   }
}
