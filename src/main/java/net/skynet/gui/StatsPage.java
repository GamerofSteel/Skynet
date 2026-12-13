package net.skynet.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.Fmt;

/**
 * Alle gespeicherten Tracker an einem Ort (Hauptmenü O → „Stats“, /skynet stats): Slayer, Zealots, Dungeons, Diana,
 * Crystal Hollows, Fishing, Mining, Farming, Money. Liest nur die Configs der Module, verändert nichts. Wird höchstens
 * alle 2 s neu aufgebaut; jeder Bereich ist für sich abgesichert, ein kaputter Tracker blendet nur seinen Bereich aus.
 */
public class StatsPage extends Page {
   private static final int MUTED = -7892824, TEXT = -1446409, GREEN = -11741571, RED = -42920, GOLD = -11410;
   private static final int ROW = 12, HEAD = 24;

   public record Row(String label, String value, int color) {
   }

   public record Sec(String id, String icon, int color, String title, List<Row> rows) {
   }

   private boolean handedOff;
   private List<Sec> secs = List.of();
   private long builtAt;
   private double scroll;
   private int total;

   @Override
   public String eyebrow() {
      return "TRACKER";
   }

   @Override
   public String titleA() {
      return "Stats";
   }

   @Override
   public String subtitle() {
      return Fmt.tr("Alle Tracker an einem Ort", "All trackers in one place");
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      if (!this.handedOff) {
         // Fallback (gespeicherter lastTab): Reiter Stats führt ins Stats-Menü im Modul-Look
         this.handedOff = true;
         net.minecraft.client.Minecraft.getInstance().gui.setScreen(new net.skynet.common.StatsScreen());
         return;
      }
      long now = System.currentTimeMillis();
      if (now - this.builtAt > 2000L) {
         this.secs = build();
         this.builtAt = now;
      }
      Theme.card(g, this.x, this.y, this.w, this.h);
      int pad = 10, gap = 8;
      int cols = this.w >= 440 ? 2 : 1;
      int cw = (this.w - pad * 2 - gap * (cols - 1)) / cols;
      int[] colY = new int[cols];
      int top = this.y + pad;
      int viewH = this.h - pad * 2;
      this.scroll = Math.max(0.0, Math.min(this.scroll, Math.max(0, this.total - viewH)));
      g.enableScissor(this.x + 1, top, this.x + this.w - 1, top + viewH);
      for (Sec s : this.secs) {
         int c = 0;
         for (int i = 1; i < cols; i++) {
            if (colY[i] < colY[c]) {
               c = i;
            }
         }
         int sh = HEAD + Math.max(1, s.rows().size()) * ROW + 6;
         int sx = this.x + pad + c * (cw + gap);
         int sy = top + colY[c] - (int)this.scroll;
         if (sy + sh > top && sy < top + viewH) {
            drawSec(g, s, sx, sy, cw, sh);
         }
         colY[c] += sh + gap;
      }
      g.disableScissor();
      int max = 0;
      for (int v : colY) {
         max = Math.max(max, v);
      }
      this.total = max;
      if (this.total > viewH) {
         // Scrollbalken
         int bh = Math.max(16, viewH * viewH / this.total);
         int by = top + (int)((viewH - bh) * (this.scroll / Math.max(1, this.total - viewH)));
         Theme.rrect(g, this.x + this.w - 5, by, 3, bh, 1, Theme.alpha(MUTED, 120));
      }
   }

   private void drawSec(GuiGraphicsExtractor g, Sec s, int sx, int sy, int sw, int sh) {
      Theme.box(g, sx, sy, sw, sh, Theme.alpha(-16118246, 128), -14735552);
      Theme.cardHead(g, this.font, sx + 6, sy + 5, s.icon(), s.color(), s.title());
      int ry = sy + HEAD;
      if (s.rows().isEmpty()) {
         g.text(this.font, Fmt.tr("Noch nichts getrackt", "Nothing tracked yet"), sx + 10, ry, MUTED, false);
         return;
      }
      for (Row r : s.rows()) {
         int vw = this.font.width(r.value());
         g.text(this.font, Theme.fit(this.font, r.label(), sw - 26 - vw), sx + 10, ry, MUTED, false);
         g.text(this.font, r.value(), sx + sw - 10 - vw, ry, r.color(), false);
         ry += ROW;
      }
   }

