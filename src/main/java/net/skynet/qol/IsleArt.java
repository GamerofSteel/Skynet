package net.skynet.qol;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

/**
 * Kleine Voxel-Landschaften für die Warp-Karte, isometrisch aus den Block-Texturen des Spiels gerechnet (Licht, Schatten, Wasser).
 * Reines Java ohne Minecraft-Klassen: läuft im Hintergrund und lässt sich ohne Spiel testen.
 */
final class IsleArt {
   /** Halbe Kachelbreite, halbe Kachelhöhe, Blockhöhe in Pixeln */
   static final int TW = 16;
   static final int TH = 8;
   static final int BH = 19;
   private static final int DOWN = 7;
   private static final int UP = 9;

   private record Block(String top, String side, int tintTop, int tintSide, boolean glow, boolean clear, float alpha) {
   }

   private record Sprite(int x, int y, int z, String tex, int tint, float size) {
   }

   /** Fertiges Bild; (cx, cy) = Mitte der Oberfläche darin. */
   record Art(BufferedImage img, int cx, int cy) {
   }

   private static final Map<String, Block> BLOCKS = new java.util.concurrent.ConcurrentHashMap<>();

   private static void def(String id, String top, String side, int tint, int tintSide, String flags) {
      BLOCKS.put(id, new Block(top, side, tint, tintSide, flags.contains("g"), flags.contains("c"), flags.contains("w") ? 0.72F : 1.0F));
   }

   static {
      def("grass", "grass_block_top", "grass_block_side", 0x86C95A, -1, "");
      def("jgrass", "grass_block_top", "grass_block_side", 0x62B83A, -1, "");
      def("swamp", "grass_block_top", "grass_block_side", 0x7A8F42, -1, "");
      def("snowgrass", "snow", "grass_block_snow", -1, -1, "");
      def("nylium", "crimson_nylium", "crimson_nylium_side", -1, -1, "");
      def("mycelium", "mycelium_top", "mycelium_side", -1, -1, "");
      def("hay", "hay_block_top", "hay_block_side", -1, -1, "");
      def("pumpkin", "pumpkin_top", "pumpkin_side", -1, -1, "");
      def("melon", "melon_top", "melon_side", -1, -1, "");
      def("cactus", "cactus_top", "cactus_side", -1, -1, "");
      def("farmland", "farmland_moist", "dirt", -1, -1, "");
      def("barrel", "barrel_top", "barrel_side", -1, -1, "");
      def("table", "crafting_table_top", "crafting_table_front", -1, -1, "");
      def("quartz", "quartz_block_top", "quartz_block_side", -1, -1, "");
      def("bone", "bone_block_side", "bone_block_side", -1, -1, "");
      def("water", "water_still", "water_still", 0x3F76E4, 0x3F76E4, "cw");
      def("teal", "water_still", "water_still", 0x35C4C9, 0x35C4C9, "cw");
      def("murk", "water_still", "water_still", 0x5E7A46, 0x5E7A46, "cw");
      def("lava", "lava_still", "lava_still", -1, -1, "g");
      def("magma", "magma", "magma", -1, -1, "g");
      def("glow", "glowstone", "glowstone", -1, -1, "g");
      def("lantern", "sea_lantern", "sea_lantern", -1, -1, "g");
      def("beacon", "beacon", "beacon", -1, -1, "gc");
      def("purple", "purple_stained_glass", "purple_stained_glass", -1, -1, "gcw");
      def("magenta", "magenta_stained_glass", "magenta_stained_glass", -1, -1, "gcw");
      def("glass", "glass", "glass", -1, -1, "c");
      for (String w : new String[]{"oak", "spruce", "jungle", "birch", "cherry", "mangrove"}) {
         String top = w.equals("oak") || w.equals("spruce") ? w + "_log_top" : w + "_log";
         def(w, top, w + "_log", -1, -1, "");
      }
      int[] tint = {0x5DB336, 0x5E9A62, 0x54C22C, 0x86B25A, -1, 0x7FA83E};
      int i = 0;
      for (String w : new String[]{"oak", "spruce", "jungle", "birch", "cherry", "mangrove"}) {
         def(w + "_leaves", w + "_leaves", w + "_leaves", tint[i], tint[i], "");
         i++;
      }
   }

   private static Block block(String id) {
      return BLOCKS.computeIfAbsent(id, k -> new Block(k, k, -1, -1, false, false, 1.0F));
   }

   // ---------------- Bauen ----------------

   private final int n;
   private final int c;
   private final Block[][][] v;
   private final List<Sprite> sprites = new ArrayList<>();
   private final Random r;
   private final Function<String, BufferedImage> tex;
   private final Map<String, int[]> cache = new HashMap<>();

   private IsleArt(int n, long seed, Function<String, BufferedImage> tex) {
      this.n = n;
      this.c = n / 2;
      this.v = new Block[n][DOWN + UP][n];
      this.r = new Random(seed);
      this.tex = tex;
   }

