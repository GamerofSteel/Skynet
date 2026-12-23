package net.skynet.dungeons;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.DropLike;
import net.skynet.common.Prices;

/**
 * Dungeon Gambling + Drop-Tracker.
 * Seltenheit kommt aus der Loot-Tabelle je Floor (wie Slayer: RARE … RNGESUS, Haupt-Drop = GOLDEN).
 * Kiste ansehen → Spin, wenn der seltenste Drop ≥ eingestellte Seltenheit ist (Bedrock-Kiste optional immer).
 * Gezählt wird ein Drop erst, wenn er nach dem Öffnen im Inventar landet.
 */
public final class Gamble {
   public static final String[] RANK_NAME = new String[]{"", "RARE", "VERY RARE", "CRAZY RARE", "RNGESUS", "GOLDEN"};
   private static final Pattern COINS = Pattern.compile("([\\d,]+) Coins");
   private static final Pattern AMOUNT = Pattern.compile("\\sx([\\d,]+)$");
   private static final Pattern ESSENCE = Pattern.compile("(\\w+) Essence(?: x([\\d,]+))?");
   private static final Pattern BOOK = Pattern.compile("^([A-Za-z' -]+) ([IVX]+)$");
   private static final Pattern PET = Pattern.compile("^\\[Lvl \\d+\\] (.+)$");
   private static final Pattern CROESUS = Pattern.compile("(Master (?:Mode )?)?(?:The )?Catacombs.*?(?:Floor ([IVX]+)|Entrance)");
   private static final Pattern REWARDS = Pattern.compile("^(?:WOOD|GOLD|DIAMOND|EMERALD|OBSIDIAN|BEDROCK) CHEST REWARDS$");
   private static long rewardsAt = 0L;
   private static final LinkedHashSet<String> DONE = new LinkedHashSet<>();
   private static String lastFloor = "";
   private static String croesusFloor = "";
   private static long croesusAt = 0L;
   private static String lastSig = "";
   private static int stable = 0;
   private static boolean wasIn = false;
   /** Zaehlt Dungeon-Runs (fuer ChestVeil). */
   static int run = 0;
   private static volatile Pending testPending = null;
   public static boolean debug = false;
   private static String lastDbg = "";
   // Drop-Tracker: zuletzt angesehene Kiste + Inventar-Stand davor.
   private static List<Seen> view = null;
   private static Map<String, Integer> base = new HashMap<>();
   private static long viewAt = 0L;

   private Gamble() {
   }

   /** Loot-Eintrag: name = Anzeige, match = Name in der Kiste (Buch: Enchant ohne Stufe, Pet: Name#L/#E). */
   public record Loot(String name, int rank, String id, String match) implements DropLike {
      Loot(String name, int rank, String id) {
         this(name, rank, id, name);
      }

      @Override
      public String fixedId() {
         return this.id;
      }

      @Override
      public String fallback() {
         return null;
      }

      @Override
      public String coflId() {
         return this.id;
      }

      @Override
      public List<String> coflIds() {
         return List.of(this.id);
      }

      @Override
      public int reelWeight() {
         return switch (this.rank) {
            case 0 -> 400;
            case 1 -> 160;
            case 2 -> 50;
            case 3 -> 12;
            case 4 -> 3;
            default -> 1;
         };
      }
   }

   public record Pending(String name, String id, int rank, int floor, boolean master, double value, String chest, double cost) {
   }

   private static Loot shard(String name, int rank) {
      return new Loot(name + " Shard", rank, "SHARD_" + name.toUpperCase(Locale.ROOT).replace(' ', '_'));
   }

   /** SkyBlock-ID eines Kisten-Items. Shards heißen alle ATTRIBUTE_SHARD (oder gar nichts), gehandelt wird aber SHARD_NAME. */
   static String sbId(ItemStack st, String name) {
      String id = Gui.skyblockId(st);
      String n = name.replaceAll("\\sx[\\d,]+$", "").trim();
      if (!n.endsWith(" Shard") || id != null && !id.equals("ATTRIBUTE_SHARD")) {
         return id;
      }
      return shardId(n);
   }

   /** ID zu einem Drop-Namen aus den Loot-Tabellen, sonst aus dem Bazaar */
   static String idByName(String name) {
      if (name.startsWith("[Lvl ") && name.endsWith(" Spirit")) {
         return "PET_SPIRIT";
      }
      for (int f = 1; f <= 7; f++) {
         for (Loot l : pool(f, true)) {
            if (l.name().equalsIgnoreCase(name) && !l.id().equals("ENCHANTED_BOOK")) {
               return l.id();
            }
         }
      }
      return net.skynet.bazaar.ItemId.byName(name);
   }

