package net.skynet.common;

import net.skynet.gui.Boxes;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.skynet.Fmt;
import net.skynet.gui.Theme;

/**
 * Gemeinsame Menü-Hülle aller SkyNet-Modul-Menüs (Skill-Menüs, Slayer, Dungeons, Hollows, Diana, Money):
 * Einblend-Animation, Hintergrund mit Partikeln, Kopf mit Modul-Tabs + Chips, drei Karten, Fußleiste.
 * So sehen alle Menüs gleich aus und die Felder stehen überall an derselben Stelle.
 */
public final class Chrome {
   /** Klickfläche registrieren (jedes Menü hat seine eigene Hit-Liste). */
   public interface Hits {
      void add(int x, int y, int w, int h, Runnable r);
   }

   /** Spalten: links (Live), Mitte, rechts (Einstellungen). */
   public static final class Cols {
      public int top;
      public int ch;
      public int lx;
      public int lw;
      public int mx;
      public int mw;
      public int rx;
      public int rw;
      public int fy;
   }

   public static final int TOP = 82;

   private Chrome() {
   }

   public static Cols cols(int W, int H) {
      Cols c = new Cols();
      c.top = TOP;
      c.ch = H - 40 - TOP;
      c.lw = Math.max(230, (int)(W * 0.30));
      c.rw = Math.max(220, (int)(W * 0.27));
      c.lx = 16;
      c.mx = c.lx + c.lw + 12;
      c.mw = W - 32 - c.lw - c.rw - 24;
      c.rx = c.mx + c.mw + 12;
      c.fy = H - 30;
      return c;
   }

   /** Einblenden: 0..1 (ease-out) seit dem Öffnen. */
   public static float ease(long opened) {
      float in = Math.min(1.0F, (System.currentTimeMillis() - opened) / 260.0F);
      return 1.0F - (1.0F - in) * (1.0F - in) * (1.0F - in);
   }

   /** Matrix für Skalierung + Einblend-Rutsch öffnen (danach popMatrix). */
   public static void begin(GuiGraphicsExtractor g, float f, long opened) {
      g.pose().pushMatrix();
      g.pose().scale(1.0F / f, 1.0F / f);
      g.pose().translate(0.0F, (1.0F - ease(opened)) * 14.0F);
   }

   /** Hintergrund: Abdunkeln, pulsierender Akzent-Verlauf, aufsteigende Funken in Modulfarbe. */
   public static void background(GuiGraphicsExtractor g, int width, int height, int accent) {
      Boxes.add(0, 0, width, height, -200865520);
      long now = System.currentTimeMillis();
      float pu = (float)(0.5 + 0.5 * Math.sin(now / 1400.0));
      Boxes.add(0, 0, width, height / 3, Theme.alpha(accent, (int)(22 + 14 * pu)), Theme.alpha(accent, 0));
      Boxes.add(0, height * 2 / 3, width, height, Theme.alpha(accent, 0), Theme.alpha(accent, 18));
      Random r = new Random(11L);
      for (int i = 0; i < 26; i++) {
         float sp = 0.012F + r.nextFloat() * 0.02F;
         float x = r.nextFloat() * width + (float)Math.sin(now / 1700.0 + i) * 6.0F;
         float y = height - ((now * sp + r.nextFloat() * height) % (height + 20));
         int a = (int)(40 + 50 * Math.sin(now / 600.0 + i * 1.7));
         int s = 1 + r.nextInt(2);
         Boxes.add((int)x, (int)y, (int)x + s, (int)y + s, Theme.alpha(i % 3 == 0 ? -1 : accent, Math.max(0, a)));
      }
      Boxes.flush(g);
   }

   /** Kopf: Icon + SkyNet, Tagline, großer Name, Status, Modul-Tabs, Chips rechts. */
   /** ItemStack, der vor dem Welt-Beitritt (Item-Komponenten noch nicht geladen) nicht abstuerzt. */
   /** false, solange die Item-Komponenten noch nicht gebunden sind (Server-Wechsel, Hauptmenü). */
   public static boolean itemsReady() {
      return !stack(net.minecraft.world.item.Items.STONE).isEmpty();
   }

   public static ItemStack stack(net.minecraft.world.item.Item it) {
      try {
         return new ItemStack(it);
      } catch (Throwable t) {
         return ItemStack.EMPTY;
      }
   }

   public static void header(GuiGraphicsExtractor g, Font font, int W, String id, ItemStack icon, String name, String tagline, int ac,
      String status, String[][] chips, int mx, int my, Hits hits) {
      long now = System.currentTimeMillis();
      g.fillGradient(0, 0, W, 92, Theme.alpha(ac, 34), Theme.alpha(ac, 0));
      Theme.round(g, 16, 14, 22, 22, ac);
      if (icon != null && !icon.isEmpty()) {
         g.item(icon, 19, 17);
      }
      Theme.big(g, font, "Sky", 46, 13, 1.5F, -18905);
      Theme.big(g, font, "Net", 46 + (int)(font.width("Sky") * 1.5F), 13, 1.5F, -1446409);
      g.text(font, name, 46, 28, -10656384, false);
      int hx = 150;
      g.text(font, tagline.toUpperCase(Locale.ROOT), hx, 10, -10656384, false);
      float bob = (float)Math.sin(now / 900.0) * 1.5F;
      Theme.big(g, font, name, hx, (int)(21 + bob), 2.2F, Theme.mix(ac, -1, (float)(0.15 + 0.15 * Math.sin(now / 700.0))));
      g.text(font, Theme.fit(font, status, W - hx - 20), hx, 44, -1446409, false);

      // Modul-Tabs: neben dem Logo, bei wenig Platz über die ganze Breite
      int tx = ModuleTabs.width(font) <= W - 16 - hx ? hx : 16;
      ModuleTabs.strip(g, font, tx, 57, W - 16, id, mx, my, hits);

      // Chips rechts oben
      if (chips != null) {
         int cx = W - 16;
         for (int i = chips.length - 1; i >= 0; i--) {
            int cw = font.width(chips[i][0]) + font.width(chips[i][1]) + 24;
            cx -= cw;
            if (cx < hx + 280) {
               break;
            }
            Theme.box(g, cx, 22, cw, 20, -15789022, -14735552);
            g.text(font, chips[i][0], cx + 9, 28, -7892824, false);
            g.text(font, chips[i][1], cx + 15 + font.width(chips[i][0]), 28, i == chips.length - 1 ? Theme.mix(ac, -1, 0.3F) : -1446409, false);
            cx -= 6;
         }
      }
   }

   /** Karte mit Akzentkante, wanderndem Glanz und Titel. */
   public static void card(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String title, int ac) {
      Boxes.hold();
      try {
         Boxes.add(x + 3, y + h, x + w - 3, y + h + 2, 805306368);
         Theme.box(g, x, y, w, h, -15789022, -14735552);
         Boxes.add(x + 2, y + 2, x + w - 2, y + Math.min(h - 2, 40), Theme.alpha(ac, 30), Theme.alpha(ac, 0));
         Boxes.add(x + 3, y + 1, x + w - 3, y + 2, Theme.alpha(ac, 204));
         int sx = (int)(System.currentTimeMillis() / 7L % (w + 60)) - 30;
         if (sx > 3 && sx < w - 23) {
            Boxes.add(x + sx, y + 1, x + sx + 20, y + 2, -855638017);
         }
         Boxes.add(x + 10, y + 11, x + 13, y + 14, ac);
      } finally {
         Boxes.release(g);
      }
      g.text(font, Theme.fit(font, title.toUpperCase(Locale.ROOT), w - 30), x + 17, y + 9, -7892824, false);
   }

   public static int pill(GuiGraphicsExtractor g, Font font, int x, int y, String label, boolean primary, int ac, int mx, int my, Hits hits, Runnable r) {
      int w = font.width(label) + 16;
      boolean hov = mx >= x && mx < x + w && my >= y && my < y + 18;
      if (primary) {
         Theme.round(g, x, y, w, 18, hov ? Theme.mix(ac, -1, 0.3F) : ac);
      } else {
         Theme.box(g, x, y, w, 18, hov ? -14735552 : -15393746, hov ? Theme.alpha(ac, 170) : -13945515);
      }
      g.text(font, label, x + 8, y + 5, primary ? -16316145 : (hov ? -1446409 : -7892824), false);
      hits.add(x, y, w, 18, r);
      return w;
   }

