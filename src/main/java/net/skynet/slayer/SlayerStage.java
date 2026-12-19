package net.skynet.slayer;

/**
 * Die sechs 3D-Szenen des Slayer-Reveals: Umgebung, Boss und alles, was um den Altar lebt.
 * Altar, Kristall und der Balken unten bleiben in RevealScreen. Weltmaß: 1 = ein Block, Altar bei (0, 0, 24), Boss bei z = 29.
 * Ohne Minecraft-Klassen (Vorschau: repo-dev/tests/stage).
 */
final class SlayerStage {
   private static final float U = 0.0625F;
   private static final float[] HEIGHT = {5.2F, 4.2F, 4.7F, 4.75F, 4.9F, 5.1F};
   private static final float[][] PIL = {{-3.6F, 27.0F}, {3.6F, 27.0F}, {-4.7F, 22.4F}, {4.7F, 22.4F}};

   private static final int[] FOG = {0xFF101C18, 0xFF140C0C, 0xFF18243C, 0xFF1A0E2C, 0xFF30100A, 0xFF200810};

   // ---- vom Aufrufer gesetzt
   /** Sekunden seit Start, seit dem Erscheinen des Bosses (negativ davor), seit dem Aufplatzen (-1 davor). */
   float T;
   float S;
   float open = -1.0F;
   /** Beschwörung 0..1, Aufladung 0..1, Schlag 0..1+. */
   float sp;
   float charge;
   float kn;
   int knN;
   int glow;
   float[] px;
   float[] pz;
   float[] ph;
   int[] pv;

   final Stage s;
   private final int kind;
   private final boolean golden;
   private final Stage.Atlas a;
   private final StageModels mk;
   private final Stage.Model boss;
   private final Stage.Model pillar;
   private final Stage.Model[] props;
   private Stage.Model m1;
   private Stage.Model m2;
   private Stage.Model m3;
   private Stage.Model m4;
   private Stage.Model m5;
   private final int[][] floor;
   private final int[][] path;
   private final int[] chunk;
   private float shade;