   static String shardId(String n) {
      String r = net.skynet.bazaar.ItemId.resolve("ATTRIBUTE_SHARD", false, List.of(n));
      return r != null && r.startsWith("SHARD_") ? r : "SHARD_" + n.substring(0, n.length() - 6).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
   }

   /** Kosten der Kiste aus der Beschreibung des Öffnen-Knopfs: Coins und der Preis des Schlüssels. */
   static double cost(List<String> lore) {
      double cost = 0.0;
      for (String l : lore) {
         Matcher m = COINS.matcher(l);
         if (m.find()) {
            cost += Double.parseDouble(m.group(1).replace(",", ""));
         }
         if (l.contains("Dungeon Chest Key")) {
            double k = Prices.value("DUNGEON_CHEST_KEY");
            cost += Double.isNaN(k) ? 0.0 : k;
         }
      }
      return cost;
   }

   /**
    * Beim Kauf listet Hypixel den Inhalt im Chat auf. Shards tauchen danach nicht unbedingt im Inventar auf,
    * deshalb zählt für sie (und alles andere mit gleichem Namen) die Chatzeile.
    */
   static void onChat(String line) {
      long now = System.currentTimeMillis();
      if (REWARDS.matcher(line).matches()) {
         rewardsAt = now;
         return;
      }
      if (now - rewardsAt > 2000L || view == null) {
         return;
      }
      String n = line.replaceFirst("^RARE REWARD! ", "").replaceAll("\\sx[\\d,]+$", "").trim();
      for (Seen s : view) {
         if (s.key().equalsIgnoreCase(n)) {
            List<Seen> left = new ArrayList<>(view);
            left.remove(s);
            view = left.isEmpty() ? null : left;
            adjust(s.fk(), s.name(), 1);
            DungeonsClient.msg("§7Drop saved: §f" + s.name() + " §8(" + s.fk() + ")");
            return;
         }
      }
   }

   private record Item(String name, String id, String key, double value, int count) {
   }

   private record Seen(String key, String id, String name, String fk) {
   }

   private static Loot book(String ench, String lvl, int rank) {
      return new Loot(ench + " " + lvl, rank, "ENCHANTED_BOOK", ench);
   }

   private static Loot recomb(int rank) {
      return new Loot("Recombobulator 3000", rank, "RECOMBOBULATOR_3000");
   }

   private static Loot fuming(int rank) {
      return new Loot("Fuming Potato Book", rank, "FUMING_POTATO_BOOK");
   }

   private static Loot brooch() {
      return new Loot("Necromancer's Brooch", 1, "NECROMANCER_BROOCH");
   }

