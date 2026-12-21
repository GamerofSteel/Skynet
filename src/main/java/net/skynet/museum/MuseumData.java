package net.skynet.museum;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

/**
 * Museum-Einträge aus Hypixels öffentlicher Item-Liste (/v2/resources/skyblock/items, Feld museum_data):
 * Einzel-Items (donation_xp) und Rüstungssets (armor_set_donation_xp, alle Teile zusammen). Ohne Minecraft-Abhängigkeit.
 */
final class MuseumData {
   /** key: Item-ID (Einzel-Item) oder "SET:" + Set-ID; ids: zu kaufende Items (Einzel-Item: 1, Set: alle Teile). */
   /**
    * set = true: alle ids zusammen kaufen (Rüstungsset). set = false: eine Stufe reicht (Upgrade-Kette wie Mk. I → II → III,
    * Hypixel zeigt dafür nur einen Slot).
    */
   record Entry(String key, String name, String category, int xp, List<String> ids, boolean set) {
   }

   final Map<String, Entry> entries = new LinkedHashMap<>();
   private final Map<String, Entry> byName = new HashMap<>();
   private final Map<String, Entry> byId = new HashMap<>();
   /** Name eines Set-Teils (klein) → Set, nur für Chat-Spenden. */
   private final Map<String, Entry> byPiece = new HashMap<>();
   /** Teil-ID → alle Sets, in denen es steckt (z. B. Monster Hunter und Monster Raider teilen Teile). */
   private final Map<String, List<Entry>> setsById = new HashMap<>();
   /** Set → Wörter der Set-ID (klein, Ziffern), für Namen wie „Armor of Divan“ oder „Perfect Armor - Tier XII“. */
   private final Map<Entry, Set<String>> setWords = new LinkedHashMap<>();
   /** Set-Name ohne „ Armor“ usw. (klein) → Set, längste zuerst geprüft. */
   private final List<Map.Entry<String, Entry>> setPrefixes = new ArrayList<>();
   private static final Set<String> FILLER = Set.of("armor", "set", "equipment", "suit", "of", "the");

   static MuseumData parse(JsonObject api) {
      MuseumData d = new MuseumData();
      Map<String, List<String[]>> setPieces = new LinkedHashMap<>();
      Map<String, Integer> setXp = new HashMap<>();
      Map<String, String> setCat = new HashMap<>();
      // Einzel-Items: id → {name, kategorie, xp}; parent: Stufe → nächsthöhere Stufe
      Map<String, String[]> singles = new LinkedHashMap<>();
      Map<String, String> parentOf = d.up;
      for (JsonElement el : api.getAsJsonArray("items")) {
         if (!el.isJsonObject()) {
            continue;
         }
         JsonObject it = el.getAsJsonObject();
         JsonObject md = it.has("museum_data") && it.get("museum_data").isJsonObject() ? it.getAsJsonObject("museum_data") : null;
         if (md == null || !it.has("id")) {
            continue;
         }
         String id = it.get("id").getAsString();
         String name = strip(it.has("name") ? it.get("name").getAsString() : id);
         String cat = md.has("category") ? md.get("category").getAsString() : "";
         if (md.has("donation_xp")) {
            singles.put(id, new String[]{name, cat, String.valueOf(md.get("donation_xp").getAsInt())});
         }
         if (md.has("parent") && md.get("parent").isJsonObject()) {
            for (Map.Entry<String, JsonElement> p : md.getAsJsonObject("parent").entrySet()) {
               if (p.getValue().isJsonPrimitive()) {
                  parentOf.put(p.getKey(), p.getValue().getAsString());
               }
            }
         }
         if (md.has("armor_set_donation_xp") && md.get("armor_set_donation_xp").isJsonObject()) {
            for (Map.Entry<String, JsonElement> s : md.getAsJsonObject("armor_set_donation_xp").entrySet()) {
               setPieces.computeIfAbsent(s.getKey(), k -> new ArrayList<>()).add(new String[]{id, name});
               setXp.merge(s.getKey(), s.getValue().getAsInt(), Math::max);
               setCat.putIfAbsent(s.getKey(), cat);
            }
         }
      }
      // Einzel-Items bleiben einzeln (Hypixel zeigt z. B. Hyperion, Valkyrie, Scylla getrennt)
      for (Map.Entry<String, String[]> sg : singles.entrySet()) {
         String[] v = sg.getValue();
         Entry e = new Entry(sg.getKey(), v[0], v[1], Integer.parseInt(v[2]), List.of(sg.getKey()), false);
         d.put(e);
         d.byId.put(sg.getKey(), e);
      }
      for (Map.Entry<String, List<String[]>> s : setPieces.entrySet()) {
         List<String> ids = new ArrayList<>();
         List<String> names = new ArrayList<>();
         for (String[] p : s.getValue()) {
            ids.add(p[0]);
            names.add(p[1]);
         }
         String prefix = commonPrefix(names);
         String shown = prefix.isEmpty() ? pretty(s.getKey()) : prefix;
         Entry e = new Entry("SET:" + s.getKey(), shown + " Set", setCat.getOrDefault(s.getKey(), ""), setXp.getOrDefault(s.getKey(), 0),
            List.copyOf(ids), true);
         d.put(e);
         for (String id : ids) {
            d.setsById.computeIfAbsent(id, k -> new ArrayList<>()).add(e);
         }
         for (String pn : names) {
            d.byPiece.putIfAbsent(norm(pn), e);
         }
         d.setWords.put(e, new LinkedHashSet<>(words(s.getKey().replace('_', ' '))));
         if (!prefix.isEmpty()) {
            d.setPrefixes.add(Map.entry(norm(prefix), e));
         }
         d.byName.putIfAbsent(norm(pretty(s.getKey())), e);
      }
      // mehrdeutige Anfänge (z. B. „Perfect“ für 12 Stufen) nicht für die Namenssuche nutzen
      Map<String, Integer> prefixCount = new HashMap<>();
      for (Map.Entry<String, Entry> p : d.setPrefixes) {
         prefixCount.merge(p.getKey(), 1, Integer::sum);
      }
      d.setPrefixes.removeIf(p -> prefixCount.get(p.getKey()) > 1);
      d.setPrefixes.sort((a, b) -> b.getKey().length() - a.getKey().length());
      return d;
   }