   @Override
   public boolean scroll(double mx, double my, double v) {
      this.scroll -= v * 24.0;
      return true;
   }

   // ---------------------------------------------------------------- Daten

   public static List<Sec> build() {
      List<Sec> out = new ArrayList<>();
      // Hypixel-Profil (über die vorhandene Profil-Ladung, höchstens alle 60 s neu)
      net.skynet.Profiles.loadMine(false);
      net.skynet.Profiles.Prof p = net.skynet.Profiles.mine;
      if (p == null) {
         List<Row> wait = new ArrayList<>();
         String st = net.skynet.Profiles.mineStatus;
         wait.add(new Row(st == null || st.isEmpty() ? Fmt.tr("Profil wird geladen …", "Loading profile …") : Fmt.stripColor(st), "", MUTED));
         out.add(new Sec("profile", "P", -18905, Fmt.tr("Hypixel-Profil", "Hypixel profile"), wait));
      } else {
         net.skynet.ProfileStats ps = net.skynet.ProfileStats.of(p);
         sec(out, "profile", "P", -18905, Fmt.tr("Hypixel-Profil", "Hypixel profile"), r -> profile(r, p, ps));
         sec(out, "skills", "S", -11141291, "Skills", r -> skills(r, p));
         sec(out, "catacombs", "C", -4944641, "Catacombs", r -> catacombs(r, p, ps));
         sec(out, "slayerxp", "X", -1750963, Fmt.tr("Slayer-Level", "Slayer levels"), r -> slayerLv(r, p, ps));
         sec(out, "hotm", "H", -11141121, "Heart of the Mountain", r -> hotm(r, ps));
         sec(out, "misc", "J", -11410, Fmt.tr("Contests & Crimson Isle", "Contests & Crimson Isle"), r -> misc(r, ps));
         sec(out, "essence", "E", -6595329, Fmt.tr("Essenz", "Essence"), r -> essence(r, ps));
      }      sec(out, "slayer", "S", -42920, "Slayer", StatsPage::slayer);
      sec(out, "slayer", "Z", -6595329, "Zealots", StatsPage::zealots);
      sec(out, "dungeons", "D", -9204225, "Dungeons", StatsPage::dungeons);
      sec(out, "diana", "B", GOLD, "Diana", StatsPage::diana);
      sec(out, "hollows", "H", -8063745, "Crystal Hollows", StatsPage::hollows);
      sec(out, "fishing", "F", -12403201, "Fishing", StatsPage::fishing);
      sec(out, "mining", "M", -3355444, "Mining", StatsPage::mining);
      sec(out, "farming", "P", GREEN, "Farming", StatsPage::farming);
      sec(out, "money", "$", -11410, Fmt.tr("Money-Methoden", "Money methods"), StatsPage::money);
      return out;
   }

   private static void sec(List<Sec> out, String id, String icon, int color, String title, Consumer<List<Row>> fill) {
      List<Row> rows = new ArrayList<>();
      try {
         fill.accept(rows);
      } catch (Throwable t) {
         rows.clear();
         rows.add(new Row(Fmt.tr("Nicht verfügbar", "Not available"), "", MUTED));
      }
      out.add(new Sec(id, icon, color, title, rows));
   }

   private static Row row(String label, String value) {
      return new Row(label, value, TEXT);
   }

   private static Row money(String label, double v) {
      return new Row(label, Fmt.coins(v), v > 0 ? GREEN : (v < 0 ? RED : TEXT));
   }

   private static long sum(Map<String, Long> m) {
      long s = 0L;
      if (m != null) {
         for (Long v : m.values()) {
            s += v == null ? 0L : v;
         }
      }
      return s;
   }

   /** Die n größten Einträge einer Zählung als Zeilen. */
   private static void top(List<Row> rows, Map<String, ? extends Number> m, int n, String suffix) {
      if (m == null) {
         return;
      }
      m.entrySet().stream()
         .filter(e -> e.getValue() != null && e.getValue().longValue() > 0L)
         .sorted(Comparator.comparingLong((Map.Entry<String, ? extends Number> e) -> e.getValue().longValue()).reversed())
         .limit(n)
         .forEach(e -> rows.add(new Row("  " + e.getKey(), Fmt.num(e.getValue().longValue()) + suffix, TEXT)));
   }

