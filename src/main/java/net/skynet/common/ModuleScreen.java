package net.skynet.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.UiScale;
import net.skynet.compat.Mc;

/** Grundgerüst eines Modul-Menüs: Maßstab, Hintergrund, Klickflächen und Textzeilen. Eigene Fassung je Minecraft-Version. */
public abstract class ModuleScreen extends Screen {
   protected static final int TEXT = -1446409;
   protected static final int MUTED = -7892824;
   protected static final int DIM = -10656384;
   protected static final int GOLD = -11410;
   protected static final int GREEN = -13315175;
   protected final int ac;
   protected float f = 1.0F;
   protected int W;
   protected int H;
   private final long opened = System.currentTimeMillis();
   private final List<Hit> hits = new ArrayList<>();

   private record Hit(int x, int y, int w, int h, Runnable left, Runnable right) {
   }

   protected ModuleScreen(String title, int ac) {
      super(Component.literal(title));
      this.ac = ac;
   }

   /** Eingabefelder anlegen; W und H stehen schon fest. */
   protected abstract void build();

   protected abstract void draw(GuiGraphicsExtractor g, int mx, int my);

   protected abstract void scroll(double mx, double dy);

   @Override
   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
      this.build();
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
      Chrome.background(g, this.width, this.height, this.ac);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int rmx, int rmy, float pt) {
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - Chrome.ease(this.opened)) * 14.0F);
      this.draw(g, mx, my);
      super.extractRenderState(g, mx, my, pt);
      g.pose().popMatrix();
   }

   protected void hit(int x, int y, int w, int h, Runnable left, Runnable right) {
      this.hits.add(new Hit(x, y, w, h, left, right));
   }

   protected Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hit(x, y, w, h, r, null);
   }

   protected String fit(String s, int w) {
      return Theme.fit(this.font, s, w);
   }

   /** Links Text, rechts Wert. */
   protected int row(GuiGraphicsExtractor g, int x, int y, int w, String k, String v, int vc) {
      int vw = this.font.width(v);
      g.text(this.font, this.fit(k, w - vw - 6), x, y, MUTED, false);
      g.text(this.font, v, x + w - vw, y, vc, false);
      return y + 13;
   }

   protected int wrap(GuiGraphicsExtractor g, String text, int x, int y, int w, int color) {
      String line = "";
      for (String word : text.split(" ")) {
         String t = line.isEmpty() ? word : line + " " + word;
         if (!line.isEmpty() && this.font.width(t) > w) {
            g.text(this.font, line, x, y, color, false);
            y += 10;
            line = word;
         } else {
            line = t;
         }
      }
      g.text(this.font, line, x, y, color, false);
      return y + 10;
   }

   protected int head(GuiGraphicsExtractor g, String s, int x, int y) {
      g.text(this.font, s.toUpperCase(Locale.ROOT), x, y, net.skynet.gui.Theme.mix(this.ac, MUTED, 0.35F), false);
      return y + 12;
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent re, boolean doubled) {
      MouseButtonEvent e = new MouseButtonEvent(re.x() * this.f, re.y() * this.f, re.buttonInfo());
      int b = Mc.button(re);
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (e.x() >= h.x && e.x() < h.x + h.w && e.y() >= h.y && e.y() < h.y + h.h) {
            if (b == 1 && h.right != null) {
               h.right.run();
            } else if (b == 0) {
               h.left.run();
            }
            return true;
         }
      }
      return super.mouseClicked(e, doubled);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.scroll(mx * this.f, v);
      return true;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}