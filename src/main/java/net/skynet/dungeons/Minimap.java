package net.skynet.dungeons;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

public final class Minimap {
   private static volatile List<Minimap.Run> runs = new ArrayList<>();
   private static volatile List<Minimap.Mark> marks = new ArrayList<>();
   private static volatile int bx0 = 0;
   private static volatile int bz0 = 0;
   private static volatile int bx1 = 127;
   private static volatile int bz1 = 127;
   private static volatile int gx = -1;
   private static volatile int gz = -1;
   private static volatile int rs = 0;
   private static volatile boolean haveMap = false;
   private static volatile byte[] colors = null;
   private static volatile int selfEx = -1;
   private static volatile int selfEz = -1;
   private static final Set<String> CLEARED = new HashSet<>();
   private static boolean clearedInit = false;

   private Minimap() {
   }

   static void reset() {
      runs = new ArrayList<>();
      marks = new ArrayList<>();
      gz = -1;
      gx = -1;
      rs = 0;
      haveMap = false;
      colors = null;
      selfEz = -1;
      selfEx = -1;
      CLEARED.clear();
      clearedInit = false;
   }

   public static void tick(Minecraft mc) {
      if (Dungeon.inDungeon && mc.player != null && mc.level != null && !Dungeon.inBoss) {
         try {
            ItemStack st = mc.player.getInventory().getItem(8);
            if (st.isEmpty() || !(st.getItem() instanceof MapItem)) {
               return;
            }

            MapItemSavedData data = MapItem.getSavedData(st, mc.level);
            if (data == null || data.colors == null) {
               return;
            }

            byte[] c = data.colors;
            if (rs == 0) {
               calibrate(c);
            }

            int x0 = 128;
            int z0 = 128;
            int x1 = -1;
            int z1 = -1;

            for (int z = 0; z < 128; z++) {
               for (int x = 0; x < 128; x++) {
                  if (roomish(c[x + z * 128] & 255)) {
                     x0 = Math.min(x0, x);
                     z0 = Math.min(z0, z);
                     x1 = Math.max(x1, x);
                     z1 = Math.max(z1, z);
                  }
               }
            }

            if (x1 < 0) {
               return;
            }

            if (rs > 0) {
               int step = rs + 4;
               int ex = ex();
               int ez = ez();

               for (int i = 0; i < 6; i++) {
                  for (int j = 0; j < 6; j++) {
                     if (DungeonMap.isRoom(i, j)) {
                        int px = gx + (i - ex) * step;
                        int pz = gz + (j - ez) * step;
                        x0 = Math.min(x0, px);
                        z0 = Math.min(z0, pz);
                        x1 = Math.max(x1, px + rs - 1);
                        z1 = Math.max(z1, pz + rs - 1);
                     }
                  }
               }
            }

            int w = x1 - x0 + 1;
            int h = z1 - z0 + 1;
            int s = Math.max(w, h) + 4;
            bx0 = x0 - (s - w) / 2;
            bz0 = z0 - (s - h) / 2;
            bx1 = bx0 + s - 1;
            bz1 = bz0 + s - 1;
            List<int[]> rects = new ArrayList<>();
            Map<Long, int[]> open = new HashMap<>();

            for (int z = Math.max(0, bz0); z <= Math.min(127, bz1); z++) {
               Map<Long, int[]> next = new HashMap<>();
               int x = Math.max(0, bx0);

               while (x <= Math.min(127, bx1)) {
                  int id = c[x + z * 128] & 255;
                  int len = 1;

                  while (x + len <= Math.min(127, bx1) && (c[x + len + z * 128] & 255) == id) {
                     len++;
                  }

                  if (id >= 4) {
                     int argb = color(id);
                     long key = (long)x << 40 | (long)len << 32 | argb & 4294967295L;
                     int[] r = open.get(key);
                     if (r != null) {
                        r[3]++;
                     } else {
                        r = new int[]{x, z, len, 1, argb};
                        rects.add(r);
                     }

                     next.put(key, r);
                  }

                  x += len;
               }

               open = next;
            }

            List<Minimap.Run> out = new ArrayList<>(rects.size());

            for (int[] r : rects) {
               out.add(new Minimap.Run(r[0], r[1], r[2], r[3], r[4]));
            }

            runs = out;
            colors = (byte[])c.clone();
            trackCleared(colors);
            List<Minimap.Mark> ms = new ArrayList<>();

            for (MapDecoration d : data.getDecorations()) {
               String t = String.valueOf(d.type().unwrapKey().map(kx -> kx.identifier().getPath()).orElse(""));
               ms.add(new Minimap.Mark((d.x() + 128) / 2, (d.y() + 128) / 2, d.rot(), t.equals("frame") || t.equals("player")));
            }

            marks = ms;
            haveMap = true;
            if (rs > 0 && Dungeon.entranceX < 0) {
               for (Minimap.Mark k : ms) {
                  if (k.self()) {
                     double fx = (mc.player.getX() - -200.0) / 32.0 - (double)(k.x() - gx) / (rs + 4);
                     double fz = (mc.player.getZ() - -200.0) / 32.0 - (double)(k.z() - gz) / (rs + 4);
                     if (Math.abs(fx - Math.round(fx)) < 0.3 && Math.abs(fz - Math.round(fz)) < 0.3) {
                        selfEx = (int)Math.round(fx);
                        selfEz = (int)Math.round(fz);
                     }
                  }
               }
            }
         } catch (Exception var22) {
         }
      }
   }

