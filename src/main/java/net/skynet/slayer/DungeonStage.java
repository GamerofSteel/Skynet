package net.skynet.slayer;

import static net.skynet.slayer.SlayerStage.back;
import static net.skynet.slayer.SlayerStage.c01;
import static net.skynet.slayer.SlayerStage.cos;
import static net.skynet.slayer.SlayerStage.face;
import static net.skynet.slayer.SlayerStage.out;
import static net.skynet.slayer.SlayerStage.rnd;
import static net.skynet.slayer.SlayerStage.sin;
import static net.skynet.slayer.SlayerStage.smooth;

/**
 * Die sieben 3D-Bossräume des Dungeon-Reveals (F1 Bonzo … F7 Necron) auf der Mini-Engine {@link Stage}.
 * Ablauf und Zeiten der Boss-Aktion (u: 0 = Start, 1 = Drop) kommen unverändert aus RevealScreen.
 * Weltmaß: 1 = ein Block, Altar bei (0, 0, 24), Boss dahinter. Ohne Minecraft-Klassen (Vorschau: repo-dev/tests/stage).
 */
final class DungeonStage {
   private static final float U = 0.0625F;
   private static final float[] HEIGHT = {0.0F, 4.6F, 4.6F, 4.6F, 5.0F, 4.7F, 5.8F, 4.5F};
   private static final int[] FOG = {0, 0xFF1C0E24, 0xFF120C10, 0xFF082430, 0xFF0C1E10, 0xFF140A20, 0xFF2A180C, 0xFF1C0610};
   /** Fackel-/Raumlicht und Schein des Bosses. */
   private static final int[] LAMP = {0, 0xFFC060, 0x50E8E0, 0x70F0FF, 0xA0FF80, 0xC870FF, 0xFFA040, 0xFF5030};
   private static final int[] AURA = {0, 0xFF60B0, 0xFF3030, 0x60E8FF, 0x60FF80, 0xC050FF, 0xFFB040, 0xFF3048};
   static final int[] LIVID = {0xFF55FF, 0xFFFF55, 0x55FF55, 0xAAAAAA, 0x00AA00, 0x5555FF, 0xAA00AA, 0xFF5555};
   private static final int[] PARTY = {0xFF5555, 0x55FF55, 0x5599FF, 0xFFFF55, 0xFF55FF, 0x55FFFF};
   private static final float WALL = 9.0F;

   // ---- vom Aufrufer gesetzt
   /** Sekunden seit Start und seit dem Erscheinen des Bosses. */
   float T;
   float S;
   /** Beschwörung 0..1, Schlag 0..1+. */
   float sp;
   float kn;
   /** Boss-Aktion: 0 Start, 1 Drop; post = Sekunden seit dem Drop (-1 davor). */
   float u = -1.0F;
   float post = -1.0F;
   /** Livid: echter Klon, Umlaufzeit und je Klon die Sekunden seit dem Treffer (-1 = steht noch). */
   int real;
   float lts;
   final float[] hit = {-1, -1, -1, -1, -1, -1, -1, -1};
   boolean master;

   /** Weltpunkte der Augen (x, y, z) für die Dunkelphase und Kopfhöhe für das Namensschild. */
   final float[] eye = new float[12];
   int eyes;
   float headY;

   final Stage s;
   private final int fl;
   private final boolean golden;
   private final Stage.Atlas a;
   private final StageModels mk;
   private final Stage.Model boss;
   private final Stage.Model pillar;
   private final int[][] floor;
   private final int[][] path;
   private final int[][] wall;
   private final int[] trim;
   private final int[] beam;
   private final int[] chunk;
   private final int[] w;
   private Stage.Model m1;
   private Stage.Model m2;
   private Stage.Model m3;
   private Stage.Model m4;
   private Stage.Model m5;
   private Stage.Model m6;

