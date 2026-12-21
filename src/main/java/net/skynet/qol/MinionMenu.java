package net.skynet.qol;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;
import net.skynet.common.ItemSession;

/** Minion-Menü: Wert im Lager, Hopper-Coins und Coins pro Tag seit dem letzten Leeren. */
public final class MinionMenu {
   static final Pattern TITLE = Pattern.compile("^(.+ Minion) ([IVX]+)$");
   static final Pattern HELD = Pattern.compile("^Held Coins: ([\\d,.]+)");
   private static Object screen;
   private static long at = 0L;
   private static String key = "";
   private static double lastValue = -1.0;
   private static SidePanel panel;

   private MinionMenu() {
   }

   static boolean is(AbstractContainerScreen<?> s) {
      return QolConfig.D.minionPanel && TITLE.matcher(Gui.title(s)).matches();
   }

   static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      if (!is(s) || !Gui.inSkyBlock()) {
         return;
      }
      long now = System.currentTimeMillis();
      if (screen != s) {
         screen = s;
         lastValue = -1.0;
         at = 0L;
         key = where(Gui.title(s));
      }
      if (now - at > 500L) {
         at = now;
         read(s, now);
      }
      if (panel != null) {
         panel.draw(s, g);
      }
   }

   /** Minion am Standort wiedererkennen (der Blick zeigt beim Öffnen noch auf ihn). */
   private static String where(String title) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.hitResult instanceof EntityHitResult h) {
         return (int)Math.floor(h.getEntity().getX()) + "," + (int)Math.floor(h.getEntity().getY()) + "," + (int)Math.floor(h.getEntity().getZ());
      }
      return title;
   }

   private static void read(AbstractContainerScreen<?> s, long now) {
      double value = 0.0;
      double held = 0.0;
      Map<String, Object[]> items = new LinkedHashMap<>();
      int size = s.getMenu().slots.size() - 36;
      for (Slot sl : s.getMenu().slots) {
         ItemStack st = sl.getItem();
         if (sl.container instanceof Inventory || st.isEmpty()) {
            continue;
         }
         for (String l : Gui.lore(st)) {
            Matcher m = HELD.matcher(l);
            if (m.find()) {
               held += Double.parseDouble(m.group(1).replace(",", ""));
            }
         }
         // Lager: fünf Spalten rechts der Mitte ab Reihe 3; links liegen Skin, Fuel und Upgrades
         int row = sl.getContainerSlot() / 9;
         int col = sl.getContainerSlot() % 9;
         if (size < 54 || row < 2 || row > 4 || col < 3 || col > 7) {
            continue;
         }
         String id = SkyNetClient.skyblockId(st);
         if (id == null || id.isEmpty()) {
            continue;
         }
         double v = Data.value(id) * st.getCount();
         if (v > 0.0) {
            value += v;
         }
         Object[] o = items.computeIfAbsent(Gui.name(st), k -> new Object[]{st, 0, 0.0});
         o[1] = (Integer)o[1] + st.getCount();
         o[2] = (Double)o[2] + (v > 0.0 ? v : 0.0);
      }
      value += held;
      if (lastValue > 0.0 && value < lastValue * 0.05) {
         QolConfig.D.minionEmptied.put(key, now);
         QolConfig.save();
      }
      lastValue = value;
      SidePanel p = new SidePanel(Gui.title(s), 0xFFFFC23D);
      for (Map.Entry<String, Object[]> e : items.entrySet()) {
         p.row((ItemStack)e.getValue()[0], e.getKey() + " §7x" + ItemSession.num((Integer)e.getValue()[1]), "§a" + ItemSession.coinsFmt((Double)e.getValue()[2]));
      }
      if (held > 0.0) {
         p.row("Hopper", "§6" + ItemSession.coinsFmt(held));
      }
      p.section("Result");
      p.row("Value", "§6" + ItemSession.coinsFmt(value));
      Long t = QolConfig.D.minionEmptied.get(key);
      if (t != null && now - t > 600_000L) {
         p.row("Since last collect", "§f" + Fmt.dur(now - t));
         p.row("Coins per day", "§6" + ItemSession.coinsFmt(value * 86_400_000.0 / (now - t)));
      } else if (t != null) {
         p.row("§7Just collected", "");
      } else {
         p.row("§7Collect once to see coins per day", "");
      }
      panel = p;
   }
}
