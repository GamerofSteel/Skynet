package net.skynet.qol;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Voxelwelt einer Warp-Insel mit Bauwerkzeugen (Gelände, Felsen, Bäume, Häuser). Reines Java ohne Minecraft-Klassen.
 * Gebaut wird in Bildschirmrichtung der Grundansicht: u = rechts, v = zum Betrachter, beide -1..1 (1 = halbe Inselbreite).
 */
final class IsleWorld {
   static final int DOWN = 30;
   static final int H = 84;
   static final int NONE = -99;
   /** Formen */
   static final int FULL = 0, SLAB = 1, POST = 2, CROSS = 3, FLAT = 4;
   /** Arten */
   static final int SOLID = 0, WATER = 1, LAVA = 2, LEAF = 3;

   record Def(String name, String top, String side, int tintTop, int tintSide, int glow, int shape, int kind) {
   }

   /** Teilchenquelle: t = Art (smoke, ember, snow, leaf, spark, mist), Ort in Blöcken. */
   record Fx(String t, float x, float y, float z, float r, int rgb) {
   }

   /** Drehendes Rad: Achse waagerecht (alongX = Radebene enthält x), Flügel oder Schaufeln. */
   record Rotor(float x, float y, float z, float r, boolean alongX, int blades, boolean rim, short a, short b, float speed) {
   }

   private static final List<Def> DEFS = new ArrayList<>();
   private static final Map<String, Short> IDS = new HashMap<>();

   private static void def(String n, String top, String side, int tt, int ts, int glow, int shape, int kind) {
      IDS.put(n, (short)DEFS.size());
      DEFS.add(new Def(n, top, side, tt, ts, glow, shape, kind));
   }

   private static void grass(String n, int tint) {
      def(n, "grass_block_top", "grass_block_side", tint, -1, 0, FULL, SOLID);
   }

   private static void plant(String n, int tint) {
      def("+" + n, n, n, tint, tint, 0, CROSS, SOLID);
   }

