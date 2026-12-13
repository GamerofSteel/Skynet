package net.skynet.fishing;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.skynet.common.mesh.McModel;
import net.skynet.common.mesh.Mesh;
import net.skynet.common.mesh.Raster;
import net.skynet.common.mesh.Tex;

/**
 * Vollbild-3D-Szenen für alle Sea Creatures außer der Titanoboa (die hat {@link BoaScene}).
 * Looks wie bei Hypixel: Vanilla-Modelle (Thunder = Elder Guardian, Jawbus = Iron Golem, Plhlegblast = Squid,
 * Reindrake = Ender Dragon, Loch Emperor = Guardian + Skelett, Water Hydra = Zombie) bzw. Spieler-NPCs mit den
 * Original-Skins, Helm-Köpfe für Armor-Stand-Kreaturen. Jede Kreatur hat ihre Umgebung (Crimson-Isle-Lava, Spooky,
 * Jerry's Workshop, Ozean, Bayou, Marsch, Hub).
 * Ablauf: Auftauchen, eigene Angriffe, drei Treffer-Versuche (der letzte langsam). Treffer = rot + Rückstoß,
 * Fehlschuss = sie weicht aus und flieht („MISS“). Drei Treffer = Minecraft-Tod + Haupt-Drop.
 * Reines Java (Mesh/Raster): offline als Bild prüfbar.
 */
final class MobScene {
   // ---------------------------------------------------------------- Ablauf

   /** Einschlagzeit der drei Versuche (ms), Flugzeit des Schusses (der letzte in Zeitlupe). */
   static final long[] ATT = {2000L, 3300L, 4900L};
   static final long[] FLY = {240L, 280L, 780L};
   /** Eigene Angriffe der Kreatur zwischen den Versuchen. */
   static final long[] ATK = {1300L, 2600L, 4000L};
   static final long ATK_LEN = 900L;

   static int hits(int level) {
      return Math.max(0, Math.min(3, level));
   }

   /** Fehlschuss-Zeit oder -1 (alle drei getroffen). */
   static long missAt(int level) {
      return level >= 3 ? -1L : ATT[hits(level)];
   }

   /** Ende der Szene (Tod bzw. Flucht vorbei). */
   static long endAt(int level) {
      return level >= 3 ? ATT[2] + 1800L : ATT[hits(level)] + 1900L;
   }

   static long finaleAt(String mob) {
      return mob.equals("Great White Shark") ? ATT[2] + 350L + (long)(0.92 * JUMP_MS) : dieAt() + 300L;
   }

   static String finaleText(String mob) {
      return switch (mob) {
         case "Great White Shark" -> "§c§lCHOMP!";
         default -> "§6§l✦ " + mob + " ✦";
      };
   }

   static long dieAt() {
      return ATT[2] + 60L;
   }

   static boolean covers(String mob) {
      return spec(mob) != null;
   }

   // ---------------------------------------------------------------- Ein-/Ausgabe

   static final class In {
      long t;
      long seed;
      int sw;
      int sh;
      int alpha = 255;
      String mob;
      int level;
   }

   static final class Frame {
      List<Raster.Op> ops;
      double flash;
      int flashRgb = 0xFFFFFF;
      int sky0, sky1, fog;
      /** Bildschirm-Punkt des Ziels (für Schadenszahlen), 0–1 */
      double sx = 0.5, sy = 0.45;
   }

   // ---------------------------------------------------------------- Kreaturen

   static final int LAVA = 0, OCEAN = 1, SPOOKY = 2, WINTER = 3, MARSH = 4, BAYOU = 5, HUB = 6, TROPIC = 7, POND = 8;
   static final int SINK = 0, FLYAWAY = 1, VANISH = 2;

   /** Umgebung, Abstand, Kamerahöhe, Blickhöhe, Sichtfeld, Flucht-Art, Name, Level, Leben (wie das Hypixel-Namensschild). */
   record Spec(int env, double dist, double camY, double lookY, double fov, int esc, String name, String lv, String hp) {
   }

   static Spec spec(String mob) {
      if (mob == null) {
         return null;
      }
      return switch (mob) {
         case "Thunder" -> new Spec(LAVA, 8.0, 2.3, 1.7, 54, SINK, "Thunder", "400", "35M");
         case "Lord Jawbus" -> new Spec(LAVA, 9.0, 2.4, 3.0, 58, SINK, "Lord Jawbus", "600", "100M");
         case "Plhlegblast" -> new Spec(LAVA, 9.0, 2.4, 2.6, 58, SINK, "Plhlegblast", "300", "500M");
         case "Ragnarok" -> new Spec(LAVA, 7.0, 2.2, 1.8, 54, VANISH, "Ragnarok", "666", "200M");
         case "Fiery Scuttler" -> new Spec(LAVA, 5.4, 1.7, 1.2, 50, SINK, "Fiery Scuttler", "250", "15M");
         case "Grim Reaper" -> new Spec(SPOOKY, 4.6, 1.7, 1.35, 50, VANISH, "Grim Reaper", "190", "3M");
         case "Phantom Fisher" -> new Spec(SPOOKY, 4.6, 1.7, 1.35, 50, VANISH, "Phantom Fisher", "160", "1M");
         case "Yeti" -> new Spec(WINTER, 5.0, 1.8, 1.5, 50, SINK, "Yeti", "175", "2M");
         case "Reindrake" -> new Spec(WINTER, 14.0, 2.2, 5.0, 62, FLYAWAY, "Reindrake", "100", "2.5M");
         case "Great White Shark" -> new Spec(POND, 6.6, 1.95, 0.0, 62, SINK, "Great White Shark", "180", "1.5M");
         case "Blue Ringed Octopus" -> new Spec(TROPIC, 4.0, 1.5, 0.7, 48, SINK, "Blue Ringed Octopus", "220", "9M");
         case "Sea Emperor" -> new Spec(MARSH, 6.0, 2.0, 1.8, 52, SINK, "The Loch Emperor", "150", "800k");
         case "Water Hydra" -> new Spec(HUB, 5.0, 1.8, 1.4, 52, SINK, "Water Hydra", "100", "500k");
         case "Alligator" -> new Spec(BAYOU, 5.0, 2.1, 1.0, 52, SINK, "Alligator", "240", "8M");
         case "Wiki Tiki" -> new Spec(BAYOU, 5.4, 2.2, 1.9, 52, SINK, "Wiki Tiki", "260", "30M");
         default -> null;
      };
   }

   // ---------------------------------------------------------------- Texturen

   static Tex ent(String p, int w, int h) {
      return new Tex("minecraft:textures/entity/" + p + ".png", w, h);
   }

   static Tex part(String p, int w, int h) {
      return new Tex("minecraft:textures/particle/" + p + ".png", w, h);
   }

   static Tex item(String p) {
      return new Tex("minecraft:textures/item/" + p + ".png", 16, 16);
   }

   static final Tex ELDER = ent("guardian/guardian_elder", 64, 64), GUARD = ent("guardian/guardian", 64, 64), BEAM = ent("guardian/guardian_beam", 32, 32),
      GOLEM = ent("iron_golem/iron_golem", 128, 128), CRACK1 = ent("iron_golem/iron_golem_crackiness_medium", 128, 128),
      CRACK2 = ent("iron_golem/iron_golem_crackiness_high", 128, 128), SQUID = ent("squid/squid", 64, 32), HORSE = ent("horse/horse_skeleton", 64, 64),
      DRAGON = ent("enderdragon/dragon", 256, 256), DRAGON_EYES = ent("enderdragon/dragon_eyes", 256, 256), SKELETON = ent("skeleton/skeleton", 64, 32),
      ZOMBIE = ent("zombie/zombie", 64, 64), LEATHER = ent("equipment/humanoid/leather", 64, 32), LEATHER_L = ent("equipment/humanoid_leggings/leather", 64, 32),
      FIREBALL = ent("enderdragon/dragon_fireball", 16, 16), HOOK = ent("fishing/fishing_hook", 8, 8), ARROW = ent("projectiles/arrow", 32, 32);
   static final Tex REAPER = Tex.head("grim_reaper"), PHANTOM = Tex.head("phantom_fisher"), YETI = Tex.head("yeti"), SHARK = Tex.head("great_white_shark"),
      GATOR = Tex.head("alligator"), RAGNAROK = Tex.head("ragnarok"), EMPEROR = Tex.head("the_loch_emperor"), HYDRA = Tex.head("water_hydra"),
      SCUTTLER = Tex.head("fiery_scuttler"), OCTO = Tex.head("blue_ringed_octopus"), TIKI = Tex.head("tiki_mask");
   static final Tex HOE = item("iron_hoe"), ROD = item("fishing_rod"), BOW = item("bow_pulling_2"), SWORD = item("diamond_sword"), FIRE_CHARGE = item("fire_charge");
   static final Tex FLAME = part("flame", 8, 8), LAVA_P = part("lava", 8, 8), CRIT = part("critical_hit", 8, 8), ENCH = part("enchanted_hit", 8, 8),
      GLINT = part("glint", 8, 8), GLOW = part("glow", 8, 8), BUBBLE = part("bubble", 8, 8), FLASH = part("flash", 32, 32), DAMAGE = part("damage", 8, 8),
      HEART = part("heart", 8, 8), NOTE = part("note", 8, 8);
   static final Tex[] SMOKE = new Tex[12], GENERIC = new Tex[8], SOUL = new Tex[11], SWEEP = new Tex[8], GLITTER = new Tex[8];
   static final Tex LAVA_T = Tex.anim("lava_still", 20), WATER = Tex.anim("water_still", 32), MAGMA = Tex.anim("magma", 3),
      BASALT = Tex.block("basalt_side"), BASALT_TOP = Tex.block("basalt_top"), BLACKSTONE = Tex.block("blackstone"), NETHERRACK = Tex.block("netherrack"),
      NBRICK = Tex.block("nether_bricks"), NYLIUM = Tex.block("crimson_nylium"), NYLIUM_SIDE = Tex.block("crimson_nylium_side"),
      CSTEM = Tex.anim("crimson_stem", 5), WART = Tex.block("nether_wart_block"), SHROOM = Tex.block("shroomlight"), FUNGUS = Tex.block("crimson_fungus"),
      TERRACOTTA = Tex.block("orange_terracotta"), OBSIDIAN = Tex.block("obsidian"),
      SAND = Tex.block("sand"), GRASS_TOP = Tex.block("grass_block_top"), GRASS_SIDE = Tex.block("grass_block_side"), DIRT = Tex.block("dirt"),
      OAK_LOG = Tex.block("oak_log"), OAK_TOP = Tex.block("oak_log_top"), OAK_LEAF = Tex.block("oak_leaves"), DOAK_LOG = Tex.block("dark_oak_log"),
      SPRUCE_LOG = Tex.block("spruce_log"), SPRUCE_LEAF = Tex.block("spruce_leaves"), SNOW = Tex.block("snow"), ICE = Tex.block("ice"),
      PACKED = Tex.block("packed_ice"), PUMPKIN = Tex.block("pumpkin_side"), PUMPKIN_TOP = Tex.block("pumpkin_top"), JACK = Tex.block("jack_o_lantern"),
      STONE_BRICKS = Tex.block("mossy_stone_bricks"), COBWEB = Tex.block("cobweb"), DEAD_BUSH = Tex.block("dead_bush"), SGRASS = Tex.block("short_grass"),
      POPPY = Tex.block("poppy"), DANDELION = Tex.block("dandelion"), LILY = Tex.block("lily_pad"), RED_WOOL = Tex.block("red_wool"),
      LIME_WOOL = Tex.block("lime_wool"), GOLD = Tex.block("gold_block"), PLANKS = Tex.block("oak_planks"),
      TUBE = Tex.block("tube_coral_block"), FIRE_CORAL = Tex.block("fire_coral_block"), HORN = Tex.block("horn_coral_block"), SEAGRASS = Tex.block("seagrass"),
      MOON = new Tex("minecraft:textures/environment/celestial/moon/full_moon.png", 32, 32);

   static {
      for (int i = 0; i < 12; i++) {
         SMOKE[i] = part("big_smoke_" + i, 16, 16);
      }
      for (int i = 0; i < 8; i++) {
         GENERIC[i] = part("generic_" + i, 8, 8);
         SWEEP[i] = part("sweep_" + i, 32, 32);
         GLITTER[i] = part("glitter_" + i, 8, 8);
      }
      for (int i = 0; i < 11; i++) {
         SOUL[i] = part("soul_" + i, 16, 16);
      }
   }

   static McModel model(String n) {
      return McModel.get(n);
   }

   // ---------------------------------------------------------------- Kontext eines Frames

   static final class C {
      long t;
      double ts;
      int level;
      long seed;
      String mob;
      Spec s;
      Mesh m;
      Frame fr;
      int hits;
      long miss;
      /** Rot (Treffer), Tod (0–1, Minecraft-Kippen), weg (nach dem Tod), Flucht 0–1, Sichtbarkeit */
      double hurt, die, esc, fade = 1;
      boolean gone;
      /** Ausweichen (x) und Rückstoß (z) */
      double ox, oz;
      /** Trefferpunkt in der Welt */
      double tx, ty = 1, tz;
      double shake;
      /** Blickpunkt-Versatz nach oben (fliegende Kreaturen) */
      double lookUp;
      double camX, camY, camZ;
      int side;
      /** Bestiarium: nur das Modell, keine Angriffe */
      boolean show;

      /** Fortschritt 0–1 eines Abschnitts. */
      double ph(double from, double len) {
         return Math.max(0.0, Math.min(1.0, (t - from) / len));
      }

      /** Angriff k: Fortschritt 0–1 oder -1, wenn er gerade nicht läuft (nach Flucht/Tod keine Angriffe). */
      double atk(int k) {
         long a = ATK[k];
         if (miss >= 0 && t > miss) {
            return -1.0;
         }
         if (show || t < a || t > a + ATK_LEN || (miss >= 0 && a > miss) || (level >= 3 && a > dieAt())) {
            return -1.0;
         }
         return (t - a) / (double)ATK_LEN;
      }

      boolean active() {
         return die <= 0 && esc <= 0;
      }
   }

   /** Boden-Schnitt an der Flüssigkeitsoberfläche (halb eingetaucht), nicht im Bestiarium und nicht beim Sterben. */
   static double clip(C c) {
      return c.show || c.die > 0 ? Double.NaN : 0.02;
   }

   static double smooth(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return t * t * (3 - 2 * t);
   }

   static double ease(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return 1.0 - Math.pow(1.0 - t, 3.0);
   }

   static double hump(double t) {
      return t <= 0 || t >= 1 ? 0 : Math.sin(t * Math.PI);
   }

   static int hash(int x, int z) {
      int h = x * 374761393 + z * 668265263;
      h = (h ^ (h >>> 13)) * 1274126177;
      return h ^ (h >>> 16);
   }

   static double rnd(int x, int z) {
      return (hash(x, z) & 0xFFFF) / 65535.0;
   }

   // ---------------------------------------------------------------- Frame

   static Frame frame(In in) {
      Spec s = spec(in.mob);
      Frame fr = new Frame();
      Mesh m = new Mesh();
      Raster r = new Raster();
      r.sw = in.sw;
      r.sh = in.sh;
      r.alpha = in.alpha;
      C c = new C();
      c.t = in.t;
      c.ts = in.t / 1000.0;
      c.level = in.level;
      c.seed = in.seed;
      c.mob = in.mob;
      c.s = s;
      c.m = m;
      c.fr = fr;
      c.tz = s.dist;
      state(c);
      sky(c, r);
      // Kamera zuerst grob setzen (Schüsse starten an ihr)
      c.camX = 0.0;
      c.camY = s.camY;
      c.camZ = s.env == POND ? -1.0 : 0.0;
      env(c);
      creature(c);
      camera(r.cam, c);
      outcome(c);
      fr.ops = r.render(m);
      // Bildschirm-Lage des Ziels (für Schadenszahlen); Blick +Z bei yaw 0, +X erscheint links
      double dx = c.tx - r.cam.x, dy = c.ty - r.cam.y, dz = c.tz - r.cam.z;
      double cy = Math.cos(r.cam.yaw), sy = Math.sin(r.cam.yaw);
      double zf = dx * sy + dz * cy, xr = -(dx * cy - dz * sy);
      double cp = Math.cos(r.cam.pitch), sp = Math.sin(r.cam.pitch);
      double depth = zf * cp - dy * sp, up = zf * sp + dy * cp;
      if (depth > 0.5) {
         double f = 0.5 / Math.tan(Math.toRadians(r.cam.fov) / 2);
         fr.sx = 0.5 + xr / depth * f * in.sh / Math.max(1, in.sw);
         fr.sy = 0.5 - up / depth * f;
      }
      return fr;
   }

   /** Treffer, Rückstoß, Ausweichen, Flucht, Tod. */
   static void state(C c) {
      long t = c.t;
      c.hits = hits(c.level);
      c.miss = missAt(c.level);
      c.side = (c.seed & 1L) == 0L ? 1 : -1;
      if (c.miss >= 0) {
         c.esc = smooth((t - c.miss - 700.0) / 1100.0);
         if (c.s.esc == VANISH) {
            c.fade = 1.0 - smooth((t - c.miss - 700.0) / 350.0);
         }
      }
   }

   // ---------------------------------------------------------------- Kamera

   /** Ego-Sicht vom Steg: Blick auf die Pose, beim Sprung folgt der Blick dem Hai, Aufprall wackelt. */
   static void pondCam(Raster.Cam cam, C c) {
      double ts = c.ts;
      cam.x = 0.05 * Math.sin(ts * 0.7);
      cam.y = c.s.camY + 0.03 * Math.sin(ts * 1.1);
      cam.z = -1.0;
      c.camX = cam.x;
      c.camY = cam.y;
      c.camZ = cam.z;
      double lx = BX * 0.7, ly = 0.0, lz = BZ;
      double j = sharkJump(c);
      if (j >= 0) {
         double k = smooth(j * 1.4);
         lx += (c.tx - lx) * 0.6 * k;
         ly += (c.ty - ly) * 0.7 * k;
         lz += (Math.max(2.5, c.tz) - lz) * 0.5 * k;
      }
      cam.fov = c.s.fov + (j >= 0 ? 12 * j : 0);
      cam.yaw = Math.atan2(lx - cam.x, lz - cam.z);
      cam.pitch = Math.atan2(cam.y - ly, Math.hypot(lx - cam.x, lz - cam.z));
      if (c.shake > 0) {
         cam.yaw += 0.05 * c.shake * Math.sin(c.t * 0.11);
         cam.pitch += 0.05 * c.shake * Math.sin(c.t * 0.093 + 1);
         cam.roll += 0.04 * c.shake * Math.sin(c.t * 0.07);
      }
   }

