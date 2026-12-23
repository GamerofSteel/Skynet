package net.skynet.slayer;

import net.skynet.gui.Boxes;
import com.mojang.blaze3d.platform.InputConstants;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.UiScale;
import net.skynet.common.Chrome;
import net.skynet.common.Fx;
import net.skynet.common.Prices;
import net.skynet.common.StatsScreen;

/** Trophäenhalle: die besten eigenen Drops als 3D-Modelle auf Podesten, zum Durchblättern und Drehen. */
public class TrophyScreen extends Screen {
   private static final int AC = 0xFFFFD166;
   private static final String[] SRC = {null, "slayer", "dungeons", "diana", "fishing", "mining", "farming", "foraging"};
   private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
   /** so viele Podeste links und rechts */
   private static final int SIDE = 3;

   private final List<Hit> hits = new ArrayList<>();
   private final long opened = System.currentTimeMillis();
   private List<Trophies.Trophy> list = List.of();
   private long loadedAt = 0L;
   private String src;
   private float f = 1.0F;
   private int W;
   private int H;
   private int sel = 0;
   private float pos = -2.5F;
   private long last = System.currentTimeMillis();
   private float spin = 0.0F;
   private float tilt = 0.0F;
   private boolean drag = false;

   public TrophyScreen() {
      super(Component.literal("SkyNet Trophies"));
   }

