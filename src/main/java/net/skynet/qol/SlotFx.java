package net.skynet.qol;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.skynet.Safe;
import net.skynet.gui.Theme;

/**
 * Alles, was direkt auf einem Slot gezeichnet wird (per Mixin in AbstractContainerScreen.extractSlot):
 * hinter dem Item der Seltenheits-Kristall, Such-Treffer und fertige Commissions; vor dem Item Level-Zahlen,
 * Cooldown-Schleier und das Abdunkeln bei der Suche. Koordinaten sind slot.x/slot.y (Menü ist schon verschoben).
 */
public final class SlotFx {
   /** Seltenheit (Lore-Zeile oder Namensfarbe), Slot-Text, Cooldown-Schlüssel – je ItemStack einmal berechnet. */
   static final class Info {
      int rarity = 0;
      int tier = -1;
      String text = null;
      int textColor = 0xFFFFFFFF;
      String cdKey = null;
      boolean completed = false;
      String haystack = "";
      /** Drill-Fuel 0..1, -1 = kein Drill */
      float fuel = -1.0F;
   }

   private static final Map<ItemStack, Info> CACHE = new WeakHashMap<>();
   private static String cacheTitle = "";
   private static final String[] TIERS = {"COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL", "VERY SPECIAL", "ULTIMATE", "ADMIN"};
   private static final int[] COLORS = {0xFFFFFFFF, 0xFF55FF55, 0xFF5555FF, 0xFFAA00AA, 0xFFFFAA00, 0xFFFF55FF, 0xFF55FFFF, 0xFFFF5555, 0xFFFF5555, 0xFFAA0000, 0xFFAA0000};
   private static final Pattern RARITY = Pattern.compile("^(?:a )?(?:SHINY )?(VERY SPECIAL|COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|ADMIN)\\b");
   static final Pattern PET = Pattern.compile("\\[Lvl (\\d+)]");
   static final Pattern ROMAN_END = Pattern.compile("^[A-Za-z' -]+ ([IVXLCDM]+)$");
   static final Pattern MINION = Pattern.compile(".* Minion ([IVXLCDM]+)$");
   static final Pattern LEVEL = Pattern.compile("^Level (\\d+)(?:/(\\d+))?");
   static final Pattern COOLDOWN = Pattern.compile("^Cooldown: ([\\d.]+)s");
   static final Pattern FUEL = Pattern.compile("^Fuel: ([\\d,.]+[kKmM]?)/([\\d,.]+[kKmM]?)");

   private SlotFx() {
   }

   private static boolean on(AbstractContainerScreen<?> s) {
      return !(s instanceof CreativeModeInventoryScreen) && Gui.inSkyBlock();
   }

   static Info info(ItemStack st, String title) {
      if (!title.equals(cacheTitle)) {
         // Slot-Text hängt vom Menü-Titel ab: beim Menüwechsel neu berechnen
         CACHE.clear();
         cacheTitle = title;
      }
      Info i = CACHE.get(st);
      if (i == null) {
         i = compute(st, title);
         CACHE.put(st, i);
      }
      return i;
   }