   /** Stufe → nächsthöhere Stufe (z. B. Wand of Healing → Mending → Restoration → Atonement). */
   final Map<String, String> up = new HashMap<>();

   /** true, wenn eine höhere Stufe der Kette gespendet ist: Hypixel schreibt die niedrigeren dann gut. */
   boolean credited(String key, Map<String, Integer> st) {
      String k = up.get(key);
      for (int i = 0; k != null && i < 20; i++) {
         Integer v = st.get(k);
         if (v != null && v == 1) {
            return true;
         }
         k = up.get(k);
      }
      return false;
   }

   private void put(Entry e) {
      entries.put(e.key(), e);
      byName.putIfAbsent(norm(e.name()), e);
   }

   /** Längster Eintrag, dessen Name (oder bei Sets ein Teil-Name) als ganze Wörter in einem Chat-Text steht, sonst null. */
   Entry find(String text) {
      String t = " " + String.join(" ", words(text)) + " ";
      Entry best = null;
      int bestLen = 0;
      List<Map.Entry<String, Entry>> all = new ArrayList<>(byName.entrySet());
      all.addAll(byPiece.entrySet());
      for (Map.Entry<String, Entry> n : all) {
         String k = String.join(" ", words(n.getKey()));
         if (k.length() > bestLen && k.length() >= 4 && t.contains(" " + k + " ")) {
            best = n.getValue();
            bestLen = k.length();
         }
      }
      return best;
   }

   /** Eintrag zu einer Item-ID (auch einzelne Stufe einer Kette), sonst null. */
   Entry forItem(String id) {
      return byId.get(id);
   }

   /** Museum-Eintrag zu einem Slot (Name ohne Farbcodes, SkyBlock-ID falls vorhanden), sonst null. */
   Entry match(String name, String sbId) {
      Entry e0 = match0(name, sbId);
      if (e0 != null || name == null) {
         return e0;
      }
      // gespendete Items zeigt Hypixel mit Reforge und Sternen („Heroic Aspect of the Void ✪✪✪“)
      String clean = name.replaceAll("[✪➊➋➌➍➎➏➐➑➒➓⚚]", " ").trim().replaceAll("\\s+", " ");
      if (!clean.equals(name.trim())) {
         e0 = match0(clean, null);
         if (e0 != null) {
            return e0;
         }
      }
      String[] w = clean.split(" ");
      for (int drop = 1; drop <= 2 && drop < w.length; drop++) {
         Entry e = byName.get(norm(String.join(" ", Arrays.copyOfRange(w, drop, w.length))));
         if (e != null) {
            return e;
         }
      }
      return null;
   }

