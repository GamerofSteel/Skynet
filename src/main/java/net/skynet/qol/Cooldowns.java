package net.skynet.qol;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

/**
 * Ability-Cooldowns: Rechtsklick mit einem Item, dessen Lore „RIGHT CLICK“ und „Cooldown: Ns“ hat, startet die Zeit.
 * Die Hypixel-Meldung „This ability is on cooldown for Ns.“ korrigiert die Restzeit. Anzeige auf Slots und in der Hotbar.
 */
public final class Cooldowns {
   private static final Map<String, long[]> RUN = new HashMap<>();
   private static final Map<ItemStack, SlotFx.Info> KEYS = new java.util.WeakHashMap<>();
   private static final Pattern ON_CD = Pattern.compile("This ability is on cooldown for (\\d+)s\\.");
   private static String lastKey = null;
   private static long lastUse = 0L;

   private Cooldowns() {
   }

   /** Rest als Anteil 0..1 (0 = bereit). */
   public static float left(String key) {
      long[] r = RUN.get(key);
      if (r == null) {
         return 0.0F;
      }
      long now = System.currentTimeMillis();
      long end = r[0] + r[1];
      if (now >= end) {
         RUN.remove(key);
         return 0.0F;
      }
      return (end - now) / (float)r[1];
   }

   /** Rechtsklick mit Item (Client). */
   static void use(ItemStack st) {
      if (st == null || st.isEmpty() || !QolConfig.D.itemCooldowns) {
         return;
      }
      SlotFx.Info in = SlotFx.compute(st, "");
      if (in.cdKey == null) {
         return;
      }
      lastKey = in.cdKey;
      lastUse = System.currentTimeMillis();
      if (left(in.cdKey) > 0.0F) {
         return; // läuft schon, nicht neu starten
      }
      boolean right = false;
      for (String l : Gui.lore(st)) {
         right |= l.contains("RIGHT CLICK"); // davor steht ggf. die Linksklick-Fähigkeit mit eigener Zeit
         Matcher m = SlotFx.COOLDOWN.matcher(l);
         if (right && m.find()) {
            try {
               long ms = (long)(Double.parseDouble(m.group(1)) * 1000.0);
               if (ms >= 500L) {
                  RUN.put(in.cdKey, new long[]{System.currentTimeMillis(), ms});
               }
            } catch (NumberFormatException ignored) {
            }
            return;
         }
      }
   }

   /** Aktionsleiste: „NOT ENOUGH MANA“ direkt nach dem Klick = Ability lief nicht, Cooldown zurücknehmen. */
   static void onBar(String s) {
      if (lastKey != null && System.currentTimeMillis() - lastUse < 800L && s.toUpperCase(java.util.Locale.ROOT).contains("NOT ENOUGH MANA")) {
         long[] r = RUN.get(lastKey);
         if (r != null && r[0] >= lastUse - 50L) {
            RUN.remove(lastKey);
         }
         lastKey = null;
      }
   }

   /** Chat: Restzeit vom Server übernehmen. */
   static void onChat(String s) {
      Matcher m = ON_CD.matcher(s);
      if (m.find() && lastKey != null && System.currentTimeMillis() - lastUse < 1500L) {
         long[] r = RUN.get(lastKey);
         long rest = Long.parseLong(m.group(1)) * 1000L;
         long now = System.currentTimeMillis();
         if (r == null) {
            RUN.put(lastKey, new long[]{now, rest});
         } else {
            long total = Math.max(r[1], rest);
            RUN.put(lastKey, new long[]{now + rest - total, total});
         }
      }
   }

   /** Hotbar-Schleier (HUD). */
   static void hud(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || !Gui.inSkyBlock()) {
         return;
      }
      int w = mc.getWindow().getGuiScaledWidth();
      int h = mc.getWindow().getGuiScaledHeight();
      for (int i = 0; i < 9; i++) {
         ItemStack st = mc.player.getInventory().getItem(i);
         if (SlotLock.locked(i)) {
            SlotLock.icon(g, w / 2 - 91 + i * 20 + 3, h - 22 + 3);
         }
         if (st.isEmpty()) {
            continue;
         }
         SlotFx.Info in = KEYS.computeIfAbsent(st, k -> SlotFx.compute(k, ""));
         int x = w / 2 - 91 + i * 20 + 3;
         int y = h - 22 + 3;
         if (in.fuel >= 0.0F && QolConfig.D.drillFuel) {
            SlotFx.fuelBar(g, x, y, in.fuel);
         }
         if (in.cdKey == null || !QolConfig.D.itemCooldowns) {
            continue;
         }
         float left = left(in.cdKey);
         if (left <= 0.0F) {
            continue;
         }
         int hh = Math.max(1, Math.round(16 * left));
         g.fill(x, y + 16 - hh, x + 16, y + 16, 0x80140C3A);
         g.fill(x, y + 16 - hh, x + 16, y + 17 - hh, 0xC0B57CFF);
      }
   }
}
