package net.skynet.qol;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.gui.Theme;

/**
 * Aktuelles Pet als Kristall-Pille links neben der Hotbar: Kopf, Level, Name in Seltenheitsfarbe, XP-Fortschritt.
 * Quellen: Chat (summon/despawn/Autopet/Level-up) und das Pets-Menü (aktives Pet mit „Click to despawn“).
 */
public final class PetHud {
   static final Pattern SUMMON = Pattern.compile("^You summoned your (.+?)!$");
   static final Pattern DESPAWN = Pattern.compile("^You despawned your (.+?)!$");
   static final Pattern AUTOPET = Pattern.compile("^Autopet equipped your \\[Lvl (\\d+)] (.+?)! VIEW RULE$");
   static final Pattern LEVELUP = Pattern.compile("^Your (.+?) leveled up to level (\\d+)!$");
   static final Pattern MENU_NAME = Pattern.compile("^\\[Lvl (\\d+)] (.+)$");
   static final Pattern PROGRESS = Pattern.compile("^Progress to Level \\d+: ([\\d.]+)%");
   private static final Map<String, ItemStack> ICONS = new HashMap<>();
   private static final Map<String, Integer> COLORS = new HashMap<>();

   private PetHud() {
   }

   static String clean(String pet) {
      return pet.replaceAll("[✦⭐]", "").trim();
   }

   /** Chat. */
   static void onChat(String s) {
      Matcher m = AUTOPET.matcher(s);
      if (m.matches()) {
         set(clean(m.group(2)), Integer.parseInt(m.group(1)), -1.0F);
         return;
      }
      m = SUMMON.matcher(s);
      if (m.matches()) {
         String name = clean(m.group(1));
         QolConfig.Data d = QolConfig.D;
         set(name, name.equals(d.petName) ? d.petLevel : -1, name.equals(d.petName) ? d.petProgress / 1000.0F : -1.0F);
         return;
      }
      m = DESPAWN.matcher(s);
      if (m.matches()) {
         QolConfig.D.petName = "";
         QolConfig.save();
         return;
      }
      m = LEVELUP.matcher(s);
      if (m.matches() && clean(m.group(1)).equals(QolConfig.D.petName)) {
         set(QolConfig.D.petName, Integer.parseInt(m.group(2)), 0.0F);
      }
   }

   private static void set(String name, int level, float progress) {
      QolConfig.Data d = QolConfig.D;
      boolean changed = !name.equals(d.petName) || level != d.petLevel || Math.round(progress * 1000.0F) != d.petProgress;
      d.petName = name;
      d.petLevel = level;
      d.petProgress = Math.round(progress * 1000.0F);
      if (changed) {
         QolConfig.save();
      }
   }

   /** Pets-Menü: aktives Pet übernehmen, Köpfe/Farben merken. */
   static void tick(Minecraft mc) {
      if (!QolConfig.D.petDisplay || !(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || !Gui.title(s).startsWith("Pets")) {
         return;
      }
      for (Slot sl : s.getMenu().slots) {
         if (sl.container instanceof Inventory) {
            continue;
         }
         ItemStack st = sl.getItem();
         if (st.isEmpty()) {
            continue;
         }
         Matcher m = MENU_NAME.matcher(Gui.name(st));
         if (!m.matches()) {
            continue;
         }
         String name = clean(m.group(2));
         if (!ICONS.containsKey(name)) {
            ICONS.put(name, st.copy());
         }
         SlotFx.Info in = SlotFx.info(st, Gui.title(s));
         if (in.rarity != 0) {
            COLORS.put(name, in.rarity);
         }
         List<String> lore = Gui.lore(st);
         boolean active = false;
         float prog = -1.0F;
         for (String l : lore) {
            if (l.contains("Click to despawn")) {
               active = true;
            }
            Matcher pm = PROGRESS.matcher(l);
            if (pm.find()) {
               try {
                  prog = Float.parseFloat(pm.group(1)) / 100.0F;
               } catch (NumberFormatException ignored) {
               }
            }
            if (l.contains("MAX LEVEL")) {
               prog = 1.0F;
            }
         }
         if (active) {
            set(name, Integer.parseInt(m.group(1)), prog);
         }
      }
   }

   static void hud(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      QolConfig.Data d = QolConfig.D;
      if (!d.petDisplay || mc.player == null || d.petName == null || d.petName.isEmpty() || !Gui.inSkyBlock()) {
         return;
      }
      Font f = mc.font;
      String lv = d.petLevel > 0 ? "Lvl " + d.petLevel : "";
      int col = COLORS.getOrDefault(d.petName, Gui.LILAC);
      int tw = Math.max(f.width(d.petName), f.width(lv));
      int w = 22 + tw + 6;
      int h = 22;
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int x = sw / 2 - 91 - 8 - w;
      int y = sh - h - 1;
      if (x < 2) {
         return;
      }
      Gui.panel(g, x, y, w, h, col, 0.25F);
      ItemStack icon = ICONS.get(d.petName);
      if (icon != null) {
         g.item(icon, x + 3, y + 3);
      } else {
         Theme.big(g, f, "✦", x + 6, y + 6, 1.0F, col);
      }
      g.text(f, d.petName, x + 22, y + 3, col, true);
      if (!lv.isEmpty()) {
         g.text(f, "§7" + lv, x + 22, y + 12, 0xFFFFFFFF, true);
      }
      if (d.petProgress >= 0) {
         float p = Math.min(1.0F, d.petProgress / 1000.0F);
         int bx = x + 22 + f.width(lv) + 4;
         int bw = x + w - 4 - bx;
         if (bw > 6) {
            g.fill(bx, y + 15, bx + bw, y + 17, 0x60000000);
            g.fill(bx, y + 15, bx + Math.round(bw * p), y + 17, p >= 1.0F ? Gui.GOLD : col);
         }
      }
   }
}
