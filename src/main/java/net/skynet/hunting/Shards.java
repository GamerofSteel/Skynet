package net.skynet.hunting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.skynet.Http;
import org.slf4j.LoggerFactory;

/**
 * Liste aller Attribute: welcher Shard zu welcher Fähigkeit gehört, unter welchem Namen er gehandelt wird und wie viele Shards jede
 * Stufe kostet. Quelle ist NotEnoughUpdates-REPO. Die Liste liegt im Jar und wird alle paar Tage aufgefrischt, damit neue Shards
 * auch ohne SkyNet-Update auftauchen.
 */
public final class Shards {
   public static final int MAX = 10;
   private static final String URL = "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/constants/attribute_shards.json";
   private static final Path CACHE = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("attributes.json");
   private static final long REFRESH = 3L * 86400000L;

   /** side = Forest, Water oder Combat; steps = Shards für jede Stufe. */
   public record Shard(String id, String name, String ability, String rarity, String side, String family, int[] steps) {
      /** Shards von dieser Stufe bis zur nächsten, 0 = schon ganz oben. */
      public int step(int level) {
         return level < 0 || level >= this.steps.length ? 0 : this.steps[level];
      }

      /** Shards von dieser Stufe bis ganz nach oben. */
      public int rest(int level) {
         int n = 0;
         for (int i = Math.max(0, level); i < this.steps.length; i++) {
            n += this.steps[i];
         }
         return n;
      }
   }

   private record Book(List<Shard> all, Map<String, Shard> byAbility, Map<String, Shard> byName) {
   }

   private static volatile Book book;
   private static boolean asked;

   private Shards() {
   }

   public static List<Shard> all() {
      return book().all;
   }

   /** Nach der Fähigkeit („Nature Elemental“), null = unbekannt. */
   public static Shard ability(String ability) {
      return book().byAbility.get(ability);
   }

   /** Nach dem Shard ohne das Wort „Shard“ („Grove“), null = unbekannt. */
   public static Shard name(String name) {
      return book().byName.get(name);
   }

   private static Book book() {
      Book b = book;
      if (b == null) {
         b = new Book(List.of(), Map.of(), Map.of());
         try (InputStream in = Shards.class.getResourceAsStream("/assets/skynet/attributes.json")) {
            b = parse(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)));
         } catch (Exception e) {
            LoggerFactory.getLogger("SkyNet").warn("Could not read the attribute list", e);
         }
         try {
            if (Files.exists(CACHE)) {
               Book c = parse(JsonParser.parseString(Files.readString(CACHE, StandardCharsets.UTF_8)));
               if (c.all.size() >= b.all.size()) {
                  b = c;
               }
            }
         } catch (Exception ignored) {
            // beschädigt: die Liste aus dem Jar reicht, die nächste Auffrischung schreibt sie neu
         }
         book = b;
      }
      if (!asked) {
         asked = true;
         refresh();
      }
      return b;
   }

   private static void refresh() {
      try {
         if (Files.exists(CACHE) && System.currentTimeMillis() - Files.getLastModifiedTime(CACHE).toMillis() < REFRESH) {
            return;
         }
      } catch (Exception ignored) {
      }
      Http.json(URL).thenAccept(e -> {
         Book b = parse(e);
         if (b.all.size() * 10 < book.all.size() * 9) {
            return; // unvollständig, lieber die alte Liste behalten
         }
         book = b;
         ShardBook.changed();
         try {
            Files.createDirectories(CACHE.getParent());
            Files.writeString(CACHE, e.toString(), StandardCharsets.UTF_8);
         } catch (Exception ex) {
            LoggerFactory.getLogger("SkyNet").warn("Could not save the attribute list", ex);
         }
      }).exceptionally(t -> null); // ohne Netz gilt die Liste aus dem Jar
   }

   static Book parse(JsonElement e) {
      JsonObject o = e.getAsJsonObject();
      Map<String, int[]> steps = new HashMap<>();
      for (Map.Entry<String, JsonElement> l : o.getAsJsonObject("attribute_levelling").entrySet()) {
         int[] n = new int[l.getValue().getAsJsonArray().size()];
         for (int i = 0; i < n.length; i++) {
            n[i] = l.getValue().getAsJsonArray().get(i).getAsInt();
         }
         steps.put(l.getKey(), n);
      }
      Set<String> skip = new HashSet<>();
      if (o.has("unconsumable_attributes")) {
         o.getAsJsonArray("unconsumable_attributes").forEach(x -> skip.add(x.getAsString()));
      }
      List<Shard> all = new ArrayList<>();
      Map<String, Shard> byAbility = new HashMap<>();
      Map<String, Shard> byName = new HashMap<>();
      for (JsonElement x : o.getAsJsonArray("attributes")) {
         JsonObject a = x.getAsJsonObject();
         String id = text(a, "bazaarName");
         String rarity = text(a, "rarity");
         String ability = text(a, "abilityName");
         String name = text(a, "displayName");
         if (ability.isEmpty() || name.isEmpty() || skip.contains(id) || !steps.containsKey(rarity)) {
            continue;
         }
         List<String> family = new ArrayList<>();
         if (a.has("family") && a.get("family").isJsonArray()) {
            a.getAsJsonArray("family").forEach(f -> family.add(f.getAsString()));
         }
         Shard s = new Shard(id, name, ability, rarity, text(a, "alignment"), String.join(", ", family), steps.get(rarity));
         if (byAbility.putIfAbsent(ability, s) == null) {
            all.add(s);
            byName.putIfAbsent(name, s);
         }
      }
      return new Book(List.copyOf(all), byAbility, byName);
   }

   private static String text(JsonObject o, String key) {
      return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : "";
   }
}