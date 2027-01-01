package net.skynet.mining;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.skynet.common.Chat;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.ItemSession;
import net.skynet.common.Sessions;
import net.skynet.common.Theme;
import net.skynet.common.World;

/** Mining-Overlay: Gemstones/Erze pro Stunde, Powder/h (Tab-Liste), Corpse-Loot mit Schlüssel-Kosten. */
public final class Mining {
   static final Pattern GEM = Pattern.compile("^(Rough|Flawed|Fine|Flawless|Perfect) (\\w+) Gemstone$");
   private static final String[] ORES = {
      "Mithril", "Titanium", "Glacite", "Umber", "Tungsten", "Hard Stone", "Cobblestone", "Sulphur", "Starfall", "Treasurite",
      "Gemstone", "Sludge Juice", "Goblin Egg", "Opal", "Onyx", "Citrine", "Peridot", "Aquamarine", "Jasper", "Amber", "Jade",
      "Sapphire", "Ruby", "Amethyst", "Topaz", "End Stone", "Coal", "Iron Ingot", "Gold Ingot", "Diamond", "Lapis Lazuli", "Emerald",
      "Redstone", "Quartz", "Obsidian", "Mycelium", "Red Sand", "Bejeweled", "Oil Barrel", "Robotron", "Control Switch", "Synthetic Heart",
      "Electron Transmitter", "FTX 3070", "Superlite Motor", "Ascension Rope", "Wishing Compass", "Prehistoric Egg", "Pickonimbus",
      "Glacite Jewel", "Bejeweled Collar", "Dwarven", "Corleonite", "Tungsten Key", "Umber Key", "Skeleton Key", "Suspicious Scrap",
      "Mineral", "Petrified", "Frostbitten", "Cobalt"
   };
   private static final String[] NOT = {"Pickaxe", "Drill", "Gauntlet", "Minion", "Sack", "Talisman", "Ring", "Artifact", "Helmet",
      "Chestplate", "Leggings", "Boots", "Crystal Nucleus", "Bag"};
   public static final ItemSession SESSION = new ItemSession("mining", Mining::counts, 90_000L);
   /** Powder: Name → Session-Zuwachs; letzter Tab-Stand */
   static final Map<String, Long> POWDER = new LinkedHashMap<>();
   private static final Map<String, Long> LAST_POWDER = new LinkedHashMap<>();
   private static final String[] POWDERS = {"Mithril", "Gemstone", "Glacite"};
   // Corpse
   private static final Pattern CORPSE = Pattern.compile("^([A-Z]+) CORPSE LOOT!?$");
   private static final Pattern ITEM_X = Pattern.compile("^(.+?)\\s+x([\\d,]+)$");
   private static final Pattern ITEM_PLUS = Pattern.compile("^\\+([\\d,]+)x?\\s+(.+)$");
   /** Perk „Resourceful“: der Schlüssel bleibt erhalten, also keine Kosten. */
   private static final String KEY_SAVED = "Your Resourceful perk saved your key from being consumed";
   private static long keySavedAt = 0L;
   private static long finishedAt = 0L;
   private static double finishedCost = 0.0;
   private static String finishedType = "";
   private static String corpse = null;
   private static long corpseAt = 0L;
   private static boolean rewards = false;
   private static final Map<String, Long> LOOT = new LinkedHashMap<>();
   public static int sessionCorpses = 0;
   public static double sessionCorpseProfit = 0.0;
   public static String lastCorpse = "";
   static boolean debug = false;
   private static long lastPowderCheck = 0L;

   private Mining() {
   }

   static boolean counts(String item) {
      String n = item.trim();
      for (String x : NOT) {
         if (n.contains(x)) {
            return false;
         }
      }
      if (GEM.matcher(n).matches()) {
         return true;
      }
      if (MiningConfig.D.gemstonesOnly) {
         return false;
      }
      for (String o : ORES) {
         if (n.contains(o)) {
            return true;
         }
      }
      return false;
   }

   static boolean isGem(String item) {
      return GEM.matcher(item.trim()).matches();
   }

   public static boolean active() {
      return World.inMines() || !SESSION.idle();
   }

   public static void reset() {
      SESSION.reset();
      POWDER.clear();
      LAST_POWDER.clear();
      sessionCorpses = 0;
      sessionCorpseProfit = 0.0;
      lastCorpse = "";
   }

   public static void tick(Minecraft mc) {
      net.skynet.Safe.run("fossil", () -> Fossil.tick(mc));
      net.skynet.Safe.run("mine marks", () -> MineMarks.tick(mc));
      SESSION.inventory = MiningConfig.D.inventory;
      boolean mines = World.inMines();
      SESSION.tick(mc, mines);
      long now = System.currentTimeMillis();
      if (MiningConfig.D.powder && now - lastPowderCheck > 1000L) {
         lastPowderCheck = now;
         if (mines) {
            for (String p : POWDERS) {
               long v = World.tabNumber(p + ":");
               if (v < 0L) {
                  continue;
               }
               Long old = LAST_POWDER.put(p, v);
               if (old != null && v > old && !Sessions.paused("mining") && v - old < 2_000_000L) {
                  POWDER.merge(p, v - old, Long::sum);
                  SESSION.markActive(now);
               }
            }
         } else {
            LAST_POWDER.clear();
         }
      }
      if (corpse != null && now - corpseAt > 1500L) {
         finishCorpse();
      }
   }

