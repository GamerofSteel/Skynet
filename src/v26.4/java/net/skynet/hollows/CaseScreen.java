package net.skynet.hollows;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.skynet.common.SpinHooks;

public class CaseScreen extends Screen {
   private static final int CARDS = 50;
   private static final int WIN = 40;
   private static final int SPACING = 104;
   private static final int CARD_W = 98;
   private static final int CARD_H = 86;
   private static final int OVERSHOOT = 14;
   private static final long INTRO = 950L;
   private static final long SETTLE = 380L;
   private static final int CASE_COL = -5635926;
   private final String[] items = new String[50];
   private final String winner;
   private final int randomOffset;
   private final int glow;
   private final long durationMs;
   private long start;
   private final long seed = ThreadLocalRandom.current().nextLong();
   private int lastTick = -1;
   private long finishedAt = -1L;
   private long tickFlashAt = 0L;
   private boolean playedWin = false;
   private boolean closing = false;
   private boolean playedOpen = false;
   private boolean songStarted = false;

   public CaseScreen(String winner) {
      super(Component.literal("Crystal Nucleus Case"));
      ThreadLocalRandom r = ThreadLocalRandom.current();
      this.winner = winner;

      for (int i = 0; i < 50; i++) {
         this.items[i] = NucleusLoot.roll(NucleusLoot.REEL, NucleusLoot.REEL_TOTAL, r);
      }

      this.sprinkleJackpots(r);
      this.items[40] = winner;
      if (r.nextInt(100) < Config.D.teaseChance) {
         this.items[r.nextInt(4) == 0 ? 39 : 41] = this.pickTease(r);
      }

      this.randomOffset = r.nextInt(-36, 37);
      this.durationMs = Math.max(3, Math.min(15, Config.D.spinSec)) * 1000L;
      this.start = System.nanoTime();
      this.glow = NucleusLoot.glowLevel(winner);
   }

   @Override
   protected void init() {
      super.init();
      if (!this.songStarted) {
         this.songStarted = true;
         SpinHooks.start("hollows");
      }
   }

   @Override
   public void removed() {
      super.removed();
      if (this.songStarted) {
         SpinHooks.end();
      }
   }

   private String pickTease(ThreadLocalRandom r) {
      int total = 0;

      for (Entry<String, Integer> e : NucleusLoot.TEASE.entrySet()) {
         if (!e.getKey().equals(this.winner)) {
            total += e.getValue();
         }
      }

      int x = r.nextInt(Math.max(1, total));

      for (Entry<String, Integer> e : NucleusLoot.TEASE.entrySet()) {
         if (!e.getKey().equals(this.winner)) {
            x -= e.getValue();
            if (x < 0) {
               return e.getKey();
            }
         }
      }

      return "DIVAN_ALLOY";
   }

   private void sprinkleJackpots(ThreadLocalRandom r) {
      List<Integer> idx = new ArrayList<>();

      for (int i = 6; i < 34; i++) {
         idx.add(i);
      }

      Collections.shuffle(idx, new Random(r.nextLong()));
      int n = 2 + r.nextInt(3);

      for (int i = 0; i < n; i++) {
         this.items[idx.get(i)] = this.pickTease(r);
      }
   }

   private static float easeOut(float t) {
      return 1.0F - (float)Math.pow(1.0F - t, 4.2);
   }

   private static float easeOutBack(float t) {
      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      return 1.0F + c3 * (float)Math.pow(t - 1.0F, 3.0) + c1 * (float)Math.pow(t - 1.0F, 2.0);
   }

   private static long now() {
      return System.currentTimeMillis();
   }

   private long elapsed() {
      return Math.max(0L, (System.nanoTime() - this.start) / 1000000L);
   }

