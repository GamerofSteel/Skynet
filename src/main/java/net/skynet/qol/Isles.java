package net.skynet.qol;

/**
 * Die Inseln der Warp-Karte als kleine Nachbauten: Umriss, Farben und Wahrzeichen nach dem Aussehen im Spiel (Stand 2026).
 * u = rechts, w = nach vorn (-1..1), siehe {@link IsleWorld}.
 */
final class Isles {
   private static final String[] STONE = {"deepslate", "stone", "stone", "andesite", "stone", "andesite"};
   private static final String[] KARST = {"stone", "stone", "andesite", "andesite", "diorite", "calcite"};
   private static final String[] GREY = {"deepslate", "stone", "stone", "andesite", "andesite"};
   private static final String[] DARK = {"deepslate", "deepslate", "tuff", "stone"};
   private static final String[] MESA = {"terracotta", "orange_terracotta", "terracotta", "brown_terracotta", "terracotta"};
   private static final String[] PATH = {"path", "coarse_dirt", "path", "dirt"};
   private static final String[] COBBLE = {"stone_bricks", "andesite", "cobblestone", "stone"};

   private Isles() {
   }

   static int size(String isle) {
      return switch (isle) {
         case "Hub" -> 116;
         case "The Rift", "Crimson Isle", "Farming Islands", "The Park" -> 72;
         case "Private Island" -> 34;
         case "The Garden" -> 56;
         default -> 64;
      };
   }

   static IsleWorld build(String isle) {
      IsleWorld i = new IsleWorld(size(isle), isle.hashCode() & 0xFFFF);
      switch (isle) {
         case "Hub" -> hub(i);
         case "The End" -> end(i);
         case "Crimson Isle" -> crimson(i);
         case "Golemforge" -> gold(i);
         case "Deep Caverns" -> caverns(i);
         case "Dwarven Mines" -> dwarven(i);
         case "Crystal Hollows" -> hollows(i);
         case "Torrhus Canyon" -> torrhus(i);
         case "Spider's Den" -> spider(i);
         case "Farming Islands" -> farming(i);
         case "Dungeon Hub" -> dungeon(i);
         case "Galatea" -> galatea(i);
         case "The Park" -> park(i);
         case "Private Island" -> home(i);
         case "The Garden" -> garden(i);
         case "Lotus Atoll" -> lotus(i);
         case "Backwater Bayou" -> bayou(i);
         case "The Rift" -> rift(i);
         default -> jerry(i);
      }
      return i;
   }

   private static String[] s(String... a) {
      return a;
   }

   // ---------------------------------------------------------------- Hub