   // Rang 0 = gewöhnlich (nur Walze), 1 RARE, 2 VERY RARE, 3 CRAZY RARE, 4 RNGESUS, 5 GOLDEN (Haupt-Drop).
   // Quelle: RNG-Meter-Gewichte (hypixelskyblock.minecraft.wiki/w/RNG_Meters) + Marktwert.
   private static final List<Loot> COMMON = List.of(
      new Loot("Hot Potato Book", 0, "HOT_POTATO_BOOK"),
      new Loot("Wither Essence", 0, "ESSENCE_WITHER"),
      new Loot("Undead Essence", 0, "ESSENCE_UNDEAD"),
      new Loot("Enchanted Book", 0, "ENCHANTED_BOOK", "")
   );
   private static final List<List<Loot>> FLOORS = List.of(
      List.of(),
      List.of(
         recomb(5), new Loot("Bonzo's Staff", 4, "BONZO_STAFF"), new Loot("Bonzo's Mask", 3, "BONZO_MASK"), new Loot("Balloon Snake", 3, "BALLOON_SNAKE"),
         book("Ultimate Jerry", "I", 3), new Loot("Red Nose", 2, "RED_NOSE"), shard("Bonzo", 2), fuming(2), book("Bank", "I", 2), brooch()
      ),
      List.of(
         recomb(5), new Loot("Adaptive Blade", 4, "STONE_BLADE"), new Loot("Red Scarf", 4, "RED_SCARF"), new Loot("Adaptive Belt", 3, "ADAPTIVE_BELT"),
         new Loot("Scarf's Studies", 3, "SCARF_STUDIES"), shard("Scarf", 2), fuming(2), book("Bank", "I", 2), book("Ultimate Wise", "I", 1), brooch()
      ),
      List.of(
         new Loot("Adaptive Chestplate", 5, "ADAPTIVE_CHESTPLATE"), new Loot("Adaptive Leggings", 4, "ADAPTIVE_LEGGINGS"),
         new Loot("Adaptive Helmet", 3, "ADAPTIVE_HELMET"), new Loot("Adaptive Boots", 3, "ADAPTIVE_BOOTS"), recomb(3), book("Ultimate Jerry", "II", 3),
         new Loot("Suspicious Vial", 2, "SUSPICIOUS_VIAL"), fuming(2), book("Bank", "II", 1), book("Wisdom", "I", 1), brooch()
      ),
      List.of(
         new Loot("Spirit Pet (Legendary)", 5, "PET_SPIRIT", "Spirit#L"), new Loot("Spirit Wing", 4, "SPIRIT_WING"), new Loot("Spirit Bone", 4, "SPIRIT_BONE"),
         new Loot("Spirit Shortbow", 4, "ITEM_SPIRIT_BOW"), new Loot("Spirit Pet (Epic)", 3, "PET_SPIRIT", "Spirit#E"),
         new Loot("Spirit Boots", 3, "THORNS_BOOTS"), new Loot("Spirit Sword", 3, "SPIRIT_SWORD"), new Loot("Spirit Stone", 3, "SPIRIT_DECOY"), recomb(3),
         book("Ultimate Jerry", "II", 3), book("Rend", "II", 2), fuming(2), book("Bank", "II", 1), book("Wisdom", "I", 1)
      ),
      List.of(
         new Loot("Shadow Fury", 5, "SHADOW_FURY"), new Loot("Last Breath", 4, "LAST_BREATH"), new Loot("Shadow Assassin Chestplate", 4, "SHADOW_ASSASSIN_CHESTPLATE"),
         new Loot("Warped Stone", 4, "AOTE_STONE"), recomb(4), new Loot("Livid Dagger", 3, "LIVID_DAGGER"),
         new Loot("Shadow Assassin Helmet", 3, "SHADOW_ASSASSIN_HELMET"), new Loot("Shadow Assassin Leggings", 3, "SHADOW_ASSASSIN_LEGGINGS"),
         new Loot("Shadow Assassin Boots", 3, "SHADOW_ASSASSIN_BOOTS"), new Loot("Shadow Assassin Cloak", 3, "SHADOW_ASSASSIN_CLOAK"),
         book("Ultimate Jerry", "III", 3), book("Legion", "I", 2), book("Overload", "I", 2), new Loot("Dark Orb", 2, "DARK_ORB"), fuming(2),
         book("Lethality", "VI", 1), book("Bank", "III", 1), book("Wisdom", "II", 1)
      ),
      List.of(
         new Loot("Giant's Sword", 5, "GIANTS_SWORD"), new Loot("Precursor Eye", 4, "PRECURSOR_EYE"),
         new Loot("Necromancer Lord Chestplate", 4, "NECROMANCER_LORD_CHESTPLATE"), new Loot("Summoning Ring", 4, "SUMMONING_RING"),
         new Loot("Fel Skull", 3, "FEL_SKULL"), new Loot("Necromancer Sword", 3, "NECROMANCER_SWORD"),
         new Loot("Necromancer Lord Helmet", 3, "NECROMANCER_LORD_HELMET"), new Loot("Necromancer Lord Leggings", 3, "NECROMANCER_LORD_LEGGINGS"),
         new Loot("Necromancer Lord Boots", 3, "NECROMANCER_LORD_BOOTS"), new Loot("Soulweaver Gloves", 3, "SOULWEAVER_GLOVES"),
         new Loot("Sadan's Brooch", 3, "SADAN_BROOCH"), recomb(3), book("Ultimate Jerry", "III", 3), new Loot("Giant Tooth", 2, "GIANT_TOOTH"),
         book("Swarm", "I", 2), fuming(1), book("Bank", "III", 1)
      ),
      List.of(
         new Loot("Necron's Handle", 5, "NECRON_HANDLE"), new Loot("Storm the Fish", 2, "STORM_THE_FISH"), new Loot("Maxor the Fish", 2, "MAXOR_THE_FISH"),
         new Loot("Goldor the Fish", 2, "GOLDOR_THE_FISH"), new Loot("Implosion", 5, "IMPLOSION_SCROLL"), new Loot("Shadow Warp", 5, "SHADOW_WARP_SCROLL"),
         new Loot("Wither Shield", 5, "WITHER_SHIELD_SCROLL"), new Loot("Auto Recombobulator 3000", 4, "AUTO_RECOMBOBULATOR"), book("One For All", "I", 3),
         new Loot("Wither Chestplate", 4, "WITHER_CHESTPLATE"), book("Soul Eater", "I", 3), recomb(3), new Loot("Wither Leggings", 2, "WITHER_LEGGINGS"),
         new Loot("Wither Helmet", 2, "WITHER_HELMET"), new Loot("Wither Boots", 2, "WITHER_BOOTS"), new Loot("Wither Cloak Sword", 2, "WITHER_CLOAK"),
         book("Ultimate Jerry", "III", 2), new Loot("Wither Catalyst", 1, "WITHER_CATALYST"), new Loot("Wither Blood", 1, "WITHER_BLOOD"),
         new Loot("Precursor Gear", 1, "PRECURSOR_GEAR"), fuming(1)
      )
   );
   // Nur im Master Mode zusätzlich.
   private static final List<List<Loot>> MASTER = List.of(
      List.of(),
      List.of(new Loot("Master Skull - Tier 1", 3, "MASTER_SKULL_TIER_1")),
      List.of(new Loot("Master Skull - Tier 2", 3, "MASTER_SKULL_TIER_2")),
      List.of(new Loot("First Master Star", 4, "FIRST_MASTER_STAR"), new Loot("Master Skull - Tier 3", 2, "MASTER_SKULL_TIER_3")),
      List.of(
         new Loot("Spirit Mask", 4, "SPIRIT_MASK"), new Loot("Second Master Star", 4, "SECOND_MASTER_STAR"), new Loot("Master Skull - Tier 3", 2, "MASTER_SKULL_TIER_3")
      ),
      List.of(
         new Loot("Livid Dye", 5, "DYE_LIVID"), new Loot("Third Master Star", 4, "THIRD_MASTER_STAR"), new Loot("Master Skull - Tier 4", 3, "MASTER_SKULL_TIER_4")
      ),
      List.of(
         new Loot("Fourth Master Star", 4, "FOURTH_MASTER_STAR"), book("Giant Killer", "VII", 4), new Loot("Master Skull - Tier 4", 3, "MASTER_SKULL_TIER_4")
      ),
      List.of(
         new Loot("Dark Claymore", 5, "DARK_CLAYMORE"), new Loot("Necron Dye", 5, "DYE_NECRON"), new Loot("Fifth Master Star", 4, "FIFTH_MASTER_STAR"),
         new Loot("Master Skull - Tier 5", 4, "MASTER_SKULL_TIER_5"), book("Thunderlord", "VII", 3)
      )
   );
   public static final String[] BOSS = new String[]{"Watcher", "Bonzo", "Scarf", "The Professor", "Thorn", "Livid", "Sadan", "Necron"};
   public static final String[] ICON = new String[]{"BONZO_STAFF", "BONZO_STAFF", "SCARF_STUDIES", "ADAPTIVE_CHESTPLATE", "SPIRIT_WING", "SHADOW_FURY", "GIANTS_SWORD", "NECRON_HANDLE"};
   public static final int[] COLOR = new int[]{-43691, -43691, -5636096, -11141121, -11141291, -5635926, -22016, -7667457};