   static void camera(Raster.Cam cam, C c) {
      long t = c.t;
      double ts = c.ts;
      Spec s = c.s;
      if (s.env == POND && !c.show) {
         pondCam(cam, c);
         return;
      }
      double intro = smooth(t / 1700.0);
      cam.x = 1.2 * (1 - intro) + 0.12 * Math.sin(ts * 0.6);
      cam.y = s.camY + 0.9 * (1 - intro) + 0.05 * Math.sin(ts * 0.9);
      cam.z = -2.8 * (1 - intro);
      c.camX = cam.x;
      c.camY = cam.y;
      c.camZ = cam.z;
      // Blick: Kreatur (folgt beim Ausweichen nur halb, damit man das Danebengehen sieht)
      double lx = c.tx * 0.55, ly = s.lookY + c.lookUp, lz = Math.max(3.0, c.tz);
      if (c.esc > 0 && s.esc == FLYAWAY) {
         ly += 6 * c.esc;
      }
      // letzter Versuch: Zeitlupen-Zoom
      double z3 = 0;
      if (c.hits >= 2) {
         long st = ATT[2] - FLY[2];
         z3 = smooth((t - st + 250.0) / 300.0) * (1 - smooth((t - ATT[2] - 250.0) / 700.0));
         ly += (c.ty - ly) * 0.5 * z3;
         lx += (c.tx - lx) * 0.5 * z3;
      }
      // Tod: Kamera senkt sich etwas
      if (c.die > 0) {
         ly -= 0.3 * c.die;
      }
      cam.fov = s.fov - 16 * z3;
      cam.yaw = Math.atan2(lx - cam.x, lz - cam.z);
      cam.pitch = Math.atan2(cam.y - ly, Math.hypot(lx - cam.x, lz - cam.z));
      if (c.shake > 0) {
         cam.yaw += 0.022 * c.shake * Math.sin(t * 0.091);
         cam.pitch += 0.02 * c.shake * Math.sin(t * 0.073 + 1);
         cam.roll += 0.012 * c.shake * Math.sin(t * 0.05);
      }
   }

   // ---------------------------------------------------------------- Schüsse

   /** Magischer Schuss aus der Hand des Spielers (unten rechts) aufs Ziel; Fehlschuss fliegt vorbei und schlägt dahinter ein. */
   static void shots(C c) {
      Mesh m = c.m;
      long t = c.t;
      for (int k = 0; k < 3; k++) {
         boolean miss = k == c.hits;
         if (k > c.hits || (miss && c.miss < 0)) {
            break;
         }
         long imp = ATT[k], fly = FLY[k], t0 = imp - fly;
         if (t < t0) {
            continue;
         }
         double sx = c.camX + 0.55, sy = c.camY - 0.65, sz = c.camZ + 0.8;
         double ax = c.tx - (miss ? c.ox : 0), ay = c.ty, az = c.tz;
         double p = (t - t0) / (double)fly;
         if (!miss && p >= 1.0) {
            impact(c, k, (t - imp) / 1000.0);
            continue;
         }
         if (miss && p >= 1.6) {
            double fx = sx + (ax - sx) * 1.6, fz = sz + (az - sz) * 1.6;
            splash(c, fx, fz, (t - t0 - fly * 1.6) / 1000.0);
            continue;
         }
         boolean big = k == 2;
         for (int i = 7; i >= 0; i--) {
            double q = p - i * (big ? 0.035 : 0.06);
            if (q < 0) {
               continue;
            }
            double x = sx + (ax - sx) * q, y = sy + (ay - sy) * q + 0.25 * Math.sin(q * Math.PI) * (1 - q), z = sz + (az - sz) * q;
            if (i == 0) {
               m.color(Mesh.argb(255, big ? 0xFFE27A : 0xFFF4C8));
               m.sprite(x, y, z, big ? 0.7 : 0.45, 0, GLOW, 0, 0, 8, 8).bias = -0.5F;
               m.color(0xFFFFFFFF);
               m.sprite(x, y, z, big ? 0.32 : 0.2, t * 0.01, GLINT, 0, 0, 8, 8).bias = -0.6F;
            } else {
               m.color(Mesh.argb((int)(230 * (1 - i / 8.0)), i % 2 == 0 ? 0xFFD27A : 0x9AE8FF));
               m.sprite(x, y, z, (big ? 0.34 : 0.24) * (1 - i / 10.0), i + t * 0.004, i % 2 == 0 ? CRIT : ENCH, 0, 0, 8, 8);
            }
         }
         m.color(0xFFFFFFFF);
      }
   }

   /** Einschlag: Explosion, Krit-Funken, Blitz. */
   static void impact(C c, int k, double e) {
      Mesh m = c.m;
      if (e > 0.8) {
         return;
      }
      double x = c.tx, y = c.ty, z = c.tz - 0.2;
      if (e < 0.09) {
         c.fr.flash = Math.max(c.fr.flash, (k == 2 ? 0.55 : 0.28) * (1 - e / 0.09));
         c.fr.flashRgb = 0xFFF2D0;
         m.color(Mesh.argb((int)(150 * (1 - e / 0.09)), 0xFFF6D8));
         m.sprite(x, y, z, k == 2 ? 1.5 : 1.0, 0, GLOW, 0, 0, 8, 8).bias = -2F;
      }
      Random r = new Random(k * 77L + 5);
      for (int i = 0; i < (k == 2 ? 6 : 3); i++) {
         double ee = e - i * 0.04;
         if (ee < 0 || ee >= 0.64) {
            continue;
         }
         m.color(Mesh.argb(220, 0xE8E0D0));
         m.sprite(x + (r.nextDouble() - 0.5) * 0.9, y + (r.nextDouble() - 0.5) * 0.9, z - 0.2, 1.0 + r.nextDouble() * 0.6, 0,
            BoaScene.BOOM[Math.min(15, (int)(ee / 0.04))], 0, 0, 32, 32).bias = -1.5F;
      }
      for (int i = 0; i < (k == 2 ? 26 : 16); i++) {
         double vx = (r.nextDouble() - 0.5) * 7, vy = 1 + r.nextDouble() * 5, vz = (r.nextDouble() - 0.8) * 5;
         double px = x + vx * e, py = y + vy * e - 7 * e * e, pz = z + vz * e;
         m.color(Mesh.argb((int)(255 * Math.max(0, 1 - e / 0.8)), i % 3 == 0 ? 0x9AE8FF : 0xFFD27A));
         m.sprite(px, py, pz, 0.16 + r.nextDouble() * 0.1, i, i % 3 == 0 ? ENCH : CRIT, 0, 0, 8, 8).bias = -1F;
      }
      // Minecraft-Schadenspartikel (dunkle Herzen)
      for (int i = 0; i < 4; i++) {
         double ee = e * 0.8;
         m.color(Mesh.argb((int)(255 * Math.max(0, 1 - e / 0.8)), 0xFFFFFF));
         m.sprite(x + (r.nextDouble() - 0.5) * 1.2, y + 0.4 + ee * 1.2, z - 0.1, 0.22, 0, DAMAGE, 0, 0, 8, 8).bias = -1F;
      }
      m.color(0xFFFFFFFF);
   }

   /** Fehlschuss schlägt hinter der Kreatur ein: Fontäne aus Wasser bzw. Lava bzw. Schnee. */
   static void splash(C c, double x, double z, double e) {
      Mesh m = c.m;
      if (e < 0 || e > 1.0) {
         return;
      }
      int env = c.s.env;
      Random r = new Random(99);
      for (int i = 0; i < 18; i++) {
         double a = r.nextDouble() * Math.PI * 2, sp = 0.3 + r.nextDouble() * 1.3, vy = 3 + r.nextDouble() * 5;
         double y = vy * e - 8 * e * e;
         if (y < 0) {
            continue;
         }
         int col = env == LAVA ? 0xFF8A2A : env == WINTER ? 0xF4F8FF : 0xE6F2EE;
         m.color(Mesh.argb((int)(240 * (1 - e)), col));
         Tex tx = env == LAVA ? (i % 2 == 0 ? LAVA_P : FLAME) : BoaScene.SPLASH[Math.min(3, (int)(e * 4))];
         m.sprite(x + Math.cos(a) * sp * e * 2, y, z + Math.sin(a) * sp * e * 2, 0.3 + 0.4 * e, i, tx, 0, 0, 8, 8);
      }
      m.color(0xFFFFFFFF);
   }

   // ---------------------------------------------------------------- Himmel / Nebel / Licht

   static void sky(C c, Raster r) {
      int[] k = switch (c.s.env) {
         case LAVA -> new int[]{0x1E0604, 0x86300C, 0x5E2210};
         case OCEAN -> new int[]{0x4C82D6, 0xB8D6F2, 0xB8D6F2};
         case TROPIC -> new int[]{0x3C8CE0, 0xA8E2F2, 0xA8E2F2};
         case SPOOKY -> new int[]{0x100A2A, 0x46306E, 0x2E2048};
         case WINTER -> new int[]{0x9DB8D6, 0xE8EFF6, 0xE8EFF6};
         case MARSH -> new int[]{0x16243A, 0x5C7084, 0x4A5C6C};
         case HUB -> new int[]{0x78A7FF, 0xC6DCFF, 0xC6DCFF};
         case POND -> new int[]{0x5E94F2, 0xCFE3FF, 0xCFE3FF};
         default -> new int[]{BoaScene.SKY_TOP, BoaScene.SKY_LOW, BoaScene.FOG};
      };
      c.fr.sky0 = k[0];
      c.fr.sky1 = k[1];
      c.fr.fog = k[2];
      r.fogRgb = k[2];
      r.fogStart = c.s.env == LAVA ? 14 : 18;
      r.fogEnd = c.s.env == SPOOKY || c.s.env == MARSH ? 46 : 62;
      r.fogMax = 0.9;
      r.fogLayers = 7;
      r.far = 80;
      if (c.s.env == SPOOKY || c.s.env == MARSH) {
         r.ambient = 0.58;
         r.diffuse = 0.5;
         r.lx = 0.3;
         r.ly = 0.8;
         r.lz = 0.5;
      } else if (c.s.env == LAVA) {
         r.ambient = 0.5;
         r.lx = 0.1;
         r.ly = 0.6;
         r.lz = -0.75;
      }
   }

   // ---------------------------------------------------------------- Umgebungen

   static void env(C c) {
      switch (c.s.env) {
         case LAVA -> lavaLand(c);
         case OCEAN -> ocean(c, false);
         case TROPIC -> ocean(c, true);
         case SPOOKY -> spooky(c);
         case WINTER -> winter(c);
         case MARSH -> marsh(c);
         case HUB -> hub(c);
         case POND -> pond(c);
         default -> bayou(c);
      }
   }

   /** Wasserfläche (animiert), nah fein, weit grob. */
   static void water(Mesh m, long t, double x0, double x1, double z0, double z1, int tint, int alpha) {
      int f = (int)(t / 100L % 32L);
      for (double z = z0; z < z1; ) {
         double b = z < 18 ? 2 : 4;
         // nur so breit, wie die Kamera sieht
         double hw = 6 + Math.max(0, z) * 1.15;
         double xa = Math.max(x0, Math.floor(-hw / b) * b), xb = Math.min(x1, Math.ceil(hw / b) * b);
         for (double x = xa; x < xb; x += b) {
            m.color(Mesh.argb(Math.min(240, alpha + 22), tint));
            m.flat(x, 0, z, Math.min(b, xb - x), b, WATER, 0, f * 16, 16, f * 16 + 16, false);
         }
         z += b;
      }
      m.color(0xFFFFFFFF);
   }

   /** Blocksäule: Oberseite + sichtbare Seiten (rückseitige werden ohnehin nicht gezeichnet). */
   static void column(Mesh m, double x, double y0, double z, double w, double h, double d, Tex side, Tex top, int tint) {
      m.color(tint);
      m.cube(x, y0, z, w, h, d, side, top, 0, 0, 16, 16, 31);
      m.color(0xFFFFFFFF);
   }

   static void lavaLand(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      boolean island = c.mob.equals("Ragnarok") || c.mob.equals("Fiery Scuttler");
      double D = c.s.dist;
      int f = (int)(t / 120L % 20L);
      // Lava (leuchtet selbst)
      m.glow(true);
      for (double z = -1; z < 64; ) {
         double b = z < 9 ? 1 : (z < 24 ? 2 : 4);
         double hw = Math.min(40, 4 + Math.max(0, z) * 1.05);
         double w = Math.ceil(hw / b) * b;
         for (double x = -w; x < w; x += b) {
            if (island && Math.abs(x + b / 2) < 3.2 && Math.abs(z + b / 2 - D) < 2.8) {
               continue;
            }
            m.color(0xFFFFFFFF);
            m.flat(x, 0, z, b, b, LAVA_T, 0, f * 16, 16, f * 16 + 16, false);
         }
         z += b;
      }
      m.glow(false);
      // Felsvorsprung unter der Kamera
      for (int x = -4; x <= 3; x++) {
         for (int z = -4; z <= 0; z++) {
            double h = 0.55 + (z == 0 ? 0 : 0.2 * rnd(x, z));
            column(m, x, -1.5, z, 1, h + 1.5, 1, z == 0 ? BASALT : BLACKSTONE, rnd(x, z) > 0.5 ? BASALT_TOP : BLACKSTONE, 0xFFFFFFFF);
         }
      }
      // Insel für Land-Kreaturen
      if (island) {
         for (int x = -3; x <= 2; x++) {
            for (int z = -3; z <= 2; z++) {
               if (Math.abs(x + 0.5) + Math.abs(z + 0.5) > 4.6) {
                  continue;
               }
               double h = 0.45 + 0.15 * rnd(x + 40, z);
               boolean ny = rnd(x, z + 9) > 0.45;
               column(m, x, -1.2, D + z, 1, h + 1.2, 1, ny ? NYLIUM_SIDE : NETHERRACK, ny ? NYLIUM : NETHERRACK, 0xFFFFFFFF);
            }
         }
         m.cross(-2.0, 0.6, D + 1.4, 0.9, 0.9, FUNGUS, 0.4);
         m.cross(1.6, 0.6, D - 1.2, 0.8, 0.8, FUNGUS, 1.2);
      }
      // Ufer links/rechts: Basaltsäulen, Crimson-Wald
      for (int sd = -1; sd <= 1; sd += 2) {
         for (int z = -2; z < 60; ) {
            int b = z < 20 ? 1 : 2;
            int edge = (int)Math.max(11, 4 + Math.max(0, z) * 1.05);
            for (int k = 0; k < 4 * b; k += b) {
               int x = sd < 0 ? -edge - k - b : edge + k;
               double n = rnd(x, z);
               double h = 0.4 + n * 1.2 + (k > 2 ? k * 0.5 : 0) + (n > 0.85 ? 3 : 0);
               boolean basalt = n > 0.55;
               column(m, x, -1, z, b, h + 1, b, basalt ? BASALT : NETHERRACK, basalt ? BASALT_TOP : (n < 0.25 ? NYLIUM : NETHERRACK), 0xFFFFFFFF);
            }
            z += b;
         }
      }
      // Crimson-Bäume im Hintergrund
      for (int k = 0; k < 9; k++) {
         int sd = k % 2 == 0 ? -1 : 1;
         double x = sd * (13 + rnd(k, 3) * 9), z = 14 + k * 5.5;
         double h = 5 + rnd(k, 5) * 4;
         column(m, x, 0, z, 1, h, 1, CSTEM, CSTEM, 0xFFFFFFFF);
         m.color(0xFFFFFFFF);
         m.cube(x - 2, h - 0.5, z - 2, 5, 2, 5, WART, WART, 0, 0, 16, 16, 31);
         m.cube(x - 1, h + 1.5, z - 1, 3, 1, 3, WART, WART, 0, 0, 16, 16, 31);
         m.glow(true);
         m.cube(x + (rnd(k, 7) > 0.5 ? 1.5 : -1.5), h - 0.5, z, 1, 1, 1, SHROOM, SHROOM, 0, 0, 16, 16, 31);
         m.glow(false);
      }
      // Festung / Klippen weit hinten
      for (int k = 0; k < 12; k++) {
         double x = (k - 6) * 6 + rnd(k, 11) * 3, z = 56 + rnd(k, 13) * 6;
         double h = 6 + rnd(k, 17) * 10;
         column(m, x, -1, z, 4, h, 4, k % 3 == 0 ? NBRICK : BASALT, k % 3 == 0 ? NBRICK : BASALT_TOP, 0xFF000000 | Mesh.mulRgb(0xFFFFFF, 0.7));
      }
      // Glut steigt auf, Lava-Blasen platzen
      Random r = new Random(77);
      for (int k = 0; k < 40; k++) {
         double x = (r.nextDouble() - 0.5) * 22, z = 2 + r.nextDouble() * 30;
         double life = (ts * (0.3 + r.nextDouble() * 0.3) + r.nextDouble()) % 1.0;
         double y = life * (3 + r.nextDouble() * 4);
         m.color(Mesh.argb((int)(255 * (1 - life)), r.nextDouble() > 0.5 ? 0xFFB040 : 0xFF6A20));
         m.sprite(x + 0.3 * Math.sin(ts + k), y, z, 0.08 + r.nextDouble() * 0.08, 0, GLOW, 0, 0, 8, 8);
      }
      for (int k = 0; k < 10; k++) {
         double x = (r.nextDouble() - 0.5) * 14, z = 2 + r.nextDouble() * 18;
         double e = ((ts + r.nextDouble() * 3) % 3.0) / 0.8;
         if (e < 1) {
            m.color(0xFFFFFFFF);
            m.sprite(x, 0.1 + 1.2 * e - 1.4 * e * e, z, 0.18, 0, LAVA_P, 0, 0, 8, 8);
            m.color(Mesh.argb((int)(120 * (1 - e)), 0x403030));
            m.sprite(x, 0.4 + e, z, 0.7, k, SMOKE[Math.min(11, (int)(e * 12))], 0, 0, 16, 16);
         }
      }
      // Asche fällt
      for (int k = 0; k < 30; k++) {
         double x = (r.nextDouble() - 0.5) * 20, z = 1 + r.nextDouble() * 24;
         double y = 9 - ((ts * (0.25 + r.nextDouble() * 0.2) + r.nextDouble() * 9) % 9.0);
         m.color(Mesh.argb(170, 0x8A7A78));
         m.sprite(x + 0.4 * Math.sin(ts * 0.7 + k), y, z, 0.05, 0, Tex.WHITE, 0, 0, 16, 16);
      }
      m.color(0xFFFFFFFF);
   }

