package net.skynet.slayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.Safe;
import net.skynet.common.Prices;

public final class Hud {
   public static final int STATS = 0;
   public static final int QUEST = 1;
   public static final int MINI = 2;
   public static final int MINI_W = 192;
   public static final int MINI_H = 108;
   public static final int MINI_VW = 480;
   public static final int MINI_VH = 270;
   public static volatile net.skynet.common.SpinScreen mini = null;
   /** Reveal, der nach einem Mini-Roll im selben kleinen Fenster weiterläuft. */
   public static volatile RevealScreen miniReveal = null;

   public static boolean miniBusy() {
      net.skynet.common.SpinScreen m = mini;
      RevealScreen r = miniReveal;
      if (r != null && r.miniDone()) {
         miniReveal = null;
         r = null;
      }

      return m != null && !m.miniDone() || r != null;
   }
   private static final int WIDTH = 168;
   public static final int MIN_W = 120;
   public static final int MAX_W = 300;
   private static final Hud.Row SEP = new Hud.Row(2, null, null, 0, 0.0, null);
   private static double shown = -1.0;
   private static double lastTarget = -1.0;
   private static double gainAmt = 0.0;
   private static long gainAt = 0L;
   private static long lastFrame = 0L;
   private static double[] money = new double[]{0.0, 0.0, 0.0};
   private static long moneyAt = 0L;
   private static SlayerType moneyFor = null;
   private static List<Profit.Earn> earns = List.of();

   private Hud() {
   }

   public static float base() {
      Minecraft mc = Minecraft.getInstance();
      return (float)Math.min(1.0, Config.D.hudScale / (double)mc.getWindow().getGuiScale());
   }

   public static void render(GuiGraphicsExtractor g, float pt) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         float s = base();
         int vw = (int)(mc.getWindow().getGuiScaledWidth() / s);
         int vh = (int)(mc.getWindow().getGuiScaledHeight() / s);
         // im Chat bleiben die Fenster stehen (dort gibt es Pause und Reset)
         boolean screenOpen = mc.gui.screen() != null && !(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen);
         g.pose().pushMatrix();
         g.pose().scale(s, s);
         if (mc.gui.screen() == null) {
            Markers.draw(g, vw, vh, pt);
         }

         if (!screenOpen) {
            boolean active = (Slayer.questActive || Slayer.recentlyActive()) && !Slayer.idle();
            int[] stats = null;
            if (Config.D.statsPanel && (active || Config.D.statsAlways && Slayer.lastType != null)) {
               stats = draw(g, mc.font, 0, vw, vh, null, false);
               net.skynet.common.Spots.used("slayer_stats", 0, stats, s);
            }

            int[] quest = null;
            if (Config.D.hud && active) {
               quest = draw(g, mc.font, 1, vw, vh, stats, false);
               net.skynet.common.Spots.used("slayer_quest", 0, quest, s);
            }

            Safe.run("slayer session", Session::update);
            if (Config.D.profitChart && (active || net.skynet.common.Sessions.keep("slayer"))) {
               int[] q = quest;
               Safe.run("slayer chart", () -> drawChart(g, mc.font, vw, vh, q, s));
            }

            // Boss-Leiste oben mittig (HP im Kampf, sonst Fortschritt).
            if (active) {
               Safe.run("slayer bossbar", () -> BossBar.render(g, mc.font, vw));
            }
         }

         if (miniBusy()) {
            draw(g, mc.font, 2, vw, vh, null, false);
         }