   private static int fc(int floor) {
      return Math.max(1, Math.min(7, floor));
   }

   /** Ganze Walze eines Floors (inkl. gewöhnlicher Sachen). */
   public static List<Loot> pool(int floor, boolean master) {
      List<Loot> l = new ArrayList<>(COMMON);
      l.addAll(FLOORS.get(fc(floor)));
      if (master) {
         l.addAll(MASTER.get(fc(floor)));
      }

      return l;
   }

   /** Trackbare Drops eines Floors (Rang ≥ 1), seltenste zuerst. */
   public static List<Loot> table(int floor, boolean master) {
      List<Loot> l = new ArrayList<>();
      for (Loot x : pool(floor, master)) {
         if (x.rank() >= 1) {
            l.add(x);
         }
      }

      l.sort((a, b) -> b.rank() - a.rank());
      return l;
   }

   public static String display(int floor, boolean master) {
      return (master ? "M" : "F") + fc(floor) + " · " + BOSS[fc(floor)];
   }

   static String strip(String s) {
      return net.skynet.common.Theme.strip(s).trim();
   }

   private static int romanToInt(String r) {
      return switch (r) {
         case "I" -> 1;
         case "II" -> 2;
         case "III" -> 3;
         case "IV" -> 4;
         case "V" -> 5;
         case "VI" -> 6;
         case "VII" -> 7;
         default -> 0;
      };
   }

