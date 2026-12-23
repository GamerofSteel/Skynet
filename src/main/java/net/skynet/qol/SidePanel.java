package net.skynet.qol;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.HudCard;

/** Info-Fenster neben einem Menü (Visitor, Minion, Dojo …): Zeilen mit Icon, Text links und Wert rechts. */
public final class SidePanel {
   private record Row(Object icon, String left, String right, int kind) {
   }

   private final String title;
   private final int accent;
   private final List<Row> rows = new ArrayList<>();

   public SidePanel(String title, int accent) {
      this.title = title;
      this.accent = accent;
   }

   public SidePanel row(String left, String right) {
      this.rows.add(new Row(null, left, right, 0));
      return this;
   }

   public SidePanel row(Object icon, String left, String right) {
      this.rows.add(new Row(icon == null ? ItemStack.EMPTY : icon, left, right, 0));
      return this;
   }

   /** Überschrift mit Linie. */
   public SidePanel section(String s) {
      this.rows.add(new Row(null, s, "", 1));
      return this;
   }

   private int width(Font f) {
      int w = f.width("§l" + this.title) + 10;
      for (Row r : this.rows) {
         w = Math.max(w, (r.icon != null ? 14 : 0) + f.width(r.left) + (r.right.isEmpty() ? 0 : 12 + f.width(r.right)));
      }
      return w + 14;
   }

   private int height() {
      int h = 22;
      for (Row r : this.rows) {
         h += r.icon != null ? 13 : r.kind == 1 ? 13 : 11;
      }
      return h + 4;
   }

   /** Rechts neben dem Menü, wenn dort mehr Platz ist, sonst links; schrumpft bei wenig Platz. */
   public void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      Font f = Minecraft.getInstance().font;
      int w = this.width(f);
      int h = this.height();
      int l = Gui.left(s);
      int r = l + Gui.width(s);
      int roomR = s.width - r - 6;
      int roomL = l - 6;
      boolean right = roomR >= w || roomR >= roomL;
      float sc = Math.min(1.0F, Math.min((right ? roomR : roomL) / (float)w, (s.height - 8) / (float)h));
      if (sc < 0.45F) {
         return;
      }
      float x = right ? r + 4 : l - 4 - w * sc;
      float y = Math.max(4, Math.min(Gui.top(s) + (right ? 24 : 0), s.height - 4 - h * sc)); // rechts oben sitzt die Suche
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(sc, sc);
      this.paint(g, f, w, h);
      g.pose().popMatrix();
   }

   public void paint(GuiGraphicsExtractor g, Font f, int w, int h) {
      BarArt.Px px = net.skynet.gui.Boxes::add;
      BarArt.rrect(px, 1, 2, w, h, 5, 0x50000000);
      BarArt.rrect(px, 0, 0, w, h, 5, BarArt.mix(this.accent, 0xFFFFFFFF, 0.15F), BarArt.mix(this.accent, 0xFF10141E, 0.6F));
      BarArt.rrect(px, 1, 1, w - 2, h - 2, 4, 0xFF141926, 0xFF0D111A);
      net.skynet.gui.Boxes.add(3, 1, w - 3, 16, BarArt.alpha(this.accent, 0x50), BarArt.alpha(this.accent, 0x10));
      net.skynet.gui.Boxes.add(5, 16, w - 5, 17, BarArt.alpha(this.accent, 0x90));
      net.skynet.gui.Boxes.flush(g);
      g.text(f, "§l" + this.title, 7, 5, 0xFFF2F5FA, true);
      int y = 21;
      for (Row r : this.rows) {
         if (r.kind == 1) {
            g.text(f, r.left, 7, y + 2, 0xFF8D99AE, false);
            g.fill(7 + f.width(r.left) + 5, y + 6, w - 7, y + 7, 0x28FFFFFF);
            y += 13;
            continue;
         }
         int tx = 7;
         int ty = y;
         if (r.icon != null) {
            if (r.icon != ItemStack.EMPTY) {
               HudCard.icon(g, r.icon, 7, y, 12, 0xFF8D99AE);
            }
            tx += 14;
            ty = y + 2;
         }
         g.text(f, r.left, tx, ty, 0xFFF2F5FA, true);
         if (!r.right.isEmpty()) {
            g.text(f, r.right, w - 7 - f.width(r.right), ty, 0xFFF2F5FA, true);
         }
         y += r.icon != null ? 13 : 11;
      }
   }
}
