package net.skynet.slayer;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Fishing-Reveals auf der 3D-Bühne der Slayer ({@link Stage}): Boot, wogendes Wasser oder Lava, Kreatur in der Mitte (0, 24),
 * Schwärme, Wetter. Die Abläufe sind die aus MobScene: jede Kreatur hat ihre eigene Aufgabe mit drei Versuchen (Thunder ruft drei Blitze,
 * der Hai beißt dreimal an, drei Tiki-Köpfe drehen sich um); klappt einer nicht, verpufft er und sie entkommt.
 * Ohne Minecraft-Klassen, damit FishStagePreview dieselben Bilder rechnet.
 */
final class FishStage {
   private static final float U = 0.0625F;
   private static final float[] ATT = {2.0F, 3.3F, 4.9F};
   private static final float[] ATK = {1.3F, 2.6F, 4.0F};
   /** Beginn des Jackpot-Finales; beim Hai erst, wenn er dir im Gesicht hängt. */
   private static final float WIN = 5.45F;
   private static final float JUMP = 5.25F;
   private static final float CHOMP = 6.26F;
   private static final int SINK = 0, AWAY = 1, VANISH = 2;
   private static final int NONE = 0, RAIN = 1, SNOW = 2, EMBER = 3, FLIES = 4;

   /** Stimmung: Himmel oben/unten, Dunst, Wasserfarbe, Umgebungslicht, Effektfarbe, Wetter. */
   private record Mood(boolean lava, int sky0, int sky1, int fog, int water, int amb, float lum, int glow, int weather) {
   }

   private final String mob;
   private final Mood mood;
   private final float dist;
   private final float mid;
   private final int esc;
   final Stage s;
   private final Stage.Atlas a;
   private final StageModels mk;
   private Stage.Model m0;
   private Stage.Model m1;
   private Stage.Model m2;
   private Stage.Model m3;
   private Stage.Model m4;
   private final Stage.Model[] props;
   private final int[] isle;
   private final int[] chunk;

   /** Für den Aufrufer: Himmel, Dunst, Horizont (Anteil der Höhe), Blitz. */
   final int sky0;
   final int sky1;
   final int fog;
   float horizon = 0.47F;
   float flash;
   int flashRgb = 0xFFF2D0;

   /** Ein- und Ausblenden des ganzen Bildes. */
   float fade = 1.0F;
   private boolean boa;
   private float T;
   private int hits;
   /** Zeit des Fehlwurfs oder 99. */
   private float miss;
   private float hurt;
   private float dead;
   /** Zeit seit Beginn des Jackpot-Finales (Kreatur bleibt heil) oder 0. */
   private float win;
   /** Blitz, den eine Kreatur in diesem Bild auslöst. */
   private float pop;
   private int popRgb;
   private float prime;
   private float gone;
   private float up;
   private float charge;
   private float BX;
   private float BY;
   private float BZ;
   private float BP;
   private float side;
   private final float[] ring = new float[8];

   private static Mood mood(String mob) {
      return switch (mob) {
         case "Thunder" -> new Mood(true, 0x0C0712, 0x5A1E2C, 0xFF34121A, 0, 0xFFD0B8D8, 0.4F, 0x9FD8FF, EMBER);
         case "Lord Jawbus" -> new Mood(true, 0x140403, 0x7E2A0C, 0xFF45170A, 0, 0xFFFFD8C0, 0.42F, 0xFF7A20, EMBER);
         case "Plhlegblast" -> new Mood(true, 0x0A0414, 0x5C1E30, 0xFF361018, 0, 0xFFD8C0E8, 0.42F, 0xA050FF, EMBER);
         case "Ragnarok" -> new Mood(true, 0x100202, 0x8E1C0A, 0xFF480F08, 0, 0xFFFFC8B8, 0.4F, 0xFF3018, EMBER);
         case "Fiery Scuttler" -> new Mood(true, 0x180802, 0x944010, 0xFF502008, 0, 0xFFFFE0C0, 0.45F, 0xFFA020, EMBER);
         case "Grim Reaper" -> new Mood(false, 0x05040F, 0x3A2460, 0xFF1C1434, 0xFF3C3478, 0xFFC0B0E8, 0.4F, 0x58F0E0, FLIES);
         case "Phantom Fisher" -> new Mood(false, 0x030812, 0x1C4058, 0xFF10283A, 0xFF28506E, 0xFFB0D0E8, 0.4F, 0x58B8FF, RAIN);
         case "Yeti" -> new Mood(false, 0x060C22, 0x3A6090, 0xFF2A4468, 0xFF4A82B8, 0xFFD0E4FF, 0.52F, 0x80E8FF, SNOW);
         case "Reindrake" -> new Mood(false, 0x0A0E24, 0x5A5E92, 0xFF3C4468, 0xFF4878B0, 0xFFD8DCFF, 0.5F, 0xFF6070, SNOW);
         case "Great White Shark" -> new Mood(false, 0x1C1A48, 0xF08848, 0xFF98584C, 0xFF2E62A0, 0xFFFFD8C0, 0.52F, 0xFF4438, NONE);
         case "Blue Ringed Octopus" -> new Mood(false, 0x04142C, 0x1E7C90, 0xFF104858, 0xFF1C8C98, 0xFFB8F0F0, 0.46F, 0x20A0FF, FLIES);
         case "Sea Emperor" -> new Mood(false, 0x060D16, 0x2E5664, 0xFF1C343E, 0xFF28647A, 0xFFB8D4DC, 0.42F, 0x50E8D0, RAIN);
         case "Water Hydra" -> new Mood(false, 0x08123A, 0x4A78C0, 0xFF28467C, 0xFF2858C8, 0xFFC8DCFF, 0.48F, 0x40B0FF, RAIN);
         case "Alligator" -> new Mood(false, 0x0A120A, 0x5C7038, 0xFF2C3A20, 0xFF3E6638, 0xFFE0E8C0, 0.44F, 0xB0E040, FLIES);
         case "Titanoboa" -> new Mood(false, 0x081008, 0x4A6A38, 0xFF243820, 0xFF2E5A3C, 0xFFD8E8C0, 0.46F, 0x90E840, FLIES);
         default -> new Mood(false, 0x140A1C, 0x9A5030, 0xFF452A2C, 0xFF3A6050, 0xFFFFDCC0, 0.44F, 0xFFB030, FLIES);
      };
   }

   static boolean covers(String mob) {
      return switch (mob) {
         case "Thunder", "Lord Jawbus", "Plhlegblast", "Ragnarok", "Fiery Scuttler", "Grim Reaper", "Phantom Fisher", "Yeti", "Reindrake", "Great White Shark",
            "Blue Ringed Octopus", "Sea Emperor", "Water Hydra", "Alligator", "Wiki Tiki", "Titanoboa" -> true;
         default -> false;
      };
   }

   FishStage(String mob, Stage.Atlas atlas) {
      this.mob = mob;
      this.a = atlas;
      this.mood = mood(mob);
      this.sky0 = this.mood.sky0;
      this.sky1 = this.mood.sky1;
      this.fog = this.mood.fog & 0xFFFFFF;
      this.s = new Stage(atlas);
      this.s.fogCol = this.mood.fog;
      this.s.fogFrom = 8.0F;
      this.s.fogLen = 40.0F;
      this.s.skyTint = this.mood.amb;
      this.s.amb = this.mood.lum;
      this.mk = new StageModels(atlas);
      // hohe Texturen zuerst, sie teilen sich eine Atlaszeile
      if (mob.equals("Reindrake")) {
         atlas.tex("minecraft:textures/entity/enderdragon/dragon.png", 256, 0xFF181818);
         atlas.tex("minecraft:textures/entity/enderdragon/dragon_eyes.png", 256, 0);
      }
      atlas.block(this.mood.lava ? "lava_still" : "water_still");
      for (String b : new String[]{"fire_0", "fire_1", "soul_fire_0", "soul_fire_1", "gold_block", "oak_planks", "dark_oak_planks", "iron_block", "snow", "prismarine", "magma"}) {
         atlas.block(b);
      }
      switch (mob) {
         case "Thunder" -> {
            this.dist = 9.2F;
            this.mid = 2.9F;
            this.esc = SINK;
            this.m0 = this.mc("elder_guardian", "minecraft:textures/entity/guardian/guardian_elder.png", 64, 0.0F);
            this.m1 = this.mc("guardian", "minecraft:textures/entity/guardian/guardian.png", 64, 0.0F);
         }
         case "Lord Jawbus" -> {
            this.dist = 9.6F;
            this.mid = 3.3F;
            this.esc = SINK;
            this.m0 = this.mc("iron_golem", "minecraft:textures/entity/iron_golem/iron_golem.png", 128, 0.0F);
            this.m1 = this.mc("iron_golem", "minecraft:textures/entity/iron_golem/iron_golem_crackiness_high.png", 128, 0.12F);
            for (Stage.Part p : this.m1.parts) {
               if (p.col != 0) {
                  p.glow().tint(0xFFFF7020);
               }
            }
         }
         case "Plhlegblast" -> {
            this.dist = 9.6F;
            this.mid = 3.2F;
            this.esc = SINK;
            this.m0 = this.mc("squid", "minecraft:textures/entity/squid/squid.png", 64, 0.0F);
            this.m1 = this.mc("squid", "minecraft:textures/entity/squid/squid.png", 64, 0.0F);
         }
         case "Ragnarok" -> {
            this.dist = 8.6F;
            this.mid = 3.4F;
            this.esc = VANISH;
            this.m0 = this.mc("horse", "minecraft:textures/entity/horse/horse_skeleton.png", 64, 0.0F);
            this.m1 = this.skin("ragnarok");
            this.mk.held(this.m1, "armR", "netherite_sword", -1.0F, -9.0F, 0.0F, -0.65F, 1.3F);
            this.m2 = this.mk.quazii();
         }
         case "Fiery Scuttler" -> {
            this.dist = 8.2F;
            this.mid = 1.9F;
            this.esc = SINK;
            this.m0 = this.crab();
         }
         case "Grim Reaper" -> {
            this.dist = 8.0F;
            this.mid = 3.0F;
            this.esc = VANISH;
            this.m0 = this.skin("grim_reaper");
            this.mk.held(this.m0, "armR", "netherite_hoe", -1.0F, -9.0F, 0.0F, -0.5F, 1.7F);
            this.m1 = this.mk.arm(true);
            this.m2 = this.mk.bat();
            this.m3 = this.skull("grim_reaper");
         }
         case "Phantom Fisher" -> {
            this.dist = 8.2F;
            this.mid = 3.1F;
            this.esc = VANISH;
            this.m0 = this.skin("phantom_fisher");
            this.mk.held(this.m0, "armR", "fishing_rod", -1.0F, -9.0F, 0.0F, -0.4F, 1.5F);
            this.m1 = this.phantom();
            this.m2 = this.ship();
         }
         case "Yeti" -> {
            this.dist = 8.8F;
            this.mid = 2.9F;
            this.esc = SINK;
            this.m0 = this.skin("yeti");
            this.m1 = this.skin("baby_yeti");
            this.m2 = this.mk.spike("blue_ice", 7, 7, 11.0F, 6.0F, 0.95F);
         }
         case "Reindrake" -> {
            this.dist = 11.5F;
            this.mid = 4.6F;
            this.esc = AWAY;
            this.m0 = this.mc("dragon", "minecraft:textures/entity/enderdragon/dragon.png", 256, 0.0F);
            this.dragonEyes();
            this.m2 = this.mk.spike("packed_ice", 5, 7, 12.0F, 6.0F, 0.95F);
         }
         case "Great White Shark" -> {
            this.dist = 8.2F;
            this.mid = 2.9F;
            this.esc = SINK;
            this.m0 = this.skin("great_white_shark");
            this.m1 = this.fin();
            this.m2 = this.bigShark();
         }
         case "Blue Ringed Octopus" -> {
            this.dist = 9.0F;
            this.mid = 3.3F;
            this.esc = SINK;
            this.m0 = this.skull("blue_ringed_octopus");
         }
         case "Sea Emperor" -> {
            this.dist = 9.0F;
            this.mid = 3.2F;
            this.esc = SINK;
            this.m0 = this.mc("guardian", "minecraft:textures/entity/guardian/guardian.png", 64, 0.0F);
            int[] sk = atlas.mob("skeleton/skeleton");
            this.m1 = this.mk.human(sk, this.head("the_loch_emperor"), true, 2, false);
            this.mk.held(this.m1, "armR", "bow", 0.0F, -13.0F, 2.0F, -0.8F, 1.35F);
            this.m2 = this.trident();
         }
         case "Water Hydra" -> {
            this.dist = 9.0F;
            this.mid = 3.0F;
            this.esc = SINK;
            int[] z = atlas.mob("zombie/zombie");
            this.m0 = this.mk.human(z, this.head("water_hydra"), true, 4, false);
            this.mk.armor(this.m0, "leather", "leather", "leather");
            for (Stage.Part p : this.m0.parts) {
               if (p.bias > 0.005F && p.h < 15.0F && p.w != 9.0F) {
                  p.tint(0xFF2838F0);
               }
            }
            this.mk.held(this.m0, "armR", "diamond_sword", -1.0F, -9.0F, 0.0F, -0.65F, 1.3F);
            this.m1 = this.skull("water_hydra_head");
         }
         case "Alligator" -> {
            this.dist = 8.2F;
            this.mid = 1.9F;
            this.esc = SINK;
            this.m0 = this.gator();
         }
         case "Titanoboa" -> {
            this.dist = 10.0F;
            this.mid = 3.4F;
            this.esc = SINK;
            this.m0 = this.skull("titanoboa");
            this.s.fogFrom = 16.0F;
            this.s.fogLen = 60.0F;
         }
         default -> {
            this.dist = 9.2F;
            this.mid = 3.7F;
            this.esc = SINK;
            this.m0 = this.skull("tiki_mask");
            this.m1 = this.skull("cheeky_tiki");
            this.m2 = this.skull("shrieky_tiki");
            this.m3 = this.skull("sneaky_tiki");
            this.m4 = this.torch();
         }
      }
      switch (mob) {
         case "Thunder", "Lord Jawbus", "Plhlegblast", "Ragnarok", "Fiery Scuttler" -> {
            this.isle = atlas.block("netherrack");
            this.chunk = atlas.frame("magma", 0);
            this.props = new Stage.Model[]{
               this.mk.spike("basalt_side", 1, 7, 14.0F, 14.0F, 0.3F), this.mk.spike("blackstone", 2, 7, 26.0F, 9.0F, 0.85F), this.tree("crimson_stem", "nether_wart_block", 3, 0xFFFFFFFF),
               this.mk.spike("magma", 5, 5, 16.0F, 8.0F, 0.8F), this.tree("crimson_stem", "nether_wart_block", 9, 0xFFFFFFFF)
            };
         }
         case "Grim Reaper", "Phantom Fisher" -> {
            this.isle = atlas.block("podzol_top");
            this.chunk = atlas.block("soul_sand");
            this.props = new Stage.Model[]{this.mk.deadTree(3), this.mk.grave(0), this.mk.deadTree(8), this.mk.grave(2), this.mk.lamp("soul_lantern"), this.mk.grave(3)};
         }
         case "Yeti", "Reindrake" -> {
            this.isle = atlas.block("snow");
            this.chunk = atlas.block("packed_ice");
            this.props = new Stage.Model[]{this.mk.spruce(0), this.mk.spruce(2), this.mk.spike("packed_ice", 4, 6, 18.0F, 7.0F, 0.9F), this.mk.spruce(1), this.mk.lamp("lantern")};
         }
         case "Great White Shark", "Blue Ringed Octopus" -> {
            this.isle = atlas.block("sand");
            this.chunk = atlas.block("prismarine");
            this.props = new Stage.Model[]{
               this.palm(1), this.mk.spike("tube_coral_block", 2, 4, 14.0F, 6.0F, 0.7F), this.palm(4), this.mk.spike("fire_coral_block", 6, 4, 12.0F, 5.0F, 0.6F), this.mk.spike("horn_coral_block", 8, 5, 12.0F, 5.0F, 0.6F)
            };
         }
         case "Sea Emperor", "Water Hydra" -> {
            this.isle = atlas.block("mossy_cobblestone");
            this.chunk = atlas.block("prismarine");
            this.props = new Stage.Model[]{
               this.mk.pillar("prismarine_bricks", "prismarine", "dark_prismarine"), this.mk.spike("dark_prismarine", 3, 6, 22.0F, 8.0F, 0.75F), this.mk.deadTree(5), this.mk.pillar("mossy_stone_bricks", "prismarine_bricks", "sea_lantern")
            };
         }
         default -> {
            this.isle = atlas.block("mud");
            this.chunk = atlas.block("mud");
            this.props = new Stage.Model[]{
               this.tree("mangrove_log", "mangrove_leaves", 3, 0xFF6A9A40), this.tree("mangrove_log", "mangrove_leaves", 12, 0xFF5A8A38), this.mk.deadTree(7), this.tree("mangrove_log", "mangrove_leaves", 21, 0xFF78A048), this.mk.lamp("lantern")
            };
         }
      }
      for (long w : new long[]{800L, 1500L, 1900L, 2150L, 2300L, 2600L, 3250L, 3450L, 3700L, 4800L, 5000L, 5200L, 5600L, 5900L, 6150L, 6400L}) {
         if (mob.equals("Titanoboa")) {
            this.buildBoa(w, new long[]{5200L, 4000L, 3000L, 2500L, 2000L, 1600L, 1400L, 1200L}, 1000L, 5200L, -1L, -1, 640, 360);
         } else {
            this.build(w, 3, 640, 360);
         }
      }
   }

   // ---------------------------------------------------------------- Modelle

   private int[] head(String key) {
      return this.a.tex("skynet:textures/item/head/" + key + ".png", 64, 0xFF606060);
   }

   private Stage.Model skin(String key) {
      int[] t = this.head(key);
      Stage.Model m = this.mk.human(t, t, true, 4, true);
      m.uv("jack", "body", t, 16, 32, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.25F).both();
      m.uv("slR", "armR", t, 40, 32, 0.0F, 0.0F, 0.0F, -3.0F, -10.0F, -2.0F, 4, 12, 4, 0.25F).both();
      m.uv("slL", "armL", t, 48, 48, 0.0F, 0.0F, 0.0F, -1.0F, -10.0F, -2.0F, 4, 12, 4, 0.25F).both();
      m.uv("paR", "legR", t, 0, 32, 0.0F, 0.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4, 12, 4, 0.25F).both();
      m.uv("paL", "legL", t, 0, 48, 0.0F, 0.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4, 12, 4, 0.25F).both();
      return m;
   }

   private Stage.Model skull(String key) {
      int[] t = this.head(key);
      Stage.Model m = new Stage.Model();
      m.height = 8.0F;
      m.uv("head", null, t, 0, 0, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8, 8, 8, 0.0F);
      m.uv("hat", "head", t, 32, 0, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8, 8, 8, 0.5F).both();
      return m;
   }

   /** Vanilla-Modell aus assets/skynet/mcmodels (y zeigt dort nach unten, deshalb gespiegelt). */
   private Stage.Model mc(String file, String tex, int w, float inf) {
      return mc(this.a, file, tex, w, inf);
   }

   static Stage.Model mc(Stage.Atlas a, String file, String tex, int w, float inf) {
      Stage.Model m = new Stage.Model();
      int[] t = a.tex(tex, w, 0xFF707070);
      String[] stack = new String[16];
      try (InputStream in = FishStage.class.getResourceAsStream("/assets/skynet/mcmodels/" + file + ".txt"); BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
         String l;
         int n = 0;
         while ((l = r.readLine()) != null) {
            int d = 0;
            while (d < l.length() && l.charAt(d) == ' ') {
               d++;
            }
            String[] f = l.trim().split("\\s+");
            d /= 2;
            if (f[0].equals("P")) {
               float y = Float.parseFloat(f[3]);
               Stage.Part p = m.block(f[1], d == 0 ? null : stack[d - 1], t, t, Float.parseFloat(f[2]), d == 0 ? 24.0F - y : -y, Float.parseFloat(f[4]), 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F);
               p.col = 0;
               p.rot(-Float.parseFloat(f[5]), Float.parseFloat(f[6]), -Float.parseFloat(f[7]));
               if (f.length > 9 && f[8].equals("S")) {
                  p.sc = Float.parseFloat(f[9]);
               }
               stack[d] = f[1];
            } else if (f[0].equals("C")) {
               int cw = (int)Float.parseFloat(f[6]);
               int ch = (int)Float.parseFloat(f[7]);
               int cd = (int)Float.parseFloat(f[8]);
               Stage.Part p = m.uv("#" + n++, stack[d - 1], t, Integer.parseInt(f[1]), Integer.parseInt(f[2]), 0.0F, 0.0F, 0.0F, Float.parseFloat(f[3]), -Float.parseFloat(f[4]) - ch, Float.parseFloat(f[5]), cw, ch, cd, inf + Math.max(0.0F, Float.parseFloat(f[9])));
               if (f[12].equals("1")) {
                  p.mir();
               }
               if (cw == 0 || ch == 0 || cd == 0) {
                  p.both();
               }
            }
         }
      } catch (Exception e) {
         System.err.println("[SkyNet] model " + file + ": " + e);
      }
      return m;
   }

   /** Drehung eines Vanilla-Teils in Vanilla-Vorzeichen setzen. */
   private static void pose(Stage.Model m, String p, float rx, float ry, float rz) {
      m.rot(p, -rx, ry, -rz);
   }

   private void dragonEyes() {
      int[] w = this.a.white();
      for (int i = -1; i <= 1; i += 2) {
         this.m0.block("eye" + i, "head", w, w, 0.0F, 0.0F, 0.0F, i < 0 ? -7.0F : 3.0F, 1.0F, -10.3F, 4.0F, 2.0F, 0.4F).glow().bias(0.1F).tint(0xFFFF70FF);
      }
   }

   private Stage.Model crab() {
      Stage.Model m = this.skull("fiery_scuttler");
      m.height = 12.0F;
      m.p("head").py = 4.0F;
      int[] sh = this.a.block("magma");
      int[] cr = this.a.block("red_terracotta");
      m.block("s0", "head", cr, cr, 0.0F, 0.0F, 0.0F, -6.0F, 1.2F, -3.2F, 12.0F, 2.8F, 8.0F);
      m.block("s1", "head", sh, sh, 0.0F, 0.0F, 0.0F, -5.2F, 4.0F, -3.0F, 10.4F, 2.2F, 7.4F).glow();
      for (int i = 0; i < 5; i++) {
         m.block("sp" + i, "head", cr, cr, (i - 2) * 1.9F, 8.0F, 1.5F, -0.6F, 0.0F, -0.6F, 1.2F, 2.6F, 1.2F).rot(-0.3F, 0.0F, (i - 2) * 0.2F);
      }
      int[] o = this.a.block("red_terracotta");
      int[] g = this.a.block("magma");
      for (int i = 0; i < 8; i++) {
         int sd = i < 4 ? -1 : 1;
         Stage.Part p = m.block("l" + i, null, o, o, sd * 3.5F, 5.0F, (i % 4 - 1.2F) * 2.2F, sd < 0 ? -5.0F : 0.0F, -0.6F, -0.6F, 5.0F, 1.2F, 1.2F);
         p.rz = -sd * 0.5F;
         m.block("k" + i, "l" + i, g, g, sd * 4.8F, 0.0F, 0.0F, -0.5F, -6.5F, -0.5F, 1.0F, 6.5F, 1.0F).rot(0.0F, 0.0F, sd * 0.75F);
      }
      for (int i = -1; i <= 1; i += 2) {
         String n = i < 0 ? "R" : "L";
         m.block("arm" + n, null, o, o, i * 4.0F, 6.0F, -3.0F, -1.0F, -1.0F, -6.0F, 2.0F, 2.0F, 6.0F).rot(0.2F, -i * 0.5F, 0.0F);
         m.block("cl" + n, "arm" + n, g, g, 0.0F, 0.0F, -6.0F, -1.8F, 0.0F, -6.0F, 3.6F, 2.2F, 6.5F).glow();
         m.block("cb" + n, "arm" + n, o, o, 0.0F, 0.0F, -6.0F, -1.6F, -1.8F, -5.0F, 3.2F, 1.8F, 5.5F);
      }
      return m;
   }

   private Stage.Model gator() {
      Stage.Model m = this.skin("alligator");
      int[] d = this.a.block("green_terracotta");
      int[] y = this.a.block("yellow_terracotta");
      int[] w = this.a.white();
      // Schnauze aus Blöcken am Kopf: Oberkiefer, Unterkiefer, Zähne; Schwanz mit Rückenkamm
      m.block("jawT", "head", d, d, 0.0F, 3.0F, -4.0F, -3.0F, 0.0F, -9.0F, 6.0F, 2.6F, 9.5F).tint(0xFF6E8A60);
      m.block("jawB", "head", d, y, 0.0F, 2.6F, -4.0F, -2.8F, -2.0F, -8.6F, 5.6F, 1.9F, 9.0F).tint(0xFF7E9A68);
      for (int i = 0; i < 12; i++) {
         float x = i % 2 == 0 ? -2.9F : 2.1F;
         m.block("tt" + i, "jawT", w, w, x, 0.0F, -8.4F + (i / 2) * 1.6F, 0.0F, -1.2F, 0.0F, 0.8F, 1.3F, 0.8F);
         m.block("tb" + i, "jawB", w, w, x, 0.0F, -7.8F + (i / 2) * 1.5F, 0.0F, -0.2F, 0.0F, 0.7F, 1.2F, 0.7F);
      }
      m.block("nos", "jawT", d, d, 0.0F, 2.6F, -8.6F, -1.6F, 0.0F, 0.0F, 3.2F, 0.9F, 2.0F).tint(0xFF5E7A50);
      String par = "body";
      for (int i = 0; i < 6; i++) {
         float q = 4.6F - i * 0.65F;
         m.block("ta" + i, par, d, d, 0.0F, i == 0 ? 1.0F : -6.0F, i == 0 ? 1.0F : 0.0F, -q / 2, -6.4F, -q / 2, q, 6.8F, q).tint(0xFF6E8A60);
         m.block("rg" + i, "ta" + i, d, d, 0.0F, 0.0F, 0.0F, -0.6F, -5.0F, q / 2, 1.2F, 3.0F, 1.4F).tint(0xFF48603C);
         par = "ta" + i;
      }
      return m;
   }

