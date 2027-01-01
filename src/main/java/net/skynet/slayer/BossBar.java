package net.skynet.slayer;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Kompakte Leiste oben in der Mitte: im Kampf die Boss-HP, sonst der Quest-Fortschritt.
 * HP kommt aus dem Namensschild des eigenen Bosses (nur aktuelle HP). Max-HP = höchster gesehener Wert,
 * wenn der Boss frisch gesehen wurde, sonst mindestens der Tabellenwert der Stufe.
 */
public final class BossBar {
   private static final int W = 182;
   private static final int H = 36;
   /** Max-HP je Stufe 1–5 (Hypixel-Wiki, Stand 2026; 0 = unbekannt → nur gesehener Wert). */
   private static final double[][] MAX = {
      {500, 20_000, 400_000, 1_500_000, 10_000_000},   // REVENANT
      {750, 30_000, 900_000, 2_400_000, 0},            // TARANTULA
      {2_000, 40_000, 750_000, 2_000_000, 0},          // SVEN
      {300_000, 12_000_000, 50_000_000, 210_000_000, 0}, // VOIDGLOOM
      {2_500_000, 10_000_000, 45_000_000, 150_000_000, 0}, // INFERNO
      {625, 1_100, 2_400, 3_000, 3_600}                // RIFTSTALKER
   };

   private static int bossId = -1;
   private static double maxSeen = 0.0;
   /** Volle HP vom Schild des Bosses, -1 = steht nicht da. */
   private static double label = -1.0;
   private static boolean fresh = false;
   private static double ghost = -1.0;
   private static double lastP = -1.0;
   private static long hitAt = 0L;
   private static long lastFrame = 0L;

   private BossBar() {
   }

   static double parse(String s) {
      if (s == null) {
         return -1.0;
      }
      String t = s.replace("❤", "").replace(",", "").trim();
      if (t.isEmpty() || t.endsWith("Hits")) {
         return -1.0;
      }
      double mul = 1.0;
      char c = Character.toLowerCase(t.charAt(t.length() - 1));
      if (c == 'k' || c == 'm' || c == 'b') {
         mul = c == 'k' ? 1e3 : (c == 'm' ? 1e6 : 1e9);
         t = t.substring(0, t.length() - 1);
      }
      try {
         return Double.parseDouble(t) * mul;
      } catch (NumberFormatException e) {
         return -1.0;
      }
   }

   static double tableMax(SlayerType t, int tier) {
      if (t == null || tier < 1 || tier > 5 || t.ordinal() >= MAX.length) {
         return 0.0;
      }
      return MAX[t.ordinal()][tier - 1];
   }

   /** Anteil 0..1 aus aktueller HP; merkt sich die Max-HP pro Boss-Entity. */
   private static double hpPct(Entities.Target b, double hp) {
      int id = b.mob.getId();
      if (id != bossId) {
         bossId = id;
         maxSeen = 0.0;
         ghost = -1.0;
         lastP = -1.0;
         // Frisch gespawnt (≤ 3 s) → der erste Wert ist die volle HP, Tabelle nicht nötig.
         fresh = Slayer.bossSpawnAt > 0L && System.currentTimeMillis() - Slayer.bossSpawnAt < 3000L;
      }
      // Das Schild zeigt die volle HP („143.2M/210M❤“). Tabelle und höchster gesehener Wert nur, wenn sie dort fehlt.
      label = parse(b.max);
      maxSeen = Math.max(maxSeen, hp);
      double max = maxFor(hp);
      return max <= 0.0 ? 1.0 : Math.max(0.0, Math.min(1.0, hp / max));
   }

   static double maxFor(double hp) {
      return label > 0.0 ? Math.max(label, hp) : fresh ? maxSeen : Math.max(maxSeen, tableMax(Slayer.type, Slayer.tier));
   }

