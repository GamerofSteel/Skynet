package net.skynet.qol;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.common.ItemTex;
import net.skynet.common.Overlays;
import net.skynet.common.World;

/** Kleine Liste der letzten Änderungen im Inventar: „+12 Enchanted Carrot“. */
public final class PickupLog {
   private static final int W = 150;
   private static final int MAX = 6;
   private static final long LIFE = 4000L;
   /** Neue Einträge erst nach dieser Zeit zeigen: kommt in der Zeit eine Gambling-Animation, fliegen sie raus (kein Spoiler). */
   private static final long DELAY = 1200L;

   private static final class Entry {
      String name;
      ItemStack icon;
      int n;
      long at;
      int add;
      long addAt;
   }

   private static final List<Entry> LOG = new ArrayList<>();
   private static Map<String, Integer> before;
   private static int quiet = 0;

   private PickupLog() {
   }

   /** Unterschied zweier Bestände, 0 fällt weg. */
   static Map<String, Integer> diff(Map<String, Integer> a, Map<String, Integer> b) {
      Map<String, Integer> d = new HashMap<>();
      b.forEach((k, v) -> d.merge(k, v, Integer::sum));
      a.forEach((k, v) -> d.merge(k, -v, Integer::sum));
      d.values().removeIf(v -> v == 0);
      return d;
   }

   /** Slayer-, Dungeon-, Hollows- und Fishing-Gambling: Drop wird gerade animiert oder steht an. */
   static boolean gambling(Minecraft mc) {
      return mc.gui.screen() instanceof net.skynet.common.Cinematic || net.skynet.slayer.Drops.spinPending() || net.skynet.slayer.Hud.mini != null
         || net.skynet.slayer.Hud.miniReveal != null || net.skynet.fishing.FishGamble.running() || net.skynet.hollows.Gamble.busy();
   }

   static void tick(Minecraft mc) {
      if (!QolConfig.D.pickupLog || mc.player == null || !Gui.inSkyBlock()) {
         before = null;
         return;
      }
      // Inselwechsel und Menüs: das Inventar wird umgeräumt, nicht aufgesammelt
      if (System.currentTimeMillis() - World.levelAt() < 4000L || mc.gui.screen() instanceof AbstractContainerScreen<?>) {
         quiet = 10;
         before = null;
         return;
      }
      if (quiet > 0) {
         quiet--;
         return;
      }
      Map<String, Integer> now = new HashMap<>();
      Map<String, ItemStack> icons = new HashMap<>();
      for (int i = 0; i < 36; i++) {
         ItemStack st = mc.player.getInventory().getItem(i);
         if (i == 8 || st.isEmpty()) {
            continue; // Platz 9 = SkyBlock-Menü
         }
         String n = Gui.name(st);
         now.merge(n, st.getCount(), Integer::sum);
         icons.putIfAbsent(n, st);
      }
      long now0 = System.currentTimeMillis();
      if (gambling(mc)) {
         // alles, was noch nicht sichtbar war, könnte der Drop sein
         LOG.forEach(e -> e.add = 0);
         LOG.removeIf(e -> e.n == 0);
         before = now;
         return;
      }
      if (before != null) {
         long t = System.currentTimeMillis();
         Map<String, Integer> d = diff(before, now);
         // gleich viele Zu- und Abgänge von Einzelstücken = Item hat nur den Namen gewechselt
         boolean renamed = d.size() == 2 && d.values().stream().mapToInt(Integer::intValue).sum() == 0 && d.values().stream().allMatch(v -> Math.abs(v) == 1);
         if (!renamed) {
            d.forEach((k, v) -> add(k, icons.get(k), v, t));
         }
      }
      before = now;
   }

   private static void add(String name, ItemStack icon, int n, long t) {
      for (Entry e : LOG) {
         if (e.name.equals(name) && Integer.signum(e.n + e.add) == Integer.signum(n) && t - e.at < LIFE) {
            if (e.add == 0) {
               e.addAt = t;
            }
            e.add += n;
            e.at = t;
            return;
         }
      }
      Entry e = new Entry();
      e.name = name;
      e.icon = icon == null ? ItemStack.EMPTY : icon.copy();
      e.add = n;
      e.addAt = t;
      e.at = t;
      LOG.add(0, e);
      while (LOG.size() > MAX) {
         LOG.remove(LOG.size() - 1);
      }
   }

   static int[] rect(int sw, int sh) {
      return new int[]{sw - W - 4, sh - 30 - MAX * 13, W, MAX * 13};
   }

   static void hud(GuiGraphicsExtractor g) {
      if (!QolConfig.D.pickupLog || LOG.isEmpty() || Overlays.editing()) {
         return;
      }
      long t = System.currentTimeMillis();
      LOG.removeIf(e -> t - e.at > LIFE);
      for (Entry e : LOG) {
         if (e.add != 0 && t - e.addAt >= DELAY) {
            e.n += e.add;
            e.add = 0;
            e.at = t;
         }
      }
      List<Entry> show = LOG.stream().filter(e -> e.n != 0).toList();
      if (show.isEmpty()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int[] r = rect(sw, sh);
      if (Overlays.begin(g, "pickup", 1.0F, r[0], r[1], r[2], r[3], sw, sh)) {
         paint(g, mc.font, show, r, t);
         Overlays.end(g);
      }
   }

   public static Overlays.Part preview(GuiGraphicsExtractor g, Font f, int sw, int sh) {
      int[] r = rect(sw, sh);
      return new Overlays.Part(r, () -> {
         List<Entry> l = new ArrayList<>();
         long t = System.currentTimeMillis();
         Object[][] demo = {{"Enchanted Diamond", Items.DIAMOND, 12}, {"Cobblestone", Items.COBBLESTONE, 64}, {"Wheat", Items.WHEAT, -32}};
         for (Object[] o : demo) {
            Entry e = new Entry();
            e.name = (String)o[0];
            e.icon = new ItemStack((net.minecraft.world.item.Item)o[1]);
            e.n = (Integer)o[2];
            e.at = t;
            l.add(e);
         }
         paint(g, f, l, r, t);
      });
   }

   private static void paint(GuiGraphicsExtractor g, Font f, List<Entry> l, int[] r, long t) {
      int y = r[1] + r[3] - 13;
      for (Entry e : l) {
         int a = (int)Math.max(16, Math.min(255, (LIFE - (t - e.at)) * 255 / 600));
         String s = (e.n > 0 ? "+" : "-") + String.format(Locale.ROOT, "%,d", Math.abs(e.n)) + " ";
         String n = net.skynet.common.Theme.fit(f, e.name, W - 18 - f.width(s));
         int w = f.width(s) + f.width(n) + 18;
         int x = r[0] + W - w;
         BarArt.rrect(g::fill, x, y, w, 12, 3, BarArt.alpha(0xFF10141E, a * 2 / 3));
         if (a > 90 && !e.icon.isEmpty()) {
            ItemTex.fitItem(g, e.icon, x + 2, y + 1, 10);
         }
         g.text(f, s, x + 14, y + 2, BarArt.alpha(e.n > 0 ? 0xFF55FF7A : 0xFFFF6B6B, a), true);
         g.text(f, n, x + 14 + f.width(s), y + 2, BarArt.alpha(0xFFF2F5FA, a), true);
         y -= 13;
      }
   }
}
