package net.skynet.dungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.UiScale;
import net.skynet.slayer.ItemTex;
import net.skynet.slayer.SkyItems;

/** Dungeon-Drops je Floor (J → Drops). Zählt eingesammelte RNG-Drops; − / + zum Nachtragen. */
public class DropsScreen extends Screen {
   private static int sel = -1;
   private final Screen parent;
   private final List<DropsScreen.Hit> hits = new ArrayList<>();
   private float f = 1.0F;
   private int W;
   private int H;
   private double scroll = 0.0;
   private int maxScroll = 0;

   public DropsScreen(Screen parent) {
      super(Component.literal("SkyNet Dungeon Drops"));
      this.parent = parent;
      if (sel < 0) {
         String fl = Gamble.floorNow();
         sel = fl.length() < 2 ? 6 : (fl.startsWith("M") ? 7 : 0) + Math.max(1, Math.min(7, fl.charAt(1) - '0')) - 1;
      }
   }

   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 700, 430);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, -184088305);
      g.fillGradient(0, 0, this.width, 80, Theme.alpha(-1750963, 30), Theme.alpha(-1750963, 0));
   }

   private boolean over(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private int pill(GuiGraphicsExtractor g, int x, int y, String label, boolean on, int accent, int mx, int my, Runnable r) {
      int w = this.font.width(label) + 16;
      boolean hov = this.over(mx, my, x, y, w, 18);
      if (on) {
         Theme.round(g, x, y, w, 18, accent);
      } else {
         Theme.box(g, x, y, w, 18, hov ? -14735552 : -15393746, -13945515);
      }

      g.text(this.font, label, x + 8, y + 5, on ? -16316145 : (hov ? -1446409 : -7892824), false);
      this.hits.add(new DropsScreen.Hit(x, y, w, 18, r));
      return w;
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      g.pose().pushMatrix();
      g.pose().scale(1.0F / this.f, 1.0F / this.f);
      Theme.round(g, 16, 14, 22, 22, -1750963);
      g.centeredText(this.font, "☠", 27, 21, -16316145);
      Theme.big(g, this.font, "Dungeon", 46, 13, 1.5F, -18905);
      Theme.big(g, this.font, "Drops", 46 + (int)(this.font.width("Dungeon ") * 1.5F), 13, 1.5F, -1446409);
      g.text(this.font, Theme.tr("Eingesammelte RNG-Drops je Floor", "Collected RNG drops per floor"), 46, 28, -10656384, false);
      int px0 = this.W - 16 - this.font.width("✕") - 16;
      this.pill(g, px0, 14, "✕", false, 0, mx, my, this::onClose);
      String back = Theme.tr("← Zurück", "← Back");
      this.pill(g, px0 - 8 - this.font.width(back) - 16, 14, back, false, 0, mx, my, () -> this.minecraft.gui.setScreen(this.parent));
      int side = 16;
      int tx = side;
      int ty = 46;

      for (int i = 0; i < 14; i++) {
         boolean m = i >= 7;
         int fl = i % 7 + 1;
         String lbl = (m ? "M" : "F") + fl;
         int w = this.font.width(lbl) + 16;
         if (tx + w > this.W - side) {
            tx = side;
            ty += 22;
         }

         int idx = i;
         tx += this.pill(g, tx, ty, lbl, sel == i, m ? -43691 : Gamble.COLOR[fl], mx, my, () -> {
            sel = idx;
            this.scroll = 0.0;
         }) + (i == 6 ? 12 : 4);
      }

      boolean master = sel >= 7;
      int floor = sel % 7 + 1;
      String fk = (master ? "M" : "F") + floor;
      int accent = master ? -43691 : Gamble.COLOR[floor];
      int top = ty + 28;
      int h = this.H - top - 16;
      int x0 = side;
      int w = this.W - side * 2;
      g.fill(x0 + 3, top + h, x0 + w - 3, top + h + 2, 805306368);
      Theme.box(g, x0, top, w, h, -15789022, -14735552);
      g.fillGradient(x0 + 2, top + 2, x0 + w - 2, top + 40, Theme.alpha(accent, 28), Theme.alpha(accent, 0));
      g.fill(x0 + 3, top + 1, x0 + w - 3, top + 2, Theme.alpha(accent, 204));
      ItemTex.draw(g, Gamble.ICON[floor], null, x0 + 10, top + 6, 16, accent);
      String head = (master ? "Master Mode " : "Floor ") + floor + " · " + Gamble.BOSS[floor];
      g.text(this.font, head.toUpperCase(Locale.ROOT), x0 + 30, top + 10, accent, true);
      String sum = Gamble.total(fk) + " Drops";
      g.text(this.font, sum, x0 + w - 12 - this.font.width(sum), top + 10, -7892824, false);
      int cx0 = x0 + 12;
      int iw = w - 24;
      int ctop = top + 30;
      int bottom = top + h - 20;
      List<Gamble.Loot> list = Gamble.table(floor, master);
      int nameW = 0;
      for (Gamble.Loot l : list) {
         nameW = Math.max(nameW, this.font.width(l.name()));
      }

      // Zelle so breit, dass der längste Name ganz passt.
      int cellW = Math.max(150, 25 + nameW + 8 + this.font.width("x999") + 6 + 28 + 4);
      int cellH = 22;
      int cols = Math.max(1, (iw + 6) / (cellW + 6));
      cellW = Math.max(cellW, (iw - (cols - 1) * 6) / cols);
      g.enableScissor(cx0, ctop, cx0 + iw, bottom);
      int y = ctop - (int)this.scroll;
      int hitStart = this.hits.size();

      for (int i = 0; i < list.size(); i++) {
         Gamble.Loot di = list.get(i);
         int cx = cx0 + i % cols * (cellW + 6);
         int cy = y + i / cols * (cellH + 4);
         int n = Gamble.count(fk, di.name());
         int rc = SkyItems.rankColor(di.rank());
         Theme.round(g, cx, cy, cellW, cellH, Theme.alpha(rc, n > 0 ? 34 : 12));
         g.fill(cx, cy + 1, cx + 2, cy + cellH - 1, Theme.alpha(rc, n > 0 ? 255 : 96));
         ItemTex.draw(g, di.id(), di.name(), cx + 5, cy + 3, 16, rc);
         String cnt = "x" + n;
         int btn = 13;
         int bx = cx + cellW - 4 - btn * 2 - 2;
         g.text(this.font, cnt, bx - 6 - this.font.width(cnt), cy + 7, n > 0 ? -1446409 : -10656384, false);
         g.text(this.font, Theme.fit(this.font, di.name(), bx - 12 - this.font.width(cnt) - (cx + 25)), cx + 25, cy + 7, n > 0 ? rc : Theme.alpha(rc, 144), false);
         boolean visible = cy + cellH > ctop && cy < bottom;

         for (int k = 0; k < 2; k++) {
            int bxx = bx + k * (btn + 2);
            int byy = cy + (cellH - btn) / 2;
            boolean hov = visible && this.over(mx, my, bxx, byy, btn, btn);
            Theme.box(g, bxx, byy, btn, btn, hov ? -14735552 : -15393746, -13945515);
            g.centeredText(this.font, k == 0 ? "−" : "+", bxx + btn / 2 + 1, byy + 3, hov ? -1446409 : -7892824);
            if (visible) {
               int dlt = k == 0 ? -1 : 1;
               this.hits.add(new DropsScreen.Hit(bxx, byy, btn, btn, () -> Gamble.adjust(fk, di.name(), dlt)));
            }
         }
      }

      y += (list.size() + cols - 1) / cols * (cellH + 4);
      g.disableScissor();

      for (int i = this.hits.size() - 1; i >= hitStart; i--) {
         DropsScreen.Hit ht = this.hits.get(i);
         if (ht.y() + ht.h() <= ctop || ht.y() >= bottom) {
            this.hits.remove(i);
         }
      }

      this.maxScroll = Math.max(0, y + (int)this.scroll - bottom);
      if (this.scroll > this.maxScroll) {
         this.scroll = this.maxScroll;
      }

      int lx = cx0;
      for (int r = 1; r <= 5; r++) {
         String t = Gamble.RANK_NAME[r];
         g.text(this.font, t, lx, top + h - 14, SkyItems.rankColor(r), false);
         lx += this.font.width(t) + 10;
      }

      String hint = Theme.tr("− / + = Drops von vor der Mod nachtragen", "− / + = add drops from before the mod");
      g.text(this.font, Theme.fit(this.font, hint, cx0 + iw - lx - 4), cx0 + iw - Math.min(this.font.width(hint), cx0 + iw - lx - 4), top + h - 14, -10656384, false);
      g.pose().popMatrix();
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      double mx = e.x() * this.f;
      double my = e.y() * this.f;

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         DropsScreen.Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }

      return super.mouseClicked(e, doubled);
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.scroll = Math.max(0.0, Math.min(this.maxScroll, this.scroll - v * 30.0));
      return true;
   }

   public void onClose() {
      Config.save();
      Minecraft.getInstance().gui.setScreen(null);
   }

   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