   private static boolean roomish(int id) {
      return switch (id) {
         case 18, 30, 34, 62, 63, 66, 74, 82, 85, 119 -> true;
         default -> false;
      };
   }

   private static int color(int id) {
      return switch (id) {
         case 18 -> -1757138;
         case 30 -> -14702518;
         case 34 -> -1;
         case 62 -> -2065626;
         case 63 -> -9285586;
         case 66 -> -7453495;
         case 74 -> -1650130;
         case 82 -> -1081404;
         case 85 -> -12697008;
         case 119 -> -16053493;
         default -> MapColor.getColorFromPackedId(id) | 0xFF000000;
      };
   }

   private static void calibrate(byte[] c) {
      for (int z = 0; z < 128; z++) {
         for (int x = 0; x < 128; x++) {
            if ((c[x + z * 128] & 255) == 30 && (x <= 0 || (c[x - 1 + z * 128] & 255) != 30) && (z <= 0 || (c[x + (z - 1) * 128] & 255) != 30)) {
               int run = 0;

               while (x + run < 128 && (c[x + run + z * 128] & 255) == 30) {
                  run++;
               }

               if (run >= 10 && run <= 24) {
                  gx = x;
                  gz = z;
                  rs = run;
                  return;
               }
            }
         }
      }
   }

   private static int ex() {
      return Dungeon.entranceX >= 0 ? Dungeon.entranceX : (selfEx >= 0 ? selfEx : gx / (rs + 4));
   }

   private static int ez() {
      return Dungeon.entranceZ >= 0 ? Dungeon.entranceZ : (selfEz >= 0 ? selfEz : gz / (rs + 4));
   }

   private static int cellColor(byte[] c, int i, int j) {
      int step = rs + 4;
      int px = gx + (i - ex()) * step + 1;
      int pz = gz + (j - ez()) * step + 1;
      if (px >= 0 && pz >= 0 && px < 128 && pz < 128) {
         int id = c[px + pz * 128] & 255;

         return switch (id) {
            case 18, 30, 62, 63, 66, 74, 82, 85 -> id;
            default -> -1;
         };
      } else {
         return -1;
      }
   }

