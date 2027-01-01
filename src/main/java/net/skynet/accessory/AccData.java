package net.skynet.accessory;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Feste Accessoire-Daten: Reihen (accessories.txt) sowie Rezepte, Händler und Anforderungen (accessory-data.txt). */
public final class AccData {
   /** Ein Weg, das Teil zu bekommen. kind: c Werkbank, f Forge, a Amboss, n Händler (who). */
   public record Way(char kind, String who, Map<String, Double> needs) {
   }

   public record Info(String tier, boolean soulbound, boolean noRecomb, boolean quest, String req, List<Way> ways, String from) {
   }

   /** Reihe und Stufe; gleiche Stufe = gleichwertig, nur eins davon zählt. */
   public record Spot(String family, int rank) {
   }

   private static final Info NONE = new Info(null, false, false, false, "", List.of(), "");
   private static final String[] SUFFIX = {" Talisman", " Ring", " Artifact", " Relic", " Heirloom"};
   private static final Map<String, String> LETTER = Map.of("C", "COMMON", "U", "UNCOMMON", "R", "RARE", "E", "EPIC", "L", "LEGENDARY", "M", "MYTHIC",
      "D", "DIVINE", "S", "SPECIAL", "V", "VERY_SPECIAL");

   private static Map<String, Spot> chains;
   private static Map<String, Info> infos;
   private static final Set<String> GONE = new HashSet<>();
   /** Reihe → IDs, niedrigste Stufe zuerst. */
   private static final Map<String, List<String>> LADDER = new HashMap<>();

   private AccData() {
   }

   private static synchronized void load() {
      if (chains != null) {
         return;
      }
      Map<String, Spot> m = new HashMap<>();
      for (String l : lines("/assets/skynet/accessories.txt")) {
         if (l.startsWith("-")) {
            GONE.add(l.substring(1));
            continue;
         }
         String[] steps = l.split(",");
         String family = "#" + steps[0].split("=")[0];
         List<String> ids = new ArrayList<>();
         for (int i = 0; i < steps.length; i++) {
            for (String id : steps[i].split("=")) {
               m.put(id, new Spot(family, i));
               ids.add(id);
            }
         }
         LADDER.put(family, ids);
      }
      Map<String, Info> n = new HashMap<>();
      for (String l : lines("/assets/skynet/accessory-data.txt")) {
         String[] p = l.split("\\|", -1);
         if (p.length < 5) {
            continue;
         }
         List<Way> ways = new ArrayList<>();
         for (String w : p[4].split(";")) {
            int c = w.indexOf(':');
            if (c < 1) {
               continue;
            }
            Map<String, Double> needs = new LinkedHashMap<>();
            for (String q : w.substring(c + 1).split(",")) {
               int k = q.lastIndexOf('*');
               needs.put(q.substring(0, k), Double.parseDouble(q.substring(k + 1)));
            }
            ways.add(new Way(w.charAt(0), w.substring(1, c), needs));
         }
         n.put(p[0], new Info(LETTER.get(p[1]), p[2].contains("s"), p[2].contains("n"), p[2].contains("q"), p[3], List.copyOf(ways), p.length > 5 ? p[5] : ""));
      }
      infos = n;
      chains = m;
   }

   private static List<String> lines(String res) {
      List<String> out = new ArrayList<>();
      try (InputStream in = AccData.class.getResourceAsStream(res); BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
         for (String l; (l = r.readLine()) != null; ) {
            l = l.trim();
            if (!l.isEmpty() && !l.startsWith("#")) {
               out.add(l);
            }
         }
      } catch (Exception e) {
         org.slf4j.LoggerFactory.getLogger("SkyNet").warn("Could not read " + res, e);
      }
      return out;
   }

   public static Info info(String id) {
      load();
      return infos.getOrDefault(id, NONE);
   }

   /** Alle bekannten Teile, falls die Item-Liste noch nicht geladen ist. */
   static java.util.Collection<String> all() {
      load();
      return infos.keySet();
   }

   public static boolean known(String id) {
      load();
      return infos.containsKey(id) || chains.containsKey(id);
   }

   /** Nicht mehr zu bekommen, nur in der Rift oder ohne Accessory Power. Hüte sind seit 2026 normale Helme. */
   public static boolean gone(String id) {
      load();
      return GONE.contains(id) || id.startsWith("PARTY_HAT") || id.startsWith("BALLOON_HAT") || id.startsWith("CAKE_HAT");
   }

   /** Unbekannte (neue) Accessories: Reihe aus dem Namen. */
   public static Spot spot(String id, String name) {
      load();
      Spot s = chains.get(id);
      if (s != null) {
         return s;
      }
      if (id.startsWith("ABICASE")) {
         for (Map.Entry<String, Spot> e : chains.entrySet()) {
            if (e.getKey().startsWith("ABICASE")) {
               return e.getValue();
            }
         }
      }
      for (int i = 0; i < SUFFIX.length; i++) {
         if (name != null && name.endsWith(SUFFIX[i])) {
            String stem = name.substring(0, name.length() - SUFFIX[i].length());
            // gehört der Name zu einer bekannten Reihe (neue höchste Stufe), dort oben anhängen
            for (String suffix : new String[]{"_TALISMAN", "_RING", "_ARTIFACT", "_RELIC"}) {
               Spot k = chains.get(stem.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_") + suffix);
               if (k != null) {
                  return new Spot(k.family(), 50 + i);
               }
            }
            return new Spot(stem.toLowerCase(Locale.ROOT), i);
         }
      }
      return new Spot(id, 0);
   }

   /** Alle Stufen einer Reihe aus der festen Liste, niedrigste zuerst; leer bei Einzelstücken. */
   public static List<String> ladder(String family) {
      load();
      return LADDER.getOrDefault(family, List.of());
   }
}