   private static void sound(SoundEvent s, float pitch, float vol) {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(s), pitch, vol));
   }

   private static int hue(double h) {
      h = (h % 1.0 + 1.0) % 1.0 * 6.0;
      int i = (int)h;
      double f = h - i;
      int q = (int)(255.0 * (1.0 - f));
      int u = (int)(255.0 * f);
      int[][] c = new int[][]{{255, u, 0}, {q, 255, 0}, {0, 255, u}, {0, q, 255}, {u, 0, 255}, {255, 0, q}};
      int[] v = c[Math.min(5, i)];
      return 0xFF000000 | v[0] << 16 | v[1] << 8 | v[2];
   }

   private static int stars(String id) {
      int g = NucleusLoot.glowLevel(id);
      return Math.max(1, Math.min(5, Math.max(SkyItems.rarityRank(id), g + 1)));
   }

   /** Takt-Sounds: jeder Schlag genau einmal, egal wie viele Bilder pro Sekunde laufen. */
   private final long[] beats = new long[]{0L, 0L, 2L};

   private boolean beat(int i, long n) {
      if (n <= this.beats[i]) {
         return false;
      }
      this.beats[i] = n;
      return true;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      long el = this.elapsed();
      if (this.finishedAt < 0L && el < 950L + this.durationMs) {
         this.start = this.start - (950L + this.durationMs - el) * 1000000L;
         this.playedOpen = true;
         return true;
      } else {
         return super.mouseClicked(e, doubled);
      }
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      int w = g.guiWidth();
      int h = g.guiHeight();
      long el = this.elapsed();
      int col = this.glow >= 3 ? hue(now() / 900.0) : SkyItems.rarityColor(this.winner);
      float fadeIn = Math.min(1.0F, (float)el / 250.0F);
      g.fill(0, 0, w, h, Theme.alpha(-16777216, (int)(160.0F * fadeIn)));
      g.fillGradient(0, 0, w, h / 2, Theme.alpha(-5635926, (int)(56.0F * fadeIn)), Theme.alpha(-5635926, 0));
      g.fillGradient(0, h / 2, w, h, Theme.alpha(-16777216, 0), Theme.alpha(-10696449, (int)(24.0F * fadeIn)));
      Theme.bigCentered(g, this.font, "CRYSTAL NUCLEUS", w / 2, 20, 2.0F, -5635926);
      Theme.bigCentered(g, this.font, Theme.tr("LOOT BUNDLE", "LOOT BUNDLE"), w / 2, 40, 1.2F, -5796870);
      if (el < 950L) {
         this.intro(g, w, h, el);
         super.extractRenderState(g);
      } else {
         if (!this.playedOpen) {
            this.playedOpen = true;
            sound(SoundEvents.ENDER_CHEST_OPEN, 1.2F, 1.0F);
         }

         long sms = el - 950L;
         float t = Math.max(0.0F, Math.min(1.0F, (float)sms / (float)this.durationMs));
         float target = 4160 + this.randomOffset;
         boolean done = t >= 1.0F;
         if (done && this.finishedAt < 0L) {
            this.finishedAt = now();
         }

         long since = this.finishedAt < 0L ? 0L : now() - this.finishedAt;
         float pos = !done ? easeOut(t) * (target + 14.0F) : target + 14.0F * (1.0F - easeOutBack(Math.min(1.0F, (float)since / 380.0F)));
         boolean settled = done && since >= 380L;
         long rs = settled ? since - 380L : 0L;
         float speed = done ? 0.0F : (float)(4.2 * Math.pow(1.0F - t, 3.2));
         int idx = (int)((pos + 49.0F) / 104.0F);
         if (idx > this.lastTick && !done) {
            this.lastTick = idx;
            this.tickFlashAt = now();
            sound(
               SoundEvents.UI_BUTTON_CLICK.value(), 1.6F + 0.6F * (1.0F - Math.min(1.0F, speed / 2.0F)), 0.35F + 0.4F * (1.0F - Math.min(1.0F, speed / 2.0F))
            );
         }

         int sx = 0;
         int sy = 0;
         if (settled && this.glow >= 2 && rs < 450L) {
            float a = (this.glow >= 3 ? 8.0F : 4.0F) * (1.0F - (float)rs / 450.0F);
            sx = (int)(Math.sin(rs * 0.12) * a);
            sy = (int)(Math.cos(rs * 0.15) * a * 0.6F);
         }

         float slideIn = Math.min(1.0F, (float)sms / 260.0F);
         int slideX = (int)((1.0F - easeOut(slideIn)) * w * 0.6F);
         int reelY = h / 2 - 43 + 8 + sy;
         float baseX = w / 2.0F - 49.0F - pos + sx + slideX;
         g.fill(0, reelY - 10, w, reelY + 86 + 10, 1610612736);
         g.fill(0, reelY - 11, w, reelY - 10, Theme.alpha(-5635926, 128));
         g.fill(0, reelY + 86 + 10, w, reelY + 86 + 11, Theme.alpha(-5635926, 128));
         int wcx = (int)(baseX + 4160.0F + 49.0F);
         int wcy = reelY + 43;
         if (settled && this.glow >= 1) {
            this.rays(g, wcx, wcy, Math.min(1.0F, (float)rs / 500.0F), col, this.glow);
         }

         for (int i = 0; i < 50; i++) {
            float x = baseX + i * 104;
            if (!(x < -104.0F) && !(x > w + 104) && (!settled || i != 40)) {
               this.card(g, this.items[i], (int)x, reelY, settled ? 85 : 255, speed);
            }
         }

         if (speed > 0.4F) {
            this.streaks(g, w, reelY, speed);
         }

         vignette(g, w, reelY);
         float fl = Math.max(0.0F, 1.0F - (float)(now() - this.tickFlashAt) / 120.0F);
         int mc = settled ? col : Theme.alpha(-18905, 192 + (int)(63.0F * fl));
         int cx = w / 2 + sx;
         g.fill(cx - 1, reelY - 8, cx + 1, reelY + 86 + 8, Theme.alpha(mc, settled ? 96 : 176));
         if (fl > 0.0F) {
            g.fill(cx - 3, reelY - 8, cx + 3, reelY + 86 + 8, Theme.alpha(-10390, (int)(64.0F * fl)));
         }

         tri(g, cx, reelY - 9, 7, true, mc);
         tri(g, cx, reelY + 86 + 9, 7, false, mc);
         if (settled) {
            this.winnerCard(g, wcx, wcy, rs, col);
            if (!this.playedWin) {
               this.playedWin = true;
               this.winSounds();
            }

            if (this.glow >= 3 && rs > 400L && rs < 2400L && this.beat(0, rs / 400L)) {
               sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F + (float)(rs / 400L) * 0.15F, 0.8F);
            }

            if (this.glow >= 3 && rs > 300L && rs < 2600L && this.beat(1, rs / 550L)) {
               sound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.9F + (float)(rs / 550L) * 0.1F, 0.6F);
            }

            if (this.glow >= 2) {
               this.burst(g, wcx, wcy, rs, col, this.glow);
            }

            if (this.glow >= 3) {
               this.confetti(g, w, h, rs);
            }

            this.reveal(g, w, reelY, rs, col);
            int ac = Config.D.autoCloseSec;
            if (ac > 0 && !this.closing && rs > ac * 1000L) {
               this.closing = true;
               Minecraft.getInstance().execute(this::onClose);
            }

            if (this.glow >= 2 && rs < 300L) {
               g.fill(0, 0, w, h, Theme.alpha(col, (int)((this.glow >= 3 ? 176 : 112) * (1.0F - (float)rs / 300.0F))));
            }

            if (this.glow >= 3) {
               this.frame(g, w, h);
            }
         } else if (!done) {
            String sk = Theme.tr("Klick = überspringen", "Click to skip");
            g.text(this.font, sk, w / 2 - this.font.width(sk) / 2, reelY + 86 + 24, -2136298838, false);
         }

         super.extractRenderState(g);
      }
   }

   private void intro(GuiGraphicsExtractor g, int w, int h, long el) {
      float drop = Math.min(1.0F, (float)el / 380.0F);
      float y = h / 2.0F - 40.0F - (1.0F - easeOutBack(drop)) * 120.0F;
      float shake = el > 380L ? (float)(el - 380L) / 520.0F : 0.0F;
      int dx = (int)(Math.sin(el * 0.09) * 6.0 * shake * shake);
      float burst = el > 820L ? (float)(el - 820L) / 130.0F : 0.0F;
      float s = 1.0F + burst * 0.5F;
      int bw = (int)(90.0F * s);
      int bh = (int)(70.0F * s);
      int x0 = w / 2 - bw / 2 + dx;
      int y0 = (int)y - bh / 2 + 40;
      int a = (int)(255.0F * (1.0F - burst));

      for (int k = 8; k >= 1; k--) {
         g.fill(x0 - k, y0 - k, x0 + bw + k, y0 + bh + k, Theme.alpha(-5635926, (int)(16 * (9 - k) / 8.0F * (0.4F + shake))));
      }

      Theme.box(g, x0, y0, bw, bh, Theme.alpha(-15393746, a), Theme.alpha(-5635926, a));
      g.fill(x0 + 2, y0 + bh / 3, x0 + bw - 2, y0 + bh / 3 + 3, Theme.alpha(-18905, a));
      g.fill(x0 + bw / 2 - 5, y0 + bh / 3 - 3, x0 + bw / 2 + 5, y0 + bh / 3 + 8, Theme.alpha(-10390, a));
      if (a > 40) {
         WebIcons.draw(g, "JADE_CRYSTAL", x0 + bw / 2 - 16, y0 + bh / 3 + 12, 32, -5635926);
      }

      String q = Theme.tr("Öffne Loot Bundle…", "Opening loot bundle…");
      g.text(this.font, q, w / 2 - this.font.width(q) / 2, y0 + bh + 14, Theme.alpha(16777215, Math.max(0, a - 40)), true);
      if (burst > 0.0F) {
         g.fill(0, 0, w, h, Theme.alpha(-1, (int)(144.0F * burst)));
      }

      if (el > 380L && this.beat(2, el / 140L)) {
         sound(SoundEvents.UI_BUTTON_CLICK.value(), 0.7F + shake * 0.8F, 0.4F);
      }
   }

   private void card(GuiGraphicsExtractor g, String id, int x, int y, int a, float speed) {
      int rc = SkyItems.rarityColor(id);
      Theme.box(g, x, y, 98, 86, Theme.alpha(-15460314, (int)(232 * a / 255.0F)), Theme.alpha(rc, (int)(144 * a / 255.0F)));
      g.fillGradient(x + 1, y + 86 - 34, x + 98 - 1, y + 86 - 4, Theme.alpha(rc, 0), Theme.alpha(rc, (int)(112 * a / 255.0F)));
      g.fill(x + 2, y + 86 - 4, x + 98 - 2, y + 86 - 1, Theme.alpha(rc, a));
      WebIcons.draw(g, id, x + 49 - 24, y + 6, 48, rc);
      String st = "★".repeat(stars(id));
      g.text(this.font, st, x + 98 - 5 - this.font.width(st), y + 4, Theme.alpha(rc, a), false);
      if (speed < 1.2F) {
         String n = Theme.fit(this.font, SkyItems.nameOf(id), 120);
         g.pose().pushMatrix();
         g.pose().translate(x + 49.0F, y + 86 - 15);
         g.pose().scale(0.75F, 0.75F);
         g.text(this.font, n, -this.font.width(n) / 2, 0, Theme.alpha(16777215, (int)(a * (1.0F - speed / 1.2F))), true);
         g.pose().popMatrix();
      }

      if (a < 255) {
         g.fill(x, y, x + 98, y + 86, Theme.alpha(-16777216, (255 - a) * 2 / 3));
      }
   }

   private void winnerCard(GuiGraphicsExtractor g, int cx, int cy, long rs, int col) {
      float pop = easeOutBack(Math.min(1.0F, (float)rs / 420.0F));
      float s = 1.0F + 0.32F * pop;
      float lift = -10.0F * pop;
      g.pose().pushMatrix();
      g.pose().translate(cx, cy + lift);
      g.pose().scale(s, s);
      int x = -49;
      int y = -43;
      float pu = (float)(0.5 + 0.5 * Math.sin(now() / 180.0));

      for (int k = 7; k >= 1; k--) {
         g.fill(x - k, y - k, x + 98 + k, y + 86 + k, Theme.alpha(col, (int)((20.0F + 34.0F * pu) * (8 - k) / 7.0F * (this.glow >= 2 ? 1.6F : 1.0F))));
      }

      int rc = SkyItems.rarityColor(this.winner);
      Theme.box(g, x, y, 98, 86, -267118554, col);
      g.fillGradient(x + 1, y + 86 - 40, x + 98 - 1, y + 86 - 4, Theme.alpha(rc, 0), Theme.alpha(rc, 144));
      g.fill(x + 2, y + 86 - 4, x + 98 - 2, y + 86 - 1, col);
      float spin = Math.min(1.0F, (float)rs / 700.0F);
      float sxItem = (float)Math.cos(easeOut(spin) * Math.PI * 2.0);
      float bob = spin >= 1.0F ? (float)Math.sin((rs - 700L) / 260.0) * 2.5F : 0.0F;
      g.pose().pushMatrix();
      g.pose().translate(0.0F, y + 6 + 24 + bob);
      g.pose().scale(Math.max(0.06F, Math.abs(sxItem)), 1.0F);
      WebIcons.draw(g, this.winner, -24, -24, 48, rc);
      g.pose().popMatrix();
      String st = "★".repeat(stars(this.winner));
      g.text(this.font, st, x + 98 - 5 - this.font.width(st), y + 4, col, false);
      String n = Theme.fit(this.font, SkyItems.nameOf(this.winner), 120);
      g.pose().pushMatrix();
      g.pose().translate(0.0F, y + 86 - 15);
      g.pose().scale(0.75F, 0.75F);
      g.text(this.font, n, -this.font.width(n) / 2, 0, -1, true);
      g.pose().popMatrix();
      g.pose().popMatrix();
      int gw = (int)(98.0F * s);
      int gh = (int)(86.0F * s);
      int gx = cx - gw / 2;
      int gy = (int)(cy + lift) - gh / 2;
      long ph = rs % 1600L;
      if (ph < 600L) {
         g.enableScissor(gx, gy, gx + gw, gy + gh);
         int sxp = gx - 30 + (int)((float)((gw + 60) * ph) / 600.0F);

         for (int i = 0; i < gh; i += 2) {
            int off = (gh - i) / 3;
            g.fill(sxp + off, gy + i, sxp + off + 10, gy + i + 2, 1358954495);
            g.fill(sxp + off + 3, gy + i, sxp + off + 6, gy + i + 2, 1895825407);
         }

         g.disableScissor();
      }
   }

   private void reveal(GuiGraphicsExtractor g, int w, int reelY, long rs, int col) {
      String name = SkyItems.nameOf(this.winner);
      float in = easeOutBack(Math.min(1.0F, (float)rs / 450.0F));
      int ny = reelY - 52 - (int)((1.0F - in) * 20.0F);
      float s = Math.max(0.01F, 2.2F * in);
      if (this.glow >= 2) {
         s *= 1.0F + 0.05F * (float)Math.sin(now() / 120.0);
      }

      s = Math.min(s, (w - 20.0F) / Math.max(1, this.font.width(name)));
      Theme.bigCentered(g, this.font, name, w / 2, ny, s, col);
      if (this.glow >= 1) {
         String b = this.glow >= 3 ? "★ JACKPOT ★" : (this.glow >= 2 ? Theme.tr("✦ SELTEN! ✦", "✦ RARE! ✦") : Theme.tr("✦ Gutes Item ✦", "✦ Nice item ✦"));
         float bs = 1.3F + (this.glow >= 2 ? 0.12F * (float)Math.sin(now() / 140.0) : 0.0F);
         Theme.bigCentered(g, this.font, b, w / 2, ny - 18, bs * in, this.glow >= 3 ? hue(now() / 600.0) : col);
      }

      int ly = reelY + 86 + 34;
      if (rs > 300L) {
         String ch = "§7"
            + String.format(Locale.ROOT, "%.4f%%", NucleusLoot.weightOf(this.winner) * 100.0 / NucleusLoot.TOTAL)
            + Theme.tr(" Chance pro Roll", " chance per roll");
         g.text(this.font, ch, w / 2 - this.font.width(ch) / 2, ly, -1, true);
         ly += 11;
      }

      String esc = Theme.tr("ESC zum Schließen", "Press ESC to close");
      g.text(this.font, esc, w / 2 - this.font.width(esc) / 2, ly + 4, -7829368, true);
   }

   private void winSounds() {
      sound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.0F);
      if (this.glow >= 1) {
         sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.0F);
      }

      if (this.glow >= 2) {
         sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE.value(), 1.0F, 0.8F);
         sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 2.0F, 1.0F);
      }

      if (this.glow >= 3) {
         sound(SoundEvents.TOTEM_USE, 1.1F, 0.7F);
         sound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F, 1.0F);
      }
   }

   private static void tri(GuiGraphicsExtractor g, int cx, int y, int r, boolean down, int c) {
      for (int i = 0; i < r; i++) {
         int yy = down ? y - r + i : y + r - i - 1;
         g.fill(cx - (r - i), yy, cx + (r - i) + 1, yy + 1, c);
      }
   }

   private void streaks(GuiGraphicsExtractor g, int w, int reelY, float speed) {
      Random r = new Random(now() / 40L ^ this.seed);
      int n = (int)(6.0F + speed * 6.0F);

      for (int k = 0; k < n; k++) {
         int y = reelY + r.nextInt(86);
         int len = (int)(40.0F + r.nextInt(120) * Math.min(1.0F, speed / 2.0F));
         int x = r.nextInt(Math.max(1, w));
         g.fill(x, y, x + len, y + 1, Theme.alpha(16777215, (int)(Math.min(1.0F, speed / 3.0F) * 64.0F)));
      }
   }

   private static void vignette(GuiGraphicsExtractor g, int w, int reelY) {
      int strips = 14;
      int sw = Math.max(4, w / 5 / strips);

      for (int i = 0; i < strips; i++) {
         int a = (int)(192.0F * (1.0F - (float)i / strips));
         g.fill(i * sw, reelY - 10, (i + 1) * sw, reelY + 86 + 10, Theme.alpha(-16777216, a / 3));
         g.fill(w - (i + 1) * sw, reelY - 10, w - i * sw, reelY + 86 + 10, Theme.alpha(-16777216, a / 3));
      }
   }

   private void rays(GuiGraphicsExtractor g, int cx, int cy, float grow, int col, int lvl) {
      int n = lvl >= 3 ? 20 : (lvl >= 2 ? 14 : 8);
      int len = (int)((lvl >= 3 ? 230 : (lvl >= 2 ? 170 : 110)) * grow);
      g.pose().pushMatrix();
      g.pose().translate(cx, cy);
      g.pose().rotate((float)(now() / 2200.0));

      for (int k = 0; k < n; k++) {
         g.pose().pushMatrix();
         g.pose().rotate((float)(k * Math.PI * 2.0 / n));
         int segs = 8;

         for (int j = 0; j < segs; j++) {
            int x0 = 40 + j * len / segs;
            int x1 = 40 + (j + 1) * len / segs;
            int hw = 1 + j * (k % 2 == 0 ? 3 : 1);
            g.fill(x0, -hw, x1, hw, Theme.alpha(lvl >= 3 ? hue((double)k / n + now() / 3000.0) : col, (int)((float)(48 * (segs - j)) / segs)));
         }

         g.pose().popMatrix();
      }

      g.pose().popMatrix();
   }

   private void burst(GuiGraphicsExtractor g, int cx, int cy, long since, int col, int lvl) {
      if (since <= 2200L) {
         float s = (float)since / 1000.0F;
         Random r = new Random(this.seed);
         int n = lvl >= 3 ? 140 : 70;

         for (int k = 0; k < n; k++) {
            double ang = r.nextDouble() * Math.PI * 2.0;
            double v = 80.0 + r.nextDouble() * (lvl >= 3 ? 280 : 180);
            float life = 1.0F + r.nextFloat();
            int c = lvl >= 3 ? hue(r.nextDouble()) : (r.nextInt(3) == 0 ? -1 : col);
            int size = 1 + r.nextInt(3);
            if (!(s > life)) {
               int px = (int)(cx + Math.cos(ang) * v * s);
               int py = (int)(cy + Math.sin(ang) * v * s * 0.8 + 120.0F * s * s);
               g.fill(px, py, px + size, py + size, Theme.alpha(c, (int)(255.0F * (1.0F - s / life))));
            }
         }
      }
   }

   private void confetti(GuiGraphicsExtractor g, int w, int h, long since) {
      Random r = new Random(this.seed ^ 77L);

      for (int k = 0; k < 90; k++) {
         float x0 = r.nextFloat() * w;
         float sp = 40.0F + r.nextFloat() * 90.0F;
         float ph = r.nextFloat() * 3.0F;
         float y = ((float)since / 1000.0F * sp + ph * h) % (h + 20) - 10.0F;
         float x = x0 + (float)Math.sin(since / 400.0 + ph * 5.0F) * 14.0F;
         int c = hue(r.nextDouble() + since / 4000.0);
         g.fill((int)x, (int)y, (int)x + 2 + k % 2, (int)y + 3, Theme.alpha(c, 224));
      }
   }

   private void frame(GuiGraphicsExtractor g, int w, int h) {
      float pu = (float)(0.5 + 0.5 * Math.sin(now() / 200.0));

      for (int k = 0; k < 6; k++) {
         int a = (int)((96.0F + 96.0F * pu) * (6 - k) / 6.0F);
         int c = Theme.alpha(hue(now() / 1500.0 + k * 0.05), a);
         g.fill(k, k, w - k, k + 1, c);
         g.fill(k, h - k - 1, w - k, h - k, c);
         g.fill(k, k, k + 1, h - k, c);
         g.fill(w - k - 1, k, w - k, h - k, c);
      }
   }
}