   private static void trackCleared(byte[] c) {
      if (rs != 0) {
         boolean[][] seen = new boolean[6][6];
         int step = rs + 4;

         for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 6; j++) {
               if (!seen[i][j]) {
                  List<int[]> cells = roomCells(i, j);
                  if (cells != null) {
                     StringBuilder key = new StringBuilder();
                     Set<Long> set = new HashSet<>();
                     cells.sort((a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));

                     for (int[] k : cells) {
                        seen[k[0]][k[1]] = true;
                        key.append(k[0]).append(',').append(k[1]).append(';');
                        set.add((long)k[0] << 32 | k[1] & 4294967295L);
                     }

                     int col = cellColor(c, i, j);
                     if (col != 30 && col != 18) {
                        boolean checked = false;

                        for (int[] k : cells) {
                           int x0 = gx + (k[0] - ex()) * step;
                           int z0 = gz + (k[1] - ez()) * step;

                           for (int z = Math.max(0, z0 + 2); z < Math.min(128, z0 + rs - 2) && !checked; z++) {
                              for (int x = Math.max(0, x0 + 2); x < Math.min(128, x0 + rs - 2); x++) {
                                 int id = c[x + z * 128] & 255;
                                 if (id == 34 || id == 30) {
                                    checked = true;
                                    break;
                                 }
                              }
                           }
                        }

                        if (checked && CLEARED.add(key.toString()) && clearedInit) {
                           RunStats.creditRoom(set);
                        }
                     }
                  }
               }
            }
         }

