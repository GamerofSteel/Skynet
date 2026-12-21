package net.skynet.qol;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Zusätzliche Tooltip-Zeilen: Erhalten am, Dungeon-Qualität und Floor, Fortschritt stapelnder Verzauberungen. */
public final class Tooltips {
   /** Verzauberung, Zähler-Feld, Einheit, Schwellen für Stufe 1..10. */
   record Stack(String ench, String name, String key, String unit, long[] at) {
   }

   static final List<Stack> STACKS = List.of(
      new Stack("expertise", "Expertise", "expertise_kills", "kills", new long[]{0, 50, 100, 250, 500, 1000, 2500, 5500, 10000, 15000}),
      new Stack("compact", "Compact", "compact_blocks", "blocks", new long[]{0, 100, 500, 1500, 5000, 15000, 50000, 150000, 500000, 1000000}),
      new Stack("cultivating", "Cultivating", "farmed_cultivating", "crops", new long[]{0, 1000, 5000, 25000, 100000, 250000, 1000000, 2500000, 10000000, 25000000}),
      new Stack("champion", "Champion", "champion_combat_xp", "Combat XP", new long[]{0, 50000, 100000, 250000, 500000, 1000000, 1500000, 2000000, 2500000, 3000000}),
      new Stack("hecatomb", "Hecatomb", "hecatomb_s_runs", "S runs", new long[]{0, 2, 5, 10, 20, 30, 40, 60, 80, 100}),
      new Stack("absorb", "Absorb", "absorb_logs_chopped", "logs", new long[]{0, 1000, 5000, 25000, 100000, 250000, 1000000, 2500000, 10000000, 25000000}),
      new Stack("toxophilite", "Toxophilite", "toxophilite_combat_xp", "Combat XP", new long[]{0, 50000, 100000, 250000, 500000, 1000000, 1500000, 2000000, 2500000, 3000000})
   );
   static final String[] FLOORS = {"Entrance", "F1", "F2", "F3", "F4/M1", "F5/M2", "F6/M3", "F7/M4", "M5", "M6", "M7"};
   private static final DateTimeFormatter OUT = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);
   private static final DateTimeFormatter OLD = DateTimeFormatter.ofPattern("M/d/yy h:m a", Locale.ENGLISH);

   private Tooltips() {
   }

   static final java.util.regex.Pattern PERSONAL = java.util.regex.Pattern.compile("^PERSONAL_(COMPACTOR|DELETOR)_(\\d+)$");
   static final java.util.regex.Pattern SLOT_KEY = java.util.regex.Pattern.compile("^personal_(?:compact|compactor|deletor|deleter)_(\\d+)$");

   /** Personal Compactor/Deletor: eingestellte Items als Liste. */
   static void compactor(CompoundTag t, List<Component> lines) {
      java.util.regex.Matcher pm = PERSONAL.matcher(t.getStringOr("id", ""));
      if (!pm.matches()) {
         return;
      }
      boolean deletor = pm.group(1).equals("DELETOR");
      java.util.TreeMap<Integer, String> slots = new java.util.TreeMap<>();
      for (String k : t.keySet()) {
         java.util.regex.Matcher km = SLOT_KEY.matcher(k.toLowerCase(Locale.ROOT));
         if (km.matches()) {
            String v = t.getStringOr(k, "");
            if (!v.isEmpty()) {
               slots.put(Integer.parseInt(km.group(1)), v);
            }
         }
      }
      String head = "§6SkyNet §7" + (deletor ? "Deletes" : "Compacts") + ": ";
      if (deletor && t.contains("PERSONAL_DELETOR_ACTIVE")) {
         head = "§6SkyNet " + (t.getBooleanOr("PERSONAL_DELETOR_ACTIVE", false) ? "§a● Active" : "§c● Off") + " §7· " + (deletor ? "Deletes" : "Compacts") + ": ";
      }
      if (slots.isEmpty()) {
         lines.add(Component.literal(head + "§8nothing set"));
         return;
      }
      lines.add(Component.literal(head + "§f" + slots.size() + " item" + (slots.size() == 1 ? "" : "s")));
      for (String id : slots.values()) {
         String n = null;
         try {
            n = net.skynet.Data.name(id);
         } catch (Throwable ignored) {
         }
         if (n == null || n.isBlank()) {
            n = id.replace("_", " ").toLowerCase(Locale.ROOT);
         }
         lines.add(Component.literal("  §d✦ §f" + Gui.strip(n)));
      }
   }

   static void add(ItemStack st, List<Component> lines) {
      if (st == null || st.isEmpty() || !Gui.inSkyBlock()) {
         return;
      }
      CustomData cd = st.get(DataComponents.CUSTOM_DATA);
      if (cd == null) {
         return;
      }
      CompoundTag t = cd.copyTag();
      if (t.getStringOr("id", "").isEmpty()) {
         return;
      }
      if (QolConfig.D.dungeonQuality) {
         int q = t.getIntOr("baseStatBoostPercentage", -1);
         int tier = t.getIntOr("item_tier", -1);
         if (q >= 0) {
            String c = q >= 50 ? "§6" : q >= 45 ? "§d" : q >= 35 ? "§a" : "§7";
            lines.add(Component.literal("§6SkyNet §7Quality: " + c + q + "§8/50" + (q >= 50 ? " §6✦ perfect" : "")));
         }
         if (tier >= 0) {
            lines.add(Component.literal("§6SkyNet §7Dropped on: §f" + (tier < FLOORS.length ? FLOORS[tier] : "?")));
         }
      }
      if (QolConfig.D.stackingEnchants) {
         CompoundTag en = t.getCompoundOrEmpty("enchantments");
         for (Stack s : STACKS) {
            if (!en.contains(s.ench()) || !t.contains(s.key())) {
               continue;
            }
            String line = stacking(s, en.getIntOr(s.ench(), 0), (long)t.getDoubleOr(s.key(), 0.0));
            if (line != null) {
               lines.add(Component.literal(line));
            }
         }
      }
      if (QolConfig.D.missingEnchants) {
         Enchants.add(t, Gui.lore(st), lines);
      }
      if (QolConfig.D.compactorPreview) {
         compactor(t, lines);
      }
      if (QolConfig.D.obtainedDate) {
         String d = obtained(t);
         if (d != null) {
            lines.add(Component.literal("§6SkyNet §7Obtained: §f" + d));
         }
      }
   }

   /** Zeile für eine stapelnde Verzauberung (oder null). */
   static String stacking(Stack s, int level, long have) {
      if (level <= 0) {
         return null;
      }
      String n = "§6SkyNet §7" + s.name() + " " + roman(level) + ": ";
      if (level >= s.at().length) {
         return n + "§6" + String.format(Locale.ROOT, "%,d", have) + " " + s.unit() + " §6✦ max";
      }
      long need = s.at()[level];
      long prev = s.at()[level - 1];
      int pct = (int)Math.max(0, Math.min(100, (have - prev) * 100 / Math.max(1, need - prev)));
      return n + "§f" + String.format(Locale.ROOT, "%,d", have) + "§8/" + String.format(Locale.ROOT, "%,d", need) + " §7" + s.unit() + " §d(" + pct + "%)";
   }

   static String roman(int n) {
      String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
      return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
   }

   /** „timestamp“: neue Items = Millisekunden, alte = „M/d/yy h:m a“ (UTC). */
   static String obtained(CompoundTag t) {
      if (!t.contains("timestamp")) {
         return null;
      }
      try {
         long ms = t.getLongOr("timestamp", -1L);
         if (ms > 0L) {
            return OUT.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()));
         }
         String s = t.getStringOr("timestamp", "");
         if (!s.isEmpty()) {
            return OUT.format(LocalDateTime.parse(s, OLD));
         }
      } catch (Throwable ignored) {
      }
      return null;
   }
}