   /** Buch: Enchant steht im Namen oder in den ersten Lore-Zeilen. Liefert z. B. {"One For All I", "One For All", "1"}. */
   static String[] bookInfo(String name, List<String> lore) {
      List<String> cand = new ArrayList<>();
      cand.add(strip(name));

      for (int i = 0; i < Math.min(2, lore.size()); i++) {
         cand.add(strip(lore.get(i)));
      }

      for (String c : cand) {
         Matcher m = BOOK.matcher(c);
         if (m.find() && !c.startsWith("Enchanted Book")) {
            return new String[]{c, m.group(1).trim(), String.valueOf(romanToInt(m.group(2)))};
         }
      }

      return null;
   }

   static double bookValue(String[] bi) {
      if (bi == null) {
         return Double.NaN;
      }

      String e = bi[1].toUpperCase(Locale.ROOT).replace("'", "").replaceAll("[^A-Z0-9]+", "_");
      for (String id : new String[]{"ENCHANTMENT_ULTIMATE_" + e + "_" + bi[2], "ENCHANTMENT_" + e + "_" + bi[2]}) {
         double v = Prices.value(id);
         if (!Double.isNaN(v) && v > 0.0) {
            return v;
         }
      }

      return Double.NaN;
   }

   /** Enchant eines Buchs aus der ID (ENCHANTMENT_ULTIMATE_ONE_FOR_ALL_1 → „one for all“), sonst null. */
   static String enchantOf(String id) {
      return id != null && id.startsWith("ENCHANTMENT_") ? enchantKey(id.substring(12).replaceAll("_\\d+$", "")) : null;
   }

   /** „Ultimate Jerry“, „ULTIMATE_JERRY“ und „jerry“ → „jerry“. */
   static String enchantKey(String s) {
      return s.toLowerCase(Locale.ROOT).replace('_', ' ').replace("'", "").replaceFirst("^ultimate ", "").trim();
   }

   /** Schlüssel zum Abgleich mit Loot.match: Buch → Enchant, Pet → Name (Spirit → Spirit#L/#E), sonst Name ohne „xN“. */
   static String keyOf(ItemStack st) {
      String name = strip(Gui.name(st));
      String id = Gui.skyblockId(st);
      String ench = enchantOf(id);
      if (ench != null) {
         // Buch mit Enchant-Tag: gleicher Schlüssel für Kiste und Inventar
         return id;
      }

      if ("ENCHANTED_BOOK".equals(id)) {
         String[] bi = bookInfo(name, Gui.lore(st));
         return bi == null ? "" : bi[1];
      }

      Matcher pm = PET.matcher(name);
      if (pm.find()) {
         String pet = pm.group(1).trim();
         if (pet.equals("Spirit")) {
            boolean leg = false;
            for (String l : Gui.lore(st)) {
               if (strip(l).contains("LEGENDARY")) {
                  leg = true;
               }
            }

            return leg ? "Spirit#L" : "Spirit#E";
         }

         return pet;
      }

      return name.replaceAll("\\sx[\\d,]+$", "");
   }

   static Loot find(int floor, boolean master, String key, String id) {
      List<Loot> p = pool(floor, master);
      for (Loot l : p) {
         if (!l.match().isEmpty() && l.match().equalsIgnoreCase(key)) {
            return l;
         }
      }

      String ench = enchantOf(id);
      if (ench != null) {
         for (Loot l : p) {
            if (l.id().equals("ENCHANTED_BOOK") && !l.match().isEmpty() && enchantKey(l.match()).equals(ench)) {
               return l;
            }
         }
      }

      if (id != null && !id.isEmpty() && !id.equals("ENCHANTED_BOOK") && !id.equals("PET")) {
         for (Loot l : p) {
            if (l.id().equals(id)) {
               return l;
            }
         }
      }

      return null;
   }

   /** Wert eines Kisten-Items (inkl. Bücher, Essenz, Anzahl). NaN = unbekannt. */
   static double value(ItemStack st, String name, String[] outName) {
      String id = sbId(st, name);
      Matcher em = ESSENCE.matcher(name);
      if (em.find() && (id == null || id.startsWith("ESSENCE"))) {
         int n = em.group(2) != null ? Integer.parseInt(em.group(2).replace(",", "")) : st.getCount();
         double per = Prices.value("ESSENCE_" + em.group(1).toUpperCase(Locale.ROOT));
         return Double.isNaN(per) ? Double.NaN : per * n;
      }

      if (id == null) {
         return Double.NaN;
      }

      if (id.equals("ENCHANTED_BOOK")) {
         String[] bi = bookInfo(name, Gui.lore(st));
         if (bi != null && outName != null) {
            outName[0] = bi[0];
         }

         return bookValue(bi);
      }

      int n = st.getCount();
      Matcher am = AMOUNT.matcher(name);
      if (am.find()) {
         n = Math.max(n, Integer.parseInt(am.group(1).replace(",", "")));
      }

      double per = Prices.value(id);
      return Double.isNaN(per) ? Double.NaN : per * n;
   }

