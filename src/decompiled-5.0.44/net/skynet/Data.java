package net.skynet;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Data {
   private static final Logger LOG = LoggerFactory.getLogger("SkyNet");
   private static final String HY = "https://api.hypixel.net/v2";
   private static final String CF = "https://sky.coflnet.com/api";
   public static final double BZ_TAX = 0.0125;
   public static volatile List<Data.FireSale> firesales = List.of();
   public static volatile Map<String, Data.Skill> skills = Map.of();
   public static volatile Map<String, Data.Bz> bazaar = Map.of();
   public static volatile Map<String, Data.Item> items = Map.of();
   public static volatile Map<String, Double> lbin = Map.of();
   public static volatile List<Data.Craft> crafts = List.of();
   public static volatile String mayor = null;
   public static volatile String minister = null;
   public static volatile List<Data.Perk> perks = List.of();
   public static volatile Set<String> perkNames = Set.of();
   public static volatile int version = 0;
   public static volatile long updatedAt = 0L;
   public static volatile String error = null;
   private static volatile boolean loading = false;
   private static long lastSlow = 0L;
   private static final Map<Character, String> MC_TIER = Map.of(
      'f', "COMMON", 'a', "UNCOMMON", '9', "RARE", '5', "EPIC", '6', "LEGENDARY", 'd', "MYTHIC", 'b', "DIVINE", 'c', "SPECIAL"
   );
   public static volatile List<Data.Candidate> candidates = List.of();
   public static volatile int electionYear = 0;
   public static final String[] PET_TIERS = new String[]{"COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"};

   private Data() {
   }

   public static boolean loading() {
      return loading;
   }

   public static synchronized void refresh() {
      if (!loading) {
         loading = true;
         long now = System.currentTimeMillis();
         boolean slow = now - lastSlow > 1800000L || items.isEmpty();
         if (slow) {
            lastSlow = now;
         }

         CompletableFuture<Void> bz = Http.read("https://api.hypixel.net/v2/skyblock/bazaar", Data::readBazaar).thenAccept(m -> {
            bazaar = (Map<String, Data.Bz>)m;
            error = null;
         }).exceptionally(Data::fail);
         CompletableFuture<Void> lb = Http.json("https://sky.coflnet.com/api/prices/neu").thenAccept(Data::parseLbin).exceptionally(Data::fail);
         CompletableFuture<Void> cr = Http.json("https://sky.coflnet.com/api/craft/profit").thenAccept(Data::parseCraft).exceptionally(Data::fail);
         CompletableFuture<Void> fs = Http.json("https://api.hypixel.net/v2/skyblock/firesales").thenAccept(Data::parseFireSales).exceptionally(Data::fail);
         CompletableFuture<Void> all = slow
            ? CompletableFuture.allOf(
               bz,
               lb,
               cr,
               fs,
               Http.json("https://api.hypixel.net/v2/resources/skyblock/items").thenAccept(Data::parseItems).exceptionally(Data::fail),
               Http.json("https://api.hypixel.net/v2/resources/skyblock/election").thenAccept(Data::parseElection).exceptionally(Data::fail),
               Http.json("https://api.hypixel.net/v2/resources/skyblock/skills").thenAccept(Data::parseSkills).exceptionally(Data::fail)
            )
            : CompletableFuture.allOf(bz, lb, cr, fs);
         all.whenComplete((v, e) -> {
            loading = false;
            updatedAt = System.currentTimeMillis();
            version++;
         });
      }
   }

   private static Void fail(Throwable t) {
      error = t.getCause() != null ? t.getCause().getMessage() : t.getMessage();
      LOG.warn("SkyNet: Daten konnten nicht geladen werden: {}", error);
      return null;
   }

   private static double d(JsonObject o, String k) {
      JsonElement e = o.get(k);
      return e != null && !e.isJsonNull() ? e.getAsDouble() : Double.NaN;
   }

   private static String s(JsonObject o, String k) {
      JsonElement e = o.get(k);
      return e != null && !e.isJsonNull() ? e.getAsString() : null;
   }

   private static Map<String, Data.Bz> readBazaar(JsonReader r) throws IOException {
      Map<String, Data.Bz> m = new HashMap<>(2048);
      r.beginObject();

      while (r.hasNext()) {
         if (!r.nextName().equals("products")) {
            r.skipValue();
         } else {
            r.beginObject();

            while (r.hasNext()) {
               String id = r.nextName();
               double buy = Double.NaN;
               double sell = Double.NaN;
               double bw = Double.NaN;
               double sw = Double.NaN;
               boolean has = false;
               r.beginObject();

               while (r.hasNext()) {
                  if (r.nextName().equals("quick_status") && r.peek() == JsonToken.BEGIN_OBJECT) {
                     has = true;
                     r.beginObject();

                     while (r.hasNext()) {
                        String k = r.nextName();
                        if (r.peek() != JsonToken.NUMBER) {
                           r.skipValue();
                        } else {
                           switch (k) {
                              case "buyPrice":
                                 buy = r.nextDouble();
                                 break;
                              case "sellPrice":
                                 sell = r.nextDouble();
                                 break;
                              case "buyMovingWeek":
                                 bw = r.nextDouble();
                                 break;
                              case "sellMovingWeek":
                                 sw = r.nextDouble();
                                 break;
                              default:
                                 r.skipValue();
                           }
                        }
                     }

                     r.endObject();
                  } else {
                     r.skipValue();
                  }
               }

               r.endObject();
               if (has) {
                  m.put(id, new Data.Bz(id, buy, sell, bw, sw));
               }
            }

            r.endObject();
         }
      }

      r.endObject();
      if (m.isEmpty()) {
         throw new IllegalStateException("bazaar: no products");
      } else {
         return m;
      }
   }

   private static void parseLbin(JsonElement root) {
      Map<String, Double> m = new HashMap<>();

      for (Entry<String, JsonElement> en : root.getAsJsonObject().entrySet()) {
         m.put(en.getKey(), en.getValue().getAsDouble());
      }

      lbin = m;
   }

   private static void parseItems(JsonElement root) {
      Map<String, Data.Item> m = new HashMap<>();

      for (JsonElement e : root.getAsJsonObject().getAsJsonArray("items")) {
         JsonObject o = e.getAsJsonObject();
         String id = s(o, "id");
         if (id != null) {
            String name = Fmt.stripColor(s(o, "name"));
            String skin = null;
            if (o.has("skin") && o.get("skin").isJsonObject()) {
               skin = s(o.getAsJsonObject("skin"), "value");
            }

            int color = -1;
            String c = s(o, "color");
            if (c != null) {
               try {
                  String[] p = c.split(",");
                  color = Integer.parseInt(p[0].trim()) << 16 | Integer.parseInt(p[1].trim()) << 8 | Integer.parseInt(p[2].trim());
               } catch (Exception var11) {
               }
            }

            int dur = o.has("durability") ? o.get("durability").getAsInt() : -1;
            m.put(
               id,
               new Data.Item(
                  id,
                  name != null && !name.isBlank() ? name : pretty(id),
                  s(o, "tier"),
                  d(o, "npc_sell_price"),
                  s(o, "material"),
                  dur,
                  skin,
                  color,
                  s(o, "category")
               )
            );
         }
      }

      items = m;
   }

   private static void parseCraft(JsonElement root) {
      List<Data.Craft> list = new ArrayList<>();

      for (JsonElement e : root.getAsJsonArray()) {
         JsonObject o = e.getAsJsonObject();
         String raw = s(o, "itemName");
         String id = s(o, "itemId");
         if (id != null) {
            String tier = raw != null && raw.length() > 1 && raw.charAt(0) == 167 ? MC_TIER.get(raw.charAt(1)) : null;
            List<String> req = new ArrayList<>();

            for (String k : new String[]{"reqCollection", "reqSkill", "reqSlayer"}) {
               JsonElement r = o.get(k);
               if (r != null && r.isJsonObject()) {
                  req.add(s(r.getAsJsonObject(), "name") + " " + s(r.getAsJsonObject(), "level"));
               }
            }

            List<Data.Ing> ings = new ArrayList<>();

            for (JsonElement ie : o.has("ingredients") && o.get("ingredients").isJsonArray() ? o.getAsJsonArray("ingredients") : new JsonArray()) {
               JsonObject io = ie.getAsJsonObject();
               double oc = d(io, "buyOrderCost");
               ings.add(
                  new Data.Ing(
                     s(io, "itemId"),
                     io.has("count") ? io.get("count").getAsInt() : 1,
                     d(io, "cost"),
                     Double.isNaN(oc) ? d(io, "cost") : oc,
                     s(io, "type"),
                     io.has("forgeDuration") ? io.get("forgeDuration").getAsInt() : 0
                  )
               );
            }

            double oc = d(o, "buyOrderCraftCost");
            list.add(
               new Data.Craft(
                  id,
                  Fmt.stripColor(raw == null ? pretty(id) : raw).trim(),
                  tier,
                  d(o, "sellPrice"),
                  d(o, "median"),
                  d(o, "craftCost"),
                  Double.isNaN(oc) ? d(o, "craftCost") : oc,
                  d(o, "volume"),
                  String.join(" · ", req),
                  ings
               )
            );
         }
      }

      crafts = list;
   }

   private static void parseFireSales(JsonElement root) {
      List<Data.FireSale> l = new ArrayList<>();
      JsonElement s = root.getAsJsonObject().get("sales");
      if (s != null && s.isJsonArray()) {
         for (JsonElement e : s.getAsJsonArray()) {
            JsonObject o = e.getAsJsonObject();
            l.add(new Data.FireSale(s(o, "item_id"), (long)d(o, "start"), (long)d(o, "end"), (int)d(o, "amount"), (int)d(o, "price")));
         }
      }

      firesales = l;
   }

   private static void parseSkills(JsonElement root) {
      Map<String, Data.Skill> m = new HashMap<>();
      JsonObject sk = root.getAsJsonObject().getAsJsonObject("skills");
      if (sk != null) {
         for (Entry<String, JsonElement> en : sk.entrySet()) {
            JsonObject o = en.getValue().getAsJsonObject();
            JsonArray lv = o.getAsJsonArray("levels");
            long[] cum = new long[lv == null ? 0 : lv.size()];

            for (int i = 0; i < cum.length; i++) {
               cum[i] = (long)lv.get(i).getAsJsonObject().get("totalExpRequired").getAsDouble();
            }

            m.put(en.getKey(), new Data.Skill(s(o, "name"), o.has("maxLevel") ? o.get("maxLevel").getAsInt() : cum.length, cum));
         }

         skills = m;
      }
   }

   private static void parseElection(JsonElement root) {
      JsonObject m = root.getAsJsonObject().getAsJsonObject("mayor");
      if (m != null) {
         List<Data.Perk> p = new ArrayList<>();
         Set<String> names = new HashSet<>();
         if (m.has("perks")) {
            for (JsonElement e : m.getAsJsonArray("perks")) {
               JsonObject po = e.getAsJsonObject();
               p.add(new Data.Perk(s(po, "name"), s(po, "description")));
               names.add(s(po, "name"));
            }
         }

         String min = null;
         if (m.has("minister") && m.get("minister").isJsonObject()) {
            JsonObject mi = m.getAsJsonObject("minister");
            min = s(mi, "name");
            if (mi.has("perk") && mi.get("perk").isJsonObject()) {
               JsonObject po = mi.getAsJsonObject("perk");
               p.add(new Data.Perk(s(po, "name") + " (Minister)", s(po, "description")));
               names.add(s(po, "name"));
            }
         }

         mayor = s(m, "name");
         minister = min;
         perks = p;
         perkNames = names;
         List<Data.Candidate> cands = new ArrayList<>();
         int year = 0;
         JsonObject cur = root.getAsJsonObject().has("current") && root.getAsJsonObject().get("current").isJsonObject()
            ? root.getAsJsonObject().getAsJsonObject("current")
            : null;
         if (cur != null && cur.has("candidates")) {
            year = cur.has("year") ? cur.get("year").getAsInt() : 0;

            for (JsonElement e : cur.getAsJsonArray("candidates")) {
               JsonObject c = e.getAsJsonObject();
               long votes = c.has("votes") ? c.get("votes").getAsLong() : 0L;
               List<String> cp = new ArrayList<>();
               if (c.has("perks")) {
                  for (JsonElement pe : c.getAsJsonArray("perks")) {
                     cp.add(s(pe.getAsJsonObject(), "name"));
                  }
               }

               cands.add(new Data.Candidate(s(c, "name"), votes, cp));
            }

            cands.sort((a, b) -> Long.compare(b.votes(), a.votes()));
         }

         candidates = cands;
         electionYear = year;
      }
   }

   public static String pretty(String id) {
      if (id == null) {
         return "?";
      }

      StringBuilder b = new StringBuilder();

      for (String w : id.split("_")) {
         if (!w.isEmpty()) {
            if (!b.isEmpty()) {
               b.append(' ');
            }

            b.append(w.charAt(0)).append(w.substring(1).toLowerCase(Locale.ROOT));
         }
      }

      return b.toString();
   }

   public static String name(String id) {
      if (id != null && !id.isEmpty()) {
         Data.Item i = items.get(id);
         if (i != null) {
            return i.name();
         }

         int semi = id.indexOf(59);
         if (semi > 0) {
            String base = id.substring(0, semi);
            String rest = id.substring(semi + 1);
            int n = -1;

            try {
               n = Integer.parseInt(rest);
            } catch (NumberFormatException var7) {
            }

            if (n < 0) {
               return pretty(base);
            } else {
               return n < PET_TIERS.length ? pretty(base) + " (" + PET_TIERS[n] + ")" : pretty(base) + " " + roman(n);
            }
         } else {
            return id.startsWith("ENCHANTMENT_") ? pretty(id.substring(12)) : pretty(id);
         }
      } else {
         return "?";
      }
   }

   private static String roman(int n) {
      String[] r = new String[]{"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
      return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
   }

   public static String tier(String id) {
      Data.Item i = items.get(id);
      return i == null ? null : i.tier();
   }

   public static double npc(String id) {
      Data.Item i = items.get(id);
      return i == null ? Double.NaN : i.npc();
   }

   public static double value(String id) {
      Data.Bz b = bazaar.get(id);
      if (b != null && b.sell() > 0.0) {
         return b.sell();
      }

      Double l = lbin.get(id);
      if (l != null && l > 0.0) {
         return l;
      }

      double n = npc(id);
      return n > 0.0 ? n : Double.NaN;
   }

   public static double ahFee(double p) {
      return p * (p < 1.0E7 ? 0.01 : (p < 1.0E8 ? 0.02 : 0.025)) + (p >= 1000000.0 ? p * 0.01 : 0.0);
   }

   public static String findId(String query) {
      if (query != null && !query.isBlank()) {
         String q = query.trim().toLowerCase(Locale.ROOT);
         String qid = q.toUpperCase(Locale.ROOT).replace(' ', '_');
         if (!items.containsKey(qid) && !bazaar.containsKey(qid) && !lbin.containsKey(qid)) {
            String best = null;

            for (Data.Item i : items.values()) {
               String n = i.name().toLowerCase(Locale.ROOT);
               if (n.equals(q)) {
                  return i.id();
               }

               if (best == null && n.contains(q)) {
                  best = i.id();
               }
            }

            return best;
         } else {
            return qid;
         }
      } else {
         return null;
      }
   }

   public record Bz(String id, double buy, double sell, double buyWeek, double sellWeek) {
      public double daily() {
         return Math.min(this.buyWeek, this.sellWeek) / 7.0;
      }
   }

   public record Candidate(String name, long votes, List<String> perks) {
   }

   public record Craft(
      String id, String name, String tier, double sell, double median, double cost, double orderCost, double volume, String req, List<Data.Ing> ingredients
   ) {
   }

   public record FireSale(String id, long start, long end, int amount, int price) {
   }

   public record Ing(String id, int count, double cost, double orderCost, String type, int forgeSec) {
   }

   public record Item(String id, String name, String tier, double npc, String material, int durability, String skin, int color, String category) {
   }

   public record Perk(String name, String desc) {
   }

   public record Skill(String name, int max, long[] cum) {
   }
}