   static Info compute(ItemStack st, String title) {
      Info in = new Info();
      String name = Gui.name(st);
      List<String> lore = Gui.lore(st);
      String id = Gui.sbId(st);
      StringBuilder hay = new StringBuilder(name.toLowerCase(Locale.ROOT));
      for (String l : lore) {
         hay.append('\n').append(l.toLowerCase(Locale.ROOT));
      }
      in.haystack = hay.toString();
      // Seltenheit: unterste passende Lore-Zeile, sonst Namensfarbe bei echten Items (mit SkyBlock-ID)
      for (int k = lore.size() - 1; k >= 0 && in.tier < 0; k--) {
         Matcher m = RARITY.matcher(lore.get(k));
         if (m.find()) {
            in.tier = tierIndex(m.group(1));
         }
      }
      if (in.tier < 0 && !id.isEmpty()) {
         in.tier = byColor(st.getHoverName().getString());
      }
      if (in.tier >= 0) {
         in.rarity = COLORS[in.tier];
      }
      // Slot-Text
      Matcher m = PET.matcher(name);
      if (m.find()) {
         int lv = parse(m.group(1));
         int max = PetHud.maxLevel(name.replaceAll(".*] ", "").replaceAll("[✦⭐]", "").trim());
         in.text = String.valueOf(lv);
         in.textColor = lv >= max ? 0xFFFFC938 : 0xFFE9DDFF;
      } else if (id.equals("ENCHANTED_BOOK")) {
         CustomData cd = st.get(DataComponents.CUSTOM_DATA);
         CompoundTag e = cd == null ? new CompoundTag() : cd.copyTag().getCompoundOrEmpty("enchantments");
         if (e.size() == 1) {
            int lv = e.getIntOr(e.keySet().iterator().next(), 0);
            if (lv > 0) {
               in.text = String.valueOf(lv);
               in.textColor = 0xFFB57CFF;
            }
         }
      } else if ((m = MINION.matcher(name)).matches()) {
         int lv = Gui.roman(m.group(1));
         if (lv > 0) {
            in.text = String.valueOf(lv);
            in.textColor = 0xFF5CD0FF;
         }
      } else if (title.equals("Your Skills") || title.matches("^(?:\\w+ )?Collections?$") || title.endsWith(" Collection")) {
         if ((m = ROMAN_END.matcher(name)).matches()) {
            int lv = Gui.roman(m.group(1));
            if (lv > 0) {
               boolean max = hay.indexOf("max skill level reached") >= 0 || hay.indexOf("maxed") >= 0;
               in.text = String.valueOf(lv);
               in.textColor = max ? 0xFFFFC938 : 0xFF7CFF9A;
            }
         }
      } else if (title.startsWith("Heart of the Mountain") || title.startsWith("Heart of the Forest")) {
         for (String l : lore) {
            Matcher lm = LEVEL.matcher(l);
            if (lm.find()) {
               in.text = lm.group(1);
               boolean max = lm.group(2) != null && lm.group(1).equals(lm.group(2));
               in.textColor = max ? 0xFFFFC938 : 0xFF7CFF9A;
               break;
            }
         }
      }
      // Ability-Cooldown (Rechtsklick)
      boolean right = false;
      for (String l : lore) {
         if (l.contains("RIGHT CLICK")) {
            right = true;
         }
         Matcher cm = COOLDOWN.matcher(l);
         if (right && cm.find()) {
            in.cdKey = !id.isEmpty() ? id : name;
            break;
         }
      }
      for (String l : lore) {
         Matcher fm = FUEL.matcher(l);
         if (fm.find()) {
            double have = num(fm.group(1));
            double max = num(fm.group(2));
            if (max > 0) {
               in.fuel = (float)Math.max(0.0, Math.min(1.0, have / max));
            }
            break;
         }
      }
      in.completed = title.equals("Commissions") && in.haystack.contains("completed");
      return in;
   }

   static int tierIndex(String t) {
      for (int k = 0; k < TIERS.length; k++) {
         if (TIERS[k].equals(t)) {
            return k;
         }
      }
      return -1;
   }

   /** Erste Farbe im Namen → Seltenheit (nur für echte Items, nicht für Menü-Knöpfe). */
   static int byColor(String raw) {
      if (raw == null || raw.length() < 2 || raw.charAt(0) != '§') {
         return -1;
      }
      return switch (Character.toLowerCase(raw.charAt(1))) {
         case 'f' -> 0;
         case 'a' -> 1;
         case '9' -> 2;
         case '5' -> 3;
         case '6' -> 4;
         case 'd' -> 5;
         case 'b' -> 6;
         case 'c' -> 7;
         case '4' -> 9;
         default -> -1;
      };
   }

   /** „3,000“, „3k“, „1.5M“ → Zahl. */
   static double num(String s) {
      try {
         String t = s.replace(",", "").trim();
         double mul = 1.0;
         char c = Character.toLowerCase(t.charAt(t.length() - 1));
         if (c == 'k' || c == 'm') {
            mul = c == 'k' ? 1000.0 : 1_000_000.0;
            t = t.substring(0, t.length() - 1);
         }
         return Double.parseDouble(t) * mul;
      } catch (RuntimeException e) {
         return 0.0;
      }
   }

   /** Drill-Fuel als dünner Balken unten im Slot (Kristallblau, unter 50 % gold, unter 20 % rot). */
   static void fuelBar(GuiGraphicsExtractor g, int x, int y, float f) {
      int w = Math.round(13 * f);
      int c = f < 0.2F ? 0xFFFF5C5C : f < 0.5F ? 0xFFFFC938 : 0xFF5CD0FF;
      net.skynet.gui.Boxes.add(x + 2, y + 13, x + 15, y + 15, 0xFF0E0A2A);
      net.skynet.gui.Boxes.add(x + 2, y + 13, x + 2 + w, y + 14, c);
      net.skynet.gui.Boxes.flush(g);
   }