   private static void hub(IsleWorld i) {
      i.land(new double[][]{{-0.62, -0.28, 0.36}, {-0.30, -0.08, 0.42}, {0.02, -0.34, 0.52}, {0.42, -0.22, 0.50}, {0.62, 0.10, 0.34}, {0.10, 0.18, 0.44}, {0.20, 0.52, 0.42}, {0.40, 0.36, 0.38}},
         (u, w, e) -> 1 + 2.4 * i.fbm(u * 4, w * 4, 1) + (u < -0.3 ? 2 : 0), s("grass"), s("dirt"), STONE, 24, 8);
      // Felskranz
      i.scatterRocks(46, 1.8, 3.6, 1.9, 0.02, 0.10, KARST);
      // Friedhof hinten: kahle Bäume, Gräber
      i.patch(0.05, -0.68, 16, "podzol", "coarse_dirt", "podzol", "gravel");
      // Fluss durch die Insel
      i.river(3.4, 0, "water", "gravel", -0.34, -0.42, -0.10, -0.40, 0.10, -0.28, 0.36, -0.28, 0.46, -0.05, 0.58, 0.10, 0.74, 0.30, 0.86, 0.38);
      i.pool(0.58, 0.20, 0.13, 0.10, 0, "water", "grass");
      i.pool(0.44, 0.38, 0.09, 0.06, 0, "water", "sand");
      // Wege
      i.path(2.6, PATH, -0.70, -0.16, -0.48, -0.06, -0.30, -0.18, -0.02, -0.14, 0.14, -0.08);
      i.path(2.4, PATH, 0.22, -0.18, 0.20, -0.44, 0.06, -0.62, -0.08, -0.72);
      i.path(2.2, PATH, 0.26, -0.10, 0.50, -0.30, 0.72, -0.30);
      i.path(2.2, PATH, 0.24, 0.02, 0.22, 0.24, 0.36, 0.44);
      i.path(2.0, PATH, -0.30, 0.02, -0.18, 0.28, 0.02, 0.50);
      // Schneeberg in der Mitte
      double[][] m = {{-0.10, 0.02, 9, 30}, {-0.20, 0.06, 7, 22}, {0.00, 0.08, 7, 20}, {-0.13, -0.10, 7, 21}, {-0.24, -0.03, 5, 14}, {0.04, -0.02, 5, 15}, {-0.16, 0.18, 6, 14}, {-0.02, 0.20, 5, 11}, {-0.27, 0.12, 4, 9}};
      for (double[] q : m) {
         i.rock(q[0], q[1], q[2], q[3], q[3] > 18 ? s("stone", "stone", "andesite", "andesite", "diorite", "snow", "snow") : KARST);
      }
      // Burgruine links
      int rx = i.x(-0.72, -0.34), rz = i.z(-0.72, -0.34);
      i.flat(-0.72, -0.34, 11, 5, "stone_bricks", "cracked_stone_bricks", "grass", "stone_bricks");
      String[] ruin = {"stone_bricks", "cracked_stone_bricks", "stone_bricks", "mossy_stone_bricks", "andesite"};
      i.tower(rx - 6, rz - 5, 5, 2.4, 13, ruin, "bricks", 6);
      i.tower(rx + 6, rz - 6, 5, 2.2, 15, ruin, "bricks", 6);
      i.tower(rx + 1, rz - 8, 5, 2.6, 10, ruin, "bricks", 0);
      i.tower(rx - 7, rz + 5, 5, 2.0, 8, ruin, "bricks", 0);
      i.tower(rx + 6, rz + 5, 5, 2.0, 6, ruin, "bricks", 0);
      for (int k = -6; k <= 6; k++) {
         int a = 3 + (int)(4 * IsleWorld.hash(k, 3, 5));
         i.box(rx + k, 6, rz - 7, rx + k, 6 + a, rz - 7, ruin[Math.floorMod(k, 5)]);
         int b = 2 + (int)(4 * IsleWorld.hash(k, 9, 5));
         i.box(rx - 7, 6, rz + k, rx - 7, 6 + b, rz + k, ruin[Math.floorMod(k + 2, 5)]);
         if (k % 3 != 0) {
            i.box(rx + k, 6, rz + 6, rx + k, 6 + b / 2, rz + 6, ruin[Math.floorMod(k, 5)]);
         }
      }
      // Eichenwald links hinten
      for (int k = 0; k < 34; k++) {
         double u = -0.52 + i.r.nextDouble() * 0.50, w = -0.52 + i.r.nextDouble() * 0.34;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.is(x, z, "grass") && i.edge(x, z) > 0.05) {
            i.treeAt(x, z, 3 + i.r.nextInt(2), 2.2 + i.r.nextDouble(), 0.8, "oak", "~oak", "~oak2");
         }
      }
      for (int k = 0; k < 16; k++) {
         double u = -0.60 + i.r.nextDouble() * 0.30, w = 0.02 + i.r.nextDouble() * 0.14 - (k % 2) * 0.12;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.is(x, z, "grass") && i.edge(x, z) > 0.03) {
            i.treeAt(x, z, 2, 1.9, 0.8, "oak", "~oak2", "~oak");
         }
      }
      for (int k = 0; k < 13; k++) {
         double u = -0.16 + i.r.nextDouble() * 0.42, w = -0.82 + i.r.nextDouble() * 0.26;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.edge(x, z) > 0.03 && i.is(x, z, "podzol", "coarse_dirt", "gravel", "grass")) {
            i.deadTreeAt(x, z, 5 + i.r.nextInt(4), "dark_oak");
         }
      }
      for (int k = 0; k < 26; k++) {
         double u = -0.10 + i.r.nextDouble() * 0.30, w = -0.80 + i.r.nextDouble() * 0.24;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.edge(x, z) > 0.03 && i.is(x, z, "podzol", "coarse_dirt", "gravel")) {
            i.set(x, i.ground(x, z) + 1, z, k % 3 == 0 ? "stone_post" : "stone_brick_slab");
         }
      }
      // Dorf: Platz mit Brunnen, Häuser mit roten Ziegeldächern
      i.flat(0.20, -0.02, 6.5, 2, COBBLE);
      int px = i.x(0.20, -0.02), pz = i.z(0.20, -0.02);
      i.box(px - 1, 3, pz - 1, px + 1, 3, pz + 1, "stone_brick_slab");
      i.set(px, 3, pz, "portal");
      for (int[] d : new int[][]{{3, 3}, {-3, 3}, {3, -3}, {-3, -3}}) {
         i.set(px + d[0], 3, pz + d[1], "gem_magenta");
         i.set(px + d[0], 4, pz + d[1], "gem_magenta");
      }
      String[] roofs = {"red_terracotta", "bricks", "orange_terracotta", "bricks", "red_terracotta"};
      double[][] h = {{0.28, -0.16, 6, 5}, {0.36, -0.05, 5, 6}, {0.34, 0.08, 6, 5}, {0.42, -0.16, 5, 5}, {0.14, -0.20, 5, 6}, {0.24, 0.14, 5, 5}, {0.46, 0.04, 5, 5}, {0.30, -0.30, 5, 5}, {0.52, 0.30, 5, 4}, {0.12, 0.10, 4, 5}};
      for (int k = 0; k < h.length; k++) {
         i.houseOn(h[k][0], h[k][1], (int)h[k][2], (int)h[k][3], 3 + k % 2, k % 2 == 0, k % 3 == 0 ? "white_terracotta" : k % 3 == 1 ? "birch_planks" : "stripped_oak_log", "dark_oak", roofs[k % 5], "spruce_planks");
      }
      // Auktionshaus gelb, Basar türkis, dunkelrote Halle
      i.houseOn(0.10, -0.32, 7, 6, 4, true, "nether_bricks", "blackstone", "red_nether_bricks", "nether_bricks");
      i.houseOn(0.02, -0.26, 5, 5, 3, false, "nether_bricks", "blackstone", "red_nether_bricks", "nether_bricks");
      i.houseOn(0.40, 0.20, 5, 5, 3, false, "birch_planks", "oak", "cyan_terracotta", "warped_planks");
      i.houseOn(0.50, -0.24, 5, 5, 3, true, "oak_planks", "dark_oak", "yellow_terracotta", "hay");
      i.tower(i.x(0.22, -0.13), i.z(0.22, -0.13), 2, 1.6, 8, s("birch_planks", "stripped_oak_log"), "red_terracotta", 6);
      // Felder und Kolosseum rechts
      field(i, 0.60, -0.40, 6, 4, "wheat_stage7");
      field(i, 0.44, -0.46, 5, 4, "carrots_stage3");
      field(i, 0.70, -0.20, 4, 4, "wheat_stage7");
      i.houseOn(0.55, -0.52, 6, 5, 3, true, "red_terracotta", "oak", "spruce_planks", "dark_oak_planks");
      ring(i, 0.63, -0.03, 5.2, 4, "sandstone", "smooth_sandstone");
      for (int k = 0; k < 13; k++) {
         double u = 0.36 + i.r.nextDouble() * 0.40, w = 0.24 + i.r.nextDouble() * 0.26;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.is(x, z, "grass", "sand") && i.edge(x, z) > 0.03) {
            i.spruceAt(x, z, 8 + i.r.nextInt(3), 2.3, "spruce", "~spruce", null);
         }
      }
      // Zaubererturm: weiß mit blauem Spitzdach
      int wx = i.x(0.06, 0.30), wz = i.z(0.06, 0.30);
      int wy = Math.max(2, i.ground(wx, wz));
      i.tower(wx, wz, wy, 2.3, 13, s("white_terracotta", "white_concrete", "calcite"), "blue_concrete", 11);
      i.tower(wx + 3, wz + 1, wy + 7, 1.2, 4, s("white_concrete"), "blue_concrete", 6);
      i.set(wx, wy + 26, wz, "gem_light_blue");
      i.fx.add(new IsleWorld.Fx("spark", wx, wy + 24, wz, 3, 0x7FC8FF));
      // der riesige dunkle Baum vorn
      int tx = i.x(0.24, 0.56), tz = i.z(0.24, 0.56), ty = i.ground(tx, tz);
      for (int[] d : new int[][]{{0, 0}, {1, 0}, {0, 1}, {-1, 0}, {0, -1}, {1, 1}, {2, 0}, {0, 2}}) {
         i.box(tx + d[0], ty + 1, tz + d[1], tx + d[0], ty + 11, tz + d[1], "dark_oak");
      }
      i.blob(tx, ty + 15, tz, 14, 7, "~dark", "~dark2");
      double[][] b = {{-9, 11, 4, 7}, {8, 12, -6, 8}, {7, 10, 8, 8}, {-6, 11, -9, 7}, {12, 8, 2, 6}, {0, 9, 12, 7}, {-12, 8, -2, 5}};
      for (double[] q : b) {
         i.blob(tx + q[0], ty + q[1], tz + q[2], q[3], q[3] * 0.6, "~dark", "~dark2");
      }
      i.weep(0.12, 3, "~dark", "~dark2");
      i.houseOn(0.10, 0.78, 5, 5, 3, true, "dark_oak_planks", "dark_oak", "crimson_planks", "red_nether_bricks");
      i.flora(0.20, s("grass"), "+short_grass", "+short_grass", "+short_grass", "+dandelion", "+poppy", "+cornflower");
      for (double[] q : new double[][]{{0.08, -0.04}, {0.28, 0.06}, {0.18, -0.36}, {0.44, -0.32}, {-0.42, -0.07}, {0.14, 0.36}}) {
         i.lampAt(q[0], q[1], "spruce_post", "glow");
      }
      i.fx("smoke", 0.10, -0.32, 3, 1, 0xC8C8D0);
      i.fx("smoke", 0.36, -0.05, 3, 1, 0xC8C8D0);
      i.fx("leaf", 0.24, 0.56, -4, 12, 0x4FA03E);
      i.fx("snow", -0.10, 0.02, 2, 5, 0xFFFFFF);
   }

   private static void field(IsleWorld i, double u, double w, int a, int b, String crop) {
      int cx = i.x(u, w), cz = i.z(u, w);
      for (int x = cx - a; x <= cx + a; x++) {
         for (int z = cz - b; z <= cz + b; z++) {
            if (i.edge(x, z) > 0.02 && i.is(x, z, "grass", "dirt", "path", "coarse_dirt", "lush")) {
               int y = i.ground(x, z);
               i.set(x, y, z, x == cx ? "water" : "farmland");
               if (x != cx) {
                  i.set(x, y + 1, z, "+" + crop);
               }
            }
         }
      }
   }

   private static void ring(IsleWorld i, double u, double w, double rad, int h, String a, String b) {
      int cx = i.x(u, w), cz = i.z(u, w);
      int y = Math.max(1, i.ground(cx, cz));
      i.flat(u, w, rad + 1, y, a.startsWith("deepslate") ? "tuff" : "sand");
      int m = (int)rad + 1;
      for (int x = -m; x <= m; x++) {
         for (int z = -m; z <= m; z++) {
            double d = Math.hypot(x, z);
            if (d <= rad + 0.4 && d > rad - 2) {
               int hh = d > rad - 0.8 ? h : h / 2;
               i.box(cx + x, y + 1, cz + z, cx + x, y + hh, cz + z, d > rad - 0.8 && (x + z) % 3 == 0 ? b : a);
            }
         }
      }
   }

   // ---------------------------------------------------------------- Kampf

   private static void end(IsleWorld i) {
      i.sun = 0xE8C8FF;
      i.sky = 0x9A78E8;
      i.land(new double[][]{{0, 0, 0.74}}, (u, w, e) -> 4 + 7 * Math.sqrt(Math.max(0, e)), s("obsidian", "black_concrete", "obsidian"), s("obsidian"), s("obsidian", "black_concrete"), 14, 11);
      // Schluchten: leuchtendes Violett, Endstein an den Rändern
      for (int x = 0; x < i.n; x++) {
         for (int z = 0; z < i.n; z++) {
            if (i.edge(x, z) <= 0.02) {
               continue;
            }
            double a = Math.abs(i.fbm(x * 0.085, z * 0.085, 60) - 0.5) * 2;
            int g = i.ground(x, z);
            if (a < 0.15) {
               for (int k = 0; k < 4; k++) {
                  i.set(x, g - k, z, (short)0);
               }
               i.set(x, g - 4, z, a < 0.09 ? "crack" : "purpur_block");
            } else if (a < 0.23) {
               i.set(x, g, z, IsleWorld.hash(x, z, 4) < 0.7F ? "end_stone" : "amethyst_block");
            }
         }
      }
      // Stachelpanzer rundum
      for (int k = 0; k < 92; k++) {
         double y = 0.95 - 1.55 * (k + 0.5) / 92;
         double a = k * 2.39996;
         double s = Math.sqrt(Math.max(0, 1 - y * y));
         double dx = Math.cos(a) * s, dz = Math.sin(a) * s;
         double r0 = i.R * 0.62;
         double gx = i.c + dx * r0, gz = i.c + dz * r0;
         double gy = y * 13 + 1;
         if (y > 0.45 && k % 3 != 0 || y > 0.2 && Math.abs(i.fbm(gx * 0.085, gz * 0.085, 60) - 0.5) * 2 < 0.24) {
            continue;
         }
         double len = 8 + 6 * i.r.nextDouble() + (s > 0.8 ? 3 : 0);
         double up = y > 0 ? 0.55 : 0;
         i.cone(gx, gy, gz, gx + dx * len, gy + (y + up) * len, gz + dz * len, 2.9 + 1.2 * i.r.nextDouble(), "obsidian", "obsidian", "obsidian", "crying_obsidian", "obsidian", "crying_obsidian", "amethyst_block", "violet");
      }
      // Drachennest aus Endstein
      int cx = i.x(-0.30, 0.20), cz = i.z(-0.30, 0.20);
      int g = Math.min(14, i.ground(cx, cz));
      i.blob(cx, g + 1, cz, 4, 3, "end_stone", "end_stone_bricks");
      i.cone(cx, g + 2, cz, cx + 1, g + 9, cz + 1, 1.8, "end_stone", "end_stone_bricks", "end_stone");
      i.arc(cx, g + 7, cz, cx + 6, g + 5, cz + 3, 3, 1.0, "end_stone");
      i.arc(cx, g + 7, cz, cx - 4, g + 4, cz + 6, 3, 1.0, "end_stone");
      i.set(cx + 1, g + 10, cz + 1, "gem_magenta");
      i.fx("spark", 0, 0, 3, 18, 0xD27BFF);
      i.fx("spark", 0.2, 0.3, 1, 12, 0x9A4CFF);
   }

   private static void crimson(IsleWorld i) {
      i.sun = 0xFFD9B8;
      i.sky = 0xC98A86;
      i.land(new double[][]{{-0.42, -0.36, 0.44}, {-0.48, 0.24, 0.46}, {0.08, -0.12, 0.52}, {0.10, 0.34, 0.44}, {0.55, 0.06, 0.40}},
         (u, w, e) -> 2 + 2.5 * i.fbm(u * 4, w * 4, 1) + (w < -0.2 && u < 0 ? 5 : 0), s("netherrack", "nylium", "netherrack"), s("netherrack"), s("netherrack", "netherrack", "nether_bricks", "blackstone"), 20, 7);
      i.patch(-0.44, -0.40, 17, "orange_terracotta", "red_sandstone", "orange_terracotta");
      i.patch(0.52, 0.10, 14, "tuff", "gravel", "andesite");
      i.patch(0.22, -0.32, 15, "blackstone", "basalt", "tuff");
      // Lavakaskaden am linken Vorderrand
      for (int x = 0; x < i.n; x++) {
         for (int z = 0; z < i.n; z++) {
            double u = i.u(x, z), w = i.w(x, z);
            float e = i.edge(x, z);
            if (e > 0 && e < 0.13 && u < -0.30 && w > 0.02 && IsleWorld.noise(x * 0.5, z * 0.5, 7) > 0.45) {
               int g = i.ground(x, z);
               for (int k = 0; k < 18; k++) {
                  i.set(x, g - k, z, "lava");
               }
            }
         }
      }
      i.pool(-0.46, 0.22, 0.13, 0.10, 2, "lava", "magma");
      // Vulkan
      i.rock(0.02, -0.08, 14, 24, "blackstone", "basalt", "basalt", "tuff", "basalt");
      int vx = i.x(0.02, -0.08), vz = i.z(0.02, -0.08);
      int top = i.ground(vx, vz);
      for (int a = -3; a <= 3; a++) {
         for (int b = -3; b <= 3; b++) {
            if (Math.hypot(a, b) < 3.4) {
               for (int y = top - 2; y < top + 4; y++) {
                  i.set(vx + a, y, vz + b, (short)0);
               }
               i.set(vx + a, top - 3, vz + b, "lava");
            }
         }
      }
      for (double ang : new double[]{0.2, 0.75, 1.35, 1.9}) {
         double q = 0;
         for (double d = 2; d < 17; d += 0.5) {
            q += (i.r.nextDouble() - 0.5) * 0.12;
            int x = vx + (int)Math.round(Math.cos(ang + q) * d), z = vz + (int)Math.round(Math.sin(ang + q) * d);
            int g = i.ground(x, z);
            if (g != IsleWorld.NONE) {
               i.set(x, g, z, "lava");
               i.set(x, g - 1, z, "lava");
               i.set(x, g - 2, z, "lava");
            }
         }
      }
      i.fx.add(new IsleWorld.Fx("smoke", vx, top + 1, vz, 2, 0x6A5A5A));
      i.fx.add(new IsleWorld.Fx("ember", vx, top, vz, 3, 0xFF9A3A));
      // Basaltsäulen und Türme hinten rechts
      for (int k = 0; k < 26; k++) {
         double u = 0.16 + i.r.nextDouble() * 0.40, w = -0.50 + i.r.nextDouble() * 0.36;
         i.rock(u, w, 1.6 + i.r.nextDouble() * 1.4, 6 + i.r.nextInt(9), "blackstone", "basalt", "basalt", "tuff");
      }
      // Schädel
      int sx = i.x(0.40, -0.22), sz = i.z(0.40, -0.22), sy = Math.max(6, i.ground(sx, sz));
      i.blob(sx, sy + 3, sz, 3.4, 4, "bone", "smooth_sandstone");
      i.box(sx + 2, sy + 3, sz + 1, sx + 4, sy + 4, sz + 1, "black_concrete");
      i.box(sx + 1, sy + 3, sz + 2, sx + 1, sy + 4, sz + 4, "black_concrete");
      i.box(sx - 1, sy + 3, sz + 2, sx - 1, sy + 4, sz + 4, "black_concrete");
      i.box(sx + 2, sy + 3, sz - 1, sx + 4, sy + 4, sz - 1, "black_concrete");
      // Festung der Barbaren oben links
      int fx = i.x(-0.22, -0.60), fz = i.z(-0.22, -0.60), fy = Math.max(4, i.ground(fx, fz));
      String[] red = {"nether_bricks", "red_nether_bricks", "nether_bricks", "blackstone"};
      for (int[] d : new int[][]{{-6, -2}, {0, -5}, {6, -4}, {3, 2}, {-4, 4}}) {
         i.tower(fx + d[0], fz + d[1], fy, 2.1, 6 + Math.abs(d[0]) % 4, red, "red_nether_bricks", 3);
      }
      for (int k = 0; k < 5; k++) {
         i.arc(fx - 6 + k * 3, fy, fz + 6, fx - 6 + k * 3, fy + 5, fz + 1, 4, 0.5, "bone");
      }
      // Magierstadt rechts: dunkle Spitzen
      for (double[] q : new double[][]{{0.50, 0.12, 10}, {0.62, 0.02, 14}, {0.72, 0.08, 12}, {0.66, 0.20, 9}, {0.44, 0.24, 7}, {0.80, 0.00, 9}, {0.56, 0.28, 8}}) {
         int x = i.x(q[0], q[1]), z = i.z(q[0], q[1]);
         if (i.edge(x, z) > 0) {
            i.tower(x, z, Math.max(2, i.ground(x, z)), 1.7, (int)q[2], s("dark_oak_planks", "nether_bricks", "stripped_dark_oak_log"), "blackstone", 6);
         }
      }
      i.houseOn(0.58, 0.14, 7, 5, 4, true, "stripped_dark_oak_log", "blackstone", "nether_bricks", "blackstone");
      // Wüste links oben: Knochen, Felsen
      for (int k = 0; k < 9; k++) {
         i.rock(-0.66 + i.r.nextDouble() * 0.44, -0.60 + i.r.nextDouble() * 0.36, 1.4 + i.r.nextDouble() * 1.4, 3 + i.r.nextInt(5), "tuff", "andesite", "stone");
      }
      i.arc(i.x(-0.52, -0.22), 7, i.z(-0.52, -0.22), i.x(-0.44, -0.20), 7, i.z(-0.44, -0.20), 6, 0.5, "bone");
      i.arc(i.x(-0.48, -0.26), 7, i.z(-0.48, -0.26), i.x(-0.40, -0.24), 7, i.z(-0.40, -0.24), 6, 0.5, "bone");
      for (int k = 0; k < 12; k++) {
         double u = -0.36 + i.r.nextDouble() * 0.60, w = 0.26 + i.r.nextDouble() * 0.34;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.edge(x, z) > 0.05 && i.is(x, z, "netherrack", "nylium")) {
            i.treeAt(x, z, 4 + i.r.nextInt(3), 2, 0.6, "crimson", "nether_wart_block", "nether_wart_block");
            i.add(x + 1, i.ground(x, z) - 3, z + 1, "shroom");
         }
      }
      i.flora(0.14, s("nylium", "netherrack"), "+crimson_roots");
      i.fx("ember", -0.46, 0.22, 1, 6, 0xFFB050);
      i.fx("ember", -0.60, 0.40, 0, 6, 0xFF8030);
   }

   private static void spider(IsleWorld i) {
      i.sky = 0x8890B8;
      i.land(new double[][]{{-0.38, -0.18, 0.52}, {0.40, 0.00, 0.50}, {0.00, 0.12, 0.52}, {-0.30, 0.20, 0.42}},
         (u, w, e) -> 2 + 3 * i.fbm(u * 4, w * 4, 1), s("coarse_dirt", "gray_concrete_powder", "tuff", "podzol"), s("tuff", "deepslate"), s("deepslate", "stone", "tuff", "stone"), 18, 6);
      i.path(2.6, s("path", "coarse_dirt", "path"), 0.04, -0.52, -0.04, -0.20, 0.06, 0.02, 0.02, 0.30, 0.20, 0.36, 0.34, 0.20);
      i.path(2.2, s("path"), -0.04, -0.14, -0.34, 0.02, -0.52, 0.10, -0.62, -0.10);
      i.scatterRocks(40, 1.4, 2.6, 2.0, 0.02, 0.15, "deepslate", "tuff", "stone", "andesite");
      i.scatterRocks(12, 1.2, 2.2, 1.8, 0.2, 0.7, "deepslate", "tuff", "stone", "andesite");
      // Spinnennest: hoher Hügel mit Krater
      i.rock(0.44, -0.10, 14, 14, "deepslate", "tuff", "stone", "tuff");
      i.rock(0.46, -0.12, 10, 24, "stone", "tuff", "stone", "deepslate");
      i.rock(0.62, 0.02, 6, 15, "stone", "tuff", "deepslate");
      i.rock(0.30, -0.02, 5, 12, "stone", "tuff", "deepslate");
      int mx = i.x(0.46, -0.12), mz = i.z(0.46, -0.12), my = i.ground(mx, mz);
      for (int a = -5; a <= 5; a++) {
         for (int b = -5; b <= 5; b++) {
            double d = Math.hypot(a, b);
            if (d < 5) {
               int floor = my - (d < 3.4 ? 6 : 3);
               for (int y = floor; y < my + 4; y++) {
                  i.set(mx + a, y, mz + b, y == floor ? "blackstone" : "air");
               }
            }
         }
      }
      // Höhleneingänge und Netze am Hang
      for (int[] q : new int[][]{{9, 0, 8}, {4, 8, 13}, {-2, 10, 7}, {10, 4, 17}, {7, 6, 6}}) {
         i.blob(mx + q[0], q[2], mz + q[1], 1.6, 1.6, "black_concrete");
         i.set(mx + q[0] + 1, q[2] - 1, mz + q[1] + 1, "shroom");
      }
      web(i, mx + 6, my - 3, mz + 5, i.x(0.12, 0.10), 6, i.z(0.12, 0.10));
      web(i, mx + 7, my - 6, mz - 2, mx + 17, 4, mz - 3);
      web(i, mx - 1, my - 4, mz + 8, mx - 3, 3, mz + 17);
      web(i, i.x(0.55, 0.42), 0, i.z(0.55, 0.42), i.x(0.42, 0.52), -10, i.z(0.42, 0.52));
      // Drachenskelett links hinten
      int bx = i.x(-0.50, -0.34), bz = i.z(-0.50, -0.34);
      int hx = i.x(-0.10, -0.40), hz = i.z(-0.10, -0.40);
      i.arc(bx, 8, bz, hx, 9, hz, 7, 1.3, "bone");
      for (int k = 1; k < 9; k += 2) {
         double t = k / 9.0;
         double x = bx + (hx - bx) * t, z = bz + (hz - bz) * t, y = 8 + t + Math.sin(t * Math.PI) * 7;
         i.arc(x, y, z, x + 4, 3, z + 4, 2, 0.5, "bone");
         i.arc(x, y, z, x - 3, 4, z - 3, 2, 0.5, "bone");
      }
      i.blob(hx + 1, 11, hz, 3, 2.6, "bone");
      i.cone(hx + 2, 10, hz + 1, hx + 7, 8, hz + 3, 1.6, "bone", "smooth_sandstone");
      i.cone(hx, 13, hz, hx - 2, 18, hz - 3, 0.8, "bone");
      i.cone(hx + 2, 13, hz - 1, hx + 1, 18, hz - 5, 0.8, "bone");
      i.set(hx + 3, 12, hz + 1, "gem_lime");
      i.arc(bx + 6, 12, bz - 4, i.x(-0.30, 0.02), 4, i.z(-0.30, 0.02), 8, 0.6, "bone");
      i.arc(bx + 9, 13, bz - 5, i.x(-0.18, -0.06), 4, i.z(-0.18, -0.06), 7, 0.6, "bone");
      // grüner Tümpel, Arachnes Heiligtum
      i.pool(-0.54, 0.10, 0.10, 0.06, 2, "murk", "moss_block");
      i.houseOn(0.16, 0.00, 6, 5, 2, true, "mossy_cobblestone", "dark_oak", "dark_oak_planks", "spruce_planks");
      ring(i, -0.18, 0.20, 5, 3, "deepslate_bricks", "cracked_deepslate_bricks");
      int ax = i.x(-0.18, 0.20), az = i.z(-0.18, 0.20);
      i.set(ax, i.ground(ax, az) + 1, az, "gem_red");
      for (int k = 0; k < 5; k++) {
         double u = -0.10 + i.r.nextDouble() * 0.44, w = 0.30 + i.r.nextDouble() * 0.20;
         i.deadTreeAt(i.x(u, w), i.z(u, w), 5, "dark_oak");
      }
      i.deadTreeAt(i.x(-0.80, 0.0), i.z(-0.80, 0.0), 6, "dark_oak");
      i.treeAt(i.x(0.10, -0.50), i.z(0.10, -0.50), 6, 2.6, 0.8, "crimson", "red_nether_bricks", "nether_wart_block");
      i.set(i.x(0.12, -0.46), 6, i.z(0.12, -0.46), "shroom");
      i.flora(0.05, s("coarse_dirt", "podzol"), "+dead_bush", "+cobweb", "+brown_mushroom");
      i.fx("mist", -0.54, 0.10, 1, 4, 0x7CFF8A);
      i.fx("spark", -0.18, 0.20, 3, 2, 0xFF5050);
   }

   private static void web(IsleWorld i, int x0, int y0, int z0, int x1, int y1, int z1) {
      i.arc(x0, y0, z0, x1, y1, z1, -3, 0.4, "white_wool");
      i.arc(x0 + 1, y0 - 3, z0 + 1, x1, y1, z1, -3, 0.4, "white_wool");
      for (int k = 1; k < 5; k++) {
         double t = k / 5.0;
         int x = (int)(x0 + (x1 - x0) * t), z = (int)(z0 + (z1 - z0) * t);
         int y = (int)(y0 + (y1 - y0) * t - Math.sin(t * Math.PI) * 3);
         i.box(x, y - 2, z, x, y, z, "web");
      }
   }

   // ---------------------------------------------------------------- Bergbau

   private static void gold(IsleWorld i) {
      i.land(new double[][]{{0, 0, 0.86}}, (u, w, e) -> 1 + 1.6 * i.fbm(u * 3, w * 3, 1) + (w < -0.1 ? 1 : 0), s("coarse_dirt", "dirt", "path", "coarse_dirt"), s("dirt"),
         s("stone", "stone", "andesite", "stone", "gold_ore"), 24, 11);
      for (int k = 0; k < 22; k++) {
         double a = Math.PI * (0.95 + 1.1 * k / 21.0);
         double d = 0.56 + 0.18 * i.r.nextDouble();
         i.rock(Math.cos(a) * d, Math.sin(a) * d * 0.95, 4 + 3 * i.r.nextDouble(), 12 + 16 * i.r.nextDouble() * Math.max(0.3, -Math.sin(a)) + (Math.cos(a) > 0.1 ? 7 : 0), "stone", "stone", "andesite", "stone", "andesite", "andesite");
      }
      i.rock(0.36, -0.36, 9, 32, "stone", "stone", "andesite", "andesite", "stone", "andesite");
      i.rock(-0.14, -0.52, 9, 24, "stone", "stone", "andesite", "andesite");
      i.rock(0.10, -0.50, 8, 27, "stone", "andesite", "stone", "andesite");
      i.scatterRocks(10, 1.5, 3, 1.9, 0.03, 0.16, "stone", "andesite", "stone", "andesite");
      // Lavaadern in den Felsen
      for (double u : new double[]{-0.22, 0.02, 0.10}) {
         for (double w = -0.62; w < -0.18; w += 0.012) {
            int x = i.x(u + 0.05 * Math.sin(w * 22), w), z = i.z(u + 0.05 * Math.sin(w * 22), w);
            int g = i.ground(x, z);
            if (g > 4) {
               i.box(x, g - 3, z, x, g, z, "lava");
            }
         }
      }
      i.patch(-0.04, 0.26, 12, "stone", "andesite", "coarse_dirt", "stone");
      // Tor zur Mine: heller Stein, goldene Kanten, dunkle Dächer
      int gx = i.x(0.05, -0.08), gz = i.z(0.05, -0.08);
      i.flat(0.05, -0.08, 9, 3, "polished_andesite", "stone_bricks");
      for (int[] d : new int[][]{{-5, 4}, {4, -5}}) {
         int x = gx + d[0], z = gz + d[1];
         i.box(x - 2, 4, z - 2, x + 2, 12, z + 2, "polished_diorite");
         i.box(x - 2, 4, z - 2, x + 2, 4, z + 2, "gold_block");
         i.box(x - 3, 13, z - 3, x + 3, 13, z + 3, "gold_block");
         i.box(x - 2, 14, z - 2, x + 2, 14, z + 2, "dark_oak_planks");
         i.box(x - 1, 15, z - 1, x + 1, 15, z + 1, "dark_oak_planks");
      }
      for (int k = -4; k <= 3; k++) {
         i.box(gx + k, 11, gz - k - 1, gx + k + 1, 13, gz - k, "polished_andesite");
         i.box(gx + k, 14, gz - k - 1, gx + k + 1, 14, gz - k, "gold_block");
         i.box(gx + k, 15, gz - k - 1, gx + k + 1, 15, gz - k, "dark_oak_planks");
         i.box(gx + k - 1, 4, gz - k - 2, gx + k, 10, gz - k - 1, "black_concrete");
      }
      i.arc(gx - 3, 16, gz + 3, gx + 3, 16, gz - 3, 5, 1.0, "gold_block");
      i.set(gx, 17, gz, "glow");
      i.houseOn(-0.38, 0.02, 7, 6, 3, true, "stone_bricks", "gold_block", "dark_oak_planks", "gold_block");
      i.houseOn(0.42, 0.10, 6, 6, 3, false, "stone_bricks", "gold_block", "dark_oak_planks", "gold_block");
      // Marktstände und Loren
      stall(i, -0.24, 0.24, "blue_wool");
      stall(i, 0.18, 0.26, "red_wool");
      for (double[] q : new double[][]{{-0.46, 0.26}, {-0.40, 0.32}, {0.30, 0.48}, {0.10, 0.52}, {-0.52, 0.20}}) {
         int x = i.x(q[0], q[1]), z = i.z(q[0], q[1]), g = i.ground(x, z);
         i.box(x, g + 1, z, x + 1, g + 2, z + 1, "oak_planks");
         i.set(x, g + 3, z, i.r.nextBoolean() ? "raw_gold_block" : "gold_ore");
      }
      i.blob(i.x(0.06, 0.46), 1, i.z(0.06, 0.46), 2.4, 1.2, "black_concrete");
      for (double[] q : new double[][]{{-0.14, 0.40}, {0.30, 0.30}, {-0.10, 0.12}, {0.20, 0.08}}) {
         i.lampAt(q[0], q[1], "spruce_post", "glow");
      }
      i.fx("ember", -0.05, -0.35, 1, 6, 0xFFA040);
      i.fx("spark", 0.05, -0.08, 2, 4, 0xFFE27A);
   }

   private static void stall(IsleWorld i, double u, double w, String cloth) {
      int x = i.x(u, w), z = i.z(u, w), g = i.ground(x, z);
      if (g == IsleWorld.NONE) {
         return;
      }
      for (int[] d : new int[][]{{0, 0}, {3, 0}, {0, 3}, {3, 3}}) {
         i.set(x + d[0], g + 1, z + d[1], "spruce_post");
         i.set(x + d[0], g + 2, z + d[1], "spruce_post");
      }
      for (int a = 0; a <= 3; a++) {
         for (int b = 0; b <= 3; b++) {
            i.set(x + a, g + 3, z + b, a % 2 == 0 ? cloth : "white_wool");
         }
      }
      i.box(x + 1, g + 1, z + 3, x + 2, g + 1, z + 3, "oak_planks");
   }

   private static void caverns(IsleWorld i) {
      i.sky = 0x8088B0;
      i.land(new double[][]{{0, 0, 0.78}}, (u, w, e) -> 2 + 2 * i.fbm(u * 3, w * 3, 1), s("stone", "andesite", "deepslate"), s("stone"), s("deepslate", "stone", "deepslate", "tuff"), 30, 9);
      // hoher Felskessel, nach vorn offen
      for (int k = 0; k < 24; k++) {
         double a = Math.PI * (0.80 + 1.40 * k / 23.0);
         double d = 0.50 + 0.18 * i.r.nextDouble();
         double back = Math.max(0.25, -Math.sin(a));
         i.rock(Math.cos(a) * d, Math.sin(a) * d, 5 + 2.5 * i.r.nextDouble(), 9 + 24 * back * (0.6 + 0.5 * i.r.nextDouble()), "deepslate", "stone", "deepslate", "stone", "andesite");
      }
      i.rock(0.02, -0.42, 9, 37, "deepslate", "stone", "deepslate", "stone", "andesite");
      // Schichten der Tiefe: Erze in Streifen, von oben nach unten
      String[][] ores = {{"gold_ore", "raw_gold_block"}, {"lapis_ore", "lapis_block"}, {"redstone_ore", "redstone_block"}, {"emerald_ore", "emerald_block"}, {"diamond_ore", "diamond_block"}, {"obsidian", "obsidian"}};
      for (int x = 0; x < i.n; x++) {
         for (int z = 0; z < i.n; z++) {
            for (int y = 0; y >= -28; y--) {
               if (i.get(x, y, z) != 0) {
                  int band = Math.min(5, -y / 5);
                  float f = IsleWorld.noise((x + y) * 0.42, (z - y) * 0.42, 31 + band);
                  if (f > 0.74F) {
                     i.set(x, y, z, ores[band][f > 0.83F ? 1 : 0]);
                  }
               }
            }
         }
      }
      // Lavafälle
      for (double[] q : new double[][]{{-0.18, -0.40, 0.10}, {0.20, -0.44, -0.06}, {-0.38, -0.20, 0.12}}) {
         for (double t = 0; t < 1; t += 0.01) {
            double u = q[0] + q[2] * t, w = q[1] + (0.30 - q[1]) * t;
            int x = i.x(u, w), z = i.z(u, w), g = i.ground(x, z);
            if (g != IsleWorld.NONE) {
               i.box(x, Math.max(-3, g - 3), z, x, g, z, "lava");
            }
         }
      }
      i.pool(0.02, 0.24, 0.24, 0.13, 2, "lava", "magma");
      // Aufzugturm und Brücke
      int ex = i.x(0.10, 0.04), ez = i.z(0.10, 0.04), ey = i.ground(ex, ez);
      i.box(ex - 3, 3, ez - 3, ex + 3, 4, ez + 3, "stone_bricks");
      for (int[] d : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
         i.box(ex + d[0], 5, ez + d[1], ex + d[0], 14, ez + d[1], "polished_andesite");
      }
      i.box(ex - 3, 15, ez - 3, ex + 3, 15, ez + 3, "stone_bricks");
      i.box(ex - 2, 16, ez - 2, ex + 2, 16, ez + 2, "stone_brick_slab");
      i.box(ex, 8, ez, ex, 14, ez, "iron_block");
      i.box(ex - 1, 6, ez - 1, ex + 1, 7, ez + 1, "oak_planks");
      for (double t = 0; t <= 1; t += 0.02) {
         int x = i.x(0.08 - 0.10 * t, 0.10 + 0.52 * t), z = i.z(0.08 - 0.10 * t, 0.10 + 0.52 * t);
         i.box(x - 1, 4, z, x + 1, 4, z + 1, "stone_bricks");
      }
      for (double[] q : new double[][]{{-0.02, 0.44}, {0.10, 0.44}, {-0.40, 0.20}, {0.46, 0.18}}) {
         i.lampAt(q[0], q[1], "spruce_post", "glow");
      }
      crystals(i, 0.42, 0.30, "diamond_block", 5);
      crystals(i, -0.44, 0.34, "emerald_block", 4);
      crystals(i, 0.24, 0.46, "redstone_block", 3);
      crystals(i, -0.24, 0.48, "lapis_block", 3);
      i.fx("ember", 0.02, 0.24, 1, 8, 0xFF9A3A);
      i.fx("smoke", 0.02, -0.42, 1, 2, 0x707080);
   }

   private static void crystals(IsleWorld i, double u, double w, String b, int h) {
      int x = i.x(u, w), z = i.z(u, w), g = i.floor(x, z);
      if (g == IsleWorld.NONE) {
         return;
      }
      i.cone(x, g, z, x, g + h + 2, z, 1.3, b);
      i.cone(x, g, z, x + 3, g + h, z + 1, 0.9, b);
      i.cone(x, g, z, x - 2, g + h - 1, z + 2, 0.9, b);
      i.cone(x, g, z, x + 1, g + h - 1, z - 3, 0.7, b);
   }

   /** Aufgeschnittene Halle: Rückwände links und rechts, vorn offen. */
   private static void hall(IsleWorld i, int half, int h, String[] wall, String pillar, String band) {
      int a = i.c - half;
      for (int k = 0; k <= half * 2; k++) {
         int hh = h + (int)(6 * IsleWorld.noise(k * 0.3, 1, i.seed)) - Math.max(0, k - half) / 2;
         for (int y = 1; y <= hh; y++) {
            for (int d = 0; d < 3; d++) {
               i.set(a + k, y, a + d, i.pick(wall, k, y, d, 3));
               i.set(a + d, y, a + k, i.pick(wall, d, y, k, 3));
            }
         }
         if (pillar != null && k % 8 >= 4 && k % 8 <= 6 && k > 3) {
            for (int y = 1; y <= hh - 2; y++) {
               String b = y < 4 || y > hh - 5 ? "polished_andesite" : y == 5 || y == hh - 6 ? band : pillar;
               i.set(a + k, y, a + 3, b);
               i.set(a + 3, y, a + k, b);
            }
         }
      }
   }

   private static void dwarven(IsleWorld i) {
      i.sky = 0x9298C0;
      i.land(new double[][]{{0, 0, 0.84}, {0.0, -0.3, 0.62}}, (u, w, e) -> 0, s("polished_andesite", "andesite", "coarse_dirt", "stone"), s("stone"), s("stone", "deepslate", "stone", "andesite"), 24, 9);
      // Berg darüber: Felsen mit Schnee hinter der Halle
      for (int k = 0; k < 15; k++) {
         double a = Math.PI * (1.0 + k / 14.0);
         i.rock(Math.cos(a) * 0.68, Math.sin(a) * 0.62 - 0.04, 6, 20 + 13 * -Math.sin(a) + 5 * i.r.nextDouble(), "stone", "stone", "andesite", "stone", "andesite", "snow", "snow");
      }
      hall(i, 18, 21, s("stone_bricks", "polished_andesite", "stone_bricks", "stone"), "terracotta", "polished_granite");
      // Königspalast in der hinteren Ecke
      int px = i.c - 12, pz = i.c - 12;
      i.box(px - 2, 1, pz - 2, px + 7, 3, pz + 7, "polished_andesite");
      i.box(px - 1, 4, pz - 1, px + 5, 15, pz + 5, "stone_bricks");
      i.box(px + 5, 4, pz + 1, px + 6, 9, pz + 3, "black_concrete");
      i.box(px + 1, 4, pz + 5, px + 3, 9, pz + 6, "black_concrete");
      for (int[] d : new int[][]{{-1, 6}, {6, -1}, {6, 6}}) {
         i.box(px + d[0], 4, pz + d[1], px + d[0], 14, pz + d[1], "terracotta");
         i.box(px + d[0], 15, pz + d[1], px + d[0], 17, pz + d[1], "gold_block");
      }
      i.box(px - 1, 16, pz - 1, px + 5, 16, pz + 5, "gold_block");
      i.box(px, 17, pz, px + 4, 18, pz + 4, "polished_andesite");
      i.box(px + 1, 19, pz + 1, px + 3, 20, pz + 3, "gold_block");
      i.set(px + 6, 10, pz + 2, "glow");
      i.set(px + 2, 10, pz + 6, "glow");
      // Schmiede: Lavakanal
      for (int k = -6; k < 20; k++) {
         int x = i.c + k, z = i.c + 6;
         i.box(x, 1, z - 1, x, 1, z - 1, "stone_brick_slab");
         i.box(x, 1, z + 2, x, 1, z + 2, "stone_brick_slab");
         i.set(x, 0, z, "lava");
         i.set(x, 0, z + 1, "lava");
      }
      int fx = i.c - 8, fz = i.c + 6;
      i.box(fx - 3, 1, fz - 3, fx + 2, 7, fz + 4, "deepslate_bricks");
      i.box(fx + 2, 1, fz, fx + 2, 4, fz + 1, "lava");
      i.box(fx - 1, 8, fz - 1, fx, 12, fz, "bricks");
      i.fx.add(new IsleWorld.Fx("smoke", fx, 13, fz, 1, 0x808088));
      i.fx.add(new IsleWorld.Fx("ember", i.c + 6, 1, fz, 8, 0xFFB050));
      // Zwergendorf
      i.house(i.c + 7, 0, i.c - 9, 5, 5, 3, true, "spruce_planks", "dark_oak", "deepslate_tiles", "polished_granite");
      i.house(i.c + 3, 0, i.c - 2, 5, 5, 3, false, "stripped_spruce_log", "dark_oak", "red_terracotta", "polished_granite");
      i.house(i.c + 14, 0, i.c - 4, 5, 5, 3, true, "spruce_planks", "dark_oak", "deepslate_tiles", "polished_granite");
      i.house(i.c - 9, 0, i.c + 13, 5, 6, 3, false, "spruce_planks", "dark_oak", "red_terracotta", "polished_granite");
      // Mithril, Titan, Gletscher
      i.rockAt(i.c + 4, i.c + 17, 4, 7, "cyan_terracotta", "prismarine", "prismarine", "light_blue_wool");
      i.rockAt(i.c + 14, i.c + 13, 3, 5, "prismarine", "dark_prismarine", "polished_diorite");
      crystals(i, 0.02, 0.60, "blue_ice", 5);
      crystals(i, 0.52, 0.28, "ice", 4);
      crystals(i, -0.50, 0.30, "blue_ice", 4);
      for (int[] d : new int[][]{{0, 3}, {10, 3}, {-2, 10}, {8, 10}, {0, 10}}) {
         i.set(i.c + d[0], 1, i.c + d[1], "stone_post");
         i.set(i.c + d[0], 2, i.c + d[1], "stone_post");
         i.set(i.c + d[0], 3, i.c + d[1], "glow");
      }
      i.fx("snow", 0, -0.5, 6, 14, 0xFFFFFF);
   }

   private static void hollows(IsleWorld i) {
      i.sky = 0xA098D8;
      i.land(new double[][]{{0, 0, 0.88}}, (u, w, e) -> 1 + (e < 0.5 ? 2 * i.fbm(u * 5, w * 5, 1) : 0), s("stone"), s("stone"), s("deepslate", "stone", "deepslate", "gem_purple", "stone"), 24, 9);
      // vier Gebiete rund um den Nucleus
      for (int x = 0; x < i.n; x++) {
         for (int z = 0; z < i.n; z++) {
            int g = i.ground(x, z);
            if (g == IsleWorld.NONE) {
               continue;
            }
            boolean a = x < i.c, b = z < i.c;
            String[] p = a && b ? s("prismarine", "stone", "andesite", "cyan_terracotta") : a ? s("lush", "moss_block", "lush", "podzol") : b ? s("orange_terracotta", "coarse_dirt", "brown_terracotta", "red_sand") : s("deepslate_tiles", "deepslate", "polished_deepslate", "tuff");
            i.set(x, g, z, i.pick(p, x, 0, z, 4));
         }
      }
      // Höhlenwand im Rücken
      for (int k = 0; k < 17; k++) {
         double a = Math.PI * (0.98 + 1.04 * k / 16.0);
         i.rock(Math.cos(a) * 0.72, Math.sin(a) * 0.72, 5.5, 14 + 14 * -Math.sin(a) + 6 * i.r.nextDouble(), "deepslate", "stone", "deepslate", "stone", "tuff");
      }
      // Dschungel (links), Koboldlager (rechts hinten), Mithril (hinten), Präkursoren (vorn rechts)
      for (int k = 0; k < 13; k++) {
         double u = -0.72 + i.r.nextDouble() * 0.44, w = -0.10 + i.r.nextDouble() * 0.36;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.edge(x, z) > 0.05 && x < i.c - 5 && z > i.c + 3) {
            i.treeAt(x, z, 5 + i.r.nextInt(5), 2.6, 0.7, "jungle", "~jungle", "~azalea");
         }
      }
      i.weep(0.12, 3, "~jungle", "~azalea");
      for (int[] d : new int[][]{{9, -14}, {17, -9}, {10, -7}}) {
         int x = i.c + d[0], z = i.c + d[1];
         i.cone(x, i.ground(x, z), z, x, i.ground(x, z) + 6, z, 2.8, "brown_wool", "orange_wool", "brown_wool", "spruce_planks");
         i.set(x + 2, i.ground(x, z) - 4, z + 2, "fire");
      }
      i.set(i.c + 14, 3, i.c - 4, "fire");
      i.rockAt(i.c - 14, i.c - 8, 4, 9, "cyan_terracotta", "prismarine", "prismarine", "light_blue_wool");
      i.rockAt(i.c - 7, i.c - 15, 4, 10, "prismarine", "dark_prismarine", "prismarine", "light_blue_wool");
      i.tower(i.c + 13, i.c + 12, 1, 2.4, 9, s("polished_deepslate", "deepslate_tiles"), "copper_block", 0);
      i.set(i.c + 13, 12, i.c + 12, "gem_light_blue");
      i.box(i.c + 6, 2, i.c + 17, i.c + 10, 6, i.c + 20, "deepslate_tiles");
      i.box(i.c + 11, 3, i.c + 18, i.c + 11, 5, i.c + 19, "gem_light_blue");
      i.box(i.c + 7, 7, i.c + 18, i.c + 9, 8, i.c + 19, "copper_block");
      // Nucleus: Podest mit den fünf Kristallen
      i.flat(0, 0, 8.5, 2, "polished_andesite", "stone_bricks", "polished_diorite");
      i.flat(0, 0, 5.5, 3, "polished_diorite", "smooth_stone");
      String[] gem = {"gem_lime", "gem_orange", "gem_light_blue", "gem_yellow", "gem_purple"};
      for (int k = 0; k < 5; k++) {
         double a = k * Math.PI * 2 / 5 + 0.9;
         int x = i.c + (int)Math.round(Math.cos(a) * 7), z = i.c + (int)Math.round(Math.sin(a) * 7);
         i.box(x, 3, z, x, 5, z, "stone_bricks");
         i.cone(x, 6, z, x, 12, z, 1.3, gem[k]);
      }
      i.cone(i.c, 4, i.c, i.c, 21, i.c, 2.6, "gem_magenta", "gem_purple", "gem_purple", "gem_magenta");
      for (int k = 0; k < 12; k++) {
         double a = i.r.nextDouble() * 6.28, d = 0.44 + 0.34 * i.r.nextDouble();
         crystals(i, Math.cos(a) * d, Math.sin(a) * d, gem[i.r.nextInt(5)], 2 + i.r.nextInt(4));
      }
      i.fx("spark", 0, 0, -4, 9, 0xF0A0FF);
      i.fx("spark", 0, 0.2, 2, 14, 0x9FE8FF);
   }

   // ---------------------------------------------------------------- Foraging

   private static void torrhus(IsleWorld i) {
      i.sun = 0xFFE0B4;
      i.sky = 0xA898C0;
      i.land(new double[][]{{-0.34, -0.10, 0.52}, {-0.06, -0.40, 0.44}}, (u, w, e) -> 13 + 2.5 * i.fbm(u * 4, w * 4, 1) + (e > 0.35 ? 2 : 0), s("red_terracotta", "red_concrete_powder", "red_terracotta", "red_sand"),
         s("orange_terracotta", "red_terracotta"), s("terracotta", "brown_terracotta", "terracotta", "stripped_mangrove_log"), 20, 5);
      i.land(new double[][]{{0.48, 0.04, 0.36}, {0.30, -0.24, 0.26}}, (u, w, e) -> 6 + 2 * i.fbm(u * 4, w * 4, 1), s("red_terracotta", "red_sand", "red_concrete_powder"), s("orange_terracotta"),
         s("terracotta", "brown_terracotta", "terracotta"), 16, 5);
      i.land(new double[][]{{0.16, 0.50, 0.34}, {0.42, 0.36, 0.22}}, (u, w, e) -> 1 + 2 * i.fbm(u * 4, w * 4, 1), s("orange_terracotta", "red_sand", "red_terracotta"), s("orange_terracotta"),
         s("terracotta", "brown_terracotta", "terracotta"), 16, 5);
      // Schlucht mit Quelle und Wasserfall
      i.pool(-0.16, -0.24, 0.17, 0.10, 15, "teal", "sandstone");
      i.river(3, 14, "teal", "terracotta", -0.12, -0.16, -0.02, 0.10, 0.04, 0.24);
      for (int k = 0; k < 4; k++) {
         int x = i.x(0.05 + k * 0.02, 0.26 - k * 0.004), z = i.z(0.05 + k * 0.02, 0.26 - k * 0.004);
         i.box(x, 1, z, x, 14, z, "teal");
         i.box(x + 1, 1, z, x + 1, 13, z, "teal");
      }
      i.pool(0.14, 0.38, 0.12, 0.08, 1, "teal", "sand");
      i.fx.add(new IsleWorld.Fx("mist", i.x(0.10, 0.30), 2, i.z(0.10, 0.30), 3, 0xCFFFFF));
      i.path(2, s("mud_bricks", "sandstone", "mud_bricks"), 0.20, 0.60, 0.34, 0.40, 0.46, 0.10, 0.34, -0.20, 0.10, -0.40, -0.20, -0.46, -0.50, -0.10);
      // Helixbäume: helle, gewundene Stämme, rote hängende Kronen
      double[][] t = {{-0.56, -0.02, 13, 7}, {-0.30, 0.10, 11, 6}, {-0.34, -0.36, 13, 7}, {0.06, -0.58, 12, 6}, {0.10, -0.26, 9, 5}, {0.52, -0.06, 10, 6}, {0.64, 0.14, 8, 5}, {0.36, 0.14, 8, 4.5}, {0.06, 0.60, 8, 5}, {0.34, 0.52, 7, 4.5}, {-0.70, -0.20, 9, 5}};
      for (double[] q : t) {
         int x = i.x(q[0], q[1]), z = i.z(q[0], q[1]), g = i.ground(x, z);
         if (g == IsleWorld.NONE) {
            continue;
         }
         for (int y = 1; y <= q[2]; y++) {
            double a = y * 0.75;
            int ax = x + (int)Math.round(Math.cos(a) * 1.3), az = z + (int)Math.round(Math.sin(a) * 1.3);
            i.set(ax, g + y, az, y % 3 == 0 ? "birch_planks" : "stripped_pale_oak_log");
            i.set(x, g + y, z, "stripped_birch_log");
            if (y < 3) {
               i.set(x + 1, g + y, z, "stripped_pale_oak_log");
               i.set(x, g + y, z + 1, "stripped_pale_oak_log");
            }
         }
         i.blob(x, g + q[2] + 1, z, q[3] * 0.8, 3, "~red", "~red2");
         for (int k = 0; k < 5; k++) {
            double a = k * 1.257 + q[2];
            i.blob(x + Math.cos(a) * q[3] * 0.55, g + q[2] + 0.5, z + Math.sin(a) * q[3] * 0.55, q[3] * 0.46, 1.8, "~red", "~red2");
         }
      }
      i.weep(0.20, 5, "~red", "~red2");
      i.scatterRocks(9, 1.2, 2, 2.2, 0.04, 0.2, "brown_terracotta", "terracotta", "orange_terracotta");
      i.flora(0.24, s("red_terracotta", "red_sand", "red_concrete_powder", "orange_terracotta"), "+redgrass", "+redgrass", "+dead_bush");
      // Luftschiff
      int bx = i.x(0.70, -0.52), bz = i.z(0.70, -0.52);
      for (int x = -5; x <= 5; x++) {
         for (int y = -2; y <= 2; y++) {
            for (int z = -2; z <= 2; z++) {
               if (x * x / 26.0 + (y * y + z * z) / 6.0 <= 1) {
                  i.set(bx + x, 24 + y, bz + z, Math.floorMod(x, 4) < 2 ? "white_wool" : "red_wool");
               }
            }
         }
      }
      i.box(bx - 2, 20, bz, bx + 2, 20, bz + 1, "spruce_planks");
      i.box(bx - 2, 21, bz, bx - 2, 21, bz, "spruce_post");
      i.box(bx + 2, 21, bz, bx + 2, 21, bz, "spruce_post");
      i.fx("leaf", -0.40, -0.10, -4, 9, 0xE2391F);
      i.fx("leaf", 0.50, 0.04, -3, 7, 0xD8452C);
   }

   private static void galatea(IsleWorld i) {
      i.land(new double[][]{{-0.36, -0.14, 0.50}, {0.18, -0.36, 0.50}, {0.42, 0.00, 0.44}, {0.02, 0.16, 0.54}, {0.12, 0.42, 0.42}},
         (u, w, e) -> 4 + 3 * i.fbm(u * 4, w * 4, 1) + (w < -0.2 ? 4 : 0) - (w > 0.36 ? 3 : 0), s("lush", "moss_block", "lush", "podzol"), s("dirt", "brown_terracotta"),
         s("brown_terracotta", "terracotta", "brown_terracotta", "dirt"), 24, 4);
      i.river(3, 4, "teal", "moss_block", -0.30, -0.34, -0.10, -0.10, 0.12, 0.06, 0.30, 0.20);
      i.pool(0.34, 0.40, 0.20, 0.13, 1, "teal", "mud");
      i.pool(-0.14, -0.06, 0.09, 0.06, 4, "teal", "moss_block");
      i.path(2, s("sandstone", "birch_planks", "sandstone"), -0.60, -0.10, -0.32, 0.12, -0.12, 0.30, 0.06, 0.10, 0.28, -0.12, 0.44, -0.36);
      i.path(1.8, s("sandstone", "birch_planks"), -0.12, 0.30, -0.08, 0.52);
      // Feigenbäume mit breiten flachen Kronen
      int c = 0;
      for (int k = 0; k < 90 && c < 24; k++) {
         int[] p = i.spot(0.05, 0.8);
         if (p == null || !i.is(p[0], p[1], "lush", "moss_block", "podzol")) {
            continue;
         }
         double u = i.u(p[0], p[1]), w = i.w(p[0], p[1]);
         boolean mang = u > 0.12 && w > 0.18 || Math.hypot(u, w + 0.02) < 0.16;
         boolean house = Math.hypot(u + 0.16, w - 0.20) < 0.20;
         if (!house) {
            i.treeAt(p[0], p[1], mang ? 5 : 7 + i.r.nextInt(3), mang ? 3.2 : 4.2 + i.r.nextDouble() * 1.4, 0.42, mang ? "mangrove" : "stripped_spruce_log", mang ? "~bayou2" : "~fig", mang ? "~bayou" : "~fig2");
            c++;
         }
      }
      i.weep(0.10, 3, "~fig", "~fig2");
      i.weep(0.25, 4, "~bayou", "~bayou2");
      // Moonglade: violette Spitzdächer
      i.houseOn(-0.24, 0.16, 7, 5, 3, true, "birch_planks", "spruce", "purple_terracotta", "crimson_planks");
      i.houseOn(-0.08, 0.24, 5, 5, 3, false, "birch_planks", "spruce", "magenta_terracotta", "purple_terracotta");
      int tx = i.x(-0.16, 0.10), tz = i.z(-0.16, 0.10);
      i.tower(tx, tz, i.ground(tx, tz), 1.7, 8, s("white_terracotta", "birch_planks"), "purple_terracotta", 7);
      tx = i.x(0.14, 0.20);
      tz = i.z(0.14, 0.20);
      i.tower(tx, tz, i.ground(tx, tz), 1.5, 6, s("white_terracotta", "birch_planks"), "purple_terracotta", 6);
      // rotes Haus am Loch
      i.houseOn(0.40, 0.32, 7, 5, 2, true, "mangrove_planks", "mangrove", "red_terracotta", "mangrove_planks");
      // Steinbogen der Ruinen
      int ax = i.x(0.20, -0.44), az = i.z(0.20, -0.44), ay = i.ground(ax, az);
      i.arc(ax - 4, ay, az + 4, ax + 4, ay, az - 4, 14, 1.3, "andesite");
      i.rockAt(ax + 6, az - 1, 2.4, 13, "stone", "andesite", "stone", "mossy_cobblestone");
      i.rockAt(ax - 2, az + 6, 2.2, 9, "stone", "andesite", "mossy_cobblestone");
      i.set(ax, ay + 12, az, "lamp");
      i.flora(0.20, s("lush", "moss_block"), "+fern", "+short_grass", "+blue_orchid", "+pink_tulip");
      for (int k = 0; k < 12; k++) {
         double u = 0.20 + i.r.nextDouble() * 0.3, w = 0.30 + i.r.nextDouble() * 0.18;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.is(x, z, "teal")) {
            i.set(x, i.ground(x, z) + 1, z, k % 4 == 0 ? "lotus" : "pad");
         }
      }
      i.fx("spark", 0.30, 0.38, 2, 8, 0x8CFFE0);
      i.fx("leaf", -0.2, -0.2, 0, 12, 0x93B64A);
   }

   private static void park(IsleWorld i) {
      // fünf Inselchen wie im Spiel, jedes mit eigener Baumart
      i.land(new double[][]{{0.06, -0.66, 0.27}, {-0.16, -0.60, 0.24}, {0.24, -0.58, 0.20}}, (u, w, e) -> 9 + 2 * i.fbm(u * 5, w * 5, 1), s("lush", "moss_block"), s("dirt"), s("brown_terracotta", "dirt", "stone"), 13, 4);
      i.land(new double[][]{{-0.56, -0.10, 0.31}, {-0.36, -0.16, 0.24}}, (u, w, e) -> 6 + 2 * i.fbm(u * 5, w * 5, 1), s("dry", "orange_terracotta", "sand"), s("orange_terracotta"), s("orange_terracotta", "terracotta", "red_terracotta"), 13, 5);
      i.land(new double[][]{{0.46, -0.12, 0.30}, {0.62, -0.06, 0.24}, {0.28, -0.14, 0.18}}, (u, w, e) -> 4 + 2 * i.fbm(u * 5, w * 5, 1), s("podzol", "lush", "podzol"), s("dirt"), GREY, 14, 6);
      i.land(new double[][]{{-0.20, 0.36, 0.28}, {-0.06, 0.18, 0.20}, {-0.34, 0.50, 0.20}}, (u, w, e) -> 2 + 2 * i.fbm(u * 5, w * 5, 1), s("snow"), s("snow", "dirt"), s("diorite", "calcite", "andesite"), 13, 5);
      i.land(new double[][]{{0.46, 0.50, 0.30}, {0.62, 0.36, 0.20}, {0.30, 0.56, 0.20}}, (u, w, e) -> 1 + 2 * i.fbm(u * 5, w * 5, 1), s("gold", "gold", "coarse_dirt"), s("dirt"), s("calcite", "diorite", "andesite", "stone"), 13, 6);
      i.path(1.8, PATH, 0.36, 0.62, 0.50, 0.44, 0.60, 0.36);
      i.path(1.6, s("path"), -0.34, 0.52, -0.18, 0.34, -0.06, 0.18);
      i.path(1.6, s("sand"), -0.70, -0.04, -0.44, -0.14);
      i.pool(-0.10, -0.62, 0.05, 0.04, 9, "water", "lush");
      for (int k = 0; k < 260; k++) {
         int[] p = i.spot(0.06, 1);
         if (p == null) {
            break;
         }
         double u = i.u(p[0], p[1]), w = i.w(p[0], p[1]);
         int x = p[0], z = p[1];
         if (w < -0.36) {
            if (k % 3 == 0 && i.is(x, z, "lush", "moss_block")) {
               i.treeAt(x, z, 6 + i.r.nextInt(4), 3 + i.r.nextDouble(), 0.62, "jungle", "~jungle", "~jungle");
            }
         } else if (u < -0.2 && w < 0.14) {
            if (k % 4 == 0 && i.is(x, z, "dry", "orange_terracotta")) {
               i.treeAt(x, z, 4, 3.0, 0.32, "acacia", "~acacia", "~acacia");
            }
         } else if (u > 0.1 && w < 0.18) {
            if (k % 3 == 0 && i.is(x, z, "podzol", "lush")) {
               i.treeAt(x, z, 5, 3.3, 0.52, "dark_oak", "~dark", "~dark2");
            }
         } else if (u < 0.12) {
            if (i.is(x, z, "snow")) {
               i.spruceAt(x, z, 8 + i.r.nextInt(6), 2.5, "spruce", "~spruce", "snow");
            }
         } else if (k % 2 == 0 && i.is(x, z, "gold", "coarse_dirt")) {
            i.treeAt(x, z, 4 + i.r.nextInt(2), 2.7, 0.75, "birch", "~birch", "~birch2");
         }
      }
      i.weep(0.16, 4, "~jungle");
      i.rock(0.42, 0.34, 2, 7, "calcite", "diorite", "calcite");
      i.houseOn(-0.16, 0.26, 5, 4, 2, true, "spruce_planks", "dark_oak", "dark_oak_planks", "snow");
      i.flora(0.25, s("lush", "moss_block", "podzol"), "+fern", "+short_grass");
      i.flora(0.25, s("gold"), "+gold", "+dandelion");
      i.fx("snow", -0.18, 0.34, 8, 8, 0xFFFFFF);
      i.fx("leaf", 0.48, 0.46, -1, 8, 0xE0B040);
   }

   // ---------------------------------------------------------------- Farming

   private static void farming(IsleWorld i) {
      // links: The Barn mit Aquädukt, rechts: Mushroom Desert
      i.land(new double[][]{{-0.42, -0.02, 0.50}, {-0.30, 0.18, 0.40}}, (u, w, e) -> 2 + 1.5 * i.fbm(u * 4, w * 4, 1) + (e < 0.25 && w < 0 ? 3 : 0), s("grass", "lush"), s("dirt"), s("dirt", "brown_terracotta", "coarse_dirt"), 17, 7);
      i.land(new double[][]{{0.42, -0.22, 0.46}, {0.62, 0.10, 0.34}, {0.30, 0.16, 0.36}, {0.12, -0.44, 0.26}}, (u, w, e) -> 2 + 2 * i.fbm(u * 5, w * 5, 1), s("sand", "sand", "red_sand", "sand"), s("orange_terracotta"),
         s("terracotta", "orange_terracotta", "terracotta", "brown_terracotta"), 18, 6);
      for (double[] q : new double[][]{{-0.70, -0.26, 4, 9}, {-0.56, -0.38, 4, 11}, {-0.40, -0.44, 4, 13}, {-0.22, -0.38, 4, 10}, {-0.82, -0.06, 3, 6}, {-0.48, -0.26, 3, 6}, {-0.12, -0.26, 3, 8}}) {
         i.rock(q[0], q[1], q[2], q[3], "stone", "andesite", "diorite", "calcite", "snow");
      }
      // Terrassenfelder
      for (int x = 0; x < i.n; x++) {
         for (int z = 0; z < i.n; z++) {
            double u = i.u(x, z), w = i.w(x, z);
            double d = Math.hypot((u + 0.44) / 0.27, (w + 0.04) / 0.20);
            if (d < 1 && i.is(x, z, "grass", "lush")) {
               int g = i.ground(x, z);
               int band = (int)Math.floor((w + 1) * 26);
               i.set(x, g, z, band % 3 == 0 ? "coarse_dirt" : "farmland");
               if (band % 3 != 0) {
                  i.set(x, g + 1, z, band % 2 == 0 ? "+wheat_stage7" : "+carrots_stage3");
               }
            }
         }
      }
      // Aquädukt im Bogen
      double lu = 0, lw = 0;
      for (int k = 0; k <= 60; k++) {
         double a = Math.PI * (0.98 - 0.72 * k / 60.0);
         double u = -0.44 + Math.cos(a) * 0.36, w = 0.02 + Math.sin(a) * 0.30;
         int x = i.x(u, w), z = i.z(u, w);
         int g = i.ground(x, z);
         if (g == IsleWorld.NONE) {
            continue;
         }
         for (int[] d : new int[][]{{0, 0}, {1, 0}, {0, 1}, {1, 1}, {-1, 0}, {0, -1}, {2, 1}, {1, 2}}) {
            i.set(x + d[0], 8, z + d[1], "stone_bricks");
            i.add(x + d[0], 9, z + d[1], "stone_brick_slab");
         }
         if (k % 6 == 0) {
            i.box(x, Math.min(g, 7), z, x + 1, 7, z + 1, "stone_bricks");
         }
         lu = u;
         lw = w;
      }
      for (int k = 0; k <= 60; k++) {
         double a = Math.PI * (0.98 - 0.72 * k / 60.0);
         int x = i.x(-0.44 + Math.cos(a) * 0.36, 0.02 + Math.sin(a) * 0.30), z = i.z(-0.44 + Math.cos(a) * 0.36, 0.02 + Math.sin(a) * 0.30);
         i.set(x, 9, z, "water");
         i.set(x + 1, 9, z, "water");
         i.set(x, 9, z + 1, "water");
      }
      int ex = i.x(lu, lw), ez = i.z(lu, lw);
      i.box(ex + 1, 2, ez + 1, ex + 2, 9, ez + 1, "water");
      i.river(2.6, 2, "water", "sand", lu, lw + 0.02, -0.12, 0.36, -0.08, 0.60);
      // Scheune
      i.houseOn(-0.36, 0.08, 9, 7, 4, true, "spruce_planks", "dark_oak", "hay", "dark_oak_planks");
      // Windmühle
      int mx = i.x(-0.78, 0.10), mz = i.z(-0.78, 0.10), my = Math.max(2, i.ground(mx, mz));
      i.tower(mx, mz, my, 2.3, 9, s("bricks", "stripped_mangrove_log", "bricks"), "hay", 5);
      i.rotors.add(new IsleWorld.Rotor(mx, my + 9, mz + 4, 7.5F, true, 4, false, IsleWorld.id("white_wool"), IsleWorld.id("spruce"), 0.9F));
      // Kürbisse, Melonen
      for (int k = 0; k < 30; k++) {
         double u = -0.18 + i.r.nextDouble() * 0.18, w = 0.04 + i.r.nextDouble() * 0.22;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.is(x, z, "grass", "lush")) {
            i.set(x, i.ground(x, z) + 1, z, k % 2 == 0 ? "pumpkin" : "melon");
         }
      }
      // Tafelberge der Wüste
      double[][] mesa = {{0.26, -0.36, 9, 28}, {0.18, -0.26, 6, 18}, {0.38, -0.30, 6, 20}, {0.48, -0.14, 7, 17}, {0.34, -0.12, 5, 12}, {0.58, 0.02, 4, 10}, {0.24, -0.48, 5, 16}, {0.66, -0.20, 3, 8}, {0.52, 0.20, 4, 7}};
      for (double[] q : mesa) {
         i.rock(q[0], q[1], q[2], q[3], "terracotta", "orange_terracotta", "terracotta", "orange_terracotta", "terracotta", "brown_terracotta", "orange_terracotta");
      }
      // Oase
      i.patch(0.24, 0.24, 9, "lush", "grass", "moss_block");
      i.pool(0.26, 0.24, 0.10, 0.07, 1, "water", "grass");
      i.river(2, 1, "water", "grass", 0.26, 0.26, 0.24, 0.48, 0.24, 0.62);
      for (int k = 0; k < 15; k++) {
         double u = 0.10 + i.r.nextDouble() * 0.30, w = 0.12 + i.r.nextDouble() * 0.30;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.edge(x, z) > 0.03 && i.is(x, z, "lush", "grass", "moss_block")) {
            i.palmAt(x, z, 5 + i.r.nextInt(3));
         }
      }
      for (int k = 0; k < 46; k++) {
         double u = 0.36 + i.r.nextDouble() * 0.54, w = -0.40 + i.r.nextDouble() * 0.70;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.edge(x, z) > 0.03 && i.is(x, z, "sand", "red_sand")) {
            int g = i.ground(x, z);
            i.box(x, g + 1, z, x, g + 1 + i.r.nextInt(3), z, "cactus");
         }
      }
      // Riesenpilze
      for (double[] q : new double[][]{{0.74, 0.02, 6}, {0.66, 0.18, 5}, {0.46, 0.04, 5}}) {
         int x = i.x(q[0], q[1]), z = i.z(q[0], q[1]), g = i.ground(x, z);
         if (g != IsleWorld.NONE) {
            i.box(x, g + 1, z, x, g + (int)q[2], z, "mushroom_stem");
            i.blob(x, g + q[2] + 0.4, z, 2.8, 2, "red_mushroom_block");
            i.set(x + 2, g + (int)q[2] + 1, z, "white_wool");
            i.set(x, g + (int)q[2] + 1, z + 2, "white_wool");
         }
      }
      i.houseOn(0.70, 0.12, 4, 4, 2, true, "smooth_sandstone", "acacia", "acacia_planks", "sandstone");
      i.flora(0.20, s("grass", "lush"), "+short_grass", "+sunflower_front", "+dandelion");
      i.flora(0.05, s("sand", "red_sand"), "+dead_bush");
      i.fx("mist", -0.08, 0.60, -8, 2, 0xCFE4FF);
   }

   private static void garden(IsleWorld i) {
      // viereckige Fläche mit Mauer, 3×3 Beete und die große Scheune
      int a = i.c - 19, b = i.c + 19;
      for (int x = a; x <= b; x++) {
         for (int z = a; z <= b; z++) {
            i.edge[z * i.n + x] = Math.min(Math.min(x - a, b - x), Math.min(z - a, b - z)) / 19.0F + 0.02F;
            int deep = 5 + (int)(12 * Math.pow(Math.min(1, i.edge(x, z) * 1.6), 0.7) * (0.5 + IsleWorld.noise(x * 0.25, z * 0.25, 9)));
            for (int y = -deep; y <= 0; y++) {
               i.set(x, y, z, y == 0 ? "grass" : y > -5 ? "dirt" : i.pick(STONE, x, y, z, 4));
            }
            if (x == a || z == a || x == b || z == b) {
               i.set(x, 1, z, (x + z) % 5 == 0 ? "stone_brick_slab" : IsleWorld.hash(x, z, 2) < 0.75F ? "andesite" : "cobblestone_slab");
            }
         }
      }
      String[] crop = {"+wheat_stage7", "+carrots_stage3", "pumpkin", "melon", "+sugar_cane", "+nether_wart_stage2", "+sunflower_front", "+wheat_stage7"};
      int k = 0;
      for (int gz = 0; gz < 3; gz++) {
         for (int gx = 0; gx < 3; gx++) {
            if (gx == 0 && gz == 0) {
               continue;
            }
            int x0 = a + 2 + gx * 12, z0 = a + 2 + gz * 12;
            String c = crop[k++];
            for (int x = x0; x < x0 + 11; x++) {
               for (int z = z0; z < z0 + 11; z++) {
                  boolean rim = x == x0 || z == z0 || x == x0 + 10 || z == z0 + 10;
                  if (rim) {
                     i.set(x, 0, z, "path");
                     continue;
                  }
                  int row = z - z0;
                  i.set(x, 0, z, row == 5 ? "water" : c.contains("wart") ? "soul_sand" : "farmland");
                  if (row != 5) {
                     i.set(x, 1, z, c);
                     if (c.contains("cane")) {
                        i.set(x, 2, z, c);
                        i.set(x, 3, z, c);
                     }
                  }
               }
            }
         }
      }
      i.house(a + 2, 0, a + 4, 9, 7, 5, true, "oak_planks", "spruce", "oak_planks", "spruce_planks");
      i.house(a + 9, 0, a + 1, 7, 9, 6, false, "stripped_oak_log", "spruce", "yellow_terracotta", "orange_terracotta");
      i.box(a + 1, 0, a + 11, a + 13, 0, a + 13, "coarse_dirt");
      i.treeAt(a + 3, a + 14, 4, 2.8, 0.9, "oak", "~oak", "~oak2");
      i.treeAt(b - 2, a + 2, 4, 2.6, 0.9, "oak", "~oak2", "~oak");
      i.treeAt(a + 2, b - 2, 4, 2.6, 0.9, "oak", "~oak", "~oak2");
      i.treeAt(b - 1, b - 13, 3, 2.2, 0.9, "oak", "~oak", "~oak2");
      for (int[] d : new int[][]{{13, 13}, {25, 13}, {13, 25}, {25, 25}}) {
         i.box(a + d[0], 1, a + d[1], a + d[0], 2, a + d[1], "stone_post");
         i.set(a + d[0], 3, a + d[1], "glow");
      }
      i.flora(0.4, s("grass"), "+short_grass", "+poppy", "+dandelion", "+pink_tulip");
      i.fx("spark", 0, 0.1, 3, 14, 0xFFE27A);
   }

   private static void home(IsleWorld i) {
      i.land(new double[][]{{0, 0, 0.88}}, (u, w, e) -> e > 0.2 ? 1 : 0, s("grass"), s("dirt"), s("dirt", "stone", "stone", "andesite"), 15, 8);
      i.scatterRocks(5, 1.6, 2.6, 1.8, 0.02, 0.16, "stone", "andesite", "stone", "andesite");
      i.treeAt(i.x(0.06, -0.34), i.z(0.06, -0.34), 5, 3.8, 0.95, "oak", "~oak", "~oak2");
      // Portal zum Hub
      int x = i.x(-0.44, -0.24), z = i.z(-0.44, -0.24), g = i.ground(x, z);
      i.box(x - 1, g + 1, z - 3, x + 1, g + 1, z + 3, "stone_bricks");
      i.box(x, g + 2, z - 2, x, g + 6, z + 2, "portal");
      i.box(x, g + 2, z - 3, x, g + 7, z - 3, "stone_bricks");
      i.box(x, g + 2, z + 3, x, g + 7, z + 3, "stone_bricks");
      i.box(x - 1, g + 8, z - 4, x + 1, g + 8, z + 4, "stone_bricks");
      i.box(x - 1, g + 9, z - 3, x + 1, g + 9, z + 3, "stone_brick_slab");
      // Starterhaus, Truhe, Minion-Feld
      i.houseOn(0.42, 0.02, 6, 5, 3, true, "oak_planks", "oak", "spruce_planks", "dark_oak_planks");
      int cx = i.x(-0.06, 0.40), cz = i.z(-0.06, 0.40);
      for (int a = -3; a <= 3; a++) {
         for (int b = -3; b <= 3; b++) {
            if (i.edge(cx + a, cz + b) > 0.04) {
               i.set(cx + a, i.ground(cx + a, cz + b), cz + b, a == 0 && b == 0 ? "smooth_stone" : "farmland");
               if (a != 0 || b != 0) {
                  i.set(cx + a, i.ground(cx + a, cz + b) + 1, cz + b, "+wheat_stage7");
               }
            }
         }
      }
      i.set(cx, i.ground(cx, cz) + 1, cz, "gold_block");
      int ox = i.x(0.12, 0.16), oz = i.z(0.12, 0.16), og = i.ground(ox, oz);
      i.set(ox, og + 1, oz, "oak_planks");
      i.set(ox + 1, og + 1, oz, "oak_planks");
      i.set(ox + 3, og + 1, oz, "crafting_table_front");
      i.pool(0.32, 0.46, 0.12, 0.10, 0, "water", "grass");
      i.lampAt(-0.14, 0.02, "oak_post", "glow");
      i.flora(0.30, s("grass"), "+short_grass", "+short_grass", "+poppy", "+dandelion");
      i.fx.add(new IsleWorld.Fx("spark", x, g + 4, z, 3, 0xC070FF));
   }

   // ---------------------------------------------------------------- Angeln

   private static void lotus(IsleWorld i) {
      i.sun = 0xFFEAD2;
      i.sky = 0xA0A8E0;
      // Atoll: Ring aus Land um eine türkise Lagune
      i.land(new double[][]{{0, 0, 0.90}}, (u, w, e) -> e > 0.62 ? 0 : 1 + 2.5 * i.fbm(u * 4, w * 4, 1), s("lush", "moss_block", "lush"), s("mud", "dirt"), s("stone", "prismarine", "stone", "mud"), 19, 6);
      i.pool(0.02, 0.06, 0.50, 0.44, 0, "teal", "sand");
      i.river(4, 0, "teal", "sand", 0.10, 0.40, 0.22, 0.70, 0.28, 0.96);
      i.scatterRocks(12, 1.6, 3, 1.8, 0.03, 0.2, "stone", "andesite", "mossy_cobblestone", "moss_block");
      i.rock(-0.44, -0.50, 5, 13, "stone", "andesite", "mossy_cobblestone", "moss_block");
      i.rock(-0.26, -0.62, 4, 10, "stone", "andesite", "moss_block");
      // Riesenlotus in der Mitte
      int cx = i.x(0.02, -0.02), cz = i.z(0.02, -0.02);
      for (int a = -8; a <= 8; a++) {
         for (int b = -8; b <= 8; b++) {
            if (Math.hypot(a, b) < 8.3 && !(a > 0 && Math.abs(b) < a * 0.3)) {
               i.set(cx + a, 1, cz + b, "pad");
            }
         }
      }
      for (int k = 0; k < 10; k++) {
         double a = k * Math.PI / 5;
         i.cone(cx + Math.cos(a) * 1.5, 2, cz + Math.sin(a) * 1.5, cx + Math.cos(a) * 6.5, 6, cz + Math.sin(a) * 6.5, 1.7, "magenta_wool", "pink_wool", "pink_wool", "white_wool");
      }
      for (int k = 0; k < 7; k++) {
         double a = k * Math.PI * 2 / 7 + 0.3;
         i.cone(cx + Math.cos(a), 3, cz + Math.sin(a), cx + Math.cos(a) * 3.5, 10, cz + Math.sin(a) * 3.5, 1.5, "magenta_wool", "pink_wool", "pink_wool", "white_wool");
      }
      i.box(cx - 1, 3, cz - 1, cx + 1, 6, cz + 1, "gem_yellow");
      // Seerosen und kleine Blüten
      for (int k = 0; k < 46; k++) {
         double a = i.r.nextDouble() * 6.28, d = 0.22 + i.r.nextDouble() * 0.28;
         int x = i.x(Math.cos(a) * d, 0.06 + Math.sin(a) * d), z = i.z(Math.cos(a) * d, 0.06 + Math.sin(a) * d);
         if (i.is(x, z, "teal")) {
            boolean big = k % 3 == 0;
            for (int p = 0; p <= (big ? 1 : 0); p++) {
               for (int q = 0; q <= (big ? 1 : 0); q++) {
                  if (i.is(x + p, z + q, "teal")) {
                     i.set(x + p, 1, z + q, "pad");
                  }
               }
            }
            if (k % 4 == 1) {
               i.set(x, 1, z, "lotus");
            }
         }
      }
      // Frosch auf einem Blatt
      int fx = i.x(-0.24, 0.30), fz = i.z(-0.24, 0.30);
      i.box(fx - 3, 1, fz - 3, fx + 3, 1, fz + 3, "pad");
      i.box(fx - 1, 1, fz - 1, fx + 2, 2, fz + 2, "lime_wool");
      i.box(fx - 1, 3, fz - 1, fx + 1, 3, fz + 1, "lime_wool");
      i.set(fx + 1, 4, fz - 1, "white_wool");
      i.set(fx - 1, 4, fz + 1, "white_wool");
      i.box(fx + 2, 1, fz - 1, fx + 3, 1, fz - 1, "green_wool");
      i.box(fx - 1, 1, fz + 2, fx - 1, 1, fz + 3, "green_wool");
      // Kirschbäume, Palmen, Bambushütten
      for (double[] q : new double[][]{{-0.62, -0.16, 6, 4}, {0.46, -0.50, 7, 4.4}, {0.70, 0.10, 6, 3.6}, {-0.58, 0.40, 5, 3.4}, {0.14, -0.70, 6, 3.6}}) {
         i.tree(q[0], q[1], (int)q[2], q[3], "cherry", "~cherry", "~cherry");
      }
      for (double[] q : new double[][]{{-0.72, 0.14}, {0.62, -0.28}, {0.58, 0.42}, {-0.30, 0.66}, {-0.02, -0.66}}) {
         i.palmAt(i.x(q[0], q[1]), i.z(q[0], q[1]), 6);
      }
      i.houseOn(0.30, -0.56, 6, 5, 3, true, "bamboo_planks", "jungle", "bamboo_mosaic", "jungle_planks");
      i.houseOn(-0.62, 0.02, 5, 5, 3, false, "bamboo_planks", "jungle", "bamboo_mosaic", "jungle_planks");
      for (double t = 0; t < 1; t += 0.02) {
         int x = i.x(0.60 - 0.26 * t, 0.18 - 0.06 * t), z = i.z(0.60 - 0.26 * t, 0.18 - 0.06 * t);
         i.set(x, 1, z, "bamboo_planks");
         i.set(x, 1, z + 1, "bamboo_planks");
      }
      ship(i, 0.44, 0.78, "white_wool");
      i.flora(0.22, s("lush", "moss_block"), "+fern", "+pink_tulip", "+blue_orchid", "+short_grass");
      i.lampAt(0.34, 0.14, "jungle_post", "lamp");
      i.lampAt(-0.46, 0.14, "jungle_post", "glow");
      i.fx("spark", 0.02, -0.02, 2, 8, 0xFFB8E8);
      i.fx("leaf", 0.46, -0.50, -1, 5, 0xFFB7D9);
      i.fx("leaf", -0.62, -0.16, -1, 5, 0xFFB7D9);
   }

   private static void ship(IsleWorld i, double u, double w, String sail) {
      int x = i.x(u, w), z = i.z(u, w);
      for (int k = -5; k <= 5; k++) {
         int half = k > 3 ? 0 : k < -4 ? 1 : 2;
         i.box(x + k, 0, z - half, x + k, 1, z + half, "spruce_planks");
         i.box(x + k, 2, z - half, x + k, 2, z - half, "dark_oak_slab");
         i.box(x + k, 2, z + half, x + k, 2, z + half, "dark_oak_slab");
         if (half > 0) {
            i.box(x + k, -1, z - half + 1, x + k, -1, z + half - 1, "dark_oak_planks");
         }
      }
      i.box(x - 5, 2, z - 1, x - 4, 3, z + 1, "spruce_planks");
      i.box(x, 2, z, x, 11, z, "spruce_post");
      i.box(x, 5, z - 3, x, 9, z + 3, sail);
      i.set(x - 5, 4, z, "glow");
   }

   private static void bayou(IsleWorld i) {
      i.sky = 0x98A890;
      i.sun = 0xFFE6BC;
      i.land(new double[][]{{-0.30, 0.00, 0.50}, {0.24, -0.16, 0.52}, {0.10, 0.22, 0.46}, {-0.10, -0.36, 0.42}}, (u, w, e) -> 2 + 2.5 * i.fbm(u * 4, w * 4, 1), s("swamp", "mud", "coarse_dirt", "swamp"), s("mud"),
         s("terracotta", "brown_terracotta", "mud", "terracotta"), 20, 9);
      i.pool(-0.06, 0.06, 0.26, 0.16, 1, "murk", "mud");
      i.river(4, 1, "murk", "mud", 0.02, 0.12, 0.16, 0.36, 0.28, 0.66);
      i.river(3, 1, "murk", "mud", 0.10, 0.00, 0.40, -0.02, 0.56, 0.20, 0.72, 0.30);
      i.scatterRocks(14, 1.6, 3, 2, 0.03, 0.2, "terracotta", "orange_terracotta", "brown_terracotta");
      // Schornsteine der alten Fabrik
      for (double[] q : new double[][]{{0.16, -0.40, 3.0, 25}, {0.36, -0.52, 2.2, 31}}) {
         int x = i.x(q[0], q[1]), z = i.z(q[0], q[1]), g = Math.max(2, i.ground(x, z));
         i.tower(x, z, g, q[2], (int)q[3], s("bricks", "orange_terracotta", "bricks", "terracotta"), "stone", 0);
         int top = g + (int)q[3];
         int m = (int)q[2] + 1;
         for (int a = -m; a <= m; a++) {
            for (int b = -m; b <= m; b++) {
               double d = Math.hypot(a, b);
               if (d <= m + 0.2) {
                  i.set(x + a, top, z + b, d > m - 1.4 ? "polished_andesite" : "black_concrete");
                  i.set(x + a, top + 1, z + b, d > m - 1.4 ? "stone_bricks" : "air");
                  if (d > m - 1.0) {
                     i.set(x + a, g + (int)q[3] / 2, z + b, "polished_andesite");
                  }
               }
            }
         }
         i.fx.add(new IsleWorld.Fx("smoke", x, top + 2, z, 1.6F, 0x8A8478));
      }
      // Fabrikhalle und Rohre aus Kupfer
      i.houseOn(0.30, -0.28, 8, 6, 5, true, "bricks", "polished_andesite", "oxidized_copper", "polished_andesite");
      i.arc(i.x(0.20, -0.20), 7, i.z(0.20, -0.20), i.x(0.14, 0.02), 2, i.z(0.14, 0.02), 3, 1.0, "oxidized_copper");
      // Wasserräder
      short st = IsleWorld.id("polished_andesite"), ax = IsleWorld.id("spruce");
      i.rotors.add(new IsleWorld.Rotor(i.x(0.62, -0.24), 11, i.z(0.62, -0.24), 10, false, 10, true, st, ax, 0.35F));
      i.rotors.add(new IsleWorld.Rotor(i.x(0.62, 0.34), 0, i.z(0.62, 0.34), 6.5F, false, 8, true, st, ax, -0.55F));
      // Zypressen mit hängendem Laub
      int c = 0;
      for (int k = 0; k < 150 && c < 24; k++) {
         int[] p = i.spot(0.05, 0.9);
         if (p != null && i.is(p[0], p[1], "swamp", "mud", "coarse_dirt")) {
            double u = i.u(p[0], p[1]), w = i.w(p[0], p[1]);
            if (Math.hypot(u - 0.28, w + 0.30) < 0.20 || Math.hypot(u + 0.40, w - 0.24) < 0.12) {
               continue;
            }
            i.treeAt(p[0], p[1], 5 + i.r.nextInt(4), 2.8 + i.r.nextDouble() * 1.2, 0.5, "mangrove", "~bayou", "~bayou2");
            c++;
         }
      }
      i.weep(0.32, 5, "~bayou", "~bayou2");
      // Stelzenhütte, Steg, Hausboot
      i.houseOn(-0.40, 0.24, 6, 5, 3, true, "spruce_planks", "dark_oak", "mangrove_planks", "spruce_planks");
      for (double t = 0; t < 1; t += 0.03) {
         int x = i.x(-0.30 + 0.24 * t, 0.20 - 0.10 * t), z = i.z(-0.30 + 0.24 * t, 0.20 - 0.10 * t);
         i.set(x, 2, z, "spruce_slab");
         i.set(x + 1, 2, z, "spruce_slab");
      }
      ship(i, -0.80, 0.42, "orange_wool");
      for (int k = 0; k < 16; k++) {
         double u = -0.24 + i.r.nextDouble() * 0.36, w = -0.02 + i.r.nextDouble() * 0.18;
         if (i.is(i.x(u, w), i.z(u, w), "murk")) {
            i.set(i.x(u, w), 2, i.z(u, w), "pad");
         }
      }
      i.lampAt(-0.28, 0.32, "spruce_post", "glow");
      i.lampAt(0.12, -0.14, "spruce_post", "glow");
      i.flora(0.20, s("swamp", "mud"), "+short_grass", "+brown_mushroom", "+fern");
      i.fx("spark", -0.06, 0.06, 3, 10, 0xD8FF7A);
   }

   // ---------------------------------------------------------------- Rest

   private static void dungeon(IsleWorld i) {
      i.sky = 0x9088B8;
      i.land(new double[][]{{0, 0, 0.86}, {0, -0.26, 0.62}}, (u, w, e) -> 0, s("polished_granite", "granite", "mud_bricks", "polished_granite"), s("stone_bricks"), s("deepslate", "stone", "deepslate_bricks", "deepslate"), 24, 9);
      for (int k = 0; k < 13; k++) {
         double a = Math.PI * (1.0 + k / 12.0);
         i.rock(Math.cos(a) * 0.70, Math.sin(a) * 0.64 - 0.04, 5.5, 14 + 12 * -Math.sin(a) + 5 * i.r.nextDouble(), "deepslate", "tuff", "stone", "deepslate", "tuff");
      }
      hall(i, 18, 23, s("deepslate_bricks", "tuff_bricks", "deepslate_tiles", "polished_deepslate"), "stripped_oak_log", "sandstone");
      // Kathedrale: Portal zu den Katakomben mit Rosettenfenster
      int p = i.c - 14;
      i.box(p, 1, p, p + 8, 20, p + 8, "tuff_bricks");
      i.box(p + 1, 21, p + 1, p + 7, 22, p + 7, "deepslate_tiles");
      i.box(p + 2, 23, p + 2, p + 6, 25, p + 6, "deepslate_tiles");
      i.cone(p + 4, 26, p + 4, p + 4, 34, p + 4, 1.8, "deepslate_tiles", "polished_deepslate");
      for (int q : new int[]{0, 1}) {
         for (int k = 0; k <= 8; k++) {
            for (int y = 1; y <= 19; y++) {
               int x = q == 0 ? p + 9 : p + k, z = q == 0 ? p + k : p + 9;
               double d = Math.hypot(k - 4, y - 13);
               if (Math.abs(k - 4) <= 2 - (y > 6 ? 1 : 0) && y <= 7) {
                  i.set(x, y, z, "black_concrete");
                  if (y < 4 && k == 4) {
                     i.set(x, y, z, "gem_red");
                  }
               } else if (d < 3.3) {
                  i.set(x, y, z, d < 1 ? "gem_yellow" : d > 2.4 ? "sandstone" : (k + y) % 2 == 0 ? "gem_red" : "gem_purple");
               } else if (k == 0 || k == 8 || y == 9 || y == 19) {
                  i.set(x, y, z, "sandstone");
               }
            }
         }
      }
      // großer Weg nach vorn, Stufen, Wasserbecken, Feuerschalen
      for (int k = p + 10; k < i.n - 6; k++) {
         for (int d = -3; d <= 3; d++) {
            int x = k + (d + 3) / 2, z = k - d / 2;
            if (i.edge(x, z) > 0) {
               i.set(x, 0, z, Math.abs(d) == 3 ? "sandstone" : "polished_granite");
            }
         }
      }
      for (int[] d : new int[][]{{8, -4}, {-4, 8}, {15, 1}, {1, 15}}) {
         int x = i.c + d[0], z = i.c + d[1];
         i.box(x - 3, 1, z - 3, x + 3, 1, z + 3, "stone_brick_slab");
         i.box(x - 2, 1, z - 2, x + 2, 1, z + 2, "water");
      }
      for (int[] d : new int[][]{{4, -3}, {-3, 4}, {12, 5}, {5, 12}, {-2, -9}, {-9, -2}}) {
         int x = i.c + d[0], z = i.c + d[1];
         i.box(x - 1, 1, z - 1, x + 1, 2, z + 1, "stone_bricks");
         i.box(x - 1, 3, z - 1, x + 1, 3, z + 1, "gold_block");
         i.box(x, 4, z, x, 5, z, "fire");
         i.fx.add(new IsleWorld.Fx("ember", x, 5, z, 1, 0xFFB050));
      }
      // Baum, Händlerzelte
      i.treeAt(i.c - 12, i.c + 8, 6, 3.6, 0.8, "dark_oak", "~dark", "~oak");
      i.house(i.c + 10, 0, i.c - 12, 5, 5, 3, false, "red_terracotta", "sandstone", "orange_terracotta", "sandstone");
      stall(i, 0.36, 0.24, "purple_wool");
      stall(i, -0.42, 0.26, "red_wool");
      for (int[] d : new int[][]{{16, -14}, {-14, 16}}) {
         i.box(i.c + d[0], 1, i.c + d[1], i.c + d[0] + 1, 9, i.c + d[1] + 1, "polished_deepslate");
         i.blob(i.c + d[0], 11, i.c + d[1], 1.8, 1.8, "bone");
      }
      i.fx.add(new IsleWorld.Fx("spark", p + 10, 4, p + 10, 3, 0xFF5050));
   }

   private static void rift(IsleWorld i) {
      i.sun = 0xF2DCFF;
      i.sky = 0x9A86D8;
      // großer See, darin die Landzunge; schwebende Kolosseum-Insel links oben
      i.land(new double[][]{{0.20, 0.14, 0.76}}, (u, w, e) -> 0, s("deep"), s("deep"), s("blue_terracotta", "obsidian"), 3, 7);
      i.land(new double[][]{{-0.36, 0.10, 0.40}, {-0.06, 0.10, 0.38}, {0.08, -0.22, 0.36}, {0.38, -0.30, 0.34}, {-0.54, 0.24, 0.22}},
         (u, w, e) -> 2 + 2 * i.fbm(u * 5, w * 5, 1), s("mycelium", "purple_terracotta", "mycelium", "coarse_dirt"), s("purple_terracotta", "dirt"), s("deepslate", "tuff", "purple_terracotta", "stone"), 13, 6);
      i.path(2, s("path", "coarse_dirt"), -0.56, 0.22, -0.26, 0.12, 0.02, 0.10, 0.10, -0.14, 0.36, -0.26);
      double[][] m = {{0.02, -0.28, 9, 27}, {-0.09, -0.20, 6, 17}, {0.12, -0.18, 6, 18}, {0.02, -0.14, 5, 12}, {0.12, -0.34, 6, 19}};
      for (double[] q : m) {
         i.rock(q[0], q[1], q[2], q[3], "stone", "stone", "andesite", "light_blue_terracotta", "diorite", "snow");
      }
      int wx = i.x(0.26, -0.22), wz = i.z(0.26, -0.22);
      i.tower(wx, wz, 3, 2, 17, s("calcite", "white_concrete", "calcite"), "blue_concrete", 10);
      i.tower(wx + 3, wz - 2, 10, 1.2, 9, s("white_concrete"), "cyan_concrete", 7);
      i.fx.add(new IsleWorld.Fx("spark", wx, 26, wz, 4, 0x70E0FF));
      // krumme Wälder
      for (int k = 0; k < 34; k++) {
         double u = k < 20 ? 0.24 + i.r.nextDouble() * 0.40 : -0.66 + i.r.nextDouble() * 0.70, w = k < 20 ? -0.52 + i.r.nextDouble() * 0.36 : 0.02 + i.r.nextDouble() * 0.36;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.is(x, z, "mycelium", "purple_terracotta", "coarse_dirt")) {
            if (k < 20) {
               i.treeAt(x, z, 4, 2.4, 0.5, "dark_oak", "~rift", "~rift");
            } else {
               i.deadTreeAt(x, z, 5, "dark_oak");
            }
         }
      }
      // Dorf, Barn und Colosseum
      i.houseOn(-0.30, 0.08, 6, 5, 3, true, "deepslate_bricks", "blackstone", "blackstone", "purple_terracotta");
      i.houseOn(-0.16, 0.16, 5, 5, 3, false, "purple_terracotta", "blackstone", "gray_wool", "blackstone");
      i.houseOn(-0.46, 0.14, 7, 5, 2, true, "white_terracotta", "dark_oak", "brown_terracotta", "dark_oak_planks");
      i.houseOn(-0.10, 0.02, 4, 4, 4, true, "red_nether_bricks", "blackstone", "blackstone", "red_nether_bricks");
      i.houseOn(0.02, 0.22, 5, 4, 2, true, "warped_planks", "dark_oak", "cyan_terracotta", "warped_planks");
      ring(i, 0.12, 0.10, 5, 3, "smooth_sandstone", "purpur_block");
      i.land(new double[][]{{-0.62, -0.50, 0.26}}, (u, w, e) -> 17 + 2 * i.fbm(u * 5, w * 5, 1), s("mycelium", "gravel"), s("purple_terracotta"), s("purple_terracotta", "stone", "deepslate"), 3, 5);
      int bx = i.x(-0.62, -0.50), bz = i.z(-0.62, -0.50);
      for (int x = 0; x < i.n; x++) {
         for (int z = 0; z < i.n; z++) {
            if (Math.hypot(i.u(x, z) + 0.62, i.w(x, z) + 0.50) < 0.30) {
               double d = Math.hypot(x - bx, z - bz) / (0.27 * i.R);
               for (int y = -29; y < 17 - (int)(13 * Math.max(0, 1 - d * d) * (0.6 + 0.6 * IsleWorld.noise(x * 0.5, z * 0.5, 3))); y++) {
                  i.set(x, y, z, (short)0);
               }
            }
         }
      }
      for (int[] d : new int[][]{{-4, -3}, {4, -3}, {0, -5}, {-4, 3}}) {
         i.tower(bx + d[0], bz + d[1], 18, 1.6, 7 + d[0] % 3, s("diorite", "andesite", "calcite"), "stone", 0);
      }
      i.blob(bx + 1, 21, bz + 1, 2.2, 2, "black_concrete", "purple_concrete");
      i.scatterRocks(5, 1.4, 2.2, 1.6, 0.05, 0.12, "stone", "andesite", "diorite");
      i.flora(0.14, s("mycelium"), "+warped_roots", "+red_mushroom", "+brown_mushroom");
      for (double[] q : new double[][]{{-0.36, 0.20}, {-0.04, 0.14}, {0.30, -0.12}}) {
         i.lampAt(q[0], q[1], "dark_oak_post", "gem_purple");
      }
      i.fx("spark", -0.2, 0.1, 5, 14, 0xC070FF);
      i.fx("spark", 0.4, 0.3, 2, 14, 0x70A0FF);
   }

   private static void jerry(IsleWorld i) {
      i.sky = 0xA4B4E8;
      i.land(new double[][]{{-0.40, -0.10, 0.50}, {0.10, -0.12, 0.56}, {0.46, 0.04, 0.42}, {-0.12, 0.28, 0.44}}, (u, w, e) -> 2 + 2 * i.fbm(u * 4, w * 4, 1) + (e > 0 && u < -0.3 && w < 0 ? 2 : 0), s("snow"), s("snow"),
         s("andesite", "stone", "diorite", "stone"), 18, 8);
      i.pool(-0.06, 0.26, 0.22, 0.09, 1, "ice", "snow");
      i.pool(-0.04, 0.26, 0.15, 0.05, 1, "water", "ice");
      i.pool(0.04, 0.50, 0.22, 0.07, 0, "water", "ice");
      i.path(2, s("path", "coarse_dirt"), -0.40, 0.30, -0.24, 0.10, 0.02, 0.08, 0.26, 0.12, 0.44, 0.00, 0.56, -0.20);
      // Gletscherberg links
      i.rock(-0.60, -0.26, 9, 27, "stone", "andesite", "stone", "andesite", "ice", "snow");
      i.rock(-0.44, -0.30, 6, 16, "stone", "andesite", "stone", "snow");
      i.rock(-0.70, -0.08, 5, 13, "stone", "andesite", "stone", "snow");
      for (int k = 0; k < 13; k++) {
         i.rock(-0.44 + 1.1 * i.r.nextDouble(), -0.60 + 0.34 * i.r.nextDouble(), 2.5 + 2 * i.r.nextDouble(), 6 + 5 * i.r.nextDouble(), "stone", "andesite", "stone", "snow");
      }
      // Werkstatt-Dorf
      String[] wall = {"spruce_planks", "stripped_spruce_log", "bricks", "oak_planks"};
      double[][] h = {{0.10, -0.02, 6, 5}, {0.24, 0.02, 5, 5}, {0.12, 0.16, 5, 4}, {-0.04, 0.04, 5, 5}, {0.34, -0.10, 5, 5}, {0.18, -0.16, 6, 5}, {-0.14, -0.04, 4, 4}};
      for (int k = 0; k < h.length; k++) {
         i.houseOn(h[k][0], h[k][1], (int)h[k][2], (int)h[k][3], 3, k % 2 == 0, wall[k % 4], "dark_oak", "snow", "spruce_planks");
         i.fx("smoke", h[k][0], h[k][1], 1, 0.6, 0xDDE4F0);
      }
      // großer Weihnachtsbaum mit Lichtern
      int tx = i.x(0.56, 0.12), tz = i.z(0.56, 0.12), g = i.ground(tx, tz);
      i.spruceAt(tx, tz, 26, 7, "spruce", "~spruce", "snow");
      String[] bulb = {"gem_red", "gem_yellow", "gem_light_blue", "gem_lime", "gem_magenta"};
      for (int k = 0; k < 60; k++) {
         double t = k / 60.0, a = k * 0.72, rr = 7 * (1 - t) + 0.4;
         int x = tx + (int)Math.round(Math.cos(a) * rr), z = tz + (int)Math.round(Math.sin(a) * rr), y = g + 2 + (int)(t * 23);
         i.set(x, y, z, bulb[k % 5]);
      }
      i.box(tx, g + 26, tz, tx, g + 28, tz, "gem_yellow");
      i.set(tx + 1, g + 27, tz, "gem_yellow");
      i.set(tx, g + 27, tz + 1, "gem_yellow");
      i.set(tx - 1, g + 27, tz, "gem_yellow");
      i.set(tx, g + 27, tz - 1, "gem_yellow");
      String[][] gift = {{"red_wool", "yellow_wool"}, {"lime_wool", "red_wool"}, {"light_blue_wool", "white_wool"}, {"magenta_wool", "yellow_wool"}, {"blue_wool", "yellow_wool"}};
      for (int k = 0; k < 9; k++) {
         double a = 0.2 + k * 0.42;
         int x = tx + (int)Math.round(Math.cos(a) * 8), z = tz + (int)Math.round(Math.sin(a) * 8), y = i.ground(x, z);
         if (y != IsleWorld.NONE && y < 8) {
            i.box(x, y + 1, z, x + 1, y + 2, z + 1, gift[k % 5][0]);
            i.set(x, y + 3, z, gift[k % 5][1]);
         }
      }
      // Schneemann mit Zylinder
      int sx = i.x(-0.56, 0.22), sz = i.z(-0.56, 0.22), sy = i.ground(sx, sz);
      i.blob(sx, sy + 2, sz, 2.4, 2.4, "white_wool");
      i.blob(sx, sy + 5, sz, 1.7, 1.8, "white_wool");
      i.box(sx - 1, sy + 4, sz + 2, sx + 1, sy + 4, sz + 2, "red_wool");
      i.box(sx + 2, sy + 4, sz - 1, sx + 2, sy + 4, sz + 2, "red_wool");
      i.set(sx + 2, sy + 6, sz, "black_concrete");
      i.set(sx, sy + 6, sz + 2, "black_concrete");
      i.box(sx - 2, sy + 7, sz - 2, sx + 2, sy + 7, sz + 2, "black_wool");
      i.box(sx - 1, sy + 8, sz - 1, sx + 1, sy + 10, sz + 1, "black_wool");
      i.set(sx + 2, sy + 5, sz + 2, "orange_wool");
      for (int k = 0; k < 19; k++) {
         double u = -0.72 + i.r.nextDouble() * 1.44, w = -0.44 + i.r.nextDouble() * 0.90;
         int x = i.x(u, w), z = i.z(u, w);
         if (i.is(x, z, "snow") && i.edge(x, z) > 0.03 && i.ground(x, z) < 7 && Math.hypot(u - 0.56, w - 0.12) > 0.24) {
            i.spruceAt(x, z, 8 + i.r.nextInt(4), 2.3, "spruce", "~spruce", "snow");
         }
      }
      // Eiszapfen am Rand
      for (int x = 0; x < i.n; x++) {
         for (int z = 0; z < i.n; z++) {
            float e = i.edge(x, z);
            if (e > 0 && e < 0.05 && i.w(x, z) > 0 && IsleWorld.hash(x / 2, z / 2, 8) < 0.22F) {
               for (int y = -1; y > -6 - 8 * IsleWorld.hash(x, z, 9); y--) {
                  i.set(x, y, z, "blue_ice");
               }
            }
         }
      }
      i.lampAt(0.02, 0.12, "spruce_post", "glow");
      i.lampAt(0.32, 0.14, "spruce_post", "glow");
      i.lampAt(-0.28, 0.16, "spruce_post", "glow");
      i.fx("snow", 0, 0, 18, 26, 0xFFFFFF);
      i.fx("snow", 0.1, 0.1, 10, 26, 0xFFFFFF);
   }
}