         g.pose().popMatrix();
      }
   }

   public static float scaleOf(int el) {
      return el == 0 ? Config.D.statsScale : (el == 2 ? Config.D.miniScale : Config.D.questScale);
   }

   private static Hud.Layout layout(Font f, int el, boolean preview) {
      if (el == 0) {
         return stats(f, preview);
      } else {
         return el == 1 ? quest(f, preview) : new Hud.Layout(192, 108, g -> paintMini(g, f, preview));
      }
   }

   private static void paintMini(GuiGraphicsExtractor g, Font f, boolean preview) {
      net.skynet.common.SpinScreen m = mini;
      RevealScreen r = miniReveal;
      Theme.box(g, -1, -1, 194, 110, -1073017322, Theme.alpha(-1750963, 176));
      if ((m != null || r != null) && !preview) {
         g.enableScissor(0, 0, 192, 108);
         g.pose().pushMatrix();
         g.pose().scale(0.4F, 0.4F);
         if (r != null && !r.miniDone()) {
            r.renderMini(g);
         } else if (m != null && !m.miniDone()) {
            m.renderMini(g, 0.0F);
         }
         g.pose().popMatrix();
         g.disableScissor();
      } else {
         String a = "Mini-Spin";
         String b = Theme.tr("Party-Drop während deines Bosses", "Party drop during your boss");
         g.text(f, a, 96 - f.width(a) / 2, 44, -18905, true);
         String bf = Theme.fit(f, b, 184);
         g.text(f, bf, 96 - f.width(bf) / 2, 56, -7892824, false);
      }
   }

   public static int widthOf(int el) {
      if (el == 2) {
         return 192;
      }

      int w = el == 0 ? Config.D.statsW : Config.D.questW;
      return w <= 0 ? 168 : Math.max(120, Math.min(300, w));
   }

   public static void setWidth(int el, int w) {
      if (el != 2) {
         w = Math.max(120, Math.min(300, w));
         if (el == 0) {
            Config.D.statsW = w;
         } else {
            Config.D.questW = w;
         }
      }
   }

   public static void setScale(int el, float s) {
      s = Math.max(0.4F, Math.min(3.0F, s));
      if (el == 0) {
         Config.D.statsScale = s;
      } else if (el == 2) {
         Config.D.miniScale = s;
      } else {
         Config.D.questScale = s;
      }
   }

   public static int[] size(Font f, int el, boolean preview) {
      Hud.Layout l = layout(f, el, preview);
      return l == null ? new int[]{0, 0} : new int[]{l.w, l.h};
   }

   public static int[] position(int el, int vw, int vh, int w, int h, int[] statsRect) {
      float sc = scaleOf(el);
      int sw = (int)(w * sc);
      int sh = (int)(h * sc);
      int m = 8;
      float fx = el == 0 ? Config.D.statsX : (el == 2 ? Config.D.miniX : Config.D.questX);
      float fy = el == 0 ? Config.D.statsY : (el == 2 ? Config.D.miniY : Config.D.questY);
      int x;
      int y;
      if (fx >= 0.0F && fy >= 0.0F) {
         x = (int)(fx * vw);
         y = (int)(fy * vh);
      } else if (el == 2) {
         x = m;
         y = (vh - sh) / 2;
      } else if (el == 0) {
         x = vw - sw - m;
         y = m;
      } else {
         x = Config.D.hudCorner % 2 == 0 ? m : vw - sw - m;
         y = Config.D.hudCorner < 2 ? m + 22 : vh - sh - m - 44;
         if (Config.D.hudCorner == 1 && statsRect != null && Config.D.statsX < 0.0F) {
            y = statsRect[1] + statsRect[3] + 6;
         }
      }

      x = Math.max(0, Math.min(vw - sw, x));
      y = Math.max(0, Math.min(vh - sh, y));
      if (el != 2 && (fx < 0.0F || fy < 0.0F)) {
         // Automatische Lage: dem Diana-Kasten ausweichen, zuerst zur Mitte hin (darunter sitzt oft das Scoreboard)
         int[] d = net.skynet.diana.HudSpot.rect(base());
         if (d != null && x < d[0] + d[2] && x + sw > d[0] && y < d[1] + d[3] && y + sh > d[1]) {
            boolean right = d[0] + d[2] / 2 > vw / 2;
            int nx = right ? d[0] - sw - 6 : d[0] + d[2] + 6;
            int gap = right ? nx - vw / 2 : vw / 2 - nx - sw;
            if (gap >= 8) {
               x = nx;
               if (gap < 100) {
                  y = Math.max(y, 44); // schmales Fenster: unter die Boss-Leiste
               }
            } else {
               y = Math.max(0, Math.min(vh - sh, d[1] + d[3] + 6));
            }
         }
      }
      return new int[]{x, y, sw, sh};
   }

   public static int[] draw(GuiGraphicsExtractor g, Font f, int el, int vw, int vh, int[] statsRect, boolean preview) {
      Hud.Layout l = layout(f, el, preview);
      if (l == null) {
         return null;
      }

      int[] r = position(el, vw, vh, l.w, l.h, statsRect);
      float sc = scaleOf(el);
      g.pose().pushMatrix();
      g.pose().translate(r[0], r[1]);
      g.pose().scale(sc, sc);
      l.paint.draw(g);
      g.pose().popMatrix();
      return r;
   }

   /** Session-Panel direkt unter dem Quest-Kasten (gleiche Breite/Skalierung); passt es nicht, darüber. */
   private static void drawChart(GuiGraphicsExtractor g, Font f, int vw, int vh, int[] quest, float s) {
      SlayerType t = Slayer.type != null ? Slayer.type : Slayer.lastType;
      int col = t != null ? t.color : -1750963;
      double p = Session.profit();
      double ph = Session.perHour(p);
      int k = Session.kills();
      List<Hud.Row> rows = new ArrayList<>();
      rows.add(new Hud.Row(7, null, null, col, 0.0, null));
      rows.add(kv("Profit", (p >= 0.0 ? "+" : "") + Prices.coins(p), p >= 0.0 ? -10390 : -43691));
      rows.add(kv(Theme.tr("Ø pro Boss", "Avg per boss"), k > 0 ? Prices.coins(p / k) : "–"));
      double kh = Session.perHour(k);
      rows.add(kv(Theme.tr("Bosse / h", "Bosses / h"), Double.isNaN(kh) ? "–" : String.format(Locale.ROOT, "%.1f", kh)));
      long xp = t == null ? 0L : t.killXp(Slayer.tier > 0 ? Slayer.tier : 4);
      if (xp > 0L && !Double.isNaN(kh)) {
         rows.add(kv("Slayer-XP / h", Slayer.fmt(kh * xp), -10390));
      }
      String sub = Double.isNaN(ph)
         ? Theme.tr("§7sammelt Daten…", "§7collecting data…")
         : (ph >= 0.0 ? "§a+" : "§c") + Prices.coins(ph) + " / h";
      Hud.Layout l = box(f, 1, null, (net.skynet.common.Sessions.paused("slayer") ? "§6" + Theme.tr("Pausiert", "Paused") + " · " : "Session · ") + Theme.time(Session.activeMs()), sub, col, -13945515, rows, null);
      float sc = scaleOf(1);
      int sw = (int)(l.w * sc);
      int sh = (int)(l.h * sc);
      int x;
      int y;
      if (quest != null) {
         x = quest[0];
         y = quest[1] + quest[3] + 4;
         if (y + sh > vh) {
            y = quest[1] - sh - 4;
         }
      } else {
         x = Config.D.hudCorner % 2 == 0 ? 8 : vw - sw - 8;
         y = 30;
      }
      x = Math.max(0, Math.min(vw - sw, x));
      y = Math.max(0, Math.min(vh - sh, y));
      net.skynet.common.Sessions.drawn("slayer", Math.round(x * s), Math.round(y * s), Math.round(sw * s), Math.round(sh * s), sc * s);
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(sc, sc);
      l.paint.draw(g);
      g.pose().popMatrix();
   }

   private static Hud.Row kv(String l, String v, int c) {
      return new Hud.Row(0, l, v, c, 0.0, null);
   }

   private static Hud.Row kv(String l, String v) {
      return kv(l, v, -1446409);
   }

   private static Hud.Row barRow(double p, int c) {
      return new Hud.Row(1, null, null, c, p, null);
   }

   private static Hud.Row text(String s) {
      return new Hud.Row(3, s, null, -1446409, 0.0, null);
   }

   private static Hud.Layout box(Font f, int el, String icon, String title, String sub, int col, int border, List<Hud.Row> rows, Runnable before) {
      int h = 28;

      while (!rows.isEmpty() && rows.get(rows.size() - 1).kind == 2) {
         rows.remove(rows.size() - 1);
      }

      for (Hud.Row r : rows) {
         h += r.height();
      }

      h += 5;
      int H = h;
      int W = widthOf(el);
      return new Hud.Layout(W, H, g -> {
         if (before != null) {
            before.run();
         }

         Theme.box(g, 0, 0, W, H, Theme.alpha(-15789022, 230), Theme.alpha(border, 255));
         g.fillGradient(2, 2, W - 2, 22, Theme.alpha(col, 38), Theme.alpha(col, 0));
         g.fill(3, 1, W - 3, 2, col);
         if (icon != null) {
            long ti0 = System.nanoTime();
            ItemTex.draw(g, icon, null, 6, 5, 16, col);
            net.skynet.Safe.took("slayer hud: box icon", ti0);
         }

         // rechts oben bleibt Platz für die Slayer-Deko
         int tw = Config.D.hudDeco ? W - 54 : W - 32;
         g.text(f, Theme.fit(f, title, tw), 26, 5, col, true);
         g.text(f, Theme.fit(f, sub, tw), 26, 15, -1446409, false);
         int y = 28;
         int x0 = 7;
         int x1 = W - 7;

         for (Hud.Row r : rows) {
            switch (r.kind) {
               case 0:
                  if (r.value == null) {
                     int vwx = 0;
                  } else {
                     f.width(r.value);
                  }

                  String v = r.value == null ? "" : Theme.fit(f, r.value, x1 - x0 - Math.min(f.width(r.label), 64) - 6);
                  int var18 = f.width(v);
                  g.text(f, Theme.fit(f, r.label, x1 - x0 - var18 - 6), x0, y, -7892824, false);
                  g.text(f, v, x1 - var18, y, r.color, false);
                  break;
               case 1:
                  g.fill(x0, y + 1, x1, y + 4, Theme.alpha(r.color, 48));
                  g.fill(x0, y + 1, x0 + (int)((x1 - x0) * Math.max(0.0, Math.min(1.0, r.pct))), y + 4, r.color);
                  break;
               case 2:
                  g.fill(x0, y + 3, x1, y + 4, Theme.alpha(-13945515, 255));
                  break;
               case 3:
                  g.text(f, Theme.fit(f, r.label, x1 - x0), x0, y, r.color, false);
                  break;
               case 4:
                  long tr0 = System.nanoTime();
                  ItemTex.draw(g, r.id, r.label, x0, y - 1, 10, r.color);
                  net.skynet.Safe.took("slayer hud: row icons", tr0);
                  int vw = f.width(r.value);
                  g.text(f, Theme.fit(f, r.label, x1 - x0 - 14 - vw - 4), x0 + 13, y, r.color, false);
                  g.text(f, r.value, x1 - vw, y, -1446409, false);
                  break;
               case 5:
                  bar(g, f, x0, y + 9, x1 - x0, 6, r.color, r.pct > 0.0);
                  break;
               case 7:
                  long tc0 = System.nanoTime();
                  Session.draw(g, x0, y, x1 - x0, 30);
                  net.skynet.Safe.took("slayer hud: session chart", tc0);
                  break;
               case 6: {
                  // Profit-Zeile: Icon, „Anzahl x“ grau, Name in Rang-Farbe, Coins rechts, Anteil-Balken darunter.
                  int cut = r.value.indexOf('|');
                  String cnt = r.value.substring(0, cut);
                  String coins = r.value.substring(cut + 1);
                  long tr1 = System.nanoTime();
                  ItemTex.draw(g, r.id, r.label, x0, y - 1, 10, r.color);
                  net.skynet.Safe.took("slayer hud: row icons", tr1);
                  int cw = f.width(coins);
                  int nx = x0 + 13;
                  if (!cnt.isEmpty()) {
                     g.text(f, cnt, nx, y, -7892824, false);
                     nx += f.width(cnt);
                  }
                  g.text(f, Theme.fit(f, r.label, x1 - nx - cw - 4), nx, y, r.color, false);
                  g.text(f, coins, x1 - cw, y, -10390, false);
                  int bw = (int)((x1 - x0 - 13) * Math.max(0.02, Math.min(1.0, r.pct)));
                  g.fill(x0 + 13, y + 9, x0 + 13 + bw, y + 10, Theme.alpha(r.color, 150));
               }
            }

            y += r.height();
         }

         try {
            long td0 = System.nanoTime();
            Deco.draw(g, Slayer.type != null ? Slayer.type : Slayer.lastType, W, H, true);
            net.skynet.Safe.took("slayer hud: deco", td0);
         } catch (Throwable ex) {
            // Deko darf nie das HUD (und den verschobenen Pose-Stack für Music & Co.) mitreißen.
         }
      });
   }

   private static String n(long v) {
      return String.format(Locale.ROOT, "%,d", v);
   }

   private static String pctStr(double p) {
      if (p >= 10.0) {
         return String.format(Locale.ROOT, "%.1f%%", p);
      } else if (p >= 1.0) {
         return String.format(Locale.ROOT, "%.2f%%", p);
      } else {
         return p >= 0.01 ? String.format(Locale.ROOT, "%.3f%%", p) : String.format(Locale.ROOT, "%.4f%%", p);
      }
   }

   private static Hud.Layout stats(Font f, boolean preview) {
      SlayerType t = Slayer.type != null ? Slayer.type : Slayer.lastType;
      if (t == null && preview) {
         t = SlayerType.REVENANT;
      }

      if (t == null) {
         return null;
      }

      Config.Stat s = Config.stat(t);
      int col = t.color;
      List<Hud.Row> rows = new ArrayList<>();
      if (s.level < 0) {
         rows.add(kv("LVL", Theme.tr("nach dem nächsten Kill", "after next kill"), -10656384));
      } else {
         rows.add(kv(t.mob + " LVL " + s.level, s.xp >= 0L ? (s.estimated > 0L ? "≈" : "") + Slayer.fmt(s.xp) + " XP" : "? XP", -10390));
      }

      if (s.lbRank != null && !s.lbRank.isEmpty()) {
         rows.add(kv("Leaderboard", s.lbRank, -10696449));
      }

      long[] lvls = t.levels();
      if (s.maxed) {
         rows.add(barRow(1.0, -18905));
         rows.add(kv(Theme.tr("Level", "Level"), "MAX", -18905));
      } else if (s.level >= 0 && s.toNext >= 0L && s.level < lvls.length) {
         long lo = s.level == 0 ? 0L : lvls[s.level - 1];
         long hi = lvls[s.level];
         rows.add(barRow(hi > lo ? (double)(hi - s.toNext - lo) / (hi - lo) : 0.0, col));
         rows.add(kv("→ LVL " + (s.level + 1), Slayer.fmt(s.toNext) + " XP"));
         long per = t.killXp(Slayer.tier > 0 ? Slayer.tier : 4);
         if (per > 0L) {
            rows.add(kv(Theme.tr("Kills bis dahin", "Kills to go"), "~" + n((s.toNext + per - 1L) / per)));
         }
      }

      if (s.rngStored >= 0L || s.rngGoal > 0L) {
         rows.add(SEP);
         rows.add(kv("RNG-Meter", s.rngItem != null && !s.rngItem.isEmpty() ? s.rngItem : "?", -43521));
         if (s.rngGoal > 0L) {
            double p = Math.max(0.0, Math.min(1.0, (double)Math.max(0L, s.rngStored) / s.rngGoal));
            rows.add(kv(String.format(Locale.ROOT, "%.1f%%", p * 100.0), Slayer.fmt(Math.max(0L, s.rngStored)) + " / " + Slayer.fmt(s.rngGoal)));
            rows.add(barRow(p, -43521));
         } else {
            rows.add(kv("XP", Slayer.fmt(s.rngStored)));
         }

         double c = Slayer.rngChance(s);
         if (c >= 100.0) {
            rows.add(kv(Theme.tr("Drop-Chance", "Drop chance"), Theme.tr("GARANTIERT", "GUARANTEED"), -18905));
         } else if (c > 0.0) {
            rows.add(kv(Theme.tr("Drop-Chance", "Drop chance"), pctStr(c), -13315175));
            rows.add(kv(Theme.tr("Basis", "Base"), pctStr(s.rngOdds) + String.format(Locale.ROOT, " · ×%.2f", c / s.rngOdds), -10656384));
         } else {
            rows.add(kv(Theme.tr("Drop-Chance", "Drop chance"), Theme.tr("Menü öffnen", "open menu"), -10656384));
         }
      }

      rows.add(SEP);
      rows.add(kv("Boss-Kills", n(Slayer.kills(t))));
      rows.add(kv(Theme.tr("Sitzung", "Session"), n(Slayer.sessionKills)));
      // Performance: die Drop-Zusammenfassung nur neu berechnen, wenn sich die Drop-Liste geändert hat (vorher jeden Frame über alle Drops).
      String dropKey = t.name() + ":" + Config.D.drops.size() + ":" + Drops.veilGen + ":" + System.identityHashCode(Config.D.drops);
      List<Hud.DropSum> drops;
      if (dropKey.equals(dropSumKey) && dropSumCache != null) {
         drops = dropSumCache;
      } else {
         drops = dropSums(t);
         dropSumKey = dropKey;
         dropSumCache = drops;
      }

      rows.add(SEP);
      if (drops.isEmpty()) {
         rows.add(text(Theme.tr("§8Noch keine Drops", "§8No drops yet")));
      }

      int max = 6;

      for (int i = 0; i < Math.min(max, drops.size()); i++) {
         Hud.DropSum d = drops.get(i);
         rows.add(new Hud.Row(4, d.name, "x" + d.count, SkyItems.rankColor(d.rank), 0.0, d.id));
      }

      if (drops.size() > max) {
         rows.add(text("§8+" + (drops.size() - max) + Theme.tr(" weitere (N)", " more (N)")));
      }

      // Fragments: eigene Kategorie unter einem Strich, kein RNG-Drop.
      Fragments.Frag fr = Fragments.of(t);
      if (fr != null) {
         int fc = Fragments.count(t);
         rows.add(SEP);
         rows.add(new Hud.Row(4, fr.name(), "x" + fc, fc > 0 ? -2263842 : -10656384, 0.0, SkyItems.idOf(fr.name())));
      }

      String title = t.display + (Slayer.tier > 0 && t == Slayer.type ? " " + Slayer.roman(Slayer.tier) : "");
      String sub = Slayer.questActive && t == Slayer.type ? Theme.tr("§aläuft gerade", "§aactive now") : Theme.tr("§7zuletzt gespielt", "§7last played");
      return box(f, 0, t.iconId, title, sub, col, -13945515, rows, null);
   }

   private static String dropSumKey = null;
   private static List<Hud.DropSum> dropSumCache = null;
   private static String killKey = null;
   private static long[] killCache = new long[3];

   /** [Ø Spawn, Ø Kill, Bestzeit] – gecacht, bis ein neuer Kill dazukommt. */
   private static long[] killStats(SlayerType t, int tier) {
      String k = (t == null ? "-" : t.name()) + ":" + tier + ":" + Config.D.kills.size() + ":" + Slayer.lastKillMs;
      if (!k.equals(killKey)) {
         killKey = k;
         killCache = new long[]{Slayer.avgSpawn(t, tier), Slayer.avgKill(t, tier), Slayer.bestKill(t, tier)};
      }

      return killCache;
   }

   private static List<Hud.DropSum> dropSums(SlayerType t) {
      Map<String, int[]> cnt = new LinkedHashMap<>();
      Map<String, String> ids = new HashMap<>();

      for (Config.Drop d : Config.D.drops) {
         if (t.name().equals(d.slayer) && !Drops.veiled(d)) {
            int[] cc = cnt.computeIfAbsent(d.name, k -> new int[2]);
            cc[0] += Math.max(1, d.count);
            cc[1] = Math.max(cc[1], d.rank);
            ids.put(d.name, d.id);
         }
      }

      List<Hud.DropSum> drops = new ArrayList<>();

      for (Entry<String, int[]> e : cnt.entrySet()) {
         drops.add(new Hud.DropSum(e.getKey(), ids.get(e.getKey()), e.getValue()[1], e.getValue()[0]));
      }

      // Dyes sind die seltensten Drops -> immer ganz oben, danach nach Rang und Anzahl.
      drops.sort((a, b) -> {
         boolean da = a.name != null && a.name.endsWith(" Dye");
         boolean db = b.name != null && b.name.endsWith(" Dye");
         if (da != db) {
            return da ? -1 : 1;
         }

         return a.rank != b.rank ? b.rank - a.rank : b.count - a.count;
      });
      return drops;
   }

   private static void animate(double target) {
      long now = System.currentTimeMillis();
      double dt = lastFrame == 0L ? 0.016 : Math.min(0.1, (now - lastFrame) / 1000.0);
      lastFrame = now;
      if (target < 0.0) {
         shown = -1.0;
         lastTarget = -1.0;
      } else {
         if (shown < 0.0 || target < lastTarget - 0.05) {
            shown = target;
         }

         if (lastTarget >= 0.0 && target > lastTarget + 1.0E-6) {
            gainAmt = (target - lastTarget) * Math.max(0.0, Slayer.combatB);
            gainAt = now;
         }

         lastTarget = target;
         shown = shown + (target - shown) * Math.min(1.0, dt * 7.0);
         if (Math.abs(target - shown) < 5.0E-4) {
            shown = target;
         }
      }
   }

   private static void bar(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h, int col, boolean spawning) {
      long now = System.currentTimeMillis();
      double p = Math.max(0.0, Math.min(1.0, shown));
      double t = Math.max(0.0, Math.min(1.0, lastTarget));
      float flash = Math.max(0.0F, 1.0F - (float)(now - gainAt) / 450.0F);
      g.fill(x - 1, y - 1, x + w + 1, y + h + 1, -16447732);
      g.fill(x, y, x + w, y + h, Theme.alpha(col, 40));
      if (t > p) {
         g.fill(x + (int)(w * p), y, x + (int)(w * t), y + h, Theme.alpha(16777215, 80 + (int)(96.0F * flash)));
      }

      int fw = (int)(w * p);
      int c = spawning ? Theme.alpha(-43691, 192 + (int)(63.0 * Math.abs(Math.sin(now / 160.0)))) : col;
      if (fw > 0) {
         g.fillGradient(x, y, x + fw, y + h, lighten(c, 0.35F), c);
         g.fill(x, y, x + fw, y + 1, Theme.alpha(16777215, 112));
         int sx = (int)(now / 6L % (w + 40)) - 20;
         if (sx > 0 && sx < fw) {
            g.fill(x + sx, y, x + Math.min(fw, sx + 6), y + h, Theme.alpha(16777215, 64));
         }

         int tipA = 144 + (int)(111.0F * flash);
         g.fill(x + fw - 2, y - 1, x + fw, y + h + 1, Theme.alpha(16777215, tipA));
         if (flash > 0.0F) {
            for (int k = 1; k <= 4; k++) {
               g.fill(x + fw - 2 - k * 2, y - k, x + fw + k, y + h + k, Theme.alpha(col, (int)(48.0F * flash * (5 - k) / 4.0F)));
            }
         }
      }

      if (gainAmt > 0.0 && now - gainAt < 900L) {
         float a = 1.0F - (float)(now - gainAt) / 900.0F;
         String s = Slayer.killsMode
            ? "+" + Math.round(gainAmt) + " Kill" + (Slayer.xpPerKill > 0.0 ? " · +" + Slayer.fmt(Math.round(gainAmt * Slayer.xpPerKill)) + " XP" : "")
            : "+" + Slayer.fmt(Math.round(gainAmt)) + " XP";
         int ty = y - 9 - (int)((1.0F - a) * 3.0F);
         g.text(f, s, Math.min(x + w - f.width(s), Math.max(x, x + fw - f.width(s) / 2)), ty, Theme.alpha(-8585296, (int)(255.0F * a)), true);
      }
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

   private static Hud.Layout quest(Font f, boolean preview) {
      SlayerType t = Slayer.type != null ? Slayer.type : Slayer.lastType;
      int col = t != null ? t.color : -1750963;
      long now = System.currentTimeMillis();
      boolean spawning = Slayer.bossSpawning();
      String title = (t == null ? "Slayer" : t.display) + (Slayer.tier > 0 ? " " + Slayer.roman(Slayer.tier) : "");
      String var10000;
      if (spawning) {
         var10000 = Theme.tr("§c§lBoss spawnt…", "§c§lBoss spawning…");
      } else {
         switch (Slayer.status) {
            case GRINDING:
               var10000 = Theme.tr("§7Mobs töten…", "§7Killing mobs…");
               break;
            case BOSS:
               var10000 = Theme.tr("§c§lBoss ist da!", "§c§lBoss spawned!");
               break;
            case SLAIN:
               var10000 = Theme.tr("§aBoss besiegt", "§aBoss slain");
               break;
            default:
               var10000 = preview ? Theme.tr("§7Vorschau", "§7Preview") : Theme.tr("§8keine Quest", "§8no quest");
         }
      }

      String st = var10000;
      List<Hud.Row> rows = new ArrayList<>();
      boolean bar = false;
      // Boss-Leiste oben zeigt HP/Timer/Fortschritt schon → hier weglassen (keine Doppelung).
      boolean top = Config.D.bossBar && !preview;
      if (top) {
         if (Slayer.status == Slayer.Status.SLAIN || Slayer.status == Slayer.Status.NONE) {
            rows.add(kv(Theme.tr("Letzter Kill", "Last kill"), Theme.secs(Slayer.lastKillMs)));
         }
      } else if (Slayer.status == Slayer.Status.BOSS) {
         Entities.Target b = Entities.ownBoss;
         rows.add(kv("HP", b != null && !b.hp.isEmpty() ? b.hp : Theme.tr("nicht in Sicht", "not in sight"), b != null ? -43691 : -10656384));
         if (b != null && !b.timer.isEmpty()) {
            rows.add(kv("Timer", b.timer, -10390));
         }

         rows.add(kv(Theme.tr("Kill-Zeit", "Kill time"), Theme.secs(Slayer.bossSpawnAt > 0L ? now - Slayer.bossSpawnAt : 0L), -1446409));
      } else if (Slayer.progressPct >= 0.0 || preview && Slayer.status == Slayer.Status.NONE) {
         bar = true;
         double a = Slayer.combatA;
         double b = Slayer.combatB;
         if (a < 0.0 || b <= 0.0) {
            a = 24.0;
            b = 49.0;
         }

         if (Slayer.killsMode || preview && Slayer.combatB <= 0.0) {
            rows.add(kv(Theme.tr("Fortschritt", "Progress"), Slayer.fmt(a) + " / " + Slayer.fmt(b) + " Kills", spawning ? -43691 : -1446409));
            if (Slayer.xpPerKill > 0.0) {
               rows.add(kv("XP", "≈" + Slayer.fmt(a * Slayer.xpPerKill) + " / " + Slayer.fmt(b * Slayer.xpPerKill), -10390));
            }
         } else {
            double est = Math.min(b, a + Slayer.combatExtra);
            rows.add(kv("XP", Slayer.fmt(est) + " / " + Slayer.fmt(b), spawning ? -43691 : -10390));
         }

         if (Slayer.questStartAt > 0L && Slayer.questActive) {
            rows.add(kv(Theme.tr("Spawn läuft", "Spawning"), Theme.time(now - Slayer.questStartAt)));
         }
      } else {
         rows.add(kv(Theme.tr("Letzter Kill", "Last kill"), Theme.secs(Slayer.lastKillMs)));
      }

      animate(bar ? (preview && Slayer.progressPct < 0.0 ? 0.5 : Slayer.progressPct) : -1.0);
      int tier = Slayer.tier;
      if (!rows.isEmpty()) {
         rows.add(SEP);
      }
      long[] ks = killStats(t, tier);
      rows.add(kv("Spawn", (Slayer.lastSpawnMs > 0L ? Theme.secs(Slayer.lastSpawnMs) : "–") + " §8Ø " + Theme.secs(ks[0])));
      rows.add(kv("Kill", Theme.secs(Slayer.lastKillMs) + " §8Ø " + Theme.secs(ks[1])));
      rows.add(kv(Theme.tr("Bestzeit", "Best"), Theme.secs(ks[2]), -13315175));
      int minis = 0;
      double nd = Double.MAX_VALUE;
      Minecraft mc = Minecraft.getInstance();

      for (Entities.Target e : Entities.targets) {
         if (e.kind == Entities.Kind.MINIBOSS && !e.mob.isRemoved()) {
            minis++;
            if (mc.player != null) {
               nd = Math.min(nd, mc.player.distanceTo(e.mob));
            }
         }
      }

      if (minis > 0) {
         rows.add(kv("§d§l" + Theme.tr("Minibosse", "Minibosses"), minis + " · " + Math.round(nd) + "m", -43521));
      }

      rows.add(SEP);
      rows.add(kv(Theme.tr("Kills (Sitzung)", "Kills (session)"), String.valueOf(Slayer.sessionKills)));
      Config.Drop d = null;
      for (int i = Config.D.drops.size() - 1; i >= 0 && d == null; i--) {
         Config.Drop c = Config.D.drops.get(i);
         d = Drops.veiled(c) ? null : c;
      }
      rows.add(kv(Theme.tr("Letzter Drop", "Last drop"), d == null ? "–" : d.name, d == null ? -10656384 : SkyItems.rankColor(d.rank)));
      if (t != null) {
         if (now - moneyAt > 2000L || moneyFor != t) {
            earns = Profit.earnings(t);
            money = Profit.money(t);
            moneyAt = now;
            moneyFor = t;
         }

         // Einnahmen je Drop (Coins + Anteil). Das Stats-Panel rechts zeigt dieselben Drops nur mit Anzahl.
         double prof = money[1] - money[0];
         rows.add(SEP);
         double topC = earns.isEmpty() ? 0.0 : Math.max(1.0, earns.get(0).coins());
         int shown = 0;
         double rest = 0.0;
         for (Profit.Earn e : earns) {
            if (e.coins() <= 0.0) {
               continue;
            }
            if (shown < 5) {
               rows.add(new Hud.Row(6, e.name(), Slayer.fmt(Math.max(1L, e.count())) + "x |" + Prices.coins(e.coins()),
                  SkyItems.rankColor(e.rank()), e.coins() / topC, e.id()));
               shown++;
            } else {
               rest += e.coins();
            }
         }
         if (rest > 0.0) {
            rows.add(kv("§8" + Theme.tr("Rest", "Other"), Prices.coins(rest), -10656384));
         }
         rows.add(SEP);
         rows.add(kv(Theme.tr("Einnahmen", "Earned"), "+" + Prices.coins(money[1]), -13315175));
         rows.add(kv(Theme.tr("Ausgaben", "Spent"), "-" + Prices.coins(money[0]), -38037));
         rows.add(kv("Profit", (prof >= 0.0 ? "+" : "") + Prices.coins(prof), prof >= 0.0 ? -10390 : -43691));
         if (money[2] > 0.0) {
            rows.add(text("§8" + (int)money[2] + Theme.tr(" Drops ohne Preis", " drops without price")));
         }
      }

      if (bar) {
         rows.add(new Hud.Row(5, null, null, col, spawning ? 1.0 : 0.0, null));
      }

      int border = spawning ? -43691 : (minis > 0 ? Theme.alpha(-43521, 144 + (int)(111.0 * Math.abs(Math.sin(now / 250.0)))) : -13945515);
      return box(f, 1, t != null ? t.iconId : null, title, st, col, border, rows, null);
   }

   private record DropSum(String name, String id, int rank, int count) {
   }

   private record Layout(int w, int h, Hud.Paint paint) {
   }

   private interface Paint {
      void draw(GuiGraphicsExtractor var1);
   }

   private record Row(int kind, String label, String value, int color, double pct, String id) {
      int height() {
         return switch (this.kind) {
            case 1 -> 7;
            case 2 -> 7;
            default -> 10;
            case 4 -> 11;
            case 5 -> 17;
            case 6 -> 13;
            case 7 -> 34;
         };
      }
   }
}