   SlayerStage(int kind, boolean golden, Stage.Atlas atlas) {
      this.kind = kind;
      this.golden = golden;
      this.a = atlas;
      this.s = new Stage(atlas);
      this.mk = new StageModels(atlas);
      this.s.fogCol = FOG[kind];
      this.preload();
      this.boss = this.mk.boss(kind, golden);
      switch (kind) {
         case 0 -> {
            this.floor = this.blocks("podzol_top", "coarse_dirt", "rooted_dirt", "moss_block", "podzol_top");
            this.path = this.blocks("gravel", "coarse_dirt", "mossy_cobblestone");
            this.chunk = atlas.block("rooted_dirt");
            this.pillar = this.mk.pillar("mossy_stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks");
            this.props = new Stage.Model[]{this.mk.grave(0), this.mk.grave(1), this.mk.grave(2), this.mk.grave(3), this.mk.deadTree(3), this.mk.deadTree(8), this.mk.fence(), this.mk.lamp("soul_lantern")};
            this.m1 = this.mk.arm(false);
            this.m2 = this.mk.zombie();
            this.m3 = this.mk.coffin("dark_oak_planks", "iron_block");
            this.m4 = this.mk.arm(true);
         }
         case 1 -> {
            this.floor = this.blocks("cobbled_deepslate", "deepslate", "gravel", "tuff", "cobbled_deepslate");
            this.path = this.blocks("gravel", "tuff");
            this.chunk = atlas.block("cobbled_deepslate");
            this.pillar = this.mk.pillar("deepslate_bricks", "cracked_deepslate_bricks", "chiseled_deepslate");
            this.props = new Stage.Model[]{this.mk.spike("deepslate", 1, 6, 20.0F, 8.0F, 0.85F), this.mk.spike("tuff", 2, 8, 16.0F, 7.0F, 0.9F), this.mk.spike("cobbled_deepslate", 3, 5, 26.0F, 7.0F, 0.7F), this.mk.egg()};
            this.m1 = this.mk.spider("spider/cave_spider");
            this.m2 = this.mk.cocoon();
            this.m3 = this.mk.egg();
            this.m4 = this.mk.bat();
         }
         case 2 -> {
            this.floor = this.blocks("snow", "snow", "powder_snow", "snow", "snow", "snow", "powder_snow", "packed_ice");
            this.path = this.blocks("snow", "snow", "packed_ice", "snow", "gravel");
            this.chunk = atlas.block("packed_ice");
            this.pillar = this.mk.pillar("packed_ice", "blue_ice", "snow");
            this.props = new Stage.Model[]{this.mk.spruce(0), this.mk.spruce(1), this.mk.spruce(2), this.mk.spike("stone", 4, 3, 30.0F, 7.0F, 0.6F)};
            this.m1 = this.mk.wolf("wolf/wolf_angry");
            this.m2 = this.mk.wolf("wolf/wolf_ashen_angry");
            this.m3 = this.mk.spike("blue_ice", 7, 7, 11.0F, 6.0F, 0.95F);
            this.m4 = this.mk.lamp("lantern");
            this.m5 = this.mk.wolf("wolf/wolf_black_angry");
         }
         case 3 -> {
            this.floor = this.blocks("end_stone", "end_stone", "end_stone", "end_stone", "end_stone", "end_stone_bricks", "end_stone", "end_stone", "end_stone", "obsidian");
            this.path = this.blocks("end_stone_bricks", "end_stone_bricks", "end_stone_bricks", "end_stone_bricks", "purpur_block");
            this.chunk = atlas.block("end_stone");
            this.pillar = this.mk.pillar("obsidian", "purpur_pillar_side", "crying_obsidian");
            this.props = new Stage.Model[0];
            this.m1 = this.mk.enderman();
            this.m2 = this.mk.crystal();
            this.m3 = this.mk.skull();
            this.m4 = null;
         }
         case 4 -> {
            this.floor = this.blocks("netherrack", "netherrack", "blackstone", "magma", "nether_bricks");
            this.path = this.blocks("polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "blackstone");
            this.chunk = atlas.frame("magma", 0);
            this.pillar = this.mk.pillar("polished_blackstone_bricks", "basalt_side", "gilded_blackstone");
            this.props = new Stage.Model[]{this.mk.spike("basalt_side", 1, 6, 14.0F, 14.0F, 0.25F), this.mk.spike("blackstone", 2, 7, 24.0F, 8.0F, 0.85F), this.mk.spike("netherrack", 3, 4, 28.0F, 8.0F, 0.6F), this.mk.spike("basalt_side", 5, 9, 12.0F, 12.0F, 0.1F)};
            this.m1 = this.mk.blaze();
            this.m2 = this.mk.quazii();
            this.m3 = this.mk.typhoeus();
         }
         default -> {
            this.floor = this.blocks("crimson_nylium", "nether_wart_block", "red_nether_bricks", "crimson_nylium", "blackstone");
            this.path = this.blocks("polished_blackstone_bricks", "red_nether_bricks", "polished_blackstone_bricks");
            this.chunk = atlas.block("red_nether_bricks");
            this.pillar = this.mk.pillar("polished_blackstone_bricks", "red_nether_bricks", "chiseled_polished_blackstone");
            this.props = new Stage.Model[]{this.mk.grave(3), this.mk.spike("crimson_stem", 4, 5, 12.0F, 11.0F, 0.35F), this.mk.fence(), this.mk.spike("red_stained_glass", 6, 6, 12.0F, 8.0F, 0.95F)};
            this.m1 = this.mk.bat();
            this.m2 = this.mk.coffin("dark_oak_planks", "gold_block");
            this.m3 = this.mk.boss(5, false);
            this.m4 = this.mk.chandelier();
         }
      }
   }

   /** Alles, was erst mitten in der Szene gebraucht wird, sofort laden: so wird der Atlas nur einmal hochgeladen. */
   private void preload() {
      for (String n : new String[]{"fire_0", "fire_1", "soul_fire_0", "soul_fire_1", "red_wool", "black_wool", "magma"}) {
         this.a.block(n);
      }
      String[][] own = {
         {"tnt_side", "tnt_top"}, {"cobweb", "white_wool"}, {}, {"beacon", "glass", "obsidian", "crying_obsidian", "chorus_plant", "chorus_flower"}, {"lava_still"}, {"water_still", "red_stained_glass", "redstone_block", "nether_wart_block"}
      };
      for (String n : own[this.kind]) {
         this.a.block(n);
      }
   }

   private int[][] blocks(String... n) {
      int[][] r = new int[n.length][];
      for (int i = 0; i < n.length; i++) {
         int[] t = this.a.block(n[i]);
         r[i] = new int[]{t[0], t[1], 16, 16};
      }
      return r;
   }

   // ---------------------------------------------------------------- Helfer

   private static float rnd(int i) {
      return Stage.rnd(i);
   }

   private static float sin(double v) {
      return (float)Math.sin(v);
   }

   private static float cos(double v) {
      return (float)Math.cos(v);
   }

   private static float c01(float v) {
      return v < 0.0F ? 0.0F : Math.min(1.0F, v);
   }

   private static float out(float v) {
      v = 1.0F - c01(v);
      return 1.0F - v * v * v;
   }

   /** Überschwingendes Einfedern. */
   private static float back(float v) {
      v = c01(v) - 1.0F;
      return 1.0F + 2.7F * v * v * v + 1.7F * v * v;
   }

   private static float smooth(float v) {
      v = c01(v);
      return v * v * (3.0F - 2.0F * v);
   }

   /** Blickrichtung von (x, z) zum Ziel. */
   private static float face(float x, float z, float tx, float tz) {
      return (float)Math.atan2(x - tx, z - tz);
   }

   private float CX;
   private float CZ;

   /** Hält die Sicht auf den Kristall frei: rückt Objekte vor dem Altar zur Seite (in Kamerarichtung gerechnet). */
   private void clear(float x, float z, float min) {
      Stage s = this.s;
      float rz = z - 24.0F;
      float cx = x * s.cosY - rz * s.sinY;
      float cz = x * s.sinY + rz * s.cosY;
      float k = smooth((-0.3F - cz) / 1.2F);
      float need = min * k;
      if (Math.abs(cx) < need) {
         cx = (x < 0.0F ? -1.0F : 1.0F) * need;
      }
      this.CX = cx * s.cosY + cz * s.sinY;
      this.CZ = 24.0F - cx * s.sinY + cz * s.cosY;
   }

   private float FX;
   private float FY;
   private float FR;

   /** Wirft Objekte nach dem Aufplatzen von der Mitte weg. Liefert Abstand (FX), Höhe (FY) und Drehung (FR). */
   private void fling(int seed, float power) {
      if (this.open < 0.0F) {
         this.FX = this.FY = this.FR = 0.0F;
         return;
      }
      float d = Math.max(0.0F, this.open - 0.05F);
      this.FX = d * power * (3.0F + 2.5F * rnd(seed));
      this.FY = d * power * (4.0F + 3.0F * rnd(seed + 1)) - 6.5F * d * d;
      this.FR = d * (5.0F + 6.0F * rnd(seed + 2)) * (rnd(seed + 3) < 0.5F ? -1.0F : 1.0F);
   }

   private void burst(float x, float z, int n, float age, float power, int[] tex, int seed) {
      if (age < 0.0F || age > 1.1F) {
         return;
      }
      this.s.at(x, z);
      for (int i = 0; i < n; i++) {
         int q = seed * 97 + i * 5;
         double an = rnd(q) * Math.PI * 2.0;
         float v = power * (0.5F + rnd(q + 1));
         float y = age * power * (2.0F + 2.4F * rnd(q + 2)) - 5.5F * age * age;
         if (y > -0.1F) {
            float w = (0.07F + 0.12F * rnd(q + 3)) * (1.0F - 0.5F * age);
            this.s.cube(x + cos(an) * v * age, y, z + sin(an) * v * age, w, w, w, age * 9.0F * rnd(q + 4), age * 7.0F, i, this.bit(tex, i), this.bit(tex, i), -1, false);
         }
      }
   }

   /** 4×4-Ausschnitt einer Blocktextur für Brösel. */
   private int[] bit(int[] t, int i) {
      return new int[]{t[0] + (i * 5 & 3) * 4, t[1] + (i * 3 & 3) * 4, 4, 4};
   }

   /** Echtes Minecraft-Feuer: gekreuzte, animierte Flächen plus Schein. */
   private void fire(float x, float y, float z, float w, float h, boolean soul, float al) {
      if (al < 0.02F || h < 0.02F) {
         return;
      }
      int f = (int)(this.T * 20.0F) + (int)(x * 7.0F);
      int[] t0 = this.a.frame(soul ? "soul_fire_0" : "fire_0", f);
      int[] t1 = this.a.frame(soul ? "soul_fire_1" : "fire_1", f + 5);
      int c = Stage.col(0xFFFFFF, al);
      float r = w / 2.0F;
      this.s.glow(x, y + h * 0.4F, z, Math.max(w, h) * 1.1F, soul ? 0x40D0FF : 0xFF8020, 0.45F * al);
      for (int i = 0; i < 2; i++) {
         float dx = (i == 0 ? 0.7F : -0.7F) * r * 1.2F;
         float dz = 0.7F * r * 1.2F;
         this.s.quad(x - dx, y + h, z - dz, x - dx, y, z - dz, x + dx, y, z + dz, x + dx, y + h, z + dz, i == 0 ? t0 : t1, c, true);
      }
      this.s.bill(x, y + h * 0.45F, z, w, h * 0.9F, t1, c, true);
   }

   private void shadow(float x, float z, float r, float al) {
      this.s.blot(x, z, r, 0x000000, al, 2);
   }

   /** Wellen aus Blöcken: Der Boden hebt sich bei jedem Schlag ringförmig. */
   private float wave(float x, float z) {
      if (this.kn <= 0.0F && this.open < 0.0F) {
         return 0.0F;
      }
      float d = (float)Math.hypot(x, z - 24.0F);
      float u = this.open >= 0.0F ? this.open * 16.0F : (1.0F - Math.min(1.0F, this.kn)) * 7.0F + 1.8F;
      float k = 1.0F - Math.abs(d - u) / 1.3F;
      return k <= 0.0F || d < 1.6F ? 0.0F : k * (this.open >= 0.0F ? 0.6F * Math.max(0.0F, 1.0F - this.open) : 0.16F * this.kn);
   }

   // ---------------------------------------------------------------- Aufbau

   /** Baut das ganze Bild auf; danach liefert {@link Stage#batch} die Stapel. */
   void build() {
      Stage s = this.s;
      s.begin();
      float alt = this.sp * this.sp;
      int gl = this.golden ? 0xFFD24A : this.glow;
      s.rim = this.golden ? 0.8F : 0.35F;
      s.rimC = gl;
      if (this.kind == 3) {
         s.rim += 0.35F; // schwarze Endermen brauchen eine Lichtkante
      }
      float flash = this.open >= 0.0F ? Math.max(0.0F, 1.0F - this.open * 1.2F) : 0.0F;
      s.light(0.0F, 2.6F, 23.4F, gl, 0.7F + 1.3F * alt + 1.1F * this.kn + 4.0F * flash, 3.2F + 2.0F * this.sp + 8.0F * flash);
      this.shade = this.S < 0.0F ? 0.0F : out(this.S / 1.2F);
      s.light(0.0F, 3.0F, 26.6F, gl, 0.9F * this.shade, 3.5F);
      int fc = this.kind == 3 ? 0xC86BFF : (this.kind == 5 ? 0xFF3048 : (this.kind == 2 ? 0x70D8FF : (this.kind == 0 ? 0x66F0D0 : 0xFF9A3A)));
      for (float[] p : PIL) {
         s.light(p[0], 3.3F, p[1] - 0.4F, fc, 0.9F + 0.15F * sin(this.T * 13.0F + p[0]), 2.4F);
      }
      // Fackelschein läuft mit der Kamera mit, damit der Weg nie schwarz ist
      s.light(s.camX, 2.4F, s.camZ + 3.5F, fc, 0.55F, 3.5F);
      this.ground();
      this.scenery();
      this.pillars();
      this.chunks();
      switch (this.kind) {
         case 0 -> this.graveyard();
         case 1 -> this.den();
         case 2 -> this.pack();
         case 3 -> this.end();
         case 4 -> this.crimson();
         default -> this.rift();
      }
      this.bossDraw();
   }

   private void ground() {
      Stage s = this.s;
      int z0 = (int)Math.floor(s.camZ) + 1;
      for (int z = z0; z < z0 + 34; z++) {
         float dz = z - s.camZ;
         int big = dz > 17.0F ? 2 : 1;
         if (big == 2 && (z & 1) != 0) {
            continue;
         }
         int half = Math.min(22, (int)(dz * 1.1F) + 5);
         half -= half & 1;
         for (int x = -half; x < half; x += big) {
            float h = Stage.hash(x, z, 5L + this.kind);
            boolean way = x >= -2 && x < 2 && big == 1 && Stage.hash(x, z, 9L) < (x == -2 || x == 1 ? 0.55F : 0.95F);
            int[][] set = way ? this.path : this.floor;
            int[] t = set[(int)(h * set.length)];
            float k = 0.82F + 0.3F * Stage.hash(x, z, 77L);
            int tint = Stage.shade(0xFFFFFFFF, Math.min(1.0F, k));
            boolean lava = false;
            float far = (float)Math.hypot(x + 0.5F, z + 0.5F - 24.0F);
            if (this.kind == 4 && !way && far > 3.6F && Stage.hash(x >> 1, z >> 1, 31L) < 0.22F) {
               t = this.a.frame("lava_still", (int)(this.T * 9.0F));
               lava = true;
            } else if (this.kind == 5 && !way && far > 3.6F && Stage.hash(x >> 1, z >> 1, 37L) < 0.14F) {
               // Blutlachen: Wassertextur, dunkelrot eingefärbt
               t = this.a.frame("water_still", (int)(this.T * 9.0F));
               tint = 0xFFC01020;
            } else if (this.kind == 4 && t == this.floor[3]) {
               t = this.a.frame("magma", (int)(this.T * 3.0F));
            }
            float y = this.wave(x + 0.5F, z + 0.5F);
            boolean hill = !lava && !way && far > 5.5F && Math.abs(x) > 3 && h > 0.93F;
            if (hill || y > 0.03F) {
               float top = y + (hill ? 0.35F + 0.4F * Stage.hash(x, z, 13L) : 0.0F);
               if (hill) {
                  s.at(x + 0.5F, z + 0.5F);
               } else {
                  s.floor(1);
               }
               s.cube(x + big / 2.0F, top - 0.5F, z + big / 2.0F, big, 1.0F, big, 0.0F, 0.0F, 0.0F, t, t, tint, lava);
               continue;
            }
            s.floor(0);
            s.quad(x, 0.0F, z + big, x, 0.0F, z, x + big, 0.0F, z, x + big, 0.0F, z + big, t, tint, lava);
            if (lava && big == 1 && Stage.hash(x, z, 3L) < 0.3F) {
               float u = (this.T * 0.6F + Stage.hash(x, z, 4L)) % 1.0F;
               s.at(x + 0.5F, z + 0.5F);
               float w = 0.16F * (0.4F + u);
               s.cube(x + 0.5F, 1.8F * u - 2.0F * u * u, z + 0.5F, w, w, w, u * 5.0F, u * 4.0F, 0.0F, this.bit(t, x + z), this.bit(t, x + z), Stage.col(0xFFFFFF, 1.0F - u * 0.6F), true);
            }
         }
      }
      if (this.S > -0.5F) {
         s.blot(0.0F, 24.0F, 4.5F + 2.0F * this.sp, this.golden ? 0xFFD24A : this.glow, 0.25F + 0.35F * this.sp, 1);
      }
      this.shadow(0.0F, 24.0F, 2.2F, 0.75F);
   }

   private void scenery() {
      Stage s = this.s;
      for (int i = 0; i < 64; i++) {
         float x = this.px[i];
         float z = this.pz[i];
         float d = s.depth(x, z);
         if (d < 0.9F || d > 36.0F) {
            continue;
         }
         float k = this.ph[i];
         float near = smooth((8.0F - (z - s.camZ)) / 3.5F);
         s.alpha = c01((36.0F - d) / 4.0F);
         s.at(x, z);
         float yaw = (rnd(i + 400) - 0.5F) * 1.2F;
         int v = this.pv[i];
         switch (this.kind) {
            case 0 -> {
               this.shadow(x, z, 0.8F, 0.5F);
               if (v == 2) {
                  s.draw(this.props[4 + i % 2], x, 0.0F, z, yaw * 3.0F, 0.02F * sin(this.T + i), 0.0F, U * 1.6F * k, -1, -1.0F, 0);
               } else if (i % 9 == 4) {
                  s.draw(this.props[6], x, 0.0F, z, yaw, U * 0.9F);
               } else if (i % 9 == 7) {
                  this.props[7].p("lan").rz = 0.2F * sin(this.T * 1.6F + i);
                  s.draw(this.props[7], x, 0.0F, z, x < 0.0F ? -1.5708F : 1.5708F, U);
                  s.glow(x + (x < 0.0F ? 0.45F : -0.45F), 1.3F, z, 0.8F, 0x50F0E0, 0.5F);
               } else {
                  // Grabstein wackelt, wenn die Kamera vorbeikommt, davor greift ein Arm heraus
                  float shake = near * 0.05F * sin(this.T * 31.0F + i);
                  s.draw(this.props[v == 3 ? 3 : (v == 1 ? 2 : i % 2)], x, 0.0F, z, yaw, -0.12F * rnd(i + 420), (rnd(i + 410) - 0.5F) * 0.25F + shake, U * (0.85F + 0.35F * k), -1, -1.0F, 0);
                  if (v != 3 && z < 21.0F) {
                     this.graveArm(x - Math.signum(x) * 0.7F, z - 0.7F, near, i, i % 4 == 0);
                  }
               }
            }
            case 1 -> {
               this.shadow(x, z, 1.0F, 0.5F);
               if (v == 3) {
                  this.egg(x, z, 0.9F + 0.3F * k, i, near);
               } else {
                  s.draw(this.props[v], x, 0.0F, z, yaw * 3.0F, U * k * 1.25F);
                  if (i % 3 == 0) {
                     // Gegenstück von der Decke und ein Netz dazwischen
                     s.draw(this.props[(v + 1) % 3], x * 0.9F, 6.4F, z + 0.4F, yaw, 3.14159F, 0.0F, U * 1.5F, -1, -1.0F, 0);
                     this.web(x - Math.signum(x) * 1.0F, 1.5F, z, 2.2F * k, yaw);
                  }
               }
               if (i % 5 == 1) {
                  this.cocoon(x * 0.75F, 3.6F + rnd(i) * 1.2F, z + 0.5F, 1.1F * U, i);
               }
            }
            case 2 -> {
               this.shadow(x, z, 1.3F, 0.35F);
               if (v == 3) {
                  s.draw(this.props[3], x, 0.0F, z, yaw * 3.0F, U * k);
                  s.cube(x, 21.0F * U * k + 0.06F, z, 1.0F * k, 0.16F, 1.0F * k, 0.0F, yaw * 3.0F, 0.0F, this.floor[0], this.floor[0], -1, false);
               } else if (i % 11 == 5) {
                  this.m4.p("lan").rz = 0.25F * sin(this.T * 1.9F + i);
                  s.draw(this.m4, x, 0.0F, z, x < 0.0F ? -1.5708F : 1.5708F, U);
                  s.glow(x + (x < 0.0F ? 0.45F : -0.45F), 1.3F, z, 1.0F, 0xFFB040, 0.5F);
               } else {
                  s.draw(this.props[v], x, 0.0F, z, yaw * 3.0F, 0.012F * sin(this.T * 1.3F + i), 0.018F * sin(this.T * 1.1F + i * 2), U * k * 0.95F, -1, -1.0F, 0);
               }
            }
            case 3 -> this.spire(i, x, z, k);
            case 4 -> {
               this.shadow(x, z, 1.0F, 0.4F);
               s.draw(this.props[v], x, 0.0F, z, yaw * 3.0F, U * k * 1.1F);
               if (i % 4 == 0) {
                  // Feuersäulen schießen links und rechts hoch, sobald die Kamera näher kommt
                  float e = smooth((6.5F - (z - s.camZ)) / 1.5F);
                  this.pillarOfFire(Math.signum(x) * 2.6F, z, e * (1.0F - this.shade), i);
               }
               if (v == 1 || v == 2) {
                  this.fire(x, (v == 1 ? 56.0F : 32.0F) * U * k * 1.1F - 0.1F, z, 0.8F, 0.9F, false, 1.0F);
               }
            }
            default -> {
               this.shadow(x, z, 0.9F, 0.5F);
               if (v == 1) {
                  this.bloodTree(x, z, k, yaw, i);
               } else if (v == 0 && i % 2 == 0) {
                  this.casket(x, z, face(x, z, 0.0F, z - 2.0F), near, i, 1.0F);
               } else if (v == 3) {
                  s.draw(this.props[3], x, 0.0F, z, yaw * 3.0F, 0.25F, 0.15F, U * k, 0xF0FFFFFF, -1.0F, 0);
                  s.glow(x, 0.9F, z, 1.0F * k, 0xFF2030, 0.35F + 0.15F * sin(this.T * 2.6F + i));
               } else {
                  s.draw(this.props[v], x, 0.0F, z, yaw, U * (0.8F + 0.4F * k));
               }
               if (i % 8 == 3) {
                  this.m4.p("rod").rot(0.12F * sin(this.T * 1.4F + i), 0.3F * sin(this.T * 0.7F), 0.14F * sin(this.T * 1.1F + i));
                  float cx = x * 0.55F;
                  s.draw(this.m4, cx, 5.6F, z, 0.0F, 1.5F * U);
                  s.beam(cx, 5.5F, z, cx, 12.0F, z, 0.05F, this.a.white(), 0xFF2A2020, false);
                  s.glow(cx, 3.5F, z, 1.8F, 0xFF6A30, 0.35F);
               }
            }
         }
      }
      s.alpha = 1.0F;
   }

   private void pillars() {
      Stage s = this.s;
      for (int i = 0; i < 4; i++) {
         float x = PIL[i][0];
         float z = PIL[i][1];
         this.shadow(x, z, 1.1F, 0.7F);
         s.at(x, z);
         float q = 0.02F * this.kn * sin(this.T * 60.0F + i);
         this.fling(i + 900, 0.9F);
         float ang = face(x, z, 0.0F, 24.0F) + 3.14159F;
         float o = this.open >= 0.0F ? 1.0F : 0.0F;
         // beim Aufplatzen kippen die Säulen nach außen um
         float tip = o * Math.min(1.45F, this.open * this.open * 3.2F);
         s.draw(this.pillar, x, 0.0F, z, ang, -tip, q, U * 1.05F, -1, -1.0F, 0);
         float ty = 46.0F * U * 1.05F;
         if (tip < 0.5F) {
            float h = 0.8F + 0.5F * this.sp + 0.9F * this.kn;
            if (this.kind == 5 || this.kind == 1) {
               s.glow(x, ty + 0.4F, z, 1.2F, this.kind == 5 ? 0xFF1830 : 0xFF5030, 0.5F);
            }
            this.fire(x, ty - 0.1F, z, 0.75F, h, this.kind == 0 || this.kind == 2 || this.kind == 3, 1.0F - tip * 2.0F);
            for (int k = 0; k < 5; k++) {
               float u = (this.T * 0.9F + rnd(i * 9 + k)) % 1.0F;
               float w = 0.07F * (1.0F - u);
               s.cube(x + 0.3F * sin(this.T * 3.0F + k * 2), ty + u * 1.9F, z + 0.3F * cos(this.T * 2.6F + k * 3), w, w, w, u * 4.0F, u * 6.0F, 0.0F, this.a.white(), this.a.white(), Stage.col(this.kind == 0 || this.kind == 2 ? 0x80F8FF : (this.kind == 3 ? 0xE08CFF : 0xFFC050), 1.0F - u), true);
            }
         }
      }
   }

   /** Bodenblöcke, die sich beim Aufladen aus dem Ring lösen, kreisen und beim Aufplatzen wegfliegen. */
   private void chunks() {
      if (this.S < 0.3F) {
         return;
      }
      Stage s = this.s;
      float lift = this.open >= 0.0F ? 1.0F : c01(this.charge * 1.3F + this.sp * 0.35F);
      for (int i = 0; i < 18; i++) {
         float l = out(lift * 1.6F - i * 0.04F);
         double an = i * Math.PI * 2.0 / 18.0 + (rnd(i + 30) - 0.5F) * 0.3F + this.charge * this.charge * 2.4F + this.T * 0.1F * l;
         this.fling(i * 3 + 40, 1.5F);
         float R = 2.75F + 1.5F * rnd(i + 60) + this.FX;
         float w = 0.28F + 0.34F * rnd(i + 80);
         float x = cos(an) * R;
         float z = 24.0F + sin(an) * R;
         w *= 1.0F - 0.45F * smooth((s.depth(0.0F, 24.0F) - s.depth(x, z) - 0.5F) / 2.0F);
         this.clear(x, z, 1.5F * l);
         x = this.CX;
         z = this.CZ;
         float y = -w * 0.35F + l * (0.5F + 2.2F * rnd(i + 90)) + 0.12F * l * sin(this.T * 2.0F + i) + this.kn * 0.25F * l + this.FY;
         if (y < -w) {
            continue;
         }
         s.at(x, z);
         float r = l * (0.6F + this.T * (0.5F + rnd(i + 70)) * (0.5F + this.charge * 2.5F)) + this.FR;
         s.cube(x, y, z, w, w, w, r, r * 0.7F + i, r * 0.4F, this.chunk, this.chunk, -1, this.kind == 4);
         if (l > 0.2F && this.open < 0.0F) {
            this.shadow(x, z, w * 1.1F, 0.4F);
            for (int k = 0; k < 2; k++) {
               float u = (this.T * 1.3F + rnd(i * 4 + k)) % 1.0F;
               float b = w * 0.16F;
               s.cube(x + (rnd(i * 5 + k) - 0.5F) * w, y - w * 0.4F - u * u * 1.2F, z, b, b, b, u * 5.0F, i, u * 3.0F, this.bit(this.chunk, k + i), this.bit(this.chunk, i), -1, false);
            }
         }
      }
   }

   // ---------------------------------------------------------------- Aufdecken

   /**
    * 3D-Explosion hinter dem Item: was in der Szene lebt, fliegt am Betrachter vorbei. t = Sekunden seit dem Aufdecken,
    * (mx, my) = Bildschirmmitte des Items, h = Bildhöhe.
    */
   void burstBuild(float t, float mx, float my, float h) {
      Stage s = this.s;
      s.begin();
      s.camX = 0.0F;
      s.camY = 0.0F;
      s.camZ = 0.0F;
      s.cosY = 1.0F;
      s.sinY = 0.0F;
      s.cxS = mx;
      s.horS = my;
      s.fS = h * 0.95F;
      s.light(0.0F, 0.0F, 7.0F, this.golden ? 0xFFD24A : this.glow, 2.2F * Math.max(0.2F, 1.0F - t * 0.5F), 5.0F);
      int[] dust = this.chunk;
      int n = 46;
      for (int i = 0; i < n; i++) {
         float a0 = rnd(i + 1500) * 6.283F;
         float v = 1.6F + 3.4F * rnd(i + 1520);
         float q = out(t * 0.8F) * 1.5F + t * 0.35F;
         float x = cos(a0) * v * q;
         float y = sin(a0) * v * q * 0.75F + 100.0F - 0.55F * t * t;
         float z = 9.5F - (2.2F + 3.4F * rnd(i + 1540)) * q;
         if (z < 1.2F) {
            continue;
         }
         // der Boden liegt in der Bühne bei y = 0 und würde schneiden: deshalb alles um 100 angehoben
         s.camY = 100.0F;
         s.alpha = c01((2.0F - t) * 2.0F) * c01((z - 1.2F) * 1.2F);
         s.at(x, z);
         float spin = t * (2.0F + 4.0F * rnd(i + 1560)) * (i % 2 == 0 ? 1.0F : -1.0F) + i;
         if (i % 3 != 0) {
            float w = 0.14F + 0.22F * rnd(i + 1580);
            s.cube(x, y, z, w, w, w, spin, spin * 0.7F, i, i % 6 == 1 ? this.bit(dust, i) : dust, dust, -1, this.kind == 4);
            continue;
         }
         switch (this.kind) {
            case 0 -> {
               Stage.Model m = i % 4 == 0 ? this.m2 : (i % 4 == 1 ? this.m4 : this.m1);
               if (m == this.m2) {
                  m.rot("armR", 1.5F + sin(spin), 0.0F, 0.3F);
                  m.rot("armL", 1.5F - sin(spin), 0.0F, -0.3F);
                  m.rot("legR", sin(spin * 2.0F), 0.0F, 0.0F);
                  m.rot("legL", -sin(spin * 2.0F), 0.0F, 0.0F);
               } else {
                  StageModels.armPose(m, this.T * 2.0F + i, 0.2F, 0.0F, 0.5F + 0.5F * sin(this.T * 9.0F + i), 1.2F);
               }
               s.draw(m, x, y, z, spin * 0.6F, spin * 0.8F, spin * 0.5F, U * 0.8F, -1, -1.0F, 0);
            }
            case 1 -> {
               this.legs(this.m1, this.T * 18.0F + i, 0.5F);
               s.draw(this.m1, x, y, z, (float)Math.atan2(-x, z) * 0.6F, 0.5F * sin(spin), spin * 0.35F, U * 0.8F, -1, -1.0F, 0);
            }
            case 2 -> {
               if (i % 2 == 0) {
                  this.run(i % 4 == 0 ? this.m1 : this.m5, this.T * 15.0F + i, 1.0F);
                  s.draw(i % 4 == 0 ? this.m1 : this.m5, x, y, z, x < 0.0F ? 1.1F : -1.1F, 0.3F, 0.0F, U * 0.85F, -1, -1.0F, 0);
               } else {
                  s.draw(this.m3, x, y, z, 0.0F, 0.0F, a0 - 1.5708F, U * 0.8F, -1, -1.0F, 0);
               }
            }
            case 3 -> {
               if (i % 2 == 0) {
                  s.draw(this.m3, x, y, z, 0.5F * sin(spin), 0.3F * sin(spin * 0.7F), 0.0F, U * 1.1F, -1, -1.0F, 0);
               } else {
                  this.crystal(x, y, z, U * 0.8F, i);
               }
            }
            case 4 -> {
               if (i % 2 == 0) {
                  StageModels.blazePose(this.m1, this.T * 30.0F + i, 1.1F);
                  s.draw(this.m1, x, y - 1.0F, z, 0.4F * sin(spin), 0.0F, 0.0F, U * 0.7F, -1, -1.0F, 0);
               }
               s.glow(x, y, z, 1.0F, 0xFF8020, 0.5F);
               this.fire(x, y - 0.5F, z, 0.7F, 0.8F, false, 0.9F);
            }
            default -> {
               StageModels.batPose(this.m1, this.T * 1.4F + i);
               s.draw(this.m1, x, y, z, 0.4F * sin(spin), 0.4F, 0.4F * sin(spin * 0.8F), U * 1.3F, -1, -1.0F, 0);
            }
         }
      }
      s.alpha = 1.0F;
   }

   // ---------------------------------------------------------------- Boss

   private void bossDraw() {
      if (this.S < 0.0F || this.open > 1.7F) {
         return;
      }
      Stage s = this.s;
      float t = this.S;
      float rise = out(t / 1.5F);
      float H = HEIGHT[this.kind] * (this.golden ? 0.94F : 1.0F);
      float k = H / (this.kind == 0 || this.kind == 5 ? 32.0F : this.boss.height);
      float y = -H * 1.05F * (1.0F - rise);
      float yaw = 0.1F * sin(t * 0.6F);
      float pitch = 0.0F;
      float br = sin(t * 2.2F);
      float rage = Math.min(1.0F, this.kn);
      float ch = this.charge;
      float z = this.kind == 3 ? 27.4F : 29.0F;
      float quake = ch * ch * 0.05F * sin(this.T * 70.0F) + rage * 0.05F * sin(this.T * 55.0F);
      Stage.Model m = this.boss;
      switch (this.kind) {
         case 0 -> {
            // stampft, holt mit der Sense aus und schlägt im Takt zu
            float w = sin(t * 2.4F);
            m.p("body").oy = 0.3F * br;
            m.rot("body", -0.12F - 0.12F * ch + 0.1F * rage, 0.12F * w, 0.04F * w);
            m.rot("head", 0.08F + 0.35F * ch + 0.3F * rage, 0.35F * sin(t * 0.9F), 0.12F * sin(t * 1.4F) + ch * 0.2F * sin(this.T * 33.0F));
            m.rot("armR", 1.25F + 0.45F * w + 0.7F * ch - 1.1F * rage, 0.1F, 0.2F);
            m.rot("armL", 1.2F - 0.3F * w + 1.1F * ch, 0.0F, -0.12F - 0.4F * ch);
            m.rot("legR", 0.25F * w, 0.0F, 0.06F);
            m.rot("legL", -0.25F * w, 0.0F, -0.06F);
         }
         case 1 -> {
            // bäumt sich auf, Vorderbeine schlagen
            float up = 0.16F + 0.5F * ch + 0.45F * rage;
            pitch = up * 0.28F;
            y += 0.5F * up + 0.08F * br;
            this.legs(m, t * (1.6F + 2.0F * ch), 0.12F + 0.1F * ch);
            for (int i = 2; i < 4; i++) {
               float lift = (0.7F + 0.6F * ch) * Math.max(0.0F, sin(t * 4.2F + i * 1.9F)) + 0.7F * rage;
               m.p("r" + i).rz -= lift;
               m.p("l" + i).rz += i == 2 ? 0.7F * lift : lift;
            }
            m.rot("head", 0.18F * br - 0.2F * rage, 0.3F * sin(t * 1.1F), 0.1F * sin(t * 2.7F));
            m.rot("abd", 0.22F + 0.1F * br + 0.3F * ch, 0.1F * sin(t * 1.9F), 0.0F);
            m.p("abd").sc = 1.0F + 0.04F * br + 0.08F * rage;
         }
         case 2 -> {
            float howl = Math.max(smooth(t / 1.2F) * (1.0F - smooth((t - 2.4F) / 0.8F)), smooth(ch * 1.4F));
            y += 0.03F * br;
            m.rot("head", 0.95F * howl - 0.38F - 0.25F * rage + 0.08F * br, 0.28F * sin(t * 0.8F) * (1.0F - howl), 0.1F * sin(t * 1.7F));
            m.rot("snout", -0.16F * howl, 0.0F, 0.0F);
            m.rot("tail", -1.5F + 0.15F * br, 0.5F * sin(t * 5.0F), 0.0F);
            m.p("mane").sc = 1.0F + 0.03F * br + 0.1F * rage;
            float paw = Math.max(0.0F, sin(t * 2.1F)) * (1.0F - howl);
            m.rot("legFR", 0.9F * paw + 0.6F * rage, 0.0F, 0.0F);
            m.rot("legFL", -0.1F, 0.0F, 0.0F);
            m.rot("legBR", -0.12F, 0.0F, 0.0F);
            m.rot("legBL", 0.1F, 0.0F, 0.0F);
            yaw += 0.35F;
            this.breath(0.0F + 1.2F, y + H * 0.72F, 27.0F, howl);
         }
         case 3 -> {
            // öffnet das Maul, hält das Beacon und teleportiert bei jedem Schlag
            float sw = sin(t * 1.7F);
            m.rot("body", -0.04F, 0.05F * sw, 0.0F);
            m.rot("legR", 0.14F * sw, 0.0F, 0.02F);
            m.rot("legL", -0.14F * sw, 0.0F, -0.02F);
            float lift = 0.72F + 0.1F * br + 0.35F * ch;
            m.rot("armR", lift, 0.0F, 0.16F);
            m.rot("armL", lift, 0.0F, -0.16F);
            float scream = 0.35F + 0.35F * br + 0.8F * ch + rage;
            m.p("head").oy = 2.6F * Math.min(1.4F, scream);
            m.rot("head", 0.12F * sin(t * 1.5F), 0.25F * sin(t * 0.7F), ch * 0.12F * sin(this.T * 47.0F));
            m.off("hold", 0.0F, 10.0F - 27.0F * cos(lift) - 22.0F, -27.0F * sin(lift) + 5.0F);
            m.rot("hold", 0.0F, t * 1.6F, 0.0F);
            quake += rage * 0.25F * (rnd((int)(this.T * 30.0F)) - 0.5F);
            float[] hp = {0.0F, y + (37.0F - 27.0F * cos(lift)) * k, z + (5.0F - 27.0F * sin(lift)) * k};
            s.at(0.0F, z - 1.0F);
            s.glow(hp[0], hp[1], hp[2], 1.6F, 0x9CF4FF, this.open >= 0.0F ? 0.0F : 0.35F + 0.4F * ch);
            if (rise > 0.95F && rage > 0.15F && this.open < 0.0F) {
               s.beam(0.0F, hp[1], hp[2], 0.0F, 16.0F, hp[2], 0.5F * rage, this.a.white(), Stage.col(0xE070FF, 0.35F + 0.3F * ch), true);
               s.beam(0.0F, hp[1], hp[2], 0.0F, 16.0F, hp[2], 0.2F * rage, this.a.white(), 0xC0FFFFFF, true);
            }
         }
         case 4 -> {
            y += 0.35F + 0.18F * sin(t * 2.0F);
            StageModels.blazePose(m, t * 20.0F * (1.0F + 1.6F * ch), 1.15F + 0.35F * ch + 0.5F * rage);
            m.rot("head", 0.1F * br - 0.15F * rage, 0.35F * sin(t * 0.9F), 0.0F);
         }
         default -> {
            // schwebt mit ausgebreiteten Armen, hebt sie beim Aufladen zum Kristall
            y += (0.55F + 0.15F * sin(t * 1.6F)) * rise;
            m.rot("body", -0.05F, 0.08F * sin(t * 0.9F), 0.0F);
            m.rot("head", 0.12F * br + 0.25F * ch, 0.25F * sin(t * 0.8F), 0.08F * sin(t * 1.3F));
            m.rot("armR", 0.5F + 1.6F * ch + 0.5F * rage, 0.0F, -0.75F + 0.12F * br - 0.3F * rage);
            m.rot("armL", 0.5F + 1.6F * ch + 0.5F * rage, 0.0F, 0.75F - 0.12F * br + 0.3F * rage);
            m.rot("legR", -0.2F + 0.06F * br, 0.0F, 0.03F);
            m.rot("legL", 0.08F - 0.06F * br, 0.0F, -0.03F);
         }
      }
      if (this.open < 0.0F) {
         this.shadow(0.0F, z, H * 0.5F, 0.8F * rise);
      }
      s.at(0.0F, z);
      s.alpha = this.open < 0.0F ? 1.0F : 1.0F - c01((this.open - 0.7F) / 0.8F);
      s.draw(m, quake, y, z, yaw, pitch, 0.0F, k, -1, this.open, this.kind * 131);
      if (this.open < 0.0F) {
         this.eyes(m, k);
         if (this.kind == 5) {
            this.cape(m, t, k);
         }
         if (this.kind == 4) {
            this.fire(quake, y - 0.2F, z, 2.0F, 1.6F + ch, false, 0.9F * rise);
         }
      }
      s.alpha = 1.0F;
      if (rise < 1.0F) {
         // Erde, Schnee, Steine spritzen, während er sich hocharbeitet
         for (int i = 0; i < 4; i++) {
            this.burst(1.4F * cos(i * 1.6F), 28.4F + 0.6F * sin(i * 1.6F), 16, t - i * 0.18F, 1.9F, this.chunk, i + 70);
         }
      }
   }

   private void eyes(Stage.Model m, float k) {
      float[][] e = switch (this.kind) {
         case 0 -> new float[][]{{-2.0F, 3.5F, -5.0F}, {2.0F, 3.5F, -5.0F}};
         case 1 -> new float[][]{{-2.0F, 1.0F, -8.6F}, {2.0F, 1.0F, -8.6F}};
         case 2 -> new float[][]{{-1.5F, 0.5F, -2.6F}, {1.5F, 0.5F, -2.6F}};
         case 3 -> new float[][]{{-2.5F, 3.6F, -4.8F}, {2.5F, 3.6F, -4.8F}};
         case 4 -> new float[][]{{-1.5F, 0.0F, -4.8F}, {1.5F, 0.0F, -4.8F}};
         default -> new float[][]{{-2.0F, 3.5F, -5.0F}, {2.0F, 3.5F, -5.0F}};
      };
      int[] c = {0x9CFFE0, 0xFF2020, 0xFF2818, 0xF070FF, 0xFFF0A0, 0xFF2038};
      for (float[] q : e) {
         float[] w = this.s.point(m, "head", q[0], q[1], q[2]);
         this.s.glow(w[0], w[1], w[2] - 0.05F, k * (1.8F + 2.2F * this.kn + 1.2F * this.charge), c[this.kind], 0.5F + 0.4F * Math.min(1.0F, this.kn));
      }
   }

   /** Umhang aus Stoffbahnen, weht hinter dem Vampir. */
   private void cape(Stage.Model m, float t, float k) {
      int[] w = this.a.block("red_wool");
      int[] b = this.a.block("black_wool");
      Stage s = this.s;
      float[] l0 = s.point(m, "body", -4.5F, 11.8F, 2.6F);
      float[] r0 = s.point(m, "body", 4.5F, 11.8F, 2.6F);
      int n = 7;
      float spread = 1.0F + 0.8F * this.charge;
      s.key(s.depth(0.0F, 29.0F) + 0.6F);
      for (int c = 0; c < 6; c++) {
         for (int j = 0; j < n; j++) {
            float[] q = new float[12];
            for (int e = 0; e < 4; e++) {
               float f = (c + (e < 2 ? 0 : 1)) / 6.0F;
               float g = (j + (e == 0 || e == 3 ? 0 : 1)) / (float)n;
               float x = l0[0] + (r0[0] - l0[0]) * f;
               float off = (f - 0.5F) * g * 2.6F * spread;
               q[e * 3] = x + off;
               q[e * 3 + 1] = l0[1] - g * 21.0F * k * (1.0F - 0.15F * this.charge) + Math.abs(f - 0.5F) * g * 1.2F * this.charge * 2.0F;
               q[e * 3 + 2] = l0[2] + g * (0.5F + 0.6F * this.charge) + 0.28F * g * sin(t * 3.2F + f * 5.0F - g * 4.0F);
            }
            int[] tx = j == 0 || c == 0 || c == 5 ? b : w;
            s.quad(q[0], q[1], q[2], q[3], q[4], q[5], q[6], q[7], q[8], q[9], q[10], q[11], this.bit(tx, c + j), 0xFFD0B0B0, false);
         }
      }
      s.at(0.0F, 29.0F);
   }

   private void breath(float x, float y, float z, float on) {
      this.s.at(x, z);
      for (int i = 0; i < 10; i++) {
         float u = (this.T * 1.1F + rnd(i)) % 1.0F;
         this.s.glow(x - u * 0.8F + (rnd(i + 5) - 0.5F) * u, y + u * (0.5F + 2.2F * on), z - u * 1.4F, 0.25F + 0.5F * u, 0xE8F4FF, 0.35F * (1.0F - u) * (0.4F + on));
      }
   }

   // ---------------------------------------------------------------- 0 Revenant

   private void graveArm(float x, float z, float on, int seed, boolean bone) {
      if (on <= 0.01F) {
         return;
      }
      Stage.Model m = bone ? this.m4 : this.m1;
      float s = U * 1.15F;
      StageModels.armPose(m, this.T + seed, 0.35F + 0.2F * sin(this.T * 2.0F + seed), 0.5F * sin(this.T * 1.4F + seed), 0.35F + 0.35F * sin(this.T * 3.7F + seed), 1.0F);
      this.shadow(x, z, 0.5F, 0.6F * on);
      this.s.at(x, z);
      this.s.draw(m, x, -24.0F * s * (1.0F - back(on)), z, face(x, z, 0.0F, z - 3.0F), s);
      this.mound(x, z, on, seed, 0.3F);
   }

   /** Aufgeworfene Erde um etwas, das aus dem Boden kommt. */
   private void mound(float x, float z, float on, int seed, float r) {
      for (int i = 0; i < 8; i++) {
         double an = i * 0.785 + rnd(seed + i);
         float w = (0.1F + 0.12F * rnd(seed * 3 + i)) * (0.4F + 0.6F * on);
         this.s.cube(x + cos(an) * r * (0.8F + 0.5F * rnd(seed + i * 2)), w * 0.25F, z + sin(an) * r * (0.8F + 0.5F * rnd(seed + i * 2)), w, w, w, i, i * 2.0F, i * 0.7F, this.bit(this.chunk, i), this.bit(this.chunk, i + 1), -1, false);
      }
   }

   private void graveyard() {
      Stage s = this.s;
      float t = this.S;
      if (t >= 0.0F) {
         // Arme rund um den Altar: brechen nacheinander durch, greifen nach dem Kristall, schlagen im Takt
         for (int i = 0; i < 13; i++) {
            double an = i < 8 ? i * Math.PI / 4.0 + 0.39 : (i - 8) * 0.62 + 3.46;
            float R = i < 8 ? 2.25F + 0.25F * rnd(i) : 3.5F + 0.7F * rnd(i);
            float x = cos(an) * R;
            float z = 24.0F + sin(an) * R;
            if (z < 22.6F && Math.abs(x) < 1.3F) {
               x = Math.signum(x + 0.01F) * (1.5F + 0.4F * rnd(i + 9));
            }
            this.clear(x, z, i < 8 ? 1.9F : 2.6F);
            x = this.CX;
            z = this.CZ;
            float age = t - 0.25F - i * 0.13F;
            if (age <= 0.0F) {
               continue;
            }
            float e = back(age / 0.55F);
            this.burst(x, z, 14, age, 1.15F, this.chunk, i);
            this.fling(i + 300, 1.1F);
            float size = U * (i < 8 ? 1.05F + 0.3F * rnd(i + 3) : 1.12F + 0.22F * rnd(i + 3));
            Stage.Model m = i % 5 == 3 ? this.m4 : this.m1;
            float hit = this.kn;
            float bend = 0.1F + 0.2F * sin(this.T * 2.2F + i) + 0.55F * this.charge + 0.5F * hit;
            float curl = Math.max(0.5F + 0.5F * sin(this.T * 3.4F + i * 1.7F), hit) * (1.0F - 0.75F * this.charge) + this.charge * 0.25F * (0.5F + 0.5F * sin(this.T * 22.0F + i));
            StageModels.armPose(m, this.T * (1.0F + this.charge) + i, bend, 0.35F * sin(this.T * 1.6F + i * 2.0F) * (1.0F - this.charge), curl, 1.0F + this.charge);
            float dx = cos(an) * this.FX;
            float dz = sin(an) * this.FX;
            this.shadow(x, z, 0.55F, 0.7F);
            s.at(x, z);
            float shake = this.charge * 0.05F * sin(this.T * 50.0F + i * 3);
            s.draw(m, x + dx + shake, -24.0F * size * (1.0F - e) + this.FY + 0.18F * this.charge, z + dz, face(x, z, 0.0F, 24.0F), this.FR * 0.6F, this.FR, size, -1, -1.0F, 0);
            this.mound(x, z, Math.min(1.0F, age * 2.0F), i + 40, 0.34F);
         }
         // Zombies graben sich aus und schleppen sich zum Altar
         float[][] zp = {{-4.3F, 21.3F}, {4.5F, 21.2F}, {-5.6F, 25.2F}, {5.8F, 25.0F}, {-2.7F, 27.4F}, {2.8F, 27.6F}};
         for (int i = 0; i < zp.length; i++) {
            float age = t - 0.7F - i * 0.35F;
            if (age <= 0.0F) {
               continue;
            }
            float up = smooth(age / 2.2F);
            float walk = c01((age - 2.2F) / 5.0F) * 0.35F;
            float x = zp[i][0] * (1.0F - walk * 0.5F);
            float z = zp[i][1] + (24.0F - zp[i][1]) * walk * 0.5F;
            this.burst(zp[i][0], zp[i][1], 18, age, 1.5F, this.chunk, i + 20);
            this.burst(zp[i][0], zp[i][1], 10, age - 0.8F, 1.0F, this.chunk, i + 27);
            this.fling(i + 500, 1.2F);
            double an = Math.atan2(z - 24.0F, x);
            Stage.Model m = this.m2;
            float st = sin(this.T * 4.0F + i);
            m.rot("body", -0.35F * (1.0F - up) - 0.12F - 0.15F * this.charge, 0.15F * st * up, 0.1F * sin(this.T * 2.0F + i));
            m.rot("head", 0.3F + 0.15F * sin(this.T * 2.6F + i), 0.3F * sin(this.T * 1.3F + i), 0.25F * sin(this.T * 1.9F + i));
            m.rot("armR", 1.5F + 0.25F * sin(this.T * 2.9F + i) + 0.6F * this.charge, 0.0F, 0.1F);
            m.rot("armL", 1.45F + 0.25F * cos(this.T * 3.1F + i) + 0.6F * this.charge, 0.0F, -0.1F);
            m.rot("legR", 0.5F * st * up, 0.0F, 0.0F);
            m.rot("legL", -0.5F * st * up, 0.0F, 0.0F);
            this.shadow(x, z, 0.7F, 0.7F);
            s.at(x, z);
            s.draw(m, x + cos(an) * this.FX, -2.15F * (1.0F - up) + this.FY, z + sin(an) * this.FX, face(x, z, 0.0F, 24.0F), this.FR * 0.4F, this.FR * 0.7F, U * 1.1F, -1, -1.0F, 0);
            if (up < 0.95F) {
               this.mound(zp[i][0], zp[i][1], 1.0F, i + 80, 0.5F);
            }
         }
         // Explosive Assault: der Boss wirft bei jedem Schlag TNT
         this.tnt(t);
      }
   }

   private void tnt(float t) {
      int[] side = this.a.block("tnt_side");
      int[] top = this.a.block("tnt_top");
      Stage s = this.s;
      for (int i = 0; i < 5; i++) {
         float per = 2.6F;
         float u = (t - 1.6F - i * per / 5.0F) / per;
         if (u < 0.0F || this.open >= 0.0F) {
            continue;
         }
         int n = (int)u;
         u -= n;
         float side1 = (n + i) % 2 == 0 ? -1.0F : 1.0F;
         float tx = side1 * (5.6F + 2.5F * rnd(n * 7 + i));
         float tz = 23.5F + 7.0F * rnd(n * 7 + i + 2);
         float f = u / 0.62F;
         if (f < 1.0F) {
            float x = side1 * 1.9F + (tx - side1 * 1.9F) * f;
            float z = 28.4F + (tz - 28.4F) * f;
            float y = 2.5F * (1.0F - f) + 4.5F * f * (1.0F - f) * 1.6F + 0.3F;
            s.at(x, z);
            boolean w = (int)(this.T * 10.0F) % 2 == 0;
            s.cube(x, y, z, 0.62F, 0.62F, 0.62F, f * 7.0F, f * 5.0F, 0.0F, side, top, -1, w);
            if (w) {
               s.glow(x, y, z, 0.7F, 0xFFFFFF, 0.4F);
            }
            s.glow(x, y + 0.45F, z, 0.4F, 0xFFC040, 0.8F);
         } else {
            float e = (u - 0.62F) / 0.38F;
            this.boomCloud(tx, 0.5F, tz, e, 1.5F);
         }
      }
   }

   private void boomCloud(float x, float y, float z, float e, float r) {
      Stage s = this.s;
      s.at(x, z);
      s.light(x, y + 0.5F, z, 0xFFA040, 1.6F * (1.0F - e), 2.5F);
      for (int i = 0; i < 12; i++) {
         double an = rnd(i) * 6.28;
         float d = r * out(e) * (0.3F + 0.8F * rnd(i + 20));
         float w = r * 0.5F * (1.0F - e) * (0.5F + rnd(i + 40));
         int c = Stage.mix(0xFFFFF0B0, 0xFF5A3020, e * 1.4F - 0.3F * rnd(i));
         s.cube(x + cos(an) * d, y + d * (rnd(i + 60) - 0.1F), z + sin(an) * d, w, w, w, i + e * 3.0F, i * 2 + e * 2.0F, 0.0F, this.a.white(), this.a.white(), Stage.col(c, 1.0F - e * e), true);
      }
      s.glow(x, y, z, r * 2.2F, 0xFFB050, 0.8F * (1.0F - e));
      this.burst(x, z, 12, e * 1.0F, 2.0F, this.chunk, (int)(x * 13.0F));
   }

   // ---------------------------------------------------------------- 1 Tarantula

   /** Gangart: gegenüberliegende Beine im Wechsel, wie im Spiel, nur kräftiger. */
   private void legs(Stage.Model m, float walk, float amp) {
      float[] yaw = {0.785F, 0.3927F, -0.3927F, -0.785F};
      float[] roll = {0.785F, 0.58F, 0.58F, 0.785F};
      for (int i = 0; i < 4; i++) {
         float ph = new float[]{0.0F, 3.1416F, 1.5708F, 4.712F}[i];
         float sw = cos(walk * 2.0F + ph) * 0.4F * amp * 2.0F;
         float up = Math.abs(sin(walk + ph)) * 0.45F * amp * 2.0F;
         m.rot("r" + i, 0.0F, yaw[i] + sw, roll[i] - up);
         m.rot("l" + i, 0.0F, -yaw[i] + sw, -roll[i] + up);
      }
   }

   private void web(float x, float y, float z, float w, float yaw) {
      float dx = cos(yaw) * w / 2.0F;
      float dz = -sin(yaw) * w / 2.0F;
      this.s.quad(x - dx, y + w / 2, z - dz, x - dx, y - w / 2, z - dz, x + dx, y - w / 2, z + dz, x + dx, y + w / 2, z + dz, this.a.block("cobweb"), 0xA0FFFFFF, false);
   }

   private void cocoon(float x, float y, float z, float s, int i) {
      float w = 0.16F * sin(this.T * 1.5F + i) + (Math.sin(this.T * 0.9F + i * 2.0F) > 0.6 ? 0.14F * sin(this.T * 27.0F) : 0.0F);
      this.s.at(x, z);
      this.s.beam(x, y, z, x, 12.0F, z, 0.04F, this.a.white(), 0xB0E8E8E8, false);
      this.m2.p("a").rot(0.08F * sin(this.T * 1.1F + i), this.T * 0.3F + i, w);
      this.m2.p("b").rz = w * 0.8F;
      this.s.draw(this.m2, x, y, z, 0.0F, s);
   }

   private void egg(float x, float z, float k, int seed, float burst) {
      float p = 1.0F + 0.06F * sin(this.T * 5.0F + seed) + burst * 0.08F * sin(this.T * 24.0F + seed);
      this.m3.p("o").sc = p;
      this.m3.rot("o", 0.05F * sin(this.T * 9.0F + seed) * burst, seed, 0.06F * sin(this.T * 11.0F) * burst);
      this.s.at(x, z);
      this.s.draw(this.m3, x, 0.0F, z, 0.0F, U * k);
      this.s.glow(x, 0.45F, z, 0.8F * k, 0xFF3020, 0.18F + 0.2F * burst * (0.5F + 0.5F * sin(this.T * 8.0F)));
   }

   private void crawler(float x, float y, float z, float yaw, float s, float walk, int tint) {
      this.legs(this.m1, walk, 0.32F);
      this.m1.rot("head", 0.1F * sin(walk), 0.2F * sin(walk * 0.3F), 0.0F);
      this.s.at(x, z);
      this.s.draw(this.m1, x, y, z, yaw, 0.0F, 0.0F, s, tint, -1.0F, 0);
   }

   private void den() {
      Stage s = this.s;
      float t = this.S;
      // Spinnen laufen neben der Kamera her, bis der Boss kommt
      for (int i = 0; i < 6; i++) {
         float z = s.camZ + 4.5F + i * 1.7F + 0.8F * sin(this.T * 0.9F + i);
         float x = (i % 2 == 0 ? -1.0F : 1.0F) * (2.1F + 0.9F * rnd(i));
         if (z < 20.5F) {
            this.shadow(x, z, 0.6F, 0.6F);
            this.crawler(x, 0.0F, z, 3.1416F + 0.25F * sin(this.T * 1.7F + i), U * 0.75F, this.T * 13.0F + i, -1);
         }
      }
      if (t < 0.0F) {
         return;
      }
      // 3D-Radnetz hinter dem Boss und Fäden zu den Säulen
      float grow = out(t / 1.4F);
      int[] w = this.a.white();
      s.key(s.depth(0.0F, 31.5F));
      float shake = 0.12F * this.kn * sin(this.T * 50.0F);
      int n = 14;
      for (int i = 0; i < n; i++) {
         double a0 = i * Math.PI * 2 / n;
         double a1 = (i + 1) * Math.PI * 2 / n;
         s.beam(0.0F, 4.2F, 31.4F, cos(a0) * 9.5F * grow, 4.2F + sin(a0) * 7.0F * grow + shake, 31.4F - 1.2F * grow, 0.05F, w, 0x90F0F0F0, false);
         for (int r = 1; r < 9; r++) {
            float f = r / 9.0F;
            if (grow > f) {
               float g = f * 0.95F;
               s.beam(cos(a0) * 9.5F * f, 4.2F + sin(a0) * 7.0F * f + shake, 31.4F - 1.2F * f, cos(a1) * 9.5F * g, 4.2F + sin(a1) * 7.0F * g, 31.4F - 1.2F * f, 0.035F, w, 0x78F0F0F0, false);
            }
         }
      }
      for (int i = 0; i < 4; i++) {
         for (int k = 0; k < 3; k++) {
            float y = 0.6F + k * 1.1F;
            s.at(PIL[i][0] * 0.6F, (PIL[i][1] + 24.0F) / 2.0F);
            s.beam(PIL[i][0], y + 0.4F, PIL[i][1], PIL[i][0] + (0.9F * Math.signum(PIL[i][0]) - PIL[i][0]) * grow, 0.5F + 0.2F * k + (y - 0.1F) * (1.0F - grow), 24.0F + (PIL[i][1] - 24.0F) * (1.0F - grow), 0.04F, w, 0xA0F0F0F0, false);
         }
      }
      for (int i = 0; i < 9; i++) {
         double an = i * 0.7 + 0.35;
         float R = 3.2F + 2.2F * rnd(i + 12);
         s.floor(3);
         float x = cos(an) * R;
         float z = 24.0F + sin(an) * R;
         float q = 0.9F * out(t - i * 0.15F);
         s.quad(x - q, 0.015F, z + q, x - q, 0.015F, z - q, x + q, 0.015F, z - q, x + q, 0.015F, z + q, this.a.block("cobweb"), 0x70E0E0E0, false);
      }
      // Eiersäcke im Kreis platzen nacheinander auf, heraus laufen Jungspinnen
      for (int i = 0; i < 6; i++) {
         double an = i * 1.0472 + 0.5;
         float x = cos(an) * 3.9F;
         float z = 24.0F + sin(an) * 3.5F;
         this.clear(x, z, 2.3F);
         x = this.CX;
         z = this.CZ;
         float hatch = t - 1.8F - i * 0.75F;
         float in = back(t * 1.5F - i * 0.2F);
         if (hatch < 0.0F) {
            this.shadow(x, z, 0.8F, 0.7F);
            this.egg(x, z, 1.1F * Math.max(0.0F, in), i, c01(hatch + 1.0F));
         } else {
            this.burst(x, z, 18, hatch, 1.7F, this.a.block("white_wool"), i + 50);
            for (int k = 0; k < 3; k++) {
               float go = Math.max(0.0F, hatch - k * 0.12F);
               double a2 = an + (k - 1) * 0.8 + go * (0.9 + this.charge);
               this.fling(i * 5 + k, 1.3F);
               float R = 3.7F - 1.3F * smooth(go / 2.0F) + 0.8F * sin(go * 1.3F + k) + this.FX;
               float cx = cos(a2) * R;
               float cz = 24.0F + sin(a2) * R;
               this.shadow(cx, cz, 0.4F, 0.6F);
               this.crawler(cx, this.FY, cz, (float)(-a2) + (float)Math.PI, U * 0.5F * Math.min(1.0F, go * 4.0F), this.T * 16.0F + k, -1);
            }
         }
      }
      // große Spinnen seilen sich ab und zappeln am Faden
      float[][] sp = {{-3.9F, 22.6F, 2.9F}, {4.0F, 22.8F, 3.3F}, {-5.6F, 26.0F, 3.6F}, {5.8F, 25.8F, 3.2F}, {-2.6F, 25.4F, 4.6F}};
      for (int i = 0; i < sp.length; i++) {
         float d = back((t - 0.3F - i * 0.25F) / 1.1F);
         this.fling(i + 600, 1.0F);
         float y = 10.0F + (sp[i][2] - 10.0F) * d + 0.25F * sin(this.T * 1.8F + i * 2) - 0.5F * this.kn + this.FY;
         float x = sp[i][0] + 0.2F * sin(this.T * 1.1F + i) + Math.signum(sp[i][0]) * this.FX;
         float z = sp[i][1];
         if (d <= 0.0F) {
            continue;
         }
         s.at(x, z);
         if (this.open < 0.0F) {
            s.beam(x, y + 0.3F, z, sp[i][0], 13.0F, z, 0.04F, w, 0xC0F0F0F0, false);
         }
         this.legs(this.m1, this.T * (6.0F + 8.0F * this.charge) + i, 0.5F);
         s.draw(this.m1, x, y, z, face(x, z, 0.0F, 24.0F) + 0.3F * sin(this.T + i), -0.9F + this.FR, 0.25F * sin(this.T * 1.4F + i), U * 0.85F, -1, -1.0F, 0);
      }
      // Bat Barrage beim Aufladen
      this.bats(this.m4, 12, Math.max(c01(this.charge * 2.0F), this.open >= 0.0F ? 1.0F : 0.0F), 4.4F, 3.4F);
   }

   /** Schwarm kreist um die Mitte; on blendet Anzahl und Größe ein. */
   private void bats(Stage.Model m, int n, float on, float R0, float y0) {
      for (int i = 0; i < n; i++) {
         float k = c01(on * n - i);
         if (k <= 0.0F) {
            continue;
         }
         this.fling(i * 2 + 700, 1.4F);
         float dir = i % 3 == 0 ? -1.0F : 1.0F;
         double an = i * 2.4 + dir * this.T * (1.2F + 0.8F * rnd(i) + this.charge);
         float R = R0 * (0.75F + 0.6F * rnd(i + 4)) + this.FX;
         float x = cos(an) * R;
         float z = 24.0F + sin(an) * R * 0.9F;
         float y = y0 + 1.6F * (rnd(i + 8) - 0.5F) * 2.0F + 0.4F * sin(this.T * 3.0F + i) + Math.abs(this.FY);
         this.clear(x, z, 3.4F);
         x = this.CX;
         z = this.CZ;
         k *= 1.0F - 0.45F * smooth((this.s.depth(0.0F, 24.0F) - this.s.depth(x, z) - 1.0F) / 2.5F);
         StageModels.batPose(m, this.T + i * 0.37F);
         this.s.at(x, z);
         this.s.draw(m, x, y, z, (float)(-an) + (dir > 0.0F ? (float)Math.PI : 0.0F), 0.35F, 0.25F * sin(this.T * 4.0F + i), U * 1.35F * k, -1, -1.0F, 0);
      }
   }

   // ---------------------------------------------------------------- 2 Sven

   private void run(Stage.Model m, float w, float amp) {
      m.rot("legFR", sin(w) * amp, 0.0F, 0.0F);
      m.rot("legFL", sin(w + 0.6F) * amp, 0.0F, 0.0F);
      m.rot("legBR", sin(w + 3.0F) * amp, 0.0F, 0.0F);
      m.rot("legBL", sin(w + 3.6F) * amp, 0.0F, 0.0F);
      m.rot("tail", -1.2F + 0.2F * sin(w), 0.3F * sin(w * 0.5F), 0.0F);
      m.rot("snout", -0.1F, 0.0F, 0.0F);
   }

   private void pack() {
      Stage s = this.s;
      float t = this.S;
      Stage.Model[] fur = {this.m1, this.m2, this.m5};
      // das Rudel rennt neben der Kamera durch den Wald zur Lichtung
      for (int i = 0; i < 8; i++) {
         float from = s.camZ + 3.6F + i * 1.25F + 0.5F * sin(this.T * 1.3F + i);
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         double an = i * Math.PI / 4.0 + this.T * (0.75F + 1.0F * this.charge);
         float howl = smooth(this.charge * 2.0F - 0.2F) * (i % 2 == 0 ? 1.0F : 0.0F);
         float join = smooth((t + 0.2F) / 1.3F);
         if (howl > 0.0F) {
            an = i * Math.PI / 4.0 + this.T * 0.75F * (1.0F - howl) + howl * 0.4;
         }
         this.fling(i + 800, 1.1F);
         float R = 4.3F - 0.7F * this.charge + 0.5F * rnd(i) + this.FX;
         float rx = side * (2.0F + 1.1F * rnd(i + 7));
         float x = rx + (cos(an) * R - rx) * join;
         float z = from + (24.0F + sin(an) * R - from) * join;
         float yaw = join < 0.5F ? (float)Math.PI : (float)(-an) + (float)Math.PI;
         if (howl > 0.5F) {
            yaw = face(x, z, 0.0F, 24.0F);
         }
         if (z - s.camZ < 1.6F) {
            continue;
         }
         Stage.Model m = fur[i % 3];
         float w = this.T * 14.0F + i * 1.3F;
         this.run(m, w, 0.95F * (1.0F - howl));
         m.rot("head", -0.1F + 0.15F * sin(w) + howl * (1.1F + 0.1F * sin(this.T * 9.0F)), 0.0F, 0.0F);
         this.shadow(x, z, 0.6F, 0.55F);
         s.at(x, z);
         float hop = 0.16F * Math.abs(sin(w * 0.5F)) * (1.0F - howl);
         s.draw(m, x, hop + this.FY, z, yaw, 0.09F * sin(w) * (1.0F - howl) + this.FR, 0.0F, U * 1.12F, -1, -1.0F, 0);
         if (howl < 0.5F) {
            for (int k = 0; k < 3; k++) {
               float u = (this.T * 2.4F + rnd(i * 3 + k)) % 1.0F;
               float b = 0.11F * (1.0F - u);
               s.cube(x + (rnd(i + k * 5) - 0.5F) * 0.6F, 0.05F + 0.8F * u * (1.0F - u), z + (rnd(i * 2 + k) - 0.5F) * 0.6F, b, b, b, u * 4.0F, u * 3.0F, 0.0F, this.floor[0], this.floor[0], -1, false);
            }
         } else {
            this.breath(x * 0.95F, 1.3F, z, 0.8F);
         }
      }
      if (t < 0.0F) {
         return;
      }
      // Eisdornen brechen bei jedem Schlag im Ring hervor
      for (int i = 0; i < 16; i++) {
         double an = i * Math.PI / 8.0 + 0.2;
         float R = i % 2 == 0 ? 2.9F : 5.4F;
         float x = cos(an) * R;
         float z = 24.0F + sin(an) * R;
         if (z < 22.0F && Math.abs(x) < 1.6F) {
            continue;
         }
         this.clear(x, z, 1.9F);
         x = this.CX;
         z = this.CZ;
         float age = t - 0.4F - i * 0.07F;
         float e = back(age / 0.35F) * (i % 2 == 0 ? 0.55F + 0.5F * Math.max(this.charge, 0.7F * this.kn) : 0.9F + 0.5F * this.charge);
         if (age <= 0.0F) {
            continue;
         }
         this.burst(x, z, 8, age, 1.1F, this.floor[0], i + 30);
         this.shadow(x, z, 0.6F, 0.45F);
         this.fling(i + 850, 1.4F);
         s.at(x, z);
         float H = U * (0.9F + 0.4F * rnd(i));
         float y = -42.0F * H * (1.0F - Math.min(1.15F, e));
         s.draw(this.m3, x + cos(an) * this.FX, y + this.FY, z + sin(an) * this.FX, (float)(-an) + 1.5708F, 0.4F + this.FR, 0.0F, H, 0xE8FFFFFF, -1.0F, 0);
         s.glow(x, 0.5F, z, 0.7F, 0x80E0FF, 0.25F * c01(age));
      }
      // Schneewirbel zieht sich beim Aufladen zusammen
      for (int i = 0; i < 70; i++) {
         float u = (this.T * 0.35F + rnd(i + 5)) % 1.0F;
         double an = rnd(i) * 6.28 + u * (5.0F + 7.0F * this.charge);
         float R = (1.2F + 3.8F * (1.0F - u * 0.7F)) * (1.0F - 0.35F * this.charge);
         float x = cos(an) * R;
         float z = 24.0F + sin(an) * R;
         float w = 0.05F + 0.06F * rnd(i + 9);
         s.at(x, z);
         s.cube(x, u * 5.5F, z, w, w, w, u * 9.0F, u * 7.0F, 0.0F, this.a.white(), this.a.white(), Stage.col(0xF4FAFF, (0.35F + 0.6F * this.sp) * (1.0F - u * 0.5F)), false);
      }
   }

   // ---------------------------------------------------------------- 3 Voidgloom

   private void spire(int i, float x, float z, float k) {
      Stage s = this.s;
      int v = this.pv[i];
      this.shadow(x, z, 1.3F, 0.5F);
      s.at(x, z);
      if (v == 3) {
         // Chorus-artiger Stachel und schwebender Endstein
         int[] c = this.a.block("chorus_plant");
         int[] f = this.a.block("chorus_flower");
         float y = 0.0F;
         float cx = x;
         for (int j = 0; j < 4; j++) {
            float w = 0.55F;
            s.cube(cx, y + 0.35F, z, w, 0.75F, w, 0.0F, 0.0F, 0.0F, c, c, -1, false);
            y += 0.7F;
            if (j == 1) {
               cx += 0.5F * (i % 2 == 0 ? 1.0F : -1.0F);
            }
         }
         s.cube(cx, y + 0.35F, z, 0.8F, 0.8F, 0.8F, 0.0F, 0.0F, 0.0F, f, f, -1, false);
      } else {
         int[] o = this.a.block("obsidian");
         int[] cr = this.a.block("crying_obsidian");
         int n = 4 + (int)(k * 4.0F);
         float w = 1.2F + 0.5F * rnd(i + 3);
         for (int j = 0; j < n; j++) {
            s.cube(x, j + 0.5F, z, w, 1.0F, w, 0.0F, 0.2F * i, 0.0F, rnd(i * 9 + j) < 0.3F ? cr : o, o, -1, false);
         }
         if (i % 3 == 0 || k > 1.1F) {
            float cy = n + 0.9F + 0.18F * sin(this.T * 2.0F + i);
            this.crystal(x, cy, z, U * 1.1F, i);
            if (this.S > 0.0F && this.open < 0.0F && z > 18.0F && z < 34.0F) {
               float on = c01(this.S * 1.4F - (i % 9) * 0.25F);
               float ex = x * (1.0F - on);
               float ey = cy + (2.2F - cy) * on;
               float ez = z + (24.0F - z) * on;
               s.key(Math.min(s.depth(x, z), s.depth(0.0F, 24.0F)) + 0.01F);
               s.beam(x, cy, z, ex, ey, ez, 0.09F + 0.08F * this.kn, this.a.white(), Stage.col(0xE070FF, 0.4F), true);
               s.beam(x, cy, z, ex, ey, ez, 0.03F, this.a.white(), 0xE0FFE8FF, true);
            }
         }
      }
      if (i % 4 == 2) {
         // schwebende Inseln
         float ix = x * 1.3F;
         float y = 4.5F + 3.5F * rnd(i + 40) + 0.3F * sin(this.T * 0.8F + i);
         s.at(ix, z);
         for (int j = 0; j < 4; j++) {
            float w = 2.2F - j * 0.5F;
            s.cube(ix + 0.2F * j, y - j * 0.6F, z, w, 0.62F, w * 0.9F, 0.0F, i + this.T * 0.05F, 0.0F, this.floor[0], this.floor[0], -1, false);
         }
      }
   }

   private void crystal(float x, float y, float z, float k, int i) {
      Stage s = this.s;
      float r = this.T * 1.6F + i;
      this.m2.rot("g1", 0.9F, r, 0.6F);
      this.m2.rot("g2", 0.6F, -r * 1.3F, 0.9F);
      this.m2.rot("core", 0.8F, r * 1.7F, 0.5F);
      s.draw(this.m2, x, y, z, 0.0F, k);
      s.glow(x, y, z, 14.0F * k, 0xF070FF, 0.4F);
   }

   /** Teleport-Funken (Portal-Partikel). */
   private void portal(float x, float y, float z, float h, float on, int seed, int n) {
      for (int i = 0; i < n; i++) {
         float u = (this.T * 1.2F + rnd(seed * 11 + i)) % 1.0F;
         double an = rnd(seed * 7 + i) * 6.28 + u * 3.0F;
         float R = 0.9F * (1.0F - u) + 0.1F;
         float w = 0.07F * (0.4F + u);
         this.s.cube(x + cos(an) * R, y + h * rnd(seed * 5 + i * 3), z + sin(an) * R, w, w, w, 0.0F, (float)an, 0.0F, this.a.white(), this.a.white(), Stage.col(Stage.mix(0xFF8020C0, 0xFFF0A0FF, rnd(i)), on * u), true);
      }
   }

   private void end() {
      Stage s = this.s;
      float t = this.S;
      int[] w = this.a.white();
      // Endermen: stehen Spalier, starren, teleportieren im Takt weiter; später im Kreis um den Altar
      for (int i = 0; i < 9; i++) {
         float per = 1.5F + 0.5F * rnd(i);
         float c = this.T / per + rnd(i + 3);
         int n = (int)c;
         float f = c - n;
         float vis = smooth(f * 8.0F) * smooth((1.0F - f) * 8.0F);
         float x;
         float z;
         if (t < 0.0F) {
            z = (float)Math.floor(s.camZ / 4.0F) * 4.0F + 5.0F + i * 2.1F;
            x = (i % 2 == 0 ? -1.0F : 1.0F) * (2.6F + 1.6F * rnd(n * 7 + i));
            if (z > 21.0F) {
               continue;
            }
         } else {
            double an = i * 0.698 + rnd(n * 13 + i) * 0.5 + this.T * 0.1;
            float R = 4.8F + 1.8F * rnd(n * 5 + i) - 1.0F * this.charge;
            x = cos(an) * R;
            z = 24.2F + sin(an) * R;
            if (z < 22.6F && Math.abs(x) < 2.4F) {
               x = Math.signum(x + 0.01F) * (2.5F + rnd(i));
            }
            if (z > 25.0F && Math.abs(x) < 3.0F) {
               x = Math.signum(x + 0.01F) * (3.0F + rnd(i)); // der Boss bleibt frei
            }
            this.clear(x, z, 3.1F);
            x = this.CX;
            z = this.CZ;
         }
         this.fling(i + 1000, 0.8F);
         vis *= this.open >= 0.0F ? 1.0F - c01(this.open * 2.0F) : 1.0F;
         Stage.Model m = this.m1;
         float scream = Math.max(this.kn, this.charge);
         m.p("head").oy = 5.0F * scream;
         m.rot("head", 0.1F * sin(this.T * 2.0F + i), 0.2F * sin(this.T * 1.1F + i), scream * 0.2F * sin(this.T * 40.0F + i));
         m.rot("armR", 0.1F + 0.15F * sin(this.T * 1.8F + i) + 1.7F * this.charge, 0.0F, 0.05F);
         m.rot("armL", 0.1F - 0.15F * sin(this.T * 1.8F + i) + 1.7F * this.charge, 0.0F, -0.05F);
         m.rot("legR", 0.1F, 0.0F, 0.0F);
         m.rot("legL", -0.1F, 0.0F, 0.0F);
         s.at(x, z);
         if (vis > 0.05F) {
            this.shadow(x, z, 0.7F, 0.6F * vis);
            s.at(x, z);
            float j = scream * 0.04F * sin(this.T * 60.0F + i);
            s.draw(m, x + j, 0.0F, z, face(x, z, t < 0.0F ? s.camX : 0.0F, t < 0.0F ? s.camZ : 24.0F), 0.0F, 0.0F, U * 1.0F * (0.6F + 0.4F * vis), -1, -1.0F, 0);
            s.glow(x, 2.65F, z - 0.35F, 0.5F, 0xF060FF, 0.45F * vis);
         }
         this.portal(x, 0.0F, z, 2.9F, 1.0F - vis * 0.75F, i, 10);
      }
      if (t < 0.0F) {
         return;
      }
      // Riss im Raum über dem Altar: gedrehte Splitter um einen dunklen Kern
      float o = out(t / 1.3F) * (this.open >= 0.0F ? 1.0F - c01(this.open * 3.0F) : 1.0F);
      s.key(s.depth(0.0F, 30.8F));
      for (int r = 0; r < 4; r++) {
         float R = (5.4F - r * 0.75F + 0.3F * this.kn) * o;
         int n = 22;
         float spin = this.T * (0.3F + 0.25F * r) * (r % 2 == 0 ? 1.0F : -1.0F) * (1.0F + 2.0F * this.charge);
         for (int i = 0; i < n; i++) {
            double an = i * Math.PI * 2 / n + spin;
            float q = 0.2F + 0.35F * rnd(i * 3 + r);
            float d = R * (0.94F + 0.12F * rnd(i + r * 30));
            s.cube(cos(an) * d, 4.4F + sin(an) * d * 0.8F, 31.0F + r * 0.2F, q, q, q * 0.6F, an2(i, this.T), (float)an, this.T + i, r % 2 == 0 ? this.a.block("crying_obsidian") : this.a.block("obsidian"), this.a.block("obsidian"), r == 3 ? 0xFFE0A0FF : -1, r == 3);
         }
      }
      s.glow(0.0F, 4.4F, 31.6F, 8.0F * o, 0xB040FF, 0.9F);
      s.glow(0.0F, 4.4F, 31.5F, 4.8F * o, 0xF090FF, 0.7F + 0.25F * this.kn);
      // Nukekubi-Köpfe umkreisen den Altar und blicken hinein, Laser beim Aufladen
      for (int i = 0; i < 5; i++) {
         float in = back((t - 1.0F - i * 0.3F) / 0.6F);
         if (in <= 0.0F) {
            continue;
         }
         double an = i * 1.2566 + this.T * (0.55F + 1.3F * this.charge);
         this.fling(i + 1100, 1.5F);
         float R = 3.1F - 0.5F * this.charge + this.FX;
         float x = cos(an) * R;
         float z = 24.0F + sin(an) * R;
         float y = 2.5F + 0.45F * sin(this.T * 1.9F + i * 1.3F) + this.FY + 1.5F * smooth((s.depth(0.0F, 24.0F) - s.depth(x, z) - 0.8F) / 2.2F);
         s.at(x, z);
         s.draw(this.m3, x, y, z, face(x, z, 0.0F, 24.0F), 0.1F * sin(this.T * 3.0F + i), 0.15F * sin(this.T * 2.2F + i) + this.FR, U * 1.15F * in, -1, -1.0F, 0);
         s.glow(x, y, z, 0.8F * in, 0xC030FF, 0.35F);
         if (this.charge > 0.05F && this.open < 0.0F) {
            s.beam(x * 0.88F, y, 24.0F + (z - 24.0F) * 0.88F, 0.0F, 1.9F, 24.0F, 0.05F + 0.05F * this.charge, w, Stage.col(0xFF50FF, 0.75F * c01(this.charge * 3.0F)), true);
         }
      }
      // Yang Glyphs: Beacons fliegen, schlagen ein und strahlen
      for (int i = 0; i < 3; i++) {
         float per = 3.6F;
         float u = (t - 1.2F - i * 1.2F) / per;
         if (u < 0.0F || this.open >= 0.0F) {
            continue;
         }
         int n = (int)u;
         u -= n;
         float side = (n + i) % 2 == 0 ? -1.0F : 1.0F;
         float tx = side * (3.8F + 2.4F * rnd(n * 3 + i));
         float tz = 21.8F + 5.0F * rnd(n * 3 + i + 1);
         float f = c01(u / 0.3F);
         float x = tx * f;
         float z = 28.0F + (tz - 28.0F) * f;
         float y = 0.35F + 4.0F * (1.0F - f) + 5.0F * f * (1.0F - f);
         float al = 1.0F - smooth((u - 0.88F) / 0.12F);
         s.at(x, z);
         s.cube(x, y, z, 0.62F, 0.62F, 0.62F, (1.0F - f) * 9.0F, (1.0F - f) * 7.0F, 0.0F, this.a.block("beacon"), this.a.block("beacon"), Stage.col(0xFFFFFF, al), true);
         s.cube(x, y, z, 0.8F, 0.8F, 0.8F, (1.0F - f) * 9.0F, (1.0F - f) * 7.0F, 0.0F, this.a.block("glass"), this.a.block("glass"), Stage.col(0xFFFFFF, al), false);
         if (f >= 1.0F) {
            s.beam(x, 0.5F, z, x, 14.0F, z, 0.4F, w, Stage.col(0xE070FF, 0.4F * al), true);
            s.beam(x, 0.5F, z, x, 14.0F, z, 0.14F, w, Stage.col(0xFFFFFF, 0.8F * al), true);
            s.blot(x, z, 1.6F, 0xE070FF, 0.6F * al, 1);
            this.burst(x, z, 12, (u - 0.3F) * per, 1.3F, this.chunk, n * 5 + i);
         }
      }
   }

   private static float an2(int i, float t) {
      return i * 0.9F + t * 1.3F;
   }

   // ---------------------------------------------------------------- 4 Inferno

   /** Feuersäule: gestapelte Flammen mit glühendem Kern und Lavabrocken. */
   private void pillarOfFire(float x, float z, float on, int seed) {
      if (on < 0.03F) {
         return;
      }
      Stage s = this.s;
      s.at(x, z);
      s.blot(x, z, 1.3F, 0xFF7010, 0.8F * on, 1);
      float H = 4.4F * on;
      int[] lava = this.a.frame("lava_still", (int)(this.T * 12.0F) + seed);
      int n = 4;
      for (int i = 0; i < n; i++) {
         float y = H * i / n;
         float w = (0.72F - 0.12F * i) * (0.9F + 0.14F * sin(this.T * 17.0F + i * 2.0F));
         s.cube(x + 0.07F * sin(this.T * 11.0F + i), y + H / n / 2.0F, z, w * 0.6F, H / n, w * 0.6F, 0.0F, this.T * 4.0F + i, 0.0F, lava, lava, Stage.col(0xFFFFFF, 0.9F), true);
      }
      for (int i = 0; i < n; i++) {
         this.fire(x, H * i / n - 0.1F, z, (1.15F - 0.15F * i) * (0.35F + 0.65F * on), H / n * 1.9F, false, 0.8F);
      }
      s.glow(x, H * 0.5F, z, 1.9F, 0xFF6A10, 0.3F * on);
      for (int i = 0; i < 6; i++) {
         float u = (this.T * 1.1F + rnd(seed * 3 + i)) % 1.0F;
         double an = rnd(seed + i) * 6.28;
         float b = 0.14F * (1.0F - u);
         s.cube(x + cos(an) * u * 1.3F, H * 0.8F + 2.2F * u - 4.0F * u * u, z + sin(an) * u * 1.3F, b, b, b, u * 7.0F, u * 5.0F, 0.0F, this.bit(lava, i), this.bit(lava, i), -1, true);
      }
   }

   private void crimson() {
      Stage s = this.s;
      float t = this.S;
      // Meteore ziehen über den Himmel
      for (int i = 0; i < 5; i++) {
         float u = (this.T * 0.28F + i * 0.2F + rnd(i) * 0.1F) % 1.0F;
         int n = (int)(this.T * 0.28F + i * 0.2F + rnd(i) * 0.1F);
         float side = (n + i) % 2 == 0 ? -1.0F : 1.0F;
         float x = side * (16.0F - 9.0F * u + 4.0F * rnd(n * 3 + i));
         float z = Math.max(32.0F, s.camZ + 18.0F) + 2.0F * i;
         float y = 12.0F - 11.0F * u;
         s.at(x, z);
         int[] mg = this.a.frame("magma", 1);
         s.cube(x, y, z, 1.1F, 1.1F, 1.1F, this.T * 3.0F, this.T * 2.0F, i, mg, mg, -1, true);
         for (int k = 1; k < 7; k++) {
            s.glow(x + side * k * 0.5F, y + k * 0.62F, z, 1.3F - 0.13F * k, k < 3 ? 0xFFD060 : 0xFF6010, 0.65F - 0.08F * k);
         }
      }
      // kleine Blazes schweben neben der Kamera, später um den Altar; sie feuern in den Kristall
      for (int i = 0; i < 4; i++) {
         float join = smooth((t + 0.2F) / 1.2F);
         double an = i * 1.5708 + this.T * (0.5F + 0.9F * this.charge) + 0.6;
         this.fling(i + 1200, 1.3F);
         float R = 4.6F + this.FX;
         float x0 = (i % 2 == 0 ? -1.0F : 1.0F) * (2.5F + 0.6F * rnd(i));
         float z0 = s.camZ + 5.0F + i * 1.9F;
         float x = x0 + (cos(an) * R - x0) * join;
         float z = z0 + (24.0F + sin(an) * R - z0) * join;
         if (join > 0.0F) {
            this.clear(x, z, 2.9F * join);
            x = this.CX;
            z = this.CZ;
         }
         float y = 1.0F + 0.35F * sin(this.T * 2.1F + i * 1.7F) + 0.5F * join + this.FY;
         StageModels.blazePose(this.m1, this.T * 22.0F + i * 9.0F, 1.0F + 0.4F * this.kn);
         this.m1.rot("head", 0.1F * sin(this.T * 2.0F + i), 0.3F * sin(this.T + i), 0.0F);
         s.blot(x, z, 1.1F, 0xFF8020, 0.45F, 1);
         s.at(x, z);
         s.draw(this.m1, x, y, z, join < 0.5F ? (float)Math.PI : face(x, z, 0.0F, 24.0F), this.FR * 0.4F, 0.0F, U * 0.85F, -1, -1.0F, 0);
         s.glow(x, y + 1.0F, z, 1.4F, 0xFFA020, 0.3F);
         for (int k = 0; k < 4; k++) {
            float u = (this.T * 0.8F + k * 0.25F) % 1.0F;
            s.glow(x + 0.3F * sin(k * 3 + this.T), y + 0.4F + u * 1.6F, z, 0.35F * (1.0F - u) + 0.1F, 0x402818, 0.5F * (1.0F - u));
         }
         if (t > 1.2F && this.open < 0.0F) {
            float u = (this.T * (0.9F + this.charge) + i * 0.25F) % 1.0F;
            float bx = x * (1.0F - u);
            float bz = z + (24.0F - z) * u;
            float by = y + 1.3F + (2.0F - y - 1.3F) * u;
            s.at(bx, bz);
            int[] mg = this.a.frame("magma", 0);
            s.cube(bx, by, bz, 0.26F, 0.26F, 0.26F, this.T * 9.0F, this.T * 7.0F, 0.0F, mg, mg, -1, true);
            s.glow(bx, by, bz, 0.6F, 0xFFB030, 0.8F);
         }
      }
      if (t < 0.0F) {
         return;
      }
      // Feuersäulen brechen bei jedem Schlag an wechselnden Stellen hervor
      for (int i = 0; i < 6; i++) {
         double an = i * 1.0472 + 0.52;
         float x = cos(an) * 4.7F;
         float z = 24.6F + sin(an) * 4.2F;
         if (z < 21.6F) {
            x *= 1.5F;
         }
         this.clear(x, z, 3.9F);
         x = this.CX;
         z = this.CZ;
         float per = 2.4F;
         float u = ((t - 0.6F - (i * 5 % 6) * per / 6.0F) / per) % 1.0F;
         float on = t < 0.6F + (i * 5 % 6) * per / 6.0F ? 0.0F : smooth(u * 6.0F) * smooth((1.0F - u) * 2.6F);
         on = Math.max(on, c01(this.charge * 1.5F - i * 0.1F));
         on *= this.open >= 0.0F ? 1.0F - c01(this.open * 1.5F) : 1.0F;
         this.pillarOfFire(x, z, on, i + 10);
      }
      // Demonsplit: Quazii und Typhoeus steigen neben dem Boss aus der Lava
      for (int i = 0; i < 2; i++) {
         float up = out((t - 0.9F - i * 0.4F) / 1.2F);
         if (up <= 0.0F) {
            continue;
         }
         Stage.Model m = i == 0 ? this.m2 : this.m3;
         float side = i == 0 ? -1.0F : 1.0F;
         float x = side * 3.2F;
         float z = 27.6F;
         float q = sin(this.T * 2.3F + i * 2);
         float hit = this.kn;
         m.rot("body", -0.1F - 0.2F * hit, 0.12F * q, 0.0F);
         m.rot("head", 0.1F * q, side * 0.2F + 0.2F * sin(this.T + i), 0.06F * q);
         m.rot("armR", 2.3F + 0.2F * q - 1.7F * hit + 0.4F * this.charge, 0.0F, 0.2F);
         m.rot("armL", 0.7F + 0.3F * q + 1.4F * this.charge, 0.0F, -0.2F);
         m.rot("legR", 0.25F * q, 0.0F, 0.05F);
         m.rot("legL", -0.25F * q, 0.0F, -0.05F);
         this.fling(i + 1300, 0.9F);
         this.shadow(x, z, 1.0F, 0.6F);
         s.at(x, z);
         s.draw(m, x + side * this.FX, -3.9F * (1.0F - up) + this.FY, z, face(x, z, 0.0F, 23.0F), this.FR * 0.5F, 0.0F, U * 1.75F, -1, -1.0F, 0);
         this.fire(x - 0.6F, 0.0F, z - 0.4F, 0.8F, 0.9F * up, i == 0, 1.0F);
         this.fire(x + 0.7F, 0.0F, z - 0.2F, 0.7F, 0.7F * up, i == 0, 1.0F);
         this.burst(x, z, 16, t - 0.9F - i * 0.4F, 1.8F, this.a.frame("lava_still", 0), i + 5);
      }
      // Hellion Shield: vier Siegel in den Attunement-Farben kreisen um den Boss
      int[] hc = {0xFF8A8A8A, 0xFFF4F4F4, 0xFFFFE040, 0xFF60F0FF};
      for (int i = 0; i < 4; i++) {
         double an = i * 1.5708 + this.T * 1.4F;
         float R = (2.6F + 0.4F * this.kn) * out(t - 0.8F);
         if (this.open >= 0.0F || R < 0.2F) {
            break;
         }
         float x = cos(an) * R;
         float z = 29.0F + sin(an) * R;
         boolean act = (int)(this.T * 1.1F) % 4 == i;
         s.at(x, z);
         s.cube(x, 3.1F + 0.2F * sin(this.T * 2.0F + i), z, 0.5F, 0.8F, 0.1F, 0.0F, (float)(-an) + 1.5708F, 0.0F, this.a.white(), this.a.white(), hc[i] & 0xFFFFFF | 0xB0000000, true);
         s.glow(x, 3.1F, z, act ? 1.1F : 0.5F, hc[i], act ? 0.7F : 0.3F);
      }
   }

   // ---------------------------------------------------------------- 5 Riftstalker

   private void bloodTree(float x, float z, float k, float yaw, int i) {
      Stage s = this.s;
      s.draw(this.props[1], x, 0.0F, z, yaw * 3.0F, U * 0.9F);
      int[] w = this.a.block("nether_wart_block");
      for (int j = 0; j < 6; j++) {
         double an = j * 1.05 + i;
         float R = j == 5 ? 0.0F : 0.85F * k;
         float q = 1.15F * k + 0.3F * rnd(i + j);
         s.cube(x + cos(an) * R, 3.0F + 0.35F * rnd(i * 2 + j) + (j == 5 ? 0.7F : 0.0F) + 0.04F * sin(this.T * 1.5F + i + j), z + sin(an) * R, q, 0.85F * k, q, 0.0F, j, 0.0F, w, w, -1, false);
      }
      for (int j = 0; j < 3; j++) {
         float u = (this.T * 0.7F + rnd(i * 3 + j)) % 1.0F;
         s.cube(x + (rnd(i + j) - 0.5F) * 2.0F, 2.6F - 2.6F * u * u, z + (rnd(i + j * 4) - 0.5F) * 1.4F, 0.05F, 0.16F, 0.05F, 0.0F, 0.0F, 0.0F, this.a.white(), this.a.white(), 0xFFC01020, true);
      }
   }

   /** Stehender Sarg, aus dem ein Vampir tritt. */
   private void casket(float x, float z, float yaw, float on, int seed, float size) {
      Stage s = this.s;
      float k = U * 1.05F * size;
      s.at(x, z);
      this.m2.p("lid").ry = 2.1F * back(on) + 0.05F * sin(this.T * 23.0F) * (on < 0.05F ? 1.0F : 0.0F);
      s.draw(this.m2, x, 0.04F, z, yaw, k);
      if (on > 0.05F) {
         float f = smooth(on * 1.2F - 0.2F);
         float dx = -sin(yaw) * 0.45F * f * size;
         float dz = -cos(yaw) * 0.45F * f * size;
         Stage.Model m = this.m3;
         float q = sin(this.T * 2.0F + seed);
         m.rot("body", -0.1F * f, 0.0F, 0.0F);
         m.rot("head", 0.15F * q, 0.3F * sin(this.T + seed), 0.0F);
         m.rot("armR", 1.4F * f + 0.2F * q + 0.6F * this.charge, 0.0F, 0.1F - 0.2F * f);
         m.rot("armL", 1.4F * f - 0.2F * q + 0.6F * this.charge, 0.0F, -0.1F + 0.2F * f);
         m.rot("legR", 0.2F * q * f, 0.0F, 0.0F);
         m.rot("legL", -0.2F * q * f, 0.0F, 0.0F);
         s.key(s.depth(x, z) - 0.02F);
         s.draw(m, x + dx, 0.06F, z + dz, yaw, k * 0.92F);
         s.glow(x + dx, 1.0F * size, z + dz, 1.1F * size, 0xFF1830, 0.22F * on);
      }
   }

   private void rift() {
      Stage s = this.s;
      float t = this.S;
      // Fledermäuse begleiten den Flug
      for (int i = 0; i < 9; i++) {
         if (t > 0.5F) {
            break;
         }
         float u = (this.T * 0.45F + rnd(i)) % 1.0F;
         float z = s.camZ + 12.0F - 11.0F * u;
         float x = (i % 2 == 0 ? -1.0F : 1.0F) * (0.6F + 2.6F * rnd(i + 5)) + 0.4F * sin(this.T * 3.0F + i);
         float y = 1.6F + 1.8F * rnd(i + 9) + 0.2F * sin(this.T * 5.0F + i);
         StageModels.batPose(this.m1, this.T + i * 0.31F);
         s.at(x, z);
         s.draw(this.m1, x, y, z, 0.2F * sin(this.T + i), 0.4F, 0.3F * sin(this.T * 4.0F + i), U * 1.3F, -1, -1.0F, 0);
      }
      if (t < 0.0F) {
         return;
      }
      this.bats(this.m1, 16, c01(t / 2.0F), 4.2F, 3.5F);
      // Särge im Halbkreis öffnen sich nacheinander
      float[][] cp = {{-4.1F, 24.9F}, {4.1F, 24.9F}, {-6.6F, 24.6F}, {6.6F, 24.6F}, {-2.7F, 28.4F}, {2.7F, 28.4F}};
      for (int i = 0; i < cp.length; i++) {
         float up = out((t - 0.2F - i * 0.15F) / 0.8F);
         if (up <= 0.0F || this.open > 0.9F) {
            continue;
         }
         float x = cp[i][0];
         float z = cp[i][1];
         this.burst(x, z, 14, t - 0.2F - i * 0.15F, 1.4F, this.chunk, i + 90);
         this.shadow(x, z, 1.0F, 0.7F);
         float lid = c01((t - 1.5F - i * 0.5F) / 0.6F);
         if (up < 1.0F) {
            s.at(x, z);
            this.m2.p("lid").ry = 0.0F;
            s.draw(this.m2, x, -2.4F * (1.0F - up), z, face(x, z, 0.0F, 23.2F), U * 1.05F);
         } else {
            this.casket(x, z, face(x, z, 0.0F, 23.2F), lid, i, 1.0F);
         }
      }
      // Bluttentakel winden sich um den Altar hoch
      int[] blood = this.a.block("red_stained_glass");
      int[] core = this.a.block("redstone_block");
      for (int i = 0; i < 6; i++) {
         float g = out((t - 0.8F - i * 0.2F) / 1.2F) * (this.open >= 0.0F ? 1.0F - c01(this.open * 1.6F) : 1.0F);
         if (g <= 0.0F) {
            continue;
         }
         // links und rechts gespiegelt von vorn nach hinten, damit der Kristall immer frei bleibt
         int lr = i % 2 == 0 ? 1 : -1;
         float a0 = -0.75F + i / 2 * 0.8F;
         int n = 22;
         for (int j = 0; j < n; j++) {
            float f = j / (float)n;
            if (f > g) {
               break;
            }
            double an = a0 + f * (0.9F + 1.0F * this.charge) + 0.16F * sin(this.T * 2.4F - f * 5.0F + i);
            float R = 2.9F - 1.2F * f * f * (0.6F + 0.6F * this.charge) + 0.25F * sin(this.T * 3.0F - f * 7.0F + i);
            float w = (0.42F - 0.32F * f) * (1.0F + 0.25F * this.kn);
            this.clear(lr * cos(an) * R, 24.0F + sin(an) * R, 1.9F);
            float x = this.CX;
            float z = this.CZ;
            s.at(x, z);
            s.cube(x, f * 3.5F + 0.1F, z, w, 0.3F, w, 0.25F * sin(this.T + j), (float)an + f * 3.0F, 0.2F * sin(this.T * 2.0F + j), core, core, 0xFFD02838, j % 5 == 0);
         }
      }
      // Blutkugeln kreisen und tropfen
      for (int i = 0; i < 7; i++) {
         double an = i * 0.8976 + this.T * (1.1F + 2.0F * this.charge);
         this.fling(i + 1400, 1.8F);
         float R = (2.0F - 0.7F * this.charge) * out(t - 0.6F) + this.FX;
         float x = cos(an) * R;
         float z = 24.0F + sin(an) * R;
         float y = 2.4F + 0.3F * sin(this.T * 2.4F + i * 2) + this.FY;
         float w = 0.24F + 0.06F * sin(this.T * 6.0F + i);
         s.at(x, z);
         s.cube(x, y, z, w, w, w, this.T * 2.0F, this.T * 3.0F + i, 0.0F, core, core, 0xFFFF5060, true);
         s.cube(x, y, z, w * 1.6F, w * 1.6F, w * 1.6F, this.T * 2.0F, this.T * 3.0F + i, 0.0F, blood, blood, -1, true);
         s.glow(x, y, z, 0.6F, 0xFF2038, 0.5F);
         float u = (this.T * 1.4F + rnd(i)) % 1.0F;
         s.cube(x, y - u * u * 2.3F, z, 0.05F, 0.14F, 0.05F, 0.0F, 0.0F, 0.0F, this.a.white(), this.a.white(), 0xFFD01828, true);
      }
   }
}
