package net.skynet.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public abstract class Page {
   protected SkyNetScreen s;
   protected Font font;
   protected int x;
   protected int y;
   protected int w;
   protected int h;
   final List<Page.Hit> hits = new ArrayList<>();
   private final List<EditBox> boxes = new ArrayList<>();

   public String eyebrow() {
      return "";
   }

   public abstract String titleA();

   public String titleB() {
      return "";
   }

   public String title() {
      return this.titleA() + this.titleB();
   }

   public String subtitle() {
      return "";
   }

   public List<Page.Chip> chips() {
      return List.of();
   }

   final void attach(SkyNetScreen s, int x, int y, int w, int h) {
      this.s = s;
      this.font = s.font();
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      this.boxes.clear();
      this.init();
   }

   protected void init() {
   }

   public abstract void render(GuiGraphicsExtractor var1, int var2, int var3);

   public boolean click(double mx, double my, int button) {
      return false;
   }

   public boolean scroll(double mx, double my, double v) {
      return false;
   }

   public boolean drag(double mx, double my, double dx, double dy) {
      return false;
   }

   final boolean clickHits(double mx, double my) {
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Page.Hit hit = this.hits.get(i);
         if (hit.in(mx, my)) {
            hit.action().run();
            return true;
         }
      }

      return false;
   }

   protected static boolean over(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   protected int pill(GuiGraphicsExtractor g, int px, int py, String label, boolean primary, int mx, int my, Runnable action) {
      int pw = this.font.width(label) + 16;
      int ph = 18;
      boolean hov = over(mx, my, px, py, pw, ph);
      if (primary) {
         Theme.rrect(g, px, py, pw, ph, 3, hov ? -11410 : -18905);
      } else {
         Theme.box(g, px, py, pw, ph, hov ? -14735552 : -15393746, hov ? -18905 : -13945515);
      }

      g.text(this.font, label, px + 8, py + 5, primary ? -14412032 : (hov ? -1446409 : -7892824), false);
      this.hits.add(new Page.Hit(px, py, pw, ph, action));
      return pw;
   }

   protected int seg(GuiGraphicsExtractor g, int px, int py, String[] opts, int sel, int mx, int my, IntConsumer on) {
      int total = 4;

      for (String o : opts) {
         total += this.font.width(o) + 16;
      }

      Theme.pill(g, px, py, total, 18, -15789022, -14735552);
      int cx = px + 2;

      for (int i = 0; i < opts.length; i++) {
         int ow = this.font.width(opts[i]) + 16;
         boolean hov = over(mx, my, cx, py + 2, ow, 14);
         if (i == sel) {
            Theme.pill(g, cx, py + 2, ow, 14, -18905, -18905);
         } else if (hov) {
            Theme.pill(g, cx, py + 2, ow, 14, -15393746, -15393746);
         }

         g.text(this.font, opts[i], cx + 8, py + 5, i == sel ? -14412032 : (hov ? -1446409 : -7892824), false);
         int idx = i;
         this.hits.add(new Page.Hit(cx, py + 2, ow, 14, () -> on.accept(idx)));
         cx += ow;
      }

      return total;
   }

   protected int toggle(GuiGraphicsExtractor g, int px, int py, String label, boolean on, int mx, int my, Runnable action) {
      int pw = this.font.width(label) + 28;
      boolean hov = over(mx, my, px, py, pw, 18);
      Theme.box(g, px, py, pw, 18, hov ? -15393746 : -15789022, on ? Theme.alpha(-18905, 136) : -14735552);
      Theme.box(g, px + 6, py + 5, 8, 8, on ? -18905 : -15393746, on ? -18905 : -13945515);
      g.text(this.font, label, px + 20, py + 5, on ? -1446409 : -7892824, false);
      this.hits.add(new Page.Hit(px, py, pw, 18, action));
      return pw;
   }

   protected EditBox field(int fx, int fy, int fw, String hint, String value, Consumer<String> onChange) {
      EditBox e = new EditBox(this.font, fx + 18, fy + 5, fw - 22, 10, Component.literal(hint));
      e.setBordered(false);
      e.setTextColor(-1446409);
      e.setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
      e.setValue(value == null ? "" : value);
      if (onChange != null) {
         e.setResponder(onChange);
      }

      this.s.add(e);
      this.boxes.add(e);
      return e;
   }

   protected void drawField(GuiGraphicsExtractor g, EditBox e, String icon) {
      int fx = e.getX() - 18;
      int fy = e.getY() - 5;
      int fw = e.getWidth() + 22;
      Theme.box(g, fx, fy, fw, 18, -16118246, e.isFocused() ? Theme.alpha(-18905, 170) : -13945515);
      g.text(this.font, icon, fx + 6, fy + 5, -10656384, false);
   }

   protected void tile(GuiGraphicsExtractor g, int tx, int ty, int tw, String label, String value, int color) {
      Theme.box(g, tx, ty, tw, 36, Theme.alpha(-16118246, 128), -14735552);
      g.text(this.font, Theme.fit(this.font, label, tw - 16), tx + 8, ty + 7, -7892824, false);
      g.text(this.font, Theme.fit(this.font, value, tw - 16), tx + 8, ty + 20, color, true);
   }

   public record Chip(String label, String value, int color) {
   }

   record Hit(int x, int y, int w, int h, Runnable action) {
      boolean in(double mx, double my) {
         return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
      }
   }
}