   private Stage.Model phantom() {
      int[] t = this.a.tex("minecraft:textures/entity/phantom/phantom.png", 64, 0xFF4060A0);
      int[] w = this.a.white();
      Stage.Model m = new Stage.Model();
      m.height = 6.0F;
      m.uv("body", null, t, 0, 8, 0.0F, 0.0F, 0.0F, -3.0F, -1.0F, -8.0F, 5, 3, 9, 0.0F);
      m.uv("tail", "body", t, 3, 20, 0.0F, 1.0F, 1.0F, -2.0F, -1.0F, 0.0F, 3, 2, 6, 0.0F);
      m.uv("tip", "tail", t, 4, 29, 0.0F, 0.0F, 6.0F, -1.0F, -0.5F, 0.0F, 1, 1, 6, 0.0F);
      m.uv("wL", "body", t, 23, 12, 2.0F, 2.0F, -8.0F, 0.0F, -2.0F, 0.0F, 6, 2, 9, 0.0F);
      m.uv("vL", "wL", t, 16, 24, 6.0F, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, 13, 1, 9, 0.0F);
      m.uv("wR", "body", t, 23, 12, -3.0F, 2.0F, -8.0F, -6.0F, -2.0F, 0.0F, 6, 2, 9, 0.0F).mir();
      m.uv("vR", "wR", t, 16, 24, -6.0F, 0.0F, 0.0F, -13.0F, -1.0F, 0.0F, 13, 1, 9, 0.0F).mir();
      m.uv("head", "body", t, 0, 0, 0.0F, 0.0F, -7.0F, -4.0F, -1.0F, -5.0F, 7, 3, 5, 0.0F);
      m.block("e1", "head", w, w, 0.0F, 0.0F, 0.0F, -3.6F, 0.6F, -5.1F, 1.4F, 1.0F, 0.2F).glow().tint(0xFF80FF60);
      m.block("e2", "head", w, w, 0.0F, 0.0F, 0.0F, 1.2F, 0.6F, -5.1F, 1.4F, 1.0F, 0.2F).glow().tint(0xFF80FF60);
      return m;
   }

   private int id;

   private Stage.Part b(Stage.Model m, int[] t, float x, float y, float z, float w, float h, float d) {
      return m.block("b" + this.id++, null, t, t, 0.0F, 0.0F, 0.0F, x, y, z, w, h, d);
   }

   /** Geisterschiff, Bug nach links. */
   private Stage.Model ship() {
      Stage.Model m = new Stage.Model();
      int[] p = this.a.block("dark_oak_planks");
      int[] l = this.a.block("dark_oak_log");
      int[] w = this.a.block("white_wool");
      for (int i = 0; i < 9; i++) {
         float k = Math.abs(i - 4) / 4.0F;
         float d = 30.0F - 18.0F * k * k;
         this.b(m, p, -72.0F + i * 16.0F, -4.0F, -d / 2, 16.0F, 14.0F + 10.0F * k * k, d).tint(0xFF789098);
      }
      for (int i = 0; i < 3; i++) {
         float x = -44.0F + i * 42.0F;
         this.b(m, l, x - 2.0F, 8.0F, -2.0F, 4.0F, i == 1 ? 92.0F : 72.0F, 4.0F);
         for (int j = 0; j < (i == 1 ? 3 : 2); j++) {
            float y = 28.0F + j * 22.0F;
            this.b(m, l, x - 18.0F + j * 3, y + 17.0F, -3.5F, 36.0F - j * 6, 2.0F, 2.0F);
            for (int q = 0; q < 4; q++) {
               if (Stage.rnd(i * 31 + j * 7 + q) > 0.22F) {
                  this.b(m, w, x - 16.0F + j * 3 + q * (8.0F - j * 1.4F), y + 3.0F * Stage.rnd(q + j * 5 + i), -4.5F, 7.6F - j * 1.4F, 16.0F - 3.0F * Stage.rnd(q + j * 5 + i), 1.0F).tint(0xFF6FA8B0);
               }
            }
         }
      }
      return m;
   }

   private Stage.Model fin() {
      Stage.Model m = new Stage.Model();
      int[] t = this.a.block("light_gray_concrete");
      for (int i = 0; i < 8; i++) {
         float d = 13.0F - i * 1.45F;
         this.b(m, t, -0.9F, i * 2.0F - 3.0F, -5.0F + i * 1.1F, 1.8F, 2.2F, d).tint(0xFF8EA0B4);
      }
      m.height = 14.0F;
      return m;
   }

   private Stage.Model trident() {
      Stage.Model m = new Stage.Model();
      int[] p = this.a.block("prismarine");
      int[] d = this.a.block("dark_prismarine");
      this.b(m, d, -0.7F, 0.0F, -0.7F, 1.4F, 26.0F, 1.4F);
      this.b(m, p, -4.0F, 25.0F, -0.8F, 8.0F, 1.8F, 1.6F);
      for (int i = -1; i <= 1; i++) {
         this.b(m, p, i * 3.3F - 0.7F, 26.0F, -0.7F, 1.4F, i == 0 ? 10.0F : 7.0F, 1.4F).glow();
      }
      m.height = 36.0F;
      return m;
   }

   private Stage.Model torch() {
      Stage.Model m = new Stage.Model();
      int[] l = this.a.block("stripped_jungle_log");
      int[] g = this.a.block("gold_block");
      this.b(m, l, -1.2F, -6.0F, -1.2F, 2.4F, 34.0F, 2.4F);
      this.b(m, g, -2.6F, 26.0F, -2.6F, 5.2F, 3.0F, 5.2F);
      this.b(m, l, -2.0F, 29.0F, -2.0F, 4.0F, 2.0F, 4.0F);
      return m;
   }

   private Stage.Model tree(String log, String leaf, int seed, int tint) {
      Stage.Model m = new Stage.Model();
      int[] l = this.a.block(log);
      l = new int[]{l[0], l[1], 16, 16};
      int[] f = this.a.block(leaf);
      float x = 0.0F;
      float z = 0.0F;
      int n = 5 + seed % 3;
      for (int i = 0; i < n; i++) {
         this.b(m, l, x - 3.5F, i * 14.0F, z - 3.5F, 7.0F, 15.0F, 7.0F);
         x += (Stage.rnd(seed + i) - 0.5F) * 6.0F;
         z += (Stage.rnd(seed + i + 9) - 0.5F) * 6.0F;
      }
      // Stelzwurzeln
      for (int i = 0; i < 4; i++) {
         m.block("r" + i, null, l, l, 0.0F, 12.0F, 0.0F, -1.5F, -16.0F, -1.5F, 3.0F, 17.0F, 3.0F).rot(0.6F, i * 1.57F + 0.4F, 0.0F);
      }
      float y = n * 14.0F;
      for (int i = 0; i < 11; i++) {
         float w = 16.0F + 16.0F * Stage.rnd(seed * 3 + i);
         float ax = x + (Stage.rnd(seed * 5 + i) - 0.5F) * 36.0F;
         float az = z + (Stage.rnd(seed * 7 + i) - 0.5F) * 36.0F;
         float ay = y - 10.0F + 18.0F * Stage.rnd(seed * 11 + i);
         this.b(m, f, ax - w / 2, ay, az - w / 2, w, 8.0F, w).tint(tint);
         if (i % 2 == 0) {
            this.b(m, f, ax - 2.0F, ay - 14.0F - 10.0F * Stage.rnd(seed + i * 3), az - 2.0F, 4.0F, 25.0F, 4.0F).tint(tint);
         }
      }
      return m;
   }

   private Stage.Model palm(int seed) {
      Stage.Model m = new Stage.Model();
      int[] l = this.a.block("jungle_log");
      int[] f = this.a.block("jungle_leaves");
      float x = 0.0F;
      for (int i = 0; i < 8; i++) {
         this.b(m, l, x - 2.5F, i * 10.0F, -2.5F, 5.0F, 10.5F, 5.0F);
         x += 0.5F + i * 0.45F;
      }
      for (int i = 0; i < 8; i++) {
         float an = i * 0.785F + seed;
         m.block("p" + i, null, f, f, x, 80.0F, 0.0F, -3.5F, -1.0F, -22.0F, 7.0F, 2.0F, 22.0F).rot(0.25F + 0.2F * (i % 2), an, 0.0F).tint(0xFF6FC050);
         m.block("o" + i, "p" + i, f, f, 0.0F, 0.0F, -21.0F, -2.8F, -1.0F, -14.0F, 5.6F, 2.0F, 14.0F).rot(-0.75F, 0.0F, 0.0F).tint(0xFF5FB048);
      }
      return m;
   }

