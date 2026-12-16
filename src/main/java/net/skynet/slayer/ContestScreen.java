package net.skynet.slayer;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.skynet.common.WebIcons;

/** Weekly Slayer Contest: Siegertreppchen (animiert) + Rangliste je Slayer, diese oder letzte Woche. */
public class ContestScreen extends Screen {
   private static final int GOLD = 0xFFFFD86B;
   private static final int SILVER = 0xFFD6DEE8;
   private static final int BRONZE = 0xFFD08A52;
   private static final int BG = 0xF00B0718;
   private static final int TEXT = 0xFFEEE6FF;
   private static final int DIM = 0xFF9A8CB8;
   private static final int ACCENT = 0xFFC08CFF;
   private final Screen parent;
   private int sel = 2; // Sven
   private boolean lastWeek;
   private long animAt = System.currentTimeMillis();
   private final boolean[] played = new boolean[3];
   private double scroll;
   private int maxScroll;
   private final List<Object[]> hits = new ArrayList<>();

   public ContestScreen(Screen parent) {
      super(Component.literal("Weekly Slayer Contest"));
      this.parent = parent;
      SlayerType cur = Slayer.type != null ? Slayer.type : Slayer.lastType;
      for (int i = 0; i < Contest.TYPES.length; i++) {
         if (Contest.TYPES[i] == cur) {
            this.sel = i;
         }
      }
      Contest.refresh(true);
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
      g.fill(0, 0, this.width, this.height, 0xB0000000);
   }

