package net.skynet.qol;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.gui.Boxes;
import net.skynet.gui.Theme;

/**
 * Kristall-Leiste über (und unter) jedem SkyBlock-Menü und dem Inventar: ein Klick öffnet Skills, Collections, Pets,
 * Wardrobe, Sacks, Accessories, Storage, Auction House, Bazaar, Crafting oder warpt. Befehle nur auf Klick des Spielers.
 */
public final class QuickNav {
   private static final String SACK = "ewogICJ0aW1lc3RhbXAiIDogMTU5MTMxMDU4NTYwOSwKICAicHJvZmlsZUlkIiA6ICI0MWQzYWJjMmQ3NDk0MDBjOTA5MGQ1NDM0ZDAzODMxYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJNZWdha2xvb24iLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvODBhMDc3ZTI0OGQxNDI3NzJlYTgwMDg2NGY4YzU3OGI5ZDM2ODg1YjI5ZGFmODM2YjY0YTcwNjg4MmI2ZWMxMCIKICAgIH0KICB9Cn0=";
   private static final String BAG = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOTYxYTkxOGMwYzQ5YmE4ZDA1M2U1MjJjYjkxYWJjNzQ2ODkzNjdiNGQ4YWEwNmJmYzFiYTkxNTQ3MzA5ODVmZiJ9fX0=";
   private static final String ISLAND = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYzljODg4MWU0MjkxNWE5ZDI5YmI2MWExNmZiMjZkMDU5OTEzMjA0ZDI2NWRmNWI0MzliM2Q3OTJhY2Q1NiJ9fX0=";
   private static final String GARDEN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZjQ4ODBkMmMxZTdiODZlODc1MjJlMjA4ODI2NTZmNDViYWZkNDJmOTQ5MzJiMmM1ZTBkNmVjYWE0OTBjYjRjIn19fQ==";
   private static final String HUB = "e3RleHR1cmVzOntTS0lOOnt1cmw6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZDdjYzY2ODc0MjNkMDU3MGQ1NTZhYzUzZTA2NzZjYjU2M2JiZGQ5NzE3Y2Q4MjY5YmRlYmVkNmY2ZDRlN2JmOCJ9fX0=";
   private static final String DHUB = "e3RleHR1cmVzOntTS0lOOnt1cmw6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNzg5MWQ1YjI3M2ZmMGJjNTBjOTYwYjJjZDg2ZWVmMWM0MGExYjk0MDMyYWU3MWU3NTQ3NWE1NjhhODI1NzQyMSJ9fX0=";
   private static final String BAZAAR = "e3RleHR1cmVzOntTS0lOOnt1cmw6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZmZlMmRjZGE0MWVjM2FmZjhhZjUwZjI3MmVjMmUwNmE4ZjUwOWUwZjgwN2YyMzU1YTFmNWEzM2MxYjY2ZTliNCJ9fX0=";

   /** Ein Reiter: Name, Befehl, Icon, Menü-Titel (aktiv, wenn er passt), Farbe. */
   record Tab(String name, String cmd, Supplier<ItemStack> icon, Pattern title, int color, String hint) {
   }

