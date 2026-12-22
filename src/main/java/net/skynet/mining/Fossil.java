package net.skynet.mining;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.gui.Theme;
import net.skynet.qol.Gui;

/** Fossil Excavator: Chance je Feld im Menue, bestes Feld umrandet. */
public final class Fossil {
   private static final Pattern PROGRESS = Pattern.compile("Fossil Excavation Progress: ([\\d.]+)%");
   private static final Pattern CHARGES = Pattern.compile("Chisel Charges Remaining: (\\d+)");
   private static FossilMath.Result result;
   private static Object screen;
   private static byte[] last;
   private static double lastPercent;
   static int charges = -1;

   private Fossil() {
   }

   static void tick(Minecraft mc) {
      if (!MiningConfig.D.fossilSolver || !(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || !Gui.title(s).equals("Fossil Excavator") || s.getMenu().slots.size() < 54) {
         result = null;
         screen = null;
         last = null;
         return;
      }
      byte[] grid = new byte[54];
      int panes = 0;
      double pct = -1;
      int left = -1;
      for (int i = 0; i < 54; i++) {
         ItemStack st = s.getMenu().slots.get(i).getItem();
         boolean brown = st.is(Items.STAINED_GLASS_PANE.brown());
         boolean white = st.is(Items.STAINED_GLASS_PANE.white());
         grid[i] = brown ? FossilMath.UNKNOWN : white ? FossilMath.HIT : FossilMath.EMPTY;
         panes += brown ? 1 : 0;
         if ((brown || white) && (left < 0 || white && pct < 0)) {
            for (String l : Gui.lore(st)) {
               Matcher c = CHARGES.matcher(l);
               if (c.find()) {
                  left = Integer.parseInt(c.group(1));
               }
               Matcher p = PROGRESS.matcher(l);
               if (p.find()) {
                  pct = Double.parseDouble(p.group(1));
               }
            }
         }
      }
      charges = left;
      if (panes == 0 || left < 0) { // Startseite oder fertig
         result = null;
         last = null;
         return;
      }
      if (!Arrays.equals(grid, last) || pct != lastPercent) {
         last = grid;
         lastPercent = pct;
         result = FossilMath.solve(grid, pct);
      }
      screen = s;
   }

   /** aus SlotFx.front: Slotkoordinaten sind schon verschoben. */
   public static void slot(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot sl) {
      if (sl.index == 0) {
         String i = info(s);
         if (i != null) { // Zeile ueber dem Menue
            var f = Minecraft.getInstance().font;
            int w = f.width(i);
            g.fill(sl.x - 4, sl.y - 33, sl.x + w + 4, sl.y - 20, 0xE0140E2A);
            g.text(f, i, sl.x, sl.y - 30, -1, false);
         }
      }
      FossilMath.Result r = result;
      if (r == null || s != screen || sl.index >= 54 || r.places() == 0) {
         return;
      }
      double c = r.chance()[sl.index];
      if (c <= 0) {
         return;
      }
      double top = r.chance()[r.best()];
      boolean best = c >= top - 1e-9;
      int a = best ? 0xD0 : 0x50 + (int)(0x60 * c / top);
      g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, a << 24 | (best ? 0x2EC45A : 0xE0A030));
      if (sl.index == r.best()) {
         g.fill(sl.x - 1, sl.y - 1, sl.x + 17, sl.y, 0xFFFFFFFF);
         g.fill(sl.x - 1, sl.y + 16, sl.x + 17, sl.y + 17, 0xFFFFFFFF);
         g.fill(sl.x - 1, sl.y, sl.x, sl.y + 16, 0xFFFFFFFF);
         g.fill(sl.x + 16, sl.y, sl.x + 17, sl.y + 16, 0xFFFFFFFF);
      }
      var f = Minecraft.getInstance().font;
      String t = String.valueOf(Math.max(1, Math.round(c * 100)));
      float sc = t.length() > 2 ? 0.7F : 0.85F;
      Theme.big(g, f, t, Math.round(sl.x + 8 - f.width(t) * sc / 2), Math.round(sl.y + 8 - 3.5F * sc), sc, 0xFFFFFFFF);
   }

   /** Kurzinfo unter dem Titel, null = nichts anzuzeigen. */
   public static String info(Object s) {
      FossilMath.Result r = result;
      if (r == null || s != screen) {
         return null;
      }
      if (r.places() == 0) {
         return "§cNo fossil here";
      }
      String need = r.minLeft() == r.maxLeft() ? "" + r.minLeft() : r.minLeft() + "-" + r.maxLeft();
      return (r.name() != null ? "§a" + r.name() + " Fossil" : "§e" + r.places() + " possible spots") + " §7- §f" + need + " §7tiles left, §f" + charges + " §7charges";
   }
}