   private static int parse(String s) {
      try {
         return Integer.parseInt(s);
      } catch (NumberFormatException e) {
         return 0;
      }
   }

   /** Hinter dem Item. */
   public static void back(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot sl) {
      Safe.run("slot back", () -> {
         ItemStack st = sl.getItem();
         if (st.isEmpty() || !on(s)) {
            return;
         }
         Info in = info(st, Gui.plainTitle(s));
         int x = sl.x;
         int y = sl.y;
         if (in.completed && QolConfig.D.commissionHighlight) {
            crystal(g, x, y, 0xFF55FF55, 90);
         } else if (in.rarity != 0 && QolConfig.D.rarityBackgrounds) {
            crystal(g, x, y, in.rarity, QolConfig.D.rarityOpacity);
         }
         if (InvSearch.active() && InvSearch.matches(in.haystack)) {
            float p = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 260.0));
            g.fill(x - 1, y - 1, x + 17, y + 17, Theme.alpha(Gui.GOLD, (int)(0x50 + 0x40 * p)));
         }
      });
   }

   /** Kristall-Hintergrund: Verlauf nach unten heller, feiner Rand, Facette oben links. */
   static void crystal(GuiGraphicsExtractor g, int x, int y, int c, int opacityPct) {
      int a = Math.max(0, Math.min(255, opacityPct * 255 / 100));
      net.skynet.gui.Boxes.hold();
      try {
         Theme.rrect(g, x, y, 16, 16, 3, Theme.alpha(c, a * 22 / 100), Theme.alpha(c, a * 62 / 100));
         Theme.ring(g, x, y, 16, 16, 3, Theme.alpha(c, a * 80 / 100));
         net.skynet.gui.Boxes.add(x + 2, y + 2, x + 6, y + 3, Theme.alpha(0xFFFFFFFF, a * 30 / 100));
         net.skynet.gui.Boxes.add(x + 2, y + 3, x + 3, y + 6, Theme.alpha(0xFFFFFFFF, a * 22 / 100));
      } finally {
         net.skynet.gui.Boxes.release(g);
      }
   }

   /** Vor dem Item: Zahlen, Cooldown, Such-Abdunkeln. */
   public static void front(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot sl) {
      Safe.run("slot front", () -> {
         if (!on(s)) {
            return;
         }
         ItemStack st = sl.getItem();
         int x = sl.x;
         int y = sl.y;
         net.skynet.mining.Fossil.slot(s, g, sl);
         Helpers.slot(s, g, sl);
         net.skynet.hoppity.Factory.slot(s, g, sl);
         Tuner.slot(s, g, sl);
         Shops.slot(s, g, sl);
         if (SlotLock.locked(sl)) {
            SlotLock.icon(g, x, y);
         }
         if (st.isEmpty()) {
            if (InvSearch.active()) {
               g.fill(x, y, x + 16, y + 16, 0x90000000);
            }
            return;
         }
         Info in = info(st, Gui.plainTitle(s));
         Font f = Minecraft.getInstance().font;
         if (QolConfig.D.slotText && in.text != null && !in.text.isEmpty()) {
            float sc = in.text.length() >= 3 ? 0.66F : 0.8F;
            int tw = (int)Math.ceil(f.width(in.text) * sc);
            // unten rechts, wenn kein Stapel-Zähler da ist, sonst oben links
            boolean br = st.getCount() <= 1;
            int tx = br ? x + 17 - tw : x;
            int ty = br ? y + 16 - (int)(8 * sc) : y;
            Theme.big(g, f, in.text, tx, ty, sc, in.textColor);
         }
         if (in.fuel >= 0.0F && QolConfig.D.drillFuel) {
            fuelBar(g, x, y, in.fuel);
         }
         if (in.cdKey != null && QolConfig.D.itemCooldowns) {
            float left = Cooldowns.left(in.cdKey);
            if (left > 0.0F) {
               int h = Math.max(1, Math.round(16 * left));
               g.fill(x, y + 16 - h, x + 16, y + 16, 0x80140C3A);
               g.fill(x, y + 16 - h, x + 16, y + 17 - h, 0xC0B57CFF);
            }
         }
         if (InvSearch.active() && !InvSearch.matches(in.haystack)) {
            g.fill(x, y, x + 16, y + 16, 0xB0000000);
         }
      });
   }
}