   DungeonStage(int floorNo, boolean golden, Stage.Atlas atlas) {
      this.fl = floorNo;
      this.golden = golden;
      this.a = atlas;
      this.s = new Stage(atlas);
      this.mk = new StageModels(atlas);
      this.w = atlas.white();
      this.s.fogCol = FOG[floorNo];
      this.s.fogFrom = 9.0F;
      this.s.fogLen = 40.0F;
      for (String n : new String[]{"bone_block_side", "sea_lantern", "obsidian", "fire_0", "fire_1", "soul_fire_0", "soul_fire_1", "white_wool", "gold_block", "iron_block"}) {
         atlas.block(n);
      }
      switch (floorNo) {
         case 1 -> {
            this.floor = this.blocks("spruce_planks", "spruce_planks", "oak_planks", "spruce_planks");
            this.path = this.blocks("red_wool", "red_wool", "red_wool");
            this.wall = this.blocks("red_wool", "white_wool");
            this.trim = atlas.block("gold_block");
            this.beam = atlas.block("oak_planks");
            this.chunk = atlas.block("yellow_wool");
            this.pillar = this.mk.pillar("oak_planks", "red_wool", "gold_block");
            this.boss = this.skin("bonzo");
            this.mk.held(this.boss, "armR", "blaze_rod", -1.0F, -9.0F, 0.0F, -0.65F, 1.0F);
            this.m1 = this.balloon(true);
            this.m2 = this.gift();
            this.m3 = this.gift();
         }
         case 2 -> {
            this.floor = this.blocks("stone_bricks", "cracked_stone_bricks", "stone_bricks", "mossy_stone_bricks", "cobblestone");
            this.path = this.blocks("polished_andesite", "polished_andesite", "stone_bricks");
            this.wall = this.blocks("stone_bricks", "cracked_stone_bricks", "stone_bricks", "mossy_stone_bricks", "stone_bricks");
            this.trim = atlas.block("chiseled_stone_bricks");
            this.beam = atlas.block("dark_oak_log");
            this.chunk = atlas.block("cracked_stone_bricks");
            this.pillar = this.mk.pillar("stone_bricks", "mossy_stone_bricks", "chiseled_stone_bricks");
            this.boss = this.skin("scarf");
            this.mk.held(this.boss, "armR", "nether_star", -1.0F, -9.0F, 0.0F, -0.65F, 0.8F);
            this.boss.p("grip").ry = 1.35F;
            this.m1 = this.mk.human(atlas.mob("skeleton/skeleton"), atlas.mob("skeleton/skeleton"), false, 2, false);
            this.mk.held(this.m1, "armR", "bow", 0.0F, -9.0F, 0.0F, -0.65F, 0.9F);
            this.m2 = this.mk.quazii();
            this.m3 = this.mk.zombie();
            this.mk.armor(this.m3, "gold", "gold", "gold");
            this.mk.held(this.m3, "armR", "golden_sword", -1.0F, -9.0F, 0.0F, -0.65F, 1.0F);
            this.m4 = this.mk.human(atlas.mob("skeleton/stray"), atlas.mob("skeleton/stray"), false, 2, false);
            this.mk.held(this.m4, "armR", "blaze_rod", 0.0F, -9.0F, 0.0F, -0.65F, 1.0F);
            this.m5 = this.mk.coffin("dark_oak_planks", "iron_block");
            this.m6 = new Stage.Model();
            this.m6.height = 8.0F;
            this.m6.uv("head", null, atlas.mob("skeleton/skeleton"), 0, 0, 0.0F, 0.0F, 0.0F, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.0F);
         }
         case 3 -> {
            this.floor = this.blocks("prismarine_bricks", "prismarine_bricks", "dark_prismarine", "prismarine_bricks");
            this.path = this.blocks("quartz_bricks", "quartz_bricks", "smooth_stone");
            this.wall = this.blocks("dark_prismarine", "dark_prismarine", "prismarine_bricks");
            this.trim = atlas.block("quartz_bricks");
            this.beam = atlas.block("iron_block");
            this.chunk = atlas.block("prismarine_bricks");
            this.pillar = this.mk.pillar("quartz_bricks", "dark_prismarine", "iron_block");
            this.boss = this.skin("professor");
            this.mk.held(this.boss, "armR", "writable_book", -1.0F, -9.0F, 0.0F, -1.2F, 0.7F);
            this.boss.p("grip").ry = 1.35F;
            this.m1 = FishStage.mc(atlas, "guardian", "minecraft:textures/entity/guardian/guardian.png", 64, 0.0F);
            atlas.block("water_still");
            atlas.block("sea_lantern");
            atlas.block("light_blue_stained_glass");
         }
         case 4 -> {
            this.floor = this.blocks("moss_block", "podzol_top", "moss_block", "rooted_dirt", "moss_block");
            this.path = this.blocks("coarse_dirt", "gravel", "podzol_top");
            this.wall = this.blocks("dark_oak_leaves", "dark_oak_leaves", "dark_oak_log");
            this.trim = atlas.block("dark_oak_log");
            this.beam = atlas.block("dark_oak_log");
            this.chunk = atlas.block("moss_block");
            this.pillar = this.mk.pillar("mossy_cobblestone", "dark_oak_log", "mossy_stone_bricks");
            this.boss = this.ghast();
            this.m1 = this.mk.bat();
            this.m2 = this.mk.wolf("wolf/wolf_ashen");
            this.m3 = this.mk.deadTree(3);
            this.m4 = this.mk.deadTree(8);
            this.m5 = this.mk.spruce(0);
            this.m6 = this.mk.spruce(1);
            atlas.block("red_mushroom_block");
            atlas.block("mushroom_stem");
         }
         case 5 -> {
            this.floor = this.blocks("polished_blackstone_bricks", "polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "blackstone");
            this.path = this.blocks("purple_wool", "purple_wool");
            this.wall = this.blocks("deepslate_bricks", "deepslate_bricks", "cracked_deepslate_bricks", "deepslate_bricks");
            this.trim = atlas.block("chiseled_polished_blackstone");
            this.beam = atlas.block("purpur_pillar_side");
            this.chunk = atlas.block("cracked_deepslate_bricks");
            this.pillar = this.mk.pillar("polished_blackstone_bricks", "purpur_pillar_side", "chiseled_polished_blackstone");
            this.boss = this.livid();
            this.boss.hide("mask", true);
            this.m1 = this.livid();
         }
         case 6 -> {
            this.floor = this.blocks("sandstone_top", "sandstone_top", "terracotta", "orange_terracotta", "sandstone_top");
            this.path = this.blocks("red_sandstone_top", "cut_red_sandstone", "red_sandstone_top");
            this.wall = this.blocks("cut_sandstone", "cut_sandstone", "sandstone", "terracotta", "cut_sandstone");
            this.trim = atlas.block("chiseled_red_sandstone");
            this.beam = atlas.block("cut_red_sandstone");
            this.chunk = atlas.block("orange_terracotta");
            this.pillar = this.mk.pillar("cut_red_sandstone", "red_sandstone", "gold_block");
            this.boss = this.skin("sadan");
            this.m1 = this.skin("terracotta");
            atlas.block("magma");
            atlas.block("lava_still");
         }
         default -> {
            this.floor = this.blocks("polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "polished_blackstone_bricks", "gilded_blackstone", "polished_blackstone_bricks", "blackstone");
            this.path = this.blocks("red_nether_bricks", "red_nether_bricks", "nether_bricks");
            this.wall = this.blocks("polished_blackstone_bricks", "polished_blackstone_bricks", "nether_bricks", "cracked_polished_blackstone_bricks");
            this.trim = atlas.block("gilded_blackstone");
            this.beam = atlas.block("chiseled_polished_blackstone");
            this.chunk = atlas.block("cracked_polished_blackstone_bricks");
            this.pillar = this.mk.pillar("polished_blackstone_bricks", "crying_obsidian", "chiseled_polished_blackstone");
            this.boss = this.wither();
            this.m1 = this.witherSkull();
            this.m2 = this.mk.crystal();
            this.m3 = this.wither();
            atlas.block("lava_still");
            atlas.block("obsidian");
         }
      }
      if (golden) {
         this.crown(this.boss);
      }
   }

   // ---------------------------------------------------------------- Modelle

   private int[][] blocks(String... n) {
      int[][] r = new int[n.length][];
      for (int i = 0; i < n.length; i++) {
         int[] t = this.a.block(n[i]);
         r[i] = new int[]{t[0], t[1], 16, 16};
      }
      return r;
   }

   private Stage.Model skin(String key) {
      // Original-Skins der SkyBlock-Bosse, mit beiden Schichten
      int[] t = this.a.tex("skynet_dungeons:textures/boss/" + key + ".png", 64, 0xFF806050);
      Stage.Model m = this.mk.human(t, t, true, 4, true);
      m.uv("jack", "body", t, 16, 32, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.3F).both();
      m.uv("paR", "legR", t, 0, 32, 0.0F, 0.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4, 12, 4, 0.35F).both();
      m.uv("paL", "legL", t, 0, 48, 0.0F, 0.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4, 12, 4, 0.35F).both();
      m.uv("slR", "armR", t, 40, 32, 0.0F, 0.0F, 0.0F, -3.0F, -10.0F, -2.0F, 4, 12, 4, 0.25F).both();
      m.uv("slL", "armL", t, 48, 48, 0.0F, 0.0F, 0.0F, -1.0F, -10.0F, -2.0F, 4, 12, 4, 0.25F).both();
      return m;
   }

   private Stage.Part box(Stage.Model m, String n, String parent, int[] t, int tint, float x, float y, float z, float w, float h, float d) {
      return m.block(n, parent, t, t, 0.0F, 0.0F, 0.0F, x, y, z, w, h, d).tint(0xFF000000 | tint);
   }



   /** Livid und seine Klone: gleicher Körper, nur die Maske trägt die Farbe. */
   private Stage.Model livid() {
      Stage.Model m = this.skin("livid");
      this.box(m, "mask", "head", this.a.block("white_wool"), 0xFFFFFF, -4.7F, -0.3F, -4.7F, 9.4F, 3.2F, 9.4F).bias(0.08F);
      return m;
   }

   private Stage.Model ghast() {
      int[] t = this.a.tex("minecraft:textures/entity/ghast/ghast.png", 64, 0xFFE0E0E0);
      this.a.tex("minecraft:textures/entity/ghast/ghast_shooting.png", 64, 0xFFE0E0E0);
      Stage.Model m = new Stage.Model();
      m.uv("head", null, t, 0, 0, 0.0F, 22.0F, 0.0F, -8.0F, -8.0F, -8.0F, 16, 16, 16, 0.0F);
      for (int i = 0; i < 9; i++) {
         float x = (i % 3 - i / 3 % 2 * 0.5F + 0.25F) / 2.0F * 2.0F - 1.0F;
         float z = i / 3 / 2.0F * 2.0F - 1.0F;
         m.uv("t" + i, "head", t, 0, 0, x * 5.0F, -8.0F, z * 5.0F, -1.0F, -8.0F - (int)(rnd(i + 40) * 6.0F), -1.0F, 2, 8 + (int)(rnd(i + 40) * 6.0F), 2, 0.0F);
      }
      m.height = 32.0F;
      return m;
   }

   private Stage.Model wither() {
      int[] t = this.a.mob("wither/wither");
      Stage.Model m = new Stage.Model();
      m.uv("sh", null, t, 0, 16, 0.0F, 17.1F, 0.0F, -10.0F, 0.0F, -0.5F, 20, 3, 3, 0.0F);
      m.uv("sp", "sh", t, 0, 22, 0.0F, 0.0F, 1.0F, -1.5F, -10.0F, -1.5F, 3, 10, 3, 0.0F);
      for (int i = 0; i < 3; i++) {
         m.uv("ri" + i, "sp", t, 24, 22, 0.0F, -3.5F - i * 2.5F, 0.0F, -5.5F, 0.0F, -0.5F, 11, 2, 2, 0.0F).bias(0.02F);
      }
      m.uv("tail", "sp", t, 12, 22, 0.0F, -10.0F, 0.0F, -1.5F, -6.0F, -1.5F, 3, 6, 3, 0.0F);
      m.uv("head", "sh", t, 0, 0, 0.0F, 3.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8, 8, 8, 0.0F);
      m.uv("hR", "sh", t, 32, 0, -9.0F, 3.0F, 0.0F, -3.0F, 0.0F, -3.0F, 6, 6, 6, 0.0F);
      m.uv("hL", "sh", t, 32, 0, 9.0F, 3.0F, 0.0F, -3.0F, 0.0F, -3.0F, 6, 6, 6, 0.0F);
      m.height = 29.0F;
      return m;
   }

   private Stage.Model witherSkull() {
      int[] t = this.a.mob("wither/wither");
      Stage.Model m = new Stage.Model();
      m.height = 8.0F;
      m.uv("head", null, t, 0, 0, 0.0F, 0.0F, 0.0F, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.0F);
      return m;
   }

   private Stage.Model balloon(boolean gift) {
      int[] wo = this.a.block("white_wool");
      Stage.Model m = new Stage.Model();
      m.height = 16.0F;
      this.box(m, "a", null, wo, 0xFFFFFF, -5.0F, -6.0F, -5.0F, 10.0F, 12.0F, 10.0F);
      this.box(m, "b", null, wo, 0xFFFFFF, -6.4F, -4.2F, -3.8F, 12.8F, 8.4F, 7.6F);
      this.box(m, "c", null, wo, 0xFFFFFF, -3.8F, -4.2F, -6.4F, 7.6F, 8.4F, 12.8F);
      this.box(m, "d", null, wo, 0xFFFFFF, -3.4F, 6.0F, -3.4F, 6.8F, 1.6F, 6.8F);
      this.box(m, "e", null, wo, 0xD8D8D8, -1.4F, -8.0F, -1.4F, 2.8F, 2.2F, 2.8F);
      return m;
   }

   private Stage.Model gift() {
      int[] wo = this.a.block("white_wool");
      int[] g = this.a.block("gold_block");
      Stage.Model m = new Stage.Model();
      m.height = 12.0F;
      this.box(m, "a", null, wo, 0xFFFFFF, -6.0F, 0.0F, -6.0F, 12.0F, 9.0F, 12.0F);
      this.box(m, "l", null, wo, 0xE8E8E8, -6.6F, 8.0F, -6.6F, 13.2F, 3.0F, 13.2F).bias(0.03F);
      m.block("r1", null, g, g, 0.0F, 0.0F, 0.0F, -1.2F, -0.05F, -6.8F, 2.4F, 11.3F, 13.6F).bias(0.06F);
      m.block("r2", null, g, g, 0.0F, 0.0F, 0.0F, -6.8F, -0.05F, -1.2F, 13.6F, 11.3F, 2.4F).bias(0.06F);
      m.block("b1", null, g, g, -1.0F, 11.0F, 0.0F, -4.0F, 0.0F, -0.8F, 4.0F, 2.2F, 1.6F).rz = -0.35F;
      m.block("b2", null, g, g, 1.0F, 11.0F, 0.0F, 0.0F, 0.0F, -0.8F, 4.0F, 2.2F, 1.6F).rz = 0.35F;
      return m;
   }

   private void crown(Stage.Model m) {
      int[] t = this.a.block("gold_block");
      float y = this.fl == 4 ? 8.4F : 8.1F;
      float r = this.fl == 4 ? 5.0F : 4.7F;
      m.block("crB", "head", t, t, 0.0F, y, 0.0F, -r, 0.0F, -r, 2 * r, 1.6F, 2 * r).glow();
      for (int i = 0; i < 12; i++) {
         float k = -r + i % 4 * (2 * r - 1.2F) / 3.0F;
         float x = i >= 4 && i < 8 ? (i % 2 == 0 ? -r : r - 1.2F) : k;
         float z = i < 4 ? -r : (i < 8 ? -r + (i - 3) * (2 * r - 1.2F) / 5.0F : r - 1.2F);
         m.block("cr" + i, "head", t, t, 0.0F, y, 0.0F, x, 1.6F, z, 1.2F, i % 2 == 0 ? 2.6F : 1.4F, 1.2F).glow();
      }
   }

   // ---------------------------------------------------------------- Helfer

   private int[] bit(int[] t, int i) {
      return new int[]{t[0] + (i * 5 & 3) * 4, t[1] + (i * 3 & 3) * 4, 4, 4};
   }

   private void shadow(float x, float z, float r, float al) {
      this.s.blot(x, z, r, 0x000000, al, 2);
   }

   private void fire(float x, float y, float z, float w, float h, boolean soul, float al) {
      if (al < 0.02F || h < 0.02F) {
         return;
      }
      int f = (int)(this.T * 20.0F) + (int)(x * 7.0F);
      int[] t0 = this.a.frame(soul ? "soul_fire_0" : "fire_0", f);
      int[] t1 = this.a.frame(soul ? "soul_fire_1" : "fire_1", f + 5);
      int c = Stage.col(0xFFFFFF, al);
      float r = w * 0.6F;
      this.s.glow(x, y + h * 0.4F, z, Math.max(w, h) * 1.1F, soul ? 0x40D0FF : 0xFF8020, 0.45F * al);
      for (int i = 0; i < 2; i++) {
         float dx = (i == 0 ? 0.7F : -0.7F) * r;
         float dz = 0.7F * r;
         this.s.quad(x - dx, y + h, z - dz, x - dx, y, z - dz, x + dx, y, z + dz, x + dx, y + h, z + dz, i == 0 ? t0 : t1, c, true);
      }
      this.s.bill(x, y + h * 0.45F, z, w, h * 0.9F, t1, c, true);
   }

   /** Brösel aus einem Punkt; q = Sekunden seit dem Knall. */
   private void burst(float x, float y, float z, int n, float q, float power, int[] tex, int[] cols, boolean glow, int seed) {
      if (q < 0.0F || q > 1.5F) {
         return;
      }
      for (int i = 0; i < n; i++) {
         int k = seed * 97 + i * 7;
         double an = rnd(k) * Math.PI * 2.0;
         float v = power * (0.4F + rnd(k + 1));
         float py = y + q * power * (0.6F + 1.7F * rnd(k + 2)) - 5.5F * q * q;
         if (py < 0.05F) {
            continue;
         }
         float w = (0.08F + 0.16F * rnd(k + 3)) * (1.0F - 0.55F * q);
         float px = x + cos(an) * v * q;
         float pz = z + sin(an) * v * q;
         this.s.at(px, pz);
         int[] t = tex == null ? this.w : this.bit(tex, i);
         this.s.cube(px, py, pz, w, w, tex == null ? w * 0.3F : w, q * 9.0F * rnd(k + 4), q * 7.0F, i, t, t, cols == null ? -1 : Stage.col(cols[i % cols.length], 1.0F), glow);
      }
   }

   /** Flacher Leuchtring am Boden. */
   private void ring(float x, float z, float r, float wd, int rgb, float al, float turn) {
      if (al < 0.02F || r < 0.05F) {
         return;
      }
      this.s.floor(3);
      int c = Stage.col(rgb, al);
      int n = 36;
      for (int i = 0; i < n; i++) {
         double a0 = i * Math.PI * 2.0 / n + turn;
         double a1 = (i + 1) * Math.PI * 2.0 / n + turn;
         float r1 = r + wd;
         this.s.quad(x + cos(a0) * r1, 0.03F, z + sin(a0) * r1, x + cos(a0) * r, 0.03F, z + sin(a0) * r, x + cos(a1) * r, 0.03F, z + sin(a1) * r, x + cos(a1) * r1, 0.03F, z + sin(a1) * r1, this.w, c, true);
      }
   }

   private void strip(float x0, float z0, float x1, float z1, float wd, int rgb, float al) {
      float dx = x1 - x0;
      float dz = z1 - z0;
      float l = (float)Math.max(0.001, Math.hypot(dx, dz));
      float nx = -dz / l * wd / 2.0F;
      float nz = dx / l * wd / 2.0F;
      this.s.floor(3);
      this.s.quad(x0 + nx, 0.035F, z0 + nz, x0 - nx, 0.035F, z0 - nz, x1 - nx, 0.035F, z1 - nz, x1 + nx, 0.035F, z1 + nz, this.w, Stage.col(rgb, al), true);
   }

   private void ray(float x0, float y0, float z0, float x1, float y1, float z1, float wd, int rgb, float al) {
      this.s.beam(x0, y0, z0, x1, y1, z1, wd * 3.2F, this.w, Stage.col(rgb, 0.25F * al), true);
      this.s.beam(x0, y0, z0, x1, y1, z1, wd * 1.5F, this.w, Stage.col(rgb, 0.7F * al), true);
      this.s.beam(x0, y0, z0, x1, y1, z1, wd * 0.6F, this.w, Stage.col(0xFFFFFF, al), true);
   }

   private void bolt(float x0, float y0, float z0, float x1, float y1, float z1, int seed, float wd, int rgb, float al) {
      if (al < 0.03F) {
         return;
      }
      float lx = x0;
      float ly = y0;
      float lz = z0;
      float j = 0.08F * (Math.abs(y1 - y0) + Math.abs(x1 - x0));
      for (int i = 1; i <= 9; i++) {
         float f = i / 9.0F;
         float e = i == 9 ? 0.0F : j;
         float nx = x0 + (x1 - x0) * f + (rnd(seed + i * 3) - 0.5F) * e * 2.0F;
         float ny = y0 + (y1 - y0) * f + (rnd(seed + i * 3 + 1) - 0.5F) * e;
         float nz = z0 + (z1 - z0) * f + (rnd(seed + i * 3 + 2) - 0.5F) * e;
         this.s.beam(lx, ly, lz, nx, ny, nz, wd * 3.4F, this.w, Stage.col(rgb, 0.28F * al), true);
         this.s.beam(lx, ly, lz, nx, ny, nz, wd, this.w, Stage.col(0xFFFFFF, al), true);
         if (rnd(seed + i * 11) < 0.4F) {
            this.s.beam(nx, ny, nz, nx + (rnd(seed + i * 5) - 0.5F) * 3.0F, ny - 0.8F - rnd(seed + i * 7), nz, wd * 0.6F, this.w, Stage.col(rgb, 0.8F * al), true);
         }
         lx = nx;
         ly = ny;
         lz = nz;
      }
   }

   /** Bodenwelle: bei Schlägen klein, beim Drop groß. */
   private float wave(float x, float z) {
      if (this.kn <= 0.0F && (this.post < 0.0F || this.post > 1.2F)) {
         return 0.0F;
      }
      float d = (float)Math.hypot(x, z - 24.0F);
      float q = this.post >= 0.0F ? this.post * 14.0F : (1.0F - Math.min(1.0F, this.kn)) * 7.0F + 1.8F;
      float k = 1.0F - Math.abs(d - q) / 1.4F;
      return k <= 0.0F || d < 1.6F ? 0.0F : k * (this.post >= 0.0F ? 0.55F * Math.max(0.0F, 1.0F - this.post) : 0.16F * this.kn);
   }

   // ---------------------------------------------------------------- Aufbau

   void build() {
      Stage s = this.s;
      s.begin();
      this.eyes = 0;
      int aura = this.golden ? 0xFFD24A : AURA[this.fl];
      int lamp = LAMP[this.fl];
      s.rim = this.golden ? 0.8F : 0.45F;
      s.rimC = aura;
      float flash = this.post >= 0.0F ? Math.max(0.0F, 1.0F - this.post * 1.2F) : 0.0F;
      float in = this.S < 0.0F ? 0.0F : out(this.S / 1.2F);
      s.light(0.0F, 2.6F, 23.4F, aura, 0.6F + 0.9F * this.sp * this.sp + 1.1F * this.kn + 4.0F * flash, 3.2F + 2.0F * this.sp + 8.0F * flash);
      s.light(0.0F, 3.6F, 26.0F, this.fl == 6 || this.fl == 1 ? 0xFFE0B0 : aura, 1.1F * in, 4.5F);
      s.light(s.camX, 2.6F, s.camZ + 3.5F, lamp, 0.6F, 4.0F);
      if (this.fl == 7) {
         s.light(0.0F, 4.6F, 26.2F, 0xFFD0C0, 1.3F * in, 4.0F);
      }
      for (int i = 0; i < 6; i++) {
         float z = 20.0F + i / 2 * 7.0F;
         s.light(i % 2 == 0 ? -7.0F : 7.0F, 3.6F, z, lamp, 1.0F + 0.12F * sin(this.T * 11.0F + i * 2.0F), 4.2F);
      }
      this.ground();
      this.walls();
      this.pillars();
      switch (this.fl) {
         case 1 -> this.circus();
         case 2 -> this.crypt();
         case 3 -> this.lab();
         case 4 -> this.den();
         case 5 -> this.arena();
         case 6 -> this.tomb();
         default -> this.throne();
      }
      this.bossDraw();
      s.alpha = 1.0F;
   }

   private void ground() {
      Stage s = this.s;
      int z0 = (int)Math.floor(s.camZ) + 1;
      for (int z = z0; z < 43; z++) {
         for (int x = -9; x < 9; x++) {
            if (Math.abs(x + 0.5F - s.camX) > (z - s.camZ) * 1.2F + 3.0F) {
               continue;
            }
            float far = (float)Math.hypot(x + 0.5F, z + 0.5F - 24.0F);
            float h = Stage.hash(x, z, 5L + this.fl);
            boolean way = x >= -2 && x < 2 && far > 4.4F;
            int[][] set = way ? this.path : this.floor;
            int[] t = set[(int)(h * set.length)];
            int tint = Stage.shade(0xFFFFFFFF, Math.min(1.0F, 0.82F + 0.25F * Stage.hash(x, z, 77L)));
            boolean glow = false;
            if (this.fl == 1 && far < 6.2F) {
               // Manege: abwechselnd eingefärbte Bahnen um den Altar
               int k = (int)Math.floor((Math.atan2(z + 0.5F - 24.0F, x + 0.5F) + Math.PI) / (Math.PI / 6.0));
               t = this.wall[k & 1];
            } else if (this.fl == 7 && !way && far > 5.0F && Stage.hash(x >> 1, z >> 1, 31L) < 0.2F) {
               t = this.a.frame("lava_still", (int)(this.T * 9.0F));
               tint = -1;
               glow = true;
            } else if (this.fl == 3 && Math.abs(x) >= 6 && Stage.hash(x >> 1, z >> 2, 37L) < 0.35F) {
               t = this.a.frame("water_still", (int)(this.T * 9.0F));
               tint = 0xFF60C8FF;
            } else if (this.fl == 5 && way) {
               tint = Stage.shade(0xFFFFFFFF, x == -2 || x == 1 ? 0.55F : 0.9F);
            }
            float y = this.wave(x + 0.5F, z + 0.5F);
            if (y > 0.03F) {
               s.floor(1);
               s.cube(x + 0.5F, y - 0.5F, z + 0.5F, 1.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, t, t, tint, glow);
               continue;
            }
            s.floor(0);
            s.quad(x, 0.0F, z + 1, x, 0.0F, z, x + 1, 0.0F, z, x + 1, 0.0F, z + 1, t, tint, glow);
         }
      }
      if (this.S > -0.5F) {
         s.blot(0.0F, 24.0F, 4.5F + 2.0F * this.sp, this.golden ? 0xFFD24A : AURA[this.fl], 0.2F + 0.3F * this.sp, 1);
      }
      this.shadow(0.0F, 24.0F, 2.2F, 0.75F);
   }

   /** Seitenwände mit Nischen, Rückwand mit Emblem, Querbalken. */
   private void walls() {
      Stage s = this.s;
      int top = this.fl == 4 ? 6 : 9;
      int z0 = Math.max(2, (int)Math.floor(s.camZ) + 3);
      for (int side = -1; side <= 1; side += 2) {
         float x = side * WALL;
         for (int z = z0; z < 42; z++) {
            s.at(x, z + 0.5F);
            int zz = Math.floorMod(z, 7);
            for (int y = 0; y < top; y++) {
               int[] t = this.wallTex(z, y, side, top);
               int tint = Stage.shade(0xFFFFFFFF, (y == 0 ? 0.7F : 0.86F) + 0.14F * Stage.hash(z, y, 3L + side));
               boolean glow = false;
               if (this.fl == 4) {
                  tint = Stage.mul(tint, 0xFF6AA050);
               }
               if ((zz == 3 || zz == 4) && y >= 2 && y < 6 && this.fl != 4) {
                  // Fenster/Nische
                  tint = this.window(z, y);
                  t = this.winTex();
                  glow = true;
               }
               if (side < 0) {
                  s.quad(x, y + 1, z, x, y, z, x, y, z + 1, x, y + 1, z + 1, t, tint, glow);
               } else {
                  s.quad(x, y + 1, z + 1, x, y, z + 1, x, y, z, x, y + 1, z, t, tint, glow);
               }
            }
            if (zz == 3 && this.fl != 4) {
               s.key(s.depth(x, z + 1.0F) - 0.3F);
               s.glow(x - side * 0.5F, 4.0F, z + 1.0F, 2.4F, LAMP[this.fl], 0.22F + 0.04F * sin(this.T * 3.0F + z));
            }
            if (zz == 0) {
               s.at(x - side * 0.4F, z);
               for (int y = 0; y < top; y++) {
                  s.cube(x - side * 0.3F, y + 0.5F, z, 1.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, this.trim, this.trim, Stage.shade(-1, 0.85F), false);
               }
               if (this.fl != 4 && this.fl != 1 && z > s.camZ + 8.0F) {
                  for (int k = -4; k < 4; k++) {
                     s.at(k * 2 + 1, z);
                     s.cube(k * 2.25F + 1.12F, top - 0.7F, z, 2.25F, 0.8F, 0.8F, 0.0F, 0.0F, 0.0F, this.beam, this.beam, -1, false);
                  }
               }
            }
         }
      }
      for (int x = -9; x < 9; x++) {
         s.at(x + 0.5F, 42.5F);
         for (int y = 0; y < top + 1; y++) {
            int[] t = this.wallTex(x, y, 0, top + 1);
            int tint = Stage.shade(0xFFFFFFFF, 0.85F + 0.15F * Stage.hash(x, y, 91L));
            if (this.fl == 4) {
               tint = Stage.mul(tint, 0xFF6AA050);
            }
            float r = (float)Math.hypot(x + 0.5F, y - 4.4F);
            boolean win = this.fl != 4 && this.fl != 1 && r < 3.4F;
            if (win) {
               t = this.winTex();
               tint = this.window(x, y);
            } else if (this.fl != 4 && r < 4.3F) {
               t = this.trim;
            }
            s.quad(x, y + 1, 42.0F, x, y, 42.0F, x + 1, y, 42.0F, x + 1, y + 1, 42.0F, t, tint, win);
         }
      }
      if (this.fl != 4) {
         s.key(s.depth(0.0F, 41.0F));
         s.glow(0.0F, 4.6F, 41.0F, 7.0F, LAMP[this.fl], 0.3F);
      }
   }

   private int[] wallTex(int i, int y, int side, int top) {
      if (y == top - 1 || y == 0 && this.fl != 1 && this.fl != 4) {
         return this.trim;
      }
      if (this.fl == 1) {
         return this.wall[(i >> 1) & 1];
      }
      if (this.fl == 6 && y == 6) {
         return this.floor[3];
      }
      return this.wall[(int)(Stage.hash(i, y, 17L + side) * this.wall.length)];
   }

   private int[] winTex() {
      return switch (this.fl) {
         case 3 -> this.a.frame("water_still", (int)(this.T * 8.0F));
         case 7 -> this.a.frame("lava_still", (int)(this.T * 8.0F));
         default -> this.w;
      };
   }

   private int window(int i, int y) {
      float k = 0.55F + 0.35F * Stage.hash(i, y, 55L) + 0.08F * sin(this.T * 2.0F + i + y * 2);
      return switch (this.fl) {
         case 1 -> Stage.shade(0xFF000000 | PARTY[(int)(Stage.hash(i, y, 56L) * 6.0F)], k);
         case 2 -> Stage.shade(0xFF8A2030, k);
         case 3 -> Stage.shade(0xFF50B0FF, k + 0.1F);
         case 5 -> Stage.shade(0xFF000000 | LIVID[(int)(Stage.hash(i, y, 56L) * 8.0F)], k * 0.75F);
         case 6 -> Stage.shade(0xFFFFB860, k);
         default -> Stage.shade(0xFFFFFFFF, k + 0.1F);
      };
   }

   private void pillars() {
      Stage s = this.s;
      for (int i = 0; i < 4; i++) {
         float x = (i % 2 == 0 ? -1.0F : 1.0F) * (i < 2 ? 4.4F : 5.4F);
         float z = i < 2 ? 27.6F : 22.0F;
         this.shadow(x, z, 1.1F, 0.7F);
         s.at(x, z);
         float o = this.post >= 0.0F ? Math.min(1.45F, this.post * this.post * 2.6F) : 0.0F;
         s.draw(this.pillar, x, 0.0F, z, face(x, z, 0.0F, 24.0F) + 3.14159F, -o, 0.02F * this.kn * sin(this.T * 60.0F + i), U * 1.05F, -1, -1.0F, 0);
         if (o < 0.5F) {
            boolean soul = this.fl == 2 || this.fl == 3 || this.fl == 5;
            this.fire(x, 46.0F * U * 1.05F - 0.1F, z, 0.75F, 0.8F + 0.5F * this.sp + 0.9F * this.kn, soul, 1.0F - o * 2.0F);
         }
      }
      // Blöcke lösen sich aus dem Boden und kreisen um den Altar
      if (this.S > 0.3F) {
         float up = this.post >= 0.0F ? 1.0F : c01(this.sp * 0.5F + Math.max(0.0F, this.u) * 0.6F);
         for (int i = 0; i < 16; i++) {
            float l = out(up * 1.6F - i * 0.04F);
            double an = i * Math.PI / 8.0 + this.T * 0.15F * l + Math.max(0.0F, this.u) * 1.5F;
            float R = 3.0F + 1.2F * rnd(i + 60) + (this.post > 0.0F ? this.post * 6.0F : 0.0F);
            float x = cos(an) * R;
            float z = 24.0F + sin(an) * R;
            float wd = 0.2F + 0.26F * rnd(i + 80);
            // vor dem Altar freie Sicht auf die Boss-Aktion
            if (s.depth(x, z) < s.depth(0.0F, 24.0F) - 0.6F && Math.abs(x) < 1.9F) {
               continue;
            }
            float y = -wd * 0.35F + l * (0.4F + 2.0F * rnd(i + 90)) + 0.12F * l * sin(this.T * 2.0F + i) - (this.post > 0.0F ? 3.0F * this.post * this.post : 0.0F);
            if (y > -wd) {
               s.at(x, z);
               float r = l * (0.6F + this.T * (0.4F + rnd(i + 70)));
               s.cube(x, y, z, wd, wd, wd, r, r * 0.7F + i, r * 0.4F, this.chunk, this.chunk, -1, false);
            }
         }
      }
   }

   // ---------------------------------------------------------------- Boss

   private static float fade(float v, float a, float b) {
      return c01((v - a) / (b - a));
   }

   private void bossDraw() {
      if (this.S < 0.0F || this.post > 1.7F) {
         return;
      }
      Stage s = this.s;
      Stage.Model m = this.boss;
      float t = this.S;
      float rise = out(t / 1.5F);
      float H = HEIGHT[this.fl] * (this.golden ? 0.93F : 1.0F);
      float k = H / (this.fl == 4 ? 32.0F : this.fl == 7 ? 29.0F : 32.0F);
      float y = -H * 1.1F * (1.0F - rise);
      float z = this.fl == 6 ? 30.2F : 29.0F;
      float yaw = 0.12F * sin(t * 0.6F);
      float pitch = 0.0F;
      float br = sin(t * 2.2F);
      float rage = Math.min(1.0F, this.kn);
      float act = this.u < 0.0F ? 0.0F : c01(this.u);
      float quake = (rage * 0.05F + act * 0.03F) * sin(this.T * 57.0F);
      int tint = -1;
      if (this.fl != 4 && this.fl != 7) {
         m.p("body").oy = 0.3F * br;
         m.rot("legR", 0.12F * sin(t * 2.4F), 0.0F, 0.05F);
         m.rot("legL", -0.12F * sin(t * 2.4F), 0.0F, -0.05F);
         m.rot("body", -0.03F, 0.08F * sin(t * 1.2F), 0.0F);
         m.rot("head", 0.06F * sin(t * 1.4F) + 0.12F * rage, 0.28F * sin(t * 0.7F), 0.06F * sin(t * 1.9F));
      }
      switch (this.fl) {
         case 1 -> {
            // schwingt den Staff, lacht mit wackelndem Kopf
            m.p("head").rz = 0.16F * sin(t * 5.0F);
            m.rot("armL", 0.3F + 0.25F * sin(t * 1.7F) + 1.4F * act, 0.0F, 0.2F);
            m.rot("armR", 0.9F + 0.6F * sin(t * 3.0F) + 1.0F * act, 0.0F, -0.35F);
            y += 0.18F * Math.abs(sin(t * 3.0F)) * rise;
         }
         case 2 -> {
            float cast = Math.max(rage * 0.5F, act);
            m.rot("armR", 0.5F + 1.3F * cast + 0.08F * br, 0.0F, -0.15F);
            m.rot("armL", 0.3F + 1.9F * cast, 0.0F, 0.2F + 0.5F * cast);
         }
         case 3 -> {
            m.rot("armR", 1.35F + 0.15F * br + 0.8F * act, 0.0F, 0.1F);
            m.rot("armL", 0.4F + 0.3F * sin(t * 1.8F) + 1.7F * act, 0.0F, -0.1F);
         }
         case 4 -> {
            y += (0.0F + 0.16F * sin(t * 1.7F)) * rise;
            for (int i = 0; i < 9; i++) {
               m.rot("t" + i, 0.2F * sin(t * 3.0F + i) + 0.35F, 0.0F, 0.1F * sin(t * 2.1F + i * 1.7F));
            }
            float hitK = Math.max(hitAt(this.u, 0.28F), hitAt(this.u, 0.58F));
            pitch = 0.16F * hitK + 0.05F * sin(t * 1.3F);
            tint = Stage.mix(0xFFFFFFFF, 0xFFFF6060, 0.8F * hitK);
            // Treffer oder Schlag: Maul auf, Augen auf
            int[] tex = this.a.tex("minecraft:textures/entity/ghast/" + (hitK > 0.05F || rage > 0.25F || t < 1.6F ? "ghast_shooting" : "ghast") + ".png", 64, -1);
            Stage.Part h = m.p("head");
            h.u = tex[0];
            h.v = tex[1];
         }
         case 5 -> {
            m.rot("armR", 1.35F + 0.4F * sin(t * 2.0F) + 0.5F * rage, 0.0F, 0.2F);
            m.rot("armL", 0.9F - 0.4F * sin(t * 2.0F) + 0.5F * rage, 0.0F, -0.2F);
            m.rot("body", -0.16F, 0.18F * sin(t * 1.2F), 0.0F);

         }
         case 6 -> {
            // beugt sich zum Loch, greift hinein, reißt den Drop hoch
            float reach = smooth(act / 0.7F);
            float yank = this.u >= 1.0F ? c01((this.u - 1.0F) * 5.0F) : 0.0F;
            float bend = reach * (1.0F - yank);
            m.rot("body", -0.05F - 0.95F * bend + 0.12F * yank, 0.0F, 0.0F);
            m.rot("head", 0.1F + 0.35F * bend, 0.25F * sin(t * 0.7F) * (1.0F - reach), 0.0F);
            m.rot("armL", 0.15F + 0.1F * br + 1.15F * bend + 2.6F * yank, 0.0F, 0.12F - 0.45F * bend);
            m.rot("armR", 0.45F + 0.9F * rage - 0.5F * bend, 0.0F, -0.18F - 0.35F * bend);
            y -= 1.3F * bend;
            z -= 1.5F * reach;
         }
         default -> {
            y += (0.35F + 0.2F * sin(t * 1.6F)) * rise + 0.3F * act;
            m.rot("head", 0.08F * br + 0.15F * rage, 0.25F * sin(t * 0.7F), 0.0F);
            m.rot("hR", 0.1F * br, 0.45F * sin(t * 1.3F), 0.06F);
            m.rot("hL", -0.1F * br, -0.45F * sin(t * 1.1F), -0.06F);
            m.rot("sp", 0.18F + 0.08F * br, 0.0F, 0.0F);
            m.rot("tail", 0.35F + 0.25F * sin(t * 1.8F), 0.0F, 0.0F);
            tint = Stage.mix(0xFFFFFFFF, 0xFFFF7070, 0.5F * rage);
         }
      }
      if (this.post < 0.0F) {
         this.shadow(0.0F, z, H * 0.42F, 0.8F * rise);
      }
      s.at(0.0F, z);
      s.alpha = this.post < 0.0F ? 1.0F : 1.0F - c01((this.post - 0.7F) / 0.8F);
      s.draw(m, quake, y, z, yaw, pitch, 0.0F, k, tint, this.post, this.fl * 131);
      s.alpha = 1.0F;
      this.headY = y + (this.fl == 4 ? 34.0F : 33.0F) * k + (this.golden ? 5.0F * k : 0.0F);
      if (this.post < 0.0F) {
         float ex = this.fl == 4 ? 4.2F : 2.0F;
         float ey = this.fl == 4 ? 1.6F : 4.0F;
         float ez = this.fl == 4 ? -8.6F : -5.0F;
         this.eyeAt(m, "head", -ex, ey, ez, k);
         this.eyeAt(m, "head", ex, ey, ez, k);
         if (this.fl == 7) {
            this.eyeAt(m, "hR", 0.0F, 3.0F, -3.6F, k);
            this.eyeAt(m, "hL", 0.0F, 3.0F, -3.6F, k);
         }
      }
      if (rise < 1.0F) {
         for (int i = 0; i < 4; i++) {
            this.burst(1.5F * cos(i * 1.6F), 0.0F, z - 0.6F + 0.6F * sin(i * 1.6F), 16, t - i * 0.18F, 2.2F, this.chunk, null, false, i + 70);
         }
         this.ring(0.0F, z, 1.0F + 3.0F * rise, 0.12F, AURA[this.fl], 1.0F - rise, 0.0F);
      }
   }

   private static float hitAt(float u, float at) {
      return u < at || u > at + 0.2F ? 0.0F : 1.0F - (u - at) / 0.2F;
   }

   private void eyeAt(Stage.Model m, String part, float x, float y, float z, float k) {
      float[] q = this.s.point(m, part, x, y, z);
      if (q[1] < 0.1F || this.eyes >= 4) {
         return;
      }
      this.eye[this.eyes * 3] = q[0];
      this.eye[this.eyes * 3 + 1] = q[1];
      this.eye[this.eyes * 3 + 2] = q[2];
      this.eyes++;
      if (this.fl != 1 && this.fl != 3 && this.fl != 4) {
         this.s.glow(q[0], q[1], q[2] - 0.05F, k * (1.8F + 2.2F * this.kn), AURA[this.fl], 0.45F + 0.4F * Math.min(1.0F, this.kn));
      }
   }

   // ---------------------------------------------------------------- F1 Bonzo

   private void balloon(float x, float y, float z, float k, int col, float al, float sway) {
      Stage s = this.s;
      if (z < s.camZ + 1.0F) {
         return;
      }
      s.at(x, z);
      s.alpha = al;
      s.draw(this.m1, x, y, z, sway, 0.0F, 0.12F * sin(this.T * 1.7F + x), k, 0xFF000000 | col, -1.0F, 0);
      s.beam(x, y - 7.5F * k, z, x + 0.08F * sin(this.T * 2.0F + x), y - 24.0F * k, z, 0.025F, this.w, 0xFFE0E0E0, false);
      s.glow(x - 3.0F * k, y + 3.0F * k, z - 6.0F * k, 2.4F * k, 0xFFFFFF, 0.45F * al);
      s.alpha = 1.0F;
   }

   private void circus() {
      Stage s = this.s;
      // Manegenrand
      for (int i = 0; i < 28; i++) {
         double an = i * Math.PI / 14.0;
         float x = cos(an) * 6.2F;
         float z = 24.0F + sin(an) * 6.2F;
         if (z < s.camZ + 1.2F || Math.abs(x) < 2.2F && z < 24.0F) {
            continue;
         }
         s.at(x, z);
         int[] t = this.wall[i & 1];
         s.cube(x, 0.22F + this.wave(x, z), z, 1.0F, 0.45F, 0.6F, 0.0F, (float)(-an) + 1.5708F, 0.0F, t, t, -1, false);
      }
      // Lichterketten quer durchs Zelt
      for (int j = 0; j < 4; j++) {
         float z = 22.0F + j * 5.0F;
         for (int i = 0; i < 17; i++) {
            float f = i / 16.0F;
            float x = -8.6F + 17.2F * f;
            float y = 6.6F - 1.5F * sin(f * Math.PI) + 0.06F * sin(this.T * 2.0F + i + j);
            if (z < s.camZ + 3.0F) {
               continue;
            }
            s.at(x, z);
            boolean on = (int)(this.T * 4.0F + i) % 3 != 0;
            int c = PARTY[(i + j) % 6];
            s.cube(x, y, z, 0.16F, 0.2F, 0.16F, 0.0F, 0.0F, 0.0F, this.w, this.w, Stage.shade(0xFF000000 | c, on ? 1.0F : 0.45F), true);
            if (on) {
               s.glow(x, y, z, 0.42F, c, 0.55F);
            }
            if (i > 0) {
               float g = (i - 1) / 16.0F;
               s.beam(-8.6F + 17.2F * g, 6.75F - 1.5F * sin(g * Math.PI), z, x, y + 0.12F, z, 0.03F, this.w, 0xFF302028, false);
            }
         }
      }
      // Zeltdach: Stoffbahnen laufen zur Spitze
      for (int i = 0; i < 14; i++) {
         float x0 = -9.0F + i * 18.0F / 14.0F;
         float x1 = x0 + 18.0F / 14.0F;
         s.key(s.depth(0.0F, 41.0F) + 1.0F);
         s.quad(x0 * 0.15F, 14.0F, 34.0F, x0, 9.8F, 42.0F, x1, 9.8F, 42.0F, x1 * 0.15F, 14.0F, 34.0F, this.wall[i & 1], 0xFFB8A8B0, false);
      }
      // Geschenke
      for (int i = 0; i < 10; i++) {
         float x = (i % 2 == 0 ? -1.0F : 1.0F) * (6.7F + 1.3F * rnd(i + 5));
         float z = 19.0F + i * 2.1F;
         if (z < s.camZ + 1.5F) {
            continue;
         }
         s.at(x, z);
         this.shadow(x, z, 0.8F, 0.5F);
         float hop = 0.4F * Math.max(0.0F, sin(this.T * 5.0F + i)) * this.kn;
         s.draw(this.m3, x, hop, z, rnd(i) * 3.0F, 0.0F, 0.0F, U * (0.9F + 0.5F * rnd(i + 9)), 0xFF000000 | PARTY[i % 6], -1.0F, 0);
      }
      // aufsteigende Ballons
      for (int i = 0; i < 14; i++) {
         float ph = (this.T * 0.12F + rnd(i + 30102)) % 1.0F;
         float x = (rnd(i + 30100) - 0.5F) * 15.0F;
         float z = 26.0F + rnd(i + 30101) * 13.0F;
         if (Math.abs(x) < 3.0F && z < 31.0F) {
            x = Math.signum(x) * (3.4F + rnd(i));
         }
         this.balloon(x + 0.3F * sin(this.T * 1.3F + i), ph * 10.0F, z, U * 0.95F, PARTY[i % 6], Math.min(1.0F, (1.0F - ph) * 4.0F), i);
      }
      // Konfetti
      for (int i = 0; i < 60; i++) {
         float ph = (this.T * (0.12F + 0.1F * rnd(i + 200)) + rnd(i + 201)) % 1.0F;
         float x = (rnd(i + 202) - 0.5F) * 16.0F;
         float z = s.camZ + 3.0F + rnd(i + 203) * 20.0F;
         s.at(x, z);
         float r = this.T * 5.0F + i;
         s.cube(x + 0.4F * sin(this.T * 2.0F + i), 8.0F * (1.0F - ph), z, 0.12F, 0.02F, 0.18F, r, r * 0.6F, i, this.w, this.w, 0xFF000000 | PARTY[i % 6], true);
      }
      // Aktion: der Geschenk-Ballon steigt auf und platzt
      if (this.u >= 0.0F && this.post < 0.0F) {
         float u = this.u;
         float m = smooth(u / 0.8F);
         float inf = 1.0F + 0.55F * c01((u - 0.72F) / 0.28F) * c01((u - 0.72F) / 0.28F);
         float jit = u > 0.8F ? (rnd((int)(this.T * 33.0F)) - 0.5F) * 0.6F * (u - 0.8F) : 0.0F;
         float x = 1.6F * (1.0F - m) + 0.25F * sin(u * 9.0F) * m + jit;
         float y = 3.8F * (1.0F - m) + 3.4F * m + 0.15F * sin(u * 14.0F);
         float z = 28.0F - 2.5F * m;
         float k = U * 1.15F * inf;
         s.at(x, z - 0.3F);
         s.draw(this.m1, x, y, z, u * 3.0F, 0.0F, 0.08F * sin(u * 11.0F), k, 0xFFFFD830, -1.0F, 0);
         s.glow(x, y, z - 0.6F, 1.3F * inf, 0xFFE070, 0.5F);
         s.beam(x, y - 8.0F * k, z, x + 0.1F * sin(u * 11.0F), y - 1.75F, z, 0.05F, this.w, 0xFFF0F0F0, false);
         s.draw(this.m2, x + 0.1F * sin(u * 11.0F), y - 2.6F, z, this.T * 1.2F, 0.0F, 0.0F, U * 1.1F, 0xFFE02040, -1.0F, 0);
      }
      if (this.post >= 0.0F) {
         this.burst(0.0F, 3.4F, 25.5F, 110, this.post, 4.2F, null, PARTY, true, 11);
         s.at(0.0F, 25.2F);
         s.glow(0.0F, 3.4F, 25.2F, 2.0F + 5.0F * this.post, 0xFFE070, 1.0F - this.post * 1.4F);
      }
   }

   // ---------------------------------------------------------------- F2 Scarf

   private void crypt() {
      Stage s = this.s;
      for (int i = 0; i < 8; i++) {
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         float z = 19.0F + i / 2 * 6.2F;
         if (z < s.camZ + 1.0F) {
            continue;
         }
         float x = side * 7.9F;
         // Särge öffnen sich mit der Beschwörung
         float o = smooth(this.sp * 2.2F - i * 0.12F);
         this.m5.rot("lid", 0.0F, 1.9F * o + 0.05F * sin(this.T * 20.0F + i) * this.kn, 0.0F);
         this.shadow(x, z, 1.3F, 0.6F);
         s.at(x, z);
         s.draw(this.m5, x, 0.05F, z, side < 0.0F ? -1.5708F : 1.5708F, U * 1.25F);
         s.glow(x - side * 0.4F, 1.5F, z, 1.2F, 0x40FFE0, 0.35F * o);
         // Kerzen
         for (int c = 0; c < 4; c++) {
            float cx = side * (6.2F + 0.45F * rnd(i * 4 + c));
            float cz = z + 1.6F + 0.38F * c;
            float h = 0.25F + 0.35F * rnd(i * 4 + c + 9);
            s.at(cx, cz);
            s.cube(cx, h / 2.0F, cz, 0.14F, h, 0.14F, 0.0F, 0.0F, 0.0F, this.w, this.w, 0xFFE8D8B0, false);
            s.cube(cx, h + 0.07F, cz, 0.05F, 0.13F, 0.05F, 0.0F, 0.0F, 0.0F, this.w, this.w, 0xFFFFE080, true);
            s.glow(cx, h + 0.08F, cz, 0.4F, 0xFFA040, 0.5F + 0.12F * sin(this.T * 14.0F + c + i));
         }
      }
      // schwebende Totenschädel
      for (int i = 0; i < 7; i++) {
         double an = this.T * 0.35F + i * 0.9F;
         float x = cos(an) * 7.0F;
         float z = 31.0F + sin(an) * 5.0F;
         float y = 4.4F + 0.5F * sin(this.T * 1.3F + i) + 0.3F * (i % 3);
         s.at(x, z);
         s.draw(this.m6, x, y, z, face(x, z, s.camX, s.camZ), 0.0F, 0.15F * sin(this.T + i), U * 1.2F, 0xFFE8E0D0, -1.0F, 0);
         this.fire(x, y - 0.1F, z + 0.15F, 0.7F, 0.9F, true, 0.7F);
      }
      // Bodennebel
      for (int i = 0; i < 16; i++) {
         float x = (rnd(i + 400) * 24.0F + this.T * (0.3F + 0.3F * rnd(i + 401))) % 24.0F - 12.0F;
         float z = 19.0F + rnd(i + 402) * 18.0F;
         s.at(x, z);
         s.glow(x, 0.3F, z, 1.8F + rnd(i + 403), 0x903848, 0.13F);
      }
      // Diener kreisen und spiralen bei der Aktion in den Kreis
      float cv = this.u < 0.0F ? 0.0F : c01(this.u) * c01(this.u);
      Stage.Model[] sv = {this.m1, this.m2, this.m3, this.m4};
      float in = out((this.S - 0.4F) / 1.2F);
      if (this.S > 0.4F && this.post < 0.0F) {
         for (int i = 0; i < 4; i++) {
            double an = this.S * (0.7F + 3.0F * cv) + i * Math.PI / 2.0;
            float x = cos(an) * 4.6F * (1.0F - cv);
            float z = (29.0F + sin(an) * 3.0F) * (1.0F - cv) + 25.5F * cv;
            float k = U * 1.2F * (1.0F - 0.7F * cv);
            float y = -3.2F * (1.0F - in) + 1.8F * sin(cv * Math.PI) + 0.1F;
            Stage.Model m = sv[i];
            float w = sin(this.T * 7.0F + i);
            m.rot("legR", 0.6F * w, 0.0F, 0.0F);
            m.rot("legL", -0.6F * w, 0.0F, 0.0F);
            m.rot("armR", 1.3F + 0.2F * w, 0.0F, 0.0F);
            m.rot("armL", i == 0 || i == 3 ? 1.3F : 0.4F - 0.3F * w, 0.0F, 0.0F);
            this.shadow(x, z, 0.9F, 0.55F * in);
            this.ring(x, z, 0.75F, 0.07F, 0xFF3030, 0.8F * in * (1.0F - cv), 0.0F);
            s.at(x, z);
            s.draw(m, x, y, z, cv > 0.02F ? this.T * 6.0F * cv + (float)an : face(x, z, 0.0F, 22.0F), 0.0F, 0.0F, k, -1, -1.0F, 0);
            s.glow(x, y + 1.4F, z, 1.1F, 0xFF3040, 0.15F + 0.5F * cv);
         }
      }
      // Beschwörungskreis
      float k = this.post < 0.0F ? 1.0F : 1.0F - c01(this.post / 1.2F);
      if (this.u >= 0.0F && k > 0.0F) {
         float R = 0.6F + 2.0F * out(this.u);
         float tr = this.u * 2.0F;
         s.blot(0.0F, 25.5F, R * 1.5F, 0xFF2030, 0.55F * k, 2);
         this.ring(0.0F, 25.5F, R, 0.1F, 0xFF5050, 0.95F * k, tr);
         this.ring(0.0F, 25.5F, R * 0.76F, 0.06F, 0xFF2020, 0.9F * k, -tr);
         for (int i = 0; i < 5; i++) {
            double a0 = i * Math.PI * 2.0 / 5.0 + tr;
            double a1 = (i + 2) * Math.PI * 2.0 / 5.0 + tr;
            this.strip(cos(a0) * R * 0.78F, 25.5F + sin(a0) * R * 0.78F, cos(a1) * R * 0.78F, 25.5F + sin(a1) * R * 0.78F, 0.07F, 0xFF6060, 0.85F * k);
         }
      }
      if (this.post >= 0.0F && this.post < 1.2F) {
         float q = 1.0F - this.post / 1.2F;
         s.at(0.0F, 25.5F);
         s.beam(0.0F, 0.0F, 25.5F, 0.0F, 16.0F, 25.5F, 2.2F * q, this.w, Stage.col(0xFF3040, 0.45F * q), true);
         s.beam(0.0F, 0.0F, 25.5F, 0.0F, 16.0F, 25.5F, 0.8F * q, this.w, Stage.col(0xFFFFFF, 0.85F * q), true);
         this.burst(0.0F, 0.3F, 25.5F, 60, this.post, 4.6F, this.a.block("bone_block_side"), null, false, 23);
      }
   }

   // ---------------------------------------------------------------- F3 Professor

   private void guardian(float x, float y, float z, float yaw, float pitch, float k, int i) {
      Stage.Model m = this.m1;
      for (int j = 0; j < 12; j++) {
         m.p("spike" + j).sc = 1.0F + 0.25F * sin(this.T * 3.0F + j * 1.3F + i);
      }
      float wag = sin(this.T * 5.0F + i);
      m.rot("tail0", 0.0F, 0.16F * wag, 0.0F);
      m.rot("tail1", 0.0F, 0.3F * wag, 0.0F);
      m.rot("tail2", 0.0F, 0.35F * wag, 0.0F);
      this.s.at(x, z);
      this.s.draw(m, x, y - 8.0F * k, z, yaw, pitch, 0.0F, k, -1, -1.0F, 0);
   }

   private void lab() {
      Stage s = this.s;
      int[] gl = this.a.block("light_blue_stained_glass");
      int[] sl = this.a.frame("sea_lantern", (int)(this.T * 3.0F));
      // Wassertanks mit Proben
      for (int i = 0; i < 6; i++) {
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         float x = side * 7.2F;
         float z = 20.5F + i / 2 * 7.0F;
         if (z < s.camZ + 2.0F) {
            continue;
         }
         this.shadow(x, z, 1.6F, 0.6F);
         s.at(x, z);
         s.cube(x, 0.25F, z, 2.0F, 0.5F, 2.0F, 0.0F, 0.0F, 0.0F, this.beam, sl, -1, false);
         s.cube(x, 3.95F, z, 2.0F, 0.4F, 2.0F, 0.0F, 0.0F, 0.0F, this.beam, this.beam, -1, false);
         s.glow(x, 2.0F, z, 2.2F, 0x40C8FF, 0.45F);
         this.guardian(x, 2.1F + 0.25F * sin(this.T * 1.4F + i), z, this.T * 0.6F + i, 0.0F, U * 0.62F, i);
         for (int b = 0; b < 6; b++) {
            float ph = (this.T * (0.3F + 0.2F * rnd(i * 6 + b)) + rnd(i * 6 + b + 50)) % 1.0F;
            s.key(s.depth(x, z) - 0.7F);
            s.cube(x + (rnd(i * 6 + b + 60) - 0.5F) * 1.4F, 0.6F + 3.0F * ph, z - 0.6F, 0.09F, 0.09F, 0.09F, 0.0F, 0.0F, 0.0F, this.w, this.w, 0xB0D8F8FF, true);
         }
         s.key(s.depth(x, z) - 1.0F);
         for (int h = 0; h < 3; h++) {
            float y = 0.5F + h * 1.12F;
            s.quad(x - 0.95F, y + 1.12F, z - 0.98F, x - 0.95F, y, z - 0.98F, x + 0.95F, y, z - 0.98F, x + 0.95F, y + 1.12F, z - 0.98F, gl, 0x9080D8FF, true);
            s.quad(x - side * 0.98F, y + 1.12F, z - 0.95F, x - side * 0.98F, y, z - 0.95F, x - side * 0.98F, y, z + 0.95F, x - side * 0.98F, y + 1.12F, z + 0.95F, gl, 0x9080D8FF, true);
         }
      }
      // Labortische mit blubbernden Kolben
      for (int i = 0; i < 4; i++) {
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         float x = side * 5.0F;
         float z = 31.0F + i / 2 * 5.5F;
         this.shadow(x, z, 1.3F, 0.5F);
         s.at(x, z);
         s.cube(x, 0.95F, z, 2.0F, 0.14F, 1.0F, 0.0F, 0.0F, 0.0F, this.trim, this.trim, -1, false);
         for (int j = 0; j < 4; j++) {
            s.cube(x + (j % 2 == 0 ? -0.85F : 0.85F), 0.45F, z + (j < 2 ? -0.4F : 0.4F), 0.12F, 0.9F, 0.12F, 0.0F, 0.0F, 0.0F, this.beam, this.beam, -1, false);
         }
         s.key(s.depth(x, z) - 0.6F);
         for (int j = 0; j < 3; j++) {
            int c = PARTY[(i + j * 2) % 6];
            float fx = x - 0.6F + j * 0.6F;
            s.cube(fx, 1.2F, z, 0.3F, 0.34F, 0.3F, 0.0F, 0.6F, 0.0F, this.w, this.w, Stage.col(c, 0.85F), true);
            s.cube(fx, 1.47F, z, 0.12F, 0.24F, 0.12F, 0.0F, 0.6F, 0.0F, this.w, this.w, 0xC0E0F4FF, true);
            s.glow(fx, 1.25F, z, 0.45F, c, 0.5F);
            float ph = (this.T * 0.8F + j * 0.3F + i * 0.2F) % 1.0F;
            s.glow(fx, 1.6F + ph, z, 0.12F + 0.12F * ph, c, 0.6F * (1.0F - ph));
         }
      }
      // Tesla-Bögen zwischen den hinteren Säulen
      int beat = (int)(this.T * 14.0F);
      if (this.S > 0.0F && (beat % 9 < 3 || this.kn > 0.2F)) {
         s.key(s.depth(0.0F, 30.0F));
         this.bolt(-4.4F, 3.6F, 27.6F, 4.4F, 3.6F, 27.6F, beat, 0.04F, 0x60E0FF, 0.7F);
      }
      // vier Wächter um den Professor
      if (this.S > 0.0F) {
         float in = out(this.S / 1.6F);
         float ts = this.S;
         float e = this.u < 0.0F ? 0.0F : c01(this.u) * c01(this.u);
         float cyc = ts % 1.6F;
         float idle = cyc < 0.7F ? sin(cyc / 0.7F * Math.PI) : 0.0F;
         for (int i = 0; i < 4 && this.post < 0.9F; i++) {
            double an = ts * 0.9F + i * Math.PI / 2.0;
            float x = cos(an) * 3.7F;
            float z = 28.6F + sin(an) * 2.3F;
            float y = -3.0F + 6.4F * in + 0.4F * sin(ts * 1.6F + i);
            // vor dem Professor steigen sie hoch, damit er sichtbar bleibt
            y += 2.3F * in * smooth(1.0F - Math.abs(x) / 2.6F) * (z < 28.6F ? 1.0F : 0.6F);
            float tx = 0.0F;
            float ty = 2.6F;
            float tz = 25.5F;
            if (this.u < 0.0F) {
               tx = (rnd(i + (int)(ts / 1.6F) * 7) - 0.5F) * 6.0F;
               ty = 0.0F;
               tz = 21.0F + i;
            }
            if (this.post >= 0.0F) {
               // der Knall wirft sie weg
               x += cos(an) * this.post * 9.0F;
               z += sin(an) * this.post * 6.0F;
               y += this.post * 4.0F - 6.0F * this.post * this.post;
            }
            float d = (float)Math.hypot(x - tx, z - tz);
            float k = U * 1.05F;
            this.guardian(x, y, z, face(x, z, tx, tz), (float)Math.atan2(ty - y, d) + this.post * (this.post > 0.0F ? 6.0F : 0.0F), k, i);
            float al = this.u >= 0.0F ? (this.post < 0.0F ? 0.5F + 0.5F * e : 0.0F) : idle * in;
            if (al > 0.02F) {
               float f = 0.55F / Math.max(0.6F, d);
               float ex = x + (tx - x) * f;
               float ey = y + (ty - y) * f;
               float ez = z + (tz - z) * f;
               this.ray(ex, ey, ez, tx, ty, tz, 0.05F + 0.12F * e, this.u >= 0.0F ? Stage.mix(0xFFB060FF, 0xFF80FFFF, e) & 0xFFFFFF : 0xB060FF, al);
               s.glow(ex, ey, ez, 0.5F, 0xC080FF, 0.7F * al);
               s.glow(tx, ty + 0.05F, tz, 0.6F, 0x80FFFF, 0.7F * al);
            }
         }
         if (this.u >= 0.0F && this.post < 0.0F) {
            s.at(0.0F, 25.2F);
            float r = 0.25F + 0.75F * e;
            for (int i = 0; i < 3; i++) {
               float q = r * (0.9F - i * 0.2F);
               s.cube(0.0F, 2.6F, 25.5F, q, q, q, this.T * (2.0F + i), this.T * (3.0F - i), i, this.w, this.w, Stage.col(i == 0 ? 0x60D0FF : i == 1 ? 0xB070FF : 0xFFFFFF, 0.35F + 0.25F * i), true);
            }
            s.glow(0.0F, 2.6F, 25.2F, 1.0F + 2.0F * e, 0x80E8FF, 0.4F + 0.5F * e);
            for (int i = 0; i < 5; i++) {
               int q = i + (int)(this.T * 16.0F) * 9;
               double an = rnd(q) * Math.PI * 2.0;
               float l = (0.7F + 1.4F * e) * (0.4F + rnd(q + 1));
               this.bolt(0.0F, 2.6F, 25.4F, cos(an) * l, 2.6F + sin(an) * l, 25.4F, q, 0.02F, 0x80E0FF, 0.8F * e);
            }
         }
      }
      if (this.post >= 0.0F) {
         this.burst(0.0F, 2.6F, 25.5F, 70, this.post, 4.6F, this.a.block("sea_lantern"), null, true, 31);
         this.burst(0.0F, 2.6F, 25.5F, 40, this.post, 3.4F, gl, null, true, 37);
         s.at(0.0F, 25.2F);
         s.glow(0.0F, 2.6F, 25.2F, 2.0F + 6.0F * this.post, 0x80F0FF, 1.0F - this.post * 1.3F);
      }
   }

   // ---------------------------------------------------------------- F4 Thorn

   private void den() {
      Stage s = this.s;
      for (int i = 0; i < 22; i++) {
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         float z = 17.5F + i / 2 * 2.3F;
         float x = side * (6.4F + 1.9F * rnd(i + 500));
         if (z < s.camZ + 1.5F) {
            continue;
         }
         this.shadow(x, z, 1.4F, 0.6F);
         s.at(x, z);
         Stage.Model m = i % 5 == 0 ? this.m3 : i % 5 == 3 ? this.m4 : i % 2 == 0 ? this.m5 : this.m6;
         s.draw(m, x, 0.0F, z, rnd(i + 501) * 6.0F, 0.0F, 0.02F * sin(this.T * 1.3F + i), U * (1.3F + 0.6F * rnd(i + 502)), -1, -1.0F, 0);
      }
      // Riesenpilze
      int[] cap = this.a.block("red_mushroom_block");
      int[] stem = this.a.block("mushroom_stem");
      for (int i = 0; i < 6; i++) {
         float x = (i % 2 == 0 ? -1.0F : 1.0F) * (4.9F + 1.0F * rnd(i + 520));
         float z = 25.0F + i * 2.6F;
         float k = 0.7F + 0.7F * rnd(i + 521);
         this.shadow(x, z, 0.8F * k, 0.5F);
         s.at(x, z);
         s.cube(x, 0.45F * k, z, 0.3F * k, 0.9F * k, 0.3F * k, 0.0F, 0.0F, 0.0F, stem, stem, -1, false);
         s.cube(x, 1.05F * k, z, 1.2F * k, 0.45F * k, 1.2F * k, 0.0F, 0.0F, 0.0F, cap, cap, -1, false);
         s.cube(x, 1.35F * k, z, 0.8F * k, 0.25F * k, 0.8F * k, 0.0F, 0.0F, 0.0F, cap, cap, -1, false);
         s.glow(x, 0.9F * k, z, 1.0F, 0xFF7050, 0.22F);
      }
      // Glühwürmchen und Dunst
      for (int i = 0; i < 26; i++) {
         float x = (rnd(i + 540) - 0.5F) * 15.0F + sin(this.T * 0.7F + i) * 0.6F;
         float z = 20.0F + rnd(i + 541) * 16.0F;
         float y = 0.6F + 3.2F * rnd(i + 542) + 0.4F * sin(this.T * 1.1F + i * 2);
         s.at(x, z);
         s.glow(x, y, z, 0.16F, 0xC8FF70, 0.4F + 0.5F * sin(this.T * 2.3F + i));
         if (i % 3 == 0) {
            s.glow(x, 0.5F, z, 2.2F, 0x50A050, 0.12F);
         }
      }
      // Geisterwölfe streifen umher
      if (this.S > 0.0F) {
         float in = out(this.S / 1.5F) * (this.post >= 0.0F ? Math.max(0.0F, 1.0F - this.post) : 1.0F);
         for (int i = 0; i < 4; i++) {
            double an = this.S * 0.55F + i * 1.5708F;
            float x = cos(an) * 5.2F;
            float z = 28.5F + sin(an) * 3.4F;
            float w = this.T * 9.0F + i;
            for (int l = 0; l < 4; l++) {
               this.m2.rot(new String[]{"legFR", "legBL", "legFL", "legBR"}[l], 0.8F * sin(w + (l < 2 ? 0.0F : 3.14F)), 0.0F, 0.0F);
            }
            s.at(x, z);
            s.alpha = 0.75F * in;
            s.draw(this.m2, x, 0.05F, z, face(x, z, x - sin(an), z + cos(an) * 0.65F), 0.0F, 0.0F, U * 1.3F, 0xFFA8FFC8, -1.0F, 0);
            s.alpha = 1.0F;
            s.glow(x, 0.7F, z, 1.0F, 0x70FFB0, 0.3F * in);
         }
         for (int i = 0; i < 8; i++) {
            double an = this.S * 1.7F + i * 0.785F;
            float R = 4.6F;
            float x = cos(an) * R;
            float z = 29.0F + sin(an) * 3.0F;
            float y = 3.6F + 1.2F * sin(this.S * 3.0F + i);
            if (this.post >= 0.0F) {
               x += cos(an) * 9.0F * this.post;
               y += 4.0F * this.post;
            }
            StageModels.batPose(this.m1, this.T + i * 0.13F);
            s.at(x, z);
            s.alpha = in;
            s.draw(this.m1, x, y, z, face(x, z, x - sin(an), z + cos(an)), 0.0F, 0.0F, U * 1.4F, 0xFFB0FFC0, -1.0F, 0);
            s.alpha = 1.0F;
            s.glow(x, y, z, 0.4F, 0x60FF90, 0.4F * in);
         }
      }
      // Aktion: drei Pfeile, der letzte leuchtet
      if (this.u >= 0.0F && this.post < 0.0F) {
         float[] launch = {0.0F, 0.3F, 0.62F};
         float sx = 0.5F;
         float sy = 1.1F;
         float sz = s.camZ + 2.0F;
         float ty = 3.55F;
         float tz = 28.2F;
         for (int i = 0; i < 3; i++) {
            boolean fin = i == 2;
            float p = (this.u - launch[i]) / (fin ? 0.38F : 0.28F);
            if (p < 0.0F) {
               continue;
            }
            if (p < 1.0F) {
               float[] q0 = this.arrowAt(p, i, sx, sy, sz, ty, tz);
               float[] q1 = this.arrowAt(p + 0.02F, i, sx, sy, sz, ty, tz);
               this.arrow(q0[0], q0[1], q0[2], q1[0] - q0[0], q1[1] - q0[1], q1[2] - q0[2], fin);
               if (fin) {
                  for (int k = 1; k < 10; k++) {
                     float[] q = this.arrowAt(Math.max(0.0F, p - k * 0.025F), i, sx, sy, sz, ty, tz);
                     s.at(q[0], q[2]);
                     s.glow(q[0], q[1], q[2], 0.32F * (1.0F - k * 0.09F), 0x60FF90, 0.75F * (1.0F - k * 0.1F));
                  }
               }
            } else if (!fin) {
               // steckt im Boss
               this.arrow(i == 0 ? -0.7F : 0.8F, 3.4F + 0.4F * i, 27.5F, (i == 0 ? 0.3F : -0.3F), 0.15F, 1.0F, false);
               this.burst(0.0F, ty, 27.4F, 20, (this.u - launch[i] - 0.28F) * 2.2F, 2.4F, null, new int[]{0x60FF90, 0xD0FFE0, 0xFFFFFF}, true, 41 + i);
            }
         }
      }
      if (this.post >= 0.0F) {
         this.burst(0.0F, 3.55F, 28.4F, 90, this.post, 4.8F, null, new int[]{0x60FF90, 0xB0FFD0, 0xFFFFFF, 0x30C060}, true, 47);
         s.at(0.0F, 27.0F);
         s.glow(0.0F, 3.55F, 27.0F, 2.0F + 6.0F * this.post, 0x90FFB0, 1.0F - this.post * 1.3F);
      }
   }

   private float[] arrowAt(float p, int i, float sx, float sy, float sz, float ty, float tz) {
      return new float[]{sx * (1.0F - p) + (i - 1) * 0.6F * sin(p * Math.PI), sy + (ty - sy) * p + 0.8F * sin(p * Math.PI), sz + (tz - sz) * p};
   }

   private void arrow(float x, float y, float z, float dx, float dy, float dz, boolean glow) {
      float l = (float)Math.max(1.0E-4, Math.sqrt(dx * dx + dy * dy + dz * dz));
      dx /= l;
      dy /= l;
      dz /= l;
      float ry = (float)Math.atan2(dx, dz);
      float rx = -(float)Math.asin(dy);
      Stage s = this.s;
      s.at(x, z);
      int[] wo = this.a.block("dark_oak_log");
      s.cube(x, y, z, 0.07F, 0.07F, 1.1F, rx, ry, 0.0F, wo, wo, glow ? 0xFFB0FFC8 : -1, glow);
      int[] ir = this.a.block("iron_block");
      s.cube(x + dx * 0.6F, y + dy * 0.6F, z + dz * 0.6F, 0.15F, 0.15F, 0.2F, rx, ry, 0.0F, ir, ir, glow ? 0xFFD0FFE0 : -1, glow);
      for (int i = 0; i < 2; i++) {
         s.cube(x - dx * 0.5F, y - dy * 0.5F, z - dz * 0.5F, i == 0 ? 0.26F : 0.03F, i == 0 ? 0.03F : 0.26F, 0.28F, rx, ry, 0.0F, this.w, this.w, glow ? 0xFFFFFFFF : 0xFFE8E8E8, glow);
      }
      if (glow) {
         s.glow(x, y, z, 1.0F, 0x60FF90, 0.8F);
      }
   }

   // ---------------------------------------------------------------- F5 Livid

   static float[] clone(int i, float lts) {
      double an = i * Math.PI * 2.0 / 8.0 + lts * 0.35F;
      return new float[]{cos(an) * 6.8F, 0.0F, 30.5F + sin(an) * 3.0F};
   }

   private void arena() {
      Stage s = this.s;
      int[] wo = this.a.block("white_wool");
      // Banner in den acht Livid-Farben
      for (int i = 0; i < 8; i++) {
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         float z = 21.0F + i / 2 * 5.0F;
         float x = side * 8.4F;
         if (z < s.camZ + 2.0F) {
            continue;
         }
         s.at(x, z);
         for (int j = 0; j < 5; j++) {
            float sw = 0.12F * sin(this.T * 1.6F + i + j * 0.5F) * j / 4.0F;
            s.cube(x + side * sw, 6.6F - j * 0.8F, z, 0.1F, 0.8F, 1.5F, 0.0F, 0.0F, 0.0F, wo, wo, Stage.shade(0xFF000000 | LIVID[i], j == 4 ? 0.7F : 0.95F), false);
         }
         s.cube(x, 7.1F, z, 0.18F, 0.18F, 1.9F, 0.0F, 0.0F, 0.0F, this.a.block("gold_block"), this.a.block("gold_block"), -1, false);
      }
      // Kreis mit wandernden Farben am Boden
      for (int i = 0; i < 8; i++) {
         double a0 = i * Math.PI / 4.0 + this.T * 0.2F;
         this.strip(cos(a0) * 3.4F, 24.0F + sin(a0) * 3.4F, cos(a0 + 0.7F) * 3.4F, 24.0F + sin(a0 + 0.7F) * 3.4F, 0.1F, LIVID[i], 0.55F);
      }
      // violetter Nebel
      for (int i = 0; i < 16; i++) {
         float x = (rnd(i + 600) - 0.5F) * 18.0F + sin(this.T * 0.4F + i);
         float z = 20.0F + rnd(i + 601) * 18.0F;
         s.at(x, z);
         s.glow(x, 0.4F, z, 2.0F, 0x7030A0, 0.16F);
      }
      if (this.S < 0.0F) {
         return;
      }
      float in = out(this.S / 1.4F);
      for (int i = 0; i < 8; i++) {
         float[] p = clone(i, this.lts);
         if (this.hit[i] > 1.4F) {
            continue;
         }
         Stage.Model m = this.m1;
         boolean me = i == this.real;
         float w = sin(this.T * 2.6F + i * 1.3F);
         m.rot("body", -0.14F, 0.14F * w, 0.0F);
         m.rot("head", 0.05F, 0.2F * sin(this.T + i), 0.0F);
         m.rot("armR", 1.2F + 0.35F * w, 0.0F, 0.15F);
         m.rot("armL", 0.8F - 0.35F * w, 0.0F, -0.15F);
         m.rot("legR", 0.35F, 0.0F, 0.04F);
         m.rot("legL", -0.3F, 0.0F, -0.04F);
         float al = this.hit[i] < 0.0F ? 1.0F : 1.0F - c01((this.hit[i] - 0.5F) / 0.9F);
         int c = 0xFF000000 | LIVID[i];
         if (this.hit[i] < 0.0F) {
            this.shadow(p[0], p[2], 0.9F, 0.6F * in);
         }
         s.at(p[0], p[2]);
         s.alpha = al;
         m.p("mask").tint(c);
         s.draw(m, p[0], -3.4F * (1.0F - in), p[2], face(p[0], p[2], 0.0F, 21.0F), 0.0F, 0.0F, U * 1.5F, -1, this.hit[i], i * 31 + 7);
         s.alpha = 1.0F;
         if (this.hit[i] < 0.0F) {
            s.glow(p[0], 1.9F, p[2] + 0.2F, me ? 1.9F : 1.2F, LIVID[i], me ? 0.6F : 0.22F);
         } else {
            this.burst(p[0], 1.6F, p[2], 22, this.hit[i], 2.6F, null, new int[]{LIVID[i], 0xFFFFFF}, true, 51 + i);
            if (this.hit[i] < 0.16F) {
               float q = 1.0F - this.hit[i] / 0.16F;
               s.key(s.depth(p[0], p[2]) - 1.0F);
               this.ray(p[0] - 1.3F, 3.2F, p[2] - 0.6F, p[0] + 1.3F, 0.6F, p[2] - 0.6F, 0.12F * q, 0xFFFFFF, q);
            }
         }
      }
      // der Drop huscht von Klon zu Klon
      if (this.u >= 0.0F && this.post < 0.0F) {
         float x;
         float y;
         float z;
         if (this.u < 0.76F) {
            float seg = this.u * 9.0F;
            int a0 = ((int)seg * 3 + this.real) % 8;
            float f = smooth(seg - (int)seg);
            float[] p0 = clone(a0, this.lts);
            float[] p1 = clone((a0 + 3) % 8, this.lts);
            x = p0[0] + (p1[0] - p0[0]) * f;
            y = 2.6F + 1.2F * sin(f * Math.PI);
            z = p0[2] + (p1[2] - p0[2]) * f - 0.6F;
         } else {
            float[] p = clone(this.real, this.lts);
            x = p[0];
            y = 1.7F;
            z = p[2] - 0.8F;
         }
         int c = LIVID[(int)(this.T * 10.0F) % 8];
         s.at(x, z);
         s.cube(x, y, z, 0.42F, 0.42F, 0.42F, this.T * 4.0F, this.T * 5.0F, 0.0F, this.w, this.w, Stage.col(Stage.mix(0xFF000000 | c, -1, 0.5F) & 0xFFFFFF, 1.0F), true);
         s.glow(x, y, z - 0.2F, 1.2F, c, 0.8F);
      }
      if (this.post >= 0.0F) {
         float[] p = clone(this.real, this.lts);
         this.burst(p[0], 1.5F, p[2] - 0.4F, 80, this.post, 4.4F, null, LIVID, true, 59);
      }
   }

   // ---------------------------------------------------------------- F6 Sadan

   private void tomb() {
      Stage s = this.s;
      // Terrakotta-Armee: erwacht, wenn Sadan erscheint
      float wake = smooth(this.S / 2.0F);
      for (int i = 0; i < 20; i++) {
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         int row = i / 2;
         float x = side * (6.2F + (row % 2) * 1.6F);
         float z = 19.4F + row * 2.0F;
         if (z < s.camZ + 1.6F) {
            continue;
         }
         float w = sin(this.T * 3.0F + i) * wake;
         Stage.Model m = this.m1;
         m.rot("armR", 0.4F + 1.4F * wake * Math.max(0.0F, sin(this.T * 2.0F + i * 0.7F)), 0.0F, -0.08F);
         m.rot("armL", 0.1F * w, 0.0F, 0.08F);
         m.rot("head", 0.0F, 0.25F * w, 0.0F);
         m.rot("body", 0.0F, 0.06F * w, 0.0F);
         this.shadow(x, z, 0.9F, 0.55F);
         s.at(x, z);
         s.cube(x, 0.12F, z, 1.3F, 0.25F, 1.3F, 0.0F, 0.0F, 0.0F, this.trim, this.trim, -1, false);
         float gone = this.post < 0.0F ? -1.0F : this.post - 0.08F * row;
         s.alpha = gone < 0.0F ? 1.0F : 1.0F - c01(gone / 1.2F);
         s.draw(m, x, 0.25F + 0.06F * Math.abs(w), z, face(x, z, 0.0F, 22.0F), 0.0F, 0.0F, U * 1.3F, -1, gone < 0.0F ? -1.0F : gone, i * 17);
         s.alpha = 1.0F;
         if (wake > 0.1F && gone < 0.0F) {
            s.key(s.depth(x, z) - 0.4F);
            s.glow(x - side * 0.25F, 2.45F, z - 0.3F, 0.4F, 0xFFA030, 0.6F * wake);
         }
      }
      // Goldhaufen
      int[] g = this.a.block("gold_block");
      for (int i = 0; i < 40; i++) {
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         float x = side * (4.6F + 1.3F * rnd(i + 700));
         float z = 31.0F + i / 8 * 2.2F + rnd(i + 701);
         float y = 0.12F + 0.55F * rnd(i + 702) * Math.max(0.0F, 1.0F - Math.abs(Math.abs(x) - 5.2F));
         float w = 0.16F + 0.2F * rnd(i + 703);
         s.at(x, z);
         s.cube(x, y, z, w, w * 0.6F, w, 0.3F * rnd(i), i, 0.2F, this.bit(g, i), this.bit(g, i + 1), -1, i % 5 == 0);
      }
      // Sand rieselt, Steine fallen im Schritt-Takt
      if (this.S > 0.0F) {
         float ph = this.S % 1.1F / 1.1F;
         int n = (int)(this.S / 1.1F);
         this.ring(0.0F, 30.0F, 1.5F + ph * 8.0F, 0.2F, 0xE0A060, (1.0F - ph) * 0.6F * (this.post < 0.0F ? 1.0F : 0.0F), 0.0F);
         for (int i = 0; i < 18; i++) {
            float x = (rnd(i + 30600 + n * 31) - 0.5F) * 16.0F;
            float z = 25.5F + rnd(i + 30602) * 10.0F;
            float y = 9.0F - ph * 9.0F - rnd(i + 30601) * 2.0F;
            if (y > 0.0F) {
               s.at(x, z);
               float w = 0.12F + 0.2F * rnd(i + 30603);
               s.cube(x, y, z, w, w, w, this.T * 4.0F + i, this.T * 3.0F, 0.0F, this.bit(this.chunk, i), this.bit(this.chunk, i), -1, false);
            }
         }
      }
      // Aktion: Loch reißt auf
      if (this.u >= 0.0F) {
         float open = out(this.u / 0.3F);
         float k = this.post < 0.0F ? 1.0F : 1.0F - c01((this.post - 0.8F) / 0.6F);
         float R = 1.55F * open * k;
         float heat = 0.75F + 0.25F * sin(this.T * 11.0F);
         float hz = 25.9F;
         s.blot(0.0F, hz, R * 2.1F, 0xFF8020, 0.7F * k * heat, 2);
         int[] lava = this.a.frame("lava_still", (int)(this.T * 10.0F));
         s.floor(3);
         for (int i = 0; i < 16; i++) {
            double a0 = i * Math.PI / 8.0;
            double a1 = (i + 1) * Math.PI / 8.0;
            float r0 = R * (0.92F + 0.16F * rnd(i + 710));
            float r1 = R * (0.92F + 0.16F * rnd((i + 1) % 16 + 710));
            s.quad(cos(a0) * r0, 0.04F, hz + sin(a0) * r0, 0.0F, 0.04F, hz, 0.0F, 0.04F, hz, cos(a1) * r1, 0.04F, hz + sin(a1) * r1, this.w, 0xFF1A0802, true);
            s.quad(cos(a0) * r0 * 0.7F, 0.045F, hz + sin(a0) * r0 * 0.7F, 0.0F, 0.045F, hz, 0.0F, 0.045F, hz, cos(a1) * r1 * 0.7F, 0.045F, hz + sin(a1) * r1 * 0.7F, lava, Stage.shade(-1, heat), true);
         }
         for (int i = 0; i < 9; i++) {
            double an = i * Math.PI * 2.0 / 9.0 + rnd(i + 31700);
            float l = R * (1.3F + 0.8F * rnd(i + 31701));
            this.strip(cos(an) * R * 0.9F, hz + sin(an) * R * 0.9F, cos(an + 0.12) * l, hz + sin(an + 0.12) * l, 0.08F, 0xFF9020, 0.9F * k);
         }
         // aufgeworfene Platten am Rand
         for (int i = 0; i < 12; i++) {
            double an = i * Math.PI / 6.0;
            float x = cos(an) * R * 1.12F;
            float z = hz + sin(an) * R * 1.12F;
            s.at(x, z);
            s.cube(x, 0.12F * open, z, 0.5F, 0.16F, 0.42F, 0.5F * sin(an), 0.0F, 0.5F * cos(an), this.floor[i % this.floor.length], this.floor[i % this.floor.length], -1, false);
         }
         for (int i = 0; i < 16; i++) {
            float ph = (this.u * 2.4F + rnd(i + 31800)) % 1.0F;
            float x = (rnd(i + 31801) - 0.5F) * R * 1.4F;
            s.at(x, hz);
            float w = 0.1F * (1.0F - ph);
            s.cube(x, ph * 2.6F, hz, w, w, w, ph * 6.0F, i, 0.0F, this.w, this.w, Stage.col(i % 3 == 0 ? 0xFFE080 : 0xFF8020, (1.0F - ph) * open * k), true);
         }
      }
      if (this.post >= 0.0F && this.post < 1.3F) {
         float q = 1.0F - this.post / 1.3F;
         s.at(0.0F, 25.6F);
         s.beam(0.0F, 0.0F, 25.6F, 0.0F, 16.0F, 25.6F, 2.4F * q, this.w, Stage.col(0xFFA030, 0.4F * q), true);
         s.beam(0.0F, 0.0F, 25.6F, 0.0F, 16.0F, 25.6F, 0.9F * q, this.w, Stage.col(0xFFF0C0, 0.8F * q), true);
         this.burst(0.0F, 0.2F, 25.6F, 70, this.post, 5.0F, this.chunk, null, false, 61);
         this.burst(0.0F, 0.2F, 25.6F, 30, this.post, 5.6F, g, null, true, 67);
      }
   }

   // ---------------------------------------------------------------- F7 Necron

   private void throne() {
      Stage s = this.s;
      int[] lava = this.a.frame("lava_still", (int)(this.T * 10.0F));
      // Lavafälle zwischen den Wandpfeilern
      for (int i = 0; i < 6; i++) {
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         float z = 21.0F + i / 2 * 7.0F;
         float x = side * 8.6F;
         if (z < s.camZ + 3.0F) {
            continue;
         }
         s.at(x, z);
         for (int y = 0; y < 8; y++) {
            float x1 = x - side * 0.02F;
            s.quad(x1, y + 1, z - side * -0.7F, x1, y, z - side * -0.7F, x1, y, z - side * 0.7F, x1, y + 1, z - side * 0.7F, lava, -1, true);
         }
         s.glow(x - side * 0.5F, 0.6F, z, 2.0F, 0xFF6020, 0.6F);
         s.glow(x - side * 0.5F, 4.0F, z, 2.6F, 0xFF5018, 0.3F);
      }
      // Statuen der Wither Lords: Maxor, Storm, Goldor
      int[][] lords = {{0x9040E0}, {0x40A0FF}, {0xE0C060}};
      float[][] at = {{-6.4F, 33.0F}, {6.4F, 33.0F}, {-6.4F, 38.0F}, {6.4F, 38.0F}};
      for (int i = 0; i < 4; i++) {
         int c = i < 3 ? lords[i][0] : 0xE04040;
         float x = at[i][0];
         float z = at[i][1];
         this.shadow(x, z, 1.7F, 0.6F);
         s.at(x, z);
         s.cube(x, 0.6F, z, 2.0F, 1.2F, 2.0F, 0.0F, 0.0F, 0.0F, this.beam, this.beam, -1, false);
         Stage.Model m = this.m3;
         m.rot("head", 0.1F, 0.0F, 0.0F);
         m.rot("sp", 0.15F, 0.0F, 0.0F);
         m.rot("tail", 0.4F, 0.0F, 0.0F);
         float live = c01(this.sp * 1.6F - i * 0.2F);
         s.at(x, z - 0.2F);
         s.draw(m, x, 1.1F + 0.1F * live * sin(this.T * 2.0F + i), z, face(x, z, 0.0F, 24.0F), 0.0F, 0.0F, U * 1.7F, -1, -1.0F, 0);
         s.glow(x, 3.4F, z - 0.4F, 1.6F, c, 0.2F + 0.45F * live);
      }
      // Energiekristalle auf den vorderen Säulen
      for (int i = 0; i < 2; i++) {
         float x = i == 0 ? -4.4F : 4.4F;
         float y = 4.3F + 0.15F * sin(this.T * 2.0F + i);
         this.m2.rot("g1", 0.6F, this.T, 0.0F);
         this.m2.rot("g2", 0.6F, -this.T * 1.4F, 0.4F);
         this.m2.rot("core", 0.6F, this.T * 2.0F, 0.8F);
         if (this.post < 0.0F) {
            s.at(x, 27.4F);
            s.draw(this.m2, x, y, 27.6F, 0.0F, U * 0.8F);
            s.glow(x, y, 27.3F, 1.2F, 0xFF50A0, 0.5F);
            if (this.S > 0.8F) {
               s.key(s.depth(0.0F, 28.0F));
               this.ray(x, y, 27.6F, 0.0F, 3.4F, 28.8F, 0.03F + 0.05F * this.kn, 0xFF3060, 0.35F + 0.5F * Math.min(1.0F, this.kn));
            }
         }
      }
      // Funken
      for (int i = 0; i < 40; i++) {
         float ph = (this.T * (0.15F + 0.2F * rnd(i + 800)) + rnd(i + 801)) % 1.0F;
         float x = (rnd(i + 802) - 0.5F) * 16.0F + 0.4F * sin(this.T * 2.0F + i);
         float z = 19.0F + rnd(i + 803) * 20.0F;
         s.at(x, z);
         float w = 0.09F * (1.0F - ph);
         s.cube(x, ph * 6.0F, z, w, w, w, this.T + i, this.T, 0.0F, this.w, this.w, Stage.col(i % 2 == 0 ? 0xFF7030 : 0xFFC050, 1.0F - ph), true);
      }
      if (this.S < 0.3F) {
         return;
      }
      float H = HEIGHT[7];
      // Blitze um Necron
      int beat = (int)(this.S / 0.9F);
      float lc = this.S - beat * 0.9F;
      if (lc < 0.18F && this.post < 0.0F) {
         s.key(s.depth(0.0F, 30.0F));
         this.bolt((rnd(beat + 5) - 0.5F) * 12.0F, 12.0F, 32.0F, (rnd(beat) - 0.5F) * 3.0F, H * 0.95F, 29.6F, beat * 13, 0.07F, 0xFF4060, 1.0F - lc / 0.18F);
      }
      // Wither-Schädel fliegen aus den drei Köpfen
      if (this.post < 0.0F && this.u < 0.0F) {
         for (int i = 0; i < 6; i++) {
            float tt = this.S - 0.8F + i * 0.35F - 1.75F;
            if (tt < 0.0F) {
               continue;
            }
            float ph = tt % 2.1F / 2.1F;
            int n = (int)(tt / 2.1F) * 6 + i;
            float hx = (i % 3 - 1) * 1.6F;
            float x = hx + ((rnd(n + 30700) - 0.5F) * 9.0F - hx) * ph;
            float z = 28.6F - 13.0F * ph;
            // an Altar und Drop vorbei
            if (z < 26.0F && Math.abs(x) < 1.6F) {
               x = (x < 0.0F ? -1.0F : 1.0F) * (1.6F + (26.0F - z) * 0.12F);
            }
            float y = H * 0.8F + (1.2F + rnd(n + 30701) * 3.0F - H * 0.8F) * ph;
            this.skull(x, y, z, hx, H * 0.8F, 28.6F, U * 1.0F, Math.min(1.0F, (1.0F - ph) * 4.0F), n);
         }
      }
      if (this.u >= 0.0F && this.post < 0.0F) {
         for (int i = 0; i < 6; i++) {
            float p = (this.u - i * 0.11F) / 0.35F;
            if (p >= 0.0F && p < 1.0F) {
               float hx = (i % 3 - 1) * 1.6F;
               this.skull(hx * (1.0F - p), H * 0.9F + (0.7F - H * 0.9F) * p * p, 28.6F - 3.1F * p, hx, H * 0.9F, 28.6F, U * 0.9F, 1.0F, i);
            }
         }
         float e = c01((this.u - 0.35F) / 0.65F);
         e *= e;
         s.at(0.0F, 25.2F);
         for (int i = 0; i < 3; i++) {
            float q = 0.2F + (0.95F - i * 0.25F) * e;
            s.cube(0.0F, 0.95F, 25.5F, q, q, q, this.T * (3.0F + i), this.T * (4.0F - i), i, this.w, this.w, Stage.col(i == 0 ? 0xC01030 : i == 1 ? 0xFF6080 : 0xFFFFFF, 0.4F + 0.2F * i), true);
         }
         s.glow(0.0F, 0.95F, 25.1F, 0.8F + 2.2F * e, 0xFF3050, 0.4F + 0.5F * e);
         for (int i = 0; i < 4; i++) {
            int q = i + (int)(this.T * 16.0F) * 7;
            double an = rnd(q) * Math.PI;
            this.bolt(0.0F, 0.95F, 25.3F, cos(an) * 2.0F, 0.95F + sin(an) * 2.0F, 25.3F, q, 0.02F, 0xFF5070, e);
         }
      }
      if (this.post >= 0.0F) {
         if (this.post < 0.45F) {
            int q = (int)(this.T * 15.0F);
            s.at(0.0F, 25.4F);
            for (int i = 0; i < 3; i++) {
               this.bolt((rnd(q + i * 3) - 0.5F) * 6.0F, 14.0F, 27.0F, 0.0F, 0.1F, 25.5F, q * 7 + i * 41, i == 0 ? 0.16F : 0.07F, 0xFF4060, 1.0F - this.post / 0.45F);
            }
         }
         float q = Math.min(1.0F, this.post);
         this.ring(0.0F, 25.5F, 1.0F + 8.0F * out(q), 0.25F, 0xFF5070, 1.0F - q, 0.0F);
         this.ring(0.0F, 25.5F, 0.7F + 5.6F * out(q), 0.15F, 0xFFFFFF, 0.8F * (1.0F - q), 0.0F);
         this.burst(0.0F, 0.4F, 25.5F, 70, this.post, 4.8F, this.chunk, null, false, 71);
         this.burst(0.0F, 0.4F, 25.5F, 40, this.post, 5.2F, null, new int[]{0xFF4060, 0xFFFFFF, 0xFF9060}, true, 73);
      }
   }

   private void skull(float x, float y, float z, float x0, float y0, float z0, float k, float al, int i) {
      Stage s = this.s;
      s.at(x, z);
      s.alpha = al;
      s.draw(this.m1, x, y, z, face(x, z, 2.0F * x - x0, 2.0F * z - z0), 0.0F, 0.3F * sin(this.T * 6.0F + i), k, -1, -1.0F, 0);
      s.alpha = 1.0F;
      s.glow(x, y, z, 0.9F, 0xFF3050, 0.4F * al);
      for (int j = 1; j < 6; j++) {
         float f = j * 0.05F;
         float px = x + (x0 - x) * f;
         float py = y + (y0 - y) * f;
         float pz = z + (z0 - z) * f;
         float w = 0.22F * (1.0F - j * 0.15F);
         s.at(px, pz);
         s.cube(px, py + 0.05F * sin(this.T * 9.0F + j + i), pz, w, w, w, this.T * 3.0F + j, j, 0.0F, this.w, this.w, Stage.col(0x282028, 0.7F * al), false);
      }
   }

   // ---------------------------------------------------------------- Aufdecken

   /** 3D-Explosion hinter dem Item: was zum Floor gehört, fliegt am Betrachter vorbei. t = Sekunden seit dem Aufdecken. */
   void burstBuild(float t, float mx, float my, float h) {
      Stage s = this.s;
      s.begin();
      s.camX = 0.0F;
      // der Boden der Bühne (y = 0) schneidet Modelle ab: deshalb alles um 100 angehoben
      s.camY = 100.0F;
      s.camZ = 0.0F;
      s.cosY = 1.0F;
      s.sinY = 0.0F;
      s.cxS = mx;
      s.horS = my;
      s.fS = h * 0.95F;
      s.light(0.0F, 100.0F, 7.0F, this.golden ? 0xFFD24A : AURA[this.fl], 2.2F * Math.max(0.2F, 1.0F - t * 0.5F), 5.0F);
      for (int i = 0; i < 44; i++) {
         float a0 = rnd(i + 1500) * 6.283F;
         float v = 1.6F + 3.4F * rnd(i + 1520);
         float q = out(t * 0.8F) * 1.5F + t * 0.35F;
         float x = cos(a0) * v * q;
         float y = sin(a0) * v * q * 0.75F + 100.0F - 0.55F * t * t;
         float z = 9.5F - (2.2F + 3.4F * rnd(i + 1540)) * q;
         if (z < 1.2F) {
            continue;
         }
         s.alpha = c01((2.0F - t) * 2.0F) * c01((z - 1.2F) * 1.2F);
         s.at(x, z);
         float r = t * (2.0F + 4.0F * rnd(i + 1560)) * (i % 2 == 0 ? 1.0F : -1.0F) + i;
         if (i % 3 != 0) {
            float w = 0.14F + 0.22F * rnd(i + 1580);
            boolean party = this.fl == 1 || this.fl == 5;
            int[] tx = party ? this.w : i % 6 == 1 ? this.bit(this.chunk, i) : this.chunk;
            int c = party ? 0xFF000000 | (this.fl == 1 ? PARTY[i % 6] : LIVID[i % 8]) : -1;
            s.cube(x, y, z, w, party ? w * 0.3F : w, w, r, r * 0.7F, i, tx, tx, c, party);
            continue;
         }
         switch (this.fl) {
            case 1 -> s.draw(i % 2 == 0 ? this.m1 : this.m3, x, y, z, r * 0.5F, 0.3F * sin(r), 0.3F * sin(r * 0.7F), U * 0.8F, 0xFF000000 | PARTY[i % 6], -1.0F, 0);
            case 2 -> {
               s.draw(this.m6, x, y, z, 0.6F * sin(r), 0.4F * sin(r * 0.7F), r * 0.3F, U * 1.2F, 0xFFE8E0D0, -1.0F, 0);
               s.glow(x, y, z, 0.8F, 0xFF3040, 0.4F);
            }
            case 3 -> this.guardian(x, y, z, 0.8F * sin(r), 0.4F * sin(r * 0.8F), U * 0.9F, i);
            case 4 -> {
               StageModels.batPose(this.m1, this.T * 1.4F + i);
               s.draw(this.m1, x, y, z, 0.4F * sin(r), 0.4F, 0.4F * sin(r * 0.8F), U * 1.5F, 0xFFB0FFC0, -1.0F, 0);
               s.glow(x, y, z, 0.7F, 0x60FF90, 0.4F);
            }
            case 5 -> {
               this.m1.p("mask").tint(0xFF000000 | LIVID[i % 8]);
               s.draw(this.m1, x, y - 1.0F, z, r * 0.6F, r * 0.5F, r * 0.3F, U * 0.8F, -1, -1.0F, 0);
            }
            case 6 -> s.draw(this.m1, x, y - 1.0F, z, r * 0.6F, r * 0.5F, r * 0.3F, U * 0.8F, -1, -1.0F, 0);
            default -> {
               s.draw(this.m1, x, y, z, 0.6F * sin(r), 0.4F * sin(r * 0.7F), r * 0.2F, U * 1.3F, -1, -1.0F, 0);
               s.glow(x, y, z, 1.0F, 0xFF3050, 0.5F);
            }
         }
      }
      s.alpha = 1.0F;
   }
}