   public static void onChat(Component msg) {
      if (World.inMines()) {
         SESSION.onChat(msg);
      }
      for (String raw : Theme.strip(msg.getString()).split("\n")) {
         MineMarks.onChat(raw.trim());
      }
      if (!MiningConfig.D.corpseTracker) {
         return;
      }
      for (String raw : Theme.strip(msg.getString()).split("\n")) {
         line(raw.replace(' ', ' '));
      }
   }

   /** Eine Chatzeile (öffentlich für Tests). */
   static void line(String raw) {
      String l = raw.trim();
      if (l.isEmpty() || Chat.isPlayer(l)) {
         return;
      }
      if (l.contains(KEY_SAVED)) {
         keySaved(System.currentTimeMillis());
         return;
      }
      Matcher c = CORPSE.matcher(l);
      if (c.matches()) {
         if (corpse != null) {
            finishCorpse();
         }
         corpse = c.group(1).charAt(0) + c.group(1).substring(1).toLowerCase(Locale.ROOT);
         corpseAt = System.currentTimeMillis();
         rewards = false;
         LOOT.clear();
         return;
      }
      if (corpse == null) {
         return;
      }
      if (l.startsWith("▬") || l.startsWith("---")) {
         if (rewards && !LOOT.isEmpty()) {
            finishCorpse();
         }
         return;
      }
      if (l.equals("REWARDS")) {
         rewards = true;
         corpseAt = System.currentTimeMillis();
         return;
      }
      if (!rewards) {
         return;
      }
      if (!raw.startsWith(" ")) {
         // Loot-Zeilen sind eingerückt; eine andere Meldung beendet den Corpse
         if (!LOOT.isEmpty()) {
            finishCorpse();
         }
         return;
      }
      corpseAt = System.currentTimeMillis();
      Matcher m = ITEM_X.matcher(l);
      String name;
      long n;
      if (m.matches()) {
         name = m.group(1).trim();
         n = Chat.num(m.group(2));
      } else if ((m = ITEM_PLUS.matcher(l)).matches()) {
         name = m.group(2).trim();
         n = Chat.num(m.group(1));
      } else {
         name = l;
         n = 1L;
      }
      if (!name.isEmpty() && n > 0L) {
         LOOT.merge(name, n, Long::sum);
      }
   }

   static String keyFor(String type) {
      return switch (type) {
         case "Umber" -> "Umber Key";
         case "Tungsten" -> "Tungsten Key";
         case "Vanguard" -> "Skeleton Key";
         default -> null;
      };
   }

   /** Kommt die Meldung erst nach der Abrechnung, werden die Kosten zurückgebucht. */
   private static void keySaved(long now) {
      if (corpse != null || now - finishedAt > 3000L || finishedCost <= 0.0) {
         keySavedAt = now;
         return;
      }
      if (!Sessions.paused("mining")) {
         sessionCorpseProfit += finishedCost;
      }
      MiningConfig.D.corpseProfit.merge(finishedType, finishedCost, Double::sum);
      MiningConfig.save();
      finishedCost = 0.0;
   }

   private static void finishCorpse() {
      String type = corpse;
      corpse = null;
      if (type == null || LOOT.isEmpty()) {
         LOOT.clear();
         return;
      }
      double value = 0.0;
      long powder = 0L;
      List<String> parts = new ArrayList<>();
      for (Map.Entry<String, Long> e : LOOT.entrySet()) {
         if (e.getKey().contains("Powder")) {
            powder += e.getValue();
            // Steht Glacite in der Tab-Liste, zählt tick() den Zuwachs schon
            if (!Sessions.paused("mining") && !LAST_POWDER.containsKey("Glacite")) {
               POWDER.merge("Glacite", e.getValue(), Long::sum);
            }
            continue;
         }
         double p = ItemSession.price(e.getKey());
         if (!Double.isNaN(p)) {
            value += p * e.getValue();
         }
         parts.add(e.getKey() + (e.getValue() > 1 ? " x" + e.getValue() : ""));
      }
      LOOT.clear();
      String key = keyFor(type);
      double cost = 0.0;
      long now = System.currentTimeMillis();
      boolean saved = now - keySavedAt < 15_000L;
      keySavedAt = 0L;
      if (key != null && MiningConfig.D.corpseKeyCost && !saved) {
         double kp = ItemSession.price(key);
         cost = Double.isNaN(kp) ? 0.0 : kp;
      }
      finishedAt = now;
      finishedCost = cost;
      finishedType = type;
      double profit = value - cost;
      if (!Sessions.paused("mining")) {
         sessionCorpses++;
         sessionCorpseProfit += profit;
      }
      SESSION.markActive(System.currentTimeMillis());
      MiningConfig.D.corpses.merge(type, 1L, Long::sum);
      MiningConfig.D.corpseProfit.merge(type, profit, Double::sum);
      MiningConfig.save();
      lastCorpse = color(type) + type + " §6" + sign(profit);
      if (MiningConfig.D.corpseTitle) {
         Fx.title(color(type) + "§l" + type.toUpperCase(java.util.Locale.ROOT) + " CORPSE", (profit >= 0 ? "§a" : "§c") + sign(profit), 35);
         Fx.sound("entity.experience_orb.pickup", profit >= 0 ? 1.2F : 0.7F, 0.8F);
      }
      if (MiningConfig.D.corpseChat) {
         Fx.msg("§b[SkyNet Mining]", color(type) + type + " Corpse§7: loot §6" + ItemSession.coinsFmt(value)
            + (cost > 0 ? " §7· key §c-" + ItemSession.coinsFmt(cost) : saved && key != null ? " §7· §akey saved" : "") + " §7→ §6" + sign(profit)
            + (powder > 0 ? " §7· §b+" + ItemSession.num(powder) + " Glacite Powder" : ""));
      }
      if (debug) {
         Fx.msg("§8[Mining debug]", "§7" + String.join(", ", parts));
      }
   }

