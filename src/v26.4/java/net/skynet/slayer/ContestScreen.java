package net.skynet.slayer;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.skynet.common.WebIcons;

/**
 * Weekly Slayer Contest: Kristall-Ansicht mit animiertem Siegertreppchen (Strahlen, Konfetti, Krone), eigener Platz-Karte,
 * Rangliste mit Balken, Tier-Chips und „+Punkte“-Blitz bei neuen Kills. Live-Werte für sich selbst und die Top 10.
 */
public class ContestScreen extends Screen {
   private static final int GOLD = 0xFFFFD86B;
   private static final int SILVER = 0xFFD6DEE8;
   private static final int BRONZE = 0xFFD08A52;
   private static final int TEXT = 0xFFEEE6FF;
   private static final int DIM = 0xFF9A8CB8;
   private static final int ACCENT = 0xFFC08CFF;
   private static final int GREEN = 0xFF6BFF9E;
   private static final int[] MEDAL = {GOLD, SILVER, BRONZE};
   /** Tier-Farben wie Seltenheiten: T1 grau, T2 grün, T3 blau, T4 lila, T5 orange-gold. */
   static final int[] TIER_COL = {0xFFB0B0B8, 0xFF6BE36B, 0xFF5AA8FF, 0xFFC27BFF, 0xFFFFB12E};
   /** Punkte pro Boss: verdoppelt sich je Tier. */
   static final int[] TIER_PTS = {1, 2, 4, 8, 16};
   private final Screen parent;
   private int sel = 2;
   private boolean lastWeek;
   private long animAt = System.currentTimeMillis();
   private final boolean[] played = new boolean[3];
   private double scroll;
   private int maxScroll;
   private final List<Object[]> hits = new ArrayList<>();
   /** Slayer:uuid → {letzte Punkte, Zeit des letzten Anstiegs, Anstieg} */
   private final Map<String, long[]> seen = new HashMap<>();
   /** Konfetti: {x, y, vx, vy, Farbe, Start in ms nach animAt} */
   private final List<float[]> confetti = new ArrayList<>();
   private final Random rnd = new Random();