   /** Richtiger Hai aus Blöcken (Nase bei −z), 46 px lang. */
   private Stage.Model bigShark() {
      Stage.Model m = new Stage.Model();
      m.height = 8.0F;
      int[] g = this.a.block("light_gray_concrete");
      int[] w = this.a.block("white_concrete");
      int[] r = this.a.block("red_wool");
      int[] k = this.a.white();
      int top = 0xFF7C92AC;
      m.block("body", null, g, w, 0.0F, 0.0F, 0.0F, -4.5F, -1.0F, -8.0F, 9.0F, 6.0F, 16.0F).tint(top);
      m.block("belly", "body", w, w, 0.0F, 0.0F, 0.0F, -4.0F, -3.5F, -8.0F, 8.0F, 2.6F, 15.0F);
      m.block("head", "body", g, g, 0.0F, 0.0F, -8.0F, -4.0F, 0.0F, -9.0F, 8.0F, 4.6F, 9.5F).tint(top);
      m.block("nose", "head", g, g, 0.0F, 0.0F, -9.0F, -2.8F, 0.6F, -4.0F, 5.6F, 3.0F, 4.2F).tint(top);
      m.block("gum", "head", r, r, 0.0F, 0.0F, 0.0F, -3.4F, -0.5F, -8.6F, 6.8F, 0.7F, 8.4F);
      m.block("jaw", "body", w, r, 0.0F, -1.2F, -7.5F, -3.5F, -2.0F, -8.5F, 7.0F, 1.9F, 9.0F);
      for (int i = 0; i < 14; i++) {
         float x = i < 10 ? (i % 2 == 0 ? -3.4F : 2.6F) : -2.4F + (i - 10) * 1.35F;
         float z = i < 10 ? -8.0F + (i / 2) * 1.6F : -8.6F;
         m.block("t" + i, "head", k, k, x, -0.4F, z, 0.0F, -1.6F, 0.0F, 0.8F, 1.7F, 0.8F);
         m.block("u" + i, "jaw", k, k, x, -0.2F, z + 0.4F, 0.0F, 0.0F, 0.0F, 0.7F, 1.5F, 0.7F);
      }
      for (int i = -1; i <= 1; i += 2) {
         m.block("e" + i, "head", k, k, 0.0F, 0.0F, 0.0F, i < 0 ? -4.2F : 3.2F, 2.2F, -6.5F, 1.0F, 1.3F, 1.3F).tint(0xFF050508);
         m.block("f" + i, "body", g, g, i * 4.0F, -1.0F, -3.0F, i < 0 ? -9.0F : 0.0F, -0.6F, 0.0F, 9.0F, 1.2F, 4.5F).rot(0.0F, -i * 0.45F, -i * 0.35F).tint(top);
         for (int j = 0; j < 3; j++) {
            m.block("g" + i + j, "body", k, k, 0.0F, 0.0F, 0.0F, i < 0 ? -4.6F : 4.2F, 0.0F, -6.5F + j * 1.4F, 0.4F, 3.2F, 0.5F).tint(0xFF2C3848);
         }
      }
      for (int i = 0; i < 5; i++) {
         m.block("d" + i, "body", g, g, 0.0F, 0.0F, 0.0F, -0.6F, 5.0F + i * 1.3F, -3.0F + i * 1.2F, 1.2F, 1.4F, 6.5F - i * 1.2F).tint(top);
      }
      m.block("t", "body", g, w, 0.0F, 1.5F, 8.0F, -3.0F, -2.6F, -0.5F, 6.0F, 5.2F, 8.0F).tint(top);
      m.block("tt", "t", g, g, 0.0F, 0.0F, 7.0F, -1.8F, -1.5F, 0.0F, 3.6F, 3.4F, 6.5F).tint(top);
      for (int i = 0; i < 5; i++) {
         m.block("c" + i, "tt", g, g, 0.0F, 0.0F, 5.0F, -0.6F, 0.5F + i * 1.5F, i * 1.1F, 1.2F, 1.6F, 3.4F - i * 0.35F).tint(top);
         m.block("b" + i, "tt", g, g, 0.0F, 0.0F, 5.0F, -0.6F, -1.0F - i * 1.2F, i * 0.9F, 1.2F, 1.3F, 3.0F - i * 0.4F).tint(top);
      }
      return m;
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

   private static float smooth(float v) {
      v = c01(v);
      return v * v * (3.0F - 2.0F * v);
   }

   private static float hump(float v) {
      return v <= 0.0F || v >= 1.0F ? 0.0F : sin(v * Math.PI);
   }

   private static float face(float x, float z, float tx, float tz) {
      return (float)Math.atan2(x - tx, z - tz);
   }

   /** Punkt im Kameraraum (rechts, hoch, vorwärts) in Weltkoordinaten. */
   private float[] cam(float x, float y, float z) {
      Stage s = this.s;
      float a = x + s.camX;
      float c = z + s.camZ - 24.0F;
      return new float[]{a * s.cosY + c * s.sinY, y + s.camY, 24.0F - a * s.sinY + c * s.cosY};
   }

   /** Versuch k: holt bis 0,55 aus (genau zur Trefferzeit), danach Nachschwung bis 1. Misslungen: bleibt bei 0,42 hängen und sinkt zurück. */
   private float atk(int k) {
      float u = (this.T - ATK[k]) / (ATT[k] - ATK[k]);
      if (this.boa || k > this.hits || u <= 0.0F) {
         return 0.0F;
      }
      float e = this.T - ATT[k];
      if (k == this.hits) {
         return 0.42F * (u < 1.0F ? u : 1.0F - smooth(e / 0.4F));
      }
      return u < 1.0F ? 0.55F * u : e < 0.55F ? 0.55F + 0.45F * e / 0.55F : 0.0F;
   }

   /** Sekunden seit dem Gelingen von Versuch k oder -1. */
   private float hit(int k) {
      return !this.boa && k < this.hits && this.T >= ATT[k] ? this.T - ATT[k] : -1.0F;
   }

   /** Brocken spritzen von einem Punkt weg. */
   private void burst(float x, float y, float z, float e, float power, int n, int[] tex, int col, boolean glow, int seed) {
      if (e < 0.0F || e > 0.9F) {
         return;
      }
      for (int i = 0; i < n; i++) {
         int q = seed * 97 + i * 5 + 3000;
         float an = rnd(q) * 6.283F;
         float v = power * (0.3F + rnd(q + 1));
         float w = power * (0.03F + 0.05F * rnd(q + 2)) * (1.0F - e);
         this.s.cube(x + cos(an) * v * e, y + power * (rnd(q + 3) * 1.3F - 0.2F) * e - 4.0F * e * e, z + sin(an) * v * e, w, w, w, e * 9.0F, e * 7.0F + i, i, tex, tex, col, glow);
      }
   }

   /** Ergebnis jedes Versuchs: gelungen = goldener Funkenring um die Kreatur, misslungen = die Aktion verpufft in Rauch. */
   private void outcome() {
      Stage s = this.s;
      if (this.mob.equals("Great White Shark")) {
         return;
      }
      for (int k = 0; k < 3 && k <= this.hits; k++) {
         float e = this.T - ATT[k];
         if (e < 0.0F || e > 1.1F) {
            continue;
         }
         float y = this.mob.equals("Wiki Tiki") ? this.BY + 0.5F + k * 1.46F : this.mid;
         s.key(s.depth(this.BX, this.BZ) - 2.4F);
         if (k < this.hits) {
            float al = c01(1.0F - e / 0.9F);
            s.glow(this.BX, y, this.BZ - 1.6F, 1.6F + 3.0F * e, 0xFFD870, 0.5F * al * al);
            for (int i = 0; i < 40; i++) {
               float an = i * 0.157F + e * 2.0F;
               float r = 1.2F + 4.2F * out(e);
               float w = (0.1F + 0.12F * rnd(i + 3100)) * al;
               s.bill(this.BX + cos(an) * r, y + sin(an) * r * 0.45F + 0.2F * sin(i * 2.0F), this.BZ - 1.6F - 0.3F * sin(an), w, w, this.a.white(), Stage.col(i % 3 == 0 ? 0xFFFFFF : 0xFFD850, al), true);
            }
         } else {
            float al = c01(1.0F - e / 1.1F);
            for (int i = 0; i < 26; i++) {
               float an = rnd(i + 3200) * 6.283F;
               float r = (0.5F + 2.2F * rnd(i + 3220)) * (0.5F + e);
               float w = 0.9F + 1.6F * e;
               s.bill(this.BX + cos(an) * r, y + sin(an) * r * 0.7F + 1.3F * e, this.BZ - 1.6F, w, w, this.a.soft(), Stage.col(i % 2 == 0 ? 0x4A4650 : 0x706A78, 0.5F * al), true);
            }
         }
      }
   }

   private float attack() {
      return hump(this.atk(0)) + hump(this.atk(1)) + hump(this.atk(2));
   }

   /** Balken zwischen zwei Punkten. */
   private void seg(float x0, float y0, float z0, float x1, float y1, float z1, float w, int[] tex, int col, boolean glow) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float dz = z1 - z0;
      float l = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (l > 1.0E-4F) {
         this.s.cube((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, w, w, l + w * 0.35F, -(float)Math.asin(Math.max(-1.0F, Math.min(1.0F, dy / l))), (float)Math.atan2(dx, dz), 0.0F, tex, tex, col, glow);
      }
   }

   private int[] liquid(int off) {
      int f = this.mood.lava ? (int)(this.T * 10.0F) : (int)(this.T * 14.0F);
      return this.a.frame(this.mood.lava ? "lava_still" : "water_still", f + off);
   }

   private int liquidCol(float white) {
      return this.mood.lava ? Stage.mix(0xFFFFFFFF, 0xFFFFE890, white) : Stage.mix(this.mood.water, 0xFFF4FCFF, white);
   }

   /** Fontäne: Brocken aus Wasser oder Lava fliegen hoch und fallen zurück. */
   private void fountain(float x, float z, float age, float power, int n, int seed) {
      if (age < 0.0F || age > 1.7F) {
         return;
      }
      Stage s = this.s;
      for (int i = 0; i < n; i++) {
         int q = seed * 131 + i * 7;
         float an = rnd(q) * 6.283F;
         float v = power * ((power > 4.0F ? 0.6F : 0.3F) + 0.75F * rnd(q + 1));
         float vy = power * (1.6F + 2.4F * rnd(q + 2)) * (1.25F - 0.6F * rnd(q + 1));
         float g = age - 0.12F * rnd(q + 3);
         float y = vy * g - 6.2F * g * g;
         if (g < 0.0F || y < -0.1F) {
            continue;
         }
         float px = x + cos(an) * v * g;
         float pz = z + sin(an) * v * g;
         float w = (0.1F + 0.22F * rnd(q + 4)) * (1.0F - 0.35F * g) * Math.min(1.5F, 0.6F + power * 0.18F);
         s.at(px, pz);
         s.cube(px, y, pz, w, w * 1.6F, w, g * 5.0F * rnd(q + 5), g * 6.0F, i, this.bit(this.liquid(i), i), this.bit(this.liquid(i), i), this.liquidCol(0.1F + 0.6F * rnd(q + 6)), this.mood.lava);
      }
      // Gischtkranz nur bei großen Einschlägen
      if (power < 1.45F) {
         return;
      }
      float r = power * 0.75F * out(age * 1.4F) + 0.3F;
      s.at(x, z);
      for (int i = 0; i < 16; i++) {
         float an = i * 0.3927F + seed;
         float h = 0.55F * power * 0.4F * hump(age * 0.8F + 0.12F);
         s.cube(x + cos(an) * r, h / 2, z + sin(an) * r, 0.5F, h, 0.35F, 0.0F, -an + 1.57F, 0.0F, this.liquid(i), this.liquid(i), this.liquidCol(0.3F), this.mood.lava);
      }
   }

   private int[] bit(int[] t, int i) {
      return new int[]{t[0] + (i * 5 & 3) * 4, t[1] + (i * 3 & 3) * 4, 4, 4};
   }

   private void fire(float x, float y, float z, float w, float h, boolean soul, float al) {
      if (al < 0.02F || h < 0.02F) {
         return;
      }
      int f = (int)(this.T * 20.0F) + (int)(x * 7.0F);
      int[] t0 = this.a.frame(soul ? "soul_fire_0" : "fire_0", f);
      int[] t1 = this.a.frame(soul ? "soul_fire_1" : "fire_1", f + 5);
      int c = Stage.col(0xFFFFFF, al);
      this.s.glow(x, y + h * 0.4F, z, Math.max(w, h), soul ? 0x40D0FF : 0xFF8020, 0.4F * al);
      float r = w * 0.42F;
      for (int i = -1; i <= 1; i += 2) {
         this.s.quad(x - i * r, y + h, z - r, x - i * r, y, z - r, x + i * r, y, z + r, x + i * r, y + h, z + r, i < 0 ? t0 : t1, c, true);
      }
      this.s.bill(x, y + h * 0.45F, z, w, h * 0.9F, t1, c, true);
   }

   /** Zackiger Blitz mit Ästen. */
   private void bolt(float x0, float y0, float z0, float x1, float y1, float z1, int seed, float w, int col, float al) {
      if (al < 0.03F) {
         return;
      }
      int n = 9;
      float lx = x0;
      float ly = y0;
      float lz = z0;
      float j = 0.09F * (Math.abs(y1 - y0) + Math.abs(x1 - x0));
      for (int i = 1; i <= n; i++) {
         float f = i / (float)n;
         float e = i == n ? 0.0F : j;
         float nx = x0 + (x1 - x0) * f + (rnd(seed + i * 3) - 0.5F) * e * 2.0F;
         float ny = y0 + (y1 - y0) * f + (rnd(seed + i * 3 + 1) - 0.5F) * e;
         float nz = z0 + (z1 - z0) * f + (rnd(seed + i * 3 + 2) - 0.5F) * e;
         this.s.beam(lx, ly, lz, nx, ny, nz, w * 3.4F, this.a.white(), Stage.col(col, 0.28F * al), true);
         this.s.beam(lx, ly, lz, nx, ny, nz, w, this.a.white(), Stage.col(0xFFFFFF, al), true);
         if (rnd(seed + i * 11) < 0.4F) {
            float bx = nx + (rnd(seed + i * 5) - 0.5F) * 3.0F;
            float by = ny - 0.8F - rnd(seed + i * 7);
            this.s.beam(nx, ny, nz, bx, by, nz, w * 0.6F, this.a.white(), Stage.col(col, 0.8F * al), true);
         }
         lx = nx;
         ly = ny;
         lz = nz;
      }
   }

   private float FX;
   private float FY;
   private float FR;

   /** Schwärme werden von der Explosion weggeschleudert; tauchen ab, wenn die Beute entkommt. */
   private void fling(int seed, float x, float z) {
      this.FX = this.FY = this.FR = 0.0F;
      if (this.dead > 0.0F) {
         float d = this.dead;
         this.FX = d * (4.0F + 3.0F * rnd(seed));
         this.FY = d * (5.0F + 3.0F * rnd(seed + 1)) - 6.0F * d * d;
         this.FR = d * (6.0F + 5.0F * rnd(seed + 2)) * (rnd(seed + 3) < 0.5F ? -1.0F : 1.0F);
      } else if (this.gone > 0.0F) {
         this.FY = -3.5F * this.gone;
      }
   }

   private float LX;
   private float LY;
   private float LZ;
   private float LYAW;
   private float LP;

   /** Springer im Kreis: kommt aus dem Wasser, fliegt einen Bogen, taucht ein. false = gerade unter Wasser. */
   private boolean leap(int i, float per, float R, float span, float height) {
      float c = (this.T + 10.0F) / per + rnd(i * 17);
      int n = (int)c;
      float u = (c - n) * 1.5F;
      float an = rnd(i * 31 + n * 7) * 6.283F;
      float r = R * (0.85F + 0.4F * rnd(i * 13 + n));
      float dir = rnd(i + n * 3) < 0.5F ? 1.0F : -1.0F;
      float cx = cos(an) * r;
      float cz = 24.0F + sin(an) * r * 0.8F;
      if (cz < 21.2F && Math.abs(cx) < 3.2F) {
         cx = (cx < 0.0F ? -1.0F : 1.0F) * (3.2F + rnd(i));
      }
      float tx = -sin(an) * dir;
      float tz = cos(an) * dir;
      if (this.T < 0.9F) {
         return false;
      }
      this.fountain(cx - tx * span / 2, cz - tz * span / 2, u * per / 1.5F, 1.1F, 8, i + n * 9);
      this.fountain(cx + tx * span / 2, cz + tz * span / 2, (u - 0.95F) * per / 1.5F, 1.3F, 9, i + n * 9 + 5);
      if (u > 1.0F) {
         return false;
      }
      this.LX = cx + tx * span * (u - 0.5F);
      this.LZ = cz + tz * span * (u - 0.5F);
      this.LY = height * 4.0F * u * (1.0F - u) - 0.45F;
      this.LYAW = (float)Math.atan2(-tx, -tz);
      this.LP = -(float)Math.atan2(height * 4.0F * (1.0F - 2.0F * u), span);
      this.fling(i * 7 + 60, this.LX, this.LZ);
      this.LX += cos(an) * this.FX;
      this.LZ += sin(an) * this.FX;
      this.LY += this.FY;
      return true;
   }

   /** Fangarm aus Gliedern; lean neigt ihn zur Mitte, slam schlägt ihn aufs Wasser. */
   private void tentacle(float x, float z, float h, int n, float w, int[] tex, int col, int ringCol, float lean, float slam, int seed) {
      if (h <= 0.05F) {
         return;
      }
      float len = h / n;
      float dir = (float)Math.atan2(-x, 24.0F - z);
      float y = -0.4F;
      float a0 = 0.0F;
      for (int j = 0; j < n; j++) {
         float f = j / (float)n;
         a0 += lean / n + slam * 1.9F / n + 0.11F * sin(this.T * 2.6F - j * 0.55F + seed * 1.7F) * (0.4F + f);
         float yaw = dir + 0.5F * f * sin(this.T * 1.5F + seed);
         float dx = sin(a0) * sin(yaw) * len;
         float dz = sin(a0) * cos(yaw) * len;
         float dy = cos(a0) * len;
         float q = w * (1.0F - 0.78F * f) * (1.0F + 0.06F * sin(this.T * 6.0F - j));
         this.s.at(x, z);
         this.seg(x, y, z, x + dx, y + dy, z + dz, q, tex, col, false);
         if (ringCol != 0 && j % 2 == 1) {
            float p = 0.55F + 0.45F * sin(this.T * 7.0F - j * 0.9F + seed);
            this.seg(x + dx * 0.3F, y + dy * 0.3F, z + dz * 0.3F, x + dx * 0.55F, y + dy * 0.55F, z + dz * 0.55F, q * 1.14F, this.a.white(), Stage.col(Stage.mix(0xFF102040, ringCol | 0xFF000000, p) & 0xFFFFFF, 1.0F), true);
         }
         x += dx;
         y += dy;
         z += dz;
      }
   }

   // ---------------------------------------------------------------- Bild

   /** Ganzes Bild aufbauen. ms seit Beginn, level 0–3 = Treffer, w × h = GUI-Größe. */
   void build(long ms, int level, int w, int h) {
      Stage s = this.s;
      float t = this.T = ms / 1000.0F;
      this.hits = Math.max(0, Math.min(3, level));
      this.miss = this.hits >= 3 ? 99.0F : ATT[this.hits];
      this.up = out((t - 0.45F) / 0.75F);
      boolean jaws = this.mob.equals("Great White Shark");
      this.hurt = this.prime = this.dead = this.pop = 0.0F;
      this.win = this.hits >= 3 ? Math.max(0.0F, t - (jaws ? CHOMP : WIN)) : 0.0F;
      this.gone = smooth((t - this.miss - 0.6F) / 1.1F);
      this.charge = c01((t - 1.0F) / 3.9F);
      float attack = this.attack();
      s.begin();
      s.alpha = this.fade;
      this.camera(w, h, attack);
      // Wellenringe: Auftauchen, Treffer, Angriffe, Explosion
      this.ring[0] = t - 0.45F;
      for (int k = 0; k < 3; k++) {
         this.ring[1 + k] = k < this.hits ? t - ATT[k] : -1.0F;
         this.ring[4 + k] = -1.0F;
      }
      this.ring[7] = this.win > 0.0F ? this.win : t - this.miss - 0.8F;

      // Licht
      int gl = this.mood.glow;
      s.rimC = 0xFF000000 | (this.win > 0.0F ? 0xFFD060 : gl);
      s.rim = 0.4F + 0.3F * this.charge;
      float bang = this.win > 0.0F ? Math.max(0.0F, 1.0F - this.win * 1.1F) : 0.0F;
      s.light(0.0F, 1.2F, 22.2F, gl, 0.7F * this.up + 0.7F * this.charge + attack, 4.0F);
      s.light(0.0F, 4.5F, 25.8F, gl, 0.5F * this.up, 4.0F);
      s.light(0.0F, 2.4F, 22.0F, 0xFFC860, 3.5F * bang, 4.0F + 8.0F * bang);
      float[] lamp = this.cam(0.0F, -0.2F, 2.6F);
      s.light(lamp[0], lamp[1], lamp[2], 0xFFB060, 0.65F, 3.0F);

      this.sky();
      this.surface();
      this.scenery();
      this.weather();
      this.boat();
      if (t > 0.1F && t < 0.9F && !jaws) {
         this.bubbles(c01((t - 0.1F) / 0.5F));
      }
      if (!jaws) {
         this.fountain(0.0F, 24.0F, t - 0.42F, 3.4F, 70, 3);
      }

      // Haltung der Kreatur
      this.side = sin(t * 1.15F);
      this.BX = 0.55F * this.side * this.up;
      this.BY = 0.14F * sin(t * 2.1F);
      this.BZ = 24.0F + 0.7F * this.hurt - 0.5F * attack;
      this.BP = -0.22F * this.hurt;

      if (this.gone > 0.0F) {
         if (this.esc == SINK) {
            this.BY -= 7.0F * this.gone;
         } else if (this.esc == AWAY) {
            this.BY += 8.0F * this.gone * this.gone;
            this.BZ += 16.0F * this.gone;
            this.BX += 7.0F * this.gone;
         } else {
            s.alpha = this.fade * (1.0F - this.gone);
         }
      }
      switch (this.mob) {
         case "Thunder" -> this.thunder(attack);
         case "Lord Jawbus" -> this.jawbus(attack);
         case "Plhlegblast" -> this.plhleg(attack);
         case "Ragnarok" -> this.ragnarok(attack);
         case "Fiery Scuttler" -> this.scuttler(attack);
         case "Grim Reaper" -> this.reaper(attack);
         case "Phantom Fisher" -> this.phantomFisher(attack);
         case "Yeti" -> this.yeti(attack);
         case "Reindrake" -> this.drake(attack);
         case "Great White Shark" -> this.shark(attack);
         case "Blue Ringed Octopus" -> this.octopus(attack);
         case "Sea Emperor" -> this.emperor(attack);
         case "Water Hydra" -> this.hydra(attack);
         case "Alligator" -> this.alligator(attack);

         default -> this.tiki(attack);
      }
      s.alpha = this.fade;
      if (this.gone > 0.0F && this.esc == SINK) {
         this.fountain(this.BX, 24.0F, t - this.miss - 0.85F, 2.6F, 40, 71);
      }
      this.outcome();
      this.finale();
      this.flash = this.pop;
      this.flashRgb = this.popRgb;
      for (int k = 0; k < this.hits && this.pop <= 0.0F; k++) {
         float e = t - ATT[k];
         if (e >= 0.0F && e < 0.1F) {
            this.flash = 0.18F * (1.0F - e / 0.1F);
            this.flashRgb = 0xFFF2D0;
         }
      }
      if (this.win > 0.0F && !jaws) {
         this.flash = Math.max(0.0F, 0.6F - this.win * 2.6F);
         this.flashRgb = 0xFFF0B8;
      } else if (this.lightning() > 0.6F) {
         this.flash = Math.max(this.flash, 0.14F);
         this.flashRgb = 0xD8ECFF;
      }
   }

   private void camera(int w, int h, float attack) {
      Stage s = this.s;
      float t = this.T;
      float in = smooth(t / 1.5F);
      float slow = this.hits >= 2 ? smooth((t - ATT[2] + 1.0F) / 0.5F) * (1.0F - smooth((t - ATT[2] - 0.2F) / 0.6F)) : 0.0F;
      float d = this.dist + 3.2F * (1.0F - in) - 0.5F * this.charge;
      float yaw = 0.34F * sin(t * 0.62F - 0.7F) * in + 0.1F * this.dead;
      s.cosY = cos(yaw);
      s.sinY = sin(yaw);
      s.camZ = 24.0F - d;
      s.camX = 0.14F * sin(t * 0.8F);
      s.camY = 1.35F + 0.95F * in + 0.1F * sin(t * 1.5F);
      s.fS = h * (0.95F + 0.12F * slow);
      float k = 0.0F;
      for (int i = 0; i < this.hits; i++) {
         k = Math.max(k, 1.0F - Math.abs(t - ATT[i] - 0.12F) * 4.0F);
      }
      k = Math.max(k, 0.9F * (1.0F - Math.abs(t - 0.62F) * 2.5F));
      k = Math.max(k, 0.45F * attack);
      k = Math.max(k, 0.5F * this.prime);
      if (this.win > 0.0F) {
         k = Math.max(k, 2.2F * (1.0F - this.win * 1.3F));
      }
      k = Math.max(0.0F, k);
      float mid = this.mid;
      if (this.mob.equals("Great White Shark")) {
         // Blick auf die Pose, beim Sprung hoch zum Hai
         mid = 1.6F + (this.hits >= 3 ? 1.5F * smooth((t - JUMP) / 0.4F) : 0.0F);
      }
      s.cxS = w / 2.0F + h * 0.011F * k * sin(t * 71.0F);
      float look = this.up * 0.8F * (mid - 2.3F) * (1.0F - 0.7F * Math.max(this.gone * (this.esc == AWAY ? 0.0F : 1.0F), c01(this.dead)));
      if (this.esc == AWAY) {
         look += 3.0F * this.gone;
      }
      s.horS = h * 0.46F + look * s.fS / d + h * 0.011F * k * sin(t * 59.0F + 1.0F) + h * 0.006F * sin(t * 1.5F + 0.6F);
      this.horizon = s.horS / h;
   }

   /** Blitz am Himmel bei Sturm (0–1). */
   private float lightning() {
      if (!(this.mood.weather == RAIN || this.mob.equals("Thunder"))) {
         return 0.0F;
      }
      float per = this.mob.equals("Thunder") ? 0.55F : 1.3F;
      float c = this.T / per;
      float f = c - (int)c;
      return rnd((int)c * 7 + 3) < 0.75F && f * per < 0.22F ? 1.0F - f * per / 0.22F : 0.0F;
   }

   private void sky() {
      Stage s = this.s;
      int[] w = this.a.white();
      boolean moon = this.mood.weather == FLIES || this.mood.weather == SNOW;
      // Sonne oder Mond mit Hof
      float[] m = {this.mob.equals("Great White Shark") ? -9.0F : 13.0F, moon ? 19.0F : 6.0F, 74.0F};
      s.key(117.0F);
      int mc = this.mood.lava ? 0xFF5020 : this.mob.equals("Great White Shark") ? 0xFFB050 : 0xE8F4FF;
      if (this.mood.weather != RAIN) {
         s.glow(m[0], m[1], m[2], moon ? 13.0F : 24.0F, mc, moon ? 0.35F : 0.55F);
         s.bill(m[0], m[1], m[2] - 0.5F, moon ? 6.0F : 10.0F, moon ? 6.0F : 10.0F, w, Stage.col(mc, 0.95F), true);
         if (moon) {
            s.bill(m[0] - 1.0F, m[1] + 0.9F, m[2] - 1.0F, 1.2F, 1.2F, w, 0x30506080, true);
            s.bill(m[0] + 1.3F, m[1] - 1.2F, m[2] - 1.0F, 1.6F, 1.6F, w, 0x30506080, true);
         }
      }
      if (moon) {
         for (int i = 0; i < 70; i++) {
            float q = 0.25F + 0.2F * rnd(i + 5);
            s.bill((rnd(i) - 0.5F) * 130.0F, 9.0F + 38.0F * rnd(i + 99), 78.0F, q, q, w, Stage.col(0xE8F0FF, 0.35F + 0.5F * Math.abs(sin(this.T * 1.5F + i))), true);
         }
      }
      if (this.mood.weather == SNOW) {
         // Nordlicht
         for (int b = 0; b < 3; b++) {
            for (int i = 0; i < 26; i++) {
               float x = -52.0F + i * 4.0F;
               float y = 21.0F + b * 6.0F + 3.0F * sin(i * 0.4F + this.T * 0.7F + b * 2.0F);
               float y1 = 21.0F + b * 6.0F + 3.0F * sin((i + 1) * 0.4F + this.T * 0.7F + b * 2.0F);
               float al = 0.1F + 0.1F * sin(i * 0.8F + this.T * 1.4F + b);
               s.quad(x, y + 10.0F, 77.0F, x, y, 77.0F, x + 4.0F, y1, 77.0F, x + 4.0F, y1 + 10.0F, 77.0F, w, Stage.col(b == 1 ? 0xA060FF : 0x50FFB0, Math.max(0.0F, al)), true);
            }
         }
      }
      // Wolkendecke: im Sturm dunkel und kreisend
      boolean storm = this.mood.weather == RAIN || this.mood.lava;
      int cc = storm ? Stage.mix(0xFF000000 | this.mood.sky0, 0xFF000000 | this.mood.sky1, 0.45F) : Stage.mix(0xFF000000 | this.mood.sky1, 0xFFFFFFFF, 0.25F);
      float lt = this.lightning();
      for (int i = 0; i < 34; i++) {
         float an = rnd(i + 300) * 6.283F + this.T * (storm ? 0.14F : 0.03F);
         float r = 12.0F + 34.0F * rnd(i + 320);
         float z = 34.0F + sin(an) * r;
         if (z < 18.0F) {
            continue;
         }
         float cw = 5.0F + 8.0F * rnd(i + 340);
         s.key(100.0F + z * 0.1F);
         s.cube(cos(an) * r * 1.3F, 12.5F + 4.0F * rnd(i + 360) + z * 0.06F, z, cw, 1.3F, cw * 0.7F, 0.0F, 0.0F, 0.0F, w, w, Stage.mix(cc, 0xFFE8F4FF, lt * 0.5F * rnd(i + (int)(this.T * 2.0F))) & 0xFFFFFF | 0xD0000000, true);
      }
      if (lt > 0.0F && this.mood.weather == RAIN) {
         int q = (int)(this.T / 1.3F) * 13;
         s.key(98.0F);
         float x = (rnd(q) - 0.5F) * 46.0F;
         this.bolt(x, 17.0F, 56.0F, x + 4.0F * (rnd(q + 1) - 0.5F), 0.0F, 54.0F, q, 0.16F, 0x90C8FF, lt);
      }
      // ferne Berge
      for (int i = 0; i < 22; i++) {
         float x = -60.0F + i * 5.6F;
         float hh = 2.5F + 6.0F * rnd(i + 400) * (0.4F + Math.abs(x) / 60.0F);
         s.key(96.0F);
         s.cube(x, hh / 2, 62.0F, 6.0F, hh, 5.0F, 0.0F, 0.2F * i, 0.0F, w, w, Stage.mix(0xFF000000 | this.fog, 0xFF000000 | this.mood.sky0, 0.5F), true);
         if (this.mood.lava && i % 5 == 2) {
            // Vulkan mit Glut
            s.glow(x, hh + 0.6F, 58.0F, 3.4F + 0.5F * sin(this.T * 3.0F + i), 0xFF5010, 0.7F);
            for (int j = 0; j < 7; j++) {
               float u = (this.T * 0.5F + rnd(i + j * 3)) % 1.0F;
               s.bill(x + (rnd(i * 7 + j) - 0.5F) * 7.0F * u, hh + 7.0F * u - 8.0F * u * u, 57.0F, 0.5F, 0.5F, w, Stage.col(0xFFA030, 1.0F - u), true);
            }
         }
      }
   }

   private float wave(float x, float z) {
      float t = this.T;
      float y = 0.07F * sin(x * 0.7F + t * 1.9F) + 0.06F * sin(z * 0.9F - t * 2.3F + x * 0.3F) + 0.03F * sin((x + z) * 2.1F + t * 3.1F);
      float d = (float)Math.hypot(x, z - 24.0F);
      if (this.mood.lava) {
         y *= 0.75F;
      }
      for (int i = 0; i < 8; i++) {
         float e = this.ring[i];
         if (e > 0.0F && e < 2.2F) {
            float big = i == 7 && this.dead + this.win > 0.0F ? 1.35F : (i == 0 ? 0.75F : 0.36F);
            float u = Math.abs(d - e * (i == 7 ? 11.0F : 8.0F));
            if (u < 1.8F) {
               y += big * (1.0F - e / 2.2F) * 0.5F * (1.0F + cos(u / 1.8F * Math.PI));
            }
         }
      }
      return y;
   }

   private void surface() {
      Stage s = this.s;
      boolean lava = this.mood.lava;
      int z0 = (int)Math.floor(s.camZ) + 1;
      int[] fr = this.liquid(0);
      s.floor(6);
      for (int z = z0; z < z0 + (this.boa ? 64 : 46); ) {
         float dz = z - s.camZ;
         int big = dz > 19.0F ? 2 : 1;
         int half = Math.min(36, (int)(dz * 1.25F) + 6);
         half -= half & 1;
         for (int x = -half; x < half; x += big) {
            float a = this.wave(x, z + big);
            float b = this.wave(x, z);
            float c = this.wave(x + big, z);
            float d = this.wave(x + big, z + big);
            float m = (a + b + c + d) / 4.0F;
            int col;
            if (lava) {
               float k = c01(0.78F + m * 1.6F);
               col = Stage.mix(0xFF903818, 0xFFFFF4D8, k);
            } else {
               col = Stage.mix(Stage.mix(this.mood.water, 0xFF000810, 0.22F), 0xFFE8F8FF, c01(m * 1.5F - 0.02F));
            }
            s.quad(x, a, z + big, x, b, z, x + big, c, z, x + big, d, z + big, fr, col, lava);
            // Glanzlichter und Schaumkronen
            float q = Stage.hash(x, z, 3L);
            if (!lava && q > 0.9F && dz < 26.0F) {
               float g = sin(this.T * 2.4F + q * 300.0F);
               if (g > 0.2F) {
                  s.quad(x + 0.2F, m + 0.02F, z + 0.5F, x + 0.2F, m + 0.02F, z + 0.42F, x + 0.8F, m + 0.02F, z + 0.42F, x + 0.8F, m + 0.02F, z + 0.5F, this.a.white(), Stage.col(0xF0FAFF, 0.45F * g), true);
               }
            }
         }
         z += big;
      }
      // Schollen treiben auf Lava und Eiswasser, Seerosen im Sumpf
      if (lava || this.mood.weather == SNOW || this.isle[0] == this.a.block("mud")[0] && this.isle[1] == this.a.block("mud")[1]) {
         int[] t = lava ? this.a.block("magma") : this.mood.weather == SNOW ? this.a.block("packed_ice") : this.a.block("lily_pad");
         boolean lily = !lava && this.mood.weather != SNOW;
         for (int i = 0; i < 26; i++) {
            float x = (rnd(i + 700) - 0.5F) * 26.0F;
            float z = 17.5F + 20.0F * rnd(i + 720);
            if (Math.hypot(x, z - 24.0F) < 2.6F) {
               x += x < 0.0F ? -2.6F : 2.6F;
            }
            x += 0.3F * sin(this.T * 0.6F + i);
            float y = this.wave(x, z);
            float r = 0.35F + 0.55F * rnd(i + 740);
            s.at(x, z);
            if (lily) {
               s.quad(x - r, y + 0.04F, z + r, x - r, y + 0.04F, z - r, x + r, y + 0.04F, z - r, x + r, y + 0.04F, z + r, t, 0xFF4FA040, false);
            } else {
               s.cube(x, y, z, r * 2.0F, 0.22F, r * 1.6F, 0.12F * sin(this.T * 1.7F + i), i, 0.12F * cos(this.T * 1.4F + i), lava ? this.a.frame("magma", (int)(this.T * 3) + i) : t, lava ? this.a.frame("magma", i) : t, -1, false);
            }
         }
      }
      s.blot(this.BX, 24.0F, 3.2F * this.up, lava ? 0x200000 : 0x000008, 0.5F * this.up * (1.0F - c01(this.dead * 2)), 2);
   }

   private void scenery() {
      Stage s = this.s;
      for (int i = 0; i < 26; i++) {
         float sd = i % 2 == 0 ? -1.0F : 1.0F;
         float z = 20.0F + 1.15F * i + 1.5F * rnd(i + 800);
         float x = sd * (7.2F + 0.3F * (z - 20.0F) * rnd(i + 820) + 4.5F * rnd(i + 840));
         Stage.Model m = this.props[(int)(rnd(i + 860) * 97.0F) % this.props.length];
         float k = 0.75F + 0.6F * rnd(i + 880);
         float w = 2.6F + 2.2F * rnd(i + 900);
         s.at(x, z + 0.2F);
         s.cube(x, 0.05F, z, w, 0.75F, w * 0.85F, 0.0F, 0.3F * i, 0.0F, this.isle, this.isle, -1, false);
         s.cube(x + sd * 0.8F, 0.2F, z + 0.7F, w * 0.6F, 1.0F, w * 0.6F, 0.0F, 0.7F * i, 0.0F, this.isle, this.isle, -1, false);
         s.at(x, z);
         float sway = 0.02F * sin(this.T * 1.4F + i) + 0.22F * sd * hump((this.dead + this.win) * 0.9F);
         s.draw(m, x, 0.4F, z, i * 1.3F, 0.0F, -sway, U * k, -1, -1.0F, 0);
      }
      // Lavafälle am Horizont
      if (this.mood.lava) {
         for (int i = 0; i < 4; i++) {
            float x = (i % 2 == 0 ? -1 : 1) * (12.0F + 7.0F * (i / 2));
            float z = 46.0F + 3.0F * i;
            s.at(x, z);
            for (int j = 0; j < 8; j++) {
               int[] f = this.a.frame("lava_still", (int)(this.T * 12.0F) + j * 3);
               s.quad(x - 1.2F, 12.0F - j * 1.5F, z, x - 1.2F, 10.5F - j * 1.5F, z, x + 1.2F, 10.5F - j * 1.5F, z, x + 1.2F, 12.0F - j * 1.5F, z, f, -1, true);
            }
            s.cube(x, 12.6F, z + 0.6F, 4.5F, 2.0F, 3.0F, 0.0F, 0.0F, 0.0F, this.isle, this.isle, -1, false);
            s.glow(x, 1.0F, z - 0.5F, 4.0F, 0xFF7020, 0.5F);
         }
      }
      if (this.mob.equals("Phantom Fisher")) {
         s.at(-6.0F, 42.0F);
         s.draw(this.m2, -9.0F + 0.5F * this.T, 0.4F + 0.3F * sin(this.T * 0.9F), 42.0F, 0.15F, 0.05F * sin(this.T), 0.05F * sin(this.T * 0.8F), 0.12F, 0xFFB8F0F0, -1.0F, 0);
         for (int i = 0; i < 4; i++) {
            s.glow(-14.0F + 4.0F * i + 0.5F * this.T, 3.0F, 40.0F, 1.6F, 0x50E0FF, 0.7F);
         }
      }
   }

   private void weather() {
      Stage s = this.s;
      int kind = this.mood.weather;
      int n = kind == RAIN ? 130 : (kind == NONE ? 0 : (kind == FLIES ? 46 : 100));
      int[] w = this.a.white();
      for (int i = 0; i < n; i++) {
         float x = (rnd(i + 1000) - 0.5F) * 20.0F;
         float z = s.camZ + (this.scope > 0.1F ? 9.0F : 2.0F) + 16.0F * rnd(i + 1200);
         float q = rnd(i + 1400);
         switch (kind) {
            case RAIN -> {
               float y = 9.0F - (this.T * (11.0F + 4.0F * q) + q * 60.0F) % 9.0F;
               s.at(x, z);
               s.beam(x, y, z, x - 0.12F, y + 0.75F, z, 0.018F, w, 0x60C8E8FF, true);
            }
            case SNOW -> {
               float y = 8.0F - (this.T * (1.4F + 1.5F * q) + q * 40.0F) % 8.0F;
               float px = x + 1.1F * sin(this.T * 1.1F + i) - 1.2F * this.T * (0.3F + q) % 4.0F;
               float r = 0.05F + 0.06F * q;
               s.at(px, z);
               s.cube(px, y, z, r, r, r, this.T + i, this.T * 2.0F + i, 0.0F, w, w, 0xE8FFFFFF, true);
            }
            case EMBER -> {
               float y = (this.T * (0.9F + 1.6F * q) + q * 40.0F) % 8.0F;
               float px = x + 0.7F * sin(this.T * 1.6F + i + y);
               float r = 0.035F + 0.05F * q;
               s.at(px, z);
               s.bill(px, y, z, r, r, w, Stage.col(q > 0.5F ? 0xFFB040 : 0xFF6020, 1.0F - y / 8.0F), true);
            }
            default -> {
               float px = x + 0.9F * sin(this.T * 0.9F + i * 2);
               float y = 0.6F + 3.4F * q + 0.5F * sin(this.T * 1.3F + i);
               float b = 0.5F + 0.5F * sin(this.T * 3.0F + i * 1.7F);
               s.at(px, z);
               s.glow(px, y, z, 0.22F, this.mood.glow, 0.75F * b);
               s.bill(px, y, z, 0.05F, 0.05F, w, Stage.col(0xFFFFFF, b), true);
            }
         }
      }
      // Nebelschwaden über dem Wasser
      for (int i = 0; i < 12; i++) {
         float x = (rnd(i + 1600) - 0.5F) * 26.0F + 1.4F * sin(this.T * 0.3F + i);
         float z = 25.5F + 14.0F * rnd(i + 1620);
         s.at(x, z);
         s.bill(x, 0.7F, z, 8.0F, 2.2F, this.a.soft(), Stage.col(Stage.mix(0xFF000000 | this.fog, 0xFFFFFFFF, 0.22F) & 0xFFFFFF, 0.3F), true);
      }
   }

   /** Bug des eigenen Bootes im Vordergrund, schaukelt mit den Wellen, Laterne vorn. */
   private void boat() {
      Stage s = this.s;
      float yaw = (float)Math.atan2(s.sinY, s.cosY);
      float bob = 0.05F * sin(this.T * 1.5F + 0.8F);
      float tilt = 0.035F * sin(this.T * 1.1F) + 0.05F * this.attack() * sin(this.T * 30.0F);
      int[] p = this.a.block(this.mood.lava ? "crimson_planks" : this.mood.weather == SNOW ? "spruce_planks" : "dark_oak_planks");
      int[] l = this.a.block(this.mood.lava ? "blackstone" : "dark_oak_log");
      s.key(0.4F);
      for (int i = 0; i < 4; i++) {
         float z = 2.0F + i * 0.36F;
         float w = 1.9F - i * 0.42F;
         float[] c = this.cam(0.0F, -1.5F + bob + i * 0.02F, z);
         s.cube(c[0], c[1], c[2], w, 0.08F, 0.35F, 0.0F, yaw, tilt, p, p, -1, false);
      }
      for (int d = -1; d <= 1; d += 2) {
         for (int i = 0; i < 4; i++) {
            float z = 2.0F + i * 0.36F;
            float x = d * (0.98F - i * 0.22F);
            float[] c = this.cam(x, -1.33F + bob + 0.03F * i + d * tilt, z);
            s.cube(c[0], c[1], c[2], 0.12F, 0.34F, 0.46F, 0.0F, yaw - d * 0.55F, 0.0F, p, p, -1, false);
         }
      }
      float[] c = this.cam(-0.8F, -1.1F + bob, 2.62F);
      s.cube(c[0], c[1], c[2], 0.1F, 0.6F, 0.1F, 0.0F, yaw, tilt, l, l, -1, false);
      float[] q = this.cam(-0.8F, -0.72F + bob, 2.6F);
      s.cube(q[0], q[1], q[2], 0.15F, 0.17F, 0.15F, 0.0F, yaw, tilt, this.a.white(), this.a.white(), 0xFFFFC860, true);
      s.cube(q[0], q[1] + 0.1F, q[2], 0.18F, 0.04F, 0.18F, 0.0F, yaw, tilt, l, l, -1, false);
      s.glow(q[0], q[1], q[2], 0.5F, 0xFFA040, 0.4F);
   }

   private void bubbles(float k) {
      Stage s = this.s;
      for (int i = 0; i < 34; i++) {
         float an = i * 2.4F + this.T * 3.5F;
         float r = (0.2F + 2.3F * rnd(i + 1700)) * (1.15F - 0.4F * k);
         float u = (this.T * 2.2F + rnd(i + 1720)) % 1.0F;
         float w = (0.12F + 0.3F * rnd(i + 1740)) * k * hump(u);
         float x = cos(an) * r;
         float z = 24.0F + sin(an) * r;
         s.at(x, z);
         s.cube(x, 0.1F + 0.5F * u * k, z, w, w, w, 0.0F, an, 0.0F, this.liquid(i), this.liquid(i), this.liquidCol(0.6F), true);
      }
      s.at(0.0F, 24.0F);
      s.glow(0.0F, 0.3F, 24.0F, 3.0F * k, this.mood.glow, 0.55F * k);
   }

   // ---------------------------------------------------------------- Finale

   /** Jackpot: Goldregen, Lichtsäule, Strahlen. */
   private void finale() {
      if (this.dead + this.win <= 0.0F) {
         return;
      }
      Stage s = this.s;
      int[] gold = this.a.block("gold_block");
      int[] w = this.a.white();
      float e = this.dead + this.win;
      float fade = c01((1.75F - e) * 2.0F);
      this.fountain(0.0F, this.win > 0.0F ? 25.5F : 24.0F, e, 5.2F, 90, 41);
      s.key(s.depth(0.0F, 25.5F));
      s.beam(0.0F, 0.0F, 25.0F, 0.0F, 22.0F, 25.0F, 2.6F * out(e * 4.0F), w, Stage.col(this.mood.glow, 0.3F * fade), true);
      s.beam(0.0F, 0.0F, 25.0F, 0.0F, 22.0F, 25.0F, 1.1F * out(e * 4.0F), w, Stage.col(0xFFF0C0, 0.6F * fade), true);
      s.glow(0.0F, 1.5F, 24.0F, 7.0F, 0xFFC050, 0.7F * fade);
      for (int i = 0; i < 18; i++) {
         float an = i * 0.349F + this.T * 0.5F;
         s.beam(0.0F, 2.0F, 25.5F, cos(an) * 16.0F, 2.0F + sin(an) * 16.0F, 25.5F, 0.5F, w, Stage.col(i % 2 == 0 ? 0xFFD860 : this.mood.glow, 0.16F * fade), true);
      }
      for (int i = 0; i < 70; i++) {
         int q = 2200 + i * 5;
         float an = rnd(q) * 6.283F;
         float v = 1.0F + 5.0F * rnd(q + 1);
         float y = this.mid + (5.0F + 6.0F * rnd(q + 2)) * e - 6.0F * e * e;
         float x = cos(an) * v * e;
         float z = 24.0F + sin(an) * v * e - 1.2F * e;
         if (y < 0.0F || s.depth(x, z) < 1.2F) {
            continue;
         }
         float r = 0.1F + 0.15F * rnd(q + 3);
         s.at(x, z);
         if (i % 3 == 0) {
            s.cube(x, y, z, r * 1.5F, r * 1.5F, r * 1.5F, e * 8.0F, e * 7.0F, i, this.chunk, this.chunk, -1, false);
         } else {
            s.cube(x, y, z, r, r, r * 0.4F, e * 9.0F + i, e * 6.0F, i, gold, gold, -1, true);
         }
      }
   }

   // ---------------------------------------------------------------- Kreaturen

   /** Zeichnet die Hauptfigur: Auftauchen aus der Tiefe, Treffer-Rot, Zerplatzen. */
   private void hero(Stage.Model m, float x, float y, float z, float yaw, float pitch, float roll, float k, float depth) {
      if (this.dead > 1.6F || this.up <= 0.0F) {
         return;
      }
      Stage s = this.s;
      s.at(x, z);
      int tint = this.prime > 0.0F ? Stage.mix(0xFFFFFFFF, 0xFFFFE070, this.prime) : this.win > 0.0F ? Stage.mix(0xFFFFFFFF, 0xFFFFE070, 0.6F * c01(1.4F - this.win)) : Stage.mix(0xFFFFFFFF, 0xFFFF5850, this.hurt);
      s.draw(m, x, y - depth * (1.0F - this.up), z, yaw, pitch + this.BP, roll, k, tint, this.dead > 0.0F ? this.dead * 0.85F : -1.0F, 5);
      // Wasser perlt ab
      if (this.dead <= 0.0F && this.gone <= 0.0F) {
         for (int i = 0; i < 16; i++) {
            float u = (this.T * 1.5F + rnd(i + 1800)) % 1.0F;
            float px = x + (rnd(i + 1820) - 0.5F) * 2.8F;
            float py = this.mid + 1.2F - u * u * (this.mid + 1.2F);
            float pz = z - 0.9F * rnd(i + 1840);
            s.cube(px, py, pz, 0.05F, 0.16F, 0.05F, 0.0F, 0.0F, 0.0F, this.a.white(), this.a.white(), this.liquidCol(0.5F), true);
         }
      }
   }

   /** Leuchtende Augen genau am zuletzt gezeichneten Modell. */
   private void eyes(Stage.Model m, String part, float dx, float y, float z, float w, int col, float al) {
      if (this.dead > 0.0F || this.up < 0.05F) {
         return;
      }
      for (int i = -1; i <= 1; i += 2) {
         float[] p = this.s.point(m, part, i * dx, y, z);
         this.s.key(this.s.depth(p[0], p[2]) - 0.8F);
         this.s.glow(p[0], p[1], p[2], w, col, al * (1.0F - this.gone));
      }
   }

   private float look(float x, float z) {
      float[] c = this.cam(0.0F, 0.0F, 0.0F);
      return face(x, z, c[0], c[2]);
   }

   private void guardPose(Stage.Model m, float q, float wag) {
      for (int i = 0; i < 12; i++) {
         Stage.Part p = m.p("spike" + i);
         p.sc = 1.0F + 0.28F * sin(this.T * 3.0F + i * 1.3F) * q + 0.2F * this.attack();
      }
      pose(m, "tail0", 0.0F, wag * 0.16F, 0.0F);
      pose(m, "tail1", 0.0F, wag * 0.3F, 0.0F);
      pose(m, "tail2", 0.0F, wag * 0.35F, 0.0F);
   }

   private void thunder(float attack) {
      Stage s = this.s;
      float t = this.T;
      float y = this.BY + 0.95F + 0.2F * this.charge;
      this.guardPose(this.m0, 1.0F, sin(t * 5.0F));
      this.hero(this.m0, this.BX, y, this.BZ, this.look(this.BX, this.BZ) + 0.22F * this.side, 0.1F * sin(t * 2.0F), 0.08F * sin(t * 1.7F), U * 1.55F, 6.0F);
      float cy = y + 2.3F;
      float live = this.dead > 0.0F ? 0.0F : this.up * (1.0F - this.gone);
      // Entladungen über den Panzer und in die Lava
      for (int i = 0; i < 7; i++) {
         int q = (int)(t * 13.0F) * 31 + i * 17;
         if (rnd(q) < 0.75F && live > 0.3F) {
            float an = rnd(q + 1) * 6.283F;
            s.key(s.depth(this.BX, this.BZ) - 1.9F);
            this.bolt(this.BX + cos(an) * 1.5F, cy + sin(an) * 1.5F, this.BZ - 1.4F, this.BX + cos(an + 0.7F) * 3.1F, Math.max(0.1F, cy + sin(an + 0.7F) * 3.2F), this.BZ - 1.2F, q, 0.045F, 0x70C0FF, 0.95F);
         }
      }
      for (int i = 0; i < 6; i++) {
         float per = 0.7F;
         float c = t / per + i * 0.37F;
         int n = (int)c;
         float f = (c - n) * per;
         float an = rnd(n * 7 + i * 3) * 6.283F;
         float r = 7.0F + 12.0F * rnd(n * 5 + i);
         float x = cos(an) * r;
         float z = 36.0F + sin(an) * 4.0F;
         if (f < 0.24F && t > 0.6F) {
            s.at(x, z);
            this.bolt(x + 1.5F, 13.5F, z + 0.5F, x, 0.1F, z, n * 19 + i, 0.09F, 0x80C8FF, 1.0F - f / 0.24F);
            s.glow(x, 0.4F, z, 1.8F, 0x90D0FF, 0.8F * (1.0F - f / 0.24F));
            s.light(x, 1.5F, z, 0x90D0FF, 2.2F * (1.0F - f / 0.24F), 3.5F);
         }
         this.fountain(x, z, f, 1.5F, 10, n + i * 7);
      }
      // Kugelblitze kreisen
      for (int i = 0; i < 8; i++) {
         float an = i * 0.785F + t * (1.6F + 2.0F * this.charge);
         this.fling(i + 30, 0, 0);
         float r = 3.1F + 0.4F * sin(t * 3.0F + i) + this.FX;
         float x = this.BX + cos(an) * r;
         float z = this.BZ + sin(an) * r;
         float yy = cy + 0.9F * sin(an * 2.0F + t) + this.FY;
         s.at(x, z);
         s.cube(x, yy, z, 0.28F, 0.28F, 0.28F, t * 5.0F, t * 4.0F + i, 0.0F, this.a.white(), this.a.white(), Stage.col(0xC8ECFF, this.up), true);
         s.glow(x, yy, z, 0.75F, 0x60B0FF, 0.75F * this.up);
      }
      // Augenstrahl
      for (int k = 0; k < 3; k++) {
         float u = this.atk(k);
         if (u > 0.1F && t < ATT[k] + 0.1F) {
            // lädt auf: Strahl zum Himmel, von dort schlägt der Blitz ein
            float[] c = {k == 2 ? this.BX : k == 0 ? -3.4F : 3.4F, 13.0F, 25.0F};
            s.key(s.depth(this.BX, this.BZ) - 1.8F);
            float w = 0.34F * smooth((u - 0.1F) / 0.4F);
            s.beam(this.BX, cy - 0.1F, this.BZ - 1.5F, c[0], c[1], c[2], w * 2.6F, this.a.white(), Stage.col(0xB040FF, 0.35F), true);
            s.beam(this.BX, cy - 0.1F, this.BZ - 1.5F, c[0], c[1], c[2], w, this.a.white(), Stage.col(0xFFE0FF, 0.95F), true);
            this.bolt(this.BX, cy - 0.1F, this.BZ - 1.5F, c[0], c[1], c[2], (int)(t * 20.0F) * 7, 0.05F, 0xB060FF, 1.0F);
         }
         // gerufener Blitz: links, rechts, zuletzt in Thunder selbst
         float e = this.hit(k);
         if (e >= 0.0F && e < 0.7F) {
            float x = k == 2 ? this.BX : k == 0 ? -3.4F : 3.4F;
            float z = k == 2 ? this.BZ - 1.8F : 22.8F;
            float y1 = k == 2 ? cy + 1.6F : 0.1F;
            float al = c01(1.0F - e / 0.6F);
            s.key(s.depth(x, z) - 0.6F);
            for (int j = 0; j < 4; j++) {
               this.bolt(x + (rnd(j + k * 5 + 7) - 0.5F) * 4.0F, 16.0F, z + 1.5F, x, y1, z, (int)(e * 18.0F) * 31 + k * 7 + j * 101, 0.24F - 0.05F * j, 0x80C8FF, al);
            }
            s.glow(x, y1 + 0.5F, z, 4.5F * al, 0xB0E0FF, 0.95F * al);
            s.light(x, y1 + 1.5F, z - 0.5F, 0xA0D8FF, 6.0F * al, 9.0F);
            this.pop = 0.5F * c01(1.0F - e / 0.25F);
            this.popRgb = 0xDDECFF;
         }
         if (k < 2) {
            this.fountain(k == 0 ? -3.4F : 3.4F, 22.8F, e, 3.6F, 46, 170 + k);
         }
      }
      for (int i = 0; i < 6; i++) {
         if (this.leap(i, 1.9F + 0.2F * i, 5.4F, 3.4F, 1.9F)) {
            this.guardPose(this.m1, 1.0F, sin(t * 14.0F + i));
            s.at(this.LX, this.LZ);
            s.draw(this.m1, this.LX, this.LY - 0.4F, this.LZ, this.LYAW, this.LP, this.FR, U * 1.15F, 0xFFD8C8FF, -1.0F, 0);
         }
      }
   }

   private void golem(Stage.Model m, float q, float slam, float walk) {
      pose(m, "right_arm", -1.2F * slam + 0.35F * sin(q), 0.0F, 0.12F - 0.16F * slam);
      pose(m, "left_arm", -1.2F * slam - 0.35F * sin(q), 0.0F, -0.12F + 0.16F * slam);
      pose(m, "right_leg", walk * sin(q), 0.0F, 0.0F);
      pose(m, "left_leg", -walk * sin(q), 0.0F, 0.0F);
      pose(m, "head", 0.1F - 0.4F * slam, 0.25F * sin(q * 0.4F), 0.05F * sin(q * 0.7F));
      m.rot("body", 0.0F, 0.06F * sin(q), 0.0F);
   }

   private void jawbus(float attack) {
      Stage s = this.s;
      float t = this.T;
      float wind = 0.0F;
      for (int k = 0; k < 3; k++) {
         float u = this.atk(k);
         wind += u < 0.42F ? smooth(u / 0.42F) * 2.1F : 2.1F * (1.0F - smooth((u - 0.42F) / 0.13F)) - 0.2F * hump((u - 0.5F) * 2.0F);
      }
      float q = t * 2.6F;
      // beim zweiten Schlag springt er hoch und kracht herunter
      float y = this.BY - 0.75F + 0.25F * this.charge + 2.6F * hump(Math.min(1.0F, this.atk(1) / 0.55F));
      float yaw = this.look(this.BX, this.BZ) + 0.18F * this.side;
      this.golem(this.m0, q, wind + 0.5F * this.hurt, 0.2F);
      this.hero(this.m0, this.BX, y, this.BZ, yaw, -0.06F, 0.05F * sin(q), U * 2.15F, 7.0F);
      this.eyes(this.m0, "head", 2.0F, 6.5F, -6.2F, 0.45F, 0xFF2010, 1.0F);
      // glühende Risse, stärker mit jedem Treffer
      float heat = c01(0.35F + 0.3F * (t > ATT[0] ? this.hits > 0 ? 1 : 0 : 0) + 0.35F * this.charge) * (0.75F + 0.25F * sin(t * 6.0F));
      if (this.dead <= 0.0F && this.up > 0.05F) {
         this.golem(this.m1, q, wind + 0.5F * this.hurt, 0.2F);
         s.at(this.BX, this.BZ);
         s.alpha *= heat;
         s.draw(this.m1, this.BX, y - 7.0F * (1.0F - this.up), this.BZ - 0.01F, yaw, -0.06F + this.BP, 0.05F * sin(q), U * 2.15F, -1, -1.0F, 0);
         s.alpha = this.fade;
         for (int i = -1; i <= 1; i += 2) {
            this.fire(this.BX + i * 1.45F, y + 4.35F - 7.0F * (1.0F - this.up), this.BZ + 0.1F, 0.8F, 1.0F + 0.5F * this.charge, false, this.up * (1.0F - this.gone));
         }
      }
      // Schläge auf die Lava
      for (int k = 0; k < 3; k++) {
         float e = this.hit(k);
         if (e >= 0.0F) {
            for (int i = -1; i <= 1; i += 2) {
               this.fountain(i * 2.0F, 22.6F, e, k == 1 ? 4.2F : 3.2F, 40, 12 + k * 2 + i);
            }
            for (int i = 0; i < 10; i++) {
               float d = 1.6F + i * 0.75F;
               this.fireColumn(-3.1F + (i % 2) * 6.2F + 0.4F * (rnd(i + k * 9) - 0.5F), 24.0F - d * 0.6F + 1.5F, e - i * 0.05F, 2.2F);
            }
         }
      }
      // erster Schlag: zwei Feuerbälle fliegen aufs Boot
      float fb = this.hit(0) / 0.6F;
      for (int i = -1; i <= 1 && fb >= 0.0F; i += 2) {
         float[] c = this.cam(i * 2.4F, -1.9F, 3.6F);
         if (fb < 1.0F) {
            float x = this.BX + i * 1.8F + (c[0] - this.BX - i * 1.8F) * fb;
            float z = this.BZ - 1.6F + (c[2] - this.BZ + 1.6F) * fb;
            float yy = 1.2F * (1.0F - fb) + 1.6F * hump(fb);
            s.at(x, z);
            s.cube(x, yy, z, 0.7F, 0.7F, 0.7F, fb * 9.0F, fb * 6.0F, 0.0F, this.a.frame("magma", 0), this.a.frame("magma", 0), -1, true);
            this.fire(x, yy - 0.2F, z, 1.5F, 1.9F, false, 0.95F);
            s.light(x, yy, z, 0xFF8030, 2.0F, 4.0F);
         }
         this.fountain(c[0], c[2], (fb - 1.0F) * 0.6F, 2.2F, 30, 180 + i);
      }
      // dritter Schlag: Feuerkugel um ihn
      float ball = smooth(this.atk(2) / 0.35F) * (1.0F - smooth((this.atk(2) - 0.8F) / 0.2F));
      for (int i = 0; i < 30 && ball > 0.02F; i++) {
         float hh = i / 15.0F - 0.97F;
         float an = i * 2.4F + t * 2.5F;
         float r = 3.1F * (float)Math.sqrt(Math.max(0.0F, 1.0F - hh * hh)) * ball;
         float x = this.BX + cos(an) * r;
         float z = this.BZ + sin(an) * r;
         s.at(x, z);
         this.fire(x, this.mid - 0.6F + hh * 3.0F * ball, z, 0.8F, 1.1F, false, 0.9F * ball);
      }
      // Gefolge: kleinere Golems steigen auf und stapfen heran
      for (int i = 0; i < 7; i++) {
         float an = i * 0.9F + 0.35F;
         float age = t - 1.0F - i * 0.22F;
         if (age < 0.0F) {
            continue;
         }
         float r = 6.4F - 0.5F * c01(age / 4.0F) + 1.2F * rnd(i + 8);
         this.fling(i * 5 + 90, 0, 0);
         float x = cos(an) * (r + this.FX);
         float z = 24.8F + sin(an) * (r * 0.8F + this.FX);
         if (z < 21.5F && Math.abs(x) < 3.6F) {
            x = x < 0.0F ? -3.6F : 3.6F;
         }
         this.fountain(x, z, age, 1.6F, 14, 50 + i);
         float u = out(age / 0.8F);
         this.golem(this.m0, t * 6.0F + i, 0.9F * Math.max(0.0F, sin(t * 4.0F + i * 2)), 0.5F);
         s.at(x, z);
         s.draw(this.m0, x, -2.8F * (1.0F - u) - 0.35F + 0.1F * Math.abs(sin(t * 6.0F + i)) + this.FY, z, face(x, z, 0.0F, 21.0F), 0.0F, this.FR + 0.08F * sin(t * 6.0F + i), U * 0.95F, 0xFFC8A898, -1.0F, 0);
      }
      this.lavaBombs(9, 1.5F);
   }

   private void fireColumn(float x, float z, float age, float h) {
      if (age < 0.0F || age > 0.8F) {
         return;
      }
      this.s.at(x, z);
      float k = hump(age / 0.8F);
      this.fire(x, -0.1F, z, 1.1F, h * k * 1.6F, false, 0.9F);
      this.s.light(x, 1.0F, z, 0xFF8030, 0.9F * k, 2.0F);
   }

   /** Glühende Brocken fliegen im Bogen mit Feuerschweif. */
   private void lavaBombs(int n, float speed) {
      Stage s = this.s;
      for (int i = 0; i < n; i++) {
         float per = 2.4F / speed;
         float c = this.T / per + rnd(i + 2500);
         int k = (int)c;
         float u = c - k;
         if (this.T < 0.9F || this.dead > 0.0F) {
            return;
         }
         float an = rnd(k * 11 + i * 3) * 6.283F;
         float r = 4.0F + 6.5F * rnd(k * 7 + i);
         float x = cos(an) * r * u;
         float z = 25.5F + sin(an) * r * 0.8F * u;
         float y = 2.0F + 11.0F * u - 13.0F * u * u;
         if (s.depth(x, z) < 2.0F) {
            continue;
         }
         if (y < 0.0F) {
            this.fountain(x, z, (u - 1.0F) * per + 0.3F, 1.2F, 10, i + k);
            continue;
         }
         s.at(x, z);
         float w = 0.35F + 0.25F * rnd(i);
         s.cube(x, y, z, w, w, w, u * 9.0F, u * 7.0F, 0.0F, this.a.frame("magma", 0), this.a.frame("magma", 0), -1, true);
         this.fire(x, y - 0.1F, z, w * 2.0F, w * 2.6F, false, 0.8F);
      }
   }

   private void squidPose(Stage.Model m, float q, float open) {
      for (int i = 0; i < 8; i++) {
         m.p("tentacle" + i).rx = -(open + 0.3F * sin(q + i * 0.6F));
      }
   }

   private void plhleg(float attack) {
      Stage s = this.s;
      float t = this.T;
      int[] body = this.a.tex("minecraft:textures/entity/squid/squid.png", 64, 0xFF304050);
      int[] skin = {body[0] + 14, body[1] + 2, 8, 8};
      this.squidPose(this.m0, t * 4.0F, 0.75F + 0.5F * attack);
      float puff = 1.0F + 0.05F * sin(t * 4.0F) + 0.12F * attack;
      float y = this.BY - 0.6F;
      this.hero(this.m0, this.BX, y, this.BZ, this.look(this.BX, this.BZ) + 0.2F * this.side, 0.12F * sin(t * 1.9F), 0.1F * sin(t * 1.3F), U * 3.9F * puff, 8.0F);
      this.eyes(this.m0, "body", 3.7F, 1.0F, -6.3F, 0.7F, 0xE060FF, 0.9F);
      // Riesenarme ringsum
      for (int i = 0; i < 9; i++) {
         float an = i * 0.698F + 0.35F;
         float r = 4.1F + 0.9F * rnd(i + 5);
         float x = cos(an) * r;
         float z = 24.6F + sin(an) * r * 0.85F;
         if (z < 22.4F && Math.abs(x) < 2.6F) {
            x = x < 0.0F ? -2.9F : 2.9F;
         }
         float g = out((t - 0.8F - i * 0.1F) / 0.9F) * (1.0F - this.gone) * (this.dead > 0.0F ? Math.max(0.0F, 1.0F - this.dead * 1.4F) : 1.0F);
         float slam = i % 3 == 0 ? hump(this.atk(0)) : i % 3 == 1 ? hump(this.atk(1)) : hump(this.atk(2));
         this.tentacle(x, z, (5.2F + 1.6F * rnd(i + 9)) * g, 15, 0.85F, skin, 0xFFD8D0F0, 0xB050FF, 0.75F, slam * 0.8F, i);
         this.fountain(x, z, t - 0.8F - i * 0.1F, 1.7F, 16, 20 + i);
      }
      // drei Geysire: links, rechts, der größte hinter ihm
      for (int k = 0; k < 3; k++) {
         this.geyser(k == 0 ? -3.3F : k == 1 ? 3.3F : 0.4F, k == 2 ? 26.6F : 22.8F, this.atk(k) / 0.55F, this.hit(k), k == 2 ? 13.0F : 9.0F, 60 + k);
      }
      for (int d = -1; d <= 1; d += 2) {
         this.geyser(d * 3.6F, 23.2F, this.atk(2) / 0.55F, this.hit(2), 11.0F, 64 + d);
      }
      for (int i = 0; i < 6; i++) {
         if (this.leap(i, 2.0F + 0.17F * i, 5.8F, 2.6F, 2.4F)) {
            this.squidPose(this.m1, t * 12.0F + i, 0.5F);
            s.at(this.LX, this.LZ);
            s.draw(this.m1, this.LX, this.LY, this.LZ, this.LYAW, this.LP + 1.57F, this.FR, U * 0.85F, 0xFFE8B8FF, -1.0F, 0);
         }
      }
      this.lavaBombs(5, 1.2F);
   }

   /** Lava-Geysir: brodelt beim Ausholen (pre 0–1), bricht bei age 0 aus. */
   private void geyser(float x, float z, float pre, float age, float height, int seed) {
      Stage s = this.s;
      if (pre > 0.0F && age < 0.0F) {
         s.at(x, z);
         s.glow(x, 0.3F, z, 2.6F * pre, 0xFF9030, 0.8F * pre);
         s.light(x, 1.0F, z, 0xFF8030, 1.6F * pre, 4.0F);
         for (int i = 0; i < 2; i++) {
            float c = this.T * 2.4F + i * 0.5F;
            this.fountain(x, z, (c - (int)c) / 2.4F, 1.4F * pre, 14, (int)c + seed + i * 9);
         }
      }
      if (age < 0.0F || age > 1.5F) {
         return;
      }
      float g = out(age / 0.3F) * (1.0F - smooth((age - 0.75F) / 0.75F));
      float h = height * g;
      s.at(x, z);
      for (int i = 0; i < 80 && h > 0.2F; i++) {
         float f = i / 80.0F;
         float an = f * 34.0F - this.T * 9.0F;
         float r = 0.35F + 0.35F * f + 0.12F * sin(f * 20.0F - this.T * 16.0F);
         float w = 0.95F - 0.25F * f;
         s.cube(x + cos(an) * r, f * h, z + sin(an) * r, w, h / 40.0F + 0.25F, w, 0.0F, -an, 0.15F, this.liquid(i), this.liquid(i), this.liquidCol(0.7F * rnd(i + (int)(this.T * 12.0F))), true);
      }
      for (int i = 0; i < 46; i++) {
         float u = (this.T * 1.2F + rnd(i + 3300)) % 1.0F;
         float an = rnd(i + 3320) * 6.283F;
         float y = h + 2.2F * u - (h + 2.0F) * u * u;
         float w = (0.2F + 0.35F * rnd(i + 3340)) * Math.min(1.0F, g * 2.0F);
         float r = 0.4F + 3.0F * u;
         s.cube(x + cos(an) * r, y, z + sin(an) * r, w, w * 1.3F, w, u * 6.0F, i, 0.0F, this.bit(this.liquid(i), i), this.bit(this.liquid(i), i), -1, true);
      }
      for (int i = 0; i < 6; i++) {
         float an = i * 1.047F;
         this.fire(x + cos(an) * 1.2F, 0.0F, z + sin(an) * 1.2F, 1.0F, 1.8F * g, false, g);
      }
      s.glow(x, h * 0.6F, z, 4.0F * g, 0xFF8020, 0.5F * g);
      s.light(x, 2.5F, z, 0xFF7020, 4.0F * g, 8.0F);
      this.fountain(x, z, age, 3.4F, 44, seed);
   }

   private void ragnarok(float attack) {
      Stage s = this.s;
      float t = this.T;
      float g = t * 11.0F;
      // drei Sprünge: steigt, hochgerissen, kracht mit Feuerwelle herunter
      float rear = 0.0F;
      for (int k = 0; k < 3; k++) {
         rear += hump(Math.min(1.0F, this.atk(k) / 0.55F));
         float e = this.hit(k);
         if (e < 0.0F || e > 1.2F) {
            continue;
         }
         float f = e / 0.95F;
         for (int i = 0; i < 24 && f < 1.0F; i++) {
            float an = i * 0.2618F;
            float r = 1.2F + 8.0F * out(f);
            float x = this.BX + cos(an) * r;
            float z = 24.0F + sin(an) * r * 0.8F;
            if (s.depth(x, z) > 2.2F) {
               s.at(x, z);
               this.fire(x, -0.1F, z, 1.3F, 2.6F * (1.0F - f), false, 1.0F - f);
            }
         }
         s.at(this.BX, 22.5F);
         this.burst(this.BX, 0.3F, 22.8F, e, 8.0F, 26, this.a.block("red_terracotta"), -1, false, k + 5);
         s.light(this.BX, 1.0F, 22.0F, 0xFF7020, 5.0F * c01(1.0F - e * 1.6F), 9.0F);
         this.fountain(this.BX, 23.0F, e, 4.0F, 50, 66 + k);
         if (k == 1 && e < 0.4F) {
            s.key(s.depth(this.BX, this.BZ) - 1.5F);
            this.bolt(this.BX + 2.0F, 16.0F, 25.0F, this.BX, 3.0F, 22.6F, (int)(e * 18.0F) * 13, 0.22F, 0xFF8040, 1.0F - e / 0.4F);
            this.pop = 0.4F * c01(1.0F - e / 0.2F);
            this.popRgb = 0xFFE0C0;
         }
      }
      Stage.Model h = this.m0;
      pose(h, "right_front_leg", 0.9F * sin(g) - 1.5F * rear, 0.0F, 0.0F);
      pose(h, "left_front_leg", 0.9F * sin(g + 0.6F) - 1.2F * rear, 0.0F, 0.0F);
      pose(h, "right_hind_leg", -0.8F * sin(g + 0.3F) * (1.0F - rear), 0.0F, 0.0F);
      pose(h, "left_hind_leg", -0.8F * sin(g + 0.9F) * (1.0F - rear), 0.0F, 0.0F);
      pose(h, "head_parts", 0.52F + 0.14F * sin(g * 0.5F) - 0.35F * rear, 0.15F * sin(t * 2.0F), 0.0F);
      pose(h, "tail", 0.9F + 0.3F * sin(g * 0.6F), 0.2F * sin(t * 4.0F), 0.0F);
      float k = U * 1.7F;
      float y = this.BY + 0.75F + 0.16F * Math.abs(sin(g * 0.5F)) + 2.4F * rear;
      float yaw = this.look(this.BX, this.BZ) + 0.62F + 0.2F * this.side;
      float pitch = 0.5F * rear + 0.07F * sin(g);
      this.hero(h, this.BX, y, this.BZ, yaw, pitch, 0.0F, k, 7.0F);
      Stage.Model r = this.m1;
      r.rot("legR", 1.25F, 0.5F, 0.0F);
      r.rot("legL", 1.25F, -0.5F, 0.0F);
      r.rot("body", -0.1F - 0.3F * rear, 0.0F, 0.0F);
      r.rot("head", 0.1F, -0.5F, 0.0F);
      r.rot("armR", 1.1F + 1.6F * rear + 0.2F * sin(t * 3.0F), 0.0F, 0.25F);
      r.rot("armL", 0.8F, 0.0F, -0.15F);
      // Reiter sitzt auf dem Rücken, kippt mit
      float lift = 8.5F * k;
      this.hero(r, this.BX + sin(yaw) * rear * 0.5F, y + lift - 1.0F * k + rear * 0.45F, this.BZ - 0.02F + cos(yaw) * rear * 0.4F, yaw, pitch * 0.5F, 0.0F, k, 7.0F);
      float live = this.up * (1.0F - this.gone) * (this.dead > 0.0F ? 0.0F : 1.0F);
      // brennende Hufe, Mähne und Schweif
      for (int i = 0; i < 14; i++) {
         float b = i * 0.28F;
         float x = this.BX + sin(yaw) * (b - 0.6F) + 0.25F * sin(t * 9.0F + i);
         float z = this.BZ + cos(yaw) * (b - 0.6F);
         s.at(x, z + 0.3F);
         this.fire(x, -0.1F + (i < 5 ? 0.0F : 0.12F * i), z, 1.1F - 0.05F * i, 1.5F - 0.07F * i, false, live * (1.0F - i / 16.0F));
      }
      this.eyes(r, "head", 2.0F, 3.5F, -4.2F, 0.4F, 0xFFC020, 0.9F);
      // Feuerring
      for (int i = 0; i < 10; i++) {
         float an = i * 0.628F - t * 1.5F;
         this.fling(i + 400, 0, 0);
         float x = cos(an) * (3.5F + this.FX);
         float z = 24.4F + sin(an) * (3.2F + this.FX);
         float yy = 3.2F + 0.5F * sin(t * 2.0F + i) + this.FY;
         s.at(x, z);
         this.fire(x, yy + 0.1F, z, 0.8F, 1.1F, false, this.up);
      }
      // Meteore
      for (int i = 0; i < 12; i++) {
         float per = 1.1F + 0.5F * rnd(i);
         float c = t / per + rnd(i + 60);
         int n = (int)c;
         float u = (c - n) * 1.6F;
         float an = rnd(n * 13 + i) * 6.283F;
         float rr = 3.8F + 8.0F * rnd(n * 3 + i);
         float x = cos(an) * rr;
         float z = 26.0F + sin(an) * rr * 0.8F;
         if (t < 0.8F || z < 19.5F && Math.abs(x) < 3.0F) {
            continue;
         }
         if (u < 1.0F) {
            float px = x + 5.0F * (1.0F - u);
            float py = 14.0F * (1.0F - u);
            float w = 0.7F + 0.5F * rnd(i + n);
            s.at(px, z);
            for (int j = 1; j < 7; j++) {
               s.glow(px + j * 0.32F, py + j * 0.9F, z + 0.1F, w * (1.15F - j * 0.12F), j < 3 ? 0xFFC040 : 0xFF4010, 0.5F - j * 0.06F);
            }
            s.cube(px, py, z, w, w, w, t * 7.0F, t * 5.0F, i, this.a.frame("magma", 0), this.a.frame("magma", 1), -1, true);
            s.light(px, py, z, 0xFF7020, 1.2F, 2.5F);
         } else {
            this.fountain(x, z, (u - 1.0F) * per / 1.6F, 2.2F, 18, n + i * 3);
            this.fireColumn(x, z, (u - 1.0F) * per / 1.6F, 2.0F);
         }
      }
      // Skelettkrieger waten heran
      for (int i = 0; i < 6; i++) {
         float an = i * 1.05F + 0.5F;
         float age = t - 1.1F - i * 0.2F;
         if (age > 0.0F) {
            this.fling(i + 440, 0, 0);
            float x = cos(an) * (5.6F + this.FX);
            float z = 25.0F + sin(an) * (4.4F + this.FX);
            if (z < 22.0F) {
               x = x < 0.0F ? -3.6F : 3.6F;
            }
            this.minion(this.m2, x, z, age, i, U * 1.35F, -1);
         }
      }
   }

   /** Humanoider Helfer: steigt auf, watet, hebt die Arme. */
   private void minion(Stage.Model m, float x, float z, float age, int i, float k, int tint) {
      float q = this.T * 5.0F + i * 1.7F;
      m.rot("body", -0.12F, 0.12F * sin(q * 0.5F), 0.08F * sin(q));
      m.rot("head", 0.12F * sin(q * 0.8F), 0.3F * sin(q * 0.4F), 0.12F * sin(q));
      m.rot("armR", 1.5F + 0.7F * sin(q), 0.0F, 0.15F);
      m.rot("armL", 1.4F - 0.7F * sin(q + 0.8F), 0.0F, -0.15F);
      m.rot("legR", 0.5F * sin(q), 0.0F, 0.0F);
      m.rot("legL", -0.5F * sin(q), 0.0F, 0.0F);
      float u = out(age / 0.7F);
      this.fountain(x, z, age, 1.3F, 12, 130 + i);
      this.s.at(x, z);
      this.s.draw(m, x, -32.0F * k * (1.0F - u) - 0.3F + 0.12F * Math.abs(sin(q)) + this.FY, z, face(x, z, 0.0F, 20.0F), this.FR * 0.5F, this.FR, k, tint, -1.0F, 0);
   }

   private void crabPose(float q, float snap) {
      for (int i = 0; i < 8; i++) {
         int sd = i < 4 ? -1 : 1;
         this.m0.rot("l" + i, 0.0F, 0.35F * sin(q + i * 1.6F), -sd * (0.5F + 0.22F * cos(q + i * 1.6F)));
      }
      for (int i = -1; i <= 1; i += 2) {
         String n = i < 0 ? "R" : "L";
         this.m0.rot("arm" + n, 0.35F + 0.5F * snap + 0.2F * sin(q * 0.5F + i), -i * (0.5F - 0.3F * snap), 0.0F);
         this.m0.rot("cl" + n, 0.25F + 0.45F * Math.abs(sin(q * 0.6F + i)) * (1.0F - snap), 0.0F, 0.0F);
         this.m0.rot("cb" + n, -0.2F - 0.25F * Math.abs(sin(q * 0.6F + i)), 0.0F, 0.0F);
      }
      this.m0.rot("head", 0.08F * sin(q * 0.7F), 0.12F * sin(q * 0.4F), 0.06F * sin(q));
   }

   private void scuttler(float attack) {
      Stage s = this.s;
      float t = this.T;
      // Basaltplatte, auf der er tanzt
      float py = 0.35F * this.up - 0.9F * (1.0F - this.up);
      if (this.dead <= 0.0F) {
         s.at(0.0F, 25.6F);
         s.cube(0.0F, py - 0.3F, 24.2F, 5.4F, 0.6F, 3.8F, 0.0F, 0.1F, 0.0F, this.a.block("blackstone"), this.a.block("blackstone"), -1, false);
         s.cube(0.4F, py - 0.35F, 24.2F, 4.2F, 0.5F, 4.8F, 0.0F, 0.5F, 0.0F, this.a.frame("magma", 0), this.a.frame("magma", 0), -1, false);
      }
      float run = 1.2F * sin(t * 2.3F) * this.up;
      this.crabPose(t * 17.0F, Math.min(1.0F, attack));
      this.hero(this.m0, this.BX + run, this.BY * 0.3F + py + 0.1F + 0.3F * attack, this.BZ, this.look(this.BX, this.BZ) + 0.25F * cos(t * 2.3F), 0.15F * attack, 0.07F * sin(t * 17.0F), U * 3.3F, 4.5F);
      if (this.dead <= 0.0F && this.gone <= 0.0F) {
         for (int i = 0; i < 5; i++) {
            s.at(this.BX + run, this.BZ + 0.6F);
            this.fire(this.BX + run + (i - 2) * 0.45F, py + 2.35F + 0.3F * attack - 4.5F * (1.0F - this.up), this.BZ + 0.6F, 0.9F, 1.3F + 0.4F * sin(t * 5.0F + i), false, 0.95F * this.up);
         }
      }
      // Lavaspucke Richtung Boot
      for (int k = 0; k < 3; k++) {
         float u = this.hit(k) / 0.55F;
         float ch = this.atk(k) / 0.55F;
         if (ch > 0.0F && u < 0.0F) {
            // Maul glüht auf
            s.key(s.depth(this.BX, this.BZ) - 2.0F);
            s.glow(this.BX + run, py + 1.0F, this.BZ - 1.9F, 1.8F * ch, 0xFFC040, 0.9F * ch);
         }
         float[] im = this.cam((k - 1) * 1.8F, 0.0F, 4.0F);
         this.fountain(im[0], im[2], this.hit(k) - 0.42F, 2.4F, 34, 185 + k);
         for (int i = 0; i < 34 && u > 0.0F; i++) {
            float v = u * 1.1F - i * 0.022F;
            if (v > 0.0F && v < 1.0F) {
               float[] c = this.cam((k - 1) * 1.8F + (rnd(i) - 0.5F), -1.9F, 3.4F);
               float x = this.BX + run + (c[0] - this.BX - run) * v;
               float z = this.BZ - 1.5F + (c[2] - this.BZ + 1.5F) * v;
               float yy = 1.0F * (1.0F - v) + 1.1F * hump(v);
               s.at(x, z);
               float w = 0.5F - 0.009F * i;
               s.cube(x, yy, z, w, w, w, v * 8.0F, i, 0.0F, this.liquid(i), this.liquid(i), -1, true);
               s.glow(x, yy, z, 0.8F, 0xFF9020, 0.4F);
            }
         }
      }
      // Geysire
      for (int i = 0; i < 7; i++) {
         float per = 1.7F;
         float c = t / per + i * 0.29F;
         int n = (int)c;
         float an = rnd(n * 5 + i) * 6.283F;
         float x = cos(an) * (4.8F + 3.0F * rnd(i + n));
         float z = 26.0F + sin(an) * 5.0F;
         float f = (c - n) * per;
         if (t > 0.9F) {
            this.fountain(x, z, f, 2.6F, 20, n * 3 + i);
            this.fireColumn(x, z, f, 1.8F);
         }
      }
      // Brut krabbelt auf der Platte und springt aus der Lava
      for (int i = 0; i < 12; i++) {
         float an = i * 0.5236F + 0.8F * t * (i % 2 == 0 ? 1.0F : -1.0F);
         this.fling(i + 500, 0, 0);
         float r = 2.9F + 0.6F * (i % 3) + this.FX;
         float x = cos(an) * r;
         float z = 24.3F + sin(an) * r * 0.75F;
         this.crabPose(t * 24.0F + i * 2, 0.3F);
         s.at(x, z);
         s.draw(this.m0, x, (t < 1.1F ? -1.2F + c01((t - 0.6F) * 2.0F) : 0.0F) + 0.12F + 0.15F * Math.abs(sin(t * 8.0F + i)) + this.FY, z, an + (i % 2 == 0 ? 3.14F : 0.0F), 0.0F, this.FR, U * (0.85F + 0.35F * rnd(i)), -1, -1.0F, 0);
      }
      this.lavaBombs(6, 1.4F);
   }

   private void reaper(float attack) {
      Stage s = this.s;
      float t = this.T;
      Stage.Model m = this.m0;
      float swing = 0.0F;
      for (int k = 0; k < 3; k++) {
         float u = this.atk(k);
         swing += u <= 0.0F ? 0.0F : u < 0.42F ? -1.1F * smooth(u / 0.42F) : 2.2F * smooth((u - 0.42F) / 0.15F) - 1.1F - 1.1F * smooth((u - 0.65F) / 0.35F);
      }
      m.rot("body", -0.1F, 0.1F * sin(t * 1.3F) - swing * 0.5F, 0.05F * sin(t * 1.9F));
      m.rot("head", 0.15F, 0.25F * sin(t * 0.9F), 0.12F * sin(t * 1.5F));
      m.rot("armR", 1.35F - 0.4F * Math.min(0.0F, swing) * 2.0F + 0.12F * sin(t * 2.0F), swing * 0.7F, 0.35F);
      m.rot("armL", 1.1F + 0.2F * sin(t * 1.7F), 0.0F, -0.25F);
      m.rot("legR", -0.25F + 0.1F * sin(t * 2.0F), 0.0F, 0.04F);
      m.rot("legL", -0.35F + 0.1F * cos(t * 2.0F), 0.0F, -0.04F);
      float y = this.BY + 0.55F;
      float k0 = U * 2.35F;
      float yaw = this.look(this.BX, this.BZ) + 0.15F * this.side;
      float live = this.up * (1.0F - this.gone) * (this.dead > 0.0F ? 0.0F : 1.0F);
      // zerfetzter Umhang, weht nach hinten
      int[] w = this.a.block("black_wool");
      if (live > 0.02F) {
         s.at(this.BX, this.BZ + 1.2F);
         for (int i = 0; i < 9; i++) {
            float x = this.BX + (i - 4) * 0.28F;
            float yy = y + 3.5F - 5.0F * (1.0F - this.up);
            float z = this.BZ + 0.35F;
            for (int j = 0; j < 7; j++) {
               float nx = x + 0.05F * (i - 4) + 0.1F * sin(t * 3.0F + j * 0.7F + i);
               float ny = yy - 0.5F - 0.12F * rnd(i * 3 + j);
               float nz = z + 0.14F + 0.12F * sin(t * 4.0F - j * 0.8F + i * 0.5F);
               this.seg(x, yy, z, nx, ny, nz, 0.3F - 0.02F * j, w, j % 3 == 2 ? 0xFF8060B0 : 0xFF584078, false);
               x = nx;
               yy = ny;
               z = nz;
               if (yy < 0.3F || rnd(i * 7 + j) < 0.05F * j) {
                  break;
               }
            }
         }
      }
      this.hero(m, this.BX, y, this.BZ, yaw, 0.0F, 0.0F, k0, 6.0F);
      this.eyes(m, "head", 2.0F, 3.5F, -4.6F, 0.45F, 0xFF2030, 1.0F);
      // Sensenhieb als leuchtender Halbmond
      for (int k = 0; k < 3; k++) {
         float u = (this.atk(k) - 0.5F) / 0.5F;
         if (k < 2) {
            this.fountain(k == 0 ? -2.6F : 2.6F, 21.6F, this.hit(k) - 0.2F, 2.4F, 26, 187 + k);
         }
         if (u > 0.0F && u < 1.0F) {
            float z = this.BZ - 1.0F - 4.2F * u;
            s.at(this.BX, z);
            for (int i = 0; i < 22; i++) {
               float an = -0.35F + i * 0.175F;
               float r = 2.0F + 1.5F * u;
               float th = 0.5F * sin(i / 21.0F * Math.PI);
               float tilt = (k - 1) * 0.5F;
               float a1 = an + tilt;
               float a2 = an + 0.18F + tilt;
               s.quad(this.BX + cos(a1) * r, 2.1F + sin(a1) * r * 0.55F, z, this.BX + cos(a1) * (r - th), 2.1F + sin(a1) * (r - th) * 0.55F, z, this.BX + cos(a2) * (r - th), 2.1F + sin(a2) * (r - th) * 0.55F, z, this.BX + cos(a2) * r, 2.1F + sin(a2) * r * 0.55F, z, this.a.white(), Stage.col(i % 4 == 0 ? 0xFFFFFF : 0x60FFE8, 0.85F * (1.0F - u)), true);
            }
         }
      }
      // Knochenhände aus dem Wasser
      for (int i = 0; i < 14; i++) {
         float an = i * 0.449F + 0.2F;
         float age = t - 0.9F - i * 0.07F;
         if (age <= 0.0F) {
            continue;
         }
         this.fling(i + 600, 0, 0);
         float r = 3.1F + 1.5F * (i % 3) * 0.7F;
         float x = cos(an) * (r + this.FX);
         float z = 24.2F + sin(an) * (r * 0.8F + this.FX);
         if (z < 22.2F && Math.abs(x) < 2.4F) {
            x = x < 0.0F ? -2.7F : 2.7F;
         }
         float u = out(age / 0.6F);
         StageModels.armPose(this.m1, t * 1.6F + i, 0.2F + 0.3F * this.charge + 0.2F * sin(t * 2.0F + i), 0.4F * sin(t * 1.4F + i), 0.5F + 0.5F * sin(t * 4.0F + i), 1.2F);
         float k = U * (1.3F + 0.4F * rnd(i));
         s.at(x, z);
         s.draw(this.m1, x, -24.0F * k * (1.0F - u) + this.FY, z, face(x, z, 0.0F, 24.0F), 0.0F, this.FR, k, 0xFFC8E8E0, -1.0F, 0);
         this.fountain(x, z, age, 1.1F, 8, 160 + i);
      }
      // Seelen steigen in Spiralen
      for (int i = 0; i < 16; i++) {
         float u = (t * 0.32F + i / 16.0F) % 1.0F;
         float an = u * 9.0F + i * 2.4F;
         this.fling(i + 640, 0, 0);
         float r = 1.8F + 2.8F * u + this.FX;
         float x = this.BX + cos(an) * r;
         float z = 24.3F + sin(an) * r;
         if (z < 24.6F && Math.abs(x - this.BX) < 2.3F) {
            x = this.BX + (x < this.BX ? -2.3F : 2.3F) - (this.BX - x) * 0.3F;
         }
         float yy = 0.2F + 6.0F * u + this.FY;
         float al = hump(u) * c01(t - 0.7F);
         if (al > 0.05F) {
            s.at(x, z);
            this.fire(x, yy - 0.15F, z, 0.7F, 1.1F, true, 0.85F * al);
            if (i % 2 == 0) {
               s.alpha *= al;
               s.draw(this.m3, x, yy - 0.2F, z - 0.05F, this.look(x, z), 0.0F, 0.2F * sin(t * 3.0F + i), U * 0.85F, 0xFF90FFF0, -1.0F, 0);
               s.alpha = this.fade * (1.0F - this.gone);
            }
         }
      }
      this.swarm(this.m2, 16, U * 1.7F);
   }

   /** Fledermausschwarm. */
   private void swarm(Stage.Model m, int n, float k) {
      for (int i = 0; i < n; i++) {
         float an = i * 0.7F + this.T * (1.1F + 0.5F * rnd(i));
         this.fling(i + 700, 0, 0);
         float r = 4.2F + 3.5F * rnd(i + 3) + this.FX;
         float x = cos(an) * r;
         float z = 26.5F + sin(an) * r * 0.7F;
         float y = 3.2F + 3.0F * rnd(i + 6) + 0.5F * sin(this.T * 3.0F + i);
         if (z < 25.2F && Math.abs(x) < 3.4F) {
            x = x < 0.0F ? -3.4F : 3.4F;
         }
         StageModels.batPose(m, this.T + i * 0.31F);
         this.s.at(x, z);
         this.s.draw(m, x, y, z, an + 3.1416F, 0.3F, 0.3F * sin(this.T * 2.0F + i), k * c01(this.T - 0.6F), -1, -1.0F, 0);
      }
   }

   private void phantomFisher(float attack) {
      Stage s = this.s;
      float t = this.T;
      Stage.Model m = this.m0;
      // teleportiert nach jedem Wurf
      for (int k = 0; k < 2; k++) {
         float b = this.hit(k) - 0.6F;
         if (b > 0.0F) {
            this.BX += k == 0 ? -1.5F : 2.8F;
            if (b < 0.3F) {
               s.alpha *= b / 0.3F;
               s.at(this.BX, this.BZ);
               s.glow(this.BX, this.mid, this.BZ - 1.0F, 4.0F, 0x60C8FF, 1.0F - b / 0.3F);
            }
         }
      }
      float cast = 0.0F;
      for (int k = 0; k < 3; k++) {
         float u = this.atk(k);
         cast += u <= 0.0F ? 0.0F : u < 0.4F ? 1.5F * smooth(u / 0.4F) : 1.5F - 2.1F * smooth((u - 0.4F) / 0.15F) + 0.6F * smooth((u - 0.6F) / 0.4F);
      }
      m.rot("body", -0.08F - 0.15F * cast, 0.1F * sin(t * 1.2F), 0.05F * sin(t * 1.6F));
      m.rot("head", 0.1F, 0.3F * sin(t * 0.8F), 0.1F * sin(t * 1.4F));
      m.rot("armR", 1.35F + cast + 0.1F * sin(t * 2.0F), 0.0F, 0.2F);
      m.rot("armL", 0.5F + 0.2F * sin(t * 1.8F), 0.0F, -0.3F);
      m.rot("legR", -0.3F + 0.15F * sin(t * 2.3F), 0.0F, 0.04F);
      m.rot("legL", -0.15F - 0.15F * sin(t * 2.3F), 0.0F, -0.04F);
      float y = this.BY + 0.5F;
      float yaw = this.look(this.BX, this.BZ) + 0.2F * this.side;
      float live = this.up * (1.0F - this.gone) * (this.dead > 0.0F ? 0.0F : 1.0F);
      if (this.dead <= 0.0F) {
         // Nachbilder
         float al = s.alpha;
         for (int i = 3; i > 0; i--) {
            s.alpha = al * (0.28F - 0.07F * i) * this.up;
            s.at(this.BX, this.BZ + 0.4F * i);
            s.draw(m, this.BX + 0.5F * i * cos(t * 1.15F), y, this.BZ + 0.4F * i, yaw, 0.0F, 0.0F, U * (2.3F + 0.15F * i), 0xFF60C8FF, -1.0F, 0);
         }
         s.alpha = al;
      }
      this.hero(m, this.BX, y, this.BZ, yaw, 0.0F, 0.0F, U * 2.3F, 6.0F);
      this.eyes(m, "head", 2.0F, 3.5F, -4.6F, 0.6F, 0x60C8FF, 1.0F);
      // Geisterschnur zum Boot
      for (int k = 0; k < 3; k++) {
         float u = (this.atk(k) - 0.5F) / 0.5F;
         float[] im = this.cam((k - 1) * 1.6F, 0.0F, 3.6F);
         this.fountain(im[0], im[2], this.hit(k) - 0.22F, 1.9F, 26, 189 + k);
         if (u > 0.0F && u < 1.0F) {
            float[] c = this.cam((k - 1) * 1.1F, -0.6F, 1.8F);
            float g = out(u * 2.0F);
            float lx = this.BX - 1.6F;
            float ly = y + 3.8F;
            float lz = this.BZ - 1.4F;
            float ox = lx;
            float oy = ly;
            float oz = lz;
            for (int i = 1; i <= 16; i++) {
               float f = i / 16.0F * g;
               float nx = ox + (c[0] - ox) * f;
               float ny = oy + (c[1] - oy) * f + 1.2F * hump(f) + 0.12F * sin(t * 40.0F + i);
               float nz = oz + (c[2] - oz) * f;
               s.key(s.depth(nx, nz));
               s.beam(lx, ly, lz, nx, ny, nz, 0.14F, this.a.white(), 0x5050C0FF, true);
               s.beam(lx, ly, lz, nx, ny, nz, 0.04F, this.a.white(), 0xFFE0FFFF, true);
               lx = nx;
               ly = ny;
               lz = nz;
            }
            s.glow(lx, ly, lz, 0.6F, 0x60D8FF, 0.9F);
            s.cube(lx, ly - 0.15F, lz, 0.08F, 0.4F, 0.08F, 0.0F, t * 6.0F, 0.0F, this.a.block("iron_block"), this.a.block("iron_block"), -1, true);
            s.cube(lx + 0.12F, ly - 0.32F, lz, 0.28F, 0.08F, 0.08F, 0.0F, 0.0F, 0.0F, this.a.block("iron_block"), this.a.block("iron_block"), -1, true);
         }
      }
      // echte Phantome kreisen und stürzen herab
      for (int i = 0; i < 9; i++) {
         float an = i * 0.698F + t * (0.9F + 0.4F * this.charge);
         this.fling(i + 800, 0, 0);
         float r = 4.2F + 1.8F * rnd(i + 4) + this.FX;
         float dive = Math.max(0.0F, sin(t * 1.4F + i * 1.9F));
         float x = cos(an) * r;
         float z = 25.0F + sin(an) * r * 0.85F;
         float yy = 5.6F - 3.0F * dive * dive + this.FY * 0.5F;
         if (z < 21.4F && Math.abs(x) < 2.6F) {
            yy += 1.8F;
         }
         float fl = 0.4F * sin(t * 8.0F + i * 2);
         this.m1.rot("wL", 0.0F, 0.0F, fl);
         this.m1.rot("vL", 0.0F, 0.0F, fl * 1.2F);
         this.m1.rot("wR", 0.0F, 0.0F, -fl);
         this.m1.rot("vR", 0.0F, 0.0F, -fl * 1.2F);
         this.m1.rot("tail", 0.2F * sin(t * 5.0F + i), 0.0F, 0.0F);
         s.at(x, z);
         s.draw(this.m1, x, yy, z, -an + 3.1416F, -0.5F * cos(t * 1.4F + i * 1.9F) * dive, 0.3F, U * 1.5F * c01((t - 0.5F) * 1.5F), 0xFFC0E0FF, -1.0F, 0);
         s.glow(x, yy, z, 1.0F, 0x40A0FF, 0.22F * this.up);
      }
      for (int i = 0; i < 14; i++) {
         float an = i * 0.449F - t * 0.7F;
         float x = this.BX + cos(an) * 2.6F;
         float z = this.BZ + sin(an) * 2.6F;
         s.at(x, z);
         this.fire(x, 0.0F, z, 0.7F, 0.9F + 0.3F * sin(t * 4.0F + i), true, 0.9F * live);
      }
   }

   private void yeti(float attack) {
      Stage s = this.s;
      float t = this.T;
      Stage.Model m = this.m0;
      float hold = 0.0F;
      for (int k = 0; k < 3; k++) {
         float u = this.atk(k);
         hold += u <= 0.0F ? 0.0F : u < 0.55F ? smooth(u / 0.4F) : 1.0F - smooth((u - 0.55F) / 0.18F);
      }
      float q = t * 3.2F;
      m.rot("body", -0.15F + 0.25F * hold, 0.14F * sin(q), 0.06F * sin(q));
      m.rot("head", 0.1F + 0.3F * hold + 0.06F * sin(t * 23.0F) * hold, 0.2F * sin(q * 0.5F), 0.08F * sin(q));
      m.rot("armR", 0.7F + 0.5F * sin(q) + 2.2F * hold, 0.0F, 0.35F - 0.2F * hold);
      m.rot("armL", 0.7F - 0.5F * sin(q) + 2.2F * hold, 0.0F, -0.35F + 0.2F * hold);
      m.rot("legR", 0.3F * sin(q), 0.0F, 0.08F);
      m.rot("legL", -0.3F * sin(q), 0.0F, -0.08F);
      float y = this.BY - 0.35F;
      this.hero(m, this.BX, y, this.BZ, this.look(this.BX, this.BZ) + 0.12F * this.side, 0.0F, 0.05F * sin(q), U * 2.5F, 7.0F);
      int[] ice = this.a.block("packed_ice");
      int[] blue = this.a.block("blue_ice");
      // Eisbrocken: hochgestemmt, dann aufs Boot geworfen
      for (int k = 0; k < 3; k++) {
         float u = this.atk(k);
         if (u > 0.05F) {
            float v = c01((u - 0.55F) / 0.42F);
            float g = smooth(u / 0.35F);
            float[] c = this.cam((k - 1) * 1.5F, -0.1F, 1.7F);
            float x = this.BX + (c[0] - this.BX) * v;
            float z = this.BZ - 0.3F + (c[2] - this.BZ + 0.3F) * v;
            float yy = (y + 6.05F) * (1.0F - v) + c[1] * v + 0.8F * hump(v) - 2.0F * (1.0F - g);
            s.at(x, z);
            s.cube(x, yy, z, 1.7F * g, 1.5F * g, 1.6F * g, v * 5.0F, 0.4F + v * 3.0F, 0.0F, ice, ice, -1, false);
            s.cube(x + 0.3F, yy + 0.3F, z, 1.2F * g, 1.4F * g, 1.3F * g, v * 5.0F, 1.1F + v * 3.0F, 0.0F, blue, blue, -1, false);
            s.glow(x, yy, z, 1.6F * g, 0x80E0FF, 0.35F);
         }
         // zerschellt am Boot bzw. zerbröselt über dem Kopf
         float e = this.hit(k) - 0.5F;
         if (e >= 0.0F && e < 0.9F) {
            float[] c = this.cam((k - 1) * 0.9F, 0.0F, 2.0F);
            s.key(1.6F);
            this.burst(c[0], c[1], c[2], e, 2.4F, 44, k == 1 ? blue : ice, -1, true, 20 + k);
            this.pop = 0.45F * c01(1.0F - e / 0.25F);
            this.popRgb = 0xF0FAFF;
         }
         if (k == this.hits) {
            s.at(this.BX, this.BZ - 1.0F);
            this.burst(this.BX, y + 5.6F, this.BZ - 0.6F, t - this.miss, 4.0F, 34, ice, -1, false, 24);
         }
      }
      // Eisdornen brechen mit jedem Treffer und Angriff durch
      for (int i = 0; i < 22; i++) {
         float an = i * 0.2856F + 0.1F;
         float r = 2.9F + 1.4F * (i % 3);
         float x = cos(an) * r;
         float z = 24.4F + sin(an) * r * 0.85F;
         if (z < 22.2F && Math.abs(x) < 2.7F) {
            x = x < 0.0F ? -2.9F : 2.9F;
         }
         float age = t - 1.0F - (i % 3) * 0.95F - 0.02F * i;
         if (age <= 0.0F) {
            continue;
         }
         this.fling(i + 900, 0, 0);
         float u = out(age / 0.3F);
         float k = U * (0.75F + 0.6F * rnd(i + 2));
         s.at(x, z);
         s.draw(this.m2, x + cos(an) * this.FX, -42.0F * k * (1.0F - u) + this.FY, z + sin(an) * this.FX, i, 0.3F * sin(an) + this.FR, -0.35F * cos(an), k, -1, -1.0F, 0);
         this.fountain(x, z, age, 1.2F, 7, 190 + i);
      }
      // Baby-Yetis hüpfen über die Schollen
      for (int i = 0; i < 8; i++) {
         if (this.leap(i, 1.5F + 0.13F * i, 5.2F, 2.8F, 1.6F)) {
            this.m1.rot("armR", 2.8F + 0.4F * sin(t * 14.0F + i), 0.0F, 0.4F);
            this.m1.rot("armL", 2.8F + 0.4F * cos(t * 14.0F + i), 0.0F, -0.4F);
            this.m1.rot("legR", 0.7F * sin(t * 14.0F + i), 0.0F, 0.0F);
            this.m1.rot("legL", -0.7F * sin(t * 14.0F + i), 0.0F, 0.0F);
            this.m1.p("head").sc = 1.5F;
            s.at(this.LX, this.LZ);
            s.draw(this.m1, this.LX, this.LY, this.LZ, this.LYAW, this.LP * 0.4F, this.FR, U * 0.85F, -1, -1.0F, 0);
         }
      }
   }

   private void drake(float attack) {
      Stage s = this.s;
      float t = this.T;
      Stage.Model m = this.m0;
      float f = t * (5.0F + 2.0F * attack);
      float flap = sin(f);
      pose(m, "left_wing", 0.12F - 0.2F * cos(f), -0.22F, -(flap + 0.12F) * 0.75F);
      pose(m, "right_wing", 0.12F - 0.2F * cos(f), 0.22F, (flap + 0.12F) * 0.75F);
      pose(m, "left_wing_tip", 0.0F, 0.0F, (sin(f + 2.0F) + 0.5F) * 0.75F);
      pose(m, "right_wing_tip", 0.0F, 0.0F, -(sin(f + 2.0F) + 0.5F) * 0.75F);
      for (String n : new String[]{"left", "right"}) {
         pose(m, n + "_front_leg", 1.1F + 0.15F * flap, 0.0F, 0.0F);
         pose(m, n + "_hind_leg", 0.9F + 0.15F * flap, 0.0F, 0.0F);
      }
      // Hals und Schwanz als Kette: Verschiebung quer und hoch
      float lx = 0.0F;
      float ly = 0.0F;
      for (int i = 0; i < 5; i++) {
         float k = (i + 1) / 5.0F;
         lx = 9.0F * k * k * sin(t * 1.6F) * 1.1F;
         ly = 5.0F * k * sin(t * 2.1F + k) + 10.0F * k * k * (0.9F - 1.0F * attack);
         m.off("neck" + i, lx, ly, 3.0F * k * k);
         pose(m, "neck" + i, -0.15F * k + 0.3F * attack * k, 0.18F * k * sin(t * 1.6F), 0.0F);
      }
      m.off("head", lx * 1.25F, ly * 1.15F, 4.0F);
      pose(m, "head", 0.12F + 0.15F * attack, 0.2F * sin(t * 1.6F), 0.1F * sin(t * 1.3F));
      pose(m, "jaw", 0.15F + 0.1F * flap + 0.55F * Math.min(1.0F, attack), 0.0F, 0.0F);
      for (int i = 0; i < 12; i++) {
         float k = (i + 1) / 12.0F;
         m.off("tail" + i, 26.0F * k * k * sin(t * 2.0F - i * 0.35F), 10.0F * k * sin(t * 1.7F - i * 0.3F) - 22.0F * k * k, -18.0F * k * k);
         pose(m, "tail" + i, 0.0F, 0.3F * k * cos(t * 2.0F - i * 0.35F), 0.0F);
      }
      float y = this.BY + 4.0F - 0.35F * flap + 0.4F * this.charge - 1.1F * attack;
      float yaw = this.look(this.BX, this.BZ) + 0.38F * this.side;
      float z = this.BZ + 1.2F;
      s.light(this.BX, y - 1.0F, z - 3.5F, 0xFF90A0, 1.5F * this.up, 5.0F);
      this.hero(m, this.BX, y, z, yaw, 0.12F - 0.1F * attack, 0.18F * sin(t * 1.1F), U * 0.95F, 9.0F);
      this.eyes(m, "head", 5.0F, 2.0F, -11.0F, 0.6F, 0xFF40FF, 0.9F);
      float[] mouth = this.dead > 0.0F || this.up < 0.05F ? null : s.point(m, "head", 0.0F, -2.0F, -24.0F);
      // Feuerstöße aufs Boot
      if (mouth != null) {
         for (int k = 0; k < 3; k++) {
            float u = this.atk(k);
            if (u > 0.0F) {
               s.key(s.depth(mouth[0], mouth[2]) - 1.0F);
               s.glow(mouth[0], mouth[1], mouth[2], 2.2F * Math.min(1.0F, u * 2.0F), 0xFF8020, 0.9F * Math.min(1.0F, u * 2.0F));
            }
            float[] im = this.cam((k - 1) * 2.0F, 0.0F, 4.2F);
            this.fountain(im[0], im[2], this.hit(k) - 0.15F, 2.8F, 36, 192 + k);
            for (int i = 0; i < 5; i++) {
               this.fireColumn(im[0] + (i - 2) * 0.9F, im[2] + 0.8F * rnd(i + k), this.hit(k) - 0.15F - 0.06F * i, 1.5F);
            }
            for (int i = 0; i < 64 && u > 0.5F; i++) {
               float v = (t * 2.6F + i / 64.0F) % 1.0F;
               if (v > (u - 0.5F) * 5.0F || v < (u - 0.8F) * 5.0F) {
                  continue;
               }
               float[] c = this.cam((k - 1) * 2.0F + 3.0F * (rnd(i) - 0.5F) * v, -1.5F + 1.8F * rnd(i + 50) * v, 1.6F);
               float x = mouth[0] + (c[0] - mouth[0]) * v;
               float yy = mouth[1] + (c[1] - mouth[1]) * v;
               float zz = mouth[2] + (c[2] - mouth[2]) * v;
               float w = 0.12F + 0.2F * v * rnd(i + 70);
               s.at(x, zz);
               s.glow(x, yy, zz, w * 2.6F, i % 3 == 0 ? 0xFFC040 : 0xFF5010, 0.5F);
               if (i % 2 == 0) {
                  int[] f1 = this.a.frame("fire_0", (int)(t * 20.0F) + i);
                  s.bill(x, yy, zz, 0.35F + 0.65F * v, 0.35F + 0.65F * v, f1, 0xE8FFFFFF, true);
               } else {
                  s.cube(x, yy, zz, w, w, w, v * 9.0F + i, v * 6.0F, 0.0F, this.a.frame("magma", 0), this.a.frame("magma", 0), -1, true);
               }
            }
         }
      }
      // Wind der Flügel peitscht das Wasser
      for (int i = -1; i <= 1; i += 2) {
         float c = t * 0.8F;
         this.fountain(i * 3.6F, 25.0F, (c - (int)c) / 0.8F, 1.5F, 14, (int)c + i * 5);
      }
      // Geschenke regnen
      int[][] wr = {this.a.block("red_wool"), this.a.block("lime_wool"), this.a.block("light_blue_wool"), this.a.block("white_wool")};
      int[] gold = this.a.block("gold_block");
      for (int i = 0; i < 18; i++) {
         float u = (t * 0.42F + rnd(i + 950)) % 1.0F;
         float x = (rnd(i + 960) - 0.5F) * 15.0F;
         float gz = 21.8F + 10.0F * rnd(i + 970);
         if (gz < 23.0F && Math.abs(x) < 2.6F) {
            x += x < 0 ? -2.6F : 2.6F;
         }
         float yy = 10.0F - 10.4F * u;
         float w = 0.42F + 0.25F * rnd(i + 980);
         if (t < 0.8F) {
            continue;
         }
         s.at(x, gz);
         float ry = t * 1.6F + i;
         float rz = 0.25F * sin(t * 2.0F + i);
         s.cube(x, yy, gz, w, w, w, 0.0F, ry, rz, wr[i % 4], wr[i % 4], -1, false);
         s.cube(x, yy, gz, w * 1.04F, w * 1.04F, w * 0.24F, 0.0F, ry, rz, gold, gold, -1, true);
         s.cube(x, yy + w * 0.62F, gz, w * 0.4F, w * 0.25F, w * 0.4F, 0.0F, ry + 0.8F, rz, gold, gold, -1, true);
      }
      for (int i = 0; i < 12; i++) {
         float an = i * 0.5236F;
         float r = 5.0F + 1.5F * rnd(i);
         float x = cos(an) * r;
         float zz = 26.5F + sin(an) * r * 0.6F;
         float u = out((t - 1.0F - 0.08F * i) / 0.5F);
         this.fling(i + 990, 0, 0);
         s.at(x, zz);
         s.draw(this.m2, x, -3.4F * (1.0F - u) + this.FY, zz, i, 0.0F, -0.3F * cos(an) + this.FR, U * (0.9F + 0.4F * rnd(i + 1)), -1, -1.0F, 0);
      }
   }

   private void swim(Stage.Model m, float q, float bite) {
      m.rot("head", 0.45F + 0.5F * bite, 0.25F * sin(q), 0.0F);
      m.rot("body", 0.0F, 0.25F * sin(q), 0.0F);
      m.rot("armR", 0.15F + 1.6F * bite, 0.0F, 0.75F + 0.35F * sin(q));
      m.rot("armL", 0.15F + 1.6F * bite, 0.0F, -0.75F + 0.35F * sin(q));
      m.rot("legR", 0.25F * sin(q * 1.5F), 0.3F * sin(q + 1.0F), 0.05F);
      m.rot("legL", -0.1F + 0.25F * sin(q * 1.5F), 0.3F * sin(q + 1.0F), -0.05F);
   }

   private void sharkPose(float q, float open) {
      this.m2.rot("jaw", -0.75F * open, 0.0F, 0.0F);
      this.m2.rot("head", 0.45F * open, 0.0F, 0.0F);
      this.m2.rot("t", 0.0F, 0.3F * sin(q), 0.0F);
      this.m2.rot("tt", 0.0F, 0.4F * sin(q - 0.8F), 0.0F);
   }

   private void shark(float attack) {
      Stage s = this.s;
      float t = this.T;
      this.angling();
      // Bei jedem Biss springt weiter hinten ein Riesenhai
      for (int k = 0; k < 2; k++) {
         float e = this.hit(k) - 0.1F;
         if (e > 0.0F && e < 1.3F) {
            float d = k % 2 == 0 ? -1.0F : 1.0F;
            float u = e / 1.2F;
            float x = d * (8.5F - 4.0F * u);
            float z = 33.0F - 4.0F * u;
            float yy = 16.0F * u * (1.0F - u) - 1.2F;
            this.sharkPose(t * 9.0F, 1.0F - smooth((u - 0.5F) * 6.0F));
            s.at(x, z);
            s.draw(this.m2, x, yy, z, (float)Math.atan2(d * 4.0F, 4.0F), (float)Math.atan2(16.0F * (1.0F - 2.0F * u), 9.0F), d * 0.5F * u, U * 2.5F, -1, -1.0F, 0);
            this.fountain(d * 8.1F, 32.6F, e, 3.0F, 34, 310 + k);
            this.fountain(d * 4.8F, 29.4F, e - 1.1F, 3.0F, 34, 320 + k);
         }
      }
      // Rudel zieht weiter draußen Kreise mit Kielwasser
      for (int i = 0; i < 7; i++) {
         float dir = i % 2 == 0 ? 1.0F : -1.0F;
         float an = i * 0.698F + t * (1.1F + 0.6F * this.charge) * dir;
         this.fling(i + 1010, 0, 0);
         float r = 7.5F + 1.6F * (i % 3) + this.FX;
         float x = cos(an) * r;
         float z = 30.5F + sin(an) * r * 0.5F;
         float yaw = (float)Math.atan2(sin(an) * dir, -cos(an) * 0.75F * dir);
         s.at(x, z);
         s.draw(this.m1, x, this.wave(x, z) + 0.05F + this.FY, z, yaw, this.FR, 0.12F * sin(t * 5.0F + i), U * (1.0F + 0.35F * rnd(i)) * c01(t * 1.4F), -1, -1.0F, 0);
         for (int j = 1; j < 6; j++) {
            float a2 = an - dir * j * 0.1F;
            float wx = cos(a2) * r;
            float wz = 30.5F + sin(a2) * r * 0.5F;
            s.cube(wx, this.wave(wx, wz) + 0.05F, wz, 0.3F + 0.08F * j, 0.07F, 0.2F, 0.0F, yaw, 0.0F, this.a.white(), this.a.white(), Stage.col(0xF0FAFF, 0.7F - 0.12F * j), true);
         }
      }
      // Rudel springt
      for (int i = 0; i < 5; i++) {
         if (this.leap(i, 1.8F + 0.16F * i, 8.5F, 4.4F, 2.2F) && this.LZ > 26.0F) {
            this.sharkPose(t * 14.0F + i, 0.5F + 0.5F * sin(t * 9.0F + i));
            s.at(this.LX, this.LZ);
            s.draw(this.m2, this.LX, this.LY, this.LZ, this.LYAW, this.LP, this.FR, U * 1.15F, i % 3 == 0 ? -1 : i % 3 == 1 ? 0xFFFFD8A0 : 0xFF90B8FF, -1.0F, 0);
         }
      }
      // Fischerfest: Lampions und Feuerwerk
      int[] lc = {0xFFFF5040, 0xFFFFC040, 0xFF50C0FF, 0xFFFF70C0, 0xFF70E060};
      for (int i = 0; i < 22; i++) {
         float x = -11.0F + i;
         float yy = 5.4F - 1.1F * hump((i % 11) / 10.0F) + 0.06F * sin(t * 2.0F + i);
         s.at(x, 33.0F);
         s.cube(x, yy, 33.0F, 0.34F, 0.42F, 0.34F, 0.0F, t + i, 0.0F, this.a.white(), this.a.white(), lc[i % 5], true);
         s.glow(x, yy, 32.8F, 0.7F, lc[i % 5] & 0xFFFFFF, 0.35F);
         if (i % 11 != 10) {
            s.beam(x, yy + 0.2F, 33.0F, x + 1.0F, 5.6F - 1.1F * hump((i % 11 + 1) / 10.0F), 33.0F, 0.04F, this.a.white(), 0xFF302018, true);
         }
      }
      for (int i = 0; i < 5; i++) {
         float c = t / 1.5F + i * 0.21F;
         int n = (int)c;
         float u = c - n;
         float x = (rnd(n * 3 + i) - 0.5F) * 34.0F;
         float yy = 9.0F + 5.0F * rnd(n + i * 5);
         s.key(80.0F);
         for (int j = 0; j < 22 && u < 0.8F; j++) {
            float an = j * 0.2856F;
            float r = 3.4F * out(u * 1.6F) * (j % 2 == 0 ? 1.0F : 0.6F);
            s.bill(x + cos(an) * r, yy + sin(an) * r - 1.6F * u * u, 48.0F, 0.26F, 0.26F, this.a.white(), Stage.col(lc[(n + i) % 5] & 0xFFFFFF, 1.0F - u / 0.8F), true);
         }
      }
   }

   /** Du angelst: die Flosse kreist um die Pose, beißt dreimal an, hängt dann am Haken und springt dir ins Gesicht. */
   private void angling() {
      Stage s = this.s;
      float t = this.T;
      float px = 0.15F + 0.06F * sin(t * 1.7F);
      float pz = 25.2F;
      float jump = this.hits >= 3 ? (t - JUMP) / 1.1F : -1.0F;
      // Pose wird bei jedem Biss unter Wasser gerissen
      float dip = jump >= 0.0F ? 1.0F : 0.0F;
      float tug = 0.0F;
      for (int k = 0; k < 3; k++) {
         float e = this.hit(k) / 0.65F;
         if (e >= 0.0F && e < 1.0F) {
            dip = Math.max(dip, sin(Math.min(1.0F, e * 3.0F) * 1.5708F) * (1.0F - smooth((e - 0.5F) * 2.0F)));
         }
         if (k <= this.hits) {
            tug += hump((t - ATK[k] - 0.25F) / 0.45F) * sin(t * 40.0F);
         }
         this.fountain(px, pz, this.hit(k), 3.0F, 46, 330 + k);
         this.fountain(px, pz, this.hit(k) - 0.25F, 1.8F, 22, 334 + k);
      }
      float py = this.wave(px, pz) + 0.12F + 0.05F * tug - 1.1F * dip;
      // Hai am Haken
      float[] bob = {px, py, pz};
      if (jump >= 0.0F) {
         float p1 = Math.min(1.0F, jump / 0.4F);
         float p2 = c01((jump - 0.4F) / 0.52F);
         float k = p2 * p2;
         float sc = U * 2.2F;
         float fall = Math.max(0.0F, t - CHOMP - 0.15F);
         float[] c = this.cam(0.0F, -0.35F - 18.0F * fall * fall, 1.0F + 28.0F * sc * 0.97F);
         float x = px + (c[0] - px) * k;
         float y = -5.0F + 4.9F * out(p1) + (c[1] + 0.1F) * k;
         float z = pz - 0.5F * p1 + (c[2] - pz + 0.5F) * k;
         float thrash = 1.0F - 0.8F * p2;
         float snap = Math.abs(sin(t * 14.0F));
         Stage.Model m = this.m0;
         m.rot("head", 0.35F + 1.0F * k, 0.0F, 0.0F);
         m.rot("body", 0.0F, 0.2F * sin(t * 9.0F) * thrash, 0.0F);
         m.rot("armR", 2.5F - 0.6F * snap, 0.0F, 0.45F);
         m.rot("armL", 2.5F - 0.6F * snap, 0.0F, -0.45F);
         m.rot("legR", 0.6F * sin(t * 16.0F), 0.0F, 0.05F);
         m.rot("legL", -0.6F * sin(t * 16.0F), 0.0F, -0.05F);
         // zwei Riesenhaie brechen mit durch
         for (int d = -1; d <= 1; d += 2) {
            float u = c01((jump - 0.05F) / 1.15F);
            float bx = d * (4.6F - 1.2F * u);
            float bz = 26.5F - 5.0F * u;
            this.sharkPose(t * 11.0F, 1.0F);
            s.at(bx, bz);
            s.draw(this.m2, bx, 17.0F * u * (1.0F - u) - 1.2F, bz, d * 0.5F, (float)Math.atan2(17.0F * (1.0F - 2.0F * u), 8.0F), d * 0.3F, U * 2.3F, -1, -1.0F, 0);
            this.fountain(d * 4.5F, 26.2F, t - JUMP, 3.4F, 40, 340 + d);
         }
         s.at(x, z);
         if (p2 > 0.6F) {
            s.key(1.0F);
         }
         s.draw(m, x, y, z, this.look(x, z) + 0.3F * sin(t * 7.0F) * thrash, -1.45F * smooth(p2 * 1.2F) + 0.12F, 0.3F * sin(t * 11.0F) * thrash, sc, -1, -1.0F, 5);
         bob = s.point(m, "head", 0.0F, 1.5F, -4.6F);
         this.fountain(px, pz, t - JUMP, 5.0F, 90, 338);
         for (int i = 0; i < 26; i++) {
            float u = (t * 1.6F + rnd(i + 3400)) % 1.0F;
            s.at(x, z - 0.5F);
            s.cube(x + (rnd(i + 3420) - 0.5F) * 2.6F, y + 3.6F - 4.5F * u, z + (rnd(i + 3440) - 0.5F) * 2.0F, 0.07F, 0.2F, 0.07F, 0.0F, 0.0F, 0.0F, this.a.white(), this.a.white(), this.liquidCol(0.6F), true);
         }
         // Zähne schnappen um dein Gesicht zu
         float shut = smooth((jump - 0.74F) / 0.18F) * (1.0F - smooth((t - CHOMP - 0.2F) / 0.35F));
         if (shut > 0.0F) {
            float yaw = (float)Math.atan2(s.sinY, s.cosY);
            for (int r = -1; r <= 1; r += 2) {
               float edge = r * (0.95F - 0.72F * shut) + (s.horS / (this.horizon > 0.0F ? s.horS / this.horizon : 1.0F) - 0.5F) * 1.05F;
               for (int i = 0; i < 13; i++) {
                  float tx = (i - 6) * 0.17F;
                  float arc = r * 0.16F * (i - 6) * (i - 6) / 36.0F;
                  float[] g = this.cam(tx, edge + r * 0.3F - arc, 1.0F);
                  s.key(0.22F);
                  s.cube(g[0], g[1], g[2], 0.19F, 0.42F, 0.12F, 0.0F, yaw, 0.0F, this.a.block("red_wool"), this.a.block("red_wool"), 0xFFB03038, false);
                  for (int j = 0; j < 3; j++) {
                     float[] h = this.cam(tx, edge + r * (0.07F - 0.055F * j) - arc, 0.94F);
                     s.key(0.2F - 0.01F * j);
                     s.cube(h[0], h[1], h[2], 0.13F - 0.04F * j, 0.06F, 0.05F, 0.0F, yaw, 0.0F, this.a.white(), this.a.white(), 0xFFFFFAEC, true);
                  }
               }
            }
         }
         if (t > CHOMP) {
            this.pop = 0.6F * c01(1.0F - (t - CHOMP) / 0.5F);
            this.popRgb = 0xB01010;
         }
      }
      // Rute und Schnur
      float bend = Math.max(dip, 0.25F * Math.abs(tug));
      float[] a0 = this.cam(0.95F, -0.8F, 1.35F);
      float[] a1 = this.cam(0.62F, 0.62F - 0.45F * bend, 2.7F);
      float lx = a0[0];
      float ly = a0[1];
      float lz = a0[2];
      for (int i = 1; i <= 8; i++) {
         float f = i / 8.0F;
         float x = a0[0] + (a1[0] - a0[0]) * f;
         float y = a0[1] + (a1[1] - a0[1]) * f + 0.3F * bend * hump(f);
         float z = a0[2] + (a1[2] - a0[2]) * f;
         s.key(0.5F + 0.1F * f);
         this.seg(lx, ly, lz, x, y, z, 0.07F - 0.045F * f, this.a.block("dark_oak_log"), i % 3 == 0 ? 0xFFB08050 : -1, false);
         lx = x;
         ly = y;
         lz = z;
      }
      if (jump < 0.9F) {
         for (int i = 1; i <= 12; i++) {
            float f = i / 12.0F;
            float x = a1[0] + (bob[0] - a1[0]) * f;
            float y = a1[1] + (bob[1] - a1[1]) * f - 0.5F * (1.0F - dip) * hump(f);
            float z = a1[2] + (bob[2] - a1[2]) * f;
            s.key(Math.max(0.65F, s.depth(x, z) - 0.6F));
            s.beam(lx, ly, lz, x, y, z, 0.018F, this.a.white(), 0xE0F0F0F0, true);
            lx = x;
            ly = y;
            lz = z;
         }
      }
      if (dip < 0.9F) {
         int[] w = this.a.block("white_wool");
         s.at(px, pz - 0.3F);
         s.cube(px, py, pz, 0.36F, 0.18F, 0.36F, 0.1F * tug, t, 0.1F * sin(t * 3.0F), w, w, -1, false);
         s.cube(px, py + 0.18F, pz, 0.36F, 0.2F, 0.36F, 0.1F * tug, t, 0.1F * sin(t * 3.0F), w, w, 0xFFE03028, true);
         s.cube(px, py + 0.36F, pz, 0.08F, 0.2F, 0.08F, 0.0F, t, 0.0F, w, w, 0xFF302018, false);
      }
      for (int r = 0; r < 2; r++) {
         float u = (t * 0.8F + r * 0.5F) % 1.0F;
         s.floor(1);
         for (int i = 0; i < 24; i++) {
            float a2 = i * 0.2618F;
            float a3 = a2 + 0.2618F;
            float q = 0.3F + 1.3F * u;
            s.quad(px + cos(a2) * (q + 0.07F), 0.1F, pz + sin(a2) * (q + 0.07F), px + cos(a2) * q, 0.1F, pz + sin(a2) * q, px + cos(a3) * q, 0.1F, pz + sin(a3) * q, px + cos(a3) * (q + 0.07F), 0.1F, pz + sin(a3) * (q + 0.07F), this.a.white(), Stage.col(0xF0FAFF, 0.6F * (1.0F - u)), true);
         }
      }
      // die Flosse: Kreise werden enger, Anlauf auf die Pose bei jedem Versuch; beißt sie nicht, dreht sie ab
      if (jump >= 0.0F) {
         return;
      }
      float an = 1.5F * t;
      float rad = 4.4F - 2.2F * smooth(t / 2.2F);
      float fy = -1.6F * (1.0F - smooth((t - 0.2F) / 0.8F));
      for (int k = 0; k < 3 && k <= this.hits; k++) {
         boolean bad = k == this.hits;
         float e = t - ATT[k];
         if (t >= ATK[k] && e < 0.0F) {
            rad *= 1.0F - (bad ? 0.7F : 0.95F) * smooth((t - ATK[k]) / (ATT[k] - ATK[k]));
         } else if (e >= 0.0F && e < 0.7F && !bad) {
            rad *= 0.05F + 0.95F * smooth(e / 0.7F);
            fy -= 2.0F * hump(Math.min(1.0F, e * 1.6F));
         } else if (e >= 0.0F && bad) {
            rad = rad * 0.3F + 4.5F * smooth(e / 1.2F);
         }
      }
      fy -= 2.2F * this.gone;
      float fx = px + cos(an) * rad;
      float fz = pz + sin(an) * rad * 0.8F;
      float yaw = (float)Math.atan2(sin(an), -cos(an) * 0.8F);
      s.at(fx, fz);
      if (fy > -1.5F) {
         s.draw(this.m1, fx, this.wave(fx, fz) + fy + 0.1F, fz, yaw, 0.0F, 0.12F * sin(t * 6.0F), U * 1.9F, -1, -1.0F, 2);
         for (int i = 0; i < 18; i++) {
            float b = an - 0.1F * i;
            float spread = 0.15F + 0.045F * i;
            for (int d = -1; d <= 1; d += 2) {
               float r = rad + d * spread;
               float x = px + cos(b) * r;
               float z = pz + sin(b) * r * 0.8F;
               s.at(x, z);
               s.cube(x, this.wave(x, z) + 0.05F, z, 0.24F, 0.09F, 0.24F, 0.0F, b, 0.0F, this.a.white(), this.a.white(), Stage.col(0xF0FAFF, (0.85F - 0.045F * i) * c01(1.0F + fy)), true);
            }
         }
      }
   }

   private void octopus(float attack) {
      Stage s = this.s;
      float t = this.T;
      int[] h = this.head("blue_ringed_octopus");
      int[] skin = {h[0] + 9, h[1] + 2, 4, 2};
      float puff = 1.0F + 0.06F * sin(t * 3.2F) + 0.14F * attack;
      float y = this.BY + 0.7F;
      this.m0.rot("head", 0.1F * sin(t * 2.0F) + 0.2F * attack, 0.15F * sin(t * 1.3F), 0.0F);
      float live = this.up * (1.0F - this.gone) * (this.dead > 0.0F ? Math.max(0.0F, 1.0F - this.dead * 1.5F) : 1.0F);
      // Arme: vorn kurz und kräuselnd, hinten lang und hoch
      for (int i = 0; i < 12; i++) {
         float an = i * 0.5236F + 0.26F;
         float front = Math.max(0.0F, -sin(an));
         float r = 2.0F + 1.5F * (i % 2);
         float x = this.BX * 0.6F + cos(an) * r;
         float z = 24.4F + sin(an) * r * 0.8F;
         if (z < 22.9F && Math.abs(x) < 2.0F) {
            x = x < 0.0F ? -2.3F : 2.3F;
         }
         float slam = i % 3 == 0 ? hump(this.atk(0)) : i % 3 == 1 ? hump(this.atk(1)) : hump(this.atk(2));
         this.tentacle(x, z, (6.0F - 2.6F * front) * live, 17, 0.72F, skin, 0xFFE8D8B8, 0x2080FF, -1.1F + 1.4F * slam, slam * 0.5F, i + 3);
         this.fountain(x, z, t - 0.6F - 0.06F * i, 1.5F, 9, 220 + i);
      }
      this.hero(this.m0, this.BX, y, this.BZ, this.look(this.BX, this.BZ) + 0.2F * this.side, 0.0F, 0.1F * sin(t * 1.6F), U * 6.4F * puff, 6.0F);
      // blaue Ringe pulsieren um den Körper
      if (this.dead <= 0.0F) {
         for (int i = 0; i < 4; i++) {
            float u = (t * 0.9F + i * 0.25F) % 1.0F;
            float r = 2.2F + 2.8F * u;
            s.floor(1);
            for (int j = 0; j < 28; j++) {
               float a1 = j * 0.2244F;
               float a2 = a1 + 0.2244F;
               float q = 0.22F;
               float yy = 0.14F;
               s.quad(this.BX + cos(a1) * (r + q), yy, 24.0F + sin(a1) * (r + q), this.BX + cos(a1) * r, yy, 24.0F + sin(a1) * r, this.BX + cos(a2) * r, yy, 24.0F + sin(a2) * r, this.BX + cos(a2) * (r + q), yy, 24.0F + sin(a2) * (r + q), this.a.white(), Stage.col(0x30A0FF, 0.75F * (1.0F - u) * live), true);
            }
         }
         s.key(s.depth(this.BX, this.BZ) - 2.2F);
         s.glow(this.BX, y + 1.7F, this.BZ - 1.9F, 2.6F, 0x2090FF, (0.12F + 0.25F * attack) * live);
      }
      // Tintenwolken
      for (int k = 0; k < 3; k++) {
         float u = this.hit(k) / 0.75F;
         // Tinte klatscht vor die Augen
         float e = this.hit(k) - 0.4F;
         if (e > 0.0F && e < 0.9F) {
            s.key(1.4F);
            for (int i = 0; i < 9; i++) {
               float[] c = this.cam((k - 1) * 0.7F + 1.5F * (rnd(i + k * 11) - 0.5F), 0.9F * (rnd(i + k * 13 + 5) - 0.5F) - 0.35F * e, 1.5F);
               float w = 0.5F + 0.7F * rnd(i + k);
               s.bill(c[0], c[1], c[2], w, w, this.a.soft(), Stage.col(i % 3 == 0 ? 0x102870 : 0x060C28, 0.8F * (1.0F - e / 0.9F)), true);
            }
         }
         for (int i = 0; i < 44 && u > 0.0F; i++) {
            float v = c01(u * 1.6F - 0.014F * i);
            if (v > 0.0F && v < 1.0F) {
               float[] c = this.cam((k - 1) * 2.4F + 2.4F * (rnd(i + 9) - 0.5F), -0.7F + 1.6F * rnd(i + 19), 1.7F);
               float x = this.BX + (c[0] - this.BX) * v;
               float z = this.BZ - 2.0F + (c[2] - this.BZ + 2.0F) * v;
               float yy = 0.9F + (c[1] - 0.9F) * v + 0.6F * hump(v);
               float w = 0.14F + 0.3F * v * rnd(i);
               s.at(x, z);
               s.cube(x, yy, z, w, w, w, v * 5.0F, i, v * 3.0F, this.a.white(), this.a.white(), i % 4 == 0 ? 0xFF30A0FF : 0xFF0C1848, i % 4 == 0);
            }
         }
      }
      for (int i = 0; i < 8; i++) {
         if (this.leap(i, 1.6F + 0.14F * i, 5.6F, 2.4F, 1.9F)) {
            s.at(this.LX, this.LZ);
            s.draw(this.m0, this.LX, this.LY, this.LZ, this.LYAW, this.LP * 0.5F, this.FR, U * 1.5F, -1, -1.0F, 0);
            for (int j = 0; j < 6; j++) {
               float an = j * 1.047F;
               this.seg(this.LX + cos(an) * 0.22F, this.LY, this.LZ + sin(an) * 0.22F, this.LX + cos(an) * 0.4F, this.LY - 0.55F - 0.12F * sin(t * 14.0F + j), this.LZ + sin(an) * 0.4F, 0.13F, skin, 0xFFE8D8B8, false);
            }
         }
      }
   }

   private void emperor(float attack) {
      Stage s = this.s;
      float t = this.T;
      float bob = 0.2F * sin(t * 2.4F);
      float y = this.BY + 0.45F + bob;
      float k = U * 2.7F;
      float yaw = this.look(this.BX, this.BZ) + 0.2F * this.side;
      this.guardPose(this.m0, 1.0F, sin(t * 5.0F));
      this.hero(this.m0, this.BX, y - 1.0F, this.BZ, yaw, 0.08F * sin(t * 2.0F), 0.07F * sin(t * 1.5F), k, 7.0F);
      Stage.Model r = this.m1;
      r.rot("legR", 1.3F, 0.35F, 0.0F);
      r.rot("legL", 1.3F, -0.35F, 0.0F);
      r.rot("body", -0.1F, 0.1F * sin(t * 1.5F), 0.0F);
      r.rot("head", 0.1F, 0.25F * sin(t * 1.1F), 0.0F);
      // spannt den Bogen
      float draw = 0.0F;
      for (int k2 = 0; k2 < 3; k2++) {
         float u = this.atk(k2);
         draw += u < 0.55F ? smooth(u / 0.45F) : 0.0F;
      }
      r.rot("armR", 1.45F + 0.15F * draw, 0.15F, 0.1F);
      r.rot("armL", 1.45F + 0.1F * draw, -0.6F + 0.45F * draw, 0.0F);
      float ry = y - 1.0F + 12.0F * k;
      this.hero(r, this.BX, ry, this.BZ + 0.1F, yaw, 0.0F, 0.05F * sin(t * 1.5F), U * 1.75F, 7.0F);
      // Roter Umhang des Reiters
      float live = this.up * (1.0F - this.gone) * (this.dead > 0.0F ? 0.0F : 1.0F);
      if (live > 0.05F) {
         s.at(this.BX, this.BZ + 1.0F);
         int[] red = this.a.block("red_wool");
         for (int i = 0; i < 6; i++) {
            float x = this.BX + (i - 2.5F) * 0.2F;
            float yy = ry + 2.45F - 7.0F * (1.0F - this.up);
            float z = this.BZ + 0.35F;
            for (int j = 0; j < 6; j++) {
               float nz = z + 0.17F + 0.1F * sin(t * 5.0F - j * 0.8F + i * 0.4F);
               this.seg(x, yy, z, x + 0.03F * (i - 2.5F), yy - 0.3F, nz, 0.21F, red, 0xFFE04848, false);
               x += 0.03F * (i - 2.5F);
               yy -= 0.3F;
               z = nz;
            }
         }
      }
      // drei Pfeile aufs Boot
      for (int q = 0; q < 3; q++) {
         float u = this.hit(q) / 0.45F;
         float[] c = this.cam((q - 1) * 1.1F, -1.0F, 2.6F);
         float ax = this.BX - 0.5F;
         float ay = ry + 2.3F;
         float az = this.BZ - 1.4F;
         if (draw > 0.05F && u < 0.0F && this.atk(q) > 0.0F) {
            s.key(s.depth(ax, az) - 1.0F);
            s.glow(ax, ay, az, 1.1F * draw, 0x60FFE8, 0.9F * draw);
         }
         if (u >= 0.0F && u < 1.0F) {
            float dx = c[0] - ax;
            float dy = c[1] - ay;
            float dz = c[2] - az;
            float l = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
            float x = ax + dx * u;
            float yy = ay + dy * u + 0.6F * hump(u);
            float z = az + dz * u;
            dx /= l;
            dy /= l;
            dz /= l;
            s.at(x, z);
            this.seg(x - dx * 1.4F, yy - dy * 1.4F, z - dz * 1.4F, x, yy, z, 0.09F, this.a.block("oak_planks"), -1, false);
            this.seg(x, yy, z, x + dx * 0.35F, yy + dy * 0.35F, z + dz * 0.35F, 0.13F, this.a.block("iron_block"), 0xFFB8D8D8, false);
            this.seg(x - dx * 1.5F, yy - dy * 1.5F, z - dz * 1.5F, x - dx * 1.1F, yy - dy * 1.1F, z - dz * 1.1F, 0.26F, this.a.white(), 0xFFF0F0F0, false);
            for (int i = 0; i < 12; i++) {
               s.glow(x - dx * 0.3F * i, yy - dy * 0.3F * i, z - dz * 0.3F * i, 0.5F - 0.03F * i, 0x50F0D8, 0.6F - 0.045F * i);
            }
         }
         this.fountain(c[0], c[2] + 1.0F, this.hit(q) - 0.42F, 2.2F, 30, 195 + q);
      }
      // Dreizackkranz schwebt um ihn
      for (int i = 0; i < 12; i++) {
         float an = i * 0.5236F + t * 1.3F;
         float fly = 0.0F;
         this.fling(i + 1060, 0, 0);
         float R = 3.3F + this.FX;
         float x = this.BX + cos(an) * R;
         float z = 24.4F + sin(an) * R * 0.5F;
         float yy = 4.1F + 1.1F * sin(an) + this.FY;
         float[] c = this.cam((i - 5.5F) * 0.8F, -1.6F, 1.4F);
         x += (c[0] - x) * fly;
         z += (c[2] - z) * fly;
         yy += (c[1] - yy) * fly;
         s.at(x, z);
         s.draw(this.m2, x, yy, z, yaw, -1.75F * Math.min(1.0F, fly * 4.0F), this.FR + 0.15F * sin(t * 3.0F + i), U * 0.85F * this.up, -1, -1.0F, 0);
         s.glow(x, yy + 1.4F * (1.0F - Math.min(1.0F, fly * 4.0F)), z, 0.6F, 0x50F0D8, 0.45F * this.up);
      }
      // Wirbelsäulen aus Wasser
      for (int c = -1; c <= 1; c += 2) {
         float x0 = c * 6.4F + 0.6F * sin(t * 0.9F + c);
         float z0 = 28.0F;
         float g = out((t - 0.9F) / 1.2F) * (1.0F - this.gone);
         s.at(x0, z0);
         for (int i = 0; i < 70; i++) {
            float f = i / 70.0F;
            if (f > g) {
               break;
            }
            float an = f * 22.0F - t * 7.0F * c;
            float rr = 0.5F + 1.9F * f * f;
            float w = 0.4F + 0.35F * f;
            s.cube(x0 + cos(an) * rr + 0.5F * sin(f * 5.0F + t * 2.0F), f * 8.5F, z0 + sin(an) * rr, w, 0.32F, w, 0.0F, -an, 0.2F, this.liquid(i), this.liquid(i), this.liquidCol(0.15F + 0.5F * rnd(i)), false);
         }
      }
      for (int i = 0; i < 7; i++) {
         if (this.leap(i, 1.8F + 0.15F * i, 5.3F, 3.2F, 2.0F)) {
            this.guardPose(this.m0, 1.0F, sin(t * 16.0F + i));
            s.at(this.LX, this.LZ);
            s.draw(this.m0, this.LX, this.LY - 0.4F, this.LZ, this.LYAW, this.LP, this.FR, U * 0.95F, -1, -1.0F, 0);
         }
      }
   }

   private void hydra(float attack) {
      Stage s = this.s;
      float t = this.T;
      Stage.Model m = this.m0;
      float cut = Math.min(1.0F, attack);
      m.rot("body", -0.1F, 0.15F * sin(t * 1.4F) - 0.5F * cut, 0.04F * sin(t * 2.0F));
      m.rot("head", 0.08F, 0.2F * sin(t * 1.1F), 0.1F * sin(t * 1.7F));
      m.rot("armR", 1.3F + 1.5F * cut + 0.2F * sin(t * 2.3F), 0.0F, 0.25F);
      m.rot("armL", 1.2F + 0.3F * sin(t * 1.9F), 0.0F, -0.35F);
      m.rot("legR", 0.2F * sin(t * 3.0F), 0.0F, 0.04F);
      m.rot("legL", -0.2F * sin(t * 3.0F), 0.0F, -0.04F);
      float live = this.up * (1.0F - this.gone) * (this.dead > 0.0F ? Math.max(0.0F, 1.0F - this.dead * 1.3F) : 1.0F);
      // Wassersäule, auf der er steht
      s.at(this.BX, this.BZ + 1.2F);
      for (int i = 0; i < 46 && live > 0.05F; i++) {
         float f = i / 46.0F;
         float an = f * 18.0F + t * 6.0F;
         float r = 1.5F - 0.5F * f;
         s.cube(this.BX + cos(an) * r, f * 1.1F * live, this.BZ + sin(an) * r, 0.7F, 0.28F, 0.5F, 0.0F, -an, 0.0F, this.liquid(i), this.liquid(i), this.liquidCol(0.2F + 0.5F * rnd(i)), false);
      }
      this.hero(m, this.BX, this.BY + 0.95F, this.BZ, this.look(this.BX, this.BZ) + 0.15F * this.side, 0.0F, 0.05F * sin(t * 1.5F), U * 2.1F, 6.5F);
      // nach dem zweiten Hieb taucht eine zweite Hydra auf
      float tw = this.hit(1) - 0.2F;
      if (tw > 0.0F) {
         float u = out(tw / 0.8F);
         s.at(2.9F, 25.0F);
         s.draw(m, 2.9F, -5.5F * (1.0F - u) - 0.2F - 6.0F * this.gone + 0.1F * sin(t * 2.4F), 25.0F, this.look(2.9F, 25.0F), 0.0F, 0.05F * sin(t * 1.9F), U * 1.8F, -1, -1.0F, 0);
         this.fountain(2.9F, 25.0F, tw, 2.6F, 36, 198);
      }
      // Wasserschlangen mit Hydraköpfen
      for (int i = 0; i < 7; i++) {
         float sd = i % 2 == 0 ? -1.0F : 1.0F;
         float bx = i == 6 ? 0.0F : sd * (3.3F + 0.9F * (i / 2));
         float bz = i == 6 ? 27.4F : 25.4F + 0.9F * (i / 2) * (i % 4 < 2 ? 1.0F : 0.4F);
         float g = out((t - 0.9F - i * 0.14F) / 0.9F) * live;
         this.fountain(bx, bz, t - 0.9F - i * 0.14F, 1.9F, 18, 240 + i);
         if (g < 0.05F) {
            continue;
         }
         float strike = i == 6 ? 0.0F : hump(this.atk(i % 3));
         float H = (3.9F + 1.3F * rnd(i + 5) + (i == 6 ? 2.6F : 0.0F)) * g;
         int n = 15;
         float lx = bx;
         float ly = -0.3F;
         float lz = bz;
         for (int j = 1; j <= n; j++) {
            float f = j / (float)n;
            float nx = bx - sd * 0.9F * f * f + 0.5F * sin(t * 2.2F + f * 4.0F + i * 2) * f;
            float ny = H * sin(f * (1.75F + 0.35F * strike)) - 0.3F - 1.1F * strike * f * f;
            float nz = bz - ((i == 6 ? 0.8F : 1.6F) + 2.8F * strike) * f * f + 0.25F * cos(t * 2.6F + f * 5.0F + i);
            s.at(bx, bz - f);
            this.seg(lx, ly, lz, nx, ny, nz, 0.78F - 0.3F * f, this.liquid(j), j % 4 == 0 ? this.liquidCol(0.65F) : this.liquidCol(0.18F), false);
            lx = nx;
            ly = ny;
            lz = nz;
         }
         s.at(lx, lz - 0.4F);
         s.draw(this.m1, lx, ly - 0.45F, lz - 0.25F, this.look(lx, lz) + 0.3F * sin(t * 1.8F + i), 0.25F * sin(t * 2.4F + i) - 0.5F * strike, 0.15F * sin(t * 2.0F + i), U * 2.2F * g, -1, -1.0F, 0);
         for (int j = 0; j < 4; j++) {
            float u = (t * 1.7F + j * 0.25F + i * 0.1F) % 1.0F;
            s.cube(lx + 0.4F * (rnd(i * 5 + j) - 0.5F), ly - 0.4F - u * u * ly, lz - 0.2F, 0.08F, 0.22F, 0.08F, 0.0F, 0.0F, 0.0F, this.a.white(), this.a.white(), this.liquidCol(0.6F), true);
         }
      }
      // Wasserklingen
      for (int k = 0; k < 3; k++) {
         float u = (this.atk(k) - 0.5F) / 0.5F;
         if (k < 2) {
            this.fountain(k == 0 ? -2.6F : 2.6F, 21.6F, this.hit(k) - 0.2F, 2.6F, 30, 199 + k);
         }
         if (u > 0.0F && u < 1.0F) {
            float z = this.BZ - 1.0F - 4.4F * u;
            s.at(this.BX, z);
            for (int i = 0; i < 20; i++) {
               float an = -0.1F + i * 0.17F;
               float r = 1.8F + 1.8F * u;
               float th = 0.6F * sin(i / 19.0F * Math.PI);
               s.quad(this.BX + cos(an) * r, 2.0F + sin(an) * r * 0.5F, z, this.BX + cos(an) * (r - th), 2.0F + sin(an) * (r - th) * 0.5F, z, this.BX + cos(an + 0.18F) * (r - th), 2.0F + sin(an + 0.18F) * (r - th) * 0.5F, z, this.BX + cos(an + 0.18F) * r, 2.0F + sin(an + 0.18F) * r * 0.5F, z, this.a.white(), Stage.col(i % 3 == 0 ? 0xFFFFFF : 0x50B0FF, 0.85F * (1.0F - u)), true);
            }
         }
      }
   }

   private void gatorPose(float q, float bite) {
      Stage.Model m = this.m0;
      m.rot("head", 1.2F - 0.25F * bite, 0.15F * sin(q * 0.5F), 0.0F);
      m.rot("jawT", 0.12F + 0.75F * bite, 0.0F, 0.0F);
      m.rot("jawB", -0.08F - 0.4F * bite, 0.0F, 0.0F);
      m.rot("armR", 0.9F + 0.6F * sin(q), 0.0F, 1.0F);
      m.rot("armL", 0.9F - 0.6F * sin(q), 0.0F, -1.0F);
      m.rot("legR", 0.5F * sin(q + 1.5F), 0.0F, 0.7F);
      m.rot("legL", -0.5F * sin(q + 1.5F), 0.0F, -0.7F);
      for (int i = 0; i < 6; i++) {
         m.rot("ta" + i, i == 0 ? -0.15F : 0.05F, 0.0F, 0.28F * sin(q * 0.8F - i * 0.7F));
      }
   }

   private void alligator(float attack) {
      Stage s = this.s;
      float t = this.T;
      float bite = Math.min(1.0F, attack * 1.5F);
      float idle = 0.35F + 0.35F * sin(t * 5.0F);
      this.gatorPose(t * 6.0F, Math.max(bite, 0.5F * idle));
      // Todesrolle bei jedem Angriff
      float roll = 0.1F * sin(t * 2.0F);
      for (int k = 0; k < 3; k++) {
         float u = this.atk(k);
         // misslungen: bleibt auf dem Rücken hängen und kippt zurück
         roll += k < this.hits ? 6.2832F * smooth(u / 0.55F) : 2.9F * smooth(u / 0.42F);
         for (int i = -1; i <= 1; i += 2) {
            this.fountain(i * 1.8F, 22.8F, this.hit(k), 3.2F, 34, 205 + k * 2 + i);
         }
      }
      // aufgebäumt, beim Angriff flach gestreckt und um die eigene Achse gedreht
      float rear = (0.62F + 0.12F * sin(t * 1.7F)) * (1.0F - bite) + 1.45F * bite;
      float k = U * 2.6F;
      float y = this.BY - 0.75F + 2.0F * bite;
      s.spin = roll;
      this.hero(this.m0, this.BX, y, this.BZ + 1.2F + 1.6F * bite, this.look(this.BX, this.BZ) + (0.3F * this.side + 0.35F) * (1.0F - bite), -rear, 0.0F, k, 6.0F);
      s.spin = 0.0F;

      if (bite > 0.05F) {
         this.fountain(this.BX + 1.6F, 23.4F, (t * 2.0F) % 1.0F * 0.8F, 1.9F, 20, (int)(t * 2.0F) + 3);
         this.fountain(this.BX - 1.6F, 23.4F, (t * 2.0F + 0.5F) % 1.0F * 0.8F, 1.9F, 20, (int)(t * 2.0F) + 9);
      }
      // Rudel kreist halb untergetaucht
      for (int i = 0; i < 8; i++) {
         float dir = i % 2 == 0 ? 1.0F : -1.0F;
         float an = i * 0.785F + 0.5F * t * dir;
         this.fling(i + 1100, 0, 0);
         float r = 4.9F + 0.9F * (i % 3) + this.FX;
         float x = cos(an) * r;
         float z = 24.6F + sin(an) * r * 0.75F;
         if (z < 21.0F && Math.abs(x) < 2.0F) {
            continue;
         }
         float yaw = (float)Math.atan2(sin(an) * dir, -cos(an) * 0.75F * dir);
         this.gatorPose(t * 8.0F + i, 0.5F + 0.5F * sin(t * 6.0F + i * 2));
         s.at(x, z);
         float g = U * 1.25F;
         s.draw(this.m0, x - sin(yaw) * -1.2F, -0.05F + 0.12F * sin(t * 3.0F + i) + this.FY - 1.2F * (1.0F - c01(t)), z + cos(yaw) * 1.2F, yaw, -1.5F, this.FR, g, i % 3 == 0 ? 0xFFD8E0B0 : -1, -1.0F, 0);
      }
      for (int i = 0; i < 5; i++) {
         if (this.leap(i, 2.1F + 0.2F * i, 6.0F, 4.2F, 1.8F)) {
            this.gatorPose(t * 10.0F + i, 0.8F);
            s.at(this.LX, this.LZ);
            s.spin = t * 6.0F;
            s.draw(this.m0, this.LX, this.LY, this.LZ, this.LYAW, this.LP - 1.5708F, this.FR, U * 1.1F, -1, -1.0F, 0);
            s.spin = 0.0F;
         }
      }
      this.swarm2(10);
   }

   /** Vögel bzw. Libellen über dem Sumpf. */
   private void swarm2(int n) {
      int[] w = this.a.white();
      for (int i = 0; i < n; i++) {
         float an = i * 0.9F + this.T * (1.4F + rnd(i));
         float x = cos(an) * (3.4F + 2.0F * rnd(i + 2));
         float z = 25.0F + sin(an * 1.3F) * 3.5F;
         float y = 1.4F + 2.4F * rnd(i + 4) + 0.3F * sin(this.T * 6.0F + i);
         float f = 0.18F + 0.12F * sin(this.T * 45.0F + i);
         this.s.at(x, z);
         this.s.cube(x, y, z, 0.07F, 0.07F, 0.42F, 0.0F, -an, 0.0F, w, w, 0xFF40D0C0, true);
         this.s.quad(x - 0.3F, y + f, z, x - 0.3F, y + f, z - 0.12F, x, y, z - 0.12F, x, y, z, w, 0x90E8FFFF, true);
         this.s.quad(x, y, z, x, y, z - 0.12F, x + 0.3F, y + f, z - 0.12F, x + 0.3F, y + f, z, w, 0x90E8FFFF, true);
      }
   }

   private void tiki(float attack) {
      Stage s = this.s;
      float t = this.T;
      Stage.Model[] hd = {this.m0, this.m1, this.m2, this.m3};
      float live = this.dead > 0.0F ? 0.0F : 1.0F;
      float beat = Math.abs(sin(t * 5.0F));
      int[] log = this.a.block("stripped_jungle_log");
      int[] gold = this.a.block("gold_block");
      float k = U * 3.05F;
      // Totem aus vier Masken: die oberste schaut dich an, die drei darunter stehen verkehrt herum und drehen sich je Versuch um
      for (int i = 0; i < 4; i++) {
         float y = this.BY - 0.25F + i * 1.46F + 0.16F * beat * i * 0.4F + 0.25F * Math.max(0.0F, sin(t * 5.0F - i * 0.9F)) * (0.4F + this.charge);
         boolean on = i == 3 || this.hit(i) >= 0.0F;
         float spin = i == 3 ? 0.0F : 3.1416F;
         if (i < 3 && i <= this.hits && t >= ATK[i]) {
            float p = smooth((t - ATK[i]) / (ATT[i] - ATK[i]));
            float e = t - ATT[i];
            if (i < this.hits) {
               // dreht wie eine Walze, schießt über das Ziel und federt zurück
               spin = 9.4248F * (1.0F - p) - (e > 0.0F ? 0.35F * hump(e / 0.35F) : 0.0F);
            } else {
               // bleibt seitlich hängen und ruckelt
               spin = 3.1416F - 1.5708F * p + (e > 0.0F ? 0.16F * sin(t * 33.0F) * c01(1.0F - e * 1.6F) : 0.0F);
            }
         }
         float x = this.BX * (0.6F + 0.2F * i) + 0.12F * sin(t * 2.4F + i);
         if (on && this.up > 0.9F) {
            float e = i == 3 ? 1.0F : this.hit(i);
            s.light(x, y + 0.8F, this.BZ - 2.6F, 0xFFC050, (0.9F + 2.5F * c01(1.0F - e * 1.5F)) * (1.0F - this.gone), 2.2F);
         }
         this.hero(this.m0, x, y, this.BZ - 0.01F * i, this.look(x, this.BZ) + spin, 0.0F, 0.07F * sin(t * 3.0F + i * 1.3F), k * (i == 3 ? 1.12F : 1.0F), 7.5F);
         if (live > 0.0F && this.up > 0.05F) {
            s.at(x, this.BZ + 0.02F);
            float yy = y - 7.5F * (1.0F - this.up);
            for (int d = -1; d <= 1; d += 2) {
               // Ohrenflügel
               float w = 0.6F + 0.12F * sin(t * 6.0F + i);
               s.cube(x + d * (1.06F + 0.1F * beat), yy + 0.85F, this.BZ + 0.1F, 0.8F, 1.0F * w + 0.2F, 0.3F, 0.0F, 0.0F, d * (0.35F + 0.25F * sin(t * 5.0F + i)), log, log, -1, false);
               s.cube(x + d * (1.4F + 0.1F * beat), yy + 1.2F, this.BZ + 0.05F, 0.25F, 0.5F, 0.35F, 0.0F, 0.0F, d * 0.5F, gold, gold, -1, true);
            }
         }
      }
      if (live > 0.0F && this.up > 0.5F) {
         float top = this.BY + 6.0F - 7.5F * (1.0F - this.up);
         s.at(this.BX * 1.2F, this.BZ);
         this.fire(this.BX * 1.2F, top - 0.1F, this.BZ, 2.2F, 1.9F + 0.8F * attack, false, 1.0F - this.gone);
         // Jackpot: Feuerringe aus der Krone
         float won = this.hit(2);
         for (int i = 0; i < 20 && won >= 0.0F; i++) {
            float e = won / 0.9F - (int)(won / 0.9F);
            float an = i * 0.314F;
            float x = this.BX * 1.2F + cos(an) * (1.0F + 5.0F * e);
            float z = this.BZ + sin(an) * (1.0F + 5.0F * e) * 0.8F;
            s.at(x, z);
            this.fire(x, top - 0.4F - 1.6F * e, z, 0.9F, 1.2F, false, 1.0F - e);
         }
         s.at(this.BX * 1.2F, this.BZ);
         // Federn
         int[] fc = {0xFFE03030, 0xFF30C040, 0xFF3060E0, 0xFFF0C020, 0xFFE050C0};
         for (int i = 0; i < 9; i++) {
            float an = (i - 4) * 0.3F + 0.06F * sin(t * 5.0F + i);
            float x = this.BX * 1.2F;
            this.seg(x + sin(an) * 0.8F, top - 0.7F, this.BZ + 0.45F, x + sin(an) * 2.3F, top - 0.6F + cos(an) * 1.5F, this.BZ + 0.6F, 0.28F, this.a.block("white_wool"), fc[i % 5], false);
         }
      }
      // Masken tanzen im Kreis
      for (int i = 0; i < 12; i++) {
         float an = i * 0.5236F + t * 1.1F;
         this.fling(i + 1200, 0, 0);
         float r = 4.9F + this.FX;
         float x = cos(an) * r;
         float z = 24.4F + sin(an) * r * 0.85F;
         float y = 1.5F + 1.2F * Math.abs(sin(t * 3.0F + i * 1.57F)) + this.FY;
         if (z < 24.4F && Math.abs(x) < 2.6F) {
            x = x < 0.0F ? -2.6F : 2.6F;
         }
         float pop = out((t - 0.9F - 0.08F * i) / 0.4F);
         s.at(x, z);
         s.draw(hd[i % 4], x, y, z, this.look(x, z) + 0.5F * sin(t * 4.0F + i), 0.0F, this.FR + 0.35F * sin(t * 4.0F + i), U * 1.45F * pop, -1, -1.0F, 0);
         s.glow(x, y + 0.3F, z + 0.2F, 0.9F, i % 2 == 0 ? 0xFFB030 : 0x50FF80, 0.3F * pop);
      }
      // Fackelring
      for (int i = 0; i < 12; i++) {
         float an = i * 0.5236F + 0.26F;
         float x = cos(an) * 5.5F;
         float z = 24.8F + sin(an) * 4.6F;
         if (z < 21.4F) {
            x = x < 0.0F ? -4.2F - 0.4F * i % 1.0F : 4.2F;
         }
         float u = out((t - 0.5F - 0.06F * i) / 0.5F);
         s.at(x, z);
         s.draw(this.m4, x, -2.2F * (1.0F - u), z, i, 0.0F, 0.03F * sin(t * 2.0F + i), U * 1.05F, -1, -1.0F, 0);
         this.fire(x, 1.95F - 2.2F * (1.0F - u), z, 0.8F, 1.1F + 0.6F * attack + 0.3F * beat, i % 3 == 0, u);
         if (i % 3 == 1) {
            s.light(x, 2.2F, z, 0xFF9030, 0.7F, 2.5F);
         }
      }
   }

   // ---------------------------------------------------------------- Titanoboa: acht Schüsse durchs Zielfernrohr

   /** Für das Overlay: 0 = weit, 1 = voll im Zielfernrohr. */
   float scope;

   private static float bx(float p, float t) {
      return 0.8F * sin(p * 1.1F + t * 1.1F);
   }

   private static float bz(float p) {
      return 24.0F - p * 3.1F;
   }

   /** hit[j]: Trefferzeit von Teil j (0 = Kopf, 7 = Schwanz) oder -1; missAt: Fehlschuss oder -1. */
   void buildBoa(long ms, long[] hit, long scopeAt, long lastShot, long missAt, int missPart, int w, int h) {
      Stage s = this.s;
      float t = this.T = ms / 1000.0F;
      float last = lastShot / 1000.0F;
      this.boa = true;
      this.hits = 0;
      this.miss = missAt < 0L ? 99.0F : missAt / 1000.0F;
      this.up = out((t - 0.15F) / 0.6F);
      this.hurt = 0.0F;
      this.dead = hit[0] >= 0L && ms > hit[0] ? t - hit[0] / 1000.0F : 0.0F;
      this.prime = this.dead > 0.0F ? 1.0F : 0.0F;
      this.gone = smooth((t - this.miss - 0.3F) / 0.9F);
      this.charge = c01(t / 6.0F);
      s.begin();
      s.alpha = this.fade;
      // Kamera: erst nah am Kopf, dann weit zurück und durchs Zielfernrohr, zum Schluss rast sie nach vorn
      float far = smooth((t - scopeAt / 1000.0F + 0.2F) / 0.35F);
      float back = smooth((t - last - 0.25F) / 0.45F);
      this.scope = smooth((t - scopeAt / 1000.0F) / 0.3F) * (1.0F - smooth((t - last - 0.2F) / 0.25F));
      float aim = 7.0F;
      for (int j = 7; j > 0; j--) {
         if (hit[j] >= 0L && (j - 1 == missPart || hit[j - 1] >= 0L)) {
            float next = (j - 1 == missPart ? missAt : hit[j - 1]) / 1000.0F;
            float e = hit[j] / 1000.0F;
            aim -= smooth((t - e - 0.12F) / Math.max(0.18F, Math.min(0.5F, (next - e) * 0.5F)));
            this.hurt = Math.max(this.hurt, t >= e ? 1.0F - (t - e) * 3.0F : 0.0F);
         }
      }
      s.cosY = 1.0F;
      s.sinY = 0.0F;
      s.camZ = 14.0F - 20.0F * far * (1.0F - back) + 1.5F * back;
      s.camX = 0.0F;
      s.camY = 2.3F + 1.3F * far * (1.0F - back) + 0.1F * sin(t * 1.5F);
      int lo = (int)aim;
      float q = aim - lo;
      float ax = bx(lo, t) * (1.0F - q) + bx(Math.min(7, lo + 1), t) * q;
      float ay = (lo == 0 ? 4.5F : 0.75F) * (1.0F - q) + 0.75F * q;
      float az = bz(aim) - (lo == 0 ? 1.4F * (1.0F - q) : 0.0F);
      float d = az - s.camZ;
      float zoom = h * 0.47F * d / (aim < 1.0F ? 3.4F - 0.9F * aim : 2.5F);
      float wide = h * 0.95F;
      s.fS = wide + (zoom - wide) * this.scope;
      float sx = h * 0.012F * sin(t * 1.9F);
      float sy = h * 0.012F * cos(t * 2.3F);
      for (int j = 0; j < 8; j++) {
         float e = hit[j] < 0L ? -1.0F : t - hit[j] / 1000.0F;
         if (e >= 0.0F && e < 0.25F) {
            sy += h * 0.05F * (1.0F - e * 4.0F);
         }
      }
      float k = this.dead > 0.0F ? 2.0F * Math.max(0.0F, 1.0F - this.dead * 1.2F) : 0.0F;
      s.cxS = w / 2.0F - s.fS * (ax - s.camX) / d * this.scope + sx * this.scope + h * 0.011F * k * sin(t * 71.0F);
      float look = h * 0.46F + 0.9F * s.fS / 10.0F * (1.0F - this.scope);
      s.horS = look + (h / 2.0F + s.fS * (ay - s.camY) / d - look) * this.scope + sy * this.scope + h * 0.011F * k * sin(t * 59.0F);
      this.horizon = Math.max(0.0F, Math.min(1.0F, s.horS / h));
      for (int i = 0; i < 8; i++) {
         this.ring[i] = -1.0F;
      }
      this.ring[0] = t - 0.1F;
      this.ring[7] = this.dead > 0.0F ? this.dead : -1.0F;
      s.rimC = 0xFFFFE080;
      s.rim = 0.45F;
      s.light(0.0F, 6.0F, 20.0F, this.mood.glow, 1.5F, 6.0F);
      s.light(0.0F, 3.0F, 8.0F, 0xFFF0B0, 1.0F, 7.0F);
      s.light(0.0F, 2.5F, 22.0F, 0xFFC860, this.dead > 0.0F ? 5.0F * Math.max(0.0F, 1.0F - this.dead) : 0.0F, 10.0F);
      this.BX = 0.0F;
      this.BZ = 24.0F;
      this.BY = 0.0F;
      this.BP = 0.0F;
      this.sky();
      this.surface();
      this.scenery();
      this.river();
      this.weather();
      if (this.scope < 0.6F) {
         this.boat();
      }
      this.fountain(0.0F, 23.0F, t - 0.12F, 3.4F, 70, 3);

      int[] scale = this.a.tex("skynet:textures/item/snake_skin.png", 16, 0xFF507030);
      int[] belly = this.a.tex("skynet:textures/item/snake_belly.png", 16, 0xFFB0A860);
      int[] ridge = this.a.block("green_terracotta");
      float dodge = t > this.miss ? smooth((t - this.miss) / 0.2F) : 0.0F;
      // Körper: ein Buckel je Teil
      int n = 10;
      float px = 0.0F;
      float py = 0.0F;
      float pz = 0.0F;
      for (int i = 0; i <= 70; i++) {
         float p = 0.5F + i / (float)n;
         int j = Math.min(7, (int)(p + 0.5F));
         float rise = out((t - 0.25F - j * 0.05F) / 0.5F);
         float y = -0.1F + 1.05F * cos(p * 6.2832F) + 0.12F * sin(t * 3.0F - p * 3.0F) - 4.0F * (1.0F - rise) - 4.5F * this.gone;
         float x = bx(p, t) + 1.6F * dodge * sin(j * 1.9F + 1.0F) * (1.0F - 0.3F * this.gone);
         float z = bz(p);
         if (i > 0 && s.depth(x, z) > 1.5F && !(hit[j] >= 0L && ms >= hit[j])) {
            float r = 1.55F - 0.12F * p;
            s.at(x, z);
            int stripe = i % 5 < 2 ? 0xFFB8C890 : 0xFFFFFFFF;
            this.seg(px, py, pz, x, y, z, r, scale, stripe, false);
            this.seg(px, py - 0.16F * r, pz, x, y - 0.16F * r, z, r * 0.84F, belly, -1, false);
            if (y > 0.2F) {
               s.cube(x, y + r * 0.55F, z, 0.16F, 0.4F, 0.34F, 0.0F, 0.0F, 0.0F, ridge, ridge, -1, false);
            }
         }
         px = x;
         py = y;
         pz = z;
      }
      // getroffene Teile zerplatzen
      for (int j = 1; j < 8; j++) {
         float e = hit[j] < 0L ? -1.0F : t - hit[j] / 1000.0F;
         if (e < 0.0F || e > 1.6F) {
            continue;
         }
         float x = bx(j, hit[j] / 1000.0F);
         float z = bz(j);
         s.at(x, z);
         s.glow(x, 0.9F, z - 0.8F, 1.2F + 4.0F * e, 0xFFD080, 1.0F - e * 3.0F);
         for (int i = 0; i < 34; i++) {
            int c = j * 90 + i * 5 + 2600;
            float an = rnd(c) * 6.283F;
            float v = 0.6F + 2.6F * rnd(c + 1);
            float y = 0.8F + (2.5F + 4.5F * rnd(c + 2)) * e - 7.0F * e * e;
            float r = 0.18F + 0.34F * rnd(c + 3);
            if (y > -0.2F) {
               s.cube(x + cos(an) * v * e, y, z + sin(an) * v * e * 0.6F, r, r, r, e * 9.0F, e * 7.0F + i, i, i % 3 == 0 ? belly : scale, i % 3 == 0 ? belly : scale, i % 4 == 0 ? 0xFFFF7060 : -1, false);
            }
         }
         this.fountain(x, z, e, 2.4F, 26, 400 + j);
      }
      if (t > this.miss) {
         float x = bx(missPart, this.miss) - 1.3F;
         this.fountain(x, bz(missPart) - 0.8F, t - this.miss, 1.8F, 30, 440);
      }
      // Hals und Kopf, hoch aufgerichtet, Blick zurück zum Schützen
      float hx = bx(0.0F, t) + 1.7F * dodge;
      float hy = 3.1F + 0.2F * sin(t * 2.2F) - 8.0F * this.gone - 5.0F * (1.0F - out((t - 0.15F) / 0.55F));
      float hz = 22.6F;
      if (this.dead <= 0.0F) {
         float lx = bx(0.5F, t);
         float ly = -1.5F;
         float lz = bz(0.5F) + 0.4F;
         for (int i = 1; i <= 14; i++) {
            float f = i / 14.0F;
            float x = bx(0.5F, t) * (1.0F - f) + hx * f + 0.5F * sin(f * 4.0F + t * 2.0F) * (1.0F - f);
            float y = -1.5F + (hy + 2.2F) * sin(f * 1.45F);
            float z = bz(0.5F) + 0.4F + 1.8F * sin(f * 3.1F) - (bz(0.5F) + 0.4F - hz - 0.5F) * f;
            s.at(0.0F, 24.5F - f);
            this.seg(lx, ly, lz, x, y, z, 1.45F, scale, i % 5 < 2 ? 0xFFB8C890 : -1, false);
            this.seg(lx, ly, lz - 0.2F, x, y, z - 0.2F, 1.2F, belly, -1, false);
            lx = x;
            ly = y;
            lz = z;
         }
      }
      this.m0.rot("head", 0.12F * sin(t * 2.3F), 0.1F * sin(t * 1.4F), 0.06F * sin(t * 1.9F));
      this.hero(this.m0, hx, hy - 0.3F, hz, face(hx, hz, 0.0F, s.camZ), 0.0F, 0.0F, U * 5.6F, 0.0F);
      this.eyes(this.m0, "head", 1.6F, 3.6F, -4.6F, 0.5F, 0xFFD020, 0.9F);
      float tongue = Math.max(0.0F, sin(t * 7.0F)) * (this.dead > 0.0F ? 0.0F : 1.0F - this.gone);
      if (tongue > 0.05F) {
         s.key(s.depth(hx, hz) - 1.5F);
         int[] red = this.a.white();
         this.seg(hx, hy + 0.35F, hz - 1.4F, hx, hy + 0.15F, hz - 1.4F - 1.1F * tongue, 0.14F, red, 0xFFE02040, false);
         this.seg(hx, hy + 0.15F, hz - 1.4F - 1.1F * tongue, hx - 0.25F, hy + 0.25F, hz - 1.7F - 1.3F * tongue, 0.08F, red, 0xFFE02040, false);
         this.seg(hx, hy + 0.15F, hz - 1.4F - 1.1F * tongue, hx + 0.25F, hy + 0.25F, hz - 1.7F - 1.3F * tongue, 0.08F, red, 0xFFE02040, false);
      }
      this.swarm2(10);
      this.finale();
      this.flash = 0.0F;
      this.flashRgb = 0xFFFFFF;
      for (int j = 0; j < 8; j++) {
         float e = hit[j] < 0L ? -1.0F : t - hit[j] / 1000.0F;
         if (e >= 0.0F) {
            this.flash = Math.max(this.flash, j == 0 ? 0.95F - e * 3.0F : 0.3F - e * 3.0F);
         }
      }
   }

   /** Mehr Ufer zwischen Schütze und Boa. */
   private void river() {
      Stage s = this.s;
      for (int i = 0; i < 20; i++) {
         float sd = i % 2 == 0 ? -1.0F : 1.0F;
         float z = -2.0F + 1.15F * i;
         if (s.depth(0.0F, z) < 2.5F) {
            continue;
         }
         float x = sd * (6.2F + 3.0F * rnd(i + 2800));
         Stage.Model m = this.props[(int)(rnd(i + 2820) * 97.0F) % this.props.length];
         float w = 3.2F + 2.0F * rnd(i + 2840);
         s.at(x, z + 0.2F);
         s.cube(x, 0.05F, z, w, 0.75F, w * 0.85F, 0.0F, 0.3F * i, 0.0F, this.isle, this.isle, -1, false);
         s.at(x, z);
         s.draw(m, x, 0.4F, z, i * 1.7F, 0.0F, 0.02F * sin(this.T * 1.4F + i), U * (0.8F + 0.5F * rnd(i + 2860)), -1, -1.0F, 0);
      }
   }
}