   static void ocean(C c, boolean tropic) {
      Mesh m = c.m;
      long t = c.t;
      // Grund (durchs Wasser sichtbar)
      for (int z = 0; z < 26; z += 2) {
         for (int x = -12; x < 12; x += 2) {
            double n = rnd(x, z);
            Tex tx = tropic && n > 0.86 && z > 8 ? (n > 0.94 ? FIRE_CORAL : (n > 0.88 ? HORN : TUBE)) : SAND;
            m.color(0xFFFFFFFF);
            m.flat(x, -2.6 - n * 0.6, z, 2, 2, tx, 0, 0, 16, 16, false);
            if (n < 0.1 && z > 6) {
               m.color(0xFF3A8A3A);
               m.cross(x + 1, -2.6 - n * 0.6, z + 1, 1, 1.4, SEAGRASS, n * 9);
            }
         }
      }
      water(m, t, -40, 40, -1, 72, tropic ? 0x3FC4E4 : 0x3F76E4, tropic ? 170 : 205);
      // Sandbank mit Palme bzw. Leuchtturm-Felsen
      for (int k = 0; k < 2; k++) {
         double x = k == 0 ? -16 : 18, z = k == 0 ? 30 : 42;
         for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 4; j++) {
               column(m, x + i - 3, -1, z + j - 2, 1, 1.25 + (i > 1 && i < 4 ? 0.5 : 0), 1, SAND, SAND, 0xFFFFFFFF);
            }
         }
         column(m, x, 0.7, z, 1, 5, 1, OAK_LOG, OAK_TOP, 0xFFFFFFFF);
         BoaScene.leafBlob(m, x - 2, 5.4, z - 2, 5, 1, 5, OAK_LEAF, 0xFF000000 | 0x48B518);
         m.color(0xFFFFFFFF);
      }
      // Wolken
      Random r = new Random(31);
      for (int k = 0; k < 9; k++) {
         double x = (r.nextDouble() - 0.5) * 90 + c.ts * 0.4, z = 30 + r.nextDouble() * 40;
         m.color(0xF2FFFFFF);
         m.cube(x, 22 + r.nextDouble() * 4, z, 8 + r.nextDouble() * 10, 1.2, 4 + r.nextDouble() * 6, Tex.WHITE, Tex.WHITE, 0, 0, 16, 16, 63);
      }
      // Sonne
      m.color(Mesh.argb(200, 0xFFF6C8));
      m.sprite(-26, 30, 70, 14, 0, GLOW, 0, 0, 8, 8);
      m.color(0xFFFFFFFF);
      foam(c);
   }

   /** Schaum/Glitzer auf dem Wasser. */
   static void foam(C c) {
      Mesh m = c.m;
      Random r = new Random(5);
      for (int k = 0; k < 26; k++) {
         double x = (r.nextDouble() - 0.5) * 20, z = 1 + r.nextDouble() * 22;
         double b = 0.5 + 0.5 * Math.sin(c.ts * (1 + r.nextDouble() * 2) + k);
         m.color(Mesh.argb((int)(60 + 120 * b), 0xFFFFFF));
         m.sprite(x, 0.05, z, 0.12, 0, GLITTER[k % 8], 0, 0, 8, 8);
      }
      m.color(0xFFFFFFFF);
   }

   static void spooky(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      water(m, t, -9, 9, -1, 60, 0x3A3578, 210);
      shoreLand(c, 9, 0xFF000000 | 0x3E5A2C, GRASS_TOP, DIRT);
      // tote Bäume
      for (int k = 0; k < 10; k++) {
         int sd = k % 2 == 0 ? -1 : 1;
         double x = sd * (10.5 + rnd(k, 1) * 6), z = 4 + k * 4.2;
         double h = 4 + rnd(k, 2) * 3;
         column(m, x, 0.15, z, 1, h, 1, DOAK_LOG, DOAK_LOG, 0xFFB0A8B8);
         for (int b = 0; b < 3; b++) {
            double by = 2 + b * 1.1 + rnd(k, b) * 0.5;
            m.push();
            m.translate(x + 0.5, by, z + 0.5);
            m.rotY(rnd(k, 10 + b) * 6.28);
            m.rotZ(0.9);
            column(m, -0.2, 0, -0.2, 0.4, 1.6, 0.4, DOAK_LOG, DOAK_LOG, 0xFFB0A8B8);
            m.pop();
         }
      }
      // Kürbisse, Laternen, Grabsteine, Spinnweben
      for (int k = 0; k < 14; k++) {
         int sd = k % 2 == 0 ? -1 : 1;
         double x = sd * (9.6 + rnd(k, 31) * 4), z = 1 + rnd(k, 32) * 26;
         double n = rnd(k, 33);
         if (n < 0.45) {
            boolean lit = n < 0.25;
            if (lit) {
               m.glow(true);
            }
            m.push();
            m.translate(x + 0.4, 0.15, z + 0.4);
            m.rotY(sd < 0 ? -Math.PI / 2 + 0.3 : Math.PI / 2 - 0.3);
            m.color(0xFFFFFFFF);
            m.cube(-0.4, 0, -0.4, 0.8, 0.8, 0.8, lit ? JACK : PUMPKIN, PUMPKIN_TOP, 0, 0, 16, 16, 31);
            m.pop();
            m.glow(false);
            if (lit) {
               m.color(Mesh.argb(90 + (int)(40 * Math.sin(ts * 7 + k)), 0xFFA030));
               m.sprite(x + 0.4, 0.6, z + 0.4, 1.8, 0, GLOW, 0, 0, 8, 8);
            }
         } else if (n < 0.75) {
            column(m, x, 0.15, z, 0.8, 1.1, 0.3, STONE_BRICKS, STONE_BRICKS, 0xFF9A98A8);
         } else {
            m.color(0xFFFFFFFF);
            m.cross(x, 0.15, z, 1, 1, n > 0.9 ? COBWEB : DEAD_BUSH, k);
         }
      }
      // Mond und Sterne
      m.glow(true);
      m.color(0xFFFFFFFF);
      m.sprite(10, 22, 60, 8, 0, MOON, 0, 0, 32, 32);
      m.color(Mesh.argb(80, 0xC8C0FF));
      m.sprite(10, 22, 60, 22, 0, GLOW, 0, 0, 8, 8);
      Random r = new Random(9);
      for (int k = 0; k < 60; k++) {
         double b = 0.5 + 0.5 * Math.sin(ts * 2 + k);
         m.color(Mesh.argb((int)(120 + 120 * b), 0xFFFFFF));
         m.sprite((r.nextDouble() - 0.5) * 120, 18 + r.nextDouble() * 30, 70, 0.25, 0, Tex.WHITE, 0, 0, 16, 16);
      }
      m.glow(false);
      // Nebel und Seelen
      for (int k = 0; k < 18; k++) {
         double x = (r.nextDouble() - 0.5) * 18 + ts * 0.3 * (k % 2 == 0 ? 1 : -1), z = 3 + r.nextDouble() * 30;
         m.color(Mesh.argb(40, 0x9C88C8));
         m.sprite(x, 0.35, z, 3 + r.nextDouble() * 2, k, SMOKE[k % 12], 0, 0, 16, 16);
      }
      for (int k = 0; k < 8; k++) {
         double life = (ts * 0.4 + r.nextDouble()) % 1.0;
         m.color(Mesh.argb((int)(200 * hump(life)), 0xFFFFFF));
         m.sprite((r.nextDouble() - 0.5) * 14, 0.3 + life * 3, 3 + r.nextDouble() * 14, 0.35, 0, SOUL[(int)(life * 10.99)], 0, 0, 16, 16);
      }
      m.color(0xFFFFFFFF);
   }

   /** Ufer links/rechts ab |x| = edge, Gras mit Seitenkante zum Wasser. */
   static void shoreLand(C c, int edge, int tint, Tex top, Tex side) {
      Mesh m = c.m;
      for (int sd = -1; sd <= 1; sd += 2) {
         for (int z = -2; z < 60; ) {
            int b = z < 20 ? 1 : 2;
            for (int k = 0; k < 8; k += b) {
               int x = sd < 0 ? -edge - 1 - k : edge + k;
               double h = 0.15 + (k > 4 ? 0.5 * (int)(rnd(x, z) * 3) : 0);
               m.color(tint);
               m.flat(x, h, z, b, b, top, 0, 0, 16, 16, false);
               m.color(0xFFFFFFFF);
               if (k == 0) {
                  double fx = sd < 0 ? x + b : x;
                  if (sd < 0) {
                     m.face(new double[]{fx, h, z + b}, new double[]{fx, h, z}, new double[]{fx, -1.5, z + b}, side, 0, 0, 16, 16, false);
                  } else {
                     m.face(new double[]{fx, h, z}, new double[]{fx, h, z + b}, new double[]{fx, -1.5, z}, side, 0, 0, 16, 16, false);
                  }
               }
            }
            z += b;
         }
      }
   }

   static void winter(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      // Eisschollen mit offenem Wasser in der Mitte
      water(m, t, -7, 7, -1, 30, 0x2D5E9A, 220);
      for (int z = -2; z < 60; ) {
         int b = z < 10 ? 1 : (z < 26 ? 2 : 4);
         int hw = (int)Math.ceil(Math.min(40, 4 + Math.max(0, z) * 1.05) / b) * b;
         for (int x = -hw; x < hw; x += b) {
            boolean hole = Math.abs(x + 0.5) < 7 && z < 30;
            if (hole) {
               continue;
            }
            double n = rnd(x, z);
            boolean land = Math.abs(x) > 12;
            m.color(land ? 0xFFFFFFFF : 0xFFDDEBFF);
            m.flat(x, land ? 0.35 + (Math.abs(x) > 16 ? 0.5 : 0) : 0.05, z, b, b, land ? SNOW : (n > 0.5 ? ICE : PACKED), 0, 0, 16, 16, false);
            if (Math.abs(x + 0.5) < 8 && z < 30 && Math.abs(x + 0.5) >= 7) {
               double fx = x < 0 ? x + b : x;
               m.color(0xFFC8DCF0);
               if (x < 0) {
                  m.face(new double[]{fx, 0.05, z + b}, new double[]{fx, 0.05, z}, new double[]{fx, -0.6, z + b}, PACKED, 0, 0, 16, 10, false);
               } else {
                  m.face(new double[]{fx, 0.05, z}, new double[]{fx, 0.05, z + b}, new double[]{fx, -0.6, z}, PACKED, 0, 0, 16, 10, false);
               }
            }
         }
         z += b;
      }
      // Rand der Scholle hinten
      for (int x = -7; x < 7; x++) {
         m.color(0xFFC8DCF0);
         m.face(new double[]{x, 0.05, 30}, new double[]{x + 1, 0.05, 30}, new double[]{x, -0.6, 30}, PACKED, 0, 0, 16, 10, false);
      }
      // verschneite Fichten
      for (int k = 0; k < 14; k++) {
         int sd = k % 2 == 0 ? -1 : 1;
         double x = sd * (13 + rnd(k, 41) * 8), z = 4 + k * 3.6;
         double h = 5 + rnd(k, 42) * 3;
         column(m, x, 0.35, z, 1, h, 1, SPRUCE_LOG, SPRUCE_LOG, 0xFFFFFFFF);
         for (int l = 0; l < 3; l++) {
            double w = 5 - l * 1.5;
            BoaScene.leafBlob(m, x + 0.5 - w / 2, 2 + l * 1.6 + h * 0.25, z + 0.5 - w / 2, w, 1, w, SPRUCE_LEAF, 0xFF000000 | 0x4E7A4E);
            m.color(0xFFFFFFFF);
            m.flat(x + 0.5 - w / 2, 3.02 + l * 1.6 + h * 0.25, z + 0.5 - w / 2, w, w, SNOW, 0, 0, 16, 16, false);
         }
      }
      // Jerry's Workshop: Geschenke
      for (int k = 0; k < 6; k++) {
         int sd = k % 2 == 0 ? -1 : 1;
         double x = sd * (12.5 + rnd(k, 51) * 3), z = 3 + rnd(k, 52) * 14;
         Tex w = k % 3 == 0 ? RED_WOOL : (k % 3 == 1 ? LIME_WOOL : Tex.block("light_blue_wool"));
         column(m, x, 0.35, z, 0.8, 0.8, 0.8, w, w, 0xFFFFFFFF);
         column(m, x + 0.34, 0.35, z - 0.01, 0.12, 0.82, 0.82, GOLD, GOLD, 0xFFFFFFFF);
      }
      // Schneefall
      Random r = new Random(17);
      for (int k = 0; k < 90; k++) {
         double x = (r.nextDouble() - 0.5) * 22, z = 1 + r.nextDouble() * 26;
         double y = 10 - ((ts * (0.6 + r.nextDouble() * 0.4) + r.nextDouble() * 10) % 10.0);
         m.color(Mesh.argb(230, 0xFFFFFF));
         m.sprite(x + 0.5 * Math.sin(ts * 0.8 + k), y, z, 0.07 + r.nextDouble() * 0.05, 0, Tex.WHITE, 0, 0, 16, 16);
      }
      m.color(0xFFFFFFFF);
   }

   static void marsh(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      water(m, t, -30, 30, -1, 64, 0x2F5A5A, 218);
      // Schlamm-Inseln, Seerosen, tote Mangroven
      for (int k = 0; k < 40; k++) {
         double x = (rnd(k, 1) - 0.5) * 26, z = 2 + rnd(k, 2) * 40;
         if (Math.abs(x) < 2.5 && z < 14) {
            continue;
         }
         m.color(0xFF000000 | 0x3E7A2E);
         m.push();
         m.translate(x, 0.02 + 0.01 * Math.sin(ts + k), z);
         m.rotY(rnd(k, 3) * 6.28);
         m.flat(-0.5, 0, -0.5, 1, 1, LILY, 0, 0, 16, 16, true).bias = -0.2F;
         m.pop();
      }
      for (int k = 0; k < 12; k++) {
         int sd = k % 2 == 0 ? -1 : 1;
         double x = sd * (6 + rnd(k, 5) * 9), z = 6 + k * 3.5;
         for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
               column(m, x - 1 + i, -0.8, z - 1 + j, 1, 1 + 0.2 * rnd(i, j + k), 1, BoaScene.MUD, BoaScene.MUD, 0xFFFFFFFF);
            }
         }
         double h = 3 + rnd(k, 6) * 4;
         column(m, x, 0.2, z, 1, h, 1, BoaScene.MLOG, BoaScene.MLOG_TOP, 0xFF9A9A9A);
         m.color(0xFF000000 | 0x4A6A3A);
         for (int v = 0; v < 2; v++) {
            m.cross(x + 0.5 + (v - 0.5) * 1.6, h - 1.6, z + 0.5, 0.8, 1.6, BoaScene.HROOTS, v);
         }
      }
      // großer Mond (Moonglade)
      m.glow(true);
      m.color(0xFFE8F0FF);
      m.sprite(-8, 16, 60, 12, 0, MOON, 0, 0, 32, 32);
      m.color(Mesh.argb(70, 0xB8D8FF));
      m.sprite(-8, 16, 60, 34, 0, GLOW, 0, 0, 8, 8);
      // Glühwürmchen in Blau
      Random r = new Random(23);
      for (int k = 0; k < 36; k++) {
         double b = 0.5 + 0.5 * Math.sin(ts * (1 + r.nextDouble() * 2) + k);
         m.color(Mesh.argb((int)(80 + 170 * b), 0x9ADFFF));
         m.sprite((r.nextDouble() - 0.5) * 22, 0.5 + r.nextDouble() * 3, 3 + r.nextDouble() * 30, 0.12, 0, BoaScene.FIREFLY, 0, 0, 8, 8);
      }
      m.glow(false);
      for (int k = 0; k < 20; k++) {
         double x = (r.nextDouble() - 0.5) * 22 + ts * 0.3 * (k % 2 == 0 ? 1 : -1), z = 4 + r.nextDouble() * 34;
         m.color(Mesh.argb(46, 0xD0E4EC));
         m.sprite(x, 0.3, z, 3 + r.nextDouble() * 2, k, SMOKE[k % 12], 0, 0, 16, 16);
      }
      m.color(0xFFFFFFFF);
   }

   static void hub(C c) {
      Mesh m = c.m;
      long t = c.t;
      for (int z = 0; z < 26; z += 2) {
         for (int x = -9; x < 9; x += 2) {
            m.color(0xFFFFFFFF);
            m.flat(x, -2.2 - rnd(x, z) * 0.5, z, 2, 2, rnd(x, z) > 0.6 ? Tex.block("gravel") : SAND, 0, 0, 16, 16, false);
         }
      }
      water(m, t, -9, 9, -1, 60, 0x3F76E4, 200);
      shoreLand(c, 9, 0xFF000000 | 0x79C05A, GRASS_TOP, GRASS_SIDE);
      // Eichen, Blumen, Steg
      for (int k = 0; k < 12; k++) {
         int sd = k % 2 == 0 ? -1 : 1;
         double x = sd * (11 + rnd(k, 61) * 7), z = 5 + k * 4;
         double h = 4 + rnd(k, 62) * 2;
         column(m, x, 0.15, z, 1, h, 1, OAK_LOG, OAK_TOP, 0xFFFFFFFF);
         BoaScene.leafBlob(m, x - 2, h - 1, z - 2, 5, 2, 5, OAK_LEAF, 0xFF000000 | 0x59AE30);
         BoaScene.leafBlob(m, x - 1, h + 1, z - 1, 3, 1, 3, OAK_LEAF, 0xFF000000 | 0x59AE30);
         m.color(0xFFFFFFFF);
      }
      for (int k = 0; k < 30; k++) {
         int sd = k % 2 == 0 ? -1 : 1;
         double x = sd * (9.5 + rnd(k, 71) * 8), z = rnd(k, 72) * 24;
         double n = rnd(k, 73);
         m.color(n < 0.5 ? 0xFF000000 | 0x79C05A : 0xFFFFFFFF);
         m.cross(x, 0.15, z, 0.9, 0.9, n < 0.5 ? SGRASS : (n < 0.75 ? POPPY : DANDELION), k);
      }
      for (int z = 0; z < 6; z++) {
         column(m, -9 + (z < 3 ? 0 : 0), 0.05, z * 1.0, 3, 0.2, 1, PLANKS, PLANKS, 0xFFFFFFFF);
      }
      m.color(0xFFFFFFFF);
      foam(c);
   }

   static void bayou(C c) {
      BoaScene.terrain(c.m, c.t);
      Mesh m = c.m;
      Random r = new Random(4242);
      for (int k = 0; k < 30; k++) {
         double b = 0.5 + 0.5 * Math.sin(c.ts * (1.5 + r.nextDouble() * 2) + k);
         m.color(Mesh.argb((int)(90 + 165 * b), 0xF6FF9A));
         m.sprite((r.nextDouble() - 0.5) * 18, 0.6 + r.nextDouble() * 3.5, 3 + r.nextDouble() * 30, 0.12, 0, BoaScene.FIREFLY, 0, 0, 8, 8);
      }
      m.color(0xFFFFFFFF);
   }

   // ---------------------------------------------------------------- Kreaturen

   static void creature(C c) {
      if (c.gone) {
         // nach dem Tod: Modell weg, nur noch Trefferpunkt für Rauch und Drop-Funken
         Mesh real = c.m;
         c.m = new Mesh();
         build(c);
         c.m = real;
      } else {
         build(c);
      }
      deathFx(c);
      escapeFx(c);
   }

   static void build(C c) {
      switch (c.mob) {
         case "Thunder" -> thunder(c);
         case "Lord Jawbus" -> jawbus(c);
         case "Plhlegblast" -> plhleg(c);
         case "Ragnarok" -> ragnarok(c);
         case "Fiery Scuttler" -> scuttler(c);
         case "Grim Reaper" -> reaper(c);
         case "Phantom Fisher" -> phantom(c);
         case "Yeti" -> yeti(c);
         case "Reindrake" -> drake(c);
         case "Great White Shark" -> shark(c);
         case "Blue Ringed Octopus" -> octopus(c);
         case "Sea Emperor" -> emperor(c);
         case "Water Hydra" -> hydra(c);
         case "Alligator" -> gator(c);
         default -> tiki(c);
      }
   }

   /** Matrix für die Kreatur: Position + Ausweichen/Rückstoß/Flucht, Blick zur Kamera, Minecraft-Todeskippen, Rot bei Treffern. */
   static void begin(C c, double x, double y, double z, double turn) {
      Mesh m = c.m;
      double ex = 0, ey = 0, ez = 0;
      if (c.esc > 0) {
         switch (c.s.esc) {
            case SINK -> ey = -4.5 * c.esc;
            case FLYAWAY -> {
               ey = 10 * c.esc * c.esc;
               ez = 16 * c.esc;
               ex = -6 * c.side * c.esc;
            }
            default -> {
            }
         }
      }
      m.push();
      m.translate(x + c.ox + ex, y + ey, z + c.oz + ez);
      m.rotY(Math.PI + turn);
      if (c.die > 0) {
         m.rotZ(c.die * Math.PI / 2);
      }
      m.color(tint(c));
   }

   static void end(C c) {
      c.m.pop();
      c.m.color(0xFFFFFFFF);
   }

   static int tint(C c) {
      int rgb = c.hurt > 0 ? Mesh.lerpRgb(0xFFFFFF, 0xFF4A4A, c.hurt * 0.8) : 0xFFFFFF;
      return Mesh.argb((int)(255 * Math.max(0, Math.min(1, c.fade))), rgb);
   }

   /** Trefferpunkt aus lokalen Koordinaten (innerhalb von begin/end). */
   static void target(C c, double lx, double ly, double lz) {
      double[] p = c.m.at(lx, ly, lz);
      c.tx = p[0];
      c.ty = p[1];
      c.tz = p[2];
   }

   /** Ergebnis jedes Versuchs: gelungen = goldener Ring + Funken am Ziel, misslungen = Aktion verpufft in Rauch. */
   static void outcome(C c) {
      if (c.s.env == POND) {
         return;
      }
      Mesh m = c.m;
      long t = c.t;
      for (int k = 0; k < 3; k++) {
         double e = (t - ATT[k]) / 1000.0;
         if (e < 0 || e > 0.9) {
            continue;
         }
         if (k < c.hits) {
            if (e < 0.1) {
               c.fr.flash = Math.max(c.fr.flash, (k == 2 ? 0.3 : 0.18) * (1 - e / 0.1));
               c.fr.flashRgb = 0xFFE9A0;
            }
            m.glow(true);
            for (int i = 0; i < 24; i++) {
               double a = i / 24.0 * Math.PI * 2 + e * 2;
               double rr = 0.4 + e * 2.6;
               m.color(Mesh.argb((int)(255 * (1 - e / 0.9)), i % 2 == 0 ? 0xFFE070 : 0xFFFFFF));
               m.sprite(c.tx + Math.cos(a) * rr, c.ty + Math.sin(a * 3) * 0.3 + e * 0.8, c.tz + Math.sin(a) * rr * 0.6, 0.2, a, GLITTER[i % 8], 0, 0, 8, 8).bias = -1F;
            }
            m.color(Mesh.argb((int)(160 * (1 - e / 0.9)), 0xFFE9A0));
            m.sprite(c.tx, c.ty, c.tz, 1.2 + e, 0, GLOW, 0, 0, 8, 8).bias = -1F;
            m.glow(false);
         } else if (k == c.hits && c.miss >= 0) {
            Random r = new Random(k);
            for (int i = 0; i < 14; i++) {
               m.color(Mesh.argb((int)(200 * (1 - e / 0.9)), 0x5A5560));
               m.sprite(c.tx + (r.nextDouble() - 0.5) * 2 * (0.3 + e), c.ty - 0.3 + r.nextDouble() * 1.2 + e * 0.6, c.tz + (r.nextDouble() - 0.5),
                  0.5 + e * 0.8, i, SMOKE[Math.min(11, (int)(e * 13))], 0, 0, 16, 16);
            }
         }
      }
      m.color(0xFFFFFFFF);
   }

   /** Jackpot: goldene Lichtsäule und Funkenregen um die Kreatur. */
   static void deathFx(C c) {
      if (c.level < 3 || c.s.env == POND) {
         return;
      }
      double e = (c.t - ATT[2] - 150L) / 1000.0;
      if (e < 0 || e > 1.6) {
         return;
      }
      Mesh m = c.m;
      double k = Math.min(1, e / 0.3) * Math.max(0, Math.min(1, (1.6 - e) / 0.5));
      m.glow(true);
      m.color(Mesh.argb((int)(120 * k), 0xFFE070));
      m.sprite(c.tx, c.ty, c.tz, 4 + e * 2, 0, GLOW, 0, 0, 8, 8).bias = -0.5F;
      for (int i = 0; i < 12; i++) {
         double a = i / 12.0 * Math.PI * 2 + e;
         m.color(Mesh.argb((int)(140 * k), 0xFFF0B0));
         m.face(new double[]{c.tx, c.ty, c.tz}, new double[]{c.tx + 0.06, c.ty, c.tz}, new double[]{c.tx + Math.cos(a) * 5, c.ty + 6 + Math.sin(i) * 2, c.tz + Math.sin(a) * 3},
            Tex.WHITE, 0, 0, 16, 16, true).bias = -0.4F;
      }
      Random r = new Random(3);
      for (int i = 0; i < 40; i++) {
         double vx = (r.nextDouble() - 0.5) * 4, vy = 3 + r.nextDouble() * 4, vz = (r.nextDouble() - 0.5) * 3;
         double y = c.ty + vy * e - 5 * e * e;
         m.color(Mesh.argb((int)(255 * k), i % 3 == 0 ? 0xFFFFFF : 0xFFD040));
         m.sprite(c.tx + vx * e, y, c.tz + vz * e, 0.2, i, GLITTER[i % 8], 0, 0, 8, 8).bias = -1F;
      }
      m.glow(false);
      m.color(0xFFFFFFFF);
   }

   /** Flucht: Abtauchen mit Spritzern bzw. Verschwinden im Rauch. */
   static void escapeFx(C c) {
      if (c.miss < 0) {
         return;
      }
      Mesh m = c.m;
      double e = (c.t - c.miss - 500.0) / 1000.0;
      if (e < 0 || e > 1.3) {
         return;
      }
      Random r = new Random(8);
      if (c.s.esc == VANISH) {
         for (int i = 0; i < 22; i++) {
            double vx = (r.nextDouble() - 0.5) * 3, vy = r.nextDouble() * 2, vz = (r.nextDouble() - 0.5) * 3;
            m.color(Mesh.argb((int)(200 * Math.max(0, 1 - e / 1.3)), 0x2A1E3A));
            m.sprite(c.tx + vx * e, c.ty - 0.6 + vy * e + r.nextDouble(), c.tz + vz * e, 0.7 + e, i, SMOKE[Math.min(11, (int)(e * 9))], 0, 0, 16, 16);
         }
      } else if (c.s.esc == SINK) {
         boolean lava = c.s.env == LAVA;
         for (int i = 0; i < 16; i++) {
            double a = r.nextDouble() * Math.PI * 2, sp = 0.6 + r.nextDouble() * 1.5, vy = 2 + r.nextDouble() * 3;
            double y = vy * e - 6 * e * e;
            if (y < 0) {
               continue;
            }
            m.color(Mesh.argb((int)(230 * Math.max(0, 1 - e)), lava ? 0xFF7A20 : 0xE6F2EE));
            m.sprite(c.tx + Math.cos(a) * sp, y, c.tz + c.oz + Math.sin(a) * sp, 0.4, i, lava ? LAVA_P : BoaScene.SPLASH[Math.min(3, (int)(e * 3))], 0, 0, 8, 8);
         }
         if (!lava) {
            for (int i = 0; i < 10; i++) {
               double life = (e * 1.5 + i * 0.1) % 1.0;
               m.color(0xFFFFFFFF);
               m.sprite(c.tx + (r.nextDouble() - 0.5) * 1.6, -0.6 + life * 0.6, c.tz + (r.nextDouble() - 0.5), 0.14, 0, BUBBLE, 0, 0, 8, 8);
            }
         }
      }
      m.color(0xFFFFFFFF);
   }

   // ---- Spieler-Modell (Hypixel-NPCs mit Original-Skin)

   static final McModel.Pose NOPOSE = null;

   /** Laufen/Gestik: Arme/Beine schwingen. */
   static McModel.Pose walk(McModel.Pose p, double phase, double amp) {
      p.rot("right_arm", Math.cos(phase) * amp, 0, 0);
      p.rot("left_arm", -Math.cos(phase) * amp, 0, 0);
      p.rot("right_leg", -Math.cos(phase) * amp * 1.2, 0, 0);
      p.rot("left_leg", Math.cos(phase) * amp * 1.2, 0, 0);
      return p;
   }

   /** Leichtes Atmen der Arme wie bei Minecraft-Mobs. */
   static McModel.Pose idle(McModel.Pose p, double ts) {
      p.rot("right_arm", 0.05 * Math.sin(ts * 1.2), 0, 0.06 + 0.04 * Math.cos(ts * 1.3));
      p.rot("left_arm", -0.05 * Math.sin(ts * 1.2), 0, -0.06 - 0.04 * Math.cos(ts * 1.3));
      return p;
   }

   /** Gegenstand in der Hand (Teil-Raum des Arms, Minecraft-Pixel, y nach unten, vorne = -Z). Zweiseitige Fläche wie ein Item. */
   static void held(Mesh m, Tex tex, double size, double tilt) {
      m.push();
      m.translate(0, 9.5, -1);
      m.rotX(tilt);
      // Griff (u=0, v=16) an der Hand, Spitze (u=16, v=0) schräg nach vorne oben
      m.face(new double[]{0, -size + 2, 2}, new double[]{0, -size + 2, -size + 2}, new double[]{0, 2, 2}, tex, 0, 0, 16, 16, true);
      m.pop();
   }

   /** Helm-Kopf (Spielerkopf im Helm-Slot): 1,1875-fach, mit Hut-Ebene. Teil-Raum von "head". */
   static void skull(Mesh m, Tex tex) {
      m.push();
      m.translate(0, -4.75, 0);
      m.rotX(Math.PI);
      m.head(tex, 9.5, true);
      m.pop();
   }

   /** Ganzer Spieler-NPC. */
   static void player(C c, Tex skin, McModel.Pose p) {
      model("player").render(c.m, skin, p);
   }

   // ---- Thunder: Elder Guardian in der Lava

   static void thunder(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double emerge = ease((t - 100.0) / 1300.0);
      double y = -3.2 + 2.9 * emerge + 0.14 * Math.sin(ts * 1.7);
      double z = c.s.dist;
      McModel.Pose p = new McModel.Pose();
      double sw = c.active() ? 1 : 0.3;
      p.rot("tail0", 0, 0.22 * Math.sin(ts * 2.8) * sw, 0);
      p.rot("tail1", 0, 0.36 * Math.sin(ts * 2.8 - 0.7) * sw, 0);
      p.rot("tail2", 0, 0.5 * Math.sin(ts * 2.8 - 1.4) * sw, 0);
      m.clipY = clip(c);
      begin(c, 0, y, z, 0.18 * Math.sin(ts * 0.6));
      m.scale(1.4);
      model("elder_guardian").render(m, ELDER, p);
      double[] eye = m.at(0, 1.2, 1.85);
      target(c, 0, 1.2, 0.6);
      end(c);
      m.clipY = Double.NaN;
      // Lava-Wellen um den Körper
      lavaRing(c, c.tx, z + c.oz, 2.6, t);
      // Blitzeinschläge rundherum + Augenlaser beim Angriff
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a < 0) {
            continue;
         }
         // Laser lädt auf (lila → gelb), dann Blitz
         if (a < 0.75) {
            double ch = a / 0.75;
            beam(m, eye, new double[]{c.camX + 0.3, c.camY - 0.9, c.camZ + 1.2}, Mesh.lerpRgb(0x8A3AFF, 0xFFF080, ch), 0.25 + 0.25 * ch, t);
         }
         Random r = new Random(k * 31L + 7);
         for (int b = 0; b < 3; b++) {
            long bt = (long)(ATK[k] + 150 + b * 220);
            if (t >= bt && t < bt + 160) {
               double bx = (r.nextDouble() - 0.5) * 12, bz = z - 3 + r.nextDouble() * 6;
               bolt(m, bx, bz, bt, t);
               c.fr.flash = Math.max(c.fr.flash, 0.35 * (1 - (t - bt) / 160.0));
               c.fr.flashRgb = 0xDDE6FF;
               c.shake = Math.max(c.shake, 0.4);
            }
         }
      }
      // ständiges Knistern: Funken
      Random r = new Random(t / 90);
      if (c.active() || c.die > 0) {
         for (int i = 0; i < 6; i++) {
            m.color(Mesh.argb(220, 0xBFD8FF));
            m.sprite(c.tx + (r.nextDouble() - 0.5) * 4, c.ty + (r.nextDouble() - 0.3) * 3, z + (r.nextDouble() - 0.5) * 3, 0.12, 0, GLITTER[i], 0, 0, 8, 8);
         }
      }
      // Tod: zerplatzt in Funken
      if (c.die > 0) {
         double e = (t - dieAt()) / 1000.0;
         for (int i = 0; i < 30; i++) {
            double a = i * 2.4, sp = 3 + (i % 5);
            m.color(Mesh.argb((int)(255 * Math.max(0, 1 - e)), 0xCFE4FF));
            m.sprite(c.tx + Math.cos(a) * sp * e, c.ty + Math.sin(i * 1.3) * sp * e * 0.6, c.tz + Math.sin(a) * sp * e, 0.2, a, GLITTER[i % 8], 0, 0, 8, 8);
         }
      }
      m.color(0xFFFFFFFF);
   }

   /** Blitz von oben, gezackt, leuchtend. */
   static void bolt(Mesh m, double x, double z, long seed, long t) {
      Random r = new Random(seed);
      double px = x, pz = z, py = 30;
      m.glow(true);
      for (int i = 0; i < 9; i++) {
         double ny = py - 30 / 9.0, nx = px + (r.nextDouble() - 0.5) * 2.4, nz = pz + (r.nextDouble() - 0.5) * 1.2;
         if (i == 8) {
            nx = x;
            nz = z;
            ny = 0;
         }
         for (int w = 0; w < 2; w++) {
            double s = w == 0 ? 0.35 : 0.14;
            m.color(w == 0 ? Mesh.argb(120, 0x8FA8FF) : 0xFFF2F6FF);
            m.face(new double[]{px - s, py, pz}, new double[]{px + s, py, pz}, new double[]{nx - s, ny, nz}, Tex.WHITE, 0, 0, 16, 16, true).bias = -0.3F;
            m.face(new double[]{px, py, pz - s}, new double[]{px, py, pz + s}, new double[]{nx, ny, nz - s}, Tex.WHITE, 0, 0, 16, 16, true).bias = -0.3F;
         }
         px = nx;
         py = ny;
         pz = nz;
      }
      m.color(Mesh.argb(200, 0xDDE6FF));
      m.sprite(x, 0.4, z, 3, 0, GLOW, 0, 0, 8, 8);
      m.glow(false);
      m.color(0xFFFFFFFF);
   }

   /** Guardian-Strahl (Textur guardian_beam), als zwei gekreuzte Bänder. */
   static void beam(Mesh m, double[] a, double[] b, int rgb, double w, long t) {
      double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
      double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
      float v = (float)(t / 30L % 32L);
      m.glow(true);
      m.color(Mesh.argb(230, rgb));
      // Querachsen
      double hx = -dz / len, hz = dx / len;
      m.face(new double[]{a[0] - hx * w, a[1], a[2] - hz * w}, new double[]{a[0] + hx * w, a[1], a[2] + hz * w},
         new double[]{b[0] - hx * w, b[1], b[2] - hz * w}, BEAM, 0, v, 8, v + (float)len * 4, true).bias = -0.4F;
      m.face(new double[]{a[0], a[1] + w, a[2]}, new double[]{a[0], a[1] - w, a[2]}, new double[]{b[0], b[1] + w, b[2]}, BEAM, 0, v, 8, v + (float)len * 4, true).bias = -0.4F;
      m.color(Mesh.argb(160, rgb));
      m.sprite(a[0], a[1], a[2], 0.9, 0, GLOW, 0, 0, 8, 8);
      m.glow(false);
      m.color(0xFFFFFFFF);
   }

   /** Ringwellen auf Lava/Wasser um eine Kreatur. */
   static void lavaRing(C c, double x, double z, double rad, long t) {
      Mesh m = c.m;
      boolean lava = c.s.env == LAVA;
      for (int i = 0; i < 10; i++) {
         double a = i / 10.0 * Math.PI * 2 + t / 900.0;
         m.color(Mesh.argb(200, lava ? 0xFFB040 : 0xE6F2EE));
         m.sprite(x + Math.cos(a) * rad, 0.1 + 0.08 * Math.sin(t / 150.0 + i), z + Math.sin(a) * rad * 0.8, 0.3, a, lava ? LAVA_P : BoaScene.SPLASH[i % 4], 0, 0, 8, 8);
      }
      m.color(0xFFFFFFFF);
   }

   // ---- Lord Jawbus: Iron Golem aus der Lava

   static void jawbus(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double emerge = ease((t - 100.0) / 1500.0);
      double z = c.s.dist;
      double y = -5.2 + 4.3 * emerge;
      // schwebt beim zweiten Angriff nach oben
      double lift = hump(c.atk(1)) * 2.2;
      y += lift;
      McModel.Pose p = new McModel.Pose();
      // Golem-Angriff: Arme hoch, dann runterschlagen (wie Vanilla attackAnimationTick)
      double armUp = 0;
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a >= 0 && k != 1) {
            armUp = a < 0.5 ? -2.0 * smooth(a / 0.5) : -2.0 + 2.0 * smooth((a - 0.5) / 0.15);
         }
      }
      double walk = c.active() ? Math.sin(ts * 2.2) * 0.25 : 0;
      p.rot("right_arm", armUp + walk, 0, 0);
      p.rot("left_arm", armUp - walk, 0, 0);
      p.rot("head", 0.1 * Math.sin(ts * 0.8), 0.15 * Math.sin(ts * 0.5), 0);
      m.clipY = lift > 0.4 ? Double.NaN : clip(c);
      begin(c, 0, y, z, 0.12 * Math.sin(ts * 0.5));
      m.scale(1.9);
      McModel g = model("iron_golem");
      g.render(m, GOLEM, p);
      // Risse wie beim Vanilla-Golem nach Treffern
      int dmg = 0;
      for (int k = 0; k < c.hits; k++) {
         if (t >= ATT[k]) {
            dmg++;
         }
      }
      if (dmg > 0) {
         int i0 = m.quads.size();
         g.render(m, dmg >= 2 ? CRACK2 : CRACK1, p);
         for (int i = i0; i < m.quads.size(); i++) {
            m.quads.get(i).bias = -0.02F;
         }
      }
      double[] hand = m.at(0, 1.2, 0.5);
      target(c, 0, 1.75, 0.2);
      end(c);
      m.clipY = Double.NaN;
      lavaRing(c, c.tx, z + c.oz, 2.2, t);
      // Feuer-Kugel um ihn (dritter Angriff) und Feuerbälle (erster Angriff)
      double sphere = c.atk(2);
      if (sphere >= 0) {
         for (int i = 0; i < 40; i++) {
            double a = i * 2.39996, h = (i / 40.0) * 2 - 1;
            double rr = 2.4 * Math.sqrt(1 - h * h) * smooth(sphere / 0.3);
            double rot = a + t / 400.0;
            m.color(0xFFFFFFFF);
            m.sprite(c.tx + Math.cos(rot) * rr, c.ty + h * 2.4 * smooth(sphere / 0.3), c.tz + Math.sin(rot) * rr, 0.45, i, FLAME, 0, 0, 8, 8);
         }
      }
      double fb = c.atk(0);
      if (fb >= 0) {
         for (int i = 0; i < 2; i++) {
            double q = fb * 1.6 - i * 0.35;
            if (q < 0 || q > 1.15) {
               continue;
            }
            double tx = c.camX + (i == 0 ? -1.6 : 1.8), ty = c.camY - 1.2, tz = c.camZ + 2.5;
            if (q <= 1) {
               double x = hand[0] + (tx - hand[0]) * q, yy = hand[1] + (ty - hand[1]) * q + Math.sin(q * Math.PI) * 1.5, zz = hand[2] + (tz - hand[2]) * q;
               m.glow(true);
               m.color(0xFFFFFFFF);
               m.sprite(x, yy, zz, 0.9, t * 0.02, FIRE_CHARGE, 0, 0, 16, 16);
               m.glow(false);
               for (int s = 1; s < 6; s++) {
                  double qq = Math.max(0, q - s * 0.04);
                  m.color(Mesh.argb(180 - s * 30, 0x504848));
                  m.sprite(hand[0] + (tx - hand[0]) * qq, hand[1] + (ty - hand[1]) * qq + Math.sin(qq * Math.PI) * 1.5, hand[2] + (tz - hand[2]) * qq,
                     0.5 + s * 0.1, s, SMOKE[s * 2], 0, 0, 16, 16);
               }
            } else {
               double e = (q - 1) / 0.15;
               m.color(0xFFFFFFFF);
               m.sprite(tx, ty + 0.5, tz, 2.2, 0, BoaScene.BOOM[Math.min(15, (int)(e * 16))], 0, 0, 32, 32).bias = -1F;
               c.shake = Math.max(c.shake, 0.8 * (1 - e));
            }
         }
      }
      m.color(0xFFFFFFFF);
   }

   // ---- Plhlegblast: Riesen-Tintenfisch aus dem Lava-Geysir

   static void plhleg(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      // Geysir bricht aus, dann taucht er auf
      double gey = (t - 0) / 900.0;
      geyser(c, 0, z, gey, 7);
      double emerge = ease((t - 500.0) / 1100.0);
      double y = -6.0 + 4.6 * emerge + 0.25 * Math.sin(ts * 1.3);
      McModel.Pose p = new McModel.Pose();
      // Tentakel peitschen (Vanilla: xRot = tentacleAngle)
      double base = 0.35 + 0.25 * Math.sin(ts * 3.2);
      for (int k = 0; k < 3; k++) {
         base += 0.6 * hump(c.atk(k));
      }
      for (int i = 0; i < 8; i++) {
         p.rot("tentacle" + i, base * (0.8 + 0.2 * Math.sin(ts * 4 + i)), 0, 0);
      }
      m.clipY = clip(c);
      begin(c, 0, y, z, ts * 0.3);
      m.scale(3.3);
      // Tintenfisch schwimmt leicht gekippt
      m.translate(0, 0.6, 0);
      m.rotX(0.25 * Math.sin(ts * 0.9));
      m.translate(0, -0.6, 0);
      model("squid").render(m, SQUID, p);
      target(c, 0, 1.0, 0.1);
      end(c);
      m.clipY = Double.NaN;
      lavaRing(c, c.tx, z + c.oz, 2.4, t);
      // weitere Geysire bei Angriffen
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a >= 0) {
            geyser(c, (k - 1) * 4.5 + c.side * 1.5, z - 2.5 + k, a * 1.3, 6);
            if (a > 0.1 && a < 0.4) {
               c.shake = Math.max(c.shake, 0.5);
            }
         }
      }
   }

   /** Lava-Geysir: Fontäne aus Lava-Funken, Flammen und Rauch; e = 0–1. */
   static void geyser(C c, double x, double z, double e, double h) {
      if (e < 0 || e > 1) {
         return;
      }
      Mesh m = c.m;
      Random r = new Random((long)(x * 13 + z * 7));
      double up = hump(e);
      m.glow(true);
      for (int i = 0; i < 46; i++) {
         double q = r.nextDouble();
         double y = q * h * up;
         double rad = 0.35 + q * 0.6;
         double a = r.nextDouble() * 6.28 + c.ts * 3;
         m.color(Mesh.argb((int)(255 * up), i % 3 == 0 ? 0xFFE070 : 0xFF6A1A));
         m.sprite(x + Math.cos(a) * rad, y, z + Math.sin(a) * rad, 0.4 + 0.5 * (1 - q), a, i % 2 == 0 ? LAVA_P : FLAME, 0, 0, 8, 8);
      }
      m.glow(false);
      for (int i = 0; i < 10; i++) {
         double q = r.nextDouble();
         m.color(Mesh.argb((int)(140 * up), 0x3A2A28));
         m.sprite(x + (r.nextDouble() - 0.5) * 2, h * up * (0.6 + q * 0.6), z + (r.nextDouble() - 0.5) * 2, 1.4 + q, i, SMOKE[i], 0, 0, 16, 16);
      }
      m.color(0xFFFFFFFF);
   }

   // ---- Ragnarok: Skelettpferd mit Reiter (Ragnarok-Skin)

   static void ragnarok(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      // landet mit Feuer auf der Insel, springt bei Angriffen (5 Sprünge über die Szene verteilt)
      double land = ease((t - 0.0) / 900.0);
      double y = 0.6 + 8 * (1 - land) * (1 - land);
      double jump = 0, rear = 0;
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a >= 0) {
            jump = 2.2 * hump(a);
            rear = 0.5 * hump(Math.min(1, a * 2));
         }
      }
      y += jump;
      double gallop = c.active() ? ts * 9 : 0;
      McModel.Pose hp = new McModel.Pose();
      double lg = c.active() ? 0.35 : 0;
      hp.rot("right_front_leg", Math.cos(gallop) * lg - rear, 0, 0);
      hp.rot("left_front_leg", -Math.cos(gallop) * lg - rear, 0, 0);
      hp.rot("right_hind_leg", -Math.cos(gallop) * lg, 0, 0);
      hp.rot("left_hind_leg", Math.cos(gallop) * lg, 0, 0);
      hp.rot("head_parts", 0.2 * Math.sin(ts * 2) - rear * 0.6, 0, 0);
      hp.rot("tail", 0.3 + 0.2 * Math.sin(ts * 3), 0, 0.2 * Math.sin(ts * 2));
      begin(c, 0, y, z, 0.45 * Math.sin(ts * 0.7));
      m.scale(1.3);
      m.push();
      // Aufbäumen um die Hinterbeine
      m.translate(0, 0, -0.6);
      m.rotX(-rear);
      m.translate(0, 0, 0.6);
      model("horse").render(m, HORSE, hp);
      // Reiter: sitzt, Beine nach vorne
      McModel.Pose rp = idle(new McModel.Pose(), ts);
      rp.rot("right_leg", -1.41, 0.31, 0.07);
      rp.rot("left_leg", -1.41, -0.31, -0.07);
      rp.rot("right_arm", -0.6 - 1.8 * hump(c.atk(1)), 0, 0);
      rp.rot("left_arm", -0.5, 0, 0);
      m.push();
      m.translate(0, 0.62, -0.18);
      player(c, RAGNAROK, rp);
      target(c, 0, 1.2, 0);
      m.pop();
      m.pop();
      end(c);
      // Feuerwellen (Ringe aus Flammen) bei jeder Landung, Blitz beim zweiten Sprung, Terrakotta fliegt hoch
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a < 0.5) {
            continue;
         }
         double e = (a - 0.5) / 0.5;
         for (int i = 0; i < 28; i++) {
            double ang = i / 28.0 * Math.PI * 2;
            double rr = 1 + e * 7;
            m.glow(true);
            m.color(Mesh.argb((int)(255 * (1 - e)), 0xFFFFFF));
            m.sprite(Math.cos(ang) * rr, 0.6 + 0.3 * Math.sin(i), z + Math.sin(ang) * rr * 0.7, 0.7, ang, FLAME, 0, 0, 8, 8);
            m.glow(false);
         }
         if (e < 0.25) {
            c.shake = Math.max(c.shake, 0.7);
         }
         if (k == 1 && e < 0.2) {
            bolt(m, c.tx + 0.3, z, 4242, t);
            c.fr.flash = Math.max(c.fr.flash, 0.4 * (1 - e / 0.2));
            c.fr.flashRgb = 0xFFE0C0;
         }
         Random r = new Random(k * 5L + 1);
         for (int b = 0; b < 5; b++) {
            double vx = (r.nextDouble() - 0.5) * 6, vy = 4 + r.nextDouble() * 3, vz = (r.nextDouble() - 0.5) * 4;
            double ee = e * 1.2;
            double by = 0.5 + vy * ee - 9 * ee * ee;
            if (by < 0) {
               continue;
            }
            m.push();
            m.translate(vx * ee, by, z + vz * ee);
            m.rotY(ee * 5 + b);
            m.rotX(ee * 4);
            m.color(0xFFFFFFFF);
            m.cube(-0.3, -0.3, -0.3, 0.6, 0.6, 0.6, TERRACOTTA, TERRACOTTA, 0, 0, 16, 16, 63);
            m.pop();
         }
      }
      // brennende Hufe
      if (c.active()) {
         Random r = new Random(t / 80);
         for (int i = 0; i < 8; i++) {
            m.color(0xFFFFFFFF);
            m.sprite(c.tx + (r.nextDouble() - 0.5) * 1.6, y + r.nextDouble() * 0.5, z + (r.nextDouble() - 0.5) * 2, 0.3, i, FLAME, 0, 0, 8, 8);
         }
      }
      m.color(0xFFFFFFFF);
   }

   // ---- Fiery Scuttler: unsichtbarer Armor Stand mit Kopf – watschelt über die Insel

   static void scuttler(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      double walk = c.active() ? ts * 6 : 0;
      double x = 1.2 * Math.sin(ts * 0.9) * (c.active() ? 1 : 0);
      double hop = Math.abs(Math.sin(walk)) * 0.25;
      for (int k = 0; k < 3; k++) {
         hop += 1.2 * hump(c.atk(k));
      }
      double emerge = ease((t - 100.0) / 900.0);
      double y = 0.6 + (-2.0) * (1 - emerge) + hop;
      begin(c, x, y, z, 0.4 * Math.sin(walk * 0.5));
      m.translate(0, 0.62, 0);
      m.rotZ(0.12 * Math.sin(walk));
      m.head(SCUTTLER, 0.95, true);
      target(c, 0, 0, 0);
      end(c);
      // Flammen-Spur und Funken
      Random r = new Random(t / 70);
      m.glow(true);
      for (int i = 0; i < 12; i++) {
         m.color(0xFFFFFFFF);
         m.sprite(c.tx + (r.nextDouble() - 0.5) * 1.2, c.ty - 0.4 + r.nextDouble() * 1.4, c.tz + (r.nextDouble() - 0.5) * 1.2, 0.18, i, FLAME, 0, 0, 8, 8);
      }
      m.glow(false);
      // Angriff: speit Lava-Kleckse
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a < 0) {
            continue;
         }
         for (int i = 0; i < 6; i++) {
            double q = a * 1.4 - i * 0.07;
            if (q < 0 || q > 1) {
               continue;
            }
            double tx = c.camX + (i - 3) * 0.4, tz = c.camZ + 1.2;
            m.color(0xFFFFFFFF);
            m.sprite(c.tx + (tx - c.tx) * q, c.ty + (c.camY - 0.8 - c.ty) * q + Math.sin(q * Math.PI), c.tz + (tz - c.tz) * q, 0.35, i, LAVA_P, 0, 0, 8, 8);
         }
      }
      m.color(0xFFFFFFFF);
   }

   // ---- Grim Reaper: Spieler-NPC mit Eisenhacke (Sense), schwebt übers Wasser

   static void reaper(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      double appear = smooth((t - 100.0) / 900.0);
      double y = -0.3 + 0.25 * Math.sin(ts * 1.6);
      McModel.Pose p = idle(new McModel.Pose(), ts);
      double swing = 0;
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a >= 0) {
            swing = a < 0.45 ? -2.6 * smooth(a / 0.45) : -2.6 + 3.2 * smooth((a - 0.45) / 0.2);
         }
      }
      p.rot("right_arm", swing - 0.4, 0, 0);
      p.rot("left_arm", -0.3, 0, 0);
      p.rot("right_leg", 0.15, 0, 0.05);
      p.rot("left_leg", -0.1, 0, -0.05);
      p.rot("head", 0.15, 0, 0);
      p.attach("right_arm", mm -> held(mm, HOE, 18, -0.2));
      c.fade = Math.min(c.fade, appear);
      begin(c, 0, y, z, 0.2 * Math.sin(ts * 0.5));
      player(c, REAPER, p);
      target(c, 0, 1.25, 0);
      end(c);
      // Seelen kreisen um ihn, Sensen-Hieb (Sweep)
      for (int i = 0; i < 6; i++) {
         double a = i / 6.0 * Math.PI * 2 + ts * 1.6;
         double life = (ts * 0.8 + i / 6.0) % 1.0;
         m.color(Mesh.argb((int)(220 * hump(life) * c.fade), 0xFFFFFF));
         m.sprite(c.tx + Math.cos(a) * 1.3, c.ty - 0.6 + life * 1.6, c.tz + Math.sin(a) * 1.3, 0.35, 0, SOUL[(int)(life * 10.99)], 0, 0, 16, 16);
      }
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a > 0.45 && a < 0.8) {
            double e = (a - 0.45) / 0.35;
            m.color(Mesh.argb((int)(230 * (1 - e)), 0xC8B0FF));
            m.sprite(c.tx, c.ty, c.tz - 1.2, 3.2, 0, SWEEP[Math.min(7, (int)(e * 8))], 0, 0, 32, 32).bias = -0.5F;
            c.shake = Math.max(c.shake, 0.5 * (1 - e));
         }
      }
      m.color(0xFFFFFFFF);
   }

   // ---- Phantom Fisher: Spieler-NPC mit Angel, wirft die Leine aus, teleportiert

   static void phantom(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      double appear = smooth((t - 200.0) / 700.0);
      // teleportiert nach jedem Angriff
      double x = 0;
      for (int k = 0; k < 3; k++) {
         if (c.t > ATK[k] + ATK_LEN && (c.miss < 0 || ATK[k] < c.miss) && (c.level < 3 || ATK[k] < dieAt())) {
            x = (k % 2 == 0 ? -1.2 : 1.0);
         }
      }
      double y = -0.35 + 0.15 * Math.sin(ts * 1.4);
      McModel.Pose p = idle(new McModel.Pose(), ts);
      double cast = 0;
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a >= 0) {
            cast = a < 0.35 ? -2.4 * smooth(a / 0.35) : -2.4 + 1.6 * smooth((a - 0.35) / 0.15);
         }
      }
      p.rot("right_arm", cast - 0.5, 0, 0);
      p.rot("head", 0.1, 0, 0);
      p.attach("right_arm", mm -> held(mm, ROD, 18, 0.3));
      c.fade = Math.min(c.fade, appear * (0.82 + 0.18 * Math.sin(ts * 9)));
      begin(c, x, y, z, 0);
      player(c, PHANTOM, p);
      double[] tip = m.at(-0.45, 2.4, 0.9);
      target(c, 0, 1.25, 0);
      end(c);
      // Angelschnur zur Kamera + Phantom-Funken
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a > 0.45) {
            double e = Math.min(1, (a - 0.45) / 0.25);
            double hx = c.camX + 0.4, hy = c.camY - 0.9, hz = c.camZ + 1.6;
            double ex = tip[0] + (hx - tip[0]) * e, ey = tip[1] + (hy - tip[1]) * e - Math.sin(e * Math.PI) * 0.6, ez = tip[2] + (hz - tip[2]) * e;
            m.color(0xFF101010);
            m.face(new double[]{tip[0], tip[1], tip[2]}, new double[]{tip[0] + 0.015, tip[1] + 0.015, tip[2]}, new double[]{ex, ey, ez}, Tex.WHITE, 0, 0, 16, 16, true);
            m.color(0xFFFFFFFF);
            m.sprite(ex, ey, ez, 0.2, 0, HOOK, 0, 0, 8, 8);
         }
      }
      Random r = new Random(t / 100);
      for (int i = 0; i < 8; i++) {
         m.color(Mesh.argb((int)(200 * c.fade), 0x6AC8FF));
         m.sprite(c.tx + (r.nextDouble() - 0.5) * 1.4, c.ty - 1 + r.nextDouble() * 2, c.tz + (r.nextDouble() - 0.5), 0.14, 0, SOUL[r.nextInt(11)], 0, 0, 16, 16);
      }
      m.color(0xFFFFFFFF);
   }

   // ---- Yeti: Spieler-NPC, wirft Schnee- und Eisbrocken

   static void yeti(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      double emerge = ease((t - 100.0) / 1100.0);
      double y = -2.3 + 1.7 * emerge + 0.08 * Math.sin(ts * 1.5);
      McModel.Pose p = idle(new McModel.Pose(), ts);
      double throwA = 0;
      int thr = -1;
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a >= 0) {
            thr = k;
            throwA = a;
         }
      }
      double arms = thr < 0 ? 0 : (throwA < 0.4 ? -2.8 * smooth(throwA / 0.4) : -2.8 + 2.2 * smooth((throwA - 0.4) / 0.15));
      p.rot("right_arm", arms, 0, -0.2 * (arms < 0 ? 1 : 0));
      p.rot("left_arm", arms, 0, 0.2 * (arms < 0 ? 1 : 0));
      p.rot("head", 0.1 * Math.sin(ts * 0.9), 0.2 * Math.sin(ts * 0.4), 0);
      begin(c, 0, y, z, 0.15 * Math.sin(ts * 0.6));
      m.scale(1.25);
      player(c, YETI, p);
      double[] over = m.at(0, 2.6, 0.1);
      target(c, 0, 1.25, 0);
      end(c);
      lavaRing(c, c.tx, z + c.oz, 1.0, t);
      // Brocken: über dem Kopf, dann zur Kamera, zerschellt
      if (thr >= 0) {
         Tex b = thr == 1 ? PACKED : SNOW;
         if (throwA < 0.45) {
            double s = smooth(throwA / 0.2) * 1.2;
            m.color(0xFFFFFFFF);
            m.cube(over[0] - s / 2, over[1] - s / 2 + 0.3, over[2] - s / 2, s, s, s, b, b, 0, 0, 16, 16, 63);
         } else {
            double q = (throwA - 0.45) / 0.4;
            double tx = c.camX - 0.6, ty = c.camY - 0.3, tz = c.camZ + 1.4;
            if (q < 1) {
               double x = over[0] + (tx - over[0]) * q, yy = over[1] + (ty - over[1]) * q + Math.sin(q * Math.PI) * 1.6, zz = over[2] + (tz - over[2]) * q;
               m.push();
               m.translate(x, yy, zz);
               m.rotX(q * 7);
               m.rotY(q * 4);
               m.color(0xFFFFFFFF);
               m.cube(-0.6, -0.6, -0.6, 1.2, 1.2, 1.2, b, b, 0, 0, 16, 16, 63);
               m.pop();
            } else {
               double e = (q - 1) / 0.375;
               Random r = new Random(thr);
               for (int i = 0; i < 16; i++) {
                  m.color(Mesh.argb((int)(255 * Math.max(0, 1 - e)), 0xFFFFFF));
                  m.sprite(tx + (r.nextDouble() - 0.5) * 3 * e, ty + (r.nextDouble() - 0.5) * 2 * e - e, tz, 0.09, i, b, 4, 4, 8, 8);
               }
               c.shake = Math.max(c.shake, 0.9 * Math.max(0, 1 - e));
               c.fr.flash = Math.max(c.fr.flash, 0.3 * Math.max(0, 1 - e * 3));
               c.fr.flashRgb = 0xFFFFFF;
            }
         }
      }
      m.color(0xFFFFFFFF);
   }

   // ---- Reindrake: Ender Dragon über Jerry's Workshop

   static void drake(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      double arrive = ease(t / 1600.0);
      double x = Math.sin(ts * 0.55) * 4 * (c.active() ? 1 : 0.3);
      double y = 5.5 + 1.0 * Math.sin(ts * 1.1) + 12 * (1 - arrive);
      double zz = z + 8 * (1 - arrive);
      // stürzt beim Angriff herab
      for (int k = 0; k < 3; k++) {
         y -= 2.5 * hump(c.atk(k));
      }
      if (c.die > 0) {
         // Ender-Dragon-Tod: schwebt hoch und zerfällt in Licht
         y += 2 * c.die;
      }
      McModel.Pose p = new McModel.Pose();
      double flap = ts * 4.5;
      double w = c.die > 0 ? 0 : Math.sin(flap);
      p.set("right_wing", 0.125 - Math.cos(flap) * 0.2, 0, -(w * 0.6 + 0.15));
      p.set("left_wing", 0.125 - Math.cos(flap) * 0.2, 0, w * 0.6 + 0.15);
      p.rot("right_wing_tip", 0, 0, -(Math.sin(flap + 2) + 0.5) * 0.6);
      p.rot("left_wing_tip", 0, 0, (Math.sin(flap + 2) + 0.5) * 0.6);
      double jaw = 0;
      for (int k = 0; k < 3; k++) {
         jaw = Math.max(jaw, 0.6 * hump(c.atk(k)));
      }
      p.rot("jaw", jaw, 0, 0);
      double tailSw = 0.12;
      for (int i = 0; i < 12; i++) {
         p.rot("tail" + i, 0.03 * Math.sin(ts * 2 - i * 0.5), tailSw * Math.sin(ts * 1.4 - i * 0.4), 0);
      }
      // Dragon-Tod: keine Kippen, sondern Lichtstrahlen
      double die = c.die;
      c.die = 0;
      begin(c, x, y, zz, 0.25 * Math.sin(ts * 0.55 + 1));
      c.die = die;
      m.scale(0.85);
      m.rotX(-0.12 + 0.05 * Math.sin(ts * 1.1));
      McModel d = model("dragon");
      d.render(m, DRAGON, p);
      int i0 = m.quads.size();
      m.glow(true);
      d.render(m, DRAGON_EYES, p);
      m.glow(false);
      for (int i = i0; i < m.quads.size(); i++) {
         m.quads.get(i).bias = -0.02F;
      }
      double[] mouth = m.at(0, 0.5, 5.2);
      target(c, 0, 0.4, 1.0);
      end(c);
      c.lookUp = (y - 5.5) * 0.6;
      // Feueratem (Reindrake speit Feuer) bei Angriffen
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a < 0.2 || a > 0.9) {
            continue;
         }
         Random r = new Random(k);
         for (int i = 0; i < 40; i++) {
            double q = ((a - 0.2) * 2.4 + i / 40.0) % 1.0;
            double tx = c.camX + (r.nextDouble() - 0.5) * 3, ty = 0.1, tz = c.camZ + 4 + r.nextDouble() * 3;
            m.glow(true);
            m.color(Mesh.argb((int)(255 * (1 - q * 0.6)), 0xFFFFFF));
            m.sprite(mouth[0] + (tx - mouth[0]) * q, mouth[1] + (ty - mouth[1]) * q, mouth[2] + (tz - mouth[2]) * q, 0.4 + q * 1.4, i, FLAME, 0, 0, 8, 8);
            m.glow(false);
         }
         c.shake = Math.max(c.shake, 0.35);
      }
      // Tod: Lichtstrahlen aus dem Körper
      if (c.die > 0) {
         double e = (t - dieAt()) / 1000.0;
         m.glow(true);
         Random r = new Random(12);
         for (int i = 0; i < 18; i++) {
            double a1 = r.nextDouble() * 6.28 + e, a2 = r.nextDouble() * 3.14;
            double len = (3 + r.nextDouble() * 6) * Math.min(1, e * 1.5);
            double dx = Math.cos(a1) * Math.sin(a2) * len, dy = Math.cos(a2) * len, dz = Math.sin(a1) * Math.sin(a2) * len;
            m.color(Mesh.argb((int)(200 * Math.max(0, 1 - e * 0.7)), i % 2 == 0 ? 0xFFFFFF : 0xE070FF));
            m.face(new double[]{c.tx, c.ty, c.tz}, new double[]{c.tx + 0.05, c.ty + 0.05, c.tz},
               new double[]{c.tx + dx - 0.4, c.ty + dy, c.tz + dz}, Tex.WHITE, 0, 0, 16, 16, true).bias = -0.5F;
         }
         m.glow(false);
         m.color(0xFFFFFFFF);
      }
   }

   // ---- Great White Shark: Fishing-Festival-Teich (Marina). Du stehst auf dem Steg und angelst, eine Haiflosse
   // zieht Kreise um deine Pose und stößt dreimal zu. Biss = Pose wird runtergerissen, kein Biss = die Flosse dreht ab
   // und taucht weg. Drei Bisse: der Hai schießt aus dem Teich und springt dir ins Gesicht.
   static final double BX = 0.35, BZ = 6.6;
   /** Dauer des Jackpot-Sprungs (Auftauchen an der Angel + Reinziehen). */
   static final double JUMP_MS = 1100.0;

   /** Sprung des Hais ins Gesicht: 0..1 (nur Jackpot). */
   static double sharkJump(C c) {
      if (c.level < 3 || c.show) {
         return -1;
      }
      double e = (c.t - ATT[2] - 350.0) / JUMP_MS;
      return e < 0 ? -1 : Math.min(1, e);
   }

   static void pond(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      int f = (int)(t / 100L % 32L);
      // Boden: Gras, Sand-Ufer, Teich (Ellipse) mit Grund
      for (int z = -2; z < 34; ) {
         int b = z < 16 ? 1 : 2;
         double hw = 7 + Math.max(0, z) * 1.2;
         for (int x = (int)Math.floor(-hw); x < hw; x += b) {
            double cx = x + b / 2.0, cz = z + b / 2.0;
            double d = Math.hypot((cx - 0.3) / 5.2, (cz - 7.2) / 5.8);
            double n = rnd(x, z);
            if (d < 1.0) {
               // Wasser wie in Minecraft: deckender Grund (überlappt → keine Lücken), darüber die Vanilla-Wassertextur
               // mit Standard-Biom-Farbe, alle Kacheln dasselbe Animationsbild und dieselbe Deckkraft
               m.color(0xFF000000 | Mesh.lerpRgb(0x2A55A8, 0x1C3C80, Math.min(1, (1 - d) * 1.4)));
               m.flat(x - 0.02, -0.02, z - 0.02, b + 0.04, b + 0.04, Tex.WHITE, 0, 0, 16, 16, false).bias = 0.5F;
               m.color(Mesh.argb(200, 0x3F76E4));
               m.flat(x, 0, z, b, b, WATER, 0, f * 16, 16, f * 16 + 16, false);
            } else {
               // Land als echte Blöcke (Oberkante 0.15): am Wasser Sand, sonst Gras; am Teichrand sieht man die
               // Blockseiten wie beim Blick auf einen MC-Teich
               boolean sand = d < 1.13;
               boolean edge = d < 1.35;
               if (edge) {
                  column(m, x, -1.0, z, b, 1.15, b, sand ? SAND : DIRT, sand ? SAND : DIRT, 0xFFFFFFFF);
               }
               if (sand) {
                  if (!edge) {
                     m.color(0xFFFFFFFF);
                     m.flat(x, 0.15, z, b, b, SAND, 0, 0, 16, 16, false);
                  }
               } else {
                  m.color(0xFF000000 | Mesh.lerpRgb(0x79C05A, 0x6AB04C, n));
                  m.flat(x, edge ? 0.152 : 0.15, z, b, b, GRASS_TOP, 0, 0, 16, 16, false);
               }
            }
         }         z += b;
      }
      // Steg vom Ufer zur Kamera
      for (int i = 0; i < 4; i++) {
         column(m, -0.7, 0.0, -1.5 + i, 1.4, 0.22, 1, PLANKS, PLANKS, i % 2 == 0 ? 0xFFFFFFFF : 0xFFE6E0D6);
      }
      for (int sd = -1; sd <= 1; sd += 2) {
         column(m, sd * 0.68 - 0.1, -0.9, 1.3, 0.2, 1.3, 0.2, OAK_LOG, OAK_TOP, 0xFFFFFFFF);
      }
      // Seerosen, Schilf, Blumen
      Tex lily = Tex.block("lily_pad"), cane = Tex.block("sugar_cane");
      // Seerosen: mit Mindestabstand (nicht mehr übereinander), sortiert immer über dem Wasser, wiegen leicht
      List<double[]> pads = new ArrayList<>();
      for (int k = 0; k < 40 && pads.size() < 8; k++) {
         double a = rnd(k, 81) * 6.28, rr = 0.35 + rnd(k, 82) * 0.5;
         double x = 0.3 + Math.cos(a) * 5.2 * rr, z = 7.2 + Math.sin(a) * 5.8 * rr;
         if (Math.hypot(x - BX, z - BZ) < 1.8 || z < 3.0 || Math.abs(x) < 1.2 && z < 6.0) {
            continue;
         }
         boolean free = true;
         for (double[] p : pads) {
            if (Math.hypot(p[0] - x, p[1] - z) < 1.35) {
               free = false;
               break;
            }
         }
         if (free) {
            pads.add(new double[]{x, z, a, 0.8 + rnd(k, 79) * 0.35, k});
         }
      }
      for (double[] p : pads) {
         int k = (int)p[4];
         double sz = p[3];
         m.color(0xFF000000 | Mesh.lerpRgb(0x208030, 0x3A8F2A, rnd(k, 78)));
         m.push();
         m.translate(p[0], 0.025, p[1]);
         m.rotY(p[2] + 0.08 * Math.sin(ts * 0.9 + k));
         m.flat(-sz / 2, 0, -sz / 2, sz, sz, lily, 0, 0, 16, 16, false).bias = -0.25F;
         m.pop();
      }
      // Lichtglitzern auf dem Wasser und gelegentliche Ringe (Insekten/Fische)
      for (int k = 0; k < 14; k++) {
         double gx = 0.3 + (rnd(k, 70) - 0.5) * 8.0, gz = 4.0 + rnd(k, 71) * 8.5;
         if (Math.hypot((gx - 0.3) / 5.2, (gz - 7.2) / 5.8) > 0.9) {
            continue;
         }
         double tw = Math.sin(ts * (2.0 + rnd(k, 72) * 2.5) + k * 1.7);
         if (tw > 0.55) {
            m.color(Mesh.argb((int)(200 * (tw - 0.55) / 0.45), 0xFFFFFF));
            m.sprite(gx + 0.15 * Math.sin(ts * 0.4 + k), 0.04, gz, 0.16, 0, BoaScene.GLOW, 0, 0, 8, 8).bias = -0.3F;
         }
      }
      for (int k = 0; k < 2; k++) {
         double ph = (ts / 2.2 + k * 0.5) % 1.0;
         long cyc = (long)Math.floor(ts / 2.2 + k * 0.5);
         double rx = 0.3 + (rnd((int)cyc, 60 + k) - 0.5) * 6.0, rz = 5.0 + rnd((int)cyc, 62 + k) * 6.0;
         if (Math.hypot(rx - BX, rz - BZ) > 1.8) {
            ripple(m, rx, rz, 0.2 + ph * 0.9, (int)(150 * (1 - ph)));
         }
      }
      for (int k = 0; k < 26; k++) {
         double a = k / 26.0 * 6.28 + rnd(k, 83) * 0.2;
         double x = 0.3 + Math.cos(a) * 5.2 * 1.05, z = 7.2 + Math.sin(a) * 5.8 * 1.05;
         if (z < 3.5) {
            continue;
         }
         boolean reed = rnd(k, 84) < 0.45;
         m.color(reed ? 0xFF91BD59 : 0xFF79C05A);
         m.cross(x, 0.1, z, 0.9, reed ? 1.6 + rnd(k, 85) : 0.9, reed ? cane : SGRASS, k);
      }
      for (int k = 0; k < 40; k++) {
         int sd = k % 2 == 0 ? -1 : 1;
         double x = sd * (5.5 + rnd(k, 86) * 9), z = rnd(k, 87) * 22 - 1;
         double n = rnd(k, 88);
         m.color(n < 0.6 ? 0xFF79C05A : 0xFFFFFFFF);
         m.cross(x, 0.15, z, 0.9, 0.9, n < 0.6 ? SGRASS : (n < 0.8 ? POPPY : DANDELION), k);
      }
      // Eichen rund um den Teich
      for (int k = 0; k < 10; k++) {
         double a = Math.PI * (0.05 + k / 9.0 * 0.9);
         double x = Math.cos(a) * (9 + rnd(k, 89) * 4), z = 7.5 + Math.sin(a) * (9 + rnd(k, 90) * 5);
         double h = 4 + rnd(k, 91) * 2;
         column(m, x - 0.5, 0.15, z - 0.5, 1, h, 1, OAK_LOG, OAK_TOP, 0xFFFFFFFF);
         BoaScene.leafBlob(m, x - 2.5, h - 1, z - 2.5, 5, 2, 5, OAK_LEAF, 0xFF000000 | 0x59AE30);
         BoaScene.leafBlob(m, x - 1.5, h + 1, z - 1.5, 3, 1, 3, OAK_LEAF, 0xFF000000 | 0x59AE30);
      }
      // Fishing-Festival-Wimpel zwischen zwei Masten
      int[] wool = {0xB02E26, 0xF9FFFE, 0x3C44AA, 0xFED83D};
      for (int sd = -1; sd <= 1; sd += 2) {
         column(m, sd * 6.5 - 0.1, 0.15, 12.5, 0.2, 4.2, 0.2, Tex.block("stripped_oak_log"), OAK_TOP, 0xFFFFFFFF);
      }
      for (int i = 0; i < 13; i++) {
         double x = -6.5 + i * 13.0 / 12, sag = 0.9 * (1 - Math.pow((i - 6) / 6.0, 2));
         double sw = 0.08 * Math.sin(ts * 2.4 + i);
         m.color(0xFF000000 | wool[i % 4]);
         m.face(new double[]{x - 0.32, 4.25 - sag, 12.6}, new double[]{x + 0.32, 4.25 - sag, 12.6}, new double[]{x - 0.32 + sw, 3.75 - sag, 12.6 + sw},
            Tex.block("white_wool"), 0, 0, 16, 8, true);
      }
      m.color(0xFFFFFFFF);
   }

   static void shark(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      if (c.show) {
         McModel.Pose p = new McModel.Pose();
         begin(c, 0, 0, c.s.dist, 0);
         player(c, SHARK, p);
         end(c);
         return;
      }
      double jump = sharkJump(c);
      double[] mouth = jump >= 0 ? sharkHooked(c, jump) : null;
      // ---- Pose (Bobber): schaukelt, wird bei jedem Biss runtergerissen
      double by = 0.03 * Math.sin(ts * 3.1), bdip = 0;
      for (int k = 0; k < 3; k++) {
         if (k < c.hits) {
            double e = (t - ATT[k]) / 650.0;
            if (e >= 0 && e < 1) {
               bdip = Math.max(bdip, Math.sin(Math.min(1, e * 3) * Math.PI / 2) * (1 - smooth((e - 0.5) * 2)));
            }
         }
         double e = (t - (ATK[k] + 250)) / 300.0;
         if (e >= 0 && e < 1 && (c.miss < 0 || ATK[k] < c.miss)) {
            by -= 0.06 * Math.sin(e * Math.PI * 3);
         }
      }
      if (jump >= 0) {
         bdip = 1;
      }
      by -= 0.45 * bdip;
      double bx = BX + 0.05 * Math.sin(ts * 1.7);
      // Rute (unten rechts) + Schnur
      double[] hand = {c.camX - 0.55, c.camY - 0.5, c.camZ + 1.4};
      double[] tip = {c.camX - 0.6, c.camY + 0.35, c.camZ + 3.4 + 0.08 * bdip};
      int seg = 8;
      for (int i = 0; i < seg; i++) {
         double a = i / (double)seg, b2 = (i + 1) / (double)seg, w = 0.035 - 0.02 * a;
         double[] p0 = lerp3(hand, tip, a), p1 = lerp3(hand, tip, b2);
         p0[1] -= 0.25 * bdip * a * a;
         p1[1] -= 0.25 * bdip * b2 * b2;
         m.color(0xFF000000 | (i % 3 == 0 ? 0x3A2A18 : 0x6B4A2B));
         m.face(new double[]{p0[0] - w, p0[1], p0[2]}, new double[]{p0[0] + w, p0[1], p0[2]}, new double[]{p1[0] - w, p1[1], p1[2]}, Tex.WHITE, 0, 0, 16, 16, true);
      }
      tip[1] -= 0.25 * bdip;
      double[] bob = mouth != null ? mouth : new double[]{bx, by + 0.1, BZ};
      for (int i = 0; i < 10; i++) {
         double a = i / 10.0, b2 = (i + 1) / 10.0;
         double[] p0 = lerp3(tip, bob, a), p1 = lerp3(tip, bob, b2);
         double slack = 0.5 * (1 - bdip);
         p0[1] -= slack * Math.sin(a * Math.PI);
         p1[1] -= slack * Math.sin(b2 * Math.PI);
         m.color(0xC0E8E8E8);
         m.face(new double[]{p0[0] - 0.008, p0[1], p0[2]}, new double[]{p0[0] + 0.008, p0[1], p0[2]}, new double[]{p1[0] - 0.008, p1[1], p1[2]}, Tex.WHITE, 0, 0, 16, 16, true);
      }
      if (by > -0.3) {
         m.color(0xFFFFFFFF);
         m.cube(bx - 0.09, by - 0.05, BZ - 0.09, 0.18, 0.1, 0.18, Tex.block("white_wool"), Tex.block("white_wool"), 0, 0, 16, 16, 63);
         m.color(0xFFD02A20);
         m.cube(bx - 0.09, by + 0.05, BZ - 0.09, 0.18, 0.1, 0.18, Tex.block("white_wool"), Tex.block("white_wool"), 0, 0, 16, 16, 63);
         m.color(0xFFFFFFFF);
         ripple(m, bx, BZ, 0.28 + 0.04 * Math.sin(ts * 3.1), 110);
      }
      // ---- Flosse: kreist um die Pose, Radius wird enger; Anlauf auf die Pose bei jedem Versuch
      double ang = 0.9 * ts + (c.side < 0 ? Math.PI : 0), rad = 4.2 - 2.4 * smooth(t / 2200.0), fy = 0;
      double start = smooth((t - 300.0) / 900.0);
      fy = -0.9 * (1 - start);
      for (int k = 0; k < 3; k++) {
         long a0 = ATK[k], a1 = ATT[k];
         boolean miss = k == c.hits && c.miss >= 0;
         if (k > c.hits || miss && t > a1 + 1200) {
            continue;
         }
         if (t >= a0 && t < a1) {
            double p = smooth((t - a0) / (double)(a1 - a0));
            rad *= 1 - (miss ? 0.75 : 1) * p;
         } else if (t >= a1 && t < a1 + 700) {
            double p = (t - a1) / 700.0;
            if (miss) {
               rad = rad * 0.25 + 3.5 * smooth(p);
            } else {
               rad *= smooth(p);
               fy -= 0.9 * Math.sin(Math.min(1, p * 1.6) * Math.PI);
            }
         }
      }
      if (c.esc > 0) {
         fy -= 1.2 * c.esc;
         rad += 2 * c.esc;
      }
      if (jump >= 0) {
         fy = -2;
      }
      double fx = BX + Math.cos(ang) * rad, fz = BZ + Math.sin(ang) * rad * 0.8;
      // Schwimmrichtung = Tangente
      double dx = -Math.sin(ang) * rad, dz = Math.cos(ang) * rad * 0.8;
      double head = Math.atan2(dx, dz);
      if (fy > -0.75) {
         fin(m, fx, fy, fz, head, ts);
         // Bugwelle + Kielwasser
         for (int i = 0; i < 14; i++) {
            double bk = i * 0.07;
            double wa = ang - bk, wr = rad + 0.02 * i;
            double wx = BX + Math.cos(wa) * wr, wz = BZ + Math.sin(wa) * wr * 0.8;
            double al = (1 - i / 14.0) * Math.max(0, Math.min(1, (fy + 0.75) / 0.5));
            for (int sd = -1; sd <= 1; sd += 2) {
               m.color(Mesh.argb((int)(200 * al), 0xFFFFFF));
               m.sprite(wx + sd * Math.cos(head) * (0.12 + 0.03 * i), 0.04, wz - sd * Math.sin(head) * (0.12 + 0.03 * i), 0.22 + 0.02 * i, i, BoaScene.SPLASH[i % 4], 0, 0, 8, 8);
            }
         }
      }
      // Spritzer bei Bissen
      for (int k = 0; k < Math.min(3, c.hits); k++) {
         splashAt(m, bx, BZ, t - ATT[k], 1.0, k);
      }
      if (c.miss >= 0) {
         splashAt(m, fx, fz, t - (c.miss + 700), 0.6, 9);
      }
      if (jump < 0) {
         c.tx = bx;
         c.ty = 0.2;
         c.tz = BZ;
      }
      m.color(0xFFFFFFFF);
   }

   /**
    * Jackpot: Der Hai hängt am Haken. Er schießt an der Pose senkrecht aus dem Wasser (Schnur straff, Rute gebogen),
    * zappelt kurz in der Luft und wird dann mit dem Kopf voran zu dir reingezogen. Liefert die Maul-Position für die Schnur.
    */
   static double[] sharkHooked(C c, double jump) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double p1 = Math.min(1, jump / 0.4), p2 = Math.max(0, (jump - 0.4) / 0.6);
      double up = 1 - Math.pow(1 - p1, 3);
      double peakY = 1.9, peakZ = BZ - 0.6;
      double x = BX, y = -1.7 + (peakY + 1.7) * up, z = BZ + (peakZ - BZ) * up;
      double rx = -0.15;
      if (p2 > 0) {
         // Reinziehen: erst zögerlich (hängt noch), dann schnell auf die Kamera zu
         double k = p2 * p2;
         double tx = c.camX + 0.05, ty = c.camY - 0.9, tz = c.camZ + 1.6;
         x += (tx - x) * k;
         y = peakY + (ty - peakY) * k + 0.35 * Math.sin(p2 * Math.PI);
         z += (tz - z) * k;
         rx = -0.15 + 1.45 * k;
      }
      double thrash = (p2 > 0 ? 1 - 0.7 * p2 : p1);
      McModel.Pose p = new McModel.Pose();
      double snap = Math.abs(Math.sin(ts * 14));
      p.rot("right_arm", -2.9 + 0.5 * snap, 0, 0.25);
      p.rot("left_arm", -2.9 - 0.5 * snap, 0, -0.25);
      p.rot("right_leg", 0.5 * Math.sin(ts * 16), 0, 0);
      p.rot("left_leg", -0.5 * Math.sin(ts * 16), 0, 0);
      p.rot("head", -0.4, 0, 0);
      begin(c, x, y, z, 0.25 * Math.sin(ts * 7) * thrash);
      m.rotX(rx);
      m.rotZ(0.3 * Math.sin(ts * 11) * thrash);
      m.translate(0, -1.0, 0);
      m.scale(0.9);
      player(c, SHARK, p);
      double[] mouth = m.at(0, 1.55, 0.3);
      target(c, 0, 1.6, 0);
      end(c);
      // Auftauchen: großer Spritzer an der Pose und eine Wasserfontäne, die dem Hai nach oben folgt
      splashAt(m, BX, BZ, t - ATT[2] - 350, 1.8, 7);
      if (p1 < 1) {
         Random r = new Random(11);
         for (int i = 0; i < 16; i++) {
            double h = r.nextDouble() * Math.max(0, y + 0.3);
            m.color(Mesh.argb((int)(220 * (1 - p1)), 0xE6F2FF));
            m.sprite(BX + (r.nextDouble() - 0.5) * 0.9, h, BZ + (r.nextDouble() - 0.5) * 0.7, 0.18 + 0.12 * r.nextDouble(), i, BoaScene.SPLASH[i % 4], 0, 0, 8, 8).bias = -0.3F;
         }
      }
      // Tropfen fallen vom Körper
      Random r = new Random(5);
      for (int i = 0; i < 18; i++) {
         double ee = (t / 40 + i * 7) % 20 / 20.0;
         m.color(Mesh.argb((int)(220 * (1 - ee)), 0xDDEEFF));
         m.sprite(x + (r.nextDouble() - 0.5) * 1.2, y + 0.5 - ee * 1.5, z + (r.nextDouble() - 0.5) * 1.2, 0.12, i, BoaScene.SPLASH[i % 4], 0, 0, 8, 8);
      }
      // Aufprall im Gesicht
      c.shake = jump > 0.85 ? (jump - 0.85) * 6.6 : 0;
      if (jump > 0.92) {
         c.fr.flash = Math.max(c.fr.flash, 0.55 * (1 - (t - ATT[2] - 350 - 0.92 * JUMP_MS) / 500.0));
         c.fr.flashRgb = 0xA01010;
      }
      m.color(0xFFFFFFFF);
      return mouth;
   }

   /** Blockige Rückenflosse mit Hai-Skin, Spitze nach hinten geneigt. */
   static void fin(Mesh m, double x, double y, double z, double head, double ts) {
      m.push();
      m.translate(x, y, z);
      m.rotY(head);
      m.rotZ(0.06 * Math.sin(ts * 5));
      m.scale(1.9);
      double[][] st = {{0.62, 0.0}, {0.5, 0.06}, {0.38, 0.13}, {0.26, 0.2}, {0.15, 0.27}};
      for (int i = 0; i < st.length; i++) {
         double l = st[i][0], back = st[i][1];
         m.color(i == 0 ? 0xFFB8C4CC : 0xFFFFFFFF);
         m.cube(-0.06, -0.15 + i * 0.17, -l / 2 - back, 0.12, 0.17, l, SHARK, SHARK, 32, 20 + i, 40, 21 + i, 63);
      }
      m.pop();
      m.color(0xFFFFFFFF);
   }

   static void splashAt(Mesh m, double x, double z, long dt, double big, int seed) {
      double e = dt / 800.0;
      if (e < 0 || e >= 1) {
         return;
      }
      Random r = new Random(seed * 31L + 7);
      for (int i = 0; i < 22; i++) {
         double a = r.nextDouble() * 6.28, vy = (2 + r.nextDouble() * 3) * big;
         double yy = vy * e - 6 * e * e;
         if (yy < 0) {
            continue;
         }
         double sp = (0.5 + r.nextDouble()) * big;
         m.color(Mesh.argb((int)(235 * (1 - e)), 0xE6F2FF));
         m.sprite(x + Math.cos(a) * e * sp, yy, z + Math.sin(a) * e * sp, 0.3 * big, i, BoaScene.SPLASH[Math.min(3, (int)(e * 4))], 0, 0, 8, 8);
      }
      // Ringwelle
      ripple(m, x, z, 0.3 + e * 1.8 * big, (int)(170 * (1 - e)));
      m.color(0xFFFFFFFF);
   }

   static void ripple(Mesh m, double x, double z, double rr, int alpha) {
      int n = Math.max(10, (int)(rr * 18));
      for (int i = 0; i < n; i++) {
         double a = i * 6.2832 / n;
         m.color(Mesh.argb(alpha, 0xFFFFFF));
         m.sprite(x + Math.cos(a) * rr, 0.03, z + Math.sin(a) * rr * 0.9, 0.12, a, BoaScene.SPLASH[i % 4], 0, 0, 8, 8).bias = -0.3F; // immer über dem Wasser
      }
      m.color(0xFFFFFFFF);
   }

   static double[] lerp3(double[] a, double[] b, double k) {
      return new double[]{a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, a[2] + (b[2] - a[2]) * k};
   }

   // ---- Blue Ringed Octopus: Kopf auf unsichtbarem Armor Stand, schaukelt im Wasser

   static void octopus(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      double emerge = ease((t - 100.0) / 900.0);
      double y = -1.2 + 1.7 * emerge + 0.12 * Math.sin(ts * 2.1);
      double sq = 0;
      for (int k = 0; k < 3; k++) {
         sq = Math.max(sq, hump(c.atk(k)));
      }
      begin(c, 0.6 * Math.sin(ts * 0.8), y, z, 0.6 * Math.sin(ts * 0.7));
      m.rotZ(0.15 * Math.sin(ts * 1.9));
      m.scale(1, 1 - 0.15 * sq, 1);
      m.head(OCTO, 1.0, true);
      target(c, 0, 0, 0);
      end(c);
      lavaRing(c, c.tx, c.tz, 0.8, t);
      // Tintenwolken bei Angriffen, Blasen immer
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a < 0) {
            continue;
         }
         Random r = new Random(k + 3);
         for (int i = 0; i < 18; i++) {
            double vx = (r.nextDouble() - 0.5) * 3, vy = (r.nextDouble() - 0.3) * 2, vz = -1 - r.nextDouble() * 2.5;
            m.color(Mesh.argb((int)(220 * (1 - a)), 0x0A1030));
            m.sprite(c.tx + vx * a, c.ty + vy * a, c.tz + vz * a, 0.5 + a * 1.4, i, SMOKE[Math.min(11, (int)(a * 12))], 0, 0, 16, 16);
         }
         if (a < 0.4) {
            c.fr.flash = Math.max(c.fr.flash, 0.25 * hump(a / 0.4));
            c.fr.flashRgb = 0x101830;
         }
      }
      Random r = new Random(1);
      for (int i = 0; i < 10; i++) {
         double life = (ts * 0.5 + r.nextDouble()) % 1.0;
         m.color(0xFFFFFFFF);
         m.sprite(c.tx + (r.nextDouble() - 0.5) * 1.5, -0.8 + life * 0.8, c.tz + (r.nextDouble() - 0.5) * 1.5, 0.1, 0, BUBBLE, 0, 0, 8, 8);
      }
      m.color(0xFFFFFFFF);
   }

   // ---- The Loch Emperor: Guardian, darauf ein Skelett mit Emperor-Kopf, roter Lederrüstung und Bogen

   static void emperor(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      double emerge = ease((t - 100.0) / 1300.0);
      double y = -2.4 + 2.3 * emerge + 0.1 * Math.sin(ts * 1.5);
      McModel.Pose gp = new McModel.Pose();
      gp.rot("tail0", 0, 0.25 * Math.sin(ts * 3), 0);
      gp.rot("tail1", 0, 0.4 * Math.sin(ts * 3 - 0.7), 0);
      gp.rot("tail2", 0, 0.55 * Math.sin(ts * 3 - 1.4), 0);
      begin(c, 0, y, z, 0.3 * Math.sin(ts * 0.5));
      m.scale(1.6);
      model("guardian").render(m, GUARD, gp);
      // Reiter: sitzt auf dem Guardian
      double draw = 0;
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a >= 0) {
            draw = a < 0.6 ? smooth(a / 0.6) : 1 - smooth((a - 0.6) / 0.1);
         }
      }
      McModel.Pose sp = new McModel.Pose();
      sp.rot("right_leg", -1.41, 0.31, 0.07).rot("left_leg", -1.41, -0.31, -0.07);
      // Bogen spannen wie das Vanilla-Skelett (beide Arme nach vorne)
      double aim = -1.4 - 0.15 * draw;
      sp.rot("right_arm", aim, -0.1 + 0.25 * draw, 0).rot("left_arm", aim, 0.5, 0);
      sp.rot("head", -0.1, 0.1 * Math.sin(ts), 0);
      // Kopf = Original-Hypixel-Skull im Helm-Slot, Bogen in der linken Hand
      sp.bare("head").hide("hat");
      sp.attach("head", mm -> skull(mm, EMPEROR));
      double[] bow = new double[3];
      sp.attach("left_arm", mm -> {
         mm.push();
         mm.translate(1, 10, -1);
         mm.rotY(Math.PI / 2);
         mm.face(new double[]{-8, -8, 0}, new double[]{8, -8, 0}, new double[]{-8, 8, 0}, BOW, 0, 0, 16, 16, true);
         double[] w = mm.at(0, 0, 0);
         System.arraycopy(w, 0, bow, 0, 3);
         mm.pop();
      });
      McModel.Pose arm = new McModel.Pose();
      arm.rot("right_leg", -1.41, 0.31, 0.07).rot("left_leg", -1.41, -0.31, -0.07).rot("right_arm", aim, -0.1 + 0.25 * draw, 0).rot("left_arm", aim, 0.5, 0);
      arm.hide("head").hide("hat");
      McModel.Pose legs = new McModel.Pose();
      legs.rot("right_leg", -1.41, 0.31, 0.07).rot("left_leg", -1.41, -0.31, -0.07).hide("head").hide("hat").hide("right_arm").hide("left_arm");
      m.push();
      m.translate(0, 0.55, -0.1);
      m.scale(1 / 1.6 * 1.05);
      model("skeleton").render(m, SKELETON, sp);
      // rote Lederrüstung (#540202) wie bei Hypixel
      int base = m.color();
      m.color(Mesh.argb((base >>> 24) & 255, mulTint(base, 0x540202)));
      int i0 = m.quads.size();
      model("armor_outer").render(m, LEATHER, arm);
      model("armor_inner").render(m, LEATHER_L, legs);
      for (int i = i0; i < m.quads.size(); i++) {
         m.quads.get(i).bias = -0.01F;
      }
      m.color(base);
      target(c, 0, 1.2, 0);
      m.pop();
      end(c);
      lavaRing(c, c.tx, z + c.oz, 2.0, t);
      // Pfeile zur Kamera
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a < 0.6) {
            continue;
         }
         double q = (a - 0.6) / 0.35;
         if (q > 1) {
            continue;
         }
         double tx = c.camX + (k - 1) * 0.8, ty = c.camY - 0.2, tz = c.camZ + 0.6;
         double x = bow[0] + (tx - bow[0]) * q, yy = bow[1] + (ty - bow[1]) * q, zz = bow[2] + (tz - bow[2]) * q;
         m.push();
         m.translate(x, yy, zz);
         m.rotY(Math.atan2(tx - bow[0], tz - bow[2]));
         m.color(0xFFFFFFFF);
         m.face(new double[]{0, 0.12, 0.5}, new double[]{0, 0.12, -0.5}, new double[]{0, -0.12, 0.5}, ARROW, 0, 0, 16, 5, true);
         m.pop();
      }
      m.color(0xFFFFFFFF);
   }

   static int mulTint(int base, int rgb) {
      int r = ((base >> 16) & 255) * ((rgb >> 16) & 255) / 255, g = ((base >> 8) & 255) * ((rgb >> 8) & 255) / 255, b = (base & 255) * (rgb & 255) / 255;
      return r << 16 | g << 8 | b;
   }

   // ---- Water Hydra: Zombie mit Hydra-Kopf, blauer Lederrüstung und Diamantschwert

   static void hydra(C c) {
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      double emerge = ease((t - 100.0) / 1200.0);
      hydraOne(c, 0, -2.2 + 1.7 * emerge, z, ts, true);
      // bei 50 % Leben kommt eine zweite Hydra aus dem Wasser
      if (c.hits >= 2 && t > ATT[1] + 200) {
         double e2 = ease((t - ATT[1] - 200.0) / 900.0);
         double keepTx = c.tx, keepTy = c.ty, keepTz = c.tz;
         double ox = c.ox, oz = c.oz, hurt = c.hurt;
         c.ox = 0;
         c.oz = 0;
         c.hurt = 0;
         hydraOne(c, -2.6 * c.side, -2.4 + 1.9 * e2, z + 1.5, ts + 1.3, false);
         c.ox = ox;
         c.oz = oz;
         c.hurt = hurt;
         c.tx = keepTx;
         c.ty = keepTy;
         c.tz = keepTz;
      }
   }

   static void hydraOne(C c, double x, double y, double z, double ts, boolean main) {
      Mesh m = c.m;
      McModel.Pose p = new McModel.Pose();
      // Zombie-Arme nach vorne, beim Angriff Schwerthieb
      double slash = 0;
      if (main) {
         for (int k = 0; k < 3; k++) {
            double a = c.atk(k);
            if (a >= 0) {
               slash = a < 0.4 ? -1.2 * smooth(a / 0.4) : -1.2 + 2.2 * smooth((a - 0.4) / 0.2);
            }
         }
      }
      double ra = -1.45 + slash + 0.06 * Math.sin(ts * 1.2), la = -1.45 - 0.06 * Math.sin(ts * 1.2);
      double walk = Math.sin(ts * 3) * 0.3;
      p.rot("right_arm", ra, 0, 0).rot("left_arm", la, 0, 0).rot("right_leg", walk, 0, 0).rot("left_leg", -walk, 0, 0);
      p.bare("head").hide("hat");
      p.rot("head", 0.05 * Math.sin(ts), 0.2 * Math.sin(ts * 0.6), 0);
      p.attach("head", mm -> skull(mm, HYDRA));
      p.attach("right_arm", mm -> held(mm, SWORD, 16, 0.6));
      McModel.Pose ap = new McModel.Pose();
      ap.rot("right_arm", ra, 0, 0).rot("left_arm", la, 0, 0).rot("right_leg", walk, 0, 0).rot("left_leg", -walk, 0, 0).hide("head").hide("hat");
      McModel.Pose lp = new McModel.Pose();
      lp.rot("right_leg", walk, 0, 0).rot("left_leg", -walk, 0, 0).hide("head").hide("hat").hide("right_arm").hide("left_arm");
      begin(c, x, y + 0.08 * Math.sin(ts * 1.4), z, 0.15 * Math.sin(ts * 0.5));
      m.scale(1.1);
      McModel hum = model("humanoid");
      hum.render(m, ZOMBIE, p);
      int base = m.color();
      m.color(Mesh.argb((base >>> 24) & 255, mulTint(base, 0x04007B)));
      int i0 = m.quads.size();
      model("armor_outer").render(m, LEATHER, ap);
      model("armor_inner").render(m, LEATHER_L, lp);
      for (int i = i0; i < m.quads.size(); i++) {
         m.quads.get(i).bias = -0.01F;
      }
      m.color(base);
      if (main) {
         target(c, 0, 1.3, 0);
      }
      end(c);
      if (main) {
         lavaRing(c, c.tx, z + c.oz, 1.0, c.t);
      }
   }

   // ---- Alligator: Spieler-NPC mit Alligator-Skin im Bayou, Todesrolle

   static void gator(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      double emerge = ease((t - 100.0) / 1100.0);
      double y = -2.0 + 1.3 * emerge + 0.06 * Math.sin(ts * 1.8);
      double roll = 0;
      for (int k = 0; k < 3; k++) {
         double a = c.atk(k);
         if (a >= 0) {
            roll = smooth(a) * Math.PI * 2;
         }
      }
      McModel.Pose p = new McModel.Pose();
      double snap = Math.max(0, Math.sin(ts * 6)) * (c.active() ? 1 : 0);
      p.rot("right_arm", -1.5 - 0.6 * snap, 0.15, 0);
      p.rot("left_arm", -1.5 + 0.2 * snap, -0.15, 0);
      p.rot("right_leg", 0.4 * Math.sin(ts * 4), 0, 0);
      p.rot("left_leg", -0.4 * Math.sin(ts * 4), 0, 0);
      begin(c, 0.4 * Math.sin(ts * 0.7), y, z, 0.3 * Math.sin(ts * 0.6));
      // liegt flach im Wasser wie ein Krokodil, richtet sich zum Schnappen auf
      double up = 0.5 + 0.5 * smooth((t - 900.0) / 600.0);
      m.translate(0, 0.9, 0);
      m.rotZ(roll);
      m.rotX(-(1 - up) * 1.3);
      m.translate(0, -0.9, 0);
      m.scale(1.35);
      player(c, GATOR, p);
      target(c, 0, 1.3, 0);
      end(c);
      lavaRing(c, c.tx, z + c.oz, 1.3, t);
      if (roll > 0.1 && roll < 6.2) {
         Random r = new Random(t / 60);
         for (int i = 0; i < 8; i++) {
            m.color(Mesh.argb(220, 0xE6F2EE));
            m.sprite(c.tx + (r.nextDouble() - 0.5) * 2, r.nextDouble() * 0.8, z + (r.nextDouble() - 0.5) * 2, 0.4, i, BoaScene.SPLASH[i % 4], 0, 0, 8, 8);
         }
         c.shake = Math.max(c.shake, 0.3);
      }
      m.color(0xFFFFFFFF);
   }

   // ---- Wiki Tiki: vier gestapelte Tiki-Masken (Original-Kopf, je Ebene anders gedreht), Feuerring

   static void tiki(C c) {
      Mesh m = c.m;
      long t = c.t;
      double ts = c.ts;
      double z = c.s.dist;
      double emerge = ease((t - 100.0) / 1300.0);
      double y = -3.2 + 3.4 * emerge;
      double s = 0.9;
      begin(c, 0, y, z, 0.12 * Math.sin(ts * 0.5));
      for (int i = 0; i < 4; i++) {
         m.push();
         m.translate(0.04 * Math.sin(ts * 2 + i), s * (i + 0.5), 0);
         // die oberste Maske schaut dich an, die drei darunter stehen verkehrt herum und drehen sich je Versuch um
         double rot = 0;
         if (i < 3) {
            int k = i;
            rot = Math.PI;
            if (c.show) {
               rot = 0;
            } else if (t >= ATK[k]) {
               double p = Math.min(1, (t - ATK[k]) / (double)(ATT[k] - ATK[k]));
               boolean ok = k < c.hits;
               if (ok) {
                  // dreht wie eine Walze, schießt über das Ziel und federt zurück
                  rot = Math.PI * (1 - ease(p)) - 0.25 * Math.sin(Math.min(1, (t - ATT[k]) / 300.0) * Math.PI) * (t > ATT[k] ? 1 : 0);
               } else if (c.miss >= 0 && k == c.hits) {
                  // bleibt seitlich hängen und ruckelt
                  rot = Math.PI - Math.PI / 2 * ease(p) + (t > ATT[k] ? 0.12 * Math.sin(t / 30.0) * Math.max(0, 1 - (t - ATT[k]) / 500.0) : 0);
               }
            }
         }
         m.rotY(rot);
         if (i == 3 || rot < 0.4 && !c.show && (i < c.hits && t >= ATT[i])) {
            m.glow(true);
         }
         m.head(TIKI, s, true);
         m.glow(false);
         m.pop();
      }
      double[] crown = m.at(0, s * 4, 0);
      int k = 0;
      while (k < 3 && k < c.hits && t >= ATT[k]) {
         k++;
      }
      target(c, 0, s * (Math.min(k, 2) + 0.5), 0.5);
      end(c);
      lavaRing(c, 0, z, 0.9, t);
      // Augen der richtig gedrehten Köpfe glühen, Jackpot: Feuerring aus der Krone
      if (c.level >= 3 && t > ATT[2]) {
         double e = ((t - ATT[2]) % 900L) / 900.0;
         m.glow(true);
         for (int i = 0; i < 30; i++) {
            double ang = i / 30.0 * Math.PI * 2;
            double rr = 0.5 + e * 5;
            m.color(Mesh.argb((int)(255 * (1 - e)), 0xFFFFFF));
            m.sprite(crown[0] + Math.cos(ang) * rr, crown[1] - e * 1.2, crown[2] + Math.sin(ang) * rr, 0.5, ang, FLAME, 0, 0, 8, 8);
         }
         m.glow(false);
      }
      // Fackeln links und rechts
      for (int sd = -1; sd <= 1; sd += 2) {
         double tx = sd * 1.8, ty = y + 0.4;
         m.color(0xFF6A4A2A);
         m.cube(tx - 0.07, Math.min(ty, 0) - 1, z - 0.07, 0.14, 1.6, 0.14, Tex.block("oak_log"), Tex.block("oak_log"), 0, 0, 16, 16, 31);
         m.glow(true);
         m.color(0xFFFFFFFF);
         m.sprite(tx, Math.min(ty, 0) + 0.75 + 0.05 * Math.sin(ts * 9 + sd), z, 0.45, 0, FLAME, 0, 0, 8, 8);
         m.glow(false);
      }
      m.color(0xFFFFFFFF);
   }

   // ---------------------------------------------------------------- Bestiarium: Kreatur allein, im Ursprung

   /** Kreatur ohne Umgebung bauen (Ursprung = Füße bei y 0, Blick zur Kamera bei -Z), gleiche Modelle wie in der Szene. */
   static void showcase(Mesh m, String mob, long t) {
      Spec s = spec(mob);
      if (s == null) {
         return;
      }
      C c = new C();
      c.show = true;
      c.t = 1800L + t % 60000L;
      c.ts = c.t / 1000.0;
      c.level = 0;
      c.mob = mob;
      c.s = new Spec(s.env, 0, s.camY, s.lookY, s.fov, s.esc, s.name, s.lv, s.hp);
      c.fr = new Frame();
      c.miss = -1;
      c.camZ = -6;
      c.camY = 1.5;
      Mesh tmp = new Mesh();
      c.m = tmp;
      build(c);
      // nur Modell-Flächen übernehmen (keine Partikel, Wasser, Strahlen) und auf den Boden stellen
      double lo = 1e9, xl = 1e9, xh = -1e9, zl = 1e9, zh = -1e9;
      java.util.List<Mesh.Quad> keep = new java.util.ArrayList<>();
      for (Mesh.Quad q : tmp.quads) {
         if (q.sprite || q.glow && q.tex == Tex.WHITE || q.tex == BEAM) {
            continue;
         }
         keep.add(q);
         for (int i = 0; i < 12; i += 3) {
            lo = Math.min(lo, q.p[i + 1]);
            xl = Math.min(xl, q.p[i]);
            xh = Math.max(xh, q.p[i]);
            zl = Math.min(zl, q.p[i + 2]);
            zh = Math.max(zh, q.p[i + 2]);
         }
      }
      if (keep.isEmpty()) {
         return;
      }
      double turn = mob.equals("Reindrake") ? 0.7 : 0.0, cr = Math.cos(turn), sr = Math.sin(turn);
      double[] o = m.at(0, 0, 0);
      double[] ux = m.at(1, 0, 0), uy = m.at(0, 1, 0), uz = m.at(0, 0, 1);
      for (Mesh.Quad q : keep) {
         for (int i = 0; i < 12; i += 3) {
            double x0 = q.p[i] - (xl + xh) / 2, y = q.p[i + 1] - lo, z0 = q.p[i + 2] - (zl + zh) / 2;
            double x = x0 * cr - z0 * sr, z = x0 * sr + z0 * cr;
            q.p[i] = (float)(o[0] + (ux[0] - o[0]) * x + (uy[0] - o[0]) * y + (uz[0] - o[0]) * z);
            q.p[i + 1] = (float)(o[1] + (ux[1] - o[1]) * x + (uy[1] - o[1]) * y + (uz[1] - o[1]) * z);
            q.p[i + 2] = (float)(o[2] + (ux[2] - o[2]) * x + (uy[2] - o[2]) * y + (uz[2] - o[2]) * z);
         }
         m.quads.add(q);
      }
   }

   /** Höhe des Bestiarium-Modells (für den Bildausschnitt). */
   static double showHeight(String mob) {
      Mesh m = new Mesh();
      showcase(m, mob, 0L);
      double lo = 1e9, hi = -1e9;
      for (Mesh.Quad q : m.quads) {
         for (int i = 1; i < 12; i += 3) {
            lo = Math.min(lo, q.p[i]);
            hi = Math.max(hi, q.p[i]);
         }
      }
      return hi > lo ? hi - lo : 2.0;
   }

   private MobScene() {
   }
}
