package net.skynet.bazaar;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.skynet.Data;
import net.skynet.common.Theme;

/** Bazaar-ID für Items, deren eigene ID nicht reicht: Shards (alle ATTRIBUTE_SHARD) und Enchanted Books in Menüs. */
public final class ItemId {
   /** Bazaar-Menüs stellen dem Namen die Art der Order voran. */
   private static final Pattern ORDER = Pattern.compile("^(?:SELL|BUY):? ");
   private static Map<String, Data.Bz> from;
   private static int named = -1;
   private static Ids ids;

   private ItemId() {
   }

   /** texts: Name und erste Lore-Zeilen. null, wenn nichts eindeutig passt. */
   public static String resolve(String id, boolean book, List<String> texts) {
      Map<String, Data.Bz> bz = Data.bazaar;
      if (bz.isEmpty() || id != null && bz.containsKey(id) || texts.isEmpty()) {
         return id;
      }
      String name = ORDER.matcher(Theme.clean(texts.get(0)).trim()).replaceFirst("").trim();
      boolean shard = "ATTRIBUTE_SHARD".equals(id) || (id == null || id.isEmpty()) && name.endsWith(" Shard");
      if (!shard && !book) {
         return id;
      }
      Ids names = ids(bz);
      if (shard) {
         String s = names.id(name.endsWith(" Shard") ? name : name + " Shard");
         return s != null && s.startsWith("SHARD_") ? s : id;
      }
      // Buch: Name ist die Verzauberung (Bazaar) oder „Enchanted Book“ mit der Verzauberung als erster Lore-Zeile
      String e = names.id(name);
      if (e == null && name.equals("Enchanted Book") && id != null && texts.size() > 1) {
         e = names.id(Theme.clean(texts.get(1)).trim());
      }
      return e != null && e.startsWith("ENCHANTMENT_") ? e : id;
   }

   /** Buch mit mehreren Verzauberungen: Summe der Einzelbücher; {Kauf, Verkauf, bepreiste Verzauberungen}. */
   public static double[] books(Map<String, Integer> enchants) {
      double[] r = new double[3];
      enchants.forEach((k, lvl) -> {
         Data.Bz b = Data.bazaar.get("ENCHANTMENT_" + k.toUpperCase(java.util.Locale.ROOT) + "_" + lvl);
         if (b != null && b.buy() > 0.0) {
            r[0] += b.buy();
            r[1] += b.sell();
            r[2]++;
         }
      });
      return r;
   }

   /** Bazaar-ID zum Anzeigenamen, sonst Hypixels Item-Liste; null = unbekannt */
   public static String byName(String name) {
      String s = ids(Data.bazaar).id(name);
      if (s != null) {
         return s;
      }
      for (Data.Item i : Data.items.values()) {
         if (Theme.clean(i.name()).equalsIgnoreCase(name)) {
            return i.id();
         }
      }
      return null;
   }

   private static synchronized Ids ids(Map<String, Data.Bz> bz) {
      if (ids == null || from != bz || named != Data.items.size()) {
         Map<String, String> items = new HashMap<>();
         for (Data.Item i : Data.items.values()) {
            items.put(i.id(), i.name());
         }
         ids = new Ids(bz.keySet(), items);
         from = bz;
         named = Data.items.size();
      }
      return ids;
   }
}