   static final List<Tab> TOP = List.of(
      new Tab("Skills", "skills", () -> Gui.stack(Items.DIAMOND_SWORD), Pattern.compile("^Your Skills$"), 0xFF5CD0FF, "Skill levels and rewards"),
      new Tab("Collections", "collection", () -> Gui.stack(Items.PAINTING), Pattern.compile("^(?:\\w+ )?Collections?$"), 0xFFFFC938, "Collections and minion recipes"),
      new Tab("Pets", "pets", () -> Gui.stack(Items.BONE), Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Pets(?: \\(\\d+/\\d+\\))?$"), 0xFF7CFF9A, "Pet menu"),
      new Tab("Wardrobe", "wardrobe", () -> Gui.stack(Items.LEATHER_CHESTPLATE), Pattern.compile("^Wardrobe(?: \\(\\d+/\\d+\\))?$|^(?:\\(\\d+/\\d+\\) )?Armor Sets$"), 0xFFFF7CC8, "Armor sets"),
      new Tab("Sacks", "sacks", () -> Gui.head(SACK), Pattern.compile("^Sack of Sacks$|^Sacks$"), 0xFFD9A066, "Sack of Sacks"),
      new Tab("Accessories", "accessories", () -> Gui.head(BAG), Pattern.compile("^Accessory Bag(?: \\(\\d+/\\d+\\))?$"), 0xFFB57CFF, "Accessory bag"),
      new Tab("Storage", "storage", () -> Gui.stack(Items.ENDER_CHEST), Pattern.compile("^(?:Rift )?Storage(?: \\(\\d+/\\d+\\))?$"), 0xFF9C6CFF, "Ender chest and backpacks")
   );

   static final List<Tab> BOTTOM = List.of(
      new Tab("Auction House", "ah", () -> Gui.stack(Items.GOLD_BLOCK), Pattern.compile("^(?:Auctions Browser|Co-op Auction House|Auction House|Manage Auctions|Your Bids|BIN Auction View|Auction View|Auctions:.*)$"), 0xFFFFC938, "Buy and sell on the AH"),
      new Tab("Bazaar", "bz", () -> Gui.head(BAZAAR), Pattern.compile("^(?:Co-op )?Bazaar.*"), 0xFFFF9A3C, "Bazaar"),
      new Tab("Crafting", "craft", () -> Gui.stack(Items.CRAFTING_TABLE), Pattern.compile("^Craft Item$"), 0xFFC89B6A, "Crafting table"),
      new Tab("Island", "is", () -> Gui.head(ISLAND), null, 0xFF7CFF9A, "Warp to your island"),
      new Tab("Hub", "hub", () -> Gui.head(HUB), null, 0xFF5CD0FF, "Warp to the hub"),
      new Tab("Garden", "warp garden", () -> Gui.head(GARDEN), null, 0xFF9CFF5C, "Warp to the garden"),
      new Tab("Dungeon Hub", "warp dungeon_hub", () -> Gui.head(DHUB), null, 0xFFFF5C5C, "Warp to the dungeon hub")
   );

   private static final java.util.Map<Tab, ItemStack> ICONS = new java.util.HashMap<>();
   private static final int TW = 24;
   private static final int TH = 24;
   private static long clickedAt = 0L;
   private static String clickedCmd = "";
   private static long openedAt = 0L;
   private static final net.skynet.common.Weak lastScreen = new net.skynet.common.Weak();

   private QuickNav() {
   }

   /** Platz eines Reiters auf dem Bildschirm. */
   record Hit(Tab tab, int x, int y, boolean top) {
   }

   static boolean shown(AbstractContainerScreen<?> s) {
      return QolConfig.D.quickNav && !Gui.foreign(s) && !(s instanceof CreativeModeInventoryScreen) && Gui.inSkyBlock();
   }

   static List<Hit> layout(AbstractContainerScreen<?> s) {
      List<Hit> out = new ArrayList<>();
      int l = Gui.left(s);
      int t = Gui.top(s);
      int w = Gui.width(s);
      int h = Gui.height(s);
      int n = TOP.size();
      int gap = Math.max(0, (w - n * TW) / (n - 1));
      int span = n * TW + (n - 1) * gap;
      int x0 = l + (w - span) / 2;
      int yTop = t - TH + 2;
      if (yTop >= 1) {
         for (int i = 0; i < n; i++) {
            out.add(new Hit(TOP.get(i), x0 + i * (TW + gap), yTop, true));
         }
      }
      int yBot = t + h - 2;
      if (QolConfig.D.quickNavBottom && yBot + TH <= s.height - 1) {
         int m = BOTTOM.size();
         int gb = Math.max(0, (w - m * TW) / (m - 1));
         int sb = m * TW + (m - 1) * gb;
         int xb = l + (w - sb) / 2;
         for (int i = 0; i < m; i++) {
            out.add(new Hit(BOTTOM.get(i), xb + i * (TW + gb), yBot, false));
         }
      }
      return out;
   }

   /** Liegt das Rechteck auf einem Reiter, der Lupe, dem Suchfeld oder dem Wert-Panel? (für andere Knöpfe im Menü) */
   public static boolean occupied(AbstractContainerScreen<?> s, int x, int y, int w, int h) {
      try {
         if (shown(s)) {
            for (Hit hit : layout(s)) {
               if (x < hit.x() + TW && x + w > hit.x() && y < hit.y() + TH && y + h > hit.y()) {
                  return true;
               }
            }
         }
         if (InvSearch.shown(s) || ChestValue.shown(s)) {
            // rechts neben dem Menü: Lupe, Suchfeld, Wert (großzügig)
            int rx = Gui.left(s) + Gui.width(s) + 1;
            int ry = Gui.top(s);
            if (x < rx + 125 && x + w > rx && y < ry + 50 && y + h > ry) {
               return true;
            }
         }
      } catch (Throwable ignored) {
      }
      return false;
   }

   static boolean active(Tab tab, String title) {
      return tab.title() != null && tab.title().matcher(title).find();
   }

   private static ItemStack icon(Tab tab) {
      ItemStack st = ICONS.get(tab);
      if (st != null) {
         return st;
      }
      try {
         st = tab.icon().get();
      } catch (Throwable e) {
         st = ItemStack.EMPTY;
      }
      if (!st.isEmpty()) {
         ICONS.put(tab, st); // leere Icons (Komponenten noch nicht gebunden) nicht merken
      }
      return st;
   }

   /** Zeichnen (nach dem Menü, damit nichts darüber liegt). */
   static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, int mx, int my) {
      if (!shown(s)) {
         return;
      }
      if (!lastScreen.is(s)) {
         lastScreen.set(s);
         openedAt = System.currentTimeMillis();
      }
      long now = System.currentTimeMillis();
      float intro = Math.min(1.0F, (now - openedAt) / 220.0F);
      intro = 1.0F - (1.0F - intro) * (1.0F - intro);
      String title = Gui.title(s);
      Font f = Minecraft.getInstance().font;
      Hit hov = null;
      int idx = 0;
      List<Look> top = new ArrayList<>(TOP.size());
      List<Look> bottom = new ArrayList<>(BOTTOM.size());
      for (Hit hit : layout(s)) {
         boolean on = active(hit.tab(), title);
         boolean over = !on && mx >= hit.x() && mx < hit.x() + TW && my >= hit.y() && my < hit.y() + TH;
         if (over) {
            hov = hit;
         }
         // gestaffeltes Einblenden: jeder Reiter gleitet etwas später hinein
         float k = Math.max(0.0F, Math.min(1.0F, intro * 1.6F - idx * 0.06F));
         int slide = (int)((1.0F - k) * 6.0F) * (hit.top() ? 1 : -1);
         Tab t = hit.tab();
         int y = hit.y() + slide + (over ? (hit.top() ? -2 : 2) : 0);
         boolean sent = clickedCmd.equals(t.cmd()) && now - clickedAt < 600L;
         (hit.top() ? top : bottom).add(new Look(t, hit.x(), y, on, over, sent, (float)(0.5 + 0.5 * Math.sin(now / 520.0 + idx)), idx));
         idx++;
      }
      row(g, top, true, now);
      row(g, bottom, false, now);
      if (hov != null) {
         Tab t = hov.tab();
         g.setComponentTooltipForNextFrame(f, List.of(
            Component.literal("§d✦ §f" + t.name()),
            Component.literal("§7" + t.hint()),
            Component.literal("§8/" + t.cmd())
         ), mx, my);
      }
   }