   /** Unter-Tabs rechts in einer Kartenkopfzeile (rechte Kante = right). */
   public static void subTabs(GuiGraphicsExtractor g, Font font, int right, int y, String[] labels, int sel, int ac, int mx, int my, Hits hits, IntConsumer on) {
      int sx = right - 8;
      for (int i = labels.length - 1; i >= 0; i--) {
         int tw = font.width(labels[i]) + 12;
         sx -= tw;
         boolean s = i == sel;
         boolean hov = mx >= sx && mx < sx + tw && my >= y + 5 && my < y + 19;
         Theme.box(g, sx, y + 5, tw, 14, s ? Theme.alpha(ac, 200) : (hov ? -14735552 : -15393746), s ? ac : -13945515);
         g.text(font, labels[i], sx + 6, y + 8, s ? -16316145 : -1446409, false);
         int ti = i;
         if (!s) {
            hits.add(sx, y + 5, tw, 14, () -> {
               on.accept(ti);
               Fx.sound("ui.button.click", 1.3F, 0.3F);
            });
         }
         sx -= 4;
      }
   }

   /** Fußleiste: eigene Knöpfe links, „Alle Einstellungen & Tasten“, Hinweis, Schließen rechts. */
   public static void footer(GuiGraphicsExtractor g, Font font, int W, int H, int ac, int mx, int my, Hits hits, String id, List<Object[]> extra, Runnable close) {
      int fy = H - 30;
      int bx = 16;
      if (extra != null) {
         for (Object[] e : extra) {
            bx += pill(g, font, bx, fy, (String)e[0], false, ac, mx, my, hits, (Runnable)e[1]) + 6;
         }
      }
      bx += pill(g, font, bx, fy, Fmt.tr("⚙ Alle Einstellungen & Tasten", "⚙ All settings & keys"), false, ac, mx, my, hits,
         () -> Minecraft.getInstance().gui.setScreen(net.skynet.gui.SkyNetSettings.create(id))) + 6;
      String cl = Fmt.tr("Schließen", "Close");
      int cx = W - 16 - font.width(cl) - 16;
      if (Sessions.known(id)) {
         boolean held = Sessions.paused(id);
         String[] ps = held ? new String[]{Fmt.tr("Session fortsetzen", "Resume session"), Fmt.tr("Weiter", "Resume")}
            : new String[]{Fmt.tr("Session pausieren", "Pause session"), "Pause"};
         String p = bx + font.width(ps[0]) + 22 < cx ? ps[0] : ps[1];
         if (bx + font.width(p) + 22 < cx) {
            bx += pill(g, font, bx, fy, p, held, ac, mx, my, hits, () -> Sessions.toggle(id)) + 6;
         }
      }
      if (Sessions.known(id) && bx + font.width("History") + 22 < cx) {
         bx += pill(g, font, bx, fy, "History", false, ac, mx, my, hits, () -> Minecraft.getInstance().gui.setScreen(new HistoryScreen(id))) + 6;
      }
      pill(g, font, cx, fy, cl, true, ac, mx, my, hits, close);
      String foot = Fmt.tr("§8Nur Anzeige · keine Automatisierung", "§8Display only · no automation");
      int fw = font.width(foot);
      if (bx + 10 < cx - fw - 10) {
         g.text(font, foot, Math.max(bx + 10, (bx + cx) / 2 - fw / 2), fy + 5, -10656384, false);
      }
   }

   public static void scrollbar(GuiGraphicsExtractor g, int x, int y, int h, double scroll, int used, int ac) {
      if (used > h) {
         int th = Math.max(16, h * h / used);
         int ty = y + (int)((h - th) * (scroll / Math.max(1, used - h)));
         g.fill(x, y, x + 2, y + h, Theme.alpha(-1, 20));
         g.fill(x, ty, x + 2, ty + th, Theme.alpha(ac, 200));
      }
   }

   /** Schalter im Look der Skill-Menüs (für alte Menüs, die eigene Zeilen zeichnen). */
   public static void switchAt(GuiGraphicsExtractor g, int sx, int y, boolean on, boolean enabled, int ac) {
      int col = enabled ? ac : -10656384;
      Theme.rrect(g, sx, y + 1, 20, 8, 4, on ? Theme.alpha(col, 220) : -13945515);
      Theme.rrect(g, on ? sx + 10 : sx, y, 10, 10, 5, on ? -1 : -7892824);
   }

   /** Zeilen-Hintergrund im Look der Skill-Menüs. */
   public static void rowBox(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean on, boolean hov, int ac) {
      Theme.box(g, x, y, w, h, hov ? -15393746 : -15789022, on ? Theme.alpha(ac, 140) : -14735552);
   }

}
