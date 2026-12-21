package net.skynet.common;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Alle SkyNet-Info-Fenster (HudBox) verschieben: Ziehen, Mausrad = Größe, R = Fenster unter der Maus zurücksetzen. */
public class HudMoveScreen extends Screen {
   private final Screen parent;
   private final String only;
   private final Map<HudBox, int[]> rects = new HashMap<>();
   private HudBox drag;
   private double gx;
   private double gy;
   private int mx;
   private int my;

   /** only = nur dieses Fenster (id) zeigen, null = alle */
   public HudMoveScreen(Screen parent, String only) {
      super(Component.literal("SkyNet HUD"));
      this.parent = parent;
      this.only = only;
   }

   public boolean isPauseScreen() {
      return false;
   }

   private boolean use(HudBox b) {
      return this.only == null || this.only.equals(b.id);
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, 0x70000000);
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      this.mx = mx;
      this.my = my;
      this.rects.clear();
      for (HudBox b : HudBox.ALL) {
         if (!this.use(b)) {
            continue;
         }
         int[] r = b.draw(g, this.font, this.width, this.height, true);
         this.rects.put(b, r);
         boolean hot = this.drag == b || this.drag == null && this.in(r, mx, my);
         int c = hot ? 0xFFFFB627 : 0x60FFFFFF;
         g.fill(r[0] - 1, r[1] - 1, r[0] + r[2] + 1, r[1], c);
         g.fill(r[0] - 1, r[1] + r[3], r[0] + r[2] + 1, r[1] + r[3] + 1, c);
         g.fill(r[0] - 1, r[1], r[0], r[1] + r[3], c);
         g.fill(r[0] + r[2], r[1], r[0] + r[2] + 1, r[1] + r[3], c);
         String t = b.title + " · " + Math.round(b.p().scale * 100.0F) + "%";
         g.text(this.font, t, r[0], r[1] > 12 ? r[1] - 11 : r[1] + r[3] + 3, c, true);
      }
      String t = "Drag = move · Scroll = size · R = reset · ESC = back";
      g.text(this.font, t, this.width / 2 - this.font.width(t) / 2, this.height - 20, -1, true);
      super.extractRenderState(g);
   }

   private boolean in(int[] r, double x, double y) {
      return x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3];
   }

   private HudBox at(double x, double y) {
      HudBox hit = null;
      for (Map.Entry<HudBox, int[]> e : this.rects.entrySet()) {
         if (this.in(e.getValue(), x, y)) {
            hit = e.getKey();
         }
      }
      return hit;
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      HudBox b = this.at(e.x(), e.y());
      if (b != null) {
         int[] r = this.rects.get(b);
         this.drag = b;
         this.gx = e.x() - r[0];
         this.gy = e.y() - r[1];
         return true;
      }
      return super.mouseClicked(e, doubled);
   }

   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      if (this.drag == null) {
         return super.mouseDragged(e, dx, dy);
      }
      HudBox.Pos p = this.drag.p();
      p.x = (float)Math.max(0.0, Math.min(1.0, (e.x() - this.gx) / this.width));
      p.y = (float)Math.max(0.0, Math.min(1.0, (e.y() - this.gy) / this.height));
      return true;
   }

   public boolean mouseReleased(MouseButtonEvent e) {
      if (this.drag != null) {
         this.drag.save.run();
         this.drag = null;
         return true;
      }
      return super.mouseReleased(e);
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      HudBox b = this.at(mx, my);
      if (b != null && v != 0.0) {
         HudBox.Pos p = b.p();
         p.scale = Math.max(0.5F, Math.min(3.0F, Math.round((p.scale + (v > 0 ? 0.1F : -0.1F)) * 10.0F) / 10.0F));
         b.save.run();
      }
      return true;
   }

   public boolean keyPressed(KeyEvent e) {
      if (e.key() == InputConstants.KEY_R) {
         HudBox b = this.at(this.mx, this.my);
         for (HudBox o : HudBox.ALL) {
            if (this.use(o) && (b == null || o == b)) {
               HudBox.Pos p = o.p();
               p.x = -1.0F;
               p.y = -1.0F;
               p.scale = 1.0F;
               o.save.run();
            }
         }
         return true;
      }
      return super.keyPressed(e);
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }
}