   /** Ein Reiter, so wie er in diesem Bild aussieht. */
   private record Look(Tab tab, int x, int y, boolean on, boolean over, boolean sent, float pulse, int idx) {
   }

   /** Eine Reihe: alle Hintergründe als ein Element, dann die Icons, dann die Effekte. */
   private static void row(GuiGraphicsExtractor g, List<Look> row, boolean top, long now) {
      if (row.isEmpty()) {
         return;
      }
      Boxes.hold();
      try {
         for (Look l : row) {
            back(g, l, top);
         }
      } finally {
         Boxes.release(g);
      }
      for (Look l : row) {
         ItemStack st = icon(l.tab());
         if (!st.isEmpty()) {
            g.item(st, l.x() + (TW - 16) / 2, l.y() + (TH - 16) / 2);
         }
      }
      for (Look l : row) {
         if (l.on() || l.sent()) {
            front(g, l, now);
         }
      }
   }

   private static void back(GuiGraphicsExtractor g, Look l, boolean topRow) {
      int x = l.x();
      int y = l.y();
      int c = l.tab().color();
      float pulse = l.pulse();
      boolean on = l.on();
      boolean over = l.over();
      boolean sent = l.sent();
      // Schein hinter dem Reiter
      if (on || over || sent) {
         Theme.rrect(g, x - 2, y - 2, TW + 4, TH + 4, 7, Theme.alpha(c, (int)((on ? 60 : 45) + 40 * pulse)));
      }
      int top = on ? 0xFF2B1A6E : over ? 0xFF24185C : 0xFF1A1240;
      int bot = on ? 0xFF140C3A : 0xFF0E0A2A;
      Theme.rrect(g, x, y, TW, TH, 6, top, bot);
      // Kristallfacetten: zwei schräge Lichtbänder
      int fa = on ? 0x30 : 0x18;
      for (int i = 0; i < 3; i++) {
         Boxes.add(x + 4 + i * 6, y + 2, x + 6 + i * 6, y + TH - 2, Theme.alpha(c, fa / (i + 1)));
      }
      Theme.ring(g, x, y, TW, TH, 6, on ? Gui.GOLD : Theme.alpha(over ? c : Gui.VIOLET, over ? 0xFF : 0xB0));
      // Akzentlinie zum Menü hin
      int ly = topRow ? y + TH - 3 : y + 2;
      Boxes.add(x + 5, ly, x + TW - 5, ly + 1, Theme.alpha(on ? Gui.GOLD : c, on ? 0xFF : (int)(0x60 + 0x50 * pulse)));
   }