   public ContestScreen(Screen parent) {
      super(Component.literal("Weekly Slayer Contest"));
      this.parent = parent;
      SlayerType cur = Slayer.type != null ? Slayer.type : Slayer.lastType;
      for (int i = 0; i < Contest.TYPES.length; i++) {
         if (Contest.TYPES[i] == cur) {
            this.sel = i;
         }
      }
      Contest.register(); // beim Öffnen anmelden (höchstens 1× pro 20 h)
      Contest.refresh(true);
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, 0xC0050310);
   }

   private void restart() {
      this.animAt = System.currentTimeMillis();
      this.played[0] = this.played[1] = this.played[2] = false;
      this.confetti.clear();
      this.scroll = 0.0;
   }

   static float ease(float x) {
      x = Math.max(0f, Math.min(1f, x));
      return 1f - (float)Math.pow(1f - x, 3);
   }

   static float back(float x) {
      x = Math.max(0f, Math.min(1f, x));
      float c = 1.70158f * 1.3f;
      return 1f + (c + 1f) * (float)Math.pow(x - 1f, 3) + c * (float)Math.pow(x - 1f, 2);
   }

   static int mix(int a, int b, float t) {
      t = Math.max(0f, Math.min(1f, t));
      int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255, aa = a >>> 24;
      int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255, ba = b >>> 24;
      return (int)(aa + (ba - aa) * t) << 24 | (int)(ar + (br - ar) * t) << 16 | (int)(ag + (bg - ag) * t) << 8 | (int)(ab + (bb - ab) * t);
   }

   private static void sound(SoundEvent s, float pitch, float vol) {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(s), pitch, vol));
   }

   /** Senkrechter Verlauf in 1-px-Streifen. */
   private static void vgrad(GuiGraphicsExtractor g, int x, int y, int w, int h, int top, int bottom) {
      for (int i = 0; i < h; i++) {
         g.fill(x, y + i, x + w, y + i + 1, mix(top, bottom, i / (float)Math.max(1, h - 1)));
      }
   }

   private void head(GuiGraphicsExtractor g, String uuid, int x, int y, int size, int ring) {
      g.fill(x - 2, y - 2, x + size + 2, y + size + 2, ring);
      g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF1A1030);
      if (!WebIcons.tryDraw(g, "https://mc-heads.net/avatar/" + uuid + "/64", x, y, size)) {
         g.fill(x, y, x + size, y + size, 0xFF3A2A55);
      }
   }

   private String fmtPts(int p) {
      return p >= 10000 ? Slayer.fmt(p) : String.valueOf(p);
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      Contest.refresh(false);
      this.hits.clear();
      long now = System.currentTimeMillis();
      float el = now - this.animAt;
      int W = Math.min(this.width - 16, 520);
      int x0 = (this.width - W) / 2;
      int y0 = 8;
      int H = this.height - 16;
      JsonObject data = this.lastWeek ? Contest.last : Contest.week;
      SlayerType t = Contest.TYPES[this.sel];
      String me = this.minecraft.getUser() != null ? this.minecraft.getUser().getName() : "";

      // Panel: Kristall-Verlauf, Slayer-Glow, Rahmen mit wanderndem Glanz
      vgrad(g, x0, y0, W, H, 0xF81A0E36, 0xF80A0618);
      for (int r = 0; r < 8; r++) {
         g.fill(x0 + W / 2 - 120 + r * 12, y0, x0 + W / 2 + 120 - r * 12, y0 + 60 - r * 6, Theme.alpha(t.color, 6));
      }
      g.fill(x0, y0, x0 + W, y0 + 1, Theme.alpha(ACCENT, 140));
      g.fill(x0, y0 + H - 1, x0 + W, y0 + H, Theme.alpha(ACCENT, 70));
      g.fill(x0, y0, x0 + 1, y0 + H, Theme.alpha(ACCENT, 90));
      g.fill(x0 + W - 1, y0, x0 + W, y0 + H, Theme.alpha(ACCENT, 90));
      // Deko: schwebende Funken im Hintergrund + Eck-Ornamente
      for (int i = 0; i < 28; i++) {
         long seed = i * 7919L;
         float px = (seed * 37 % 1000) / 1000f;
         float sp = 0.004f + (seed % 7) * 0.0012f;
         float yy = 1f - ((now % 3600000L / 1000f * sp * 10f + (seed % 997) / 997f) % 1f);
         int fx = x0 + 4 + (int)(px * (W - 8)) + (int)(Math.sin(now / 900.0 + i) * 3);
         int fy = y0 + 4 + (int)(yy * (H - 8));
         float tw0 = 0.5f + 0.5f * (float)Math.sin(now / 300.0 + i * 1.7);
         int fc = i % 3 == 0 ? GOLD : i % 3 == 1 ? ACCENT : t.color;
         g.fill(fx, fy, fx + 1, fy + 1, Theme.alpha(fc, (int)(40 + 90 * tw0)));
      }
      for (int c = 0; c < 4; c++) {
         int cx0 = c % 2 == 0 ? x0 + 3 : x0 + W - 4;
         int cy0 = c < 2 ? y0 + 3 : y0 + H - 4;
         int dx = c % 2 == 0 ? 1 : -1;
         int dy = c < 2 ? 1 : -1;
         for (int k = 0; k < 9; k++) {
            int a = 200 - k * 20;
            g.fill(cx0 + dx * k, cy0, cx0 + dx * k + 1, cy0 + 1, Theme.alpha(GOLD, a));
            g.fill(cx0, cy0 + dy * k, cx0 + 1, cy0 + dy * k + 1, Theme.alpha(GOLD, a));
         }
         g.fill(cx0 + dx * 2, cy0 + dy * 2, cx0 + dx * 2 + 1, cy0 + dy * 2 + 1, GOLD);
      }
      int sx = x0 + (int)((now / 6L) % (W + 120)) - 60;
      for (int i = 0; i < 60; i++) {
         int xx = sx + i;
         if (xx >= x0 && xx < x0 + W) {
            g.fill(xx, y0, xx + 1, y0 + 1, Theme.alpha(-1, (int)(200 * Math.sin(Math.PI * i / 60.0))));
         }
      }

      // Kopf mit Glanz-Streifen über dem Titel
      String title = "★ WEEKLY SLAYER CONTEST";
      Theme.big(g, this.font, title, x0 + 12, y0 + 9, 1.4F, GOLD);
      int tw = (int)(this.font.width(title) * 1.4F);
      int shine = (int)((now / 4L) % (tw + 80)) - 40;
      g.enableScissor(x0 + 12, y0 + 8, x0 + 12 + tw, y0 + 22);
      for (int i = 0; i < 14; i++) {
         g.fill(x0 + 12 + shine + i, y0 + 8, x0 + 13 + shine + i, y0 + 22, Theme.alpha(-1, (int)(70 * Math.sin(Math.PI * i / 14.0))));
      }
      g.disableScissor();
      int py0 = y0 + 26;
      if (data != null) {
         int px = x0 + 12;
         px = this.pill(g, px, py0, data.get("week").getAsString(), ACCENT);
         if (this.lastWeek) {
            this.pill(g, px, py0, Theme.tr("Endergebnis", "Final results"), GOLD);
         } else {
            px = this.pill(g, px, py0, "⏱ " + Theme.tr("endet in ", "ends in ") + Contest.left(data, now), DIM);
            if (Contest.isLive(Contest.myUuid())) {
               float pulse = 0.5f + 0.5f * (float)Math.sin(now / 250.0);
               this.pill(g, px, py0, "   LIVE", GREEN);
               g.fill(px + 5, py0 + 4, px + 9, py0 + 8, mix(0xFF1F6B3A, GREEN, pulse));
            }
         }
      }
      // Woche umschalten (Segment-Schalter)
      String[] seg = {Theme.tr("Diese Woche", "This week"), Theme.tr("Letzte Woche", "Last week")};
      int segW = Math.max(this.font.width(seg[0]), this.font.width(seg[1])) + 12;
      int segX = x0 + W - 12 - segW * 2;
      for (int i = 0; i < 2; i++) {
         boolean on = (i == 1) == this.lastWeek;
         int bx = segX + i * segW;
         boolean hov = this.over(mx, my, bx, y0 + 9, segW, 14);
         Theme.round(g, bx, y0 + 9, segW, 14, on ? Theme.alpha(ACCENT, 110) : Theme.alpha(ACCENT, hov ? 45 : 20));
         g.centeredText(this.font, seg[i], bx + segW / 2, y0 + 12, on ? -1 : DIM);
         final boolean want = i == 1;
         this.hits.add(new Object[]{bx, y0 + 9, segW, 14, (Runnable)() -> {
            if (this.lastWeek != want) {
               this.lastWeek = want;
               this.restart();
            }
         }});
      }

      // Slayer-Karten: Icon, Name, eigener Platz + Punkte (oder Führender)
      int cy = y0 + 44;
      int cw = (W - 24 - 5 * 4) / 6;
      for (int i = 0; i < 6; i++) {
         SlayerType s = Contest.TYPES[i];
         int cx = x0 + 12 + i * (cw + 4);
         boolean on = i == this.sel;
         boolean hov = this.over(mx, my, cx, cy, cw, 30);
         int lift = on ? -2 : 0;
         Theme.round(g, cx, cy + lift, cw, 30, Theme.alpha(s.color, on ? 85 : hov ? 45 : 22));
         if (on) {
            g.fill(cx + 3, cy + 28 + lift, cx + cw - 3, cy + 30 + lift, s.color);
            g.fill(cx + 3, cy + lift, cx + cw - 3, cy + 1 + lift, Theme.alpha(-1, 90));
         }
         ItemTex.draw(g, s.iconId, null, cx + 3, cy + 3 + lift, 16, s.color);
         g.text(this.font, Theme.fit(this.font, s.mob, cw - 24), cx + 21, cy + 4 + lift, on ? s.color : TEXT, on);
         String info = "–";
         if (data != null) {
            List<Contest.Entry> l = Contest.standings(data, Contest.KEYS[i], !this.lastWeek);
            for (int k = 0; k < l.size(); k++) {
               if (l.get(k).name().equalsIgnoreCase(me)) {
                  info = l.get(k).points() > 0 ? "#" + (k + 1) + " · " + this.fmtPts(l.get(k).points()) + " P" : "0 P";
                  break;
               }
            }
            if (info.equals("–") && !l.isEmpty() && l.get(0).points() > 0) {
               info = "♛ " + this.fmtPts(l.get(0).points()) + " P";
            }
         }
         g.text(this.font, Theme.fit(this.font, info, cw - 24), cx + 21, cy + 16 + lift, info.startsWith("#1 ") ? GOLD : DIM, false);
         final int idx = i;
         this.hits.add(new Object[]{cx, cy, cw, 30, (Runnable)() -> {
            if (this.sel != idx) {
               this.sel = idx;
               this.restart();
            }
         }});
      }

      int py = cy + 38;
      if (data == null) {
         String msg = Contest.loading ? Theme.tr("Lade Rangliste …", "Loading leaderboard …")
            : this.lastWeek ? Theme.tr("Noch keine abgeschlossene Woche.", "No finished week yet.")
            : Theme.tr("Der Contest startet bald (noch keine Daten).", "The contest starts soon (no data yet).");
         g.centeredText(this.font, msg, x0 + W / 2, py + 50, DIM);
         super.extractRenderState(g);
         return;
      }
      List<Contest.Entry> list = Contest.standings(data, Contest.KEYS[this.sel], !this.lastWeek);
      if (!this.lastWeek) {
         // Live: man selbst + die sichtbaren Top 10 direkt aus der Profil-API
         List<String> lu = new ArrayList<>();
         lu.add(Contest.myUuid());
         for (int i = 0; i < list.size() && i < 10; i++) {
            lu.add(list.get(i).uuid());
         }
         Contest.live(lu);
      }
      // Punkte-Anstieg merken (für „+N“-Blitz)
      for (Contest.Entry e : this.lastWeek ? List.<Contest.Entry>of() : list) {
         String k = this.sel + ":" + e.uuid();
         long[] v = this.seen.get(k);
         if (v == null) {
            this.seen.put(k, new long[]{e.points(), 0L, 0L});
         } else if (e.points() > v[0]) {
            v[2] = e.points() - v[0];
            v[0] = e.points();
            v[1] = now;
            if (e.name().equalsIgnoreCase(me)) {
               sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.6F, 0.5F);
            }
         }
      }

      // ===== Siegertreppchen =====
      int podH = 128;
      int baseY = py + podH;
      int colW = Math.min(120, (W - 40) / 3);
      int midX = x0 + W / 2;
      int[] order = {1, 0, 2};
      int[] heights = {66, 48, 36};
      long[] delay = {700L, 350L, 0L};
      boolean firstReal = !list.isEmpty() && list.get(0).points() > 0;
      // drehende Lichtstrahlen hinter Platz 1
      float glow = ease((el - 900f) / 700f);
      if (glow > 0f && firstReal) {
         double rot = now / 2600.0;
         for (int r = 0; r < 10; r++) {
            double an = rot + r * Math.PI / 5;
            int len = 70;
            for (int s = 0; s < len; s += 2) {
               int rx = midX + (int)(Math.cos(an) * s);
               int ry = py + 26 + (int)(Math.sin(an) * s * 0.6);
               if (ry < baseY - 2 && ry > py - 4) {
                  g.fill(rx, ry, rx + 2, ry + 2, Theme.alpha(GOLD, (int)(36 * glow * (1f - s / (float)len))));
               }
            }
         }
      }
      // Boden mit Spiegelung
      g.fill(x0 + 20, baseY, x0 + W - 20, baseY + 1, Theme.alpha(ACCENT, 140));
      for (int i = 1; i < 6; i++) {
         g.fill(x0 + 20 + i * 8, baseY + i, x0 + W - 20 - i * 8, baseY + i + 1, Theme.alpha(ACCENT, 26 - i * 4));
      }
      for (int k = 0; k < 3; k++) {
         int place = order[k];
         int cx = midX + (k - 1) * (colW + 6) - colW / 2;
         float grow = ease((el - delay[place]) / 650f);
         int h = Math.round(heights[place] * grow);
         int top = baseY - h;
         int col = MEDAL[place];
         if (h > 0) {
            // Säule mit Fase: helle linke Kante, dunkle rechte, Deckel
            vgrad(g, cx, top, colW, h, Theme.alpha(col, 170), Theme.alpha(mix(col, 0xFF000000, 0.6f), 120));
            g.fill(cx, top, cx + 3, baseY, Theme.alpha(-1, 50));
            g.fill(cx + colW - 3, top, cx + colW, baseY, Theme.alpha(-16777216, 70));
            g.fill(cx - 2, top - 3, cx + colW + 2, top, mix(col, -1, 0.35f));
            // Medaille mit Platzzahl
            if (h > 30) {
               int mcx = cx + colW / 2;
               int mcy = top + h / 2 + 5;
               g.fill(mcx - 9, mcy - 9, mcx + 9, mcy + 9, Theme.alpha(-16777216, 90));
               g.fill(mcx - 8, mcy - 8, mcx + 8, mcy + 8, col);
               g.fill(mcx - 6, mcy - 6, mcx + 6, mcy + 6, mix(col, -1, 0.3f));
               g.centeredText(this.font, String.valueOf(place + 1), mcx, mcy - 4, 0xFF2A1A08);
            }
         }
         if (place >= list.size() || list.get(place).points() <= 0) {
            if (h > 0 && grow >= 1f) {
               g.centeredText(this.font, Theme.tr("frei", "open"), cx + colW / 2, top - 12, Theme.alpha(DIM, 150));
            }
            continue;
         }
         Contest.Entry e = list.get(place);
         float pop = back((el - delay[place] - 600f) / 380f);
         if (el > delay[place] + 600 && !this.played[place]) {
            this.played[place] = true;
            if (place == 0) {
               sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE.value(), 1.0F, 0.5F);
               int[] pal = {GOLD, ACCENT, 0xFFFF7AD9, 0xFF7AD9FF, -1};
               for (int c = 0; c < 46; c++) {
                  this.confetti.add(new float[]{midX + (this.rnd.nextFloat() - 0.5f) * 40f, top - 30, (this.rnd.nextFloat() - 0.5f) * 3.2f,
                     -1.5f - this.rnd.nextFloat() * 2.5f, pal[this.rnd.nextInt(pal.length)], now - this.animAt});
               }
            } else {
               sound(SoundEvents.EXPERIENCE_ORB_PICKUP, place == 1 ? 1.2F : 1.0F, 0.55F);
            }
         }
         if (pop <= 0.01f) {
            continue;
         }
         int hx = cx + colW / 2;
         int size = place == 0 ? 22 : 18;
         int hy = top - size - 18;
         g.pose().pushMatrix();
         g.pose().translate(hx, hy + size / 2f);
         g.pose().scale(pop, pop);
         if (place == 0) {
            float pulse = 0.5f + 0.5f * (float)Math.sin(now / 400.0);
            g.fill(-size / 2 - 5, -size / 2 - 5, size / 2 + 5, size / 2 + 5, Theme.alpha(GOLD, (int)(45 * pulse)));
            float bob = (float)Math.sin(now / 300.0) * 1.5f;
            g.pose().pushMatrix();
            g.pose().translate(0f, -size / 2f - 9f + bob);
            g.pose().scale(1.6f, 1.6f);
            g.centeredText(this.font, "♛", 0, -4, GOLD);
            g.pose().popMatrix();
            for (int s = 0; s < 6; s++) {
               double an = now / 650.0 + s * Math.PI * 2 / 6;
               int ox = (int)(Math.cos(an) * (size / 2f + 8));
               int oy = (int)(Math.sin(an) * (size / 2f + 3));
               g.fill(ox, oy, ox + 1, oy + 1, Theme.alpha(GOLD, 220));
            }
         }
         this.head(g, e.uuid(), -size / 2, -size / 2, size, col);
         g.pose().popMatrix();
         boolean mine = e.name().equalsIgnoreCase(me);
         g.centeredText(this.font, Theme.fit(this.font, e.name(), colW), hx, top - 15, mine ? GOLD : TEXT);
         String pts = this.fmtPts(e.points()) + " P";
         int pw = this.font.width(pts) + 8;
         Theme.round(g, hx - pw / 2, top + 3, pw, 11, Theme.alpha(-16777216, 120));
         g.centeredText(this.font, pts, hx, top + 5, col);
      }
      // Konfetti
      for (int i = this.confetti.size() - 1; i >= 0; i--) {
         float[] c = this.confetti.get(i);
         float age = (now - this.animAt - (long)c[5]) / 16f;
         if (age > 160f) {
            this.confetti.remove(i);
            continue;
         }
         float x = c[0] + c[2] * age;
         float y = c[1] + c[3] * age + 0.045f * age * age;
         int a = (int)(255 * Math.max(0f, 1f - age / 160f));
         int s = (int)(age / 6) % 2 == 0 ? 2 : 1;
         g.fill((int)x, (int)y, (int)x + 2, (int)y + s, Theme.alpha((int)c[4], a));
      }

      // ===== Deine Karte: Platz, Punkte, Abstand zum nächsten Platz =====
      int yc = baseY + 10;
      int myRank = -1;
      for (int i = 0; i < list.size(); i++) {
         if (list.get(i).name().equalsIgnoreCase(me)) {
            myRank = i;
         }
      }
      int cardCol = myRank == 0 && firstReal ? GOLD : t.color;
      Theme.round(g, x0 + 12, yc, W - 24, 24, Theme.alpha(cardCol, 34));
      g.fill(x0 + 12, yc + 1, x0 + 14, yc + 23, cardCol);
      if (myRank >= 0) {
         Contest.Entry e = list.get(myRank);
         int rc = myRank < 3 && e.points() > 0 ? MEDAL[myRank] : t.color;
         this.head(g, e.uuid(), x0 + 20, yc + 4, 16, rc);
         Theme.big(g, this.font, "#" + (myRank + 1), x0 + 42, yc + 7, 1.3F, rc);
         g.text(this.font, this.fmtPts(e.points()) + Theme.tr(" Punkte", " points"), x0 + 72, yc + 4, TEXT, false);
         String goal;
         float prog = 1f;
         if (e.points() <= 0) {
            goal = Theme.tr("Töte einen Boss, um Punkte zu holen!", "Kill a boss to score points!");
            prog = 0f;
         } else if (myRank == 0) {
            int lead = list.size() > 1 ? e.points() - list.get(1).points() : e.points();
            goal = Theme.tr("Du führst mit ", "You lead by ") + this.fmtPts(lead) + " P";
         } else {
            int need = list.get(myRank - 1).points() - e.points() + 1;
            goal = Theme.tr("noch ", "") + this.fmtPts(need) + Theme.tr(" P bis Platz ", " P to rank ") + myRank;
            prog = e.points() / (float)Math.max(1, list.get(myRank - 1).points() + 1);
         }
         g.text(this.font, Theme.fit(this.font, goal, W - 200), x0 + 72, yc + 14, DIM, false);
         int bw = 110;
         int bx = x0 + W - 20 - bw;
         g.fill(bx, yc + 10, bx + bw, yc + 14, Theme.alpha(-1, 25));
         g.fill(bx, yc + 10, bx + Math.max(2, (int)(bw * Math.min(1f, prog))), yc + 14, cardCol);
      } else {
         g.text(this.font, Theme.tr("Du bist gleich dabei – Anmeldung läuft …", "You'll be in shortly – signing up …"), x0 + 22, yc + 8, DIM, false);
      }

      // ===== Rangliste =====
      int ly = yc + 30;
      int bottom = y0 + H - 18;
      g.text(this.font, Theme.tr("RANGLISTE", "RANKING") + " · " + t.display, x0 + 14, ly + 2, t.color, false);
      // Punkte-Legende: Abzeichen je Tier, Wert verdoppelt sich
      int lgx = x0 + W - 14;
      for (int k = 4; k >= 0; k--) {
         String b = "T" + (k + 1) + " " + TIER_PTS[k] + "P";
         int bw = this.font.width(b) + 8;
         lgx -= bw;
         float glowT = k == 4 ? 0.5f + 0.5f * (float)Math.sin(now / 350.0) : 0f;
         Theme.round(g, lgx, ly, bw, 12, Theme.alpha(TIER_COL[k], 45 + k * 18 + (int)(40 * glowT)));
         g.fill(lgx + 2, ly + 11, lgx + bw - 2, ly + 12, TIER_COL[k]);
         g.text(this.font, b, lgx + 4, ly + 2, TIER_COL[k], false);
         lgx -= 3;
         if (k > 0) {
            g.text(this.font, "›", lgx - 3, ly + 2, Theme.alpha(DIM, 160), false);
            lgx -= 6;
         }
      }
      String x2 = Theme.tr("×2 je Tier:", "×2 per tier:");
      if (lgx - 4 - this.font.width(x2) > x0 + 18 + this.font.width(Theme.tr("RANGLISTE", "RANKING") + " · " + t.display)) {
         g.text(this.font, x2, lgx - 4 - this.font.width(x2), ly + 2, GOLD, false);
      }
      ly += 16;
      g.enableScissor(x0 + 8, ly, x0 + W - 8, bottom);
      int ry = ly - (int)this.scroll;
      int lead = list.isEmpty() ? 1 : Math.max(1, list.get(0).points());
      Contest.Entry tipE = null;
      int tipY = 0;
      for (int i = 0; i < list.size(); i++) {
         Contest.Entry e = list.get(i);
         float in = ease((el - 900f - i * 60f) / 320f);
         int off = (int)((1f - in) * 30f);
         boolean mine = e.name().equalsIgnoreCase(me);
         boolean medal = i < 3 && e.points() > 0;
         int rc = medal ? MEDAL[i] : t.color;
         int rx = x0 + 12 + off;
         int rw = W - 24;
         boolean hov = this.over(mx, my, rx, ry, rw, 20) && my >= ly && my < bottom;
         Theme.round(g, rx, ry, rw, 20, Theme.alpha(mine ? GOLD : rc, mine ? 40 : hov ? 30 : 16));
         // Punkte-Balken relativ zum Führenden, nach Tier eingefärbt (wie viel jedes Tier beiträgt)
         int barW = (int)((rw - 4) * Math.min(1f, e.points() / (float)lead) * in);
         int barX = rx + 2;
         for (int k = 4; k >= 0 && e.points() > 0; k--) {
            int pts = e.perTier()[k] * TIER_PTS[k];
            int sw = Math.round(barW * pts / (float)e.points());
            if (sw > 0) {
               g.fill(barX, ry + 17, Math.min(rx + 2 + barW, barX + sw), ry + 19, Theme.alpha(TIER_COL[k], 200));
               barX += sw;
            }
         }
         if (hov) {
            tipE = e;
            tipY = ry;
         }
         if (mine) {
            g.fill(rx, ry, rx + rw, ry + 1, Theme.alpha(GOLD, 160));
         }
         // Platz-Abzeichen
         Theme.round(g, rx + 3, ry + 3, 20, 13, Theme.alpha(rc, medal ? 200 : 60));
         g.centeredText(this.font, String.valueOf(i + 1), rx + 13, ry + 5, medal ? 0xFF1A1030 : TEXT);
         this.head(g, e.uuid(), rx + 28, ry + 4, 12, Theme.alpha(rc, 200));
         int nx = rx + 46;
         g.text(this.font, e.name(), nx, ry + 6, mine ? GOLD : TEXT, false);
         nx += this.font.width(e.name()) + 4;
         if (!this.lastWeek && Contest.isLive(e.uuid())) {
            float pulse = 0.5f + 0.5f * (float)Math.sin(now / 250.0 + i);
            g.fill(nx, ry + 8, nx + 3, ry + 11, mix(0xFF1F6B3A, GREEN, pulse));
            nx += 6;
         }
         if (e.reset()) {
            String rs = "(" + Theme.tr("Profil gewechselt", "profile changed") + ")";
            g.text(this.font, rs, nx, ry + 6, Theme.alpha(DIM, 160), false);
            nx += this.font.width(rs) + 4;
         }
         // Punkte + „+N“-Blitz
         String p = this.fmtPts(e.points());
         int pw = (int)(this.font.width(p) * 1.15F);
         int pxp = rx + rw - 8 - pw;
         Theme.big(g, this.font, p, pxp, ry + 5, 1.15F, e.points() > 0 ? GOLD : DIM);
         long[] v = this.seen.get(this.sel + ":" + e.uuid());
         boolean flash = !this.lastWeek && v != null && v[1] > 0L && now - v[1] < 2200L;
         if (flash) {
            float f = (now - v[1]) / 2200f;
            String plus = "+" + v[2];
            g.text(this.font, plus, pxp - 4 - this.font.width(plus), ry + 6 - (int)(f * 6), Theme.alpha(GREEN, (int)(255 * (1f - f))), true);
         } else {
            // Tier-Chips: Anzahl Bosse je Tier in Tier-Farbe (höchstes Tier rechts außen), Details beim Drüberfahren
            int chx = pxp - 8;
            for (int k = 4; k >= 0; k--) {
               if (e.perTier()[k] <= 0) {
                  continue;
               }
               String num = String.valueOf(e.perTier()[k]);
               String tl = "T" + (k + 1);
               int chw = this.font.width(tl) + this.font.width(num) + 11;
               if (chx - chw - 3 < nx + 8) {
                  break;
               }
               chx -= chw + 3;
               Theme.round(g, chx, ry + 4, chw, 11, Theme.alpha(TIER_COL[k], 38));
               Theme.round(g, chx, ry + 4, this.font.width(tl) + 5, 11, Theme.alpha(TIER_COL[k], 170));
               g.text(this.font, tl, chx + 3, ry + 6, 0xFF14101E, false);
               g.text(this.font, num, chx + this.font.width(tl) + 8, ry + 6, TIER_COL[k], false);
            }
         }
         ry += 22;
      }
      if (list.isEmpty()) {
         g.text(this.font, Theme.tr("Noch keine Teilnehmer.", "No participants yet."), x0 + 16, ry + 2, DIM, false);
         ry += 14;
      }
      g.disableScissor();
      this.maxScroll = Math.max(0, ry + (int)this.scroll - bottom);
      if (tipE != null) {
         this.tierTip(g, tipE, mx, tipY, x0, W);
      }

      long upd = Contest.num(data, "updated");
      String foot = (upd > 0 ? Theme.tr("Rangliste aktualisiert vor ", "Ranking updated ") + Math.max(0, (now - upd) / 60000L) + Theme.tr(" min", " min ago") + " · " : "")
         + Theme.tr("Jeder SkyNet-User macht automatisch mit (abschaltbar: Einstellungen → Slayer)", "Every SkyNet user joins automatically (opt out: Settings → Slayer)");
      g.text(this.font, Theme.fit(this.font, foot, W - 24), x0 + 12, y0 + H - 13, DIM, false);
      super.extractRenderState(g);
   }

   /** Aufschlüsselung beim Drüberfahren: je Tier „Bosse × Punkte = Summe“ mit Balken, unten die Gesamtsumme. */
   private void tierTip(GuiGraphicsExtractor g, Contest.Entry e, int mx, int ry, int x0, int W) {
      List<int[]> rows = new ArrayList<>();
      for (int k = 4; k >= 0; k--) {
         if (e.perTier()[k] > 0) {
            rows.add(new int[]{k, e.perTier()[k], e.perTier()[k] * TIER_PTS[k]});
         }
      }
      if (rows.isEmpty()) {
         return;
      }
      int tw = 170;
      int th = 18 + rows.size() * 12 + 14;
      int tx = Math.min(Math.max(x0 + 4, mx + 10), x0 + W - tw - 4);
      int ty = ry + 22 + th > this.height - 4 ? ry - th - 2 : ry + 22;
      Theme.round(g, tx - 1, ty - 1, tw + 2, th + 2, Theme.alpha(ACCENT, 160));
      vgrad(g, tx, ty, tw, th, 0xFA1C1236, 0xFA0E0920);
      g.text(this.font, e.name(), tx + 6, ty + 5, GOLD, false);
      String tot = this.fmtPts(e.points()) + " P";
      g.text(this.font, tot, tx + tw - 6 - this.font.width(tot), ty + 5, GOLD, false);
      int y = ty + 18;
      for (int[] r : rows) {
         int k = r[0];
         Theme.round(g, tx + 6, y, 18, 10, Theme.alpha(TIER_COL[k], 170));
         g.centeredText(this.font, "T" + (k + 1), tx + 15, y + 1, 0xFF14101E);
         g.text(this.font, r[1] + " × " + TIER_PTS[k] + " P", tx + 28, y + 1, TEXT, false);
         String s = "= " + this.fmtPts(r[2]);
         g.text(this.font, s, tx + tw - 6 - this.font.width(s), y + 1, TIER_COL[k], false);
         int bw = (int)(40 * r[2] / (float)Math.max(1, e.points()));
         g.fill(tx + 92, y + 4, tx + 132, y + 6, Theme.alpha(-1, 25));
         g.fill(tx + 92, y + 4, tx + 92 + Math.max(1, bw), y + 6, TIER_COL[k]);
         y += 12;
      }
      g.text(this.font, Theme.tr("Höhere Tiers zählen doppelt so viel", "Higher tiers count twice as much"), tx + 6, y + 2, DIM, false);
   }

   /** Kleine Info-Kapsel; gibt die x-Position dahinter zurück. */
   private int pill(GuiGraphicsExtractor g, int x, int y, String s, int col) {
      int w = this.font.width(s) + 10;
      Theme.round(g, x, y, w, 12, Theme.alpha(col, 40));
      g.text(this.font, s, x + 5, y + 2, col, false);
      return x + w + 4;
   }

   private boolean over(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      for (Object[] h : this.hits) {
         if (this.over((int)e.x(), (int)e.y(), (Integer)h[0], (Integer)h[1], (Integer)h[2], (Integer)h[3])) {
            sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.4F);
            ((Runnable)h[4]).run();
            return true;
         }
      }
      return super.mouseClicked(e, doubled);
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.scroll = Math.max(0.0, Math.min(this.maxScroll, this.scroll - v * 20.0));
      return true;
   }
}