         clearedInit = true;
      }
   }

   public static int roomColor(int i, int j) {
      byte[] c = colors;
      return c != null && rs != 0 ? cellColor(c, i, j) : -1;
   }

   private static boolean mergedOnMap(byte[] c, int i, int j, boolean xDir, int col) {
      int step = rs + 4;
      int left = gx + (i - ex()) * step;
      int top = gz + (j - ez()) * step;
      int[][] probe = xDir
         ? new int[][]{{left + rs + 1, top + 1}, {left + rs + 1, top + rs - 2}}
         : new int[][]{{left + 1, top + rs + 1}, {left + rs - 2, top + rs + 1}};

      for (int[] p : probe) {
         if (p[0] < 0 || p[1] < 0 || p[0] >= 128 || p[1] >= 128) {
            return false;
         }

         if ((c[p[0] + p[1] * 128] & 255) != col) {
            return false;
         }
      }

      return true;
   }

   public static List<int[]> roomCells(int pcx, int pcz) {
      byte[] c = colors;
      if (c != null && rs != 0) {
         int col = cellColor(c, pcx, pcz);
         if (col < 0) {
            return null;
         }

         List<int[]> out = new ArrayList<>();
         boolean[][] seen = new boolean[6][6];
         ArrayDeque<int[]> q = new ArrayDeque<>();
         q.add(new int[]{pcx, pcz});
         seen[pcx][pcz] = true;

         while (!q.isEmpty()) {
            int[] p = q.poll();
            out.add(p);
            int i = p[0];
            int j = p[1];
            int[][] nb = new int[][]{{i + 1, j, i, j, 1}, {i - 1, j, i - 1, j, 1}, {i, j + 1, i, j, 0}, {i, j - 1, i, j - 1, 0}};

            for (int[] n : nb) {
               if (Dungeon.inGrid(n[0], n[1])
                  && !seen[n[0]][n[1]]
                  && n[2] >= 0
                  && n[3] >= 0
                  && cellColor(c, n[0], n[1]) == col
                  && mergedOnMap(c, n[2], n[3], n[4] == 1, col)) {
                  seen[n[0]][n[1]] = true;
                  q.add(new int[]{n[0], n[1]});
               }
            }
         }

         return out;
      } else {
         return null;
      }
   }

   private static double[] toMap(double wx, double wz) {
      if (rs == 0) {
         return null;
      }

      int step = rs + 4;
      return new double[]{gx + ((wx - -200.0) / 32.0 - ex()) * step, gz + ((wz - -200.0) / 32.0 - ez()) * step};
   }

   public static int height(int px) {
      return px + 26;
   }

   public static void draw(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int px) {
      Font f = mc.font;
      int h = height(px);
      Theme.box(g, x, y, px, h, Theme.alpha(-16118766, 232), Theme.alpha(-13945515, 255));
      g.fill(x + 3, y + 1, x + px - 3, y + 2, Theme.alpha(-1750963, 204));
      String head = "§c☠ §f"
         + (Dungeon.floor.isEmpty() ? "Dungeon" : (Dungeon.master() ? "Master " : "Floor ") + Dungeon.floor.substring(Dungeon.floor.length() > 1 ? 1 : 0));
      g.text(f, head, x + 5, y + 4, -1446409, false);
      String t = Dungeon.elapsedSec >= 0 ? Theme.time(Dungeon.elapsedSec * 1000L) : "";
      g.text(f, t, x + px - 5 - f.width(t), y + 4, -10390, false);
      int mx = x + 4;
      int my = y + 14;
      int ms = px - 8;
      g.fill(mx, my, mx + ms, my + ms, -16447992);
      g.enableScissor(mx, my, mx + ms, my + ms);

      try {
         if (haveMap && !runs.isEmpty()) {
            drawFromMap(g, mc, mx, my, ms);
         } else {
            drawFromScan(g, mc, mx, my, ms);
         }
      } finally {
         g.disableScissor();
      }

      String fl = "§7Secrets §f"
         + (Dungeon.secretsPct < 0.0 ? "–" : fmt(Dungeon.secretsPct) + "%")
         + " §7Crypts §f"
         + Math.min(5, Dungeon.crypts)
         + " §7Mimic "
         + (Dungeon.floorNum() >= 6 ? (Dungeon.mimicKilled ? "§a✔" : "§c✖") : "§8–");
      g.text(f, Theme.fit(f, fl, px - 10), x + 5, y + h - 11, -1446409, false);
   }

   private static String fmt(double v) {
      return v == Math.floor(v) ? String.valueOf((int)v) : String.format(Locale.ROOT, "%.1f", v);
   }

   private static void drawFromMap(GuiGraphicsExtractor g, Minecraft mc, int mx, int my, int ms) {
      int span = bx1 - bx0 + 1;
      float sc = (float)ms / span;
      g.pose().pushMatrix();
      g.pose().translate(mx, my);
      g.pose().scale(sc, sc);
      g.pose().translate(-bx0, -bz0);
      if (rs > 0) {
         int step = rs + 4;
         int ex = ex();
         int ez = ez();

         for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 6; j++) {
               if (DungeonMap.isRoom(i, j)) {
                  int px = gx + (i - ex) * step;
                  int pz = gz + (j - ez) * step;
                  int col = DungeonMap.isBlood(i, j) ? -10872294 : -14407889;
                  g.fill(px, pz, px + rs, pz + rs, col);
                  if (DungeonMap.linkX(i, j) == DungeonMap.Link.SAME) {
                     g.fill(px + rs, pz, px + step, pz + rs, col);
                  }

                  if (DungeonMap.linkZ(i, j) == DungeonMap.Link.SAME) {
                     g.fill(px, pz + rs, px + rs, pz + step, col);
                  }
               }
            }
         }
      }

      for (Minimap.Run r : runs) {
         g.fill(r.x(), r.z(), r.x() + r.len(), r.z() + r.h(), r.argb());
      }

      g.pose().popMatrix();
      long now = System.currentTimeMillis();
      float pulse = (float)(0.5 + 0.5 * Math.sin(now / 220.0));
      if (Config.D.bloodPath && (!Config.D.hidePathWhenOpen || !Dungeon.bloodEntered) && rs > 0) {
         List<int[]> p = DungeonMap.path;

         for (int k = 1; k < p.size(); k++) {
            double[] a = toMap(Dungeon.centerX(p.get(k - 1)[0]) + 0.5, Dungeon.centerZ(p.get(k - 1)[1]) + 0.5);
            double[] b = toMap(Dungeon.centerX(p.get(k)[0]) + 0.5, Dungeon.centerZ(p.get(k)[1]) + 0.5);
            int ax = sx(a[0], mx, sc);
            int ay = sy(a[1], my, sc);
            int bxp = sx(b[0], mx, sc);
            int byp = sy(b[1], my, sc);
            int col = Theme.alpha((k + now / 250L) % 2L == 0L ? -10390 : -18905, 255);
            g.fill(Math.min(ax, bxp) - 1, Math.min(ay, byp) - 1, Math.max(ax, bxp) + 1, Math.max(ay, byp) + 1, col);
         }
      }

      if (rs > 0) {
         for (Doors.Door d : Config.D.witherDoorGlow ? Doors.wither : List.<Doors.Door>of()) {
            doorDot(g, d, mx, my, sc, -12723068, pulse);
         }

         if (Doors.blood != null && !Dungeon.bloodEntered) {
            doorDot(g, Doors.blood, mx, my, sc, -1750963, pulse);
         }
      }

      if (rs > 0 && sc * rs >= 14.0F) {
         Font f = mc.font;
         synchronized (Secrets.ROOM_COUNTS) {
            for (int i = 0; i < 6; i++) {
               for (int j = 0; j < 6; j++) {
                  int[] rc = Secrets.ROOM_COUNTS.get(DungeonMap.group(i, j));
                  if (rc != null && firstCell(i, j)) {
                     double[] c = toMap(-200 + i * 32, -200 + j * 32);
                     int tx = sx(c[0], mx, sc) + 1;
                     int ty = sy(c[1], my, sc) + (int)(sc * rs) - 5;
                     g.pose().pushMatrix();
                     g.pose().translate(tx, ty);
                     g.pose().scale(0.5F, 0.5F);
                     g.text(f, rc[0] + "/" + rc[1], 0, 0, rc[0] >= rc[1] ? -11141291 : -1, true);
                     g.pose().popMatrix();
                  }
               }
            }
         }
      }

      List<int[]> drawn = new ArrayList<>();
      if (rs > 0 && Config.D.mapHeads && mc.getConnection() != null) {
         for (Player pl : mc.level.players()) {
            if (pl != mc.player) {
               PlayerInfo pi = mc.getConnection().getPlayerInfo(pl.getUUID());
               if (pi != null && Dungeon.inGrid(Dungeon.cellX(pl.getX()), Dungeon.cellZ(pl.getZ()))) {
                  double[] m = toMap(pl.getX(), pl.getZ());
                  int hx = sx(m[0], mx, sc);
                  int hy = sy(m[1], my, sc);
                  hx = Math.max(mx + 5, Math.min(mx + ms - 5, hx));
                  hy = Math.max(my + 5, Math.min(my + ms - 10, hy));
                  head(g, mc.font, pi, hx, hy, mx, mx + ms);
                  drawn.add(new int[]{(int)m[0], (int)m[1]});
               }
            }
         }
      }

      double[] me = toMap(mc.player.getX(), mc.player.getZ());

      for (Minimap.Mark k : marks) {
         if (!k.self() && (me == null || !(Math.abs(k.x() - me[0]) <= 2.0) || !(Math.abs(k.z() - me[1]) <= 2.0))) {
            boolean dup = false;

            for (int[] d : drawn) {
               if (Math.abs(d[0] - k.x()) <= 3 && Math.abs(d[1] - k.z()) <= 3) {
                  dup = true;
               }
            }

            if (!dup) {
               arrow(g, sx(k.x(), mx, sc), sy(k.z(), my, sc), k.rot() * 22.5, -10696449, 4);
            }
         }
      }

      int px;
      int py;
      if (me != null) {
         px = sx(me[0], mx, sc);
         py = sy(me[1], my, sc);
      } else {
         Minimap.Mark self = null;

         for (Minimap.Mark k : marks) {
            if (k.self()) {
               self = k;
            }
         }

         if (self == null) {
            return;
         }

         px = sx(self.x(), mx, sc);
         py = sy(self.z(), my, sc);
      }

      arrow(g, px, py, mc.player.getYRot() + 180.0F, -11141291, 5);
   }

   private static int sx(double m, int mx, float sc) {
      return mx + (int)Math.round((m - bx0) * sc);
   }

   private static int sy(double m, int my, float sc) {
      return my + (int)Math.round((m - bz0) * sc);
   }

   private static void doorDot(GuiGraphicsExtractor g, Doors.Door d, int mx, int my, float sc, int col, float pulse) {
      double[] m = toMap(d.cx(), d.cz());
      if (m != null) {
         int x = sx(m[0], mx, sc);
         int y = sy(m[1], my, sc);
         int r = 2 + (int)(pulse * 2.0F);
         g.fill(x - r - 1, y - r - 1, x + r + 2, y + r + 2, Theme.alpha(col, 80));
         g.fill(x - 2, y - 2, x + 3, y + 3, col);
      }
   }

   private static void head(GuiGraphicsExtractor g, Font f, PlayerInfo pi, int x, int y, int minX, int maxX) {
      int s = 8;
      g.fill(x - s / 2 - 1, y - s / 2 - 1, x + s / 2 + 1, y + s / 2 + 1, -16777216);

      try {
         PlayerFaceExtractor.extractRenderState(g, pi.getSkin(), x - s / 2, y - s / 2, s);
      } catch (Exception e) {
         g.fill(x - s / 2, y - s / 2, x + s / 2, y + s / 2, -10696449);
      }

      String n = pi.getProfile().name();
      float tx = Math.max(minX + 1, Math.min(maxX - 1 - f.width(n) / 2.0F, x - f.width(n) / 4.0F));
      g.pose().pushMatrix();
      g.pose().translate(tx, y + s / 2.0F + 1.0F);
      g.pose().scale(0.5F, 0.5F);
      g.text(f, n, 0, 0, -1, true);
      g.pose().popMatrix();
   }

   private static void arrow(GuiGraphicsExtractor g, int cx, int cy, double deg, int col, int r) {
      double a = Math.toRadians(deg);
      double[] tip = rot(0.0, -r * 1.3, a);
      double[] l = rot(-r * 0.85, r, a);
      double[] rr = rot(r * 0.85, r, a);
      double[] back = rot(0.0, r * 0.45, a);
      tri(g, cx + tip[0], cy + tip[1], cx + l[0], cy + l[1], cx + back[0], cy + back[1], -16777216, 1);
      tri(g, cx + tip[0], cy + tip[1], cx + rr[0], cy + rr[1], cx + back[0], cy + back[1], -16777216, 1);
      tri(g, cx + tip[0], cy + tip[1], cx + l[0], cy + l[1], cx + back[0], cy + back[1], col, 0);
      tri(g, cx + tip[0], cy + tip[1], cx + rr[0], cy + rr[1], cx + back[0], cy + back[1], col, 0);
   }

   private static double[] rot(double x, double y, double a) {
      return new double[]{x * Math.cos(a) - y * Math.sin(a), x * Math.sin(a) + y * Math.cos(a)};
   }

   private static void tri(GuiGraphicsExtractor g, double x0, double y0, double x1, double y1, double x2, double y2, int col, int grow) {
      int ya = (int)Math.floor(Math.min(y0, Math.min(y1, y2))) - grow;
      int yb = (int)Math.ceil(Math.max(y0, Math.max(y1, y2))) + grow;

      for (int y = ya; y <= yb; y++) {
         double yc = y + 0.5;
         double lo = Double.MAX_VALUE;
         double hi = -Double.MAX_VALUE;
         double[][] e = new double[][]{{x0, y0, x1, y1}, {x1, y1, x2, y2}, {x2, y2, x0, y0}};

         for (double[] s : e) {
            if (!(yc < Math.min(s[1], s[3])) && !(yc > Math.max(s[1], s[3])) && s[1] != s[3]) {
               double xi = s[0] + (yc - s[1]) * (s[2] - s[0]) / (s[3] - s[1]);
               lo = Math.min(lo, xi);
               hi = Math.max(hi, xi);
            }
         }

         if (!(lo > hi)) {
            g.fill((int)Math.floor(lo) - grow, y, (int)Math.ceil(hi) + grow, y + 1, col);
         }
      }
   }

   private static void drawFromScan(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int px) {
      Font f = mc.font;
      int N = 6;
      int u = Math.max(1, px / 29);
      int cs = u * 4;
      int gap = u;
      int ox = x + (px - (cs * 6 + gap * 5)) / 2;
      int oy = y + (px - (cs * 6 + gap * 5)) / 2;

      for (int i = 0; i < N; i++) {
         for (int j = 0; j < N; j++) {
            if (DungeonMap.isRoom(i, j)) {
               int c = scanColor(i, j);
               int rx = ox + i * (cs + gap);
               int ry = oy + j * (cs + gap);
               g.fill(rx, ry, rx + cs, ry + cs, c);
               if (DungeonMap.linkX(i, j) == DungeonMap.Link.SAME) {
                  g.fill(rx + cs, ry, rx + cs + gap, ry + cs, c);
               }

               if (DungeonMap.linkZ(i, j) == DungeonMap.Link.SAME) {
                  g.fill(rx, ry + cs, rx + cs, ry + cs + gap, c);
               }

               if (DungeonMap.linkX(i, j) == DungeonMap.Link.DOOR) {
                  g.fill(rx + cs, ry + cs / 2 - u, rx + cs + gap, ry + cs / 2 + u, door(DungeonMap.doorX(i, j), DungeonMap.openX(i, j)));
               }

               if (DungeonMap.linkZ(i, j) == DungeonMap.Link.DOOR) {
                  g.fill(rx + cs / 2 - u, ry + cs, rx + cs / 2 + u, ry + cs + gap, door(DungeonMap.doorZ(i, j), DungeonMap.openZ(i, j)));
               }
            }
         }
      }

      List<int[]> p = DungeonMap.path;
      if (Config.D.bloodPath && (!Config.D.hidePathWhenOpen || !Dungeon.bloodEntered)) {
         for (int k = 1; k < p.size(); k++) {
            int ax = ox + p.get(k - 1)[0] * (cs + gap) + cs / 2;
            int ay = oy + p.get(k - 1)[1] * (cs + gap) + cs / 2;
            int bx = ox + p.get(k)[0] * (cs + gap) + cs / 2;
            int by = oy + p.get(k)[1] * (cs + gap) + cs / 2;
            g.fill(Math.min(ax, bx) - 1, Math.min(ay, by) - 1, Math.max(ax, bx) + 1, Math.max(ay, by) + 1, -18905);
         }
      }

      double wx = (mc.player.getX() - -200.0) / 32.0;
      double wz = (mc.player.getZ() - -200.0) / 32.0;
      if (wx >= 0.0 && wz >= 0.0 && wx < N && wz < N) {
         arrow(g, ox + (int)(wx * (cs + gap)), oy + (int)(wz * (cs + gap)), mc.player.getYRot() + 180.0F, -11141291, 4);
      }

      String msg = DungeonMap.roomCount() == 0
         ? Theme.tr("§7Scanne Dungeon…", "§7Scanning dungeon…")
         : Theme.tr("§8Karte in Slot 9 fehlt", "§8No map in slot 9");
      g.text(f, msg, x + (px - f.width(msg)) / 2, y + px - 11, -7892824, false);
   }

   private static int scanColor(int i, int j) {
      if (DungeonMap.isBlood(i, j)) {
         return -1757138;
      }

      if (i == Dungeon.entranceX && j == Dungeon.entranceZ) {
         return -14702518;
      }

      DungeonMap.RoomType t = DungeonMap.TYPE[i][j];
      return t == DungeonMap.RoomType.UNKNOWN ? -11912662 : t.color;
   }

   private static int door(DungeonMap.DoorType t, boolean open) {
      if (t == null) {
         return -9285586;
      }

      return switch (t) {
         case WITHER -> open ? -11908534 : -16053493;
         case BLOOD -> open ? -8773600 : -1757138;
         case ENTRANCE -> -14702518;
         default -> -9285586;
      };
   }

   private static boolean firstCell(int i, int j) {
      int gr = DungeonMap.group(i, j);
      if (gr < 0) {
         return false;
      }

      for (int b = 0; b < 6; b++) {
         for (int a = 0; a < 6; a++) {
            if (DungeonMap.group(a, b) == gr) {
               return a == i && b == j;
            }
         }
      }

      return false;
   }

   private record Mark(int x, int z, int rot, boolean self) {
   }

   private record Run(int x, int z, int len, int h, int argb) {
   }
}
