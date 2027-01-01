package net.skynet.qol;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;
import net.skynet.gui.Theme;

/** Gesamtwert von Kiste, Backpack, Ender Chest, Vault und Minion-Lager (Bazaar-Sell / Lowest BIN / NPC). */
public final class ChestValue {
   static final Pattern TITLE = Pattern.compile(
      "^(?:Chest|Large Chest|Trapped Chest|Barrel|Personal Vault|Ender Chest.*|Rift Storage.*|.*Backpack.*|.* Minion [IVXL]+|Shulker Box|Minion Chest)$");
   private static final net.skynet.common.Weak lastScreen = new net.skynet.common.Weak();
   private static long lastAt = 0L;
   private static double total = 0.0;
   private static int missing = 0;
   private static final List<Object[]> TOP = new ArrayList<>();

   private ChestValue() {
   }

   static boolean shown(AbstractContainerScreen<?> s) {
      return QolConfig.D.chestValue && !MinionMenu.is(s) && Gui.inSkyBlock() && TITLE.matcher(Gui.plainTitle(s)).matches();
   }

   private static void compute(AbstractContainerScreen<?> s) {
      long now = System.currentTimeMillis();
      if (lastScreen.is(s) && now - lastAt < 500L) {
         return;
      }
      lastScreen.set(s);
      lastAt = now;
      total = 0.0;
      missing = 0;
      TOP.clear();
      List<Object[]> all = new ArrayList<>();
      for (Slot sl : s.getMenu().slots) {
         if (sl.container instanceof Inventory) {
            continue; // eigenes Inventar zählt nicht
         }
         ItemStack st = sl.getItem();
         if (st.isEmpty()) {
            continue;
         }
         String id = SkyNetClient.skyblockId(st);
         double many = id == null && st.is(net.minecraft.world.item.Items.ENCHANTED_BOOK) ? books(st) : 0.0;
         if (many <= 0.0 && (id == null || id.isEmpty())) {
            continue; // Glas, Menü-Knöpfe
         }
         double v = many > 0.0 ? many : value(st, id);
         if (Double.isNaN(v) || v <= 0.0) {
            missing++;
            continue;
         }
         double sum = v * st.getCount();
         total += sum;
         all.add(new Object[]{st.getHoverName().getString(), sum, st.getCount()});
      }
      all.sort((a, b) -> Double.compare((double)b[1], (double)a[1]));
      for (int i = 0; i < Math.min(6, all.size()); i++) {
         TOP.add(all.get(i));
      }
   }

   /** Wie im Tooltip: Shards und Bücher über den Namen. */
   private static double value(ItemStack st, String id) {
      List<String> texts = new ArrayList<>();
      texts.add(st.getHoverName().getString());
      List<String> lore = Gui.lore(st);
      if (!lore.isEmpty()) {
         texts.add(lore.get(0));
      }
      return Data.value(net.skynet.bazaar.ItemId.resolve(id, st.is(net.minecraft.world.item.Items.ENCHANTED_BOOK), texts));
   }

   /** Buch mit mehreren Verzauberungen: Summe der Einzelbücher. */
   private static double books(ItemStack st) {
      var cd = st.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
      if (cd == null) {
         return 0.0;
      }
      var en = cd.copyTag().getCompoundOrEmpty("enchantments");
      java.util.Map<String, Integer> m = new java.util.HashMap<>();
      for (String k : en.keySet()) {
         m.put(k, en.getIntOr(k, 1));
      }
      return m.size() < 2 ? 0.0 : net.skynet.bazaar.ItemId.books(m)[1];
   }

   static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, int mx, int my) {
      if (!shown(s)) {
         return;
      }
      compute(s);
      if (total <= 0.0 && missing == 0) {
         return;
      }
      Font f = Minecraft.getInstance().font;
      String v = Fmt.coins(total);
      String head = "Value";
      int w = Math.max(f.width(v), f.width(head)) + 14;
      int h = 26;
      int x = Gui.left(s) + Gui.width(s) + 3;
      int y = Gui.top(s) + 22;
      if (x + w > s.width - 2) {
         x = Gui.left(s) - w - 3;
      }
      boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
      Gui.panel(g, x, y, w, h, Gui.GOLD, hov ? 0.7F : 0.25F);
      g.text(f, head, x + 7, y + 4, 0xFFB9A8E8, false);
      g.text(f, v, x + 7, y + 14, missing > 0 ? 0xFFFFE08A : Gui.GOLD, true);
      if (hov) {
         List<Component> tip = new ArrayList<>();
         tip.add(Component.literal("§6✦ Container value §f" + Fmt.coins(total)));
         for (Object[] o : TOP) {
            tip.add(Component.literal("§7" + o[0] + " §8x" + o[2] + " §f" + Fmt.coins((double)o[1])));
         }
         if (missing > 0) {
            tip.add(Component.literal("§8" + missing + " item(s) without a price"));
         }
         tip.add(Component.literal("§8Bazaar sell / Lowest BIN / NPC"));
         g.setComponentTooltipForNextFrame(f, tip, mx, my);
      }
      // kleines Funkeln am Rand
      long now = System.currentTimeMillis();
      Gui.sparkle(g, x + w - 4, y + 3, 1, Theme.alpha(Gui.GOLD, (int)(0x80 + 0x60 * Math.sin(now / 300.0))));
   }
}
