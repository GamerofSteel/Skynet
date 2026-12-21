package net.skynet.museum;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Museum-Einträge aus Hypixels öffentlicher Item-Liste (/v2/resources/skyblock/items, Feld museum_data):
 * Einzel-Items (donation_xp) und Rüstungssets (armor_set_donation_xp, alle Teile zusammen). Ohne Minecraft-Abhängigkeit.
 */
final class MuseumData {
   /** key: Item-ID (Einzel-Item) oder "SET:" + Set-ID; ids: zu kaufende Items (Einzel-Item: 1, Set: alle Teile). */
   record Entry(String key, String name, String category, int xp, List<String> ids, boolean set) {
   }

   final Map<String, Entry> entries = new LinkedHashMap<>();
   private final Map<String, Entry> byName = new HashMap<>();
   private final Map<String, Entry> byId = new HashMap<>();
   /** Set-Name ohne „ Armor“ usw. (klein) → Set, längste zuerst geprüft. */
   private final List<Map.Entry<String, Entry>> setPrefixes = new ArrayList<>();

   static MuseumData parse(JsonObject api) {
      MuseumData d = new MuseumData();
      Map<String, List<String[]>> setPieces = new LinkedHashMap<>();
      Map<String, Integer> setXp = new HashMap<>();
      Map<String, String> setCat = new HashMap<>();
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
            Entry e = new Entry(id, name, cat, md.get("donation_xp").getAsInt(), List.of(id), false);
            d.put(e);
            d.byId.put(id, e);
         }
         if (md.has("armor_set_donation_xp") && md.get("armor_set_donation_xp").isJsonObject()) {
            for (Map.Entry<String, JsonElement> s : md.getAsJsonObject("armor_set_donation_xp").entrySet()) {
               setPieces.computeIfAbsent(s.getKey(), k -> new ArrayList<>()).add(new String[]{id, name});
               setXp.merge(s.getKey(), s.getValue().getAsInt(), Math::max);
               setCat.putIfAbsent(s.getKey(), cat);
            }
         }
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
            d.byId.putIfAbsent(id, e);
         }
         if (!prefix.isEmpty()) {
            d.setPrefixes.add(Map.entry(norm(prefix), e));
         }
         d.byName.putIfAbsent(norm(pretty(s.getKey())), e);
      }
      d.setPrefixes.sort((a, b) -> b.getKey().length() - a.getKey().length());
      return d;
   }

   private void put(Entry e) {
      entries.put(e.key(), e);
      byName.putIfAbsent(norm(e.name()), e);
   }

   /** Museum-Eintrag zu einem Slot (Name ohne Farbcodes, SkyBlock-ID falls vorhanden), sonst null. */
   Entry match(String name, String sbId) {
      if (sbId != null && !sbId.isEmpty()) {
         Entry e = byId.get(sbId);
         if (e != null) {
            return e;
         }
      }
      String n = norm(name);
      if (n.isEmpty()) {
         return null;
      }
      Entry e = byName.get(n);
      if (e != null) {
         return e;
      }
      // Rüstungssets zeigt Hypixel unter dem Set-Namen (z. B. „Superior Dragon Armor“)
      for (Map.Entry<String, Entry> p : setPrefixes) {
         if (n.equals(p.getKey()) || n.startsWith(p.getKey() + " ")) {
            return p.getValue();
         }
      }
      return null;
   }

   /** Kaufpreis (Set: Summe aller Teile); -1, wenn ein Teil keinen Preis hat. */
   static double price(Entry e, ToDoubleFunction<String> unit) {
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
