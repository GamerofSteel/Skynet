package net.skynet.bazaar;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.skynet.common.Theme;

/** Anzeigename ↔ Bazaar-Produkt. Unbekanntes bleibt null, es wird nie geraten. */
public final class Ids {
   private static final Pattern ROMAN = Pattern.compile("^(.+) ([IVX]+)$");
   private static final String[] R = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
   /** Shards, deren Bazaar-ID nicht zum Namen passt */
   private static final String[][] SHARDS = {
      {"Bogged", "SEA_ARCHER"}, {"Lotusfish", "LOTUS_FISH"}, {"Inkling", "NIGHT_SQUID"}, {"Loch Emperor", "SEA_EMPEROR"},
      {"Inferno Demonlord", "BURNINGSOUL"}, {"End Stone Protector", "ENDSTONE_PROTECTOR"}, {"Cinderbat", "CINDER_BAT"},
      {"Beetle", "CROPEETLE"}, {"Abyssal Lanternfish", "ABYSSAL_LANTERN"}, {"Seashine", "SEA_SHINE"}, {"Wither Spectre", "WITHER_SPECTER"},
      {"Field Mouse", "PEST"}, {"Zealot Bruiser", "BRUISER"}, {"Stridersurfer", "STRIDER_SURFER"}, {"Earthworm", "TERMITE"},
      {"Flipflopper", "FLIP_FLOPPER"}, {"Packrat", "PACKRAT_SKULL"}};
   private static final String[][] ENCHANTS = {
      {"Duplex", "ULTIMATE_REITERATE"}, {"Prismatic", "PRISTINE"}, {"Dragon Tracer", "AIMING"}, {"Turbo-Cacti", "TURBO_CACTUS"}, {"Turbo-Cocoa", "TURBO_COCO"}, {"Looting", "LOOTING_NEW"}};

   private final Map<String, String> toId = new HashMap<>();
   private final Map<String, String> toName = new HashMap<>();

   /** items: ID → Anzeigename (Hypixel-Item-Liste) */
   Ids(Set<String> products, Map<String, String> items) {
      for (String id : products) {
         String n = items.get(id);
         n = n == null || n.isEmpty() ? null : Theme.clean(n);
         if (id.startsWith("SHARD_")) {
            n = pretty(special(SHARDS, id.substring(6))) + " Shard";
         } else if (id.startsWith("ENCHANTMENT_")) {
            n = enchant(id.substring(12));
         } else if (id.startsWith("ESSENCE_")) {
            n = pretty(id.substring(8)) + " Essence";
         } else if (n == null) {
            n = pretty(id);
         }
         if (n != null) {
            this.toName.put(id, n);
            this.toId.merge(key(n), id, (a, b) -> a.contains("_NEW_") || !b.contains("_NEW_") && a.length() <= b.length() ? a : b);
         }
      }
   }

   private static String special(String[][] m, String raw) {
      for (String[] s : m) {
         if (s[1].equals(raw)) {
            return s[0];
         }
      }
      return raw;
   }

   private static String enchant(String s) {
      int i = s.lastIndexOf('_');
      int lvl;
      try {
         lvl = Integer.parseInt(s.substring(i + 1));
      } catch (RuntimeException e) {
         return null;
      }
      String b = s.substring(0, i);
      String n = special(ENCHANTS, b);
      if (n.equals(b)) {
         if (b.startsWith("ULTIMATE_") && !b.equals("ULTIMATE_WISE") && !b.equals("ULTIMATE_JERRY")) {
            b = b.substring(9);
         }
         n = pretty(b);
      }
      return n + " " + (lvl >= 1 && lvl < R.length ? R[lvl] : String.valueOf(lvl));
   }

   static String pretty(String id) {
      if (!id.equals(id.toUpperCase(Locale.ROOT))) {
         return id;
      }
      StringBuilder b = new StringBuilder();
      for (String w : id.split("_")) {
         if (!w.isEmpty()) {
            b.append(b.isEmpty() ? "" : " ").append(w.charAt(0)).append(w.substring(1).toLowerCase(Locale.ROOT));
         }
      }
      return b.toString();
   }

   static String key(String n) {
      return Theme.clean(n).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
   }

   public String id(String name) {
      String k = key(name);
      String id = this.toId.get(k);
      if (id == null) {
         Matcher m = ROMAN.matcher(Theme.clean(name));
         if (m.matches() && m.group(1).startsWith("Ultimate ")) {
            id = this.toId.get(key(name.trim().substring(9)));
         }
      }
      return id;
   }

   public String name(String id) {
      return this.toName.getOrDefault(id, pretty(id));
   }
}