   private static void dropLog(List<Row> rows, Map<String, net.skynet.common.DropLog.Entry> drops) {
      if (drops == null || drops.isEmpty()) {
         return;
      }
      long n = 0L;
      for (net.skynet.common.DropLog.Entry e : drops.values()) {
         n += e == null ? 0L : e.count;
      }
      rows.add(row(Fmt.tr("Drops", "Drops"), Fmt.num(n)));
      drops.values().stream()
         .filter(e -> e != null && e.count > 0L)
         .sorted(Comparator.comparingLong((net.skynet.common.DropLog.Entry e) -> e.count).reversed())
         .limit(3)
         .forEach(e -> rows.add(row("  " + e.name, Fmt.num(e.count) + "x")));
   }

   // ---------------------------------------------------------------- Hypixel-Profil

   private static void profile(List<Row> rows, net.skynet.Profiles.Prof p, net.skynet.ProfileStats s) {
      rows.add(new Row("SkyBlock-Level", String.format(java.util.Locale.ROOT, "%.2f", p.sbLevel()), GOLD));
      rows.add(row("Fairy Souls", Fmt.num(p.fairy())));
      rows.add(money("Purse", p.purse()));
      if (p.bank() > 0) {
         rows.add(money("Bank", p.bank()));
      }
      if (p.magicalPower() > 0) {
         rows.add(row("Magical Power", Fmt.num(p.magicalPower())));
      }
      rows.add(row(Fmt.tr("Skill-Ø", "Skill avg"), String.format(java.util.Locale.ROOT, "%.2f", p.skillAvg())));
      rows.add(row(Fmt.tr("Minions (Typen)", "Minions (unique)"), Fmt.num(s.minions)));
      rows.add(row(Fmt.tr("Collections", "Collections"), Fmt.num(s.collections)));
      rows.add(row("Kills", Fmt.num(s.kills)));
      rows.add(row(Fmt.tr("Tode", "Deaths"), Fmt.num(s.deaths)));
      if (s.highestCrit > 0) {
         rows.add(row(Fmt.tr("Höchster Crit", "Highest crit"), Fmt.coins(s.highestCrit)));
      }
      if (!s.pets.isEmpty()) {
         rows.add(row("Pets", Fmt.num(s.pets.size())));
      }
      if (s.firstJoin > 0L) {
         rows.add(row(Fmt.tr("Profil seit", "Profile since"), new java.text.SimpleDateFormat("dd.MM.yyyy").format(new java.util.Date(s.firstJoin))));
      }
   }

   private static void skills(List<Row> rows, net.skynet.Profiles.Prof p) {
      if (p.skills() == null) {
         return;
      }
      for (net.skynet.Profiles.SkillLv k : p.skills()) {
         String lv = k.level() + (k.level() >= k.max() ? " MAX" : String.format(java.util.Locale.ROOT, " · %.0f%%", k.progress() * 100.0));
         rows.add(new Row(k.name(), lv, k.level() >= k.max() ? GOLD : TEXT));
      }
   }

   private static void catacombs(List<Row> rows, net.skynet.Profiles.Prof p, net.skynet.ProfileStats s) {
      if (s.cataXp <= 0) {
         return;
      }
      rows.add(new Row("Catacombs-Level", String.format(java.util.Locale.ROOT, "%.2f", net.skynet.ProfileStats.cataLevel(s.cataXp)), GOLD));
      rows.add(row("Secrets", Fmt.num(s.secrets)));
      double runs = 0;
      for (int f = 0; f < 8; f++) {
         runs += s.floorComp[f] + s.masterComp[f];
      }
      if (runs > 0) {
         rows.add(row(Fmt.tr("Runs gesamt", "Runs total"), Fmt.num(runs)));
         rows.add(row(Fmt.tr("Secrets pro Run", "Secrets per run"), String.format(java.util.Locale.ROOT, "%.1f", s.secrets / runs)));
      }
      if (!s.selectedClass.isEmpty()) {
         rows.add(row(Fmt.tr("Klasse", "Class"), s.selectedClass.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.selectedClass.substring(1)));
      }
      for (Map.Entry<String, Double> e : s.classLv.entrySet()) {
         if (e.getValue() > 0) {
            String c = e.getKey().substring(0, 1).toUpperCase(java.util.Locale.ROOT) + e.getKey().substring(1);
            rows.add(row("  " + c, String.format(java.util.Locale.ROOT, "%.1f", net.skynet.ProfileStats.cataLevel(e.getValue()))));
         }
      }
      for (int f = 0; f < 8; f++) {
         if (s.floorComp[f] > 0) {
            rows.add(row("  " + (f == 0 ? "Entrance" : "Floor " + f), Fmt.num(s.floorComp[f])));
         }
      }
      for (int f = 1; f < 8; f++) {
         if (s.masterComp[f] > 0) {
            rows.add(row("  Master " + f, Fmt.num(s.masterComp[f])));
         }
      }
   }