   @Override
   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, 0xF6080A12);
   }

   private Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r));
   }

   private void load() {
      long now = System.currentTimeMillis();
      if (now - this.loadedAt > 5000L) { // Preise kommen manchmal erst nach dem Öffnen
         this.loadedAt = now;
         this.list = Trophies.collect(this.src);
         this.sel = Math.max(0, Math.min(this.sel, this.list.size() - 1));
      }
   }

   private void pick(String s) {
      this.src = s;
      this.loadedAt = 0L;
      this.sel = 0;
      this.pos = -2.5F;
      this.spin = this.tilt = 0.0F;
   }

   private void go(int i) {
      int n = Math.max(0, Math.min(this.list.size() - 1, i));
      if (n != this.sel) {
         this.sel = n;
         this.spin = this.tilt = 0.0F;
         Fx.sound("ui.button.click", 1.5F, 0.25F);
      }
   }

   private static int color(Trophies.Trophy t, long now) {
      return t.rank() >= 5 ? Theme.gold(now / 600.0) | 0xFF000000 : SkyItems.rankColor(Math.max(1, t.rank())) | 0xFF000000;
   }

   /** Lage eines Podests: x, Boden-y, Größe */
   private float[] spot(float d) {
      float a = Math.abs(d), k = 1.0F / (1.0F + 0.42F * a);
      float x = this.W / 2.0F + Math.signum(d) * (this.W * 0.56F) * (1.0F - (float)Math.pow(0.72, a));
      return new float[]{x, this.floor() - (1.0F - k) * this.H * 0.17F, k};
   }

   private float floor() {
      return this.H * 0.735F;
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      long now = System.currentTimeMillis();
      float dt = Math.min(0.1F, (now - this.last) / 1000.0F);
      this.last = now;
      this.hits.clear();
      this.load();
      this.pos += (this.sel - this.pos) * (1.0F - (float)Math.exp(-7.0F * dt));
      Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - Chrome.ease(this.opened)) * 14.0F);
      Trophies.Trophy cur = this.list.isEmpty() ? null : this.list.get(this.sel);
      this.hall(g, now, cur == null ? AC : color(cur, now));
      if (cur != null) {
         this.podests(g, mx, my, now);
         this.plate(g, cur, now);
      } else {
         RevealScreen.disc(g, this.W / 2.0F, this.H / 2.0F - 30, 26, 0x30FFD166);
         this.center(g, "No trophies here yet", this.H / 2 - 6, 1.6F, 0xFFE8ECF4);
         this.center(g, "Rare drops from slayers, dungeons, Diana, fishing and the skills are put on display here.", this.H / 2 + 16, 1.0F, 0xFF9AA4B8);
      }
      g.nextStratum();
      double worth = 0.0;
      long n = 0L;
      for (Trophies.Trophy t : this.list) {
         worth += t.worth();
         n += t.count();
      }
      Chrome.header(g, this.font, this.W, "stats", Chrome.stack(net.minecraft.world.item.Items.GOLD_INGOT), "Trophies", "Your best drops · on display", AC,
         "Scroll or use the arrow keys, §7drag the item to turn it", new String[][]{{"On display", String.valueOf(this.list.size())}, {"Drops", String.valueOf(n)}, {"Worth", Prices.coins(worth)}},
         mx, my, this.adder());
      int x = 16;
      for (String s : SRC) {
         String t = s == null ? "All" : Trophies.pretty(s);
         int w = this.font.width(t) + 12, y = Chrome.TOP;
         boolean on = s == null ? this.src == null : s.equals(this.src), hov = mx >= x && mx < x + w && my >= y && my < y + 16;
         net.skynet.common.Theme.box(g, x, y, w, 16, on ? RevealScreen.a(AC, 210) : hov ? 0x46FFD166 : 0xFF151C2E, on || hov ? AC : 0xFF2B3555);
         g.text(this.font, t, x + 6, y + 4, on ? 0xFF10141E : 0xFFD8DEEA, false);
         this.adder().add(x, y, w, 16, () -> this.pick(s));
         x += w + 3;
      }
      Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), null,
         List.<Object[]>of(new Object[]{"← Stats", (Runnable)() -> this.minecraft.gui.setScreen(new StatsScreen())}), this::onClose);
      super.extractRenderState(g);
      g.pose().popMatrix();
   }

   private void center(GuiGraphicsExtractor g, String s, int y, float k, int c) {
      g.pose().pushMatrix();
      g.pose().translate(this.W / 2.0F, y);
      g.pose().scale(k, k);
      g.text(this.font, s, -this.font.width(s) / 2, 0, c, true);
      g.pose().popMatrix();
   }

   /** Raum: Rückwand mit Säulen und Bögen, spiegelnder Boden, Staub im Licht */
   private void hall(GuiGraphicsExtractor g, long now, int c) {
      int hor = (int)(this.floor() - this.H * 0.19F);
      g.fillGradient(0, 0, this.W, hor, 0xFF0B0E1A, 0xFF1D2236);
      g.fillGradient(0, hor, this.W, this.H, 0xFF141827, 0xFF07080E);
      RevealScreen.glow2(g, this.W / 2.0F, hor - 40, this.W * 0.42F, this.H * 0.42F, c, 60);
      float shift = this.pos * 26.0F;
      int gap = 124;
      for (int i = -1; i <= this.W / gap + 2; i++) {
         int x = Math.round(i * gap - (shift % gap + gap) % gap);
         Boxes.hold();
         Boxes.add(x + 26, 60, x + gap - 2, hor, 0x28000000, 0x60000000); // Nische
         RevealScreen.ellipse(g, x + 12 + gap / 2.0F, 62, (gap - 28) / 2.0F, 20, 0x24000000);
         Boxes.add(x, 40, x + 24, hor, 0xFF1B2034, 0xFF323A58);
         Boxes.add(x + 3, 40, x + 7, hor, 0x10FFFFFF, 0x26FFFFFF);
         Boxes.add(x + 17, 40, x + 24, hor, 0x30000000, 0x60000000);
         Boxes.add(x - 4, hor - 10, x + 28, hor, 0xFF3A4364);
         Boxes.add(x - 4, hor - 10, x + 28, hor - 9, 0x40FFFFFF);
         Boxes.add(x - 4, hor, x + 28, hor + 26, 0x12A0B0E0); // Spiegelung
         Boxes.release(g);
      }
      for (int i = 0; i < 9; i++) { // Fugen im Boden
         float k = i / 8.0F;
         int y = hor + (int)((this.H - hor) * k * k);
         Boxes.add(0, y, this.W, y + 1, 0x14FFFFFF);
      }
      Boxes.flush(g);
      for (int i = -14; i <= 14; i++) {
         float o = i * 60.0F - shift % 60.0F;
         RevealScreen.line(g, this.W / 2.0F + o, hor, this.W / 2.0F + o * 4.2F, this.H, 1.0F, 0x12FFFFFF);
      }
      // roter Teppich
      float fl = this.floor();
      RevealScreen.poly(g, 0x50A02030, this.W / 2.0F - 70, hor, this.W / 2.0F + 70, hor, this.W / 2.0F + 190, this.H, this.W / 2.0F - 190, this.H);
      RevealScreen.glow2(g, this.W / 2.0F, fl + 8, 190, 40, c, 90);
      for (int i = 0; i < 46; i++) {
         float sp = 9.0F + RevealScreen.rnd(i) * 14.0F;
         float y = hor + 60 - (RevealScreen.rnd(i + 90) * (hor + 20) + now % 3600000L / 1000.0F * sp) % (hor + 20);
         float x = RevealScreen.rnd(i + 40) * this.W + (float)Math.sin(now / 1700.0 + i) * 9.0F;
         float tw = 0.4F + 0.6F * (float)Math.abs(Math.sin(now / 900.0 + i * 1.7));
         Boxes.add((int)x, (int)y, (int)x + 1 + i % 2, (int)y + 1 + i % 2, RevealScreen.a(RevealScreen.mix(c, -1, 0.5F), (int)(110 * tw)));
      }
      Boxes.flush(g);
   }

   private void podests(GuiGraphicsExtractor g, int mx, int my, long now) {
      List<Integer> order = new ArrayList<>();
      int mid = Math.round(this.pos);
      for (int i = mid - SIDE - 1; i <= mid + SIDE + 1; i++) {
         if (i >= 0 && i < this.list.size() && Math.abs(i - this.pos) < SIDE + 0.6F) {
            order.add(i);
         }
      }
      order.sort((a, b) -> Float.compare(Math.abs(b - this.pos), Math.abs(a - this.pos)));
      for (int i : order) {
         float d = i - this.pos;
         float[] p = this.spot(d);
         float near = RevealScreen.clamp(1.0F - Math.abs(d)), fade = RevealScreen.clamp(SIDE + 0.6F - Math.abs(d));
         Trophies.Trophy t = this.list.get(i);
         int c = color(t, now);
         float s = p[2], x = p[0], y = p[1], hw = 46 * s, ph = 44 * s;
         g.nextStratum();
         // Lichtkegel von oben
         int la = (int)((26 + 46 * near) * fade);
         RevealScreen.poly(g, RevealScreen.a(c, la / 3), x - 10 * s, 0, x + 10 * s, 0, x + 62 * s, y - ph, x - 62 * s, y - ph);
         RevealScreen.poly(g, RevealScreen.a(-1, la / 4), x - 5 * s, 0, x + 5 * s, 0, x + 34 * s, y - ph, x - 34 * s, y - ph);
         this.block(g, x, y, hw, ph, s, c, fade, near);
         float size = (68 + 34 * near) * s;
         float cy = y - ph - size * 0.62F - 6 * s + (float)Math.sin(now / 900.0 + i) * 2.5F * s;
         RevealScreen.glow2(g, x, cy, size * 0.95F, size * 0.95F, c, (int)((60 + 60 * near) * fade));
         float yaw = (float)(now / 1500.0 % (Math.PI * 2.0)) + i * 0.7F; // als double: in float bleibt die Uhrzeit minutenlang stehen
         boolean me = i == this.sel;
         Item3D m = Item3D.of(t.id(), t.name());
         if (!m.draw(g, x, cy, size, me ? yaw + this.spin : yaw, 0.18F + (me ? this.tilt : 0.0F), 0.0F, fade, c, 0.25F + 0.35F * near, now)) {
            int is = Math.max(8, Math.round(size * 0.8F));
            ItemTex.draw(g, t.id(), t.name(), Math.round(x) - is / 2, Math.round(cy) - is / 2, is, c);
         }
         if (t.count() > 1L) {
            String n = "×" + t.count();
            g.pose().pushMatrix();
            g.pose().translate(x, y - ph * 0.5F);
            float k = 1.5F * s;
            g.pose().scale(k, k);
            g.text(this.font, n, -this.font.width(n) / 2, -4, RevealScreen.a(RevealScreen.mix(c, -1, 0.5F), (int)(255 * fade)), true);
            g.pose().popMatrix();
         }
         int k = i;
         if (!me) {
            this.adder().add((int)(x - hw), (int)(cy - size / 2), (int)(hw * 2), (int)(y - cy + size / 2), () -> this.go(k));
         }
      }
   }

   /** Podest: dunkler Stein mit Kanten in der Farbe der Seltenheit */
   private void block(GuiGraphicsExtractor g, float x, float y, float hw, float ph, float s, int c, float fade, float near) {
      int al = (int)(255 * fade);
      RevealScreen.ellipse(g, x, y + 2 * s, hw * 1.35F, 9 * s, RevealScreen.a(0xFF000000, (int)(130 * fade)));
      float dy = 9 * s, top = y - ph;
      int x0 = Math.round(x - hw), x1 = Math.round(x + hw), yt = Math.round(top), yb = Math.round(y);
      g.fillGradient(x0, yt, x1, yb, RevealScreen.a(0xFF3A4260, al), RevealScreen.a(0xFF171B2A, al));
      g.fillGradient(x0, yt, Math.round(x0 + 5 * s), yb, RevealScreen.a(-1, (int)(34 * fade)), 0x00FFFFFF);
      g.fillGradient(Math.round(x1 - 8 * s), yt, x1, yb, RevealScreen.a(0xFF000000, (int)(60 * fade)), RevealScreen.a(0xFF000000, (int)(110 * fade)));
      int e = Math.round(5 * s);
      g.fill(x0 - e, Math.round(y - 7 * s), x1 + e, yb + Math.round(3 * s), RevealScreen.a(0xFF242A40, al));
      g.fill(x0 - e, Math.round(y - 7 * s), x1 + e, Math.round(y - 7 * s) + 1, RevealScreen.a(-1, (int)(50 * fade)));
      // Deckplatte, von schräg oben gesehen
      RevealScreen.poly(g, RevealScreen.a(0xFF525C82, al), x - hw * 0.84F, top - dy, x + hw * 0.84F, top - dy, x + hw + e, top, x - hw - e, top);
      RevealScreen.glow2(g, x, top - dy * 0.5F, hw * 0.8F, dy * 0.7F, c, (int)((90 + 90 * near) * fade));
      g.fill(x0 - e, yt, x1 + e, yt + Math.max(2, Math.round(5 * s)), RevealScreen.a(0xFF2C334C, al));
      g.fill(x0 - e, yt, x1 + e, yt + 1, RevealScreen.a(RevealScreen.mix(c, -1, 0.3F), (int)((150 + 105 * near) * fade)));
   }

   private void plate(GuiGraphicsExtractor g, Trophies.Trophy t, long now) {
      g.nextStratum();
      int c = color(t, now), y = (int)this.floor() + 10;
      this.center(g, net.skynet.common.Theme.clean(t.name()), y, 2.0F, RevealScreen.mix(c, -1, 0.25F));
      List<String> l = new ArrayList<>();
      l.add(t.rank() >= 5 ? "§6GOLDEN" : SkyItems.rankName(t.rank()));
      if (t.count() > 1L) {
         l.add("§f" + t.count() + "×");
      }
      if (t.each() > 0.0) {
         l.add("§6" + Prices.coins(t.each()) + (t.count() > 1L ? " each, " + Prices.coins(t.worth()) + " together" : ""));
      }
      l.add("§7" + Trophies.pretty(t.src()) + (t.from().isEmpty() ? "" : " · " + t.from()));
      if (t.last() > 0L) {
         l.add("§7" + (t.count() > 1L ? "last " : "") + DATE.format(Instant.ofEpochMilli(t.last()).atZone(ZoneId.systemDefault())));
      }
      this.center(g, String.join(" §8| ", l), y + 21, 1.0F, 0xFFD8DEEA);
      this.center(g, this.sel + 1 + " / " + this.list.size(), y + 33, 1.0F, 0xFF7C869C);
      if (this.sel > 0) {
         this.arrow(g, "‹", this.W / 2 - 170, y, this.sel - 1);
      }
      if (this.sel < this.list.size() - 1) {
         this.arrow(g, "›", this.W / 2 + 160, y, this.sel + 1);
      }
   }

   private void arrow(GuiGraphicsExtractor g, String s, int x, int y, int to) {
      g.pose().pushMatrix();
      g.pose().translate(x, y - 4);
      g.pose().scale(3.0F, 3.0F);
      g.text(this.font, s, 0, 0, 0xFFD8DEEA, true);
      g.pose().popMatrix();
      this.adder().add(x - 8, y - 4, 28, 28, () -> this.go(to));
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent re, boolean doubled) {
      double mx = re.x() * this.f, my = re.y() * this.f;
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }
      this.drag = Math.abs(mx - this.W / 2.0) < 90 && my > Chrome.TOP + 20 && my < this.floor();
      return this.drag || super.mouseClicked(re, doubled);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      if (this.drag) {
         this.spin += (float)(dx * this.f) * 0.02F;
         this.tilt = Math.max(-1.2F, Math.min(1.2F, this.tilt + (float)(dy * this.f) * 0.015F));
         return true;
      }
      return super.mouseDragged(e, dx, dy);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent e) {
      this.drag = false;
      return super.mouseReleased(e);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.go(this.sel - (int)Math.signum(v != 0.0 ? v : -h));
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent e) {
      if (e.key() == InputConstants.KEY_LEFT || e.key() == InputConstants.KEY_RIGHT) {
         this.go(this.sel + (e.key() == InputConstants.KEY_LEFT ? -1 : 1));
         return true;
      }
      return super.keyPressed(e);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