   static {
      def("air", "stone", "stone", -1, -1, 0, FULL, SOLID);
      grass("grass", 0x7FBF55);
      grass("lush", 0x5FB03A);
      grass("dry", 0xA9B04E);
      grass("swamp", 0x7A8A45);
      grass("gold", 0xC9A63A);
      def("snow", "snow", "snow", 0xC6D2EA, 0xC6D2EA, 0, FULL, SOLID);
      def("nylium", "crimson_nylium", "crimson_nylium_side", -1, -1, 0, FULL, SOLID);
      def("mycelium", "mycelium_top", "mycelium_side", -1, -1, 0, FULL, SOLID);
      def("podzol", "podzol_top", "podzol_side", -1, -1, 0, FULL, SOLID);
      def("path", "dirt_path_top", "dirt_path_side", -1, -1, 0, FULL, SOLID);
      def("farmland", "farmland_moist", "dirt", -1, -1, 0, FULL, SOLID);
      def("hay", "hay_block_top", "hay_block_side", -1, -1, 0, FULL, SOLID);
      def("pumpkin", "pumpkin_top", "pumpkin_side", -1, -1, 0, FULL, SOLID);
      def("melon", "melon_top", "melon_side", -1, -1, 0, FULL, SOLID);
      def("cactus", "cactus_top", "cactus_side", -1, -1, 0, POST, SOLID);
      def("quartz", "quartz_block_top", "quartz_block_side", -1, -1, 0, FULL, SOLID);
      def("bone", "bone_block_side", "bone_block_side", -1, -1, 0, FULL, SOLID);
      def("basalt", "basalt_top", "basalt_side", -1, -1, 0, FULL, SOLID);
      def("smooth_sandstone", "sandstone_top", "sandstone_top", -1, -1, 0, FULL, SOLID);
      def("sandstone", "sandstone_top", "sandstone", -1, -1, 0, FULL, SOLID);
      def("water", "water_still", "water_still", 0x4F8DF0, 0x5C9BF5, 0, FULL, WATER);
      def("teal", "water_still", "water_still", 0x46D8D6, 0x5CE6E0, 0, FULL, WATER);
      def("murk", "water_still", "water_still", 0x6E9C78, 0x7FAE88, 0, FULL, WATER);
      def("deep", "water_still", "water_still", 0x3560C8, 0x3A68D4, 0, FULL, WATER);
      def("ice", "packed_ice", "packed_ice", -1, -1, 0, FULL, SOLID);
      def("lava", "lava_still", "lava_still", -1, -1, 0xFF7A22, FULL, LAVA);
      def("magma", "magma", "magma", -1, -1, 0x7A2A08, FULL, SOLID);
      def("glow", "glowstone", "glowstone", -1, -1, 0xFFC46A, FULL, SOLID);
      def("lamp", "sea_lantern", "sea_lantern", -1, -1, 0x9FE8FF, FULL, SOLID);
      def("shroom", "shroomlight", "shroomlight", -1, -1, 0xFFA040, FULL, SOLID);
      def("fire", "magma", "magma", 0xFFC060, 0xFFC060, 0xFF8A30, POST, LAVA);
      def("portal", "purple_concrete", "purple_concrete", 0xE0A0FF, 0xE0A0FF, 0xA040FF, FULL, SOLID);
      def("violet", "purple_concrete", "purple_concrete", 0xD8B0FF, 0xD8B0FF, 0x5A20B0, FULL, SOLID);
      def("crack", "magenta_concrete", "magenta_concrete", 0xF0C0FF, 0xF0C0FF, 0xB050FF, FULL, SOLID);
      String[] gem = {"purple", "lime", "light_blue", "orange", "yellow", "red", "magenta"};
      int[] gemGlow = {0x9A3CFF, 0x5CFF4A, 0x4AC8FF, 0xFF9A2A, 0xFFE23A, 0xFF3A3A, 0xFF4AE0};
      for (int i = 0; i < gem.length; i++) {
         def("gem_" + gem[i], gem[i] + "_concrete", gem[i] + "_concrete", -1, -1, gemGlow[i], FULL, SOLID);
      }
      for (String w : new String[]{"oak", "spruce", "jungle", "birch", "cherry", "mangrove", "dark_oak", "pale_oak", "acacia"}) {
         def(w, w + "_log_top", w + "_log", -1, -1, 0, FULL, SOLID);
         def(w + "_post", w + "_log_top", w + "_log", -1, -1, 0, POST, SOLID);
         def(w + "_slab", w + "_planks", w + "_planks", -1, -1, 0, SLAB, SOLID);
      }
      def("crimson", "crimson_stem_top", "crimson_stem", -1, -1, 0, FULL, SOLID);
      leaf("oak", "oak_leaves", 0x6DB53E);
      leaf("oak2", "oak_leaves", 0x86C04A);
      leaf("dark", "dark_oak_leaves", 0x3E8A34);
      leaf("dark2", "dark_oak_leaves", 0x2F7030);
      leaf("spruce", "spruce_leaves", 0x5F9A66);
      leaf("jungle", "jungle_leaves", 0x46B32A);
      leaf("birch", "birch_leaves", 0xFFCB38);
      leaf("birch2", "birch_leaves", 0xE8A52A);
      leaf("acacia", "acacia_leaves", 0xA59A3C);
      leaf("fig", "oak_leaves", 0xA6D04E);
      leaf("fig2", "oak_leaves", 0x86B842);
      leaf("bayou", "mangrove_leaves", 0x93A048);
      leaf("bayou2", "mangrove_leaves", 0x5D6E34);
      leaf("red", "oak_leaves", 0xFF4526);
      leaf("red2", "oak_leaves", 0xD42C20);
      leaf("rift", "dark_oak_leaves", 0x7A5138);
      leaf("palm", "jungle_leaves", 0x63A83A);
      leaf("white", "snow", 0xC6D2EA);
      leaf("cherry", "cherry_leaves", -1);
      leaf("azalea", "azalea_leaves", -1);
      for (String s : new String[]{"stone_brick", "cobblestone", "brick", "nether_brick", "red_nether_brick", "blackstone", "deepslate_brick", "purpur", "quartz", "prismarine"}) {
         String t = switch (s) {
            case "stone_brick" -> "stone_bricks";
            case "brick" -> "bricks";
            case "nether_brick" -> "nether_bricks";
            case "red_nether_brick" -> "red_nether_bricks";
            case "deepslate_brick" -> "deepslate_bricks";
            case "purpur" -> "purpur_block";
            case "quartz" -> "quartz_block_top";
            default -> s;
         };
         def(s + "_slab", t, t, -1, -1, 0, SLAB, SOLID);
      }
      def("stone_post", "stone_bricks", "stone_bricks", -1, -1, 0, POST, SOLID);
      def("bone_post", "bone_block_side", "bone_block_side", -1, -1, 0, POST, SOLID);
      def("torch", "glowstone", "oak_planks", -1, -1, 0xFFB050, POST, SOLID);
      def("soul", "sea_lantern", "dark_oak_planks", -1, -1, 0x40D0FF, POST, SOLID);
      def("web", "white_wool", "white_wool", -1, -1, 0, POST, SOLID);
      def("pad", "moss_block", "moss_block", 0xB8FFB0, 0xB8FFB0, 0, FLAT, SOLID);
      def("lotus", "pink_wool", "pink_wool", -1, -1, 0x502038, SLAB, SOLID);
      plant("short_grass", 0x7FBF55);
      plant("fern", 0x5FA046);
      plant("poppy", -1);
      plant("dandelion", -1);
      plant("cornflower", -1);
      plant("pink_tulip", -1);
      plant("wheat_stage7", -1);
      plant("carrots_stage3", -1);
      plant("sugar_cane", 0x9BD36A);
      plant("dead_bush", -1);
      plant("crimson_roots", -1);
      plant("warped_roots", -1);
      plant("red_mushroom", -1);
      plant("brown_mushroom", -1);
      plant("cobweb", -1);
      plant("sunflower_front", -1);
      plant("nether_wart_stage2", -1);
      plant("blue_orchid", -1);
      plant("amethyst_cluster", -1);
      def("+redgrass", "short_grass", "short_grass", 0xD8452C, 0xD8452C, 0, CROSS, SOLID);
      def("+gold", "short_grass", "short_grass", 0xD6A93A, 0xD6A93A, 0, CROSS, SOLID);
   }