   private static void slayerLv(List<Row> rows, net.skynet.Profiles.Prof p, net.skynet.ProfileStats s) {
      if (p.slayers() == null) {
         return;
      }
      int i = 0;
      for (net.skynet.Profiles.Slayer sl : p.slayers()) {
         if (sl.xp() <= 0) {
            i++;
            continue;
         }
         long kills = 0;
         if (i < s.slayerKills.size()) {
            for (double k : s.slayerKills.get(i)) {
               kills += (long)k;
            }
         }
         rows.add(row(sl.name() + " · LVL " + sl.level(), Fmt.coins(sl.xp()) + " XP"));
         if (kills > 0) {
            rows.add(row("  " + Fmt.tr("Bosse", "Bosses"), Fmt.num(kills)));
         }
         i++;
      }
   }

   private static void hotm(List<Row> rows, net.skynet.ProfileStats s) {
      if (s.hotmXp <= 0) {
         return;
      }
      rows.add(new Row("HOTM-Level", String.valueOf(s.hotmLv), GOLD));
      rows.add(row("Token of the Mountain", Fmt.num(s.tokens)));
      String[] pw = {"Mithril", "Gemstone", "Glacite"};
      for (int i = 0; i < 3; i++) {
         if (s.powder[i] > 0 || s.powderSpent[i] > 0) {
            rows.add(row(pw[i] + " Powder", Fmt.coins(s.powder[i]) + " (+" + Fmt.coins(s.powderSpent[i]) + Fmt.tr(" ausgegeben)", " spent)")));
         }
      }
   }

   private static void misc(List<Row> rows, net.skynet.ProfileStats s) {
      if (s.medalGold + s.medalSilver + s.medalBronze > 0) {
         rows.add(new Row(Fmt.tr("Gold-Medaillen", "Gold medals"), Fmt.num(s.medalGold), GOLD));
         rows.add(row(Fmt.tr("Silber-Medaillen", "Silver medals"), Fmt.num(s.medalSilver)));
         rows.add(row(Fmt.tr("Bronze-Medaillen", "Bronze medals"), Fmt.num(s.medalBronze)));
      }
      if (!s.faction.isEmpty()) {
         rows.add(row(Fmt.tr("Fraktion", "Faction"), s.faction.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.faction.substring(1)));
      }
      if (s.mageRep > 0) {
         rows.add(row(Fmt.tr("Mage-Ruf", "Mage reputation"), Fmt.num(s.mageRep)));
      }
      if (s.barbRep > 0) {
         rows.add(row(Fmt.tr("Barbaren-Ruf", "Barbarian reputation"), Fmt.num(s.barbRep)));
      }
   }

   private static void essence(List<Row> rows, net.skynet.ProfileStats s) {
      for (Map.Entry<String, Double> e : s.essence.entrySet()) {
         if (e.getValue() > 0) {
            String n = e.getKey().substring(0, 1) + e.getKey().substring(1).toLowerCase(java.util.Locale.ROOT);
            rows.add(row(n, Fmt.num(e.getValue())));
         }
      }
   }