   public static void render(GuiGraphicsExtractor g, Font f, int vw) {
      if (!Config.D.bossBar || !Slayer.questActive && Slayer.status != Slayer.Status.BOSS) {
         bossId = -1;
         return;
      }

      SlayerType t = Slayer.type != null ? Slayer.type : Slayer.lastType;
      int col = t != null ? t.color : -1750963;
      long now = System.currentTimeMillis();
      double dt = lastFrame == 0L ? 0.016 : Math.min(0.1, (now - lastFrame) / 1000.0);
      lastFrame = now;
      boolean boss = Slayer.status == Slayer.Status.BOSS;
      boolean spawning = Slayer.bossSpawning();
      Entities.Target b = boss ? Entities.ownBoss : null;

      String title = (t == null ? "Slayer" : t.display) + (Slayer.tier > 0 ? " " + Slayer.roman(Slayer.tier) : "");
      String state;
      int stateCol;
      double p;
      String barText;
      int barCol;
      String left;
      String right = "";

      if (boss) {
         state = Theme.tr("KAMPF", "FIGHT");
         stateCol = -43691;
         left = Theme.tr("Kill-Zeit ", "Kill time ") + Theme.secs(Slayer.bossSpawnAt > 0L ? now - Slayer.bossSpawnAt : 0L);
         double hp = b == null ? -1.0 : parse(b.hp);
         if (b != null && b.timer != null && !b.timer.isEmpty()) {
            right = "§e⌛ " + b.timer;
         }
         if (hp >= 0.0) {
            p = hpPct(b, hp);
            double max = maxFor(hp);
            barText = Slayer.fmt(hp) + (max > hp ? " §7/ " + Slayer.fmt(max) : "") + " §c❤";
            barCol = hpColor(p);
         } else if (b != null && !b.hp.isEmpty()) {
            // Hit-Phase (z. B. Voidgloom-Schild): nur die Treffer anzeigen.
            p = 1.0;
            barText = "§d" + b.hp;
            barCol = -43521;
         } else {
            p = 0.0;
            barText = "§7" + Theme.tr("Boss nicht in Sicht", "Boss not in sight");
            barCol = -10656384;
         }
      } else if (Slayer.status == Slayer.Status.SLAIN) {
         state = Theme.tr("BESIEGT", "SLAIN");
         stateCol = barCol = 0xFF55E07A;
         bossId = -1;
         p = 1.0;
         barText = Theme.tr("Boss besiegt", "Boss slain");
         left = Slayer.lastKillMs > 0L ? Theme.tr("Kill-Zeit ", "Kill time ") + Theme.secs(Slayer.lastKillMs) : "";
      } else {
         state = spawning ? Theme.tr("SPAWNT", "SPAWNING") : Theme.tr("GRINDEN", "GRINDING");
         stateCol = spawning ? -43691 : -7892824;
         bossId = -1;
         p = Math.max(0.0, Slayer.progressPct);
         double a = Slayer.combatA;
         double c = Slayer.combatB;
         if (Slayer.progressPct < 0.0 || c <= 0.0) {
            barText = "§7" + Theme.tr("Fortschritt unbekannt", "Progress unknown");
         } else if (Slayer.killsMode) {
            barText = Slayer.fmt(a) + " / " + Slayer.fmt(c) + " Kills";
         } else {
            barText = Slayer.fmt(Math.min(c, a + Slayer.combatExtra)) + " / " + Slayer.fmt(c) + " XP";
         }
         barCol = spawning ? Theme.alpha(-43691, 192 + (int)(63.0 * Math.abs(Math.sin(now / 160.0)))) : col;
         left = Slayer.questStartAt > 0L ? Theme.tr("Quest ", "Quest ") + Theme.time(now - Slayer.questStartAt) : "";
         right = spawning ? Theme.tr("§c§lBoss kommt!", "§c§lBoss incoming!") : "";
      }

      // Schadens-Spur: weiße Spur, die der echten HP verzögert folgt.
      if (ghost < 0.0 || p > ghost) {
         ghost = p;
      }
      if (lastP >= 0.0 && p < lastP - 1e-6) {
         hitAt = now;
      }
      lastP = p;
      if (now - hitAt > 350L) {
         ghost += (p - ghost) * Math.min(1.0, dt * 4.0);
      }

      int x = (vw - W) / 2;
      int y = 4;
      float os = Hud.base();
      float ovh = net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight() / os;
      if (!net.skynet.common.Overlays.begin(g, "slayer_bossbar", os, x, y, W, H, vw, ovh)) {
         return;
      }
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      float flash = Math.max(0.0F, 1.0F - (float)(now - hitAt) / 250.0F);
      int border = boss ? Theme.alpha(lerp(-13945515, -43691, flash), 255) : (spawning ? -43691 : -13945515);
      Theme.box(g, 0, 0, W, H, Theme.alpha(-15789022, 225), border);
      g.fillGradient(2, 2, W - 2, 14, Theme.alpha(col, 46), Theme.alpha(col, 0));
      g.fill(3, 1, W - 3, 2, col);
      if (t != null) {
         long ti0 = System.nanoTime();
         ItemTex.draw(g, t.iconId, null, 4, 3, 12, col);
         net.skynet.Safe.took("slayer bossbar: icon", ti0);
      }

      int sw = f.width(state);
      g.text(f, Theme.fit(f, title, W - 26 - sw - 6), 19, 4, col, true);
      g.text(f, state, W - 5 - sw, 4, stateCol, true);

      int bx = 4;
      int by = 16;
      int bw = W - 8;
      int bh = 9;
      g.fill(bx - 1, by - 1, bx + bw + 1, by + bh + 1, -16447732);
      g.fill(bx, by, bx + bw, by + bh, Theme.alpha(barCol, 36));
      int gw = (int)(bw * Math.max(0.0, Math.min(1.0, ghost)));
      int fw = (int)(bw * Math.max(0.0, Math.min(1.0, p)));
      if (gw > fw) {
         g.fill(bx + fw, by, bx + gw, by + bh, Theme.alpha(16777215, 110 + (int)(100.0F * flash)));
      }
      if (fw > 0) {
         g.fillGradient(bx, by, bx + fw, by + bh, lighten(barCol, 0.3F), barCol);
         g.fill(bx, by, bx + fw, by + 1, Theme.alpha(16777215, 100));
         int sx = (int)(now / 7L % (bw + 40)) - 20;
         if (sx > 0 && sx < fw) {
            g.fill(bx + sx, by, bx + Math.min(fw, sx + 5), by + bh, Theme.alpha(16777215, 48));
         }
      }
      // feine Viertel-Markierungen
      for (int q = 1; q < 4; q++) {
         g.fill(bx + bw * q / 4, by, bx + bw * q / 4 + 1, by + bh, Theme.alpha(-16777216, 70));
      }
      int tw = f.width(barText);
      g.text(f, barText, bx + (bw - tw) / 2, by + 1, -1, true);

      if (!left.isEmpty()) {
         g.text(f, Theme.fit(f, left, bw / 2), 5, 27, -7892824, false);
      }
      if (!right.isEmpty()) {
         int rw = f.width(right);
         g.text(f, right, W - 5 - rw, 27, -1446409, false);
      }
      long td0 = System.nanoTime();
      Deco.draw(g, t, W, H, false);
      net.skynet.Safe.took("slayer bossbar: deco", td0);
      g.pose().popMatrix();
      net.skynet.common.Overlays.end(g);
   }

   /** Grün → Gelb → Rot je nach Rest-HP. */
   static int hpColor(double p) {
      int r;
      int gr;
      if (p > 0.5) {
         r = (int)(255 * (1.0 - p) * 2.0);
         gr = 220;
      } else {
         r = 255;
         gr = (int)(220 * p * 2.0);
      }
      return 0xFF000000 | Math.min(255, r) << 16 | Math.min(255, gr) << 8 | 0x30;
   }

   private static int lerp(int a, int b, float k) {
      int r = (int)((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * k);
      int gg = (int)((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * k);
      int bb = (int)((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * k);
      return 0xFF000000 | r << 16 | gg << 8 | bb;
   }

   private static int lighten(int c, float k) {
      int a = c >>> 24;
      int r = c >> 16 & 0xFF;
      int gr = c >> 8 & 0xFF;
      int b = c & 0xFF;
      r += (int)((255 - r) * k);
      gr += (int)((255 - gr) * k);
      b += (int)((255 - b) * k);
      return a << 24 | r << 16 | gr << 8 | b;
   }
}