   private static void front(GuiGraphicsExtractor g, Look l, long now) {
      int x = l.x();
      int y = l.y();
      int c = l.tab().color();
      int idx = l.idx();
      float pulse = l.pulse();
      if (l.on()) {
         // wanderndes Funkeln auf dem aktiven Reiter
         int sx = x + 3 + (int)((now / 40L + idx * 7) % (TW - 6));
         Gui.sparkle(g, sx, y + 3, 1, Theme.alpha(0xFFFFFFFF, (int)(0x90 * pulse)));
         Gui.sparkle(g, x + TW - 4, y + TH - 5, 1, Theme.alpha(Gui.GOLD, 0xC0));
      }
      if (l.sent()) {
         float k = (now - clickedAt) / 600.0F;
         int a = (int)(0xC0 * (1.0F - k));
         Theme.ring(g, x - (int)(k * 4), y - (int)(k * 4), TW + (int)(k * 8), TH + (int)(k * 8), 8, Theme.alpha(c, a));
      }
   }

   /** Klick auf einen Reiter: Befehl senden. true = Klick verbraucht. */
   static boolean click(AbstractContainerScreen<?> s, double mx, double my, int button) {
      if (button != 0 || !shown(s)) {
         return false;
      }
      String title = Gui.title(s);
      for (Hit hit : layout(s)) {
         if (mx >= hit.x() && mx < hit.x() + TW && my >= hit.y() && my < hit.y() + TH) {
            if (active(hit.tab(), title)) {
               return true;
            }
            long now = System.currentTimeMillis();
            if (now - clickedAt < 350L) {
               return true; // Doppelklick-Schutz
            }
            clickedAt = now;
            clickedCmd = hit.tab().cmd();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.getConnection() != null) {
               mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.35F, 1.4F);
               mc.getConnection().sendCommand(hit.tab().cmd());
            }
            return true;
         }
      }
      return false;
   }
}
