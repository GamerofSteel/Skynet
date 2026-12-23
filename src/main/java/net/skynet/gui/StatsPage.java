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
      }
      // Reihenfolge: Allgemein → je Modul erst die Profil-Werte von Hypixel, dann die eigenen Tracker → Sonstiges
      net.skynet.ProfileStats ps = p == null ? null : net.skynet.ProfileStats.of(p);
      com.google.gson.JsonObject m = ps == null ? null : ps.raw;
      if (ps != null) {
         psec(out, "profile", "P", -18905, Fmt.tr("Hypixel-Profil", "Hypixel profile"), r -> profile(r, p, ps));
         psec(out, "skills", "S", -11141291, "Skills", r -> skills(r, p));
         psec(out, "combat", "K", -42920, Fmt.tr("Kampf & Bestiary", "Combat & bestiary"), r -> combat(r, ps, m));
         // Slayer
         psec(out, "slayer", "X", -1750963, Fmt.tr("Slayer-Level", "Slayer levels"), r -> slayerLv(r, p, ps));
      }
      sec(out, "slayer", "S", -42920, Fmt.tr("Slayer-Tracker", "Slayer tracker"), StatsPage::slayer);
      psec(out, "slayer", "P", -10390, Fmt.tr("Cocoon-Ersparnis", "Cocoon savings"), StatsPage::cocoon);
      sec(out, "slayer", "Z", -6595329, Fmt.tr("Zealot-Tracker", "Zealot tracker"), StatsPage::zealots);
      // Dungeons
      if (ps != null) {
         psec(out, "dungeons", "C", -4944641, "Catacombs", r -> catacombs(r, p, ps));
      }
      sec(out, "dungeons", "D", -9204225, Fmt.tr("Dungeon-Drops", "Dungeon drops"), StatsPage::dungeons);
      // Mining
      if (ps != null) {
         psec(out, "mining", "H", -11141121, "Heart of the Mountain", r -> hotm(r, ps));
         psec(out, "mining", "G", -7346945, "Glacite Tunnels", r -> glacite(r, m));
      }
      sec(out, "mining", "M", -3355444, Fmt.tr("Mining-Tracker", "Mining tracker"), StatsPage::mining);
      sec(out, "hollows", "H", -8063745, "Crystal Hollows", StatsPage::hollows);
      // Farming (Jacob's Contests inkl. Medaillen)
      if (ps != null) {
         psec(out, "farming", "J", GREEN, "Jacob's Contests", r -> jacob(r, ps, m));
      }
      sec(out, "farming", "P", GREEN, Fmt.tr("Farming-Tracker", "Farming tracker"), StatsPage::farming);
      // Fishing
      if (ps != null) {
         psec(out, "fishing", "F", -12403201, Fmt.tr("Fishing (Profil)", "Fishing (profile)"), r -> fishProfile(r, m));
      }
      sec(out, "fishing", "F", -12403201, Fmt.tr("Fishing-Tracker", "Fishing tracker"), StatsPage::fishing);
      // Diana
      if (ps != null) {
         psec(out, "diana", "B", GOLD, Fmt.tr("Mythologisches Ritual", "Mythological ritual"), r -> mythos(r, m));
      }
      sec(out, "diana", "B", GOLD, Fmt.tr("Diana-Tracker", "Diana tracker"), StatsPage::diana);
      // Sonstiges
      if (ps != null) {
         psec(out, "crimson", "I", 0xFFFF7A3D, "Crimson Isle", r -> crimson(r, ps, m));
         psec(out, "rift", "R", 0xFFC27BFF, "Rift", r -> rift(r, m));
         psec(out, "auctions", "A", 0xFFFFD45E, Fmt.tr("Auktionen", "Auctions"), r -> auctions(r, m));
         psec(out, "essence", "E", -6595329, Fmt.tr("Essenz", "Essence"), r -> essence(r, ps));
      }
      sec(out, "money", "$", -11410, Fmt.tr("Money-Methoden", "Money methods"), StatsPage::money);
      return out;
   }

   /** Profil-Bereich: nur zeigen, wenn Hypixel dafür Werte liefert. */
   private static void psec(List<Sec> out, String id, String icon, int color, String title, Consumer<List<Row>> fill) {
      List<Row> rows = new ArrayList<>();
      try {
         fill.accept(rows);
      } catch (Throwable t) {
         rows.clear();
      }
      if (!rows.isEmpty()) {
         out.add(new Sec(id, icon, color, title, rows));
      }
   }

   private static com.google.gson.JsonObject o(com.google.gson.JsonObject m, String... path) {
      return net.skynet.ProfileStats.obj(m, path);
   }

   private static double n(com.google.gson.JsonObject o, String k) {
      return net.skynet.ProfileStats.num(o, k);
   }

   /** Anzahl Einträge eines Arrays oder Objekts. */
   private static int len(com.google.gson.JsonObject o, String k) {
      if (o == null || !o.has(k)) {
         return 0;
      }
      com.google.gson.JsonElement e = o.get(k);
      return e.isJsonArray() ? e.getAsJsonArray().size() : e.isJsonObject() ? e.getAsJsonObject().size() : 0;
   }

   /** Zeile nur, wenn der Wert > 0 ist. */
   private static void nz(List<Row> rows, String label, double v) {
      if (v > 0) {
         rows.add(row(label, Fmt.num(v)));
      }
   }

   private static String cap(String s) {
      return s == null || s.isEmpty() ? "" : s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1).toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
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
      com.google.gson.JsonObject gifts = o(s.raw, "player_stats", "gifts");
      nz(rows, Fmt.tr("Geschenke verschenkt", "Gifts given"), n(gifts, "total_given"));
      nz(rows, Fmt.tr("Geschenke erhalten", "Gifts received"), n(gifts, "total_received"));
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
            rows.add(row("  " + (f == 0 ? "Entrance" : "Floor " + f), Fmt.num(s.floorComp[f]) + "×" + best(s.floorFast[f])));
         }
      }
      for (int f = 1; f < 8; f++) {
         if (s.masterComp[f] > 0) {
            rows.add(row("  Master " + f, Fmt.num(s.masterComp[f]) + "×" + best(s.masterFast[f])));
         }
      }
   }

   private static String best(double ms) {
      return ms > 0 ? " · S+ " + Fmt.dur((long)ms) : "";
   }

   private static void combat(List<Row> rows, net.skynet.ProfileStats s, com.google.gson.JsonObject m) {
      nz(rows, "Kills", s.kills);
      nz(rows, Fmt.tr("Tode", "Deaths"), s.deaths);
      if (s.deaths > 0 && s.kills > 0) {
         rows.add(row("K/D", String.format(java.util.Locale.ROOT, "%.1f", s.kills / s.deaths)));
      }
      if (s.highestCrit > 0) {
         rows.add(new Row(Fmt.tr("Höchster Crit", "Highest crit"), Fmt.coins(s.highestCrit), GOLD));
      }
      com.google.gson.JsonObject bk = o(m, "bestiary", "kills");
      if (bk != null) {
         double sum = 0;
         int mobs = 0;
         for (String k : bk.keySet()) {
            double v = n(bk, k);
            if (v > 0) {
               sum += v;
               mobs++;
            }
         }
         nz(rows, Fmt.tr("Bestiary-Kills", "Bestiary kills"), sum);
         nz(rows, Fmt.tr("Bestiary-Mobs", "Bestiary mobs"), mobs);
      }
   }

   private static void glacite(List<Row> rows, com.google.gson.JsonObject m) {
      com.google.gson.JsonObject gl = o(m, "glacite_player_data");
      if (gl == null) {
         return;
      }
      nz(rows, Fmt.tr("Mineshafts betreten", "Mineshafts entered"), n(gl, "mineshafts_entered"));
      nz(rows, Fmt.tr("Fossilien gespendet", "Fossils donated"), len(gl, "fossils_donated"));
      com.google.gson.JsonObject cl = o(gl, "corpses_looted");
      if (cl != null) {
         double sum = 0;
         for (String k : cl.keySet()) {
            sum += n(cl, k);
         }
         nz(rows, Fmt.tr("Corpses geplündert", "Corpses looted"), sum);
         for (String k : cl.keySet()) {
            nz(rows, "  " + cap(k), n(cl, k));
         }
      }
   }

   private static void jacob(List<Row> rows, net.skynet.ProfileStats s, com.google.gson.JsonObject m) {
      com.google.gson.JsonObject jc = o(m, "jacobs_contest");
      if (jc == null) {
         return;
      }
      nz(rows, Fmt.tr("Contests teilgenommen", "Contests joined"), len(jc, "contests"));
      com.google.gson.JsonObject ub = o(jc, "unique_brackets");
      if (ub != null) {
         for (String b : new String[]{"diamond", "platinum", "gold", "silver", "bronze"}) {
            int c = len(ub, b);
            if (c > 0) {
               rows.add(row(Fmt.tr("Bestes " + cap(b) + " (Crops)", "Best " + cap(b) + " (crops)"), String.valueOf(c)));
            }
         }
      }
      if (s.medalGold + s.medalSilver + s.medalBronze > 0) {
         rows.add(new Row(Fmt.tr("Medaillen im Inventar", "Medals in inventory"), "", MUTED));
         rows.add(new Row("  Gold", Fmt.num(s.medalGold), GOLD));
         rows.add(row("  " + Fmt.tr("Silber", "Silver"), Fmt.num(s.medalSilver)));
         rows.add(row("  Bronze", Fmt.num(s.medalBronze)));
      }
      com.google.gson.JsonObject pk = o(jc, "perks");
      nz(rows, Fmt.tr("Farming-Level-Cap (Perk)", "Farming level cap (perk)"), n(pk, "farming_level_cap"));
      nz(rows, Fmt.tr("Double Drops (Perk)", "Double drops (perk)"), n(pk, "double_drops"));
   }

   private static void fishProfile(List<Row> rows, com.google.gson.JsonObject m) {
      com.google.gson.JsonObject ps = o(m, "player_stats");
      com.google.gson.JsonObject fi = o(ps, "items_fished");
      nz(rows, Fmt.tr("Items geangelt", "Items fished"), n(fi, "total"));
      nz(rows, Fmt.tr("  Schätze", "  Treasures"), n(fi, "treasure"));
      nz(rows, Fmt.tr("  Große Schätze", "  Large treasures"), n(fi, "large_treasure"));
      nz(rows, Fmt.tr("Sea Creatures getötet", "Sea creatures killed"), n(ps, "sea_creature_kills"));
      com.google.gson.JsonObject tf = o(m, "trophy_fish");
      nz(rows, Fmt.tr("Trophy Fish gefangen", "Trophy fish caught"), n(tf, "total_caught"));
      nz(rows, Fmt.tr("Trophy-Fish-Belohnungen", "Trophy fish rewards"), len(tf, "rewards"));
   }

   private static void mythos(List<Row> rows, com.google.gson.JsonObject m) {
      com.google.gson.JsonObject my = o(m, "player_stats", "mythos");
      if (my == null) {
         return;
      }
      nz(rows, Fmt.tr("Mythos-Kills", "Mythos kills"), n(my, "kills"));
      nz(rows, Fmt.tr("Burrows (Treasure)", "Burrows (treasure)"), n(o(my, "burrows_dug_treasure"), "total"));
      nz(rows, Fmt.tr("Burrows (Mob)", "Burrows (mob)"), n(o(my, "burrows_dug_combat"), "total"));
      nz(rows, Fmt.tr("Burrows (Start)", "Burrows (start)"), n(o(my, "burrows_dug_next"), "total"));
      nz(rows, Fmt.tr("Ketten fertig", "Chains completed"), n(o(my, "burrows_chains_complete"), "total"));
   }

   private static void crimson(List<Row> rows, net.skynet.ProfileStats s, com.google.gson.JsonObject m) {
      if (!s.faction.isEmpty()) {
         rows.add(row(Fmt.tr("Fraktion", "Faction"), cap(s.faction)));
      }
      nz(rows, Fmt.tr("Mage-Ruf", "Mage reputation"), s.mageRep);
      nz(rows, Fmt.tr("Barbaren-Ruf", "Barbarian reputation"), s.barbRep);
      com.google.gson.JsonObject ni = o(m, "nether_island_player_data");
      com.google.gson.JsonObject kt = o(ni, "kuudra_completed_tiers");
      if (kt != null) {
         double all = 0;
         String[] tiers = {"none", "hot", "burning", "fiery", "infernal"};
         String[] names = {"Basic", "Hot", "Burning", "Fiery", "Infernal"};
         for (String k : tiers) {
            all += n(kt, k);
         }
         nz(rows, Fmt.tr("Kuudra-Runs", "Kuudra runs"), all);
         for (int i = 0; i < tiers.length; i++) {
            nz(rows, "  " + names[i], n(kt, tiers[i]));
         }
      }
      com.google.gson.JsonObject dj = o(ni, "dojo");
      if (dj != null) {
         double pts = 0;
         for (String k : dj.keySet()) {
            if (k.startsWith("dojo_points")) {
               pts += n(dj, k);
            }
         }
         nz(rows, Fmt.tr("Dojo-Punkte", "Dojo points"), pts);
      }
   }

   private static void rift(List<Row> rows, com.google.gson.JsonObject m) {
      nz(rows, "Motes", n(o(m, "currencies"), "motes_purse"));
      com.google.gson.JsonObject rf = o(m, "rift");
      nz(rows, "Enigma Souls", len(o(rf, "enigma"), "found_souls"));
      nz(rows, Fmt.tr("Burgers gegessen", "Burgers eaten"), n(o(rf, "castle"), "grubber_stacks"));
   }

   private static void auctions(List<Row> rows, com.google.gson.JsonObject m) {
      com.google.gson.JsonObject a = o(m, "player_stats", "auctions");
      if (a == null) {
         return;
      }
      nz(rows, Fmt.tr("Erstellt", "Created"), n(a, "created"));
      nz(rows, Fmt.tr("Verkauft", "Sold"), n(a, "completed"));
      nz(rows, Fmt.tr("Gebote", "Bids"), n(a, "bids"));
      nz(rows, Fmt.tr("Gewonnen", "Won"), n(a, "won"));
      if (n(a, "gold_earned") > 0) {
         rows.add(money(Fmt.tr("Verdient", "Earned"), n(a, "gold_earned")));
      }
      if (n(a, "gold_spent") > 0) {
         rows.add(new Row(Fmt.tr("Ausgegeben", "Spent"), Fmt.coins(n(a, "gold_spent")), RED));
      }
      if (n(a, "fees") > 0) {
         rows.add(new Row(Fmt.tr("Gebühren", "Fees"), Fmt.coins(n(a, "fees")), RED));
      }
      if (n(a, "highest_bid") > 0) {
         rows.add(row(Fmt.tr("Höchstes Gebot", "Highest bid"), Fmt.coins(n(a, "highest_bid"))));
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

   /** Zusammenfassung: wie viele Bosse gecocoont wurden und wie viel das an Quest-Kosten gespart hat (gesamt und je Slayer). */
   private static void cocoon(List<Row> rows) {
      net.skynet.slayer.Config.Data d = net.skynet.slayer.Config.D;
      long cc = 0L, cs = 0L, bosses = 0L;
      List<Row> per = new ArrayList<>();
      for (net.skynet.slayer.SlayerType t : net.skynet.slayer.SlayerType.values()) {
         int c = d.cocoonCount == null ? 0 : d.cocoonCount.getOrDefault(t.name(), 0);
         long sv = d.cocoonSaved == null ? 0L : d.cocoonSaved.getOrDefault(t.name(), 0L);
         bosses += d.killCount == null ? 0 : d.killCount.getOrDefault(t.name(), 0);
         if (c <= 0) {
            continue;
         }
         cc += c;
         cs += sv;
         per.add(new Row("  " + t.display.split(" ")[0] + " · " + Fmt.num(c) + "×", Fmt.coins(sv), GREEN));
      }
      if (cc <= 0L) {
         return;
      }
      rows.add(row(Fmt.tr("Gecocoonte Bosse", "Cocooned bosses"), Fmt.num(cc)));
      rows.add(money(Fmt.tr("Dadurch gespart", "Saved"), cs));
      rows.add(row(Fmt.tr("Ø je Cocoon", "Avg per cocoon"), Fmt.coins(cs / cc)));
      if (bosses > 0L) {
         rows.add(row(Fmt.tr("Cocoon-Quote", "Cocoon rate"), String.format(java.util.Locale.ROOT, "%.1f %%", 100.0 * cc / bosses)));
      }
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