   private static void leaf(String n, String tex, int tint) {
      def("~" + n, tex, tex, tint, tint, 0, FULL, LEAF);
   }

   static synchronized short id(String n) {
      Short s = IDS.get(n);
      if (s == null) {
         def(n, n, n, -1, -1, 0, FULL, SOLID);
         s = IDS.get(n);
      }
      return s;
   }

   static synchronized Def[] defs() {
      return DEFS.toArray(new Def[0]);
   }

   // ---------------------------------------------------------------- Welt

   final int n;
   final int c;
   final float R;
   short[] v;
   /** Abstand zum Rand: 0 = Kante, 1 = Mitte, negativ = Luft */
   float[] edge;
   /** Geländehöhe ohne Aufbauten (Felsen wachsen von hier, nicht aufeinander) */
   int[] base;
   final List<Fx> fx = new ArrayList<>();
   final List<Rotor> rotors = new ArrayList<>();
   final Random r;
   final int seed;
   /** Stimmung: Sonne, Himmelslicht */
   int sun = 0xFFF1DA;
   int sky = 0x8C9CD8;

   IsleWorld(int n, int seed) {
      this.n = n;
      this.c = n / 2;
      this.R = n / 2.0F - 1.5F;
      this.v = new short[n * n * H];
      this.edge = new float[n * n];
      Arrays.fill(this.edge, -1.0F);
      this.base = new int[n * n];
      Arrays.fill(this.base, NONE);
      this.seed = seed;
      this.r = new Random(seed);
   }

   int x(double u, double w) {
      return (int)Math.round(this.c + (u + w) * 0.7071 * this.R);
   }

   int z(double u, double w) {
      return (int)Math.round(this.c + (w - u) * 0.7071 * this.R);
   }

   double u(int x, int z) {
      return (x - z) * 0.7071 / this.R;
   }

   double w(int x, int z) {
      return (x + z - 2 * this.c) * 0.7071 / this.R;
   }

   boolean in(int x, int y, int z) {
      return x >= 0 && z >= 0 && x < this.n && z < this.n && y >= -DOWN && y < H - DOWN;
   }

   short get(int x, int y, int z) {
      return this.in(x, y, z) ? this.v[((y + DOWN) * this.n + z) * this.n + x] : 0;
   }

   void set(int x, int y, int z, short b) {
      if (this.in(x, y, z)) {
         this.v[((y + DOWN) * this.n + z) * this.n + x] = b;
      }
   }

   void set(int x, int y, int z, String b) {
      this.set(x, y, z, id(b));
   }

   /** Nur in Luft setzen. */
   void add(int x, int y, int z, String b) {
      if (this.get(x, y, z) == 0) {
         this.set(x, y, z, id(b));
      }
   }

