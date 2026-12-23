package net.skynet.diana;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;
import net.skynet.diana.Config.Drop;

public final class Hud {
   static final int W = 200;
   static int lastH = 120;
   private static final List<MythMob> RARE = java.util.Arrays.stream(MythMob.values()).filter(MythMob::elusive).toList();

   private Hud() {
   }

   static int height(int rows) {
      return lastH;
   }

   static int[] position(int vw, int vh, int h) {
      int m = 8;
      int x;
      int y;
      if (Config.D.hudX >= 0.0F && Config.D.hudY >= 0.0F) {
         x = Math.round(Config.D.hudX * vw);
         y = Math.round(Config.D.hudY * vh);
      } else {
         x = Config.D.hudCorner % 2 == 0 ? m : vw - 200 - m;
         y = Config.D.hudCorner < 2 ? m : vh - h - m - 44;
      }

      return new int[]{Math.max(0, Math.min(vw - 200, x)), Math.max(0, Math.min(vh - h, y))};
   }

   public static void render(GuiGraphicsExtractor g, float pt) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && Config.D.enabled) {
         double gui = mc.getWindow().getGuiScale();
         float s = (float)Math.min(1.0, Config.D.hudScale / gui);
         int vw = (int)(mc.getWindow().getGuiScaledWidth() / s);
         int vh = (int)(mc.getWindow().getGuiScaledHeight() / s);
         boolean chat = mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen; // dort gibt es Pause und Reset
         if (mc.gui.screen() == null || chat) {
            g.pose().pushMatrix();
            g.pose().scale(s, s);
            if (!chat) {
               net.skynet.Safe.run("diana markers", () -> Markers.draw(g, vw, vh, pt));
            }
            if (Config.D.hud && (Burrows.active() || net.skynet.common.Sessions.keep("diana"))) {
               net.skynet.Safe.run("diana box", () -> box(g, mc, mc.font, vw, vh));
               int[] at = position(vw, vh, lastH);
               net.skynet.common.Sessions.drawn("diana", Math.round(at[0] * s), Math.round(at[1] * s), Math.round(W * s), Math.round(lastH * s), s);
            }

            g.pose().popMatrix();
         }
      }
   }

   private static double rel(Minecraft mc, Vec3 dir) {
      double want = Math.toDegrees(Math.atan2(-dir.x, dir.z));
      return ((want - mc.player.getYRot()) % 360.0 + 540.0) % 360.0 - 180.0;
   }

   private static String arrow(double rel) {
      String[] a = new String[]{"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
      return a[Math.floorMod(Math.round(rel / 45.0), 8)];
   }

   private static List<Hud.Sum> dropSums = List.of();
   private static long dropSumsAt = 0L;

   /** Zusammenfassung der Drops; einmal je Sekunde neu, nicht in jedem Bild über den ganzen Verlauf. */
   private static List<Hud.Sum> drops() {
      long now = System.currentTimeMillis();
      if (now - dropSumsAt > 1000L) {
         dropSumsAt = now;
         dropSums = sumDrops();
      }
      return dropSums;
   }

   private static List<Hud.Sum> sumDrops() {
      Map<String, int[]> cnt = new LinkedHashMap<>();
      Map<String, String> ids = new HashMap<>();

      for (Drop d : Config.D.drops) {
         if (d.rank >= 2) {
            int[] c = cnt.computeIfAbsent(d.name, k -> new int[2]);
            c[0]++;
            c[1] = Math.max(c[1], d.rank);
            ids.put(d.name, d.id);
         }
      }

      List<Hud.Sum> drops = new ArrayList<>();

      for (Entry<String, int[]> e : cnt.entrySet()) {
         drops.add(new Hud.Sum(e.getKey(), ids.get(e.getKey()), e.getValue()[1], e.getValue()[0]));
      }

      drops.sort((a, b) -> a.rank() != b.rank() ? b.rank() - a.rank() : b.count() - a.count());
      return drops;
   }

   private static void section(GuiGraphicsExtractor g, Font f, int x, int y, int w, String title) {
      g.fill(x + 8, y, x + w - 8, y + 1, Theme.alpha(-13945515, 192));
      int tw = f.width(title) + 6;
      g.fill(x + 10, y - 4, x + 10 + tw, y + 5, Theme.alpha(-15789022, 240));
      g.text(f, title, x + 13, y - 3, -10656384, false);
   }

   private static void box(GuiGraphicsExtractor g, Minecraft mc, Font f, int vw, int vh) {
      long now = System.currentTimeMillis();
      Burrows.Target tg = Config.D.hudTarget ? Burrows.target() : null;
      Warps.Suggestion warp = Config.D.hudWarp ? Warps.current : null;
      MythMob offer = Share.offerMob;
      Share.Waypoint wp = mc.player != null ? Share.nearest(mc.player.position()) : null;
      List<Hud.Sum> drops = Config.D.hudDrops ? drops() : List.of();
      int dropRows = Math.min(4, drops.size());
      List<MythMob> rare = RARE;


      int h = 30;
      if (Config.D.hudTarget) {
         h += 34;
      }

      if (warp != null) {
         h += 16;
      }

      if (offer != null) {
         h += 16;
      }

      if (wp != null && (tg == null || tg.kind() != 2)) {
         h += 13;
      }

      if (Config.D.hudSession) {
         h += 38;
      }

      if (Config.D.hudSince) {
         h += 12 + (rare.size() + 1) / 2 * 11;
      }

      if (Config.D.hudDrops) {
         h += 12 + Math.max(1, dropRows) * 12;
      }

      h += 4;
      lastH = h;
      int w = 200;
      int[] xy = position(vw, vh, h);
      int x = xy[0];
      int y = xy[1];
      Theme.box(g, x, y, w, h, Theme.alpha(-15789022, 230), Theme.alpha(-13945515, 255));
      g.fillGradient(x + 2, y + 2, x + w - 2, y + 26, Theme.alpha(-12724596, 34), Theme.alpha(-12724596, 0));
      g.fill(x + 3, y + 1, x + w - 3, y + 2, -12724596);
      ItemTex.draw(g, "ANCESTRAL_SPADE", "Ancestral Spade", x + 7, y + 6, 16, -12724596);
      g.text(f, "Diana", x + 28, y + 6, -12724596, true);
      g.text(
         f,
         Burrows.chainLen > 0 ? Theme.tr("§7Kette §f", "§7Chain §f") + Burrows.chainPos + "§8/§f" + Burrows.chainLen : Theme.tr("§8Keine Kette", "§8No chain"),
         x + 28,
         y + 16,
         -1446409,
         false
      );
      String right = "§7" + Theme.time(Stats.active());
      g.text(f, right, x + w - 8 - f.width(right), y + 6, -1446409, false);
      String cnt = "§a" + Burrows.found.size() + " §8· §f" + Burrows.guesses.size() + (Share.waypoints.isEmpty() ? "" : " §8· §d" + Share.waypoints.size());
      g.text(f, cnt, x + w - 8 - f.width(cnt), y + 16, -1446409, false);
      int ly = y + 30;
      if (Config.D.hudTarget) {
         Theme.round(g, x + 6, ly, w - 12, 30, Theme.alpha(tg == null ? -14735552 : tg.color(), 34));
         if (tg == null) {
            g.text(f, Theme.tr("§7Spaten benutzen oder", "§7Use your spade or"), x + 14, ly + 6, -1446409, false);
            g.text(f, Theme.tr("§7einen Burrow graben…", "§7dig a burrow…"), x + 14, ly + 17, -1446409, false);
         } else {
            Vec3 d = new Vec3(tg.pos().getX() + 0.5 - mc.player.getX(), 0.0, tg.pos().getZ() + 0.5 - mc.player.getZ());
            double r = rel(mc, d.normalize());
            int ac = Math.abs(r) < 20.0 ? -13315175 : (Math.abs(r) < 70.0 ? -10390 : -303249);
            Theme.bigCentered(g, f, arrow(r), x + 22, ly + 6, 2.2F, ac);

            String type = switch (tg.kind()) {
               case 0 -> "§l" + tg.label();
               case 1 -> tg.label().equals("Echo") ? "§lEcho" : "§l" + Theme.tr("Schätzung", "Guess");
               default -> "§d§l" + tg.label();
            };
            g.text(f, type, x + 40, ly + 5, tg.color(), false);
            Theme.big(g, f, Math.round(d.length()) + "m", x + 40, ly + 15, 1.25F, -1446409);
            int dy = tg.pos().getY() - (int)Math.floor(mc.player.getY());
            String sub = (dy > 2 ? "§a▲" + dy : (dy < -2 ? "§c▼" + -dy : "§7=")) + " §8" + tg.pos().getX() + " " + tg.pos().getZ();
            g.text(f, sub, x + w - 12 - f.width(sub), ly + 18, -1446409, false);

            String kind = switch (tg.kind()) {
               case 0 -> Theme.tr("§aexakt", "§aexact");
               case 1 -> Theme.tr("§7geschätzt", "§7guessed");
               default -> Theme.tr("§dgeteilt", "§dshared");
            };
            g.text(f, kind, x + w - 12 - f.width(kind), ly + 5, -1446409, false);
         }

         ly += 34;
      }

      if (warp != null) {
         Theme.round(g, x + 6, ly, w - 12, 13, Theme.alpha(-11141121, 42));
         String t = "§b⚡ /warp " + warp.warp().command + " §7−" + warp.saved() + "m";
         g.text(f, t, x + 11, ly + 3, -1446409, false);
         String k = "§f[" + DianaClient.warpKeyName() + "]";
         g.text(f, k, x + w - 11 - f.width(k), ly + 3, -1446409, false);
         ly += 16;
      }

      if (offer != null) {
         float pu = (float)(0.5 + 0.5 * Math.sin(now / 200.0));
         Theme.round(g, x + 6, ly, w - 12, 13, Theme.alpha(-43521, (int)(34.0F + 48.0F * pu)));
         g.text(f, "§d§l" + offer.display + Theme.tr(" §7teilen", " §7share"), x + 11, ly + 3, -1446409, false);
         String k = "§f[" + DianaClient.shareKeyName() + "]";
         g.text(f, k, x + w - 11 - f.width(k), ly + 3, -1446409, false);
         ly += 16;
      }

      if (wp != null && (tg == null || tg.kind() != 2)) {
         long left = Math.max(0L, Config.D.shareSec - (now - wp.at()) / 1000L);
         String t = "§d" + wp.mob() + " §7" + wp.from() + " §e" + Math.round(Math.sqrt(wp.pos().distToCenterSqr(mc.player.position()))) + "m §8" + left + "s";
         g.text(f, Theme.fit(f, t, w - 20), x + 10, ly + 1, -1446409, false);
         ly += 13;
      }

      if (Config.D.hudSession) {
         ly += 4;
         section(g, f, x, ly, w, net.skynet.common.Sessions.paused("diana") ? Theme.tr("PAUSIERT", "PAUSED") : Theme.tr("SITZUNG", "SESSION"));
         ly += 6;
         int cw = (w - 16) / 3;
         stat(g, f, x + 8, ly, cw, "Burrows", String.valueOf(Stats.sBurrows), Stats.perHour(Stats.sBurrows) + "/h");
         stat(g, f, x + 8 + cw, ly, cw, "Mobs", String.valueOf(Stats.sMobs), Stats.perHour(Stats.sMobs) + "/h");
         stat(g, f, x + 8 + cw * 2, ly, cw, "Coins", Stats.coins(Stats.sCoins), Stats.sChains + Theme.tr(" Ketten", " chains"));
         ly += 28;
      }

      if (Config.D.hudSince) {
         ly += 4;
         section(g, f, x, ly, w, Theme.tr("SELTENE MOBS", "RARE MOBS"));
         ly += 6;

         for (int i = 0; i < rare.size(); i++) {
            MythMob t = rare.get(i);
            int cx = x + 10 + i % 2 * ((w - 20) / 2);
            String n = short_(t);
            g.text(f, n, cx, ly, t.color, false);
            String v = String.valueOf(Config.D.kills.getOrDefault(t.name(), 0));
            g.text(f, v, cx + (w - 20) / 2 - 8 - f.width(v), ly, -1446409, false);
            if (i % 2 == 1 || i == rare.size() - 1) {
               ly += 11;
            }
         }
      }

      if (Config.D.hudDrops) {
         ly += 4;
         section(g, f, x, ly, w, Theme.tr("SELTENE DROPS", "RARE DROPS"));
         ly += 6;
         if (drops.isEmpty()) {
            g.text(f, Theme.tr("§8Noch keine – viel Glück!", "§8None yet – good luck!"), x + 10, ly, -1446409, false);
            ly += 12;
         }

         for (int i = 0; i < dropRows; i++) {
            Hud.Sum d = drops.get(i);
            int rc = SkyItems.rankColor(d.rank());
            ItemTex.draw(g, d.id(), d.name(), x + 9, ly - 1, 10, rc);
            String c = "§7x§f" + d.count();
            g.text(f, Theme.fit(f, d.name(), w - 44 - f.width(c)), x + 23, ly, rc, false);
            g.text(f, c, x + w - 10 - f.width(c), ly, -1446409, false);
            ly += 12;
         }
      }
   }

   private static void stat(GuiGraphicsExtractor g, Font f, int x, int y, int w, String label, String val, String sub) {
      Theme.round(g, x + 1, y, w - 2, 26, Theme.alpha(-15393746, 208));
      g.text(f, label, x + 5, y + 3, -10656384, false);
      g.text(f, val, x + 5, y + 14, -1446409, true);
      String s = Theme.fit(f, sub, w - 10 - f.width(val));
      g.text(f, "§8" + s, x + w - 5 - f.width(s), y + 14, -1446409, false);
   }

   private static String short_(MythMob t) {
      return switch (t) {
         case MINOS_INQUISITOR -> "Inquisitor";
         case KING_MINOS -> "King Minos";
         default -> t.display;
      };
   }

   private record Sum(String name, String id, int rank, int count) {
   }
}