   /** Seltenheit eines Kisten-Items: aus der Tabelle; Unbekanntes ≥ 100 M zählt als RNGESUS. */
   static int rankOf(int floor, boolean master, Item it) {
      Loot l = find(floor, master, it.key(), it.id());
      if (l != null) {
         return l.rank();
      }
      if (it.id().startsWith("SHARD_")) {
         return it.value() >= 5.0E6 ? 3 : 2; // Shard, der noch in keiner Tabelle steht
      }

      return !Double.isNaN(it.value()) && it.value() >= 1.0E8 ? 4 : 0;
   }

   /** Aktueller Floor: im Dungeon direkt, sonst Croesus-Menü (≤ 10 min) oder letzter Run. */
   static String floorNow() {
      if (!Dungeon.floor.isEmpty()) {
         return Dungeon.floor;
      } else if (!croesusFloor.isEmpty() && System.currentTimeMillis() - croesusAt < 600000L) {
         return croesusFloor;
      } else {
         return lastFloor.isEmpty() ? "F7" : lastFloor;
      }
   }

   // ---------- Drop-Tracker ----------

   public static int count(String fk, String name) {
      Map<String, Integer> m = Config.D.drops.get(fk);
      return m == null ? 0 : m.getOrDefault(name, 0);
   }

   public static void adjust(String fk, String name, int d) {
      Map<String, Integer> m = Config.D.drops.computeIfAbsent(fk, k -> new HashMap<>());
      int n = Math.max(0, m.getOrDefault(name, 0) + d);
      if (n == 0) {
         m.remove(name);
      } else {
         m.put(name, n);
      }

      Config.save();
   }

   public interface Owned {
      void add(String name, String id, int rank, String floor, long count);
   }

   /** Alle bisher gezählten Drops, für die Trophäenhalle */
   public static void owned(Owned out) {
      for (Map.Entry<String, Map<String, Integer>> f : Map.copyOf(Config.D.drops).entrySet()) {
         String fk = f.getKey();
         if (!fk.matches("[FM][1-7]")) {
            continue;
         }
         boolean master = fk.charAt(0) == 'M';
         int floor = fk.charAt(1) - '0';
         for (Map.Entry<String, Integer> e : Map.copyOf(f.getValue()).entrySet()) {
            Loot l = null;
            for (Loot x : pool(floor, master)) {
               if (x.name().equals(e.getKey())) {
                  l = x;
               }
            }
            out.add(e.getKey(), l == null ? null : l.id(), l == null ? 1 : l.rank(), fk, e.getValue());
         }
      }
   }

   public static int total(String fk) {
      Map<String, Integer> m = Config.D.drops.get(fk);
      int t = 0;
      if (m != null) {
         for (int v : m.values()) {
            t += v;
         }
      }

      return t;
   }

   private static Map<String, Integer> invCounts(Minecraft mc, List<Seen> keys) {
      Map<String, Integer> out = new HashMap<>();
      Inventory inv = mc.player.getInventory();

      for (int i = 0; i < inv.getContainerSize(); i++) {
         ItemStack st = inv.getItem(i);
         if (st.isEmpty()) {
            continue;
         }

         String k = keyOf(st);
         for (Seen s : keys) {
            if (s.key().equalsIgnoreCase(k)) {
               out.merge(s.key(), st.getCount(), Integer::sum);
               break;
            }
         }
      }

      return out;
   }

   /** Vergleicht Inventar mit dem Stand beim Ansehen: neu dazugekommen = Drop eingesammelt. */
   private static void track(Minecraft mc) {
      if (view == null || mc.player == null) {
         return;
      }

      if (System.currentTimeMillis() - viewAt > 5000L) {
         view = null;
         return;
      }

      Map<String, Integer> now = invCounts(mc, view);
      List<Seen> left = new ArrayList<>();

      for (Seen s : view) {
         if (now.getOrDefault(s.key(), 0) > base.getOrDefault(s.key(), 0)) {
            adjust(s.fk(), s.name(), 1);
            DungeonsClient.msg("§7Drop saved: §f" + s.name() + " §8(" + s.fk() + ")");
         } else {
            left.add(s);
         }
      }

      view = left.isEmpty() ? null : left;
   }