   private static void slayer(List<Row> rows) {
      net.skynet.slayer.Config.Data d = net.skynet.slayer.Config.D;
      long kills = 0L;
      double earned = 0.0, spent = 0.0;
      List<Row> per = new ArrayList<>();
      for (net.skynet.slayer.SlayerType t : net.skynet.slayer.SlayerType.values()) {
         int k = d.killCount == null ? 0 : d.killCount.getOrDefault(t.name(), 0);
         double[] mo = net.skynet.slayer.Profit.money(t);
         if (k <= 0 && mo[0] <= 0.0 && mo[1] <= 0.0) {
            continue;
         }
         kills += k;
         spent += mo[0];
         earned += mo[1];
         double p = mo[1] - mo[0];
         String name = t.display.split(" ")[0];
         per.add(new Row("  " + name + " · " + Fmt.num(k) + " " + Fmt.tr("Bosse", "bosses"), Fmt.coins(p), p >= 0 ? GREEN : RED));
      }
      if (kills == 0L && per.isEmpty()) {
         return;
      }
      rows.add(row(Fmt.tr("Bosse gesamt", "Bosses total"), Fmt.num(kills)));
      long ms = 0L, n = 0L;
      for (net.skynet.slayer.Config.Kill k : d.kills) {
         if (k != null && k.ms > 0L) {
            ms += k.ms;
            n++;
         }
      }
      if (n > 0L) {
         rows.add(row(Fmt.tr("Ø Kill-Zeit", "Avg kill time"), Fmt.dur(ms / n)));
      }
      rows.add(money(Fmt.tr("Einnahmen", "Earned"), earned));
      rows.add(new Row(Fmt.tr("Ausgaben", "Spent"), Fmt.coins(spent), spent > 0 ? RED : TEXT));
      rows.add(money("Profit", earned - spent));
      rows.addAll(per);
   }

   private static void zealots(List<Row> rows) {
      net.skynet.slayer.Config.Data d = net.skynet.slayer.Config.D;
      if (d.zealotKills <= 0L && d.zealotEyes <= 0L) {
         return;
      }
      rows.add(row("Kills", Fmt.num(d.zealotKills)));
      rows.add(row("Special Zealots", Fmt.num(d.zealotSpecials)));
      rows.add(new Row(Fmt.tr("Summoning Eyes", "Summoning Eyes"), Fmt.num(d.zealotEyes), GOLD));
      if (d.zealotEyes > 0L) {
         rows.add(row(Fmt.tr("Kills pro Auge", "Kills per eye"), Fmt.num(d.zealotKills / d.zealotEyes)));
      }
   }

   private static void dungeons(List<Row> rows) {
      Map<String, Map<String, Integer>> m = net.skynet.dungeons.Config.D.drops;
      if (m == null || m.isEmpty()) {
         return;
      }
      long all = 0L;
      Map<String, Long> floors = new java.util.TreeMap<>();
      for (Map.Entry<String, Map<String, Integer>> e : m.entrySet()) {
         long s = 0L;
         if (e.getValue() != null) {
            for (Integer v : e.getValue().values()) {
               s += v == null ? 0 : v;
            }
         }
         if (s > 0L) {
            floors.put(e.getKey(), s);
            all += s;
         }
      }
      if (all == 0L) {
         return;
      }
      rows.add(row(Fmt.tr("RNG-Drops gesamt", "RNG drops total"), Fmt.num(all)));
      for (Map.Entry<String, Long> e : floors.entrySet()) {
         rows.add(row("  " + e.getKey(), Fmt.num(e.getValue())));
      }
   }

   private static void diana(List<Row> rows) {
      net.skynet.diana.Config.Data d = net.skynet.diana.Config.D;
      long mobs = 0L;
      if (d.kills != null) {
         for (Integer v : d.kills.values()) {
            mobs += v == null ? 0 : v;
         }
      }
      if (d.burrows <= 0 && mobs <= 0L && (d.drops == null || d.drops.isEmpty())) {
         return;
      }
      rows.add(row("Burrows", Fmt.num(d.burrows)));
      rows.add(row(Fmt.tr("Ketten", "Chains"), Fmt.num(d.chains)));
      if (d.coins > 0L) {
         rows.add(money("Coins", d.coins));
      }
      rows.add(row(Fmt.tr("Mobs gesamt", "Mobs total"), Fmt.num(mobs)));
      top(rows, d.kills, 4, "");
      if (d.drops != null && !d.drops.isEmpty()) {
         rows.add(new Row(Fmt.tr("Seltene Drops", "Rare drops"), Fmt.num(d.drops.size()), GOLD));
      }
   }