   void box(int x0, int y0, int z0, int x1, int y1, int z1, String b) {
      short s = id(b);
      for (int y = y0; y <= y1; y++) {
         for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
               this.set(x, y, z, s);
            }
         }
      }
   }

   int ground(int x, int z) {
      for (int y = H - DOWN - 1; y >= -DOWN; y--) {
         if (this.get(x, y, z) != 0) {
            return y;
         }
      }
      return NONE;
   }

   /** Boden für Bäume, Lampen und Häuser; NONE auf Dächern, Kronen und hohen Felsen. */
   int floor(int x, int z) {
      int g = this.ground(x, z);
      return g != NONE && g <= this.base[z * this.n + x] + 2 ? g : NONE;
   }

   float edge(int x, int z) {
      return x < 0 || z < 0 || x >= this.n || z >= this.n ? -1.0F : this.edge[z * this.n + x];
   }

   // ---------------------------------------------------------------- Rauschen

   static float hash(int x, int y, int s) {
      int h = x * 374761393 + y * 668265263 + s * 1274126177;
      h = (h ^ h >>> 13) * 1274126177;
      h ^= h >>> 16;
      return (h & 0xFFFFFF) / 1.6777216E7F;
   }

   /** Weiches Rauschen 0..1 */
   static float noise(double x, double y, int s) {
      int xi = (int)Math.floor(x);
      int yi = (int)Math.floor(y);
      float fx = (float)(x - xi);
      float fy = (float)(y - yi);
      fx = fx * fx * (3 - 2 * fx);
      fy = fy * fy * (3 - 2 * fy);
      float a = hash(xi, yi, s) * (1 - fx) + hash(xi + 1, yi, s) * fx;
      float b = hash(xi, yi + 1, s) * (1 - fx) + hash(xi + 1, yi + 1, s) * fx;
      return a * (1 - fy) + b * fy;
   }

   float fbm(double x, double y, int s) {
      return noise(x, y, this.seed + s) * 0.6F + noise(x * 2.1, y * 2.1, this.seed + s + 7) * 0.28F + noise(x * 4.3, y * 4.3, this.seed + s + 13) * 0.12F;
   }

   /** Zufälliger Block aus der Liste, in Flecken statt Salz und Pfeffer. */
   String pick(String[] p, int x, int y, int z, double size) {
      if (p.length == 1) {
         return p[0];
      }
      float f = noise((x + y * 0.37) / size, (z - y * 0.61) / size, this.seed + 91) * 0.8F + hash(x + y * 57, z - y * 31, this.seed) * 0.2F;
      return p[Math.min(p.length - 1, Math.max(0, (int)((f - 0.12F) / 0.76F * p.length)))];
   }

   // ---------------------------------------------------------------- Gelände

   interface Height {
      double at(double u, double w, double edge);
   }

   /** Landfläche aus Kreisen {u, w, r}; danach Höhe, Deckschicht und zerklüftete Unterseite. */
   void land(double[][] lobes, Height hgt, String[] top, String[] sub, String[] rock, double depth, double cell) {
      for (int z = 0; z < this.n; z++) {
         for (int x = 0; x < this.n; x++) {
            double u = this.u(x, z);
            double w = this.w(x, z);
            double best = -1;
            for (double[] l : lobes) {
               double d = Math.hypot(u - l[0], w - l[1]);
               double rr = l[2] * (0.93 + 0.16 * (this.fbm(u * 5 + 20, w * 5 + 20, 3) - 0.5) * 2);
               best = Math.max(best, (rr - d) / l[2]);
            }
            if (best <= 0) {
               continue;
            }
            this.edge[z * this.n + x] = (float)Math.max(best, this.edge[z * this.n + x]);
            int y1 = (int)Math.round(hgt.at(u, w, best));
            this.base[z * this.n + x] = y1;
            // Unterseite: Felszapfen aus Zellen
            double cs = cell;
            int ci = (int)Math.floor(x / cs);
            int cj = (int)Math.floor(z / cs);
            double d1 = 9, k1 = 0;
            for (int i = -1; i <= 1; i++) {
               for (int j = -1; j <= 1; j++) {
                  double px = ci + i + 0.2 + 0.6 * hash(ci + i, cj + j, this.seed + 5);
                  double pz = cj + j + 0.2 + 0.6 * hash(ci + i, cj + j, this.seed + 6);
                  double d = Math.hypot(x / cs - px, z / cs - pz);
                  if (d < d1) {
                     d1 = d;
                     k1 = hash(ci + i, cj + j, this.seed + 8);
                  }
               }
            }
            double body = Math.pow(Math.min(1, best * 1.5), 0.55);
            int deep = (int)Math.round(2 + depth * body * (0.55 + 0.6 * k1) * Math.max(0.15, 1 - d1 * d1 * 1.1) + depth * 0.35 * body);
            for (int y = Math.max(-DOWN, -deep); y <= y1; y++) {
               String[] p = y == y1 ? top : y >= y1 - 1 ? sub : rock;
               this.set(x, y, z, this.pick(p, x, y, z, 5));
            }
         }
      }
   }

   /** Rundlicher, senkrecht gerippter Fels wie auf den neuen Inseln; Farben von unten nach oben. */
   void rock(double u, double w, double rad, double h, String... pal) {
      this.rockAt(this.x(u, w), this.z(u, w), rad, h, pal);
   }

   void rockAt(int cx, int cz, double rad, double h, String... pal) {
      int s = this.r.nextInt(9999);
      int m = (int)Math.ceil(rad) + 1;
      int foot = cx < 0 || cz < 0 || cx >= this.n || cz >= this.n ? NONE : this.base[cz * this.n + cx];
      if (foot == NONE) {
         return;
      }
      for (int x = cx - m; x <= cx + m; x++) {
         for (int z = cz - m; z <= cz + m; z++) {
            int g = this.ground(x, z);
            if (g == NONE || this.edge(x, z) < 0) {
               continue;
            }
            double a = Math.atan2(z - cz, x - cx);
            double rr = rad * (0.85 + 0.3 * noise(a * 1.6 + 9, 0.5, s));
            double d = Math.hypot(x - cx, z - cz) / rr;
            if (d >= 1) {
               continue;
            }
            double top = foot + h * Math.pow(1 - Math.pow(d, 2.4), 0.8) * (0.86 + 0.2 * noise(x * 0.55, z * 0.55, s + 3));
            for (int y = Math.min(this.base[z * this.n + x], foot); y <= top; y++) {
               double f = (y - foot) / Math.max(1.0, h) + (hash(x * 3 + y, z * 5 - y, s) - 0.5) * 0.22;
               this.set(x, y, z, pal[Math.max(0, Math.min(pal.length - 1, (int)(f * pal.length)))]);
            }
         }
      }
   }

   void scatterRocks(int count, double min, double max, double hk, double minEdge, double maxEdge, String... pal) {
      for (int i = 0; i < count; i++) {
         int[] p = this.spot(minEdge, maxEdge);
         if (p != null) {
            double rr = min + this.r.nextDouble() * (max - min);
            this.rockAt(p[0], p[1], rr, rr * hk * (0.8 + this.r.nextDouble() * 0.5), pal);
         }
      }
   }

   /** Zufälliger Ort auf dem Boden mit Randabstand. */
   int[] spot(double minEdge, double maxEdge) {
      for (int t = 0; t < 60; t++) {
         int x = this.r.nextInt(this.n);
         int z = this.r.nextInt(this.n);
         float e = this.edge(x, z);
         if (e >= minEdge && e <= maxEdge) {
            return new int[]{x, z};
         }
      }
      return null;
   }

   private boolean soil(int x, int z) {
      int g = this.ground(x, z);
      if (g == NONE) {
         return false;
      }
      Def d = DEFS.get(this.get(x, g, z));
      return d.shape == FULL && d.kind == SOLID;
   }

   boolean is(int x, int z, String... names) {
      int g = this.ground(x, z);
      if (g == NONE) {
         return false;
      }
      String s = DEFS.get(this.get(x, g, z)).name;
      for (String m : names) {
         if (m.equals(s)) {
            return true;
         }
      }
      return false;
   }

   /** Pflanzen auf allen Flächen der genannten Böden; chance 0..1 */
   void flora(double chance, String[] on, String... plants) {
      for (int x = 0; x < this.n; x++) {
         for (int z = 0; z < this.n; z++) {
            if (this.r.nextDouble() < chance && this.is(x, z, on)) {
               this.set(x, this.ground(x, z) + 1, z, plants[this.r.nextInt(plants.length)]);
            }
         }
      }
   }

   /** Boden in einem Kreis umfärben. */
   void patch(double u, double w, double rad, String... b) {
      int cx = this.x(u, w);
      int cz = this.z(u, w);
      int m = (int)Math.ceil(rad) + 1;
      for (int x = cx - m; x <= cx + m; x++) {
         for (int z = cz - m; z <= cz + m; z++) {
            double d = Math.hypot(x - cx, z - cz) / rad;
            if (d < 0.8 + 0.35 * noise(x * 0.4, z * 0.4, this.seed + 44) && this.edge(x, z) > 0 && this.soil(x, z)) {
               this.set(x, this.ground(x, z), z, this.pick(b, x, 0, z, 3));
            }
         }
      }
   }

   /** Eben machen: Fläche auf Höhe y. */
   void flat(double u, double w, double rad, int y, String... b) {
      int cx = this.x(u, w);
      int cz = this.z(u, w);
      int m = (int)Math.ceil(rad);
      for (int x = cx - m; x <= cx + m; x++) {
         for (int z = cz - m; z <= cz + m; z++) {
            if (Math.hypot(x - cx, z - cz) <= rad && this.edge(x, z) > 0) {
               this.base[z * this.n + x] = y;
               for (int k = y + 1; k < H - DOWN; k++) {
                  this.set(x, k, z, (short)0);
               }
               for (int k = y; k > -3 && (k == y || this.get(x, k, z) == 0); k--) {
                  this.set(x, k, z, this.pick(b, x, 0, z, 3));
               }
            }
         }
      }
   }

   /** Linie über Punkte {u, w, u, w, …}; ruft je Zelle auf. */
   private List<int[]> line(double width, double wobble, double... p) {
      List<int[]> out = new ArrayList<>();
      boolean[] seen = new boolean[this.n * this.n];
      for (int i = 0; i + 3 < p.length; i += 2) {
         double len = Math.hypot(p[i + 2] - p[i], p[i + 3] - p[i + 1]) * this.R;
         int steps = Math.max(1, (int)(len * 2));
         for (int s = 0; s <= steps; s++) {
            double t = (double)s / steps;
            double u = p[i] + (p[i + 2] - p[i]) * t;
            double w = p[i + 1] + (p[i + 3] - p[i + 1]) * t;
            u += (noise(u * 6 + 3, w * 6, this.seed + 71) - 0.5) * wobble;
            w += (noise(u * 6 + 30, w * 6, this.seed + 72) - 0.5) * wobble;
            double cx = this.c + (u + w) * 0.7071 * this.R;
            double cz = this.c + (w - u) * 0.7071 * this.R;
            for (int x = (int)Math.floor(cx - width); x <= cx + width; x++) {
               for (int z = (int)Math.floor(cz - width); z <= cz + width; z++) {
                  if (x >= 0 && z >= 0 && x < this.n && z < this.n && Math.hypot(x - cx, z - cz) <= width / 2 + 0.35 && !seen[z * this.n + x]) {
                     seen[z * this.n + x] = true;
                     out.add(new int[]{x, z});
                  }
               }
            }
         }
      }
      return out;
   }

   void path(double width, String[] b, double... p) {
      for (int[] q : this.line(width, 0.12, p)) {
         if (this.edge(q[0], q[1]) > 0 && this.soil(q[0], q[1])) {
            this.set(q[0], this.ground(q[0], q[1]), q[1], this.pick(b, q[0], 0, q[1], 2));
         }
      }
   }

   /** Fluss: eingeschnitten auf Höhe y; wo er die Kante erreicht, stürzt er als Wasserfall hinunter. */
   void river(double width, int y, String liquid, String shore, double... p) {
      List<int[]> cells = this.line(width, 0.10, p);
      for (int[] q : this.line(width + 2, 0.10, p)) {
         if (this.edge(q[0], q[1]) > 0 && this.ground(q[0], q[1]) >= y && this.ground(q[0], q[1]) <= y + 5) {
            this.cut(q[0], q[1], y, shore);
         }
      }
      for (int[] q : cells) {
         if (this.edge(q[0], q[1]) > 0) {
            this.cut(q[0], q[1], y, liquid);
         }
      }
      for (int[] q : cells) {
         if (this.edge(q[0], q[1]) > 0) {
            for (int[] d : new int[][]{{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) {
               int x = q[0] + d[0];
               int z = q[1] + d[1];
               if (this.edge(x, z) <= 0) {
                  this.fall(x, z, y, liquid);
               }
            }
         }
      }
   }

   void fall(int x, int z, int y, String liquid) {
      int end = y - 13 - this.r.nextInt(9);
      for (int k = y; k > end; k--) {
         this.set(x, k, z, liquid);
      }
      if (this.r.nextInt(3) == 0) {
         this.fx.add(new Fx("mist", x, end, z, 1.5F, 0xCFE4FF));
      }
   }

   private void cut(int x, int z, int y, String b) {
      this.base[z * this.n + x] = y;
      for (int k = y + 1; k < H - DOWN; k++) {
         this.set(x, k, z, (short)0);
      }
      this.set(x, y, z, b);
   }

   void pool(double u, double w, double ru, double rw, int y, String liquid, String shore) {
      for (int x = 0; x < this.n; x++) {
         for (int z = 0; z < this.n; z++) {
            double d = Math.hypot((this.u(x, z) - u) / ru, (this.w(x, z) - w) / rw) + (noise(x * 0.3, z * 0.3, this.seed + 55) - 0.5) * 0.35;
            if (d < 1.18 && this.edge(x, z) > 0.03) {
               this.cut(x, z, y, d < 1 ? liquid : shore);
            }
         }
      }
   }

   // ---------------------------------------------------------------- Bäume

   void blob(double cx, double cy, double cz, double rx, double ry, String... b) {
      int s = this.r.nextInt(9999);
      for (int x = (int)(cx - rx - 1); x <= cx + rx + 1; x++) {
         for (int y = (int)(cy - ry - 1); y <= cy + ry + 1; y++) {
            for (int z = (int)(cz - rx - 1); z <= cz + rx + 1; z++) {
               double dy = (y - cy) / ry;
               if (dy < -0.55) {
                  continue;
               }
               double d = Math.sqrt(sq((x - cx) / rx) + dy * dy + sq((z - cz) / rx));
               if (d < 0.84 + 0.3 * hash(x * 7 + y * 131, z * 11, s) * 0.8) {
                  this.add(x, y, z, b[hash(x + y * 17, z - y, s + 1) < 0.62F ? 0 : b.length - 1]);
               }
            }
         }
      }
   }

   static double sq(double a) {
      return a * a;
   }

   void tree(double u, double w, int h, double rad, String log, String... leaf) {
      this.treeAt(this.x(u, w), this.z(u, w), h, rad, 0.62, log, leaf);
   }

   void treeAt(int x, int z, int h, double rad, double flat, String log, String... leaf) {
      int g = this.floor(x, z);
      if (g == NONE || this.edge(x, z) < 0) {
         return;
      }
      for (int y = 1; y <= h; y++) {
         this.set(x, g + y, z, log);
      }
      this.blob(x, g + h + rad * 0.25, z, rad, rad * flat, leaf);
      int k = rad > 3 ? 4 : rad > 2 ? 2 : 0;
      for (int i = 0; i < k; i++) {
         double a = i * Math.PI * 2 / k + this.r.nextDouble();
         this.blob(x + Math.cos(a) * rad * 0.6, g + h - rad * 0.12 + this.r.nextDouble() * rad * 0.3, z + Math.sin(a) * rad * 0.6, rad * 0.62, rad * flat * 0.75, leaf);
      }
   }

   /** Hängende Zweige unter allen Blättern der Art. */
   void weep(double chance, int max, String... leaf) {
      short a = id(leaf[0]);
      short b = id(leaf[leaf.length - 1]);
      for (int x = 0; x < this.n; x++) {
         for (int z = 0; z < this.n; z++) {
            if (hash(x, z, this.seed + 21) > chance) {
               continue;
            }
            for (int y = H - DOWN - 1; y > -DOWN + 1; y--) {
               short s = this.get(x, y, z);
               if ((s == a || s == b) && this.get(x, y - 1, z) == 0) {
                  int len = 1 + (int)(hash(z, x, this.seed + 22) * max);
                  for (int k = 1; k <= len && this.get(x, y - k, z) == 0; k++) {
                     this.set(x, y - k, z, k % 3 == 0 ? b : a);
                  }
                  break;
               }
            }
         }
      }
   }

   void spruceAt(int x, int z, int h, double rad, String log, String leaf, String snow) {
      int g = this.floor(x, z);
      if (g == NONE || this.edge(x, z) < 0) {
         return;
      }
      for (int y = 1; y < h - 2; y++) {
         this.set(x, g + y, z, log);
      }
      for (int y = 2; y <= h; y++) {
         double f = 1 - (double)(y - 2) / (h - 1);
         double rr = rad * f * (y % 2 == 0 ? 1.0 : 0.62) + 0.3;
         int m = (int)Math.ceil(rr);
         for (int a = -m; a <= m; a++) {
            for (int b = -m; b <= m; b++) {
               if (Math.hypot(a, b) <= rr) {
                  boolean cap = snow != null && (Math.hypot(a, b) > rr * 0.45 || y == h) && hash(x + a * 3 + y, z + b * 5, this.seed) < 0.72F;
                  this.add(x + a, g + y, z + b, cap ? snow : leaf);
               }
            }
         }
      }
   }

   void deadTreeAt(int x, int z, int h, String log) {
      int g = this.floor(x, z);
      if (g == NONE || this.edge(x, z) < 0) {
         return;
      }
      for (int y = 1; y <= h; y++) {
         this.set(x, g + y, z, log);
      }
      int k = 3 + this.r.nextInt(3);
      for (int i = 0; i < k; i++) {
         double a = this.r.nextDouble() * 6.28;
         double px = x, pz = z, py = g + h * (0.55 + 0.45 * this.r.nextDouble());
         int len = 2 + this.r.nextInt(Math.max(2, h / 2));
         for (int s = 0; s < len; s++) {
            px += Math.cos(a) * 0.9;
            pz += Math.sin(a) * 0.9;
            py += 0.55;
            this.set((int)Math.round(px), (int)Math.round(py), (int)Math.round(pz), log);
         }
      }
   }

   void palmAt(int x, int z, int h) {
      int g = this.floor(x, z);
      if (g == NONE || this.edge(x, z) < 0) {
         return;
      }
      int lean = this.r.nextInt(3) - 1;
      for (int y = 1; y <= h; y++) {
         this.set(x + (y > h / 2 ? lean : 0), g + y, z, "jungle_post");
      }
      int px = x + lean;
      this.set(px, g + h + 1, z, "~palm");
      for (int i = 0; i < 8; i++) {
         double a = i * Math.PI / 4;
         for (int s = 1; s <= 3; s++) {
            this.add(px + (int)Math.round(Math.cos(a) * s), g + h + 1 - (s == 3 ? 1 : 0), z + (int)Math.round(Math.sin(a) * s), "~palm");
         }
      }
   }

   // ---------------------------------------------------------------- Gebäude

   /** Fachwerkhaus mit Satteldach, First entlang x oder z; Fenster leuchten. (x, z) = hintere Ecke, steht auf y. */
   void house(int x, int y, int z, int w, int d, int h, boolean alongX, String wall, String post, String roof, String rim) {
      this.box(x, y - 2, z, x + w - 1, y, z + d - 1, "cobblestone");
      this.box(x, y + 1, z, x + w - 1, y + h, z + d - 1, wall);
      for (int k = 1; k <= h; k++) {
         for (int[] p : new int[][]{{x, z}, {x + w - 1, z}, {x, z + d - 1}, {x + w - 1, z + d - 1}}) {
            this.set(p[0], y + k, p[1], post);
         }
      }
      for (int i = 2; i < w - 1; i += 2) {
         this.set(x + i, y + Math.min(h, 2), z + d - 1, "glow");
      }
      for (int i = 2; i < d - 1; i += 2) {
         this.set(x + w - 1, y + Math.min(h, 2), z + i, "glow");
      }
      this.set(x + 1, y + 1, z + d - 1, "dark_oak_planks");
      int span = alongX ? d : w;
      for (int i = -1; i <= span / 2; i++) {
         int a = i, b = span - 1 - i;
         if (a > b) {
            break;
         }
         int yy = y + h + 1 + i;
         for (int l = -1; l <= (alongX ? w : d); l++) {
            boolean end = l == -1 || l == (alongX ? w : d);
            for (int q : new int[]{a, b}) {
               int px = alongX ? x + l : x + q;
               int pz = alongX ? z + q : z + l;
               this.set(px, yy, pz, end ? rim : roof);
            }
            if (!end) {
               for (int q = a + 1; q < b; q++) {
                  this.set(alongX ? x + l : x + q, yy, alongX ? z + q : z + l, l == 0 || l == (alongX ? w : d) - 1 ? wall : roof);
               }
            }
         }
      }
   }

   void houseOn(double u, double w, int sx, int sz, int h, boolean alongX, String wall, String post, String roof, String rim) {
      int x = this.x(u, w) - sx / 2;
      int z = this.z(u, w) - sz / 2;
      int y = NONE;
      for (int k = 0; k < 5; k++) {
         int a = x + (k == 4 ? sx / 2 : k % 2 * (sx - 1)), b = z + (k == 4 ? sz / 2 : k / 2 * (sz - 1));
         y = Math.max(y, this.in(a, 0, b) ? this.base[b * this.n + a] : NONE);
      }
      if (y != NONE) {
         for (int a = x - 1; a <= x + sx; a++) {
            for (int b = z - 1; b <= z + sz; b++) {
               for (int k = y + 1; k < y + h + 8; k++) {
                  this.set(a, k, b, (short)0);
               }
            }
         }
         this.house(x, y, z, sx, sz, h, alongX, wall, post, roof, rim);
      }
   }

   /** Runder Turm mit spitzem Dach (roofH = 0: Zinnen). */
   void tower(int x, int z, int y, double rad, int h, String[] wall, String roof, int roofH) {
      int m = (int)Math.ceil(rad);
      for (int a = -m; a <= m; a++) {
         for (int b = -m; b <= m; b++) {
            double d = Math.hypot(a, b);
            if (d <= rad + 0.2) {
               for (int k = -3; k <= h; k++) {
                  this.set(x + a, y + k, z + b, this.pick(wall, x + a, y + k, z + b, 2));
               }
               if (roofH == 0 && d > rad - 0.9 && (a + b & 1) == 0) {
                  this.set(x + a, y + h + 1, z + b, wall[0]);
               }
            }
         }
      }
      for (int k = 0; k < roofH; k++) {
         double rr = (rad + 1.1) * Math.pow(1 - (double)k / roofH, 1.25);
         int q = (int)Math.ceil(rr);
         for (int a = -q; a <= q; a++) {
            for (int b = -q; b <= q; b++) {
               if (Math.hypot(a, b) <= rr) {
                  this.set(x + a, y + h + 1 + k, z + b, roof);
               }
            }
         }
      }
      if (h > 5) {
         this.set(x, y + h - 2, z + m, "glow");
         this.set(x + m, y + h - 2, z, "glow");
      }
   }

   void lampAt(double u, double w, String post, String light) {
      int x = this.x(u, w);
      int z = this.z(u, w);
      int g = this.floor(x, z);
      if (g != NONE && this.edge(x, z) > 0) {
         this.set(x, g + 1, z, post);
         this.set(x, g + 2, z, post);
         this.set(x, g + 3, z, light);
      }
   }

   /** Kegel zwischen zwei Punkten, Farben von der Wurzel zur Spitze. */
   void cone(double x0, double y0, double z0, double x1, double y1, double z1, double r0, String... pal) {
      double len = Math.sqrt(sq(x1 - x0) + sq(y1 - y0) + sq(z1 - z0));
      int steps = (int)(len * 2) + 1;
      for (int s = 0; s <= steps; s++) {
         double t = (double)s / steps;
         double rr = r0 * (1 - t) + 0.25;
         double px = x0 + (x1 - x0) * t, py = y0 + (y1 - y0) * t, pz = z0 + (z1 - z0) * t;
         int m = (int)Math.ceil(rr);
         for (int a = -m; a <= m; a++) {
            for (int b = -m; b <= m; b++) {
               for (int c = -m; c <= m; c++) {
                  if (a * a + b * b + c * c <= rr * rr) {
                     int x = (int)Math.round(px) + a, y = (int)Math.round(py) + b, z = (int)Math.round(pz) + c;
                     double f = t + (hash(x + y * 9, z + y * 5, this.seed) - 0.5) * 0.16;
                     this.set(x, y, z, pal[Math.max(0, Math.min(pal.length - 1, (int)(f * pal.length)))]);
                  }
               }
            }
         }
      }
   }

   /** Bogen aus Blöcken (Knochen, Rippen) von a nach b mit Scheitelhöhe. */
   void arc(double x0, double y0, double z0, double x1, double y1, double z1, double lift, double rad, String b) {
      int steps = (int)(2.5 * (Math.sqrt(sq(x1 - x0) + sq(y1 - y0) + sq(z1 - z0)) + lift));
      for (int s = 0; s <= steps; s++) {
         double t = (double)s / steps;
         double px = x0 + (x1 - x0) * t, py = y0 + (y1 - y0) * t + Math.sin(t * Math.PI) * lift, pz = z0 + (z1 - z0) * t;
         int m = (int)Math.floor(rad);
         for (int a = -m; a <= m; a++) {
            for (int c = -m; c <= m; c++) {
               for (int e = -m; e <= m; e++) {
                  if (a * a + c * c + e * e <= rad * rad) {
                     this.set((int)Math.round(px) + a, (int)Math.round(py) + c, (int)Math.round(pz) + e, b);
                  }
               }
            }
         }
      }
   }

   void fx(String t, double u, double w, double up, double rad, int rgb) {
      int x = this.x(u, w);
      int z = this.z(u, w);
      int g = this.ground(x, z);
      this.fx.add(new Fx(t, x, (float)((g == NONE ? 0 : g) + up), z, (float)rad, rgb));
   }
}