   public static void tick(Minecraft mc) {
      // Neuer Run → Kisten dürfen wieder gambeln.
      if (Dungeon.inDungeon && !wasIn) {
         DONE.clear();
         run++;
      }

      wasIn = Dungeon.inDungeon;
      if (!Dungeon.floor.isEmpty()) {
         lastFloor = Dungeon.floor;
      }

      track(mc);
      if (testPending != null && mc.gui.screen() == null) {
         Pending tp = testPending;
         testPending = null;
         mc.gui.setScreen(new DungeonSpin(tp));
         return;
      }

      Screen sc = mc.gui.screen();
      if (!(sc instanceof AbstractContainerScreen<?> acs)) {
         lastSig = "";
         stable = 0;
         return;
      }

      String title = strip(Gui.title(acs));
      Matcher cm = CROESUS.matcher(title);
      if (cm.find()) {
         croesusFloor = cm.group(2) == null ? "E" : (cm.group(1) != null ? "M" : "F") + romanToInt(cm.group(2));
         croesusAt = System.currentTimeMillis();
      }

      if (mc.player == null) {
         return;
      }

      boolean titleOk = ChestProfit.isRewardChest(title);
      boolean hasOpen = false;
      double cost = 0.0;
      List<Item> items = new ArrayList<>();
      StringBuilder sig = new StringBuilder(title);

      for (Slot slot : Gui.chestSlots(acs)) {
         ItemStack st = slot.getItem();
         if (st.isEmpty()) {
            continue;
         }

         String name = strip(Gui.name(st));
         if (isOpenButton(name)) {
            hasOpen = true;
            cost = cost(Gui.lore(st));
            continue;
         }

         if (filler(name, Gui.itemId(st))) {
            continue;
         }

         String[] nm = new String[]{name};
         double v = value(st, name, nm);
         String id = sbId(st, name);
         items.add(new Item(nm[0], id == null ? "" : id, keyOf(st), v, st.getCount()));
         sig.append('|').append(name).append('x').append(st.getCount());
      }

      // Kiste erkannt, wenn Titel passt oder der „Open Reward Chest“-Knopf da ist.
      if (!titleOk && !hasOpen) {
         if (title.toLowerCase(Locale.ROOT).contains("chest")) {
            dbg(title, "kein Kisten-Titel und kein Öffnen-Knopf");
         }

         return;
      }

      if (items.isEmpty()) {
         dbg(title, "keine Items gefunden (Titel " + titleOk + ", Knopf " + hasOpen + ")");
         return;
      }

      String fl = floorNow();
      if (fl.length() < 2) {
         dbg(title, "Floor unbekannt/Entrance: '" + fl + "'");
         return;
      }

      int floor = fc(fl.charAt(1) - '0');
      boolean master = fl.startsWith("M");
      String fk = (master ? "M" : "F") + floor;
      Item best = null;
      int bestRank = -1;
      List<Seen> seen = new ArrayList<>();

      for (Item it : items) {
         int r = rankOf(floor, master, it);
         if (r >= 1) {
            Loot l = find(floor, master, it.key(), it.id());
            seen.add(new Seen(it.key(), it.id(), l != null ? l.name() : it.name(), fk));
         }

         if (best == null || r > bestRank || r == bestRank && score(it) > score(best)) {
            best = it;
            bestRank = r;
         }
      }

      // Tracker: Stand merken, solange die Kiste offen ist.
      if (!seen.isEmpty()) {
         view = seen;
         base = invCounts(mc, seen);
         viewAt = System.currentTimeMillis();
      }

      if (!Config.D.gamble) {
         dbg(title, "Gambling ist aus");
         return;
      }

      // Inhalt muss 3 Ticks gleich bleiben (Hypixel füllt die Kiste nach dem Öffnen).
      String s = sig.toString();
      if (!s.equals(lastSig)) {
         lastSig = s;
         stable = 0;
         return;
      }

      if (++stable < 3) {
         return;
      }

      String key = fl + "|" + s;
      if (DONE.contains(key)) {
         return;
      }

      DONE.add(key);
      if (DONE.size() > 300) {
         DONE.remove(DONE.iterator().next());
      }

      boolean sPlus = Config.D.gambleSPlus && title.toLowerCase(Locale.ROOT).contains("bedrock");
      if (!sPlus && bestRank < Config.D.minRank) {
         dbg(title, fl + ": bestes Item '" + best.name() + "' Rang " + bestRank + " < " + Config.D.minRank + " → kein Gamble");
         return;
      }

      dbg(title, fl + ": Gamble mit '" + best.name() + "' (Rang " + bestRank + (sPlus ? ", Bedrock" : "") + ")");

      Loot l = find(floor, master, best.key(), best.id());
      Pending p = new Pending(l != null ? l.name() : best.name(), l != null ? l.id() : best.id(), Math.max(1, bestRank), floor, master, best.value(), title, cost);
      mc.player.closeContainer();
      mc.gui.setScreen(new DungeonSpin(p));
   }

