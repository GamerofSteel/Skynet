package net.skynet.qol;

import java.io.BufferedReader;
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
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Tooltip: welche Verzauberungen dem Item fehlen und welche noch eine Stufe höher gehen (Shift = ganze Liste). */
public final class Enchants {
   private record Max(int max, String name) {
   }

   static final Map<String, List<String>> TYPES = new HashMap<>();
   static final List<List<String>> POOLS = new ArrayList<>();
   private static final Map<String, Max> MAX = new HashMap<>();
   private static boolean loaded = false;

   private Enchants() {
   }

   static void load() {
      if (loaded) {
         return;
      }
      loaded = true;
      try (BufferedReader r = new BufferedReader(new InputStreamReader(Enchants.class.getResourceAsStream("/assets/skynet/enchants.txt"), StandardCharsets.UTF_8))) {
         for (String l; (l = r.readLine()) != null;) {
            String[] p = l.split(" ", 5);
            switch (p[0]) {
               case "T" -> TYPES.put(p[1].replace("_", ""), List.of(p[2].toLowerCase(Locale.ROOT).split(",")));
               case "P" -> POOLS.add(List.of(p[1].toLowerCase(Locale.ROOT).split(",")));
               case "L" -> MAX.put(p[1].toLowerCase(Locale.ROOT), new Max(Integer.parseInt(p[3]), p[4]));
               default -> {
               }
            }
         }
      } catch (Exception e) {
         org.slf4j.LoggerFactory.getLogger("SkyNet").warn("enchant list not loaded", e);
      }
   }

   /** Typ aus der Seltenheits-Zeile, z. B. „MYTHIC DUNGEON LONGSWORD“ → LONGSWORD, null = unbekannt. */
   static String type(List<String> lore) {
      for (int i = lore.size() - 1; i >= 0; i--) {
         String l = lore.get(i);
         if (l.contains("COMMON ") || l.contains("RARE ") || l.contains("EPIC ") || l.contains("LEGENDARY ") || l.contains("MYTHIC ") || l.contains("DIVINE ")
            || l.contains("SPECIAL ")) {
            String t = l.replaceAll("^.*?(?:VERY SPECIAL|SPECIAL|UNCOMMON|COMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE) ", "").replace("DUNGEON ", "").replaceAll("[^A-Z ]", "")
               .trim().replace(" ", "");
            t = switch (t) {
               case "HOE" -> "FARMINGTOOL";
               case "SHORTBOW" -> "BOW";
               default -> t;
            };
            return TYPES.containsKey(t) ? t : null;
         }
      }
      return null;
   }

   /** {fehlt, ausbaubar („Sharpness VI → VII“)} */
   static List<List<String>> diff(String type, Map<String, Integer> have) {
      load();
      List<String> miss = new ArrayList<>();
      List<String> up = new ArrayList<>();
      Set<String> closed = new HashSet<>();
      boolean ult = have.keySet().stream().anyMatch(k -> k.startsWith("ultimate_"));
      boolean ultOpen = false;
      for (List<String> p : POOLS) {
         for (String k : have.keySet()) {
            if (p.contains(k)) {
               closed.addAll(p);
            }
         }
      }
      for (String e : TYPES.getOrDefault(type, List.of())) {
         if (have.containsKey(e) || closed.contains(e) || !MAX.containsKey(e) || e.startsWith("turbo_")) {
            continue;
         }
         if (e.startsWith("ultimate_")) {
            ultOpen = true;
            continue;
         }
         miss.add(MAX.get(e).name);
         for (List<String> p : POOLS) {
            if (p.contains(e) && !p.get(0).startsWith("ultimate_")) {
               closed.addAll(p); // aus jeder Gruppe nur einen Vorschlag
            }
         }
      }
      if (ultOpen && !ult) {
         miss.add(0, "Ultimate enchant");
      }
      for (Map.Entry<String, Integer> e : have.entrySet()) {
         Max m = MAX.get(e.getKey());
         if (m != null && e.getValue() < m.max && Tooltips.STACKS.stream().noneMatch(s -> s.ench().equals(e.getKey()))) {
            up.add(m.name + " " + Tooltips.roman(e.getValue()) + " → " + Tooltips.roman(m.max));
         }
      }
      return List.of(miss, up);
   }

   static void add(CompoundTag tag, List<String> lore, List<Component> lines) {
      CompoundTag en = tag.getCompoundOrEmpty("enchantments");
      if (en.isEmpty() || "ENCHANTED_BOOK".equals(tag.getStringOr("id", ""))) {
         return;
      }
      load();
      String type = type(lore);
      if (type == null) {
         return;
      }
      Map<String, Integer> have = new LinkedHashMap<>();
      for (String k : en.keySet()) {
         have.put(k.toLowerCase(Locale.ROOT), en.getIntOr(k, 1));
      }
      List<List<String>> d = diff(type, have);
      List<String> miss = d.get(0);
      List<String> up = d.get(1);
      if (miss.isEmpty() && up.isEmpty()) {
         lines.add(Component.literal("§6SkyNet §7Enchants: §6✦ maxed"));
         return;
      }
      boolean shift = Minecraft.getInstance().hasShiftDown();
      lines.add(Component.literal("§6SkyNet §7Enchants: §c" + miss.size() + " missing §8· §e" + up.size() + " upgradable" + (shift ? "" : " §8[Shift]")));
      if (shift) {
         list(lines, "§c", miss);
         list(lines, "§e", up);
      }
   }

   private static void list(List<Component> lines, String col, List<String> l) {
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < l.size(); i++) {
         b.append(b.isEmpty() ? " " : "§8, ").append(col).append(l.get(i));
         if (b.length() > 62 || i == l.size() - 1) {
            lines.add(Component.literal(b.toString()));
            b.setLength(0);
         }
      }
   }
}