   static String sign(double v) {
      return (v >= 0 ? "+" : "-") + ItemSession.coinsFmt(Math.abs(v));
   }

   static String color(String type) {
      return switch (type) {
         case "Lapis" -> "§9";
         case "Umber" -> "§6";
         case "Tungsten" -> "§7";
         case "Vanguard" -> "§b";
         default -> "§f";
      };
   }

  static HudCard card(boolean preview) {
      ItemSession s = SESSION;
      double coins = s.estCoins();
      long gems = s.items(Mining::isGem);
      HudCard c = new HudCard("Mining", HudCard.item("DIVAN_DRILL", net.minecraft.world.item.Items.PRISMARINE_SHARD), 0xFF55FFFF)
         .sub(ItemSession.num(gems) + " gems · " + ItemSession.time(s.activeMs)).live(!s.idle());
      c.tiles(HudCard.Glyph.COIN, ItemSession.coinsFmt(s.perHour(coins)), "Coins/h", HudCard.GOLD, HudCard.Glyph.GEM, ItemSession.num(s.perHour(gems)), "Gems/h", 0xFFFF7AE0);
      if (MiningConfig.D.powder) {
         for (Map.Entry<String, Long> e : POWDER.entrySet()) {
            int col = e.getKey().equals("Mithril") ? 0xFF3CCB7F : e.getKey().equals("Gemstone") ? 0xFFFF7AE0 : 0xFF6FE3FF;
            c.row(HudCard.Glyph.POWDER, e.getKey() + " Powder", col, "", ItemSession.num(s.perHour(e.getValue())) + "/h", 0xFFF2F5FA);
         }
      }
      if (MiningConfig.D.mineshaftPity) {
         long[] pity = pity(net.skynet.common.World.tab());
         if (pity != null) {
            c.progress("Mineshaft pity", ItemSession.num(pity[0]) + "/" + ItemSession.num(pity[1]), pity[0] / (double)pity[1], 0xFF6FD8FF);
         }
      }
      List<Map.Entry<String, Long>> top = s.top(Math.max(0, Math.min(10, MiningConfig.D.topItems)));
      if (!top.isEmpty()) {
         c.section("Session " + ItemSession.coinsFmt(coins));
      } else if (preview || s.idle()) {
         c.note("Mine something to start…");
      }
     for (Map.Entry<String, Long> e : top) {
         double p = ItemSession.price(e.getKey());
         c.row(HudCard.named(e.getKey()), e.getKey(), 0xFFF2F5FA, "x" + ItemSession.num(e.getValue()), Double.isNaN(p) ? "" : ItemSession.coinsFmt(p * e.getValue()), HudCard.GOLD);
      }
      if (MiningConfig.D.corpseTracker && (sessionCorpses > 0 || preview)) {
         c.section("Corpses");
         c.row(null, "Opened", 0xFFF2F5FA, "x" + sessionCorpses, sign(sessionCorpseProfit), HudCard.GOLD);
         if (MiningConfig.D.showLastCorpse && !lastCorpse.isEmpty()) {
            c.note("Last: " + lastCorpse);
         }
      }
      return c;
   }

   private static final java.util.regex.Pattern PITY = java.util.regex.Pattern.compile("^Glacite Mineshafts?: ([\\d,]+)/([\\d,]+)");

   /** Tab-Liste „Glacite Mineshafts: 124/2,000“ → {124, 2000}, sonst null. */
   static long[] pity(List<String> tab) {
      for (String l : tab) {
         java.util.regex.Matcher m = PITY.matcher(l.trim());
         if (m.find()) {
            long max = Long.parseLong(m.group(2).replace(",", ""));
            return max > 0L ? new long[]{Long.parseLong(m.group(1).replace(",", "")), max} : null;
         }
      }
      return null;
   }
}