   private static void hollows(List<Row> rows) {
      net.skynet.hollows.Config.Data d = net.skynet.hollows.Config.D;
      long runs = d.runs == null ? 0L : d.runs.stream().filter(r -> r != null && r.ms > 0L).count();
      if (runs == 0L) {
         return;
      }
      rows.add(row("Runs", Fmt.num(runs)));
      rows.add(new Row(Fmt.tr("Bestzeit", "Best time"), Fmt.dur(net.skynet.hollows.Config.best()), GOLD));
      rows.add(row(Fmt.tr("Ø Zeit", "Avg time"), Fmt.dur(net.skynet.hollows.Config.avg())));
   }

   private static void fishing(List<Row> rows) {
      net.skynet.fishing.FishingConfig.Data d = net.skynet.fishing.FishingConfig.D;
      if (d.total <= 0L && (d.drops == null || d.drops.isEmpty())) {
         return;
      }
      rows.add(row("Sea Creatures", Fmt.num(d.total)));
      rows.add(row("Double Hooks", Fmt.num(d.doubleHooks)));
      top(rows, d.caught, 4, "x");
      dropLog(rows, d.drops);
   }

   private static void mining(List<Row> rows) {
      net.skynet.mining.MiningConfig.Data d = net.skynet.mining.MiningConfig.D;
      long corpses = sum(d.corpses);
      double profit = 0.0;
      if (d.corpseProfit != null) {
         for (Double v : d.corpseProfit.values()) {
            profit += v == null ? 0.0 : v;
         }
      }
      if (corpses <= 0L && (d.drops == null || d.drops.isEmpty())) {
         return;
      }
      if (corpses > 0L) {
         rows.add(row(Fmt.tr("Corpses", "Corpses"), Fmt.num(corpses)));
         top(rows, d.corpses, 4, "x");
         rows.add(money(Fmt.tr("Corpse-Profit", "Corpse profit"), profit));
      }
      dropLog(rows, d.drops);
   }

   private static void farming(List<Row> rows) {
      net.skynet.farming.FarmingConfig.Data d = net.skynet.farming.FarmingConfig.D;
      if (d.pestsSeen <= 0L && (d.drops == null || d.drops.isEmpty())) {
         return;
      }
      rows.add(row(Fmt.tr("Pests gesehen", "Pests seen"), Fmt.num(d.pestsSeen)));
      dropLog(rows, d.drops);
   }

   private static void money(List<Row> rows) {
      net.skynet.money.MoneyConfig.Data d = net.skynet.money.MoneyConfig.D;
      if (d.methods == null || d.methods.isEmpty()) {
         return;
      }
      long items = 0L, ms = 0L;
      double coins = 0.0;
      List<net.skynet.money.MoneyConfig.Method> used = new ArrayList<>();
      for (net.skynet.money.MoneyConfig.Method m : d.methods) {
         if (m == null || m.totalItems <= 0L && m.totalCoins <= 0.0) {
            continue;
         }
         items += m.totalItems;
         coins += m.totalCoins;
         ms += m.totalMs;
         used.add(m);
      }
      if (used.isEmpty()) {
         return;
      }
      rows.add(money(Fmt.tr("Coins gesamt", "Coins total"), coins));
      rows.add(row(Fmt.tr("Items gesamt", "Items total"), Fmt.num(items)));
      rows.add(row(Fmt.tr("Aktive Zeit", "Active time"), Fmt.dur(ms)));
      if (ms > 60000L) {
         rows.add(money("Coins/h", coins * 3600000.0 / ms));
      }
      used.sort((a, b) -> Double.compare(b.totalCoins, a.totalCoins));
      for (net.skynet.money.MoneyConfig.Method m : used.subList(0, Math.min(5, used.size()))) {
         String rate = m.totalMs > 60000L ? " · " + Fmt.coins(m.totalCoins * 3600000.0 / m.totalMs) + "/h" : "";
         rows.add(new Row("  " + m.name + rate, Fmt.coins(m.totalCoins), GREEN));
      }
   }
}
