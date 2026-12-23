package net.skynet.dungeons;

import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class Hud {
   public static final int MAP = 0;
   public static final int SCORE = 1;
   public static final int SECRETS = 2;
   private static final int GAP = 4;
   private static final int MARGIN = 6;
   private static final int HOTBAR = 46;
   private static final String[] SPOTS = {"dungeon_map", "dungeon_score", "dungeon_secrets"};

   private Hud() {
   }

   public static float base() {
      double gui = Minecraft.getInstance().getWindow().getGuiScale();
      return (float)Math.min(1.0, Config.D.hudScale / gui);
   }

   public static void render(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && Dungeon.inDungeon) {
         if (mc.gui.screen() == null) {
            float s = base();
            int vw = (int)(mc.getWindow().getGuiScaledWidth() / s);
            int vh = (int)(mc.getWindow().getGuiScaledHeight() / s);
            g.pose().pushMatrix();
            g.pose().scale(s, s);
            Markers.draw(g, vw, vh);
            int[][] boxes = drawBoxes(g, mc, vw, vh, false);
            for (int i = 0; i < boxes.length; i++) {
               net.skynet.common.Spots.used(SPOTS[i], 0, boxes[i], s);
            }
            if (System.currentTimeMillis() < RunStats.summaryUntil) {
               int[] r = summaryRect(vw);
               if (net.skynet.common.Overlays.begin(g, "dungeon_summary", s, r[0], r[1], r[2], r[3], vw, vh)) {
                  summary(g, mc.font, vw);
                  net.skynet.common.Overlays.end(g);
               }
            }

            g.pose().popMatrix();
         }
      }
   }

   static int[][] drawBoxes(GuiGraphicsExtractor g, Minecraft mc, int vw, int vh, boolean edit) {
      int[][] r = layout(vw, vh, edit);

      for (int i = 0; i < 3; i++) {
         if (r[i] != null) {
            float sc = scaleOf(i);
            int[] sz = size(i, edit);
            g.pose().pushMatrix();
            g.pose().translate(r[i][0], r[i][1]);
            g.pose().scale(sc, sc);

            try {
               switch (i) {
                  case 0:
                     Minimap.draw(g, mc, 0, 0, sz[0]);
                     break;
                  case 1:
                     score(g, mc.font, 0, 0, sz[0]);
                     break;
                  default:
                     secrets(g, mc.font, 0, 0, sz[0], sz[1]);
               }
            } catch (Exception ex) {
               Theme.box(g, 0, 0, sz[0], sz[1], Theme.alpha(-15789022, 224), -13945515);
               g.text(mc.font, name(i), 6, 6, -10656384, false);
            }

            g.pose().popMatrix();
         }
      }

      return r;
   }

   static String name(int i) {
      return switch (i) {
         case 0 -> Theme.tr("Karte", "Map");
         case 1 -> "Score";
         default -> "Secrets";
      };
   }

   static float scaleOf(int i) {
      return switch (i) {
         case 0 -> Config.D.mapScale;
         case 1 -> Config.D.scoreScale;
         default -> Config.D.secScale;
      };
   }

   static void setScale(int i, float v) {
      v = Math.max(0.4F, Math.min(3.0F, v));
      switch (i) {
         case 0:
            Config.D.mapScale = v;
            break;
         case 1:
            Config.D.scoreScale = v;
            break;
         default:
            Config.D.secScale = v;
      }
   }

   static float[] posOf(int i) {
      return switch (i) {
         case 0 -> new float[]{Config.D.mapX, Config.D.mapY};
         case 1 -> new float[]{Config.D.scoreX, Config.D.scoreY};
         default -> new float[]{Config.D.secX, Config.D.secY};
      };
   }

   static void setPos(int i, float x, float y) {
      switch (i) {
         case 0:
            Config.D.mapX = x;
            Config.D.mapY = y;
            break;
         case 1:
            Config.D.scoreX = x;
            Config.D.scoreY = y;
            break;
         default:
            Config.D.secX = x;
            Config.D.secY = y;
      }
   }

   static int[] size(int i, boolean edit) {
      int w = Math.max(Config.D.mapPx, 170);
      switch (i) {
         case 0:
            return !Config.D.minimap || !edit && Dungeon.inBoss ? null : new int[]{w, Minimap.height(w)};
         case 1:
            return Config.D.score ? new int[]{w, 50} : null;
         default:
            if (Config.D.secrets && (edit || !Dungeon.inBoss)) {
               int open = 0;

               for (Secrets.Secret sc : Secrets.list) {
                  if (sc.order() > 0) {
                     open++;
                  }
               }

               return new int[]{w, 33 + (edit ? 3 : Math.min(3, open)) * 10};
            } else {
               return null;
            }
      }
   }

   static int[][] layout(int vw, int vh, boolean edit) {
      int[][] r = new int[3][];
      boolean right = Config.D.corner == 1 || Config.D.corner == 3;
      boolean bottom = Config.D.corner >= 2;
      int top = 6;
      int low = vh - 46;
      int colX = right ? vw - 6 : 6;
      int colW = 0;
      int y = bottom ? low : top;

      for (int i = 0; i < 3; i++) {
         int[] sz = size(i, edit);
         if (sz != null) {
            float sc = scaleOf(i);
            int w = Math.round(sz[0] * sc);
            int h = Math.round(sz[1] * sc);
            float[] p = posOf(i);
            if (p[0] >= 0.0F && p[1] >= 0.0F) {
               int x = Math.max(0, Math.min(vw - w, Math.round(p[0] * vw)));
               int yy = Math.max(0, Math.min(vh - h, Math.round(p[1] * vh)));
               r[i] = new int[]{x, yy, w, h};
            } else {
               boolean fits = bottom ? y - h >= top : y + h <= low;
               if (!fits && colW > 0) {
                  colX = right ? colX - colW - 4 : colX + colW + 4;
                  colW = 0;
                  y = bottom ? low : top;
               }

               int x = right ? colX - w : colX;
               int yy = bottom ? y - h : y;
               r[i] = new int[]{x, Math.max(0, yy), w, h};
               y = bottom ? yy - 4 : yy + h + 4;
               colW = Math.max(colW, w);
            }
         }
      }

      return r;
   }

   /** Endlage der Übersicht (ohne Einfahr-Bewegung), gerechnet für fünf Spieler. */
   static int[] summaryRect(int vw) {
      return new int[]{vw / 2 - 150, 18, 300, 166};
   }

   private static void summary(GuiGraphicsExtractor g, Font f, int vw) {
      Minecraft mc = Minecraft.getInstance();
      List<Entry<String, RunStats.P>> l = RunStats.sorted();
      long now = System.currentTimeMillis();
      long age = now - RunStats.summaryAt;
      long left = RunStats.summaryUntil - now;
      float in = Math.min(1.0F, (float)age / 280.0F);
      float out = Math.min(1.0F, (float)left / 350.0F);
      float vis = Math.max(0.0F, Math.min(in, out));
      int rowH = 20;
      int w = 300;
      int head = 44;
      int h = head + Math.max(1, l.size()) * rowH + 22;
      int x = vw / 2 - w / 2;
      int y = 18 - (int)((1.0F - vis) * (h + 24));
      int a = (int)(240.0F * vis);
      int score = 0;

      try {
         score = Integer.parseInt(RunStats.summaryScore);
      } catch (NumberFormatException var47) {
      }

      int rc = score > 0 ? Score.rankColor(score) : -18905;
      g.fill(x + 4, y + h, x + w - 4, y + h + 3, Theme.alpha(-16777216, (int)(80.0F * vis)));
      Theme.box(g, x, y, w, h, Theme.alpha(-15789022, a), Theme.alpha(rc, (int)(176.0F * vis)));
      g.fillGradient(x + 2, y + 2, x + w - 2, y + head, Theme.alpha(rc, (int)(48.0F * vis)), Theme.alpha(rc, 0));
      g.fill(x + 3, y + 1, x + w - 3, y + 2, rc);
      g.text(f, Theme.tr("RUN-ÜBERSICHT", "RUN SUMMARY"), x + 10, y + 7, -10656384, false);
      String sc = RunStats.summaryScore.isEmpty() ? "–" : RunStats.summaryScore;
      Theme.big(g, f, sc, x + 10, y + 18, 2.2F, rc);
      int sx = x + 14 + (int)(f.width(sc) * 2.2F);
      if (!RunStats.summaryRank.isEmpty()) {
         Theme.big(g, f, RunStats.summaryRank, sx, y + 21, 1.5F, rc);
      }

      String fl = (Dungeon.floor.isEmpty() ? "" : "§f" + Dungeon.floor) + (RunStats.summaryTime.isEmpty() ? "" : "  §7⏱ §f" + RunStats.summaryTime);
      g.text(f, fl, x + w - 10 - f.width(fl), y + 9, -1446409, false);
      String sub = l.size() + Theme.tr(" Spieler", " players") + " §8· §7Secrets §f" + l.stream().mapToInt(e -> e.getValue().secrets).sum();
      g.text(f, sub, x + w - 10 - f.width(sub), y + 24, -7892824, false);
      int cS = x + 196;
      int cR = x + 240;
      int cD = x + 274;
      int hy = y + head - 2;
      g.fill(x + 8, hy - 3, x + w - 8, hy - 2, Theme.alpha(-13945515, a));
      int ry = y + head + 2;
      int best = l.isEmpty() ? 0 : l.get(0).getValue().secrets;
      int[] medal = new int[]{-14275, -3550752, -3110322};
      int place = 0;

      for (Entry<String, RunStats.P> e : l) {
         RunStats.P p = e.getValue();
         boolean mvp = place == 0 && best > 0;
         if (mvp) {
            Theme.round(g, x + 5, ry - 2, w - 10, rowH - 2, Theme.alpha(-18905, (int)(34.0F * vis)));
         } else if (place % 2 == 1) {
            Theme.round(g, x + 5, ry - 2, w - 10, rowH - 2, Theme.alpha(-1, (int)(10.0F * vis)));
         }

         int mc2 = place < 3 && p.secrets > 0 ? medal[place] : -13945515;
         Theme.round(g, x + 9, ry + 2, 11, 11, mc2);
         String pl = String.valueOf(place + 1);
         g.text(f, pl, x + 15 - f.width(pl) / 2, ry + 4, place < 3 && p.secrets > 0 ? -16316145 : -7892824, false);
         int fx = x + 25;
         g.fill(fx - 1, ry + 1, fx + 14, ry + 16, -16777216);

         try {
            PlayerInfo pi = p.uuid != null && mc.getConnection() != null ? mc.getConnection().getPlayerInfo(p.uuid) : null;
            if (pi != null) {
               PlayerFaceExtractor.extractRenderState(g, pi.getSkin(), fx, ry + 2, 13);
            } else {
               g.fill(fx, ry + 2, fx + 13, ry + 15, Theme.alpha(-10696449, 128));
            }
         } catch (Exception ex) {
            g.fill(fx, ry + 2, fx + 13, ry + 15, Theme.alpha(-10696449, 128));
         }

         g.text(f, (mvp ? "§6" : "§f") + Theme.fit(f, e.getKey(), 92), x + 44, ry + 1, -1446409, false);
         if (!p.cls.isEmpty()) {
            g.pose().pushMatrix();
            g.pose().translate(x + 44, ry + 10);
            g.pose().scale(0.75F, 0.75F);
            g.text(f, p.cls, 0, 0, classColor(p.cls), false);
            g.pose().popMatrix();
         }

         int bw = 50;
         int bx = cS - 58;
         g.fill(bx, ry + 7, bx + bw, ry + 10, Theme.alpha(-18905, 37));
         if (best > 0) {
            g.fill(bx, ry + 7, bx + bw * p.secrets / best, ry + 10, -18905);
         }

         String s1 = String.valueOf(p.secrets);
         String s2 = String.valueOf(p.rooms);
         String s3 = String.valueOf(p.deaths);
         g.text(f, s1, cS - f.width(s1) / 2, ry + 4, -10390, true);
         g.text(f, s2, cR - f.width(s2) / 2, ry + 4, -10696449, true);
         g.text(f, (p.deaths > 0 ? "☠" : "") + s3, cD - f.width((p.deaths > 0 ? "☠" : "") + s3) / 2, ry + 4, p.deaths > 0 ? -303249 : -10656384, false);
         ry += rowH;
         place++;
      }

      if (l.isEmpty()) {
         g.text(f, Theme.tr("§7Keine Daten", "§7No data"), x + 10, ry + 4, -7892824, false);
         ry += rowH;
      }

      String leg = "§6Secrets §8· §bRäume §8· §cTode".replace("Räume", Theme.tr("Räume", "Rooms")).replace("Tode", Theme.tr("Tode", "Deaths"));
      g.text(f, leg, x + 10, y + h - 15, -1446409, false);
      String est = Theme.tr("§8andere geschätzt", "§8others estimated");
      g.text(f, est, x + w - 10 - f.width(est), y + h - 15, -1446409, false);
      float rest = Math.max(0.0F, Math.min(1.0F, (float)left / 10000.0F));
      g.fill(x + 3, y + h - 4, x + w - 3, y + h - 2, Theme.alpha(rc, 48));
      g.fill(x + 3, y + h - 4, x + 3 + (int)((w - 6) * rest), y + h - 2, rc);
   }

   private static int classColor(String cls) {
      if (cls.startsWith("Archer")) {
         return -30107;
      } else if (cls.startsWith("Berserk")) {
         return -303249;
      } else if (cls.startsWith("Healer")) {
         return -34352;
      } else if (cls.startsWith("Mage")) {
         return -10696449;
      } else {
         return cls.startsWith("Tank") ? -13315175 : -7892824;
      }
   }

   private static void score(GuiGraphicsExtractor g, Font f, int x, int y, int w) {
      Score.Parts p = Score.last;
      int rc = p.valid() ? Score.rankColor(p.total()) : -7892824;
      Theme.box(g, x, y, w, 50, Theme.alpha(-15789022, 224), Theme.alpha(rc, 153));
      g.fill(x + 3, y + 1, x + w - 3, y + 2, Theme.alpha(rc, 204));
      g.text(f, "SCORE", x + 6, y + 6, -10656384, false);
      if (!p.valid()) {
         g.text(f, Theme.tr("§7warte auf Tab-Liste…", "§7waiting for tab list…"), x + 6, y + 20, -7892824, false);
      } else {
         String big = String.valueOf(p.total());
         Theme.big(g, f, big, x + 6, y + 17, 2.0F, rc);
         g.text(f, Score.rank(p.total()), x + 8 + f.width("SCORE"), y + 6, rc, true);
         String next = p.total() >= 300
            ? "§6✦ S+"
            : (p.total() >= 270 ? "§e" + (300 - p.total()) + Theme.tr(" bis S+", " to S+") : "§7" + (270 - p.total()) + Theme.tr(" bis S", " to S"));
         g.text(f, next, x + w - 6 - f.width(next), y + 28, -1446409, false);
         String l1 = "§7Skill §f" + p.skill() + " §7Expl §f" + p.explore() + " §7Speed §f" + p.speed() + " §7Bonus §f" + p.bonus();
         if (f.width(l1) > w - 12) {
            l1 = "§7Sk §f" + p.skill() + "  §7Ex §f" + p.explore() + "  §7Sp §f" + p.speed() + "  §7Bo §f" + p.bonus();
         }

         g.text(f, Theme.fit(f, l1, w - 12), x + 6, y + 39, -1446409, false);
         String a = "§7Secrets §f" + fmt(Dungeon.secretsPct) + "§8/" + (int)Score.requiredSecrets() + "%";
         String b = "§7Crypts §f" + Math.min(5, Dungeon.crypts) + "§8/5 §7Tode §f".replace("Tode", Theme.tr("Tode", "Deaths")) + Dungeon.deaths;
         g.text(f, a, x + w - 6 - f.width(a), y + 6, -1446409, false);
         g.text(f, b, x + w - 6 - f.width(b), y + 17, -1446409, false);
      }
   }

   private static String fmt(double v) {
      if (v < 0.0) {
         return "–";
      } else {
         return v == Math.floor(v) ? String.valueOf((int)v) : String.format(Locale.ROOT, "%.1f", v);
      }
   }

   private static void secrets(GuiGraphicsExtractor g, Font f, int x, int y, int w, int h) {
      Theme.box(g, x, y, w, h, Theme.alpha(-15789022, 224), Theme.alpha(-13945515, 255));
      RoomMatcher.Match rm = RoomMatcher.current;
      String head = rm != null && rm.matched() ? "§b" + (rm.display != null ? rm.display : rm.name) + " §8· " + Secrets.roomLine() : Secrets.roomLine();
      g.text(f, Theme.fit(f, head, w - 12), x + 6, y + 6, -1446409, false);
      String blood = Dungeon.bloodOpened
         ? Theme.tr("§aBlood offen", "§aBlood open")
         : (DungeonMap.bloodKnown ? "§c" + Math.max(0, DungeonMap.path.size() - 1) + Theme.tr(" Räume bis Blood", " rooms to blood") : "");
      if (!blood.isEmpty() && f.width(Secrets.roomLine()) + f.width(blood) + 20 < w) {
         g.text(f, blood, x + w - 6 - f.width(blood), y + 6, -1446409, false);
      }

      Secrets.Secret next = Secrets.nearest();
      String nav = next == null
         ? Theme.tr("§7Kein offenes Secret in der Nähe", "§7No open secret nearby")
         : "§e➜ "
            + next.order()
            + "/"
            + Secrets.openCount()
            + " §f"
            + next.name()
            + " §8· "
            + (
               Nav.found
                  ? Theme.tr("§aLaufweg ", "§aroute ") + Nav.length + Theme.tr(" Blöcke", " blocks")
                  : (Nav.noPath ? Theme.tr("§6kein Laufweg (versteckt / Stonk?)", "§6no route (hidden / stonk?)") : "§7…")
            );
      g.text(f, Theme.fit(f, nav, w - 12), x + 6, y + 17, -1446409, false);
      int ly = y + 29;
      List<Secrets.Secret> l = Secrets.list;
      int shown = 0;

      for (Secrets.Secret s : l) {
         if (s.order() > 0) {
            if (++shown > 3) {
               break;
            }

            g.fill(x + 7, ly + 2, x + 10, ly + 5, s.kind().color);
            String line = (shown == 1 ? "§f" : "§7") + s.name();
            String d = "§8"
               + Math.round(
                  Math.sqrt(Math.pow(s.lx() - Minecraft.getInstance().player.getX(), 2.0) + Math.pow(s.lz() - Minecraft.getInstance().player.getZ(), 2.0))
               )
               + "m";
            g.text(f, Theme.fit(f, line, w - 30 - f.width(d)), x + 14, ly, -1446409, false);
            g.text(f, d, x + w - 6 - f.width(d), ly, -7892824, false);
            ly += 10;
         }
      }
   }
}
