package net.skynet.qol;

import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.skynet.gui.Theme;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * Suche in jedem SkyBlock-Menü: Strg+F oder Klick auf die Lupe rechts oben. Treffer (Name oder Lore) leuchten gold,
 * der Rest wird abgedunkelt. Mehrere Begriffe mit Leerzeichen = alle müssen passen. Die Suche bleibt beim Blättern
 * zwischen Menüs (Storage-Seiten) erhalten und endet, wenn kein Menü mehr offen ist.
 */
public final class InvSearch {
   private static boolean open = false;
   private static boolean focused = false;
   private static String query = "";
   private static String[] terms = new String[0];
   private static long openedAt = 0L;
   private static int count = 0;
   private static final int FW = 104;
   private static final int FH = 16;

   private InvSearch() {
   }

   public static boolean active() {
      return open && terms.length > 0;
   }

   public static boolean matches(String hay) {
      for (String t : terms) {
         if (!hay.contains(t)) {
            return false;
         }
      }
      return true;
   }

   private static void set(String q) {
      query = q;
      String t = q.trim().toLowerCase(Locale.ROOT);
      terms = t.isEmpty() ? new String[0] : t.split("\\s+");
   }

   static boolean shown(AbstractContainerScreen<?> s) {
      return QolConfig.D.inventorySearch && Gui.inSkyBlock() && !(s instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen);
   }

   /** Kein Menü mehr offen: Suche schließen. */
   static void tick(Minecraft mc) {
      if (open && !(mc.gui.screen() instanceof AbstractContainerScreen)) {
         open = false;
         focused = false;
         set("");
      }
   }

   /** Lupe: rechts neben dem Menü oben. Feld: rechts daneben, sonst links vom Menü. */
   private static int[] lens(AbstractContainerScreen<?> s) {
      return new int[]{Gui.left(s) + Gui.width(s) + 3, Gui.top(s) + 3, 14, 14};
   }

   private static int[] field(AbstractContainerScreen<?> s) {
      int[] l = lens(s);
      int x = l[0] + 16;
      if (x + FW > s.width - 2) {
         x = Gui.left(s) - FW - 3;
      }
      return new int[]{Math.max(2, x), l[1] - 1, FW, FH};
   }

   static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, int mx, int my) {
      if (!shown(s)) {
         return;
      }
      Font f = Minecraft.getInstance().font;
      long now = System.currentTimeMillis();
      int[] l = lens(s);
      boolean hovL = in(l, mx, my);
      Gui.panel(g, l[0], l[1], l[2], l[3], open ? Gui.GOLD : Gui.VIOLET, hovL || open ? 0.6F : 0.0F);
      // Lupe als Pixel: Ring + Griff
      int c = open ? Gui.GOLD : hovL ? 0xFFFFFFFF : 0xFFC9B6FF;
      int cx = l[0] + 6;
      int cy = l[1] + 6;
      Theme.ring(g, cx - 3, cy - 3, 7, 7, 3, c);
      g.fill(cx + 3, cy + 3, cx + 5, cy + 4, c);
      g.fill(cx + 4, cy + 4, cx + 6, cy + 5, c);
      if (hovL && !open) {
         g.setComponentTooltipForNextFrame(f, List.of(Component.literal("§d✦ §fSearch"), Component.literal("§7Highlights matching items"), Component.literal("§8Ctrl+F")), mx, my);
      }
      if (!open) {
         return;
      }
      int[] r = field(s);
      float in = Math.min(1.0F, (now - openedAt) / 160.0F);
      int w = (int)(r[2] * (0.4F + 0.6F * in));
      Gui.panel(g, r[0], r[1], w, r[3], focused ? Gui.GOLD : Gui.VIOLET, focused ? 0.5F : 0.2F);
      // Trefferzahl rechts im Feld (klein), damit darunter nichts kollidiert
      int reserve = 0;
      if (active() && in >= 1.0F) {
         count = 0;
         String title = Gui.plainTitle(s);
         for (var sl : s.getMenu().slots) {
            if (!sl.getItem().isEmpty() && matches(SlotFx.info(sl.getItem(), title).haystack)) {
               count++;
            }
         }
         String n = String.valueOf(count);
         int nw = (int)Math.ceil(f.width(n) * 0.75F);
         reserve = nw + 6;
         Theme.big(g, f, n, r[0] + w - nw - 5, r[1] + 5, 0.75F, count > 0 ? Gui.GOLD : 0xFFFF7C7C);
      }
      String shown = query.isEmpty() && !focused ? "§8Search items…" : query;
      String fit = shown;
      while (f.width(fit) > w - 10 - reserve && fit.length() > 1) {
         fit = fit.substring(1);
      }
      g.text(f, fit, r[0] + 5, r[1] + 4, 0xFFF2EAFF, true);
      if (focused && (now / 500L) % 2L == 0L) {
         int cxp = r[0] + 5 + f.width(query.isEmpty() ? "" : fit);
         g.fill(cxp, r[1] + 3, cxp + 1, r[1] + 13, Gui.GOLD);
      }
   }

   private static boolean in(int[] r, double mx, double my) {
      return mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
   }

   private static void toggle(boolean on) {
      open = on;
      focused = on;
      openedAt = System.currentTimeMillis();
      if (!on) {
         set("");
      }
   }

   /** Maus: Lupe/Feld anklicken. true = verbraucht. */
   static boolean click(AbstractContainerScreen<?> s, double mx, double my, int button) {
      if (!shown(s)) {
         return false;
      }
      if (in(lens(s), mx, my)) {
         toggle(!open);
         return true;
      }
      if (open && in(field(s), mx, my)) {
         if (button == 1) {
            set(""); // Rechtsklick leert das Feld
         }
         focused = true;
         return true;
      }
      focused = false;
      return false;
   }

   /** Tasten. false = Taste für das Menü sperren. */
   static boolean key(AbstractContainerScreen<?> s, KeyEvent e) {
      if (!shown(s)) {
         return true;
      }
      if (e.key() == InputConstants.KEY_F && e.hasControlDown()) {
         if (open && !focused) {
            focused = true;
         } else {
            toggle(!open);
         }
         return false;
      }
      if (!open || !focused) {
         return true;
      }
      switch (e.key()) {
         case InputConstants.KEY_ESCAPE -> {
            if (query.isEmpty()) {
               toggle(false);
            } else {
               set("");
            }
         }
         case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> focused = false;
         case InputConstants.KEY_BACKSPACE -> {
            if (e.hasControlDown()) {
               set("");
            } else if (!query.isEmpty()) {
               set(query.substring(0, query.length() - 1));
            }
         }
         case InputConstants.KEY_V -> {
            if (e.hasControlDown()) {
               String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
               if (clip != null) {
                  set((query + clip.replaceAll("[\\r\\n]", " ")).substring(0, Math.min(64, query.length() + clip.length())));
               }
            }
         }
         default -> {
         }
      }
      return false; // alle Tasten gehören dem Suchfeld (kein E-Schließen, keine Hotbar-Tausche)
   }

   static boolean chr(AbstractContainerScreen<?> s, CharacterEvent e) {
      if (!open || !focused || !shown(s)) {
         return true;
      }
      if (e.isAllowedChatCharacter() && query.length() < 64) {
         set(query + e.codepointAsString());
      }
      return false;
   }
}
