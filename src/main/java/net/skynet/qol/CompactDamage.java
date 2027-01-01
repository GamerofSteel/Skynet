package net.skynet.qol;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * Schadenszahlen kompakt: „12,345,678“ wird „12.3M“. Kritische Treffer (✧) bekommen einen Kristall-Verlauf
 * (Gold → Rosa → Violett), normale behalten ihre Farbe. Ändert nur den Namen auf dem Client.
 */
public final class CompactDamage {
   static final Pattern DMG = Pattern.compile("^([✧✯]?)([\\d,]+)([✧✯]?)(\\D{0,2})$");
   private static final int[] GRAD = {0xFFFFE08A, 0xFFFFC938, 0xFFFF9AD5, 0xFFE07CFF, 0xFFB57CFF, 0xFF8C6CFF};
   private static final int[] LEGACY_RGB = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
   private static final Pattern LEGACY = Pattern.compile("§([0-9a-fA-F])");
   private static final Map<Entity, Boolean> DONE = new WeakHashMap<>();

   private CompactDamage() {
   }

   static String compact(long v) {
      if (v < 1000L) {
         return String.valueOf(v);
      }
      String[] u = {"k", "M", "B", "T"};
      double d = v;
      int i = -1;
      while (d >= 1000.0 && i < u.length - 1) {
         d /= 1000.0;
         i++;
      }
      String n = d >= 100.0 ? String.format(java.util.Locale.ROOT, "%.0f", d)
         : d >= 10.0 ? String.format(java.util.Locale.ROOT, "%.1f", d) : String.format(java.util.Locale.ROOT, "%.2f", d);
      if (n.contains(".")) {
         n = n.replaceAll("0+$", "").replaceAll("\\.$", "");
      }
      return n + u[i];
   }

   static void tick(Minecraft mc) {
      if (!QolConfig.D.compactDamage && !QolConfig.D.hideDamage || mc.level == null || mc.player == null || !Gui.inSkyBlock()) {
         return;
      }
      for (Entity e : mc.level.entitiesForRendering()) {
         if (!(e instanceof ArmorStand as) || !as.isInvisible() || !as.hasCustomName() || DONE.containsKey(e) || e.distanceToSqr(mc.player) > 48 * 48) {
            continue;
         }
         Component name = as.getCustomName();
         if (name == null) {
            continue;
         }
         String rawName = name.getString();
         Matcher m = DMG.matcher(net.skynet.common.Theme.strip(rawName));
         if (!m.matches()) {
            continue;
         }
         DONE.put(e, Boolean.TRUE);
         if (QolConfig.D.hideDamage) {
            as.setCustomNameVisible(false);
            continue;
         }
         long v;
         try {
            v = Long.parseLong(m.group(2).replace(",", ""));
         } catch (NumberFormatException ex) {
            continue;
         }
         if (v < 1000L) {
            continue;
         }
         String num = compact(v);
         boolean crit = !m.group(1).isEmpty();
         MutableComponent out = Component.empty();
         if (crit) {
            String full = "✧" + num + "✧" + m.group(4);
            for (int i = 0; i < full.length(); i++) {
               int c = GRAD[Math.min(GRAD.length - 1, i * GRAD.length / Math.max(1, full.length()))];
               out.append(Component.literal(String.valueOf(full.charAt(i))).withColor(c & 0xFFFFFF));
            }
         } else {
            TextColor col = firstColor(name);
            if (col == null) {
               Matcher lc = LEGACY.matcher(rawName);
               if (lc.find()) {
                  col = TextColor.fromRgb(LEGACY_RGB[Character.digit(lc.group(1).charAt(0), 16)]);
               }
            }
            MutableComponent t = Component.literal(num + m.group(4));
            if (col != null) {
               t = t.withColor(col.getValue());
            }
            out.append(t);
         }
         as.setCustomName(out);
      }
   }

   private static TextColor firstColor(Component c) {
      if (c.getStyle().getColor() != null) {
         return c.getStyle().getColor();
      }
      for (Component s : c.getSiblings()) {
         TextColor t = firstColor(s);
         if (t != null) {
            return t;
         }
      }
      return null;
   }
}