   private void restart() {
      this.animAt = System.currentTimeMillis();
      this.played[0] = this.played[1] = this.played[2] = false;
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

   private static void sound(SoundEvent s, float pitch, float vol) {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, vol));
   }

   public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
      Contest.refresh(false);
      this.hits.clear();
      long now = System.currentTimeMillis();
      int W = Math.min(this.width - 20, 460);
      int x0 = (this.width - W) / 2;
      int y0 = 10;
      int H = this.height - 20;
      Theme.round(g, x0, y0, W, H, BG);
      g.fill(x0 + 8, y0, x0 + W - 8, y0 + 1, Theme.alpha(ACCENT, 160));
      JsonObject data = this.lastWeek ? Contest.last : Contest.week;
      SlayerType t = Contest.TYPES[this.sel];

      // Kopf
      Theme.big(g, this.font, "★ WEEKLY SLAYER CONTEST", x0 + 12, y0 + 9, 1.25F, GOLD);
      String sub = data == null ? "" : (this.lastWeek ? Theme.tr("Letzte Woche ", "Last week ") : Theme.tr("Diese Woche ", "This week "))
         + data.get("week").getAsString() + (this.lastWeek ? Theme.tr(" · beendet", " · final") : Theme.tr(" · endet in ", " · ends in ") + Contest.left(data, now));
      g.text(this.font, sub, x0 + 12, y0 + 24, DIM, false);
      // Woche umschalten
      String tg = this.lastWeek ? Theme.tr("◀ Diese Woche", "◀ This week") : Theme.tr("Letzte Woche ▶", "Last week ▶");
      int tw = this.font.width(tg) + 12;
      int tx = x0 + W - 12 - tw;
      boolean th = this.over(mx, my, tx, y0 + 8, tw, 14);
      Theme.box(g, tx, y0 + 8, tw, 14, th ? Theme.alpha(ACCENT, 90) : Theme.alpha(ACCENT, 35), ACCENT);
      g.text(this.font, tg, tx + 6, y0 + 11, th ? -1 : TEXT, false);
      this.hits.add(new Object[]{tx, y0 + 8, tw, 14, (Runnable)() -> {
         this.lastWeek = !this.lastWeek;
         this.restart();
      }});

      // Slayer-Auswahl
      int cy = y0 + 38;
      int cw = (W - 24 - 5 * 4) / 6;
      for (int i = 0; i < 6; i++) {
         SlayerType s = Contest.TYPES[i];
         int cx = x0 + 12 + i * (cw + 4);
         boolean on = i == this.sel;
         boolean hov = this.over(mx, my, cx, cy, cw, 20);
         Theme.round(g, cx, cy, cw, 20, Theme.alpha(s.color, on ? 80 : hov ? 45 : 20));
         if (on) {
            g.fill(cx + 2, cy + 18, cx + cw - 2, cy + 20, s.color);
         }
         ItemTex.draw(g, s.iconId, null, cx + 3, cy + 2, 16, s.color);
         g.text(this.font, Theme.fit(this.font, s.mob, cw - 24), cx + 21, cy + 6, on ? s.color : DIM, on);
         final int idx = i;
         this.hits.add(new Object[]{cx, cy, cw, 20, (Runnable)() -> {
            if (this.sel != idx) {
               this.sel = idx;
               this.restart();
            }
         }});
      }

      int py = cy + 28;
      if (data == null) {
         String msg = Contest.loading ? Theme.tr("Lade Rangliste …", "Loading leaderboard …")
            : this.lastWeek ? Theme.tr("Noch keine abgeschlossene Woche.", "No finished week yet.")
            : Theme.tr("Der Contest startet bald (noch keine Daten).", "The contest starts soon (no data yet).");
         g.centeredText(this.font, msg, x0 + W / 2, py + 40, DIM);
         super.extractRenderState(g, mx, my, pt);
         return;
      }
      List<Contest.Entry> list = Contest.standings(data, Contest.KEYS[this.sel]);
      String me = this.minecraft.getUser() != null ? this.minecraft.getUser().getName() : "";
      list.removeIf(e -> e.points() <= 0 && !e.name().equalsIgnoreCase(me)); // alle Mod-User nehmen teil: nur wer Punkte hat (und man selbst)
      if (!this.lastWeek) {
         // Live: man selbst + die sichtbaren Top 10 direkt aus der Profil-API (Datei kommt nur alle ~5 min)
         List<String> lu = new ArrayList<>();
         lu.add(Contest.myUuid());
         for (int i = 0; i < list.size() && i < 10; i++) {
            lu.add(list.get(i).uuid());
         }
         Contest.live(lu);
      }

      // Siegertreppchen: 2 | 1 | 3, wachsen nacheinander (3., 2., 1.)
      int podH = 118;
      int baseY = py + podH;
      int colW = Math.min(110, (W - 40) / 3);
      int midX = x0 + W / 2;
      int[] order = {1, 0, 2};
      int[] heights = {70, 50, 36};
      int[] cols = {GOLD, SILVER, BRONZE};
      long[] delay = {700L, 350L, 0L};
      float el = now - this.animAt;
      // Lichtkegel hinter Platz 1
      float glow = ease((el - 900f) / 600f);
      if (glow > 0f && !list.isEmpty() && list.get(0).points() > 0) {
         for (int r = 0; r < 6; r++) {
            int a = (int)(18 * glow * (6 - r) / 6f);
            g.fill(midX - colW / 2 - r * 6, py - 4, midX + colW / 2 + r * 6, baseY, Theme.alpha(GOLD, a));
         }
      }
      for (int k = 0; k < 3; k++) {
         int place = order[k];
         int cx = midX + (k - 1) * (colW + 6) - colW / 2;
         float grow = ease((el - delay[place]) / 650f);
         int h = Math.round(heights[place] * grow);
         int top = baseY - h;
         int col = cols[place];
         // Säule: Verlauf + Kante + Glanz
         for (int yy = 0; yy < h; yy++) {
            float f = yy / (float)Math.max(1, heights[place]);
            g.fill(cx, top + yy, cx + colW, top + yy + 1, Theme.alpha(col, (int)(150 - 90 * f)));
         }
         g.fill(cx, top, cx + colW, top + 2, col);
         g.fill(cx + 3, top + 3, cx + 5, Math.max(top + 3, baseY - 3), Theme.alpha(-1, 60));
         if (h > 22) {
            Theme.big(g, this.font, String.valueOf(place + 1), cx + colW / 2 - (int)(this.font.width(String.valueOf(place + 1)) * 2.0F / 2), top + h / 2 - 8, 2.0F, Theme.alpha(-16777216, 130));
         }
         if (place >= list.size()) {
            continue;
         }
         Contest.Entry e = list.get(place);
         if (e.points() <= 0) {
            continue;
         }
         // Kopf + Name ploppen nach der Säule rein
         float pop = back((el - delay[place] - 600f) / 380f);
         if (el > delay[place] + 600 && !this.played[place]) {
            this.played[place] = true;
            if (place == 0) {
               sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.55F);
            } else {
               sound(SoundEvents.EXPERIENCE_ORB_PICKUP, place == 1 ? 1.2F : 1.0F, 0.6F);
            }
         }
         if (pop <= 0.01f) {
            continue;
         }
         int hx = cx + colW / 2;
         int hy = top - 24;
         g.pose().pushMatrix();
         g.pose().translate(hx, hy + 8);
         g.pose().scale(pop, pop);
         if (place == 0) {
            // Krone schwebt
            float bob = (float)Math.sin(now / 300.0) * 1.5f;
            g.pose().pushMatrix();
            g.pose().translate(0f, -22f + bob);
            g.centeredText(this.font, "♛", 0, -4, GOLD);
            g.pose().popMatrix();
            // Funken kreisen
            for (int s = 0; s < 5; s++) {
               double an = now / 700.0 + s * Math.PI * 2 / 5;
               int sx = (int)(Math.cos(an) * 17);
               int sy = (int)(Math.sin(an) * 9) - 6;
               g.fill(sx, sy, sx + 1, sy + 1, Theme.alpha(GOLD, 200));
            }
         }
         g.fill(-9, -9, 9, 9, col);
         if (!WebIcons.tryDraw(g, "https://mc-heads.net/avatar/" + e.uuid() + "/64", -8, -8, 16)) {
            g.fill(-8, -8, 8, 8, 0xFF3A2A55);
         }
         g.pose().popMatrix();
         String nm = Theme.fit(this.font, e.name(), colW - 4);
         g.centeredText(this.font, nm, hx, top - 12, e.name().equalsIgnoreCase(me) ? GOLD : TEXT);
         String pts = e.points() + " P";
         g.centeredText(this.font, pts, hx, top + 5 > baseY - 10 ? top - 2 : top + 5, col);
      }
      g.fill(x0 + 12, baseY, x0 + W - 12, baseY + 1, Theme.alpha(ACCENT, 120));

      // Rangliste
      int ly = baseY + 8;
      int bottom = y0 + H - 22;
      g.text(this.font, Theme.tr("Platz · Spieler", "Rank · Player"), x0 + 14, ly, DIM, false);
      String hp = Theme.tr("Punkte (T5×5 … T1×1)", "Points (T5×5 … T1×1)");
      g.text(this.font, hp, x0 + W - 14 - this.font.width(hp), ly, DIM, false);
      ly += 12;
      g.enableScissor(x0 + 8, ly, x0 + W - 8, bottom);
      int ry = ly - (int)this.scroll;
      for (int i = 0; i < list.size(); i++) {
         Contest.Entry e = list.get(i);
         float in = ease((el - 900f - i * 60f) / 300f);
         int off = (int)((1f - in) * 30f);
         boolean mine = e.name().equalsIgnoreCase(me);
         int rc = i == 0 ? GOLD : i == 1 ? SILVER : i == 2 ? BRONZE : t.color;
         Theme.round(g, x0 + 12 + off, ry, W - 24, 18, Theme.alpha(mine ? GOLD : rc, mine ? 45 : 20));
         g.text(this.font, "#" + (i + 1), x0 + 16 + off, ry + 5, rc, true);
         WebIcons.tryDraw(g, "https://mc-heads.net/avatar/" + e.uuid() + "/64", x0 + 40 + off, ry + 3, 12);
         g.text(this.font, e.name() + (e.reset() ? " §8(" + Theme.tr("Profil gewechselt", "profile changed") + ")" : ""), x0 + 56 + off, ry + 5, mine ? GOLD : TEXT, false);
         StringBuilder br = new StringBuilder();
         for (int k = 4; k >= 0; k--) {
            if (e.perTier()[k] > 0) {
               br.append("§8T").append(k + 1).append("§7×").append(e.perTier()[k]).append(" ");
            }
         }
         String p = "§l" + e.points();
         int pw = this.font.width(p);
         g.text(this.font, p, x0 + W - 16 - pw, ry + 5, e.points() > 0 ? GOLD : DIM, false);
         String b = br.toString().trim();
         g.text(this.font, b, x0 + W - 24 - pw - this.font.width(b), ry + 5, DIM, false);
         ry += 20;
      }
      if (list.isEmpty()) {
         g.text(this.font, Theme.tr("§7Diese Woche hat noch niemand Punkte – leg los!", "§7Nobody has points this week yet – go!"), x0 + 16, ry + 2, DIM, false);
         ry += 14;
      }
      g.disableScissor();
      this.maxScroll = Math.max(0, ry + (int)this.scroll - bottom);

      long upd = Contest.num(data, "updated");
      String foot = (!this.lastWeek && Contest.isLive(Contest.myUuid()) ? "§a● Live §8· §7" : "") + (upd > 0 ? Theme.tr("Aktualisiert vor ", "Updated ") + Math.max(0, (now - upd) / 60000L) + Theme.tr(" min", " min ago") + " · " : "")
         + Theme.tr("Jeder SkyNet-User nimmt automatisch teil (abschaltbar: Einstellungen → Slayer → Weekly contest)", "Every SkyNet user takes part automatically (opt out: Settings → Slayer → Weekly contest)");
      g.text(this.font, Theme.fit(this.font, foot, W - 24), x0 + 12, y0 + H - 14, DIM, false);
      super.extractRenderState(g, mx, my, pt);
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