   private Entry match0(String name, String sbId) {
      String n = norm(name);
      Entry bySet = n.isEmpty() ? null : setByWords(n);
      if (sbId != null && !sbId.isEmpty()) {
         Entry e = byId.get(sbId);
         if (e != null) {
            return e;
         }
         List<Entry> sets = setsById.get(sbId);
         if (sets != null && !sets.isEmpty()) {
            // Teil steckt in mehreren Sets: das nehmen, dessen Name zum Slot passt
            return bySet != null && sets.contains(bySet) ? bySet : sets.get(0);
         }
      }
      if (n.isEmpty()) {
         return null;
      }
      Entry e = byName.get(n);
      if (e != null) {
         return e;
      }
      if (bySet != null) {
         return bySet;
      }
      // Rüstungssets zeigt Hypixel unter dem Set-Namen (z. B. „Superior Dragon Armor“)
      for (Map.Entry<String, Entry> p : setPrefixes) {
         if (n.equals(p.getKey()) || n.startsWith(p.getKey() + " ")) {
            return p.getValue();
         }
      }
      return null;
   }

   /** Set, dessen ID-Wörter alle im Slot-Namen stehen und sonst nur Füllwörter (Armor, of …); das mit den meisten Wörtern. */
   private Entry setByWords(String n) {
      List<String> w = stem(words(n));
      Entry best = null;
      int bestSize = 0;
      for (Map.Entry<Entry, Set<String>> s : setWords.entrySet()) {
         Set<String> need = new LinkedHashSet<>(stem(new ArrayList<>(s.getValue())));
         if (need.size() <= bestSize || !w.containsAll(need)) {
            continue;
         }
         boolean onlyFiller = true;
         for (String x : w) {
            if (!need.contains(x) && !FILLER.contains(x)) {
               onlyFiller = false;
               break;
            }
         }
         if (onlyFiller) {
            best = s.getKey();
            bestSize = need.size();
         }
      }
      return best;
   }

   /** Wörter klein, ohne „'s“ und Satzzeichen, römische Zahlen als Ziffern (XII → 12). */
   static List<String> words(String s) {
      List<String> out = new ArrayList<>();
      for (String w : norm(s).replace("'s ", " ").replaceAll("'s$", "").split("[^a-z0-9]+")) {
         if (!w.isEmpty()) {
            out.add(roman(w));
         }
      }
      return out;
   }

   /** Grobe Wortstämme, damit „Vanquisher Set“ zu VANQUISHED passt. */
   private static List<String> stem(List<String> in) {
      List<String> out = new ArrayList<>();
      for (String w : in) {
         if (w.length() > 5 && (w.endsWith("er") || w.endsWith("ed"))) {
            w = w.substring(0, w.length() - 2);
         }
         out.add(w);
      }
      return out;
   }

   private static String roman(String w) {
      if (!w.matches("[ivxl]+")) {
         return w;
      }
      int total = 0;
      int prev = 0;
      for (int i = w.length() - 1; i >= 0; i--) {
         int v = switch (w.charAt(i)) {
            case 'i' -> 1;
            case 'v' -> 5;
            case 'x' -> 10;
            default -> 50;
         };
         total += v < prev ? -v : v;
         prev = Math.max(prev, v);
      }
      return String.valueOf(total);
   }

   /** Kaufpreis: Set = Summe aller Teile (-1, wenn ein Teil keinen Preis hat); Kette = billigste Stufe mit Preis. */
   static double price(Entry e, ToDoubleFunction<String> unit) {
      if (!e.set()) {
         double best = -1.0;
         for (String id : e.ids()) {
            double p = unit.applyAsDouble(id);
            if (p > 0.0 && (best < 0.0 || p < best)) {
               best = p;
            }
         }
         return best;
      }
      double sum = 0.0;
      for (String id : e.ids()) {
         double p = unit.applyAsDouble(id);
         if (!(p > 0.0)) {
            return -1.0;
         }
         sum += p;
      }
      return sum;
   }

   static String strip(String s) {
      return s == null ? "" : s.replaceAll("§.", "").trim();
   }

   static String norm(String s) {
      return strip(s).toLowerCase(Locale.ROOT).replace("’", "'").replaceAll("\\s+", " ").trim();
   }

   /** Gemeinsamer Wortanfang („Arachne's Boots“, „Arachne's Belt“ → „Arachne's“). */
   static String commonPrefix(List<String> names) {
      if (names.isEmpty()) {
         return "";
      }
      String[] first = names.get(0).split(" ");
      int n = first.length;
      for (String s : names) {
         String[] w = s.split(" ");
         int i = 0;
         while (i < Math.min(n, w.length) && w[i].equals(first[i])) {
            i++;
         }
         n = i;
      }
      // ein Set aus nur einem Teil: Name ohne letztes Wort (Helmet usw.)
      if (names.size() == 1 && n == first.length && n > 1) {
         n--;
      }
      return String.join(" ", Arrays.copyOf(first, n));
   }

   static String pretty(String id) {
      StringBuilder b = new StringBuilder();
      for (String w : id.toLowerCase(Locale.ROOT).split("_")) {
         if (!w.isEmpty()) {
            if (b.length() > 0) {
               b.append(' ');
            }
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
         }
      }
      return b.toString();
   }
}
