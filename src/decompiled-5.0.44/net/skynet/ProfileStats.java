package net.skynet;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.Map.Entry;

public final class ProfileStats {
   public long firstJoin;
   public double kills;
   public double deaths;
   public double highestCrit;
   public double sbXp;
   public final Map<String, Double> essence = new LinkedHashMap<>();
   public String faction = "";
   public String selectedClass = "";
   public double mageRep;
   public double barbRep;
   public double secrets;
   public double cataXp;
   public int medalGold;
   public int medalSilver;
   public int medalBronze;
   public int minions;
   public int collections;
   public final Map<String, Double> classLv = new LinkedHashMap<>();
   public final double[] floorComp = new double[8];
   public final double[] floorFast = new double[8];
   public final double[] masterComp = new double[8];
   public final double[] masterFast = new double[8];
   public final List<double[]> slayerKills = new ArrayList<>();
   public double hotmXp;
   public double tokens;
   public double tokensSpent;
   public int hotmLv;
   public final double[] powder = new double[3];
   public final double[] powderSpent = new double[3];
   public String ability = "";
   public final Map<String, Integer> nodes = new LinkedHashMap<>();
   public final Map<String, Map<String, Integer>> trees = new LinkedHashMap<>();
   public String activeTree = "mining";
   public String shownTree = "mining";
   public double hotfXp;
   public final List<ProfileStats.Pet> pets = new ArrayList<>();
   private static final long[] HOTM = new long[]{3000L, 12000L, 37000L, 97000L, 197000L, 347000L, 557000L, 847000L, 1247000L};
   private static final String[] ESS = new String[]{"WITHER", "DRAGON", "SPIDER", "UNDEAD", "DIAMOND", "GOLD", "ICE", "CRIMSON"};
   private static final String[] CLASSES = new String[]{"healer", "mage", "berserk", "archer", "tank"};
   private static final String[] SLAYER_KEYS = new String[]{"zombie", "spider", "wolf", "enderman", "blaze", "vampire"};
   private static final Map<String, String> ALIAS = Map.of(
      "core_of_the_mountain",
      "special_0",
      "quick_forge",
      "forge_time",
      "luck_of_the_cave",
      "random_event",
      "sky_mall",
      "daily_effect",
      "seasoned_mineman",
      "mining_experience",
      "speedy_mineman",
      "mining_speed_2",
      "fortunate_mineman",
      "mining_fortune_2"
   );
   private static final Map<Profiles.Prof, ProfileStats> CACHE = new WeakHashMap<>();
   private static List<ProfileStats.Perk> perks;
   private static Profiles.Prof lastProf;
   private static ProfileStats lastStats;
   public JsonObject raw;
   private static final int[] PET_XP = new int[]{
      100,
      110,
      120,
      130,
      145,
      160,
      175,
      190,
      210,
      230,
      250,
      275,
      300,
      330,
      360,
      400,
      440,
      490,
      540,
      600,
      660,
      730,
      800,
      880,
      960,
      1050,
      1150,
      1260,
      1380,
      1510,
      1650,
      1800,
      1960,
      2130,
      2310,
      2500,
      2700,
      2920,
      3160,
      3420,
      3700,
      4000,
      4350,
      4750,
      5200,
      5700,
      6300,
      7000,
      7800,
      8700,
      9700,
      10800,
      12000,
      13300,
      14700,
      16200,
      17800,
      19500,
      21300,
      23200,
      25200,
      27400,
      29800,
      32400,
      35200,
      38200,
      41400,
      44800,
      48400,
      52200,
      56200,
      60400,
      64800,
      69400,
      74200,
      79200,
      84700,
      90700,
      97200,
      104200,
      111700,
      119700,
      128200,
      137200,
      146700,
      156700,
      167700,
      179700,
      192700,
      206700,
      221700,
      237700,
      254700,
      272700,
      291700,
      311700,
      333700,
      357700,
      383700,
      411700,
      441700,
      476700,
      516700,
      561700,
      611700,
      666700,
      726700,
      791700,
      861700,
      936700,
      1016700,
      1101700,
      1191700,
      1286700,
      1386700,
      1496700,
      1616700,
      1746700,
      1886700
   };

   private static Map<String, Integer> readNodes(JsonObject o) {
      Map<String, Integer> r = new LinkedHashMap<>();

      for (Entry<String, JsonElement> e : o.entrySet()) {
         try {
            if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isNumber()) {
               r.put(e.getKey(), e.getValue().getAsInt());
            }
         } catch (Exception var5) {
         }
      }

      return r;
   }

   public void selectTree(String key) {
      this.shownTree = key;
      this.nodes.clear();
      Map<String, Integer> t = this.trees.get(key);
      if (t != null) {
         this.nodes.putAll(t);
      }

      JsonObject stree = obj(this.raw, "skill_tree");
      if (stree != null && (obj(obj(this.raw, "mining_core"), "nodes") == null || obj(obj(this.raw, "mining_core"), "nodes").size() <= 0)) {
         String ab = str(obj(stree, "selected_ability"), key);
         if (ab.isEmpty() && key.equals("mining")) {
            ab = str(obj(stree, "selected_ability"), "mining_1");
         }

         this.ability = ab;
         String suffix = key.equals("mining") ? "" : key.substring("mining".length());
         this.tokensSpent = num(obj(stree, "tokens_spent"), "mountain" + suffix);
      }
   }

   public List<String> usedTrees() {
      List<String> l = new ArrayList<>();

      for (Entry<String, Map<String, Integer>> e : this.trees.entrySet()) {
         if (e.getValue().size() > 1) {
            l.add(e.getKey());
         }
      }

      if (l.isEmpty()) {
         l.addAll(this.trees.keySet());
      }

      return l;
   }

   public static synchronized List<ProfileStats.Perk> perks() {
      if (perks != null) {
         return perks;
      }

      List<ProfileStats.Perk> l = new ArrayList<>();

      try (InputStream in = ProfileStats.class.getResourceAsStream("/assets/skynet/hotm.json")) {
         if (in != null) {
            for (JsonElement e : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
               JsonObject o = e.getAsJsonObject();
               l.add(
                  new ProfileStats.Perk(
                     o.get("key").getAsString(),
                     o.get("name").getAsString(),
                     o.get("x").getAsInt(),
                     o.get("y").getAsInt(),
                     o.get("max").getAsInt(),
                     o.get("powder").getAsString(),
                     o.get("ability").getAsBoolean()
                  )
               );
            }
         }
      } catch (Exception var7) {
      }

      perks = l;
      return l;
   }

   public static synchronized ProfileStats of(Profiles.Prof p) {
      if (p == lastProf && lastStats != null) {
         return lastStats;
      }

      lastStats = new ProfileStats(p);
      lastProf = p;
      return lastStats;
   }

   private static JsonObject obj(JsonObject o, String... path) {
      for (String k : path) {
         if (o == null || !o.has(k) || !o.get(k).isJsonObject()) {
            return null;
         }

         o = o.getAsJsonObject(k);
      }

      return o;
   }

   private static double num(JsonObject o, String k) {
      try {
         return o != null && o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsDouble() : 0.0;
      } catch (Exception e) {
         return 0.0;
      }
   }

   private static String str(JsonObject o, String k) {
      try {
         return o != null && o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
      } catch (Exception e) {
         return "";
      }
   }

   public int perkLevel(ProfileStats.Perk p) {
      Integer v = this.nodes.get(p.key());
      if (v == null && ALIAS.containsKey(p.key())) {
         v = this.nodes.get(ALIAS.get(p.key()));
      }

      return v == null ? 0 : v;
   }

   public static String essenceId(String e) {
      return "ESSENCE_" + e;
   }

   public static String[] essences() {
      return ESS;
   }

   public static String[] classes() {
      return CLASSES;
   }

   public double n(String... path) {
      JsonObject o = this.raw;

      for (int i = 0; i < path.length - 1; i++) {
         o = obj(o, path[i]);
      }

      return num(o, path[path.length - 1]);
   }

   public String s(String... path) {
      JsonObject o = this.raw;

      for (int i = 0; i < path.length - 1; i++) {
         o = obj(o, path[i]);
      }

      return str(o, path[path.length - 1]);
   }

   public JsonObject o(String... path) {
      return obj(this.raw, path);
   }

   public int count(String... path) {
      JsonObject o = this.raw;

      for (int i = 0; i < path.length - 1; i++) {
         o = obj(o, path[i]);
      }

      String k = path[path.length - 1];
      if (o != null && o.has(k)) {
         JsonElement e = o.get(k);
         return e.isJsonArray() ? e.getAsJsonArray().size() : (e.isJsonObject() ? e.getAsJsonObject().size() : 0);
      } else {
         return 0;
      }
   }

   public static int petLevel(double exp, String tier, String type) {
      int off = switch (tier == null ? "" : tier) {
         case "COMMON" -> 0;
         case "UNCOMMON" -> 6;
         case "RARE" -> 11;
         case "EPIC" -> 16;
         default -> 20;
      };
      int max = type != null && type.matches("GOLDEN_DRAGON|JADE_DRAGON|ROSE_DRAGON") ? 200 : 100;
      int l = 1;
      double x = exp;

      while (l < max) {
         int need = PET_XP[Math.min(off + l - 1, PET_XP.length - 1)];
         if (x < need) {
            break;
         }

         x -= need;
         l++;
      }

      return l;
   }

   private ProfileStats(Profiles.Prof p) {
      JsonObject m = p.raw();
      this.raw = m;
      if (m != null) {
         this.firstJoin = (long)num(obj(m, "profile"), "first_join");
         this.sbXp = num(obj(m, "leveling"), "experience");
         JsonObject ps = obj(m, "player_stats");
         this.kills = num(obj(ps, "kills"), "total");
         this.deaths = num(obj(ps, "deaths"), "total");
         this.highestCrit = num(ps, "highest_critical_damage");
         JsonObject es = obj(m, "currencies", "essence");

         for (String e : ESS) {
            this.essence.put(e, num(obj(es, e), "current"));
         }

         JsonObject ni = obj(m, "nether_island_player_data");
         this.faction = str(ni, "selected_faction");
         this.mageRep = num(ni, "mages_reputation");
         this.barbRep = num(ni, "barbarians_reputation");
         JsonObject med = obj(m, "jacobs_contest", "medals_inv");
         this.medalGold = (int)num(med, "gold");
         this.medalSilver = (int)num(med, "silver");
         this.medalBronze = (int)num(med, "bronze");
         JsonObject pd = obj(m, "player_data");
         if (pd != null && pd.has("crafted_generators") && pd.get("crafted_generators").isJsonArray()) {
            Set<String> types = new HashSet<>();

            for (JsonElement e : pd.getAsJsonArray("crafted_generators")) {
               String s = e.getAsString();
               types.add(s);
            }

            this.minions = types.size();
         }

         JsonObject col = obj(m, "collection");
         this.collections = col == null ? 0 : col.size();
         JsonObject dg = obj(m, "dungeons");
         this.selectedClass = str(dg, "selected_dungeon_class");
         this.secrets = num(dg, "secrets");
         JsonObject cls = obj(dg, "player_classes");

         for (String c : CLASSES) {
            this.classLv.put(c, num(obj(cls, c), "experience"));
         }

         JsonObject cata = obj(dg, "dungeon_types", "catacombs");
         JsonObject mm = obj(dg, "dungeon_types", "master_catacombs");
         this.cataXp = num(cata, "experience");

         for (int f = 0; f < 8; f++) {
            String k = String.valueOf(f);
            this.floorComp[f] = num(obj(cata, "tier_completions"), k);
            this.floorFast[f] = num(obj(cata, "fastest_time_s_plus"), k);
            this.masterComp[f] = num(obj(mm, "tier_completions"), k);
            this.masterFast[f] = num(obj(mm, "fastest_time_s_plus"), k);
         }

         JsonObject sb = obj(m, "slayer", "slayer_bosses");

         for (String s : SLAYER_KEYS) {
            double[] k = new double[5];

            for (int t = 0; t < 5; t++) {
               k[t] = num(obj(sb, s), "boss_kills_tier_" + t);
            }

            this.slayerKills.add(k);
         }

         JsonObject mc = obj(m, "mining_core");
         JsonObject stree = obj(m, "skill_tree");
         this.hotmXp = num(mc, "experience");
         if (this.hotmXp <= 0.0) {
            this.hotmXp = num(obj(stree, "experience"), "mining");
         }

         int l = 0;

         while (l < HOTM.length && this.hotmXp >= HOTM[l]) {
            l++;
         }

         this.hotmLv = l + 1;
         this.tokens = num(mc, "tokens");
         String[] pw = new String[]{"mithril", "gemstone", "glacite"};

         for (int i = 0; i < 3; i++) {
            this.powder[i] = num(mc, "powder_" + pw[i]);
            double total = num(mc, "powder_" + pw[i] + "_total");
            this.powderSpent[i] = total > 0.0 ? Math.max(0.0, total - this.powder[i]) : num(mc, "powder_spent_" + pw[i]);
         }

         JsonObject oldNodes = obj(mc, "nodes");
         if (oldNodes != null && oldNodes.size() > 0) {
            this.trees.put("mining", readNodes(oldNodes));
            this.activeTree = "mining";
            this.ability = str(mc, "selected_pickaxe_ability");
            this.tokensSpent = num(mc, "tokens_spent");
         } else {
            JsonObject all = obj(stree, "nodes");
            if (all != null) {
               for (String k : all.keySet()) {
                  if (k.equals("mining") || k.startsWith("mining_")) {
                     JsonObject t = obj(all, k);
                     if (t != null) {
                        this.trees.put(k, readNodes(t));
                     }
                  }
               }
            }

            int slot = (int)num(obj(stree, "selected_skill_tree_slot"), "mining");
            this.activeTree = slot <= 1 ? "mining" : "mining_" + slot;
            if (!this.trees.containsKey(this.activeTree) && !this.trees.isEmpty()) {
               this.activeTree = this.trees.keySet().iterator().next();
            }

            this.hotfXp = num(obj(stree, "experience"), "foraging");
         }

         this.selectTree(this.activeTree);
         JsonObject pt = obj(m, "pets_data");
         if (pt != null && pt.has("pets") && pt.get("pets").isJsonArray()) {
            for (JsonElement e : pt.getAsJsonArray("pets")) {
               JsonObject o = e.getAsJsonObject();
               this.pets
                  .add(
                     new ProfileStats.Pet(
                        str(o, "type"),
                        str(o, "tier"),
                        num(o, "exp"),
                        o.has("active") && !o.get("active").isJsonNull() && o.get("active").getAsBoolean(),
                        str(o, "heldItem"),
                        str(o, "skin")
                     )
                  );
            }

            this.pets.sort((x, y) -> {
               if (x.active() != y.active()) {
                  return x.active() ? -1 : 1;
               }

               int r = Integer.compare(tierIdx(y.tier()), tierIdx(x.tier()));
               return r != 0 ? r : Double.compare(y.exp(), x.exp());
            });
         }
      }
   }

   public static int tierIdx(String t) {
      return List.of(Data.PET_TIERS).indexOf(t);
   }

   public static double cataLevel(double xp) {
      long[] cum = new long[]{
         50L,
         125L,
         235L,
         395L,
         625L,
         955L,
         1425L,
         2095L,
         3045L,
         4385L,
         6275L,
         8940L,
         12700L,
         17960L,
         25340L,
         35640L,
         50040L,
         70040L,
         97640L,
         135640L,
         188140L,
         259640L,
         356640L,
         488640L,
         668640L,
         911640L,
         1239640L,
         1684640L,
         2284640L,
         3084640L,
         4149640L,
         5559640L,
         7459640L,
         9959640L,
         13259640L,
         17559640L,
         23159640L,
         30359640L,
         39559640L,
         51559640L,
         66559640L,
         85559640L,
         109559640L,
         139559640L,
         177559640L,
         225559640L,
         285559640L,
         360559640L,
         453559640L,
         569809640L
      };
      return Profiles.level(xp, cum, 50);
   }

   public record Perk(String key, String name, int x, int y, int max, String powder, boolean ability) {
   }

   public record Pet(String type, String tier, double exp, boolean active, String held, String skin) {
   }
}