   /** Rahmen/Knoepfe, die nicht zum Kisteninhalt zaehlen. */
   private static boolean filler(String name, String mcId) {
      return mcId.contains("glass_pane") || mcId.equals("barrier") || mcId.equals("arrow") || name.startsWith("Reroll") || name.startsWith("Kismet")
         || name.startsWith("Go Back") || name.startsWith("Close");
   }

   /** Wurde diese Kiste (gleicher Inhalt, gleicher Floor) schon ausgewertet? Dann kein Spoiler-Schutz mehr noetig. */
   static boolean rolled(AbstractContainerScreen<?> acs) {
      String title = strip(Gui.title(acs));
      StringBuilder sig = new StringBuilder(title);
      boolean any = false;
      for (Slot slot : Gui.chestSlots(acs)) {
         ItemStack st = slot.getItem();
         if (st == null || st.isEmpty()) {
            continue;
         }
         String name = strip(Gui.name(st));
         if (isOpenButton(name) || filler(name, Gui.itemId(st))) {
            continue;
         }
         any = true;
         sig.append('|').append(name).append('x').append(st.getCount());
      }
      return any && DONE.contains(floorNow() + "|" + sig);
   }

   /** Wuerde diese Kiste rollen? 1 = ja, 0 = nein (nichts Wertvolles), -1 = noch unklar (leer / Floor unbekannt). Gleiche Regeln wie tick(). */
   static int wouldRoll(AbstractContainerScreen<?> acs) {
      String title = strip(Gui.title(acs));
      String fl = floorNow();
      if (fl.length() < 2) {
         return -1;
      }
      int floor = fc(fl.charAt(1) - '0');
      boolean master = fl.startsWith("M");
      int bestRank = -1;
      boolean any = false;
      for (Slot slot : Gui.chestSlots(acs)) {
         ItemStack st = slot.getItem();
         if (st == null || st.isEmpty()) {
            continue;
         }
         String name = strip(Gui.name(st));
         if (isOpenButton(name) || filler(name, Gui.itemId(st))) {
            continue;
         }
         any = true;
         String[] nm = new String[]{name};
         double v = value(st, name, nm);
         String id = sbId(st, name);
         bestRank = Math.max(bestRank, rankOf(floor, master, new Item(nm[0], id == null ? "" : id, keyOf(st), v, st.getCount())));
      }
      if (!any) {
         return -1;
      }
      boolean sPlus = Config.D.gambleSPlus && title.toLowerCase(Locale.ROOT).contains("bedrock");
      return sPlus || bestRank >= Config.D.minRank ? 1 : 0;
   }

   /** „Open Reward Chest“ (auch mit Zusätzen wie Kosten/Farbcodes). */
   private static boolean isOpenButton(String name) {
      String n = name.toLowerCase(Locale.ROOT);
      return n.contains("open reward chest") || n.startsWith("open") && n.contains("chest");
   }

   /** /skynetd gamble debug: Grund im Chat, je Kiste und Grund nur einmal. */
   private static void dbg(String title, String why) {
      if (!debug) {
         return;
      }

      String k = title + "|" + why;
      if (!k.equals(lastDbg)) {
         lastDbg = k;
         DungeonsClient.msg("§8[Gamble] §7" + title + ": §f" + why);
      }
   }

   private static double score(Item it) {
      return Double.isNaN(it.value()) ? -1.0 : it.value();
   }

   /** Test: /skynetd gamble f7|m7 – Spin mit dem Haupt-Drop des Floors. */
   public static void test(int floor, boolean master) {
      Loot best = table(floor, master).get(0);
      net.skynet.common.Clip.test(best.name());
      testPending = new Pending(best.name(), best.id(), best.rank(), fc(floor), master, Double.NaN, "Bedrock Chest", 2000000.0);
   }
}