   private Block at(int x, int y, int z) {
      int h = y + DOWN;
      return x < 0 || z < 0 || h < 0 || x >= this.n || z >= this.n || h >= DOWN + UP ? null : this.v[x][h][z];
   }

   private void set(int x, int y, int z, String id) {
      int h = y + DOWN;
      if (x >= 0 && z >= 0 && h >= 0 && x < this.n && z < this.n && h < DOWN + UP) {
         this.v[x][h][z] = id == null ? null : block(id);
      }
   }

   private void box(int x0, int y0, int z0, int x1, int y1, int z1, String id) {
      for (int x = x0; x <= x1; x++) {
         for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
               this.set(x, y, z, id);
            }
         }
      }
   }

   /** Höchster Block der Spalte, -99 = leer. */
   private int ground(int x, int z) {
      for (int y = UP - 1; y >= -DOWN; y--) {
         if (this.at(x, y, z) != null) {
            return y;
         }
      }
      return -99;
   }

   /** Pflanze auf den Boden der Spalte. */
   private void plant(int x, int z, String tex, int tint, float size) {
      int y = this.ground(x, z);
      if (y >= 0 && y < 6) {
         this.sprites.add(new Sprite(x, y + 1, z, tex, tint, size));
      }
   }

   /** Grundkörper: Oberfläche y = 0, darunter nach unten spitz zulaufend. */
   private void base(String top, String sub, String rock, String rock2, float depth, String... ore) {
      double phase = this.r.nextDouble() * 6.0;
      for (int x = 0; x < this.n; x++) {
         for (int z = 0; z < this.n; z++) {
            double a = Math.atan2(z - this.c, x - this.c);
            double rad = this.c + 0.35 + 0.45 * Math.sin(a * 3.0 + phase) + 0.25 * Math.sin(a * 5.0 - phase);
            double d = Math.hypot(x - this.c, z - this.c) / rad;
            if (d > 1.0) {
               continue;
            }
            int deep = 1 + (int)Math.round((1.0 - Math.pow(d, 1.5)) * depth + this.r.nextDouble() * 1.1 * (1.0 - d * 0.6));
            for (int y = 0; y >= -Math.min(deep, DOWN - 1); y--) {
               String id = y == 0 ? top : y == -1 ? sub : this.r.nextInt(3) == 0 ? rock2 : rock;
               if (y < -1 && ore.length > 0 && this.r.nextInt(6) == 0) {
                  id = ore[this.r.nextInt(ore.length)];
               }
               this.set(x, y, z, id);
            }
         }
      }
   }

   /** Hügel auf vorhandenem Boden. */
   private void hill(double hx, double hz, double rad, double h, String top, String in) {
      for (int x = 0; x < this.n; x++) {
         for (int z = 0; z < this.n; z++) {
            double d = Math.hypot(x - hx, z - hz) / rad;
            int up = (int)Math.round((1.0 - d) * h);
            if (d < 1.0 && up > 0 && this.at(x, 0, z) != null) {
               this.set(x, 0, z, in);
               for (int y = 1; y <= up; y++) {
                  this.set(x, y, z, y == up ? top : in);
               }
            }
         }
      }
   }

   private void pool(double hx, double hz, double rad, String liquid, String shore) {
      for (int x = 1; x < this.n - 1; x++) {
         for (int z = 1; z < this.n - 1; z++) {
            double d = Math.hypot(x - hx, z - hz);
            if (this.at(x, 0, z) == null || this.at(x + 1, 0, z) == null || this.at(x, 0, z + 1) == null) {
               continue;
            }
            if (d <= rad) {
               this.set(x, 0, z, liquid);
               this.set(x, -1, z, shore);
            } else if (d <= rad + 0.9) {
               this.set(x, 0, z, shore);
            }
         }
      }
   }

   private void tree(int x, int z, int h, String wood) {
      int y = this.ground(x, z) + 1;
      if (y < 1) {
         return;
      }
      String l = wood + "_leaves";
      if (wood.equals("spruce")) {
         for (int i = 1; i <= h; i++) {
            int rad = i == h ? 0 : (h - i) % 2 == 1 ? 1 : i <= 2 ? 2 : 1;
            for (int a = -rad; a <= rad; a++) {
               for (int b = -rad; b <= rad; b++) {
                  if (Math.abs(a) + Math.abs(b) <= rad) {
                     this.set(x + a, y + i, z + b, l);
                  }
               }
            }
         }
      } else {
         for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
               this.set(x + a, y + h - 1, z + b, l);
               if (Math.abs(a) + Math.abs(b) < 2) {
                  this.set(x + a, y + h, z + b, l);
               }
            }
         }
      }
      for (int i = 0; i < h; i++) {
         this.set(x, y + i, z, wood);
      }
   }

   /** Haus mit Satteldach (First entlang x). */
   private void house(int x, int z, int w, int d, int h, String wall, String post, String roof) {
      this.box(x, 1, z, x + w - 1, h, z + d - 1, wall);
      for (int y = 1; y <= h; y++) {
         this.set(x, y, z, post);
         this.set(x + w - 1, y, z, post);
         this.set(x, y, z + d - 1, post);
         this.set(x + w - 1, y, z + d - 1, post);
      }
      this.set(x + w / 2, h > 1 ? 2 : 1, z + d - 1, "glow");
      for (int i = 0; i <= d / 2; i++) {
         this.box(x, h + 1 + i, z + i, x + w - 1, h + 1 + i, z + d - 1 - i, roof);
      }
   }

   private void scatter(int count, String tex, int tint, float size) {
      for (int i = 0; i < count; i++) {
         int x = 1 + this.r.nextInt(this.n - 2);
         int z = 1 + this.r.nextInt(this.n - 2);
         if (this.ground(x, z) == 0 && this.at(x, 0, z).alpha == 1.0F && this.sprites.stream().noneMatch(s -> s.x == x && s.z == z)) {
            this.plant(x, z, tex, tint, size);
         }
      }
   }

   private void build(String isle) {
      int g = 0x86C95A;
      switch (isle) {
         case "Hub" -> {
            this.base("grass", "dirt", "stone", "cobblestone", 4.6F, "coal_ore", "iron_block", "gold_ore");
            this.hill(3.0, 3.5, 3.6, 3.4, "grass", "stone");
            this.pool(12.0, 12.0, 2.2, "water", "sand");
            for (int i = 2; i < 15; i++) {
               this.pathAt(i, 9);
               this.pathAt(9, i);
            }
            this.box(8, 1, 8, 10, 1, 10, "stone_bricks");
            this.set(9, 1, 9, "chiseled_stone_bricks");
            this.set(9, 2, 9, "beacon");
            this.house(10, 3, 4, 3, 2, "white_terracotta", "oak", "bricks");
            this.house(3, 11, 4, 3, 2, "oak_planks", "spruce", "dark_oak_planks");
            this.box(2, 2, 2, 4, 5, 4, "stone_bricks");
            this.set(2, 6, 2, "stone_bricks");
            this.set(4, 6, 2, "stone_bricks");
            this.set(2, 6, 4, "stone_bricks");
            this.set(4, 6, 4, "stone_bricks");
            this.set(3, 4, 4, "glow");
            this.set(4, 4, 3, "glow");
            this.tree(14, 7, 3, "oak");
            this.tree(6, 14, 3, "birch");
            this.tree(7, 6, 3, "oak");
            this.scatter(16, "short_grass", g, 1.0F);
            this.scatter(6, "poppy", -1, 1.0F);
            this.scatter(6, "dandelion", -1, 1.0F);
         }
         case "The End" -> {
            this.base("end_stone", "end_stone", "end_stone", "end_stone_bricks", 3.6F, "obsidian");
            this.box(2, 1, 2, 3, 5, 3, "obsidian");
            this.box(7, 1, 2, 7, 4, 2, "obsidian");
            this.box(2, 1, 7, 2, 3, 7, "obsidian");
            this.set(2, 6, 2, "magenta");
            this.set(7, 5, 2, "magenta");
            this.set(2, 4, 7, "magenta");
            this.box(5, 1, 5, 7, 1, 7, "purpur_block");
            this.set(6, 2, 6, "dragon_egg");
         }
         case "Crimson Isle" -> {
            this.base("nylium", "netherrack", "netherrack", "blackstone", 3.8F, "magma", "gilded_blackstone");
            this.hill(2.8, 2.8, 3.4, 4.6, "blackstone", "blackstone");
            this.box(2, 4, 2, 3, 5, 3, "lava");
            this.box(3, 1, 4, 3, 3, 5, "lava");
            this.pool(4.5, 7.0, 1.7, "lava", "magma");
            this.nether(8, 3, 3);
            this.nether(8, 8, 2);
            this.scatter(7, "crimson_roots", -1, 1.0F);
            this.scatter(4, "crimson_fungus", -1, 1.0F);
         }
         case "Golemforge" -> {
            this.base("stone", "stone", "stone", "cobblestone", 3.6F, "gold_ore", "raw_gold_block");
            this.hill(3.0, 3.0, 4.2, 4.2, "stone", "gold_ore");
            this.box(5, 1, 3, 5, 2, 5, null);
            this.box(6, 1, 6, 8, 1, 8, "smooth_stone");
            this.box(7, 2, 7, 7, 3, 7, "gold_block");
            this.set(6, 2, 8, "gold_block");
            this.set(8, 2, 6, "raw_gold_block");
            this.set(3, 1, 7, "blast_furnace_front");
            this.set(3, 1, 8, "furnace_front");
            this.set(2, 1, 7, "barrel");
            this.plant(7, 4, "torch", -1, 1.0F);
         }
         case "Deep Caverns" -> {
            this.base("deepslate", "deepslate", "deepslate", "stone", 3.8F, "diamond_ore", "emerald_ore", "lapis_ore", "redstone_ore");
            this.hill(2.6, 5.0, 3.6, 4.0, "stone", "deepslate");
            this.hill(6.5, 1.8, 2.8, 3.0, "deepslate", "lapis_ore");
            this.box(6, 1, 6, 6, 3, 6, "diamond_block");
            this.set(7, 1, 6, "diamond_ore");
            this.set(6, 1, 7, "diamond_block");
            this.box(8, 1, 4, 8, 2, 4, "emerald_block");
            this.set(4, 1, 8, "redstone_block");
            this.set(4, 1, 7, "redstone_ore");
            this.set(3, 1, 8, "lapis_ore");
            this.plant(5, 9, "torch", -1, 1.0F);
         }
         case "Dwarven Mines" -> {
            this.base("snow", "snow", "stone", "packed_ice", 3.8F, "prismarine", "blue_ice");
            this.hill(2.6, 2.6, 4.0, 5.0, "snow", "stone");
            this.box(5, 1, 5, 8, 1, 8, "prismarine_bricks");
            this.box(5, 2, 5, 5, 3, 5, "dark_prismarine");
            this.box(8, 2, 5, 8, 3, 5, "dark_prismarine");
            this.box(5, 2, 8, 5, 3, 8, "dark_prismarine");
            this.box(8, 2, 8, 8, 3, 8, "dark_prismarine");
            this.box(5, 4, 5, 8, 4, 8, "prismarine_bricks");
            this.box(6, 5, 6, 7, 5, 7, "gold_block");
            this.box(6, 2, 6, 7, 2, 7, "lava");
            this.tree(2, 7, 4, "spruce");
         }
         case "Crystal Hollows" -> {
            this.base("deepslate", "amethyst_block", "deepslate", "budding_amethyst", 3.8F, "purple", "magenta");
            this.spike(5, 5, 6, "purple");
            this.spike(3, 3, 4, "magenta");
            this.spike(7, 3, 3, "purple");
            this.spike(3, 7, 3, "purple");
            this.spike(8, 7, 2, "magenta");
            this.scatter(9, "amethyst_cluster", -1, 1.1F);
         }
         case "Torrhus Canyon" -> {
            this.base("red_sand", "orange_terracotta", "terracotta", "red_terracotta", 3.8F, "yellow_terracotta");
            this.mesa(2, 2, 3, 5);
            this.mesa(7, 2, 2, 3);
            this.pool(6.0, 6.5, 1.3, "teal", "red_sand");
            this.box(3, 1, 7, 3, 3, 7, "cactus");
            this.box(9, 1, 6, 9, 2, 6, "cactus");
            this.scatter(6, "dead_bush", -1, 1.0F);
         }
         case "Spider's Den" -> {
            this.base("coarse_dirt", "dirt", "stone", "cobblestone", 3.6F, "coal_ore", "mossy_cobblestone");
            this.hill(4.0, 4.0, 4.6, 6.0, "cobblestone", "stone");
            this.box(4, 3, 5, 5, 4, 6, "white_wool");
            this.box(5, 1, 6, 5, 2, 7, "blackstone");
            this.set(6, 1, 6, "redstone_block");
            this.set(7, 1, 7, "mossy_cobblestone");
            this.box(8, 1, 3, 8, 3, 3, "oak");
            this.scatter(7, "cobweb", -1, 1.2F);
            this.plant(4, 3, "cobweb", -1, 1.3F);
            this.scatter(4, "dead_bush", -1, 1.0F);
         }
         case "Farming Islands" -> {
            this.base("grass", "dirt", "stone", "cobblestone", 3.6F, "coal_ore");
            this.house(1, 3, 4, 4, 2, "red_terracotta", "oak", "spruce_planks");
            for (int x = 6; x < 10; x++) {
               for (int z = 3; z < 9; z++) {
                  if (this.at(x, 0, z) != null) {
                     this.set(x, 0, z, z == 6 ? "water" : "farmland");
                     if (z != 6) {
                        this.plant(x, z, "wheat_stage7", -1, 1.15F);
                     }
                  }
               }
            }
            this.box(3, 1, 8, 4, 1, 8, "hay");
            this.set(3, 2, 8, "hay");
            this.set(5, 1, 9, "pumpkin");
            this.scatter(5, "short_grass", g, 1.0F);
         }
         case "Dungeon Hub" -> {
            this.base("stone_bricks", "cracked_stone_bricks", "deepslate", "stone_bricks", 3.6F, "bone", "redstone_block");
            this.box(1, 1, 2, 8, 3, 3, "stone_bricks");
            this.box(1, 4, 2, 2, 5, 3, "stone_bricks");
            this.box(7, 4, 2, 8, 5, 3, "stone_bricks");
            this.box(4, 1, 3, 5, 3, 3, "blackstone");
            this.set(4, 1, 3, "redstone_block");
            this.set(5, 1, 3, "redstone_block");
            this.set(2, 4, 3, "chiseled_stone_bricks");
            this.set(7, 4, 3, "chiseled_stone_bricks");
            this.set(3, 4, 3, "cracked_stone_bricks");
            this.set(5, 4, 3, "mossy_stone_bricks");
            this.box(4, 0, 4, 5, 0, 9, "red_nether_bricks");
            this.box(2, 1, 6, 2, 2, 6, "bone");
            this.box(8, 1, 6, 8, 2, 6, "bone");
            this.plant(2, 6, "soul_torch", -1, 1.1F);
            this.plant(8, 6, "soul_torch", -1, 1.1F);
            this.set(3, 1, 8, "mossy_stone_bricks");
         }
         case "Galatea" -> {
            this.base("moss_block", "dirt", "stone", "prismarine", 3.8F, "lantern", "tube_coral_block");
            this.pool(6.5, 6.5, 2.4, "teal", "warped_nylium");
            this.tree(3, 3, 5, "mangrove");
            this.box(2, 6, 2, 4, 6, 4, "mangrove_leaves");
            this.tree(8, 2, 3, "mangrove");
            this.set(6, 0, 6, "lantern");
            this.set(2, 1, 7, "tube_coral_block");
            this.scatter(8, "fern", 0x54C28A, 1.0F);
            this.scatter(4, "blue_orchid", -1, 1.0F);
         }
         case "The Park" -> {
            this.base("jgrass", "dirt", "stone", "cobblestone", 3.6F, "mossy_cobblestone");
            this.tree(2, 5, 4, "birch");
            this.tree(5, 2, 5, "spruce");
            this.tree(8, 3, 3, "oak");
            this.tree(3, 8, 3, "jungle");
            this.tree(7, 8, 4, "spruce");
            this.pool(6.0, 5.5, 1.0, "water", "podzol_top");
            this.scatter(10, "fern", 0x62B83A, 1.0F);
         }
         case "Private Island" -> {
            this.base("grass", "dirt", "dirt", "stone", 3.4F, "stone");
            this.house(1, 4, 4, 3, 2, "oak_planks", "oak", "cobblestone");
            this.tree(6, 2, 4, "oak");
            this.set(6, 1, 7, "barrel");
            this.set(7, 1, 7, "table");
            this.pool(8.0, 5.0, 0.8, "water", "grass");
            this.scatter(7, "short_grass", g, 1.0F);
            this.scatter(3, "pink_tulip", -1, 1.0F);
         }
         case "The Garden" -> {
            this.base("grass", "dirt", "stone", "cobblestone", 3.6F, "moss_block");
            for (int x = 1; x < 10; x++) {
               for (int z = 1; z < 10; z++) {
                  if (this.at(x, 0, z) == null || this.at(x + 1, 0, z) == null || this.at(x, 0, z + 1) == null || x == 5 || z == 5) {
                     continue;
                  }
                  int q = (x > 5 ? 1 : 0) + (z > 5 ? 2 : 0);
                  this.set(x, 0, z, "farmland");
                  if (q == 0) {
                     this.plant(x, z, "sugar_cane", 0x86C95A, 1.5F);
                  } else if (q == 1) {
                     this.set(x, 1, z, (x + z) % 2 == 0 ? "melon" : "pumpkin");
                  } else if (q == 2) {
                     this.plant(x, z, "carrots_stage3", -1, 1.15F);
                  } else {
                     this.plant(x, z, "wheat_stage7", -1, 1.15F);
                  }
               }
            }
            for (int i = 1; i < 10; i++) {
               this.pathAt(5, i);
               this.pathAt(i, 5);
            }
            this.box(5, 1, 5, 5, 1, 5, "quartz");
            this.set(5, 2, 5, "glow");
         }
         case "Lotus Atoll" -> {
            this.base("sand", "sand", "sandstone_top", "sand", 3.2F, "brain_coral_block", "tube_coral_block");
            this.pool(5.0, 5.5, 2.7, "teal", "sand");
            this.tree(2, 3, 4, "cherry");
            this.tree(8, 2, 3, "cherry");
            this.set(8, 1, 7, "brain_coral_block");
            for (int[] p : new int[][]{{4, 5}, {6, 6}, {5, 7}, {6, 4}}) {
               this.sprites.add(new Sprite(p[0], 1, p[1], "pink_tulip", -1, 0.9F));
            }
         }
         case "Backwater Bayou" -> {
            this.base("swamp", "mud", "mud", "muddy_mangrove_roots_side", 3.4F, "moss_block");
            this.pool(6.0, 6.0, 2.8, "murk", "mud");
            this.tree(2, 3, 5, "mangrove");
            this.box(1, 5, 2, 3, 5, 4, "mangrove_leaves");
            this.tree(7, 2, 3, "mangrove");
            this.box(3, 1, 6, 5, 1, 6, "spruce_planks");
            this.set(5, 0, 6, "spruce");
            this.house(1, 6, 2, 3, 1, "spruce_planks", "spruce", "moss_block");
            this.scatter(7, "short_grass", 0x7A8F42, 1.1F);
            this.scatter(3, "brown_mushroom", -1, 1.0F);
         }
         case "The Rift" -> {
            this.base("mycelium", "purpur_block", "crying_obsidian", "obsidian", 3.8F, "purple", "sculk");
            this.box(2, 1, 4, 2, 5, 4, "crying_obsidian");
            this.box(6, 1, 4, 6, 5, 4, "crying_obsidian");
            this.box(3, 5, 4, 5, 5, 4, "obsidian");
            this.box(3, 1, 4, 5, 1, 4, "obsidian");
            this.box(3, 2, 4, 5, 4, 4, "purple");
            this.pool(6.5, 7.5, 1.2, "teal", "sculk");
            this.box(8, 1, 2, 8, 3, 2, "warped_wart_block");
            this.set(8, 4, 2, "lantern");
            this.scatter(6, "warped_fungus", -1, 1.1F);
         }
         default -> {
            this.base("snow", "snowgrass", "packed_ice", "stone", 3.6F, "blue_ice");
            this.house(5, 5, 4, 4, 2, "spruce_planks", "spruce", "snow");
            this.set(5, 5, 7, "bricks");
            this.tree(3, 3, 6, "spruce");
            this.plant(3, 3, "torch", -1, 1.2F);
            this.set(2, 1, 6, "red_wool");
            this.set(3, 1, 7, "emerald_block");
            this.set(2, 1, 7, "blue_wool");
            this.tree(7, 2, 3, "spruce");
         }
      }
   }

   private void pathAt(int x, int z) {
      if (this.ground(x, z) == 0 && this.at(x, 0, z) == block("grass")) {
         this.set(x, 0, z, "gravel");
      }
   }

   private void nether(int x, int z, int h) {
      this.box(x, 1, z, x, h, z, "crimson_stem");
      this.box(x - 1, h + 1, z - 1, x + 1, h + 1, z + 1, "nether_wart_block");
      this.box(x, h + 2, z, x, h + 2, z, "nether_wart_block");
      this.set(x + 1, h, z + 1, "glow");
   }

   private void spike(int x, int z, int h, String id) {
      this.box(x, 1, z, x, h, z, id);
      for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
         this.box(x + d[0], 1, z + d[1], x + d[0], Math.max(1, h - 2 - this.r.nextInt(2)), z + d[1], this.r.nextInt(3) == 0 ? "amethyst_block" : id);
      }
   }

   private void mesa(int x, int z, int w, int h) {
      String[] band = {"orange_terracotta", "terracotta", "yellow_terracotta", "red_terracotta", "white_terracotta"};
      for (int y = 1; y <= h; y++) {
         this.box(x, y, z, x + w - 1, y, z + w - 1, y == h ? "red_sand" : band[y % band.length]);
      }
      this.set(x + w - 1, h, z + w - 1, null);
   }

   // ---------------- Zeichnen ----------------

   private int[] pixels(String name) {
      return this.cache.computeIfAbsent(name, k -> {
         int[] out = new int[256];
         BufferedImage img = this.tex.apply(k);
         for (int i = 0; i < 256; i++) {
            // Animationen sind Streifen: nur das erste Bild; größere Resource Packs werden abgetastet
            out[i] = img == null ? 0xFF8A8A8A : argb(img, (i % 16) * img.getWidth() / 16, (i / 16) * img.getWidth() / 16);
         }
         return out;
      });
   }

   /** Graustufen-PNGs (Stein, Gras) hellt getRGB auf: dort die Rohwerte nehmen. */
   private static int argb(BufferedImage img, int x, int y) {
      if (img.getColorModel().getColorSpace().getType() != java.awt.color.ColorSpace.TYPE_GRAY || img.getColorModel() instanceof java.awt.image.IndexColorModel) {
         return img.getRGB(x, y);
      }
      int v = img.getRaster().getSample(x, y, 0) * 255 / ((1 << img.getSampleModel().getSampleSize(0)) - 1);
      return img.getRGB(x, y) & 0xFF000000 | v << 16 | v << 8 | v;
   }

   private static int shade(int c, int tint, float l) {
      int r = c >> 16 & 255;
      int g = c >> 8 & 255;
      int b = c & 255;
      if (tint != -1) {
         r = r * (tint >> 16 & 255) / 255;
         g = g * (tint >> 8 & 255) / 255;
         b = b * (tint & 255) / 255;
      }
      // Schatten leicht ins Violette, passend zum Himmel
      float cool = Math.max(0.0F, 1.0F - l);
      r = Math.min(255, (int)(r * l + 10 * cool));
      g = Math.min(255, (int)(g * l + 6 * cool));
      b = Math.min(255, (int)(b * l + 34 * cool));
      return r << 16 | g << 8 | b;
   }

   private static void put(int[] px, int w, int h, int x, int y, int rgb, float a) {
      if (x < 0 || y < 0 || x >= w || y >= h || a <= 0.02F) {
         return;
      }
      int i = y * w + x;
      int o = px[i];
      float oa = (o >>> 24) / 255.0F;
      float na = a + oa * (1.0F - a);
      int out = (int)(na * 255.0F + 0.5F) << 24;
      for (int s = 16; s >= 0; s -= 8) {
         float v = ((rgb >> s & 255) * a + (o >> s & 255) * oa * (1.0F - a)) / na;
         out |= Math.min(255, (int)(v + 0.5F)) << s;
      }
      px[i] = out;
   }

   private boolean hides(Block other, Block self) {
      return other != null && (!other.clear || other == self);
   }

   private Art draw() {
      int w = this.n * TW * 2 + 8;
      int h = this.n * TH * 2 + (DOWN + UP) * BH + 8;
      int ox = w / 2;
      int oy = UP * BH + 4;
      int[] px = new int[w * h];
      for (int y = -DOWN; y < UP; y++) {
         for (int s = 0; s <= 2 * (this.n - 1); s++) {
            for (int x = Math.max(0, s - this.n + 1); x <= Math.min(s, this.n - 1); x++) {
               int z = s - x;
               Block b = this.at(x, y, z);
               int bx = ox + (x - z) * TW;
               int by = oy + s * TH - y * BH;
               if (b != null) {
                  this.faces(px, w, h, b, x, y, z, bx, by);
               }
               for (Sprite p : this.sprites) {
                  if (p.x == x && p.y == y && p.z == z) {
                     this.sprite(px, w, h, p, bx, by + BH);
                  }
               }
            }
         }
      }
      // auf den Inhalt zuschneiden
      int x0 = w, y0 = h, x1 = 0, y1 = 0;
      for (int i = 0; i < px.length; i++) {
         if (px[i] >>> 24 != 0) {
            x0 = Math.min(x0, i % w);
            x1 = Math.max(x1, i % w);
            y0 = Math.min(y0, i / w);
            y1 = Math.max(y1, i / w);
         }
      }
      BufferedImage img = new BufferedImage(x1 - x0 + 1, y1 - y0 + 1, BufferedImage.TYPE_INT_ARGB);
      img.setRGB(0, 0, img.getWidth(), img.getHeight(), px, y0 * w + x0, w);
      return new Art(img, ox - x0, oy + this.c * 2 * TH + TH - y0);
   }

   private void faces(int[] px, int w, int h, Block b, int x, int y, int z, int bx, int by) {
      // (bx, by) = hintere Ecke der Oberseite
      float deep = y >= 0 ? 1.0F : Math.max(0.55F, 1.0F + y * 0.09F);
      if (!this.hides(this.at(x, y + 1, z), b)) {
         int[] t = this.pixels(b.top);
         boolean sun = true;
         for (int i = 1; i < 7 && sun; i++) {
            Block o = this.at(x - i, y + i, z);
            sun = o == null || o.clear;
         }
         boolean aoX = this.solid(x - 1, y + 1, z);
         boolean aoZ = this.solid(x, y + 1, z - 1);
         for (int sy = 0; sy < TH * 2; sy++) {
            int half = sy < TH ? sy * 2 + 2 : (TH * 2 - sy) * 2;
            for (int sx = -half; sx < half; sx++) {
               float u = ((sx + 0.5F) / TW + (sy + 0.5F) / TH) / 2.0F;
               float v = ((sy + 0.5F) / TH - (sx + 0.5F) / TW) / 2.0F;
               float l = b.glow ? 1.08F : (sun ? 1.0F : 0.66F) * deep;
               if (!b.glow) {
                  l *= (aoX ? 1.0F - 0.28F * Math.max(0.0F, 1.0F - u * 2.2F) : 1.0F) * (aoZ ? 1.0F - 0.28F * Math.max(0.0F, 1.0F - v * 2.2F) : 1.0F);
               }
               this.texel(px, w, h, bx + sx, by + sy, t, u, v, b.tintTop, l, b);
            }
         }
      }
      boolean left = !this.hides(this.at(x, y, z + 1), b);
      boolean right = !this.hides(this.at(x + 1, y, z), b);
      if (left || right) {
         int[] t = this.pixels(b.side);
         for (int i = 0; i < TW; i++) {
            for (int j = 0; j < BH; j++) {
               float u = (i + 0.5F) / TW;
               float v = (j + 0.5F) / BH;
               if (left) {
                  this.texel(px, w, h, bx - TW + i, by + TH + i / 2 + j, t, u, v, b.tintSide, b.glow ? 0.98F : 0.80F * deep, b);
               }
               if (right) {
                  this.texel(px, w, h, bx + i, by + TH * 2 - 1 - i / 2 + j, t, u, v, b.tintSide, b.glow ? 0.88F : 0.58F * deep, b);
               }
            }
         }
      }
   }

   private boolean solid(int x, int y, int z) {
      Block b = this.at(x, y, z);
      return b != null && !b.clear;
   }

   private void texel(int[] px, int w, int h, int x, int y, int[] t, float u, float v, int tint, float l, Block b) {
      int c = t[Math.max(0, Math.min(15, (int)(v * 16))) * 16 + Math.max(0, Math.min(15, (int)(u * 16)))];
      float a = c >>> 24 == 0 ? 0.0F : b.alpha < 1.0F ? b.alpha : (c >>> 24) / 255.0F;
      if (!b.clear && a < 1.0F) {
         // Lücken im Laub dunkel füllen
         put(px, w, h, x, y, shade(0x4A5A40, tint, l * 0.45F), 1.0F);
         return;
      }
      put(px, w, h, x, y, shade(c, tint, l), a);
   }

   private void sprite(int[] px, int w, int h, Sprite s, int bx, int by) {
      int[] t = this.pixels(s.tex);
      int size = Math.round(22 * s.size);
      for (int j = 0; j < size; j++) {
         for (int i = 0; i < size; i++) {
            int c = t[j * 16 / size * 16 + i * 16 / size];
            if (c >>> 24 > 40) {
               put(px, w, h, bx - size / 2 + i, by + TH + 3 - size + j, shade(c, s.tint, 1.0F), 1.0F);
            }
         }
      }
   }

   static Art render(String isle, Function<String, BufferedImage> tex) {
      IsleArt a = new IsleArt(isle.equals("Hub") ? 17 : 11, isle.hashCode() * 31L + 5L, tex);
      a.build(isle);
      return a.draw();
   }

   /** Flächengemittelt auf genaue Bildschirmgröße: scharf ohne Flimmern. Alpha wird mitgewichtet. */
   static BufferedImage scale(BufferedImage src, float f) {
      int w = Math.max(1, Math.round(src.getWidth() * f));
      int h = Math.max(1, Math.round(src.getHeight() * f));
      int sw = src.getWidth();
      int sh = src.getHeight();
      int[] in = src.getRGB(0, 0, sw, sh, null, 0, sw);
      int[] out = new int[w * h];
      for (int y = 0; y < h; y++) {
         float ya = (float)y * sh / h;
         float yb = (float)(y + 1) * sh / h;
         for (int x = 0; x < w; x++) {
            float xa = (float)x * sw / w;
            float xb = (float)(x + 1) * sw / w;
            float a = 0, r = 0, g = 0, b = 0, sum = 0;
            for (int j = (int)ya; j < Math.min(sh, Math.ceil(yb)); j++) {
               float wy = Math.min(yb, j + 1) - Math.max(ya, j);
               for (int i = (int)xa; i < Math.min(sw, Math.ceil(xb)); i++) {
                  float k = wy * (Math.min(xb, i + 1) - Math.max(xa, i));
                  int c = in[j * sw + i];
                  float ka = k * (c >>> 24);
                  sum += k;
                  a += ka;
                  r += ka * (c >> 16 & 255);
                  g += ka * (c >> 8 & 255);
                  b += ka * (c & 255);
               }
            }
            if (a > 0.0F) {
               out[y * w + x] = Math.min(255, Math.round(a / sum)) << 24 | Math.min(255, Math.round(r / a)) << 16 | Math.min(255, Math.round(g / a)) << 8 | Math.min(255, Math.round(b / a));
            }
         }
      }
      BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      img.setRGB(0, 0, w, h, out, 0, w);
      return img;
   }

   static BufferedImage pad(BufferedImage src, int p) {
      BufferedImage out = new BufferedImage(src.getWidth() + p * 2, src.getHeight() + p * 2, BufferedImage.TYPE_INT_ARGB);
      out.setRGB(p, p, src.getWidth(), src.getHeight(), src.getRGB(0, 0, src.getWidth(), src.getHeight(), null, 0, src.getWidth()), 0, src.getWidth());
      return out;
   }

   /** Leuchtender Umriss in Weiß (wird beim Zeichnen eingefärbt), nach außen weicher. */
   static BufferedImage glow(BufferedImage src, int p) {
      int w = src.getWidth();
      int h = src.getHeight();
      int[] in = src.getRGB(0, 0, w, h, null, 0, w);
      int[] out = new int[w * h];
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if (in[y * w + x] >>> 24 < 100) {
               continue;
            }
            for (int b = Math.max(0, y - p); b <= Math.min(h - 1, y + p); b++) {
               for (int a = Math.max(0, x - p); a <= Math.min(w - 1, x + p); a++) {
                  double d = Math.hypot(a - x, b - y);
                  int v = d > p + 0.5 ? 0 : (int)(255 * (1.0 - d / (p + 1.0)));
                  if (v > out[b * w + a] >>> 24) {
                     out[b * w + a] = v << 24 | 0xFFFFFF;
                  }
               }
            }
         }
      }
      BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      img.setRGB(0, 0, w, h, out, 0, w);
      return img;
   }
}