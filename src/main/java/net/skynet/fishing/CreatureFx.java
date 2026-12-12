package net.skynet.fishing;

import net.skynet.common.mesh.Figure;
import net.skynet.common.mesh.Mesh;
import net.skynet.common.mesh.Tex;

/**
 * Sea Creatures als animierte 3D-Figuren mit ihren Original-Hypixel-Skins (Spieler-Modell: Kopf, Körper, Arme,
 * Beine, Überzug) plus Sondermodelle (Krabbe, Krake, Hydra mit drei Köpfen, Eisblock, Reindrake). Ohne
 * Minecraft-Abhängigkeit: Positionen kommen von {@link FishGamble}, gebaut wird in Welt-Koordinaten.
 * Zeit t in ms seit Start, Blickrichtung yaw in Minecraft-Grad.
 */
final class CreatureFx {
   static final Tex SHARK = Tex.head("great_white_shark"), JAWBUS = Tex.head("lord_jawbus"), THUNDER = Tex.head("thunder"),
      PHANTOM = Tex.head("phantom_fisher"), YETI = Tex.head("yeti"), EMPEROR = Tex.head("the_loch_emperor"), HYDRA = Tex.head("water_hydra"),
      RAGNAROK = Tex.head("ragnarok"), GATOR = Tex.head("alligator"), PHLEG = Tex.head("plhlegblast"), REAPER = Tex.head("grim_reaper"),
      SCUTTLER = Tex.head("fiery_scuttler"), OCTO = Tex.head("blue_ringed_octopus");
   static final Tex ICE = Tex.block("ice"), MAGMA = new Tex("minecraft:textures/block/magma.png", 16, 48), WHITE = Tex.WHITE;
   static final Tex[] CRACK = new Tex[10];

   static {
      for (int i = 0; i < 10; i++) {
         CRACK[i] = Tex.block("destroy_stage_" + i);
      }
   }

   /** Punkte des letzten Frames (für Items in der Hand und Partikel). */
   static double[] rHand, lHand, head;
   /** Blickrichtung des letzten Frames (Minecraft-Grad) */
   static double facing;

   private CreatureFx() {
   }

   static double ease(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return 1.0 - Math.pow(1.0 - t, 3.0);
   }

   static double easeIn(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return t * t * t;
   }

   static double smooth(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return t * t * (3 - 2 * t);
   }

   static double clamp01(double t) {
      return Math.max(0.0, Math.min(1.0, t));
   }

   private static void keep(Figure f, double yaw) {
      rHand = f.rHand;
      lHand = f.lHand;
      head = f.headPos;
      facing = yaw;
   }

   /** Yaw (Minecraft-Grad), mit dem man von a nach b schaut. */
   static double yawTo(double ax, double az, double bx, double bz) {
      return Math.toDegrees(Math.atan2(-(bx - ax), bz - az));
   }

   /** Sprung auf die Kamera: Füße von g (Boden) zu einem Punkt knapp vor dem Auge (k = 0…1), im Bogen. */
   static double[] leap(double[] g, double[] eye, double k, double scale) {
      double dx = eye[0] - g[0], dz = eye[2] - g[2];
      double d = Math.max(1e-3, Math.hypot(dx, dz));
      double stop = 0.9 + 0.35 * scale;
      double tx = eye[0] - dx / d * stop, tz = eye[2] - dz / d * stop, ty = eye[1] - 1.45 * scale;
      double e = easeIn(k);
      return new double[]{g[0] + (tx - g[0]) * e, g[1] + (ty - g[1]) * e + Math.sin(k * Math.PI) * 0.9, g[2] + (tz - g[2]) * e};
   }

   // ================================================================ THUNDER: steigt aus dem Boden und ruft Blitze

   static final long[] BOLTS = {400L, 1100L, 1800L, 2900L};

   static void thunder(Mesh m, double[] g, double yaw, long t, double[] eye) {
      Figure f = new Figure();
      f.legacy = true;
      double sc = 2.1;
      double rise = ease((t - 150.0) / 1100.0);
      double ts = t / 1000.0;
      double jolt = 0;
      for (long b : BOLTS) {
         if (t >= b && t < b + 260L) {
            jolt = Math.max(jolt, 1.0 - (t - b) / 260.0);
         }
      }
      // Arme hoch, wiegt sich; bei jedem Blitz zuckt er zusammen
      f.rArm = 2.7 + 0.25 * Math.sin(ts * 3.0) - 1.2 * jolt;
      f.lArm = 2.7 + 0.25 * Math.sin(ts * 3.0 + 1.3) - 1.2 * jolt;
      f.rArmOut = 0.35 + 0.2 * jolt;
      f.lArmOut = 0.35 + 0.2 * jolt;
      f.headPitch = 0.5 - 0.6 * jolt;
      f.lean = -0.12 + 0.25 * jolt;
      f.rLeg = 0.06 * Math.sin(ts * 2);
      f.lLeg = -0.06 * Math.sin(ts * 2);
      double x = g[0], y = g[1] - sc * 2.1 * (1 - rise), z = g[2];
      double pitch = 0;
      if (t >= 3000L) {
         // zeigt auf dich und springt
         double k = clamp01((t - 3000.0) / 520.0);
         double[] p = leap(g, eye, k, sc);
         x = p[0];
         y = p[1];
         z = p[2];
         f.rArm = 1.6;
         f.lArm = 1.6;
         f.rArmOut = 0;
         f.lArmOut = 0;
         f.headPitch = 0.1;
         pitch = 0.5 * k;
      }
      m.color(jolt > 0.6 ? 0xFFE8F4FF : 0xFFFFFFFF);
      f.place(m, THUNDER, x, y, z, yaw, sc, pitch, 0);
      m.color(0xFFFFFFFF);
      keep(f, yaw);
      if (rise > 0.3 && t < 3000L) {
         spark(m, f.rHand, t, 0);
         spark(m, f.lHand, t, 1);
      }
   }

   /** Elektrische Funken um einen Punkt. */
   static void spark(Mesh m, double[] p, long t, int salt) {
      java.util.Random r = new java.util.Random(t / 60L * 31 + salt);
      for (int i = 0; i < 4; i++) {
         m.color(Mesh.argb(255, i % 2 == 0 ? 0xBFE8FF : 0xFFFFFF));
         m.glow(true);
         m.sprite(p[0] + (r.nextDouble() - 0.5) * 0.9, p[1] + (r.nextDouble() - 0.3) * 0.9, p[2] + (r.nextDouble() - 0.5) * 0.9, 0.12 + r.nextDouble() * 0.1,
            r.nextDouble() * 6, WHITE, 0, 0, 16, 16);
         m.glow(false);
      }
      m.color(0xFFFFFFFF);
   }

   // ================================================================ JAWBUS: Riese bricht aus dem Boden, brüllt, schlägt zu

   static void jawbus(Mesh m, double[] g, double yaw, long t, double[] eye) {
      Figure f = new Figure();
      double sc = 3.0;
      double ts = t / 1000.0;
      double rise = ease((t - 900.0) / 1000.0);
      double shake = t < 1900L ? Math.sin(t / 25.0) * 0.06 : 0;
      // Brüllen 1900–2450: Kopf zurück, Arme ausgebreitet; Schlag 2450–2900: Arme hoch und runter
      double roar = smooth((t - 1900.0) / 250.0) * (1 - smooth((t - 2450.0) / 150.0));
      double slamUp = smooth((t - 2450.0) / 220.0), slamDown = easeIn((t - 2700.0) / 160.0);
      f.rArm = 0.4 + 0.3 * Math.sin(ts * 2) * (1 - roar) + 0.3 * roar + 2.4 * slamUp - 2.6 * slamDown;
      f.lArm = 0.4 + 0.3 * Math.sin(ts * 2 + 1) * (1 - roar) + 0.3 * roar + 2.4 * slamUp - 2.6 * slamDown;
      f.rArmOut = 0.15 + 1.0 * roar;
      f.lArmOut = 0.15 + 1.0 * roar;
      f.headPitch = 0.15 + 0.55 * roar - 0.25 * slamDown;
      f.lean = -0.2 * roar + 0.35 * slamDown;
      f.rLeg = 0.15 * slamDown;
      f.lLeg = -0.25 * slamDown;
      double x = g[0] + shake, y = g[1] - sc * 2.0 * (1 - rise), z = g[2];
      double pitch = 0;
      if (t >= 3150L) {
         double k = clamp01((t - 3150.0) / 400.0);
         double[] p = leap(g, eye, k, sc * 0.8);
         x = p[0];
         y = p[1];
         z = p[2];
         f.rArm = 1.9;
         f.lArm = 1.9;
         f.rArmOut = 0.3;
         f.lArmOut = 0.3;
         f.headPitch = 0.3;
         pitch = 0.4 * k;
      }
      f.place(m, JAWBUS, x, y, z, yaw, sc, pitch, 0);
      keep(f, yaw);
   }

   // ================================================================ GRIM REAPER: schwebt heran, holt mit der Sense aus

   static void reaper(Mesh m, double[] g, double[] near, double yaw, long t) {
      Figure f = new Figure();
      double sc = 1.6;
      double k = ease(t / 2800.0);
      double ts = t / 1000.0;
      double x = g[0] + (near[0] - g[0]) * k, z = g[2] + (near[2] - g[2]) * k;
      double y = g[1] + (near[1] - g[1]) * k + 0.6 + 0.15 * Math.sin(ts * 2.2);
      // Ausholen ab 2400, Schlag bei 2900
      double wind = smooth((t - 2400.0) / 450.0);
      double cut = easeIn((t - 2850.0) / 130.0);
      f.rArm = 0.5 + 2.3 * wind - 3.0 * cut;
      f.rArmOut = 0.2 + 0.5 * wind * (1 - cut);
      f.rArmTwist = -0.6 * cut;
      f.lArm = 0.9 + 0.1 * Math.sin(ts * 2);
      f.lArmOut = 0.2;
      f.rLeg = 0.25 + 0.05 * Math.sin(ts * 3);
      f.lLeg = 0.15 + 0.05 * Math.sin(ts * 3 + 1);
      f.headPitch = -0.25;
      f.lean = 0.1 + 0.4 * cut;
      double alpha = 1.0;
      double flick = (t / 90L) % 9 == 0 ? 0.65 : 1.0;
      if (t > 3150L) {
         alpha = Math.max(0, 1 - (t - 3150.0) / 400.0);
         y += (t - 3150.0) / 400.0 * 1.5;
      }
      m.color(Mesh.argb((int)(255 * alpha * flick), 0xFFFFFF));
      f.place(m, REAPER, x, y, z, yaw, sc, 0, 0);
      m.color(0xFFFFFFFF);
      keep(f, yaw);
   }

   // ================================================================ GREAT WHITE SHARK: springt im Hecht aus dem Boden

   static void shark(Mesh m, double[] g, double yaw, long t, double[] eye) {
      if (t < 3000L) {
         return;
      }
      Figure f = new Figure();
      double sc = 1.7;
      double k = clamp01((t - 3000.0) / 650.0);
      double[] p = leap(g, eye, k, sc);
      // Hecht: Körper waagrecht, Arme nach vorne, Beine schlagen
      f.rArm = 2.9;
      f.lArm = 2.9;
      f.rArmOut = 0.1;
      f.lArmOut = 0.1;
      f.rLeg = 0.4 * Math.sin(t / 50.0);
      f.lLeg = -0.4 * Math.sin(t / 50.0);
      f.headPitch = 0.6;
      double y = p[1] - 1.6 * (1 - ease(k * 2));
      f.place(m, SHARK, p[0], y, p[2], yaw, sc, 1.3 - 0.9 * k, 0);
      keep(f, yaw);
   }

   // ================================================================ SEA EMPEROR: reitet auf der Wassersäule, Dreizack

   static void emperor(Mesh m, double[] g, double yaw, long t) {
      Figure f = new Figure();
      f.legacy = true;
      double sc = 1.9;
      double k = ease(t / 2600.0);
      double ts = t / 1000.0;
      double point = smooth((t - 2900.0) / 300.0);
      f.rArm = 2.5 * (1 - point) + 1.55 * point + 0.1 * Math.sin(ts * 2);
      f.rArmOut = 0.25 * (1 - point);
      f.lArm = 0.2;
      f.lArmOut = 1.1 + 0.15 * Math.sin(ts * 1.7);
      f.headPitch = -0.35;
      f.rLeg = 0.05;
      f.lLeg = -0.05;
      double y = g[1] - 1.4 + 3.4 * k;
      f.place(m, EMPEROR, g[0], y, g[2], yaw + 10 * Math.sin(ts * 0.9), sc, 0, 0);
      keep(f, yaw);
      // Wassersäule unter ihm: Kacheln mit animierter Wassertextur, dreht sich, oben schäumt es
      double top = y + 0.05;
      if (top > g[1] + 0.1) {
         int frame = (int)(t / 80L % 32L);
         m.color(0xC03F76E4);
         m.push();
         m.translate(g[0], g[1], g[2]);
         m.rotY(ts * 1.6);
         double r = 0.62 + 0.06 * Math.sin(ts * 7);
         int rows = (int)Math.ceil((top - g[1]) / 1.0);
         for (int j = 0; j < rows; j++) {
            double y0 = Math.min(top - g[1], j + 1.0), y1 = j;
            float fv = ((frame + j * 5) % 32) * 16;
            for (int s = 0; s < 4; s++) {
               m.push();
               m.rotY(s * Math.PI / 2);
               m.face(new double[]{-r, y0, r}, new double[]{r, y0, r}, new double[]{-r, y1, r}, WATER, 0, fv, 16, fv + 16, false);
               m.pop();
            }
         }
         m.face(new double[]{-r, top - g[1], -r}, new double[]{r, top - g[1], -r}, new double[]{-r, top - g[1], r}, WATER, 0, frame * 16, 16, frame * 16 + 16, false);
         m.pop();
         m.color(0xFFFFFFFF);
         // Gischt
         java.util.Random rn = new java.util.Random(t / 70L);
         for (int i = 0; i < 6; i++) {
            m.color(0xD0FFFFFF);
            m.sprite(g[0] + (rn.nextDouble() - 0.5) * 1.6, top - 0.1 + rn.nextDouble() * 0.5, g[2] + (rn.nextDouble() - 0.5) * 1.6, 0.25 + rn.nextDouble() * 0.2,
               rn.nextDouble() * 6, SPLASH, 0, 0, 8, 8);
         }
         m.color(0xFFFFFFFF);
      }
   }

   static final Tex WATER = Tex.anim("water_still", 32), SPLASH = new Tex("minecraft:textures/particle/splash_0.png", 8, 8);

   // ================================================================ YETI: im Eisblock, Risse, bricht frei und brüllt

   static void yeti(Mesh m, double[] g, double yaw, long t) {
      Figure f = new Figure();
      double sc = 1.7;
      boolean free = t >= 3000L;
      double roar = free ? smooth((t - 3000.0) / 250.0) : 0;
      int cracks = (t >= 900L ? 3 : 0) + (t >= 1700L ? 3 : 0) + (t >= 2400L ? 3 : 0);
      double tremble = free ? 0 : Math.sin(t / 22.0) * 0.012 * cracks;
      f.rArm = free ? 2.8 * roar : 0.25;
      f.lArm = free ? 2.8 * roar : 0.25;
      f.rArmOut = free ? 0.6 * roar : 0.45;
      f.lArmOut = free ? 0.6 * roar : 0.45;
      f.headPitch = free ? 0.6 * roar : -0.1 + tremble * 4;
      f.lean = free ? -0.15 * roar : 0;
      f.place(m, YETI, g[0] + tremble, g[1], g[2], yaw, sc, 0, 0);
      keep(f, yaw);
      if (!free) {
         // Eisblock um die Figur, durchscheinend, mit Rissen
         double s = sc * 0.62, h = sc * 2.15;
         m.push();
         m.translate(g[0] + tremble, g[1], g[2]);
         m.rotY(Math.toRadians(-yaw));
         iceBox(m, -s, 0, -s * 0.75, 2 * s, h, 1.5 * s, cracks);
         m.pop();
      } else if (t < 3600L) {
         // Splitter fliegen weg
         java.util.Random r = new java.util.Random(77);
         double e = (t - 3000.0) / 1000.0;
         for (int i = 0; i < 26; i++) {
            double vx = (r.nextDouble() - 0.5) * 7, vy = 2 + r.nextDouble() * 5, vz = (r.nextDouble() - 0.5) * 7;
            double y = g[1] + 1.5 + vy * e - 9 * e * e;
            if (y < g[1]) {
               continue;
            }
            m.color(Mesh.argb(200, 0xDDEEFF));
            m.push();
            m.translate(g[0] + vx * e, y, g[2] + vz * e);
            m.rotY(e * (5 + i));
            m.rotX(e * (3 + i));
            m.cube(-0.15, -0.15, -0.15, 0.3, 0.3, 0.3, ICE, ICE, 0, 0, 16, 16, 63);
            m.pop();
         }
         m.color(0xFFFFFFFF);
      }
   }

   /** Eisblock: Eis-Textur je Kachel, darüber die Abbau-Risse von Minecraft. */
   static void iceBox(Mesh m, double x0, double y0, double z0, double w, double h, double d, int crack) {
      int nw = Math.max(1, (int)Math.round(w)), nh = Math.max(1, (int)Math.round(h)), nd = Math.max(1, (int)Math.round(d));
      for (int pass = 0; pass < (crack > 0 ? 2 : 1); pass++) {
         Tex tx = pass == 0 ? ICE : CRACK[Math.min(9, crack)];
         double inf = pass == 0 ? 0 : 0.01;
         m.color(pass == 0 ? 0x78FFFFFF : 0xD0FFFFFF);
         double ax = x0 - inf, ay = y0 - inf, az = z0 - inf, bx = x0 + w + inf, by = y0 + h + inf, bz = z0 + d + inf;
         double sw = (bx - ax) / nw, sh = (by - ay) / nh, sd = (bz - az) / nd;
         for (int i = 0; i < nw; i++) {
            for (int j = 0; j < nh; j++) {
               double x = ax + i * sw, y = by - j * sh;
               m.face(new double[]{x, y, bz}, new double[]{x + sw, y, bz}, new double[]{x, y - sh, bz}, tx, 0, 0, 16, 16, false);
               m.face(new double[]{x + sw, y, az}, new double[]{x, y, az}, new double[]{x + sw, y - sh, az}, tx, 0, 0, 16, 16, false);
            }
         }
         for (int i = 0; i < nd; i++) {
            for (int j = 0; j < nh; j++) {
               double z = az + i * sd, y = by - j * sh;
               m.face(new double[]{ax, y, z}, new double[]{ax, y, z + sd}, new double[]{ax, y - sh, z}, tx, 0, 0, 16, 16, false);
               m.face(new double[]{bx, y, z + sd}, new double[]{bx, y, z}, new double[]{bx, y - sh, z + sd}, tx, 0, 0, 16, 16, false);
            }
         }
         for (int i = 0; i < nw; i++) {
            for (int j = 0; j < nd; j++) {
               double x = ax + i * sw, z = az + j * sd;
               m.face(new double[]{x, by, z}, new double[]{x + sw, by, z}, new double[]{x, by, z + sd}, tx, 0, 0, 16, 16, false);
            }
         }
      }
      m.color(0xFFFFFFFF);
   }

   // ================================================================ RAGNAROK: steigt nach dem Einschlag aus dem Krater

   static void ragnarok(Mesh m, double[] g, double yaw, long t, double[] eye) {
      if (t < 1700L) {
         return;
      }
      Figure f = new Figure();
      double sc = 2.6;
      double ts = t / 1000.0;
      double rise = ease((t - 1800.0) / 1100.0);
      double roar = smooth((t - 2700.0) / 250.0);
      f.rArm = 0.3 + 2.4 * roar + 0.1 * Math.sin(ts * 4);
      f.lArm = 0.3 + 2.4 * roar + 0.1 * Math.sin(ts * 4 + 1);
      f.rArmOut = 0.2 + 0.5 * roar;
      f.lArmOut = 0.2 + 0.5 * roar;
      f.headPitch = 0.6 * roar;
      f.lean = -0.15 * roar;
      double x = g[0] + (t < 2600L ? Math.sin(t / 25.0) * 0.05 : 0), y = g[1] - sc * 2.0 * (1 - rise), z = g[2];
      double pitch = 0;
      if (t >= 3050L) {
         double k = clamp01((t - 3050.0) / 520.0);
         double[] p = leap(g, eye, k, sc * 0.8);
         x = p[0];
         y = p[1];
         z = p[2];
         f.rArm = 1.8;
         f.lArm = 1.8;
         f.headPitch = 0.2;
         pitch = 0.45 * k;
      }
      m.color(t < 2400L ? 0xFFFFC8A0 : 0xFFFFFFFF);
      f.place(m, RAGNAROK, x, y, z, yaw, sc, pitch, 0);
      m.color(0xFFFFFFFF);
      keep(f, yaw);
   }

   // ================================================================ ALLIGATOR: schwimmt flach heran, Todesrolle, schnappt

   static void gator(Mesh m, double[] p, double moveYaw, double meYaw, long t, double[] eye) {
      Figure f = new Figure();
      double sc = 1.6;
      double ts = t / 1000.0;
      double yaw = moveYaw, pitch = Math.PI / 2 - 0.05, roll = 0, x = p[0], y = p[1], z = p[2];
      // Kraulen: Arme abwechselnd, Beine schlagen
      f.rArm = 2.4 + 0.9 * Math.sin(ts * 9);
      f.lArm = 2.4 - 0.9 * Math.sin(ts * 9);
      f.rLeg = 0.35 * Math.sin(ts * 12);
      f.lLeg = -0.35 * Math.sin(ts * 12);
      f.headPitch = 0.9;
      if (t >= 2400L && t < 3100L) {
         double k = (t - 2400.0) / 700.0;
         yaw = meYaw;
         roll = Math.PI * 2 * 3 * ease(k);
         y = p[1] + 0.3 * Math.sin(k * Math.PI);
         f.rArm = 3.0;
         f.lArm = 3.0;
      } else if (t >= 3100L) {
         double k = clamp01((t - 3100.0) / 420.0);
         double[] q = leap(p, eye, k, sc * 0.7);
         x = q[0];
         y = q[1] + 1.0 * k;
         z = q[2];
         yaw = meYaw;
         pitch = Math.PI / 2 * (1 - k * 0.6);
         // Kiefer: Arme schnappen zusammen
         double snap = Math.abs(Math.sin(k * Math.PI * 3));
         f.rArm = 2.2 + 0.9 * snap;
         f.lArm = 2.2 + 0.9 * snap;
         f.rArmOut = -0.3 + 0.6 * snap;
         f.lArmOut = -0.3 + 0.6 * snap;
      }
      // liegt flach: Drehpunkt in Hüfthöhe, also um diese Höhe absenken (halb im Boden/Wasser)
      f.place(m, GATOR, x, y - sc * 0.85, z, yaw, sc, pitch, roll);
      keep(f, yaw);
   }

   // ================================================================ PLHLEGBLAST: vom Lava-Geysir hochgeschleudert

   static void phleg(Mesh m, double[] g, double yaw, long t) {
      if (t < 1100L) {
         return;
      }
      Figure f = new Figure();
      f.legacy = true;
      double sc = 1.9;
      double ts = t / 1000.0;
      double x = g[0], y, z = g[2], pitch = 0, roll = 0;
      if (t < 2700L) {
         double s = (t - 1100.0) / 1600.0;
         y = g[1] + 7.0 * 4.0 * s * (1.0 - s) - 1.2;
         pitch = ts * 7;
         roll = ts * 3;
         // zappelt
         f.rArm = 2 + 1.2 * Math.sin(ts * 20);
         f.lArm = 2 - 1.2 * Math.sin(ts * 20);
         f.rArmOut = 0.8;
         f.lArmOut = 0.8;
         f.rLeg = 0.8 * Math.sin(ts * 18);
         f.lLeg = -0.8 * Math.sin(ts * 18);
      } else {
         double k = ease((t - 2900.0) / 700.0);
         y = g[1] - sc * 2.0 + sc * 2.0 * k + 0.08 * Math.sin(ts * 6);
         f.rArm = 2.6 * k;
         f.lArm = 2.6 * k;
         f.rArmOut = 0.7;
         f.lArmOut = 0.7;
         f.headPitch = 0.4 * k;
      }
      m.color(0xFFFFE0C0);
      f.place(m, PHLEG, x, y, z, yaw, sc, pitch, roll);
      m.color(0xFFFFFFFF);
      keep(f, yaw);
   }

   // ================================================================ FIERY SCUTTLER: Lava-Krabbe mit 6 Beinen und Scheren

   static void scuttler(Mesh m, double[] p, double yaw, long t, double hop, double scale) {
      double ts = t / 1000.0;
      m.push();
      m.translate(p[0], p[1] + hop, p[2]);
      m.rotY(Math.toRadians(-yaw));
      m.scale(scale);
      // Körper: der Original-Kopf, flach gedrückt
      m.push();
      m.translate(0, 0.55, 0);
      m.scale(1.25, 0.7, 1.0);
      m.head(SCUTTLER, 1.0, true);
      m.pop();
      // Beine: 3 je Seite, zwei Glieder, krabbeln gegengleich
      for (int side = -1; side <= 1; side += 2) {
         for (int i = 0; i < 3; i++) {
            double ph = ts * 16 + i * 2.1 + (side > 0 ? Math.PI : 0);
            m.push();
            m.translate(side * 0.55, 0.5, -0.3 + i * 0.3);
            m.rotY(side * (0.25 * (i - 1)));
            m.rotZ(side * (-0.5 + 0.25 * Math.sin(ph)));
            m.rotY(0.3 * Math.cos(ph));
            m.cube(side > 0 ? 0 : -0.55, -0.06, -0.06, 0.55, 0.12, 0.12, MAGMA, MAGMA, 0, 0, 16, 16, 63);
            m.translate(side * 0.55, 0, 0);
            m.rotZ(side * 1.2);
            m.cube(side > 0 ? 0 : -0.5, -0.05, -0.05, 0.5, 0.1, 0.1, MAGMA, MAGMA, 0, 16, 16, 32, 63);
            m.pop();
         }
         // Schere
         double pinch = Math.max(0, Math.sin(ts * 7 + side));
         m.push();
         m.translate(side * 0.4, 0.6, 0.55);
         m.rotY(side * 0.5);
         m.rotX(-0.4);
         m.cube(-0.12, -0.12, 0, 0.24, 0.24, 0.45, MAGMA, MAGMA, 0, 0, 16, 16, 63);
         m.translate(0, 0, 0.45);
         m.push();
         m.rotY(side * 0.35 * pinch);
         m.cube(-0.18, -0.1, 0, 0.18, 0.2, 0.35, MAGMA, MAGMA, 0, 32, 16, 48, 63);
         m.pop();
         m.push();
         m.rotY(-side * 0.35 * pinch);
         m.cube(0, -0.08, 0, 0.14, 0.16, 0.3, MAGMA, MAGMA, 0, 32, 16, 48, 63);
         m.pop();
         m.pop();
      }
      head = m.at(0, 0.6, 0);
      m.pop();
      facing = yaw;
   }

   // ================================================================ PHANTOM FISHER: flackert heran, Angel in der Hand

   static void phantom(Mesh m, double[] p, double yaw, long t, double vis, boolean reach) {
      Figure f = new Figure();
      f.legacy = true;
      double sc = 1.5;
      double ts = t / 1000.0;
      f.rArm = reach ? 1.5 : 0.7 + 0.1 * Math.sin(ts * 3);
      f.rArmTwist = 0.2;
      f.lArm = reach ? 1.7 : 0.15;
      f.lArmOut = 0.15;
      f.rLeg = 0.2;
      f.lLeg = 0.1;
      f.headPitch = reach ? 0.1 : -0.2;
      f.headRoll = 0.15 * Math.sin(ts * 5);
      m.color(Mesh.argb((int)(235 * vis), 0xFFFFFF));
      f.place(m, PHANTOM, p[0], p[1] - 0.4 + 0.1 * Math.sin(ts * 2.5), p[2], yaw, sc, 0, 0);
      m.color(0xFFFFFFFF);
      keep(f, yaw);
   }

   // ================================================================ BLUE RINGED OCTOPUS: Kopf + 8 Tentakel aus Gliedern

   static void octopus(Mesh m, double[] c, double yaw, long t, double scale, double puff) {
      double ts = t / 1000.0;
      m.push();
      m.translate(c[0], c[1], c[2]);
      m.rotY(Math.toRadians(-yaw));
      m.scale(scale);
      m.push();
      m.scale(1 + puff, 1 + puff * 0.6, 1 + puff);
      m.head(OCTO, 1.0, true);
      m.pop();
      for (int i = 0; i < 8; i++) {
         double a = i * Math.PI / 4 + 0.39;
         m.push();
         m.translate(Math.cos(a) * 0.36, -0.45, Math.sin(a) * 0.36);
         m.rotY(-a + Math.PI / 2);
         double w = 0.27;
         for (int j = 0; j < 6; j++) {
            double curl = 0.35 * Math.sin(ts * 4 + i * 0.8 - j * 0.9) + (j == 0 ? 0.6 : 0.12);
            m.rotX(curl);
            m.cube(-w / 2, -0.4, -w / 2, w, 0.4, w, OCTO, OCTO, 0, 8, 8, 16, 15);
            m.translate(0, -0.37, 0);
            w *= 0.82;
         }
         m.pop();
      }
      head = m.at(0, 0, 0.5);
      m.pop();
      facing = yaw;
   }

   // ================================================================ WATER HYDRA: Körper mit drei Köpfen auf Hälsen

   static void hydra(Mesh m, double[] g, double yaw, long t, double[] eye) {
      Figure f = new Figure();
      double sc = idle ? 1.0 : 2.0;
      double ts = t / 1000.0;
      double rise = idle ? 1.0 : ease((t - 200.0) / 900.0);
      double x = g[0], y = g[1] - sc * 2.1 * (1 - rise), z = g[2], pitch = 0;
      f.rArm = 0.5 + 0.2 * Math.sin(ts * 2);
      f.lArm = 0.5 + 0.2 * Math.sin(ts * 2 + 1);
      f.rArmOut = 0.3;
      f.lArmOut = 0.3;
      // mittlerer Kopf schnappt bei 2400
      double bite = snap(t, 2400L);
      f.headPitch = -0.3 * bite + 0.1;
      if (!idle && t >= 3200L) {
         double k = clamp01((t - 3200.0) / 450.0);
         double[] p = leap(g, eye, k, sc * 0.8);
         x = p[0];
         y = p[1];
         z = p[2];
         pitch = 0.4 * k;
         f.rArm = 1.8;
         f.lArm = 1.8;
      }
      f.place(m, HYDRA, x, y, z, yaw, sc, pitch, 0);
      keep(f, yaw);
      // Seitenköpfe auf Hälsen aus den Schultern
      double u = sc / 16.0;
      m.push();
      m.translate(x, y, z);
      m.rotY(Math.toRadians(-yaw));
      m.translate(0, 16 * u, 0);
      m.rotX(pitch);
      m.translate(0, -16 * u, 0);
      for (int side = -1; side <= 1; side += 2) {
         double b = snap(t, side < 0 ? 2000L : 2800L);
         m.push();
         m.translate(side * 5 * u, 23 * u, 0);
         double sway = 0.25 * Math.sin(ts * 2.4 + side);
         m.rotZ(side * -(0.55 + sway * 0.4));
         m.rotX(0.2 + 0.9 * b);
         for (int j = 0; j < 4; j++) {
            m.cube(-1.6 * u, 0, -1.6 * u, 3.2 * u, 4.2 * u, 3.2 * u, HYDRA, HYDRA, 20, 20, 28, 28, 63);
            m.translate(0, 3.9 * u, 0);
            m.rotZ(side * (0.18 + 0.08 * Math.sin(ts * 3 + j)));
            m.rotX(-0.12 - 0.2 * b);
         }
         m.translate(0, 3.5 * u, 0);
         m.rotZ(side * 0.9);
         m.rotX(-0.5 * b);
         m.head(HYDRA, 7 * u, true);
         m.pop();
      }
      m.pop();
   }

   /** Schnappen: 0 → 1 → 0 innerhalb 350 ms ab from. */
   static double snap(long t, long from) {
      return !idle && t >= from && t < from + 350L ? Math.sin((t - from) / 350.0 * Math.PI) : 0.0;
   }

   // ================================================================ Bestiarium: Vitrinen-Pose (Menü)

   /** Kreaturen mit 3D-Modell (Name → Skin-Schlüssel; „!“ = altes 64×32-Skin-Layout). */
   private static final java.util.Map<String, String> SHOW = java.util.Map.ofEntries(
      java.util.Map.entry("Thunder", "thunder!"), java.util.Map.entry("Lord Jawbus", "lord_jawbus"), java.util.Map.entry("Grim Reaper", "grim_reaper"),
      java.util.Map.entry("Great White Shark", "great_white_shark"), java.util.Map.entry("Sea Emperor", "the_loch_emperor!"), java.util.Map.entry("Yeti", "yeti"),
      java.util.Map.entry("Ragnarok", "ragnarok"), java.util.Map.entry("Alligator", "alligator"), java.util.Map.entry("Plhlegblast", "plhlegblast!"),
      java.util.Map.entry("Phantom Fisher", "phantom_fisher!"), java.util.Map.entry("Water Hydra", "water_hydra"), java.util.Map.entry("Fiery Scuttler", "*"),
      java.util.Map.entry("Blue Ringed Octopus", "*"), java.util.Map.entry("Reindrake", "*"), java.util.Map.entry("Wiki Tiki", "*"), java.util.Map.entry("Titanoboa", "*"));

   static boolean hasModel(String name) {
      return SHOW.containsKey(name);
   }

   private static final java.util.Map<String, double[]> SIZE = new java.util.HashMap<>();

   /** {Höhe, Breite} des Vitrinen-Modells (gemessen, zwischengespeichert). */
   static double[] showSize(String name) {
      return SIZE.computeIfAbsent(name, n -> {
         Mesh m = new Mesh();
         if (!showcase(m, n, 0L, 0.0) || m.quads.isEmpty()) {
            return new double[]{showHeight(n), 1.0};
         }
         double lo = 1e9, hi = -1e9, xl = 1e9, xh = -1e9;
         for (Mesh.Quad q : m.quads) {
            for (int i = 0; i < 12; i += 3) {
               xl = Math.min(xl, q.p[i]);
               xh = Math.max(xh, q.p[i]);
               lo = Math.min(lo, q.p[i + 1]);
               hi = Math.max(hi, q.p[i + 1]);
            }
         }
         return new double[]{Math.max(0.5, hi), Math.max(0.5, 2 * Math.max(Math.abs(xl), Math.abs(xh)))};
      });
   }

   /** Höhe des Modells in Blöcken (für die Kamera). */
   static double showHeight(String name) {
      return switch (name) {
         case "Fiery Scuttler" -> 1.6;
         case "Blue Ringed Octopus" -> 3.6;
         case "Reindrake" -> 3.6;
         case "Wiki Tiki" -> 4.4;
         case "Water Hydra" -> 2.9;
         case "Titanoboa" -> 3.0;
         default -> 2.05;
      };
   }

   /** Kreatur im Ursprung, dreht sich langsam; Blick nach -Z bei spin 0. false = kein Modell. */
   static boolean showcase(Mesh m, String name, long t, double spin) {
      if (MobScene.covers(name)) {
         // gleiche Hypixel-Modelle wie in der Vollbild-Szene
         m.push();
         m.rotY(Math.toRadians(-spin));
         MobScene.showcase(m, name, t);
         m.pop();
         return true;
      }
      String key = SHOW.get(name);
      if (key == null) {
         return false;
      }
      double ts = t / 1000.0;
      double yaw = 180 + spin;
      double[] o = {0, 0, 0};
      switch (name) {
         case "Fiery Scuttler" -> scuttler(m, o, yaw, t, Math.abs(Math.sin(ts * 3)) * 0.08, 1.3);
         case "Blue Ringed Octopus" -> octopus(m, new double[]{0, 2.3, 0}, yaw, t, 1.05, 0.04 * Math.sin(ts * 2));
         case "Reindrake" -> drake(m, new double[]{0, 1.2 + 0.1 * Math.sin(ts * 2), 0}, yaw, 0, t, 1.5);
         case "Wiki Tiki" -> totem(m, o, yaw, t, new double[]{ts * 50, -ts * 70, ts * 90}, new double[3], 1.0, 0);
         case "Titanoboa" -> boa(m, yaw, t);
         case "Water Hydra" -> {
            idle = true;
            try {
               hydra(m, o, yaw, t, o);
            } finally {
               idle = false;
            }
         }
         default -> {
            Figure f = new Figure();
            f.legacy = key.endsWith("!");
            Tex skin = Tex.head(key.replace("!", ""));
            f.rArm = 0.12 * Math.sin(ts * 1.7);
            f.lArm = -0.12 * Math.sin(ts * 1.7);
            f.rArmOut = 0.08 + 0.04 * Math.sin(ts * 2.1);
            f.lArmOut = 0.08 + 0.04 * Math.sin(ts * 2.1);
            f.headYaw = 0.35 * Math.sin(ts * 0.7);
            f.headPitch = 0.08 * Math.sin(ts * 1.1);
            if (name.equals("Alligator")) {
               f.rArm = 0.6 + 0.2 * Math.sin(ts * 2);
               f.lArm = 0.6 - 0.2 * Math.sin(ts * 2);
            }
            f.place(m, skin, 0, 0.02 * Math.sin(ts * 2.2), 0, yaw, 1.0, 0, 0);
         }
      }
      return true;
   }

   /** Vitrine als fertige Zeichen-Befehle für ein w×h-Feld (Software-3D, null = kein Modell). */
   static java.util.List<net.skynet.common.mesh.Raster.Op> showOps(String name, long t, int w, int h, double spin) {
      Mesh m = new Mesh();
      if (!showcase(m, name, t, spin)) {
         return null;
      }
      net.skynet.common.mesh.Raster r = new net.skynet.common.mesh.Raster();
      r.sw = w;
      r.sh = h;
      r.fogLayers = 0;
      r.ambient = 0.6;
      double[] size = showSize(name);
      double H = size[0];
      double fov = 38;
      double half = Math.toRadians(fov / 2);
      // passt Höhe und Breite (z. B. Drachenflügel) ins Feld
      double fit = Math.max(H * 0.56, Math.max(size[1] * 0.56 * h / (double)w, 0.95 * h / (double)w));
      r.cam.fov = fov;
      r.cam.x = 0;
      r.cam.y = H * 0.5 + 0.15;
      r.cam.z = -(fit / Math.tan(half) + 0.6);
      r.cam.yaw = 0;
      r.cam.pitch = 0.05;
      return r.render(m);
   }

   /** Hydra ohne Aufstieg, Bisse und Sprung (Vitrine). */
   private static boolean idle;

   /** Titanoboa eingerollt: Körper-Spirale aus Hautsegmenten, Kopf obenauf. */
   private static void boa(Mesh m, double yaw, long t) {
      Tex skin = Tex.head("titanoboa");
      double ts = t / 1000.0;
      m.push();
      m.rotY(Math.toRadians(-yaw));
      for (int i = 0; i < 22; i++) {
         double a = i * 0.55 + ts * 0.4, r = 1.05 - i * 0.03, s = 0.52 - i * 0.012;
         m.push();
         m.translate(Math.cos(a) * r, s / 2 + i * 0.035, Math.sin(a) * r);
         m.rotY(-a);
         m.color(i % 2 == 0 ? 0xFFFFFFFF : 0xFFC4CAB0);
         m.cube(-s / 2, -s / 2, -s / 2, s, s, s, skin, skin, 24, 8, 32, 16, 63);
         m.pop();
      }
      m.color(0xFFFFFFFF);
      m.push();
      m.translate(0, 1.35 + 0.06 * Math.sin(ts * 2), 0.1);
      m.rotX(-0.15);
      m.cube(-0.18, -0.9, -0.18, 0.36, 0.9, 0.36, skin, skin, 24, 8, 32, 16, 63);
      m.head(skin, 0.75, true);
      m.pop();
      m.pop();
   }

   // ================================================================ WIKI TIKI: geschnitzter Totempfahl, drei Köpfe drehen wie Walzen

   static final Tex T_WOOD = Tex.sky("item/tiki_wood", 16, 16), T_BAND = Tex.sky("item/tiki_band_gold", 16, 16), T_TOP = Tex.sky("item/tiki_top", 16, 16),
      T_FEATHER = Tex.sky("item/tiki_feathers", 16, 16), T_MASK = Tex.head("tiki_mask");
   static final Tex[] T_HEADS = {Tex.head("tiki_mask"), Tex.head("tiki_mask"), Tex.head("tiki_mask")};
   static final Tex FLAME = new Tex("minecraft:textures/particle/flame.png", 8, 8);

   /**
    * Totempfahl am Boden g, schaut nach yaw. headYaw/bump je Kopf (unten → oben), rise 0…1 (wächst aus dem Boden),
    * merge 0…1 (Jackpot: die drei Köpfe verschmelzen zur goldenen Tiki Mask).
    */
   static void totem(Mesh m, double[] g, double yaw, long t, double[] headYaw, double[] bump, double rise, double merge) {
      double ts = t / 1000.0;
      double hs = 0.95, gap = hs + 0.06, base = 0.75;
      m.push();
      m.translate(g[0], g[1] - (1 - rise) * 4.2, g[2]);
      m.rotY(Math.toRadians(-yaw));
      // Sockel: Pfahl mit Goldbändern
      m.cube(-0.36, 0, -0.36, 0.72, base, 0.72, T_WOOD, T_TOP, 0, 0, 16, 16, 15);
      m.cube(-0.4, base - 0.14, -0.4, 0.8, 0.14, 0.8, T_BAND, T_BAND, 0, 0, 16, 16, 63);
      m.cube(-0.4, 0.06, -0.4, 0.8, 0.12, 0.8, T_BAND, T_BAND, 0, 0, 16, 16, 63);
      double top = base;
      for (int i = 0; i < 3; i++) {
         double y = base + hs / 2 + i * gap * (1 - merge) + gap * merge + bump[i];
         double s = hs * (1 - 0.35 * merge);
         m.push();
         m.translate(0, y, 0);
         m.rotY(Math.toRadians(headYaw[i]));
         m.head(T_HEADS[i], s, true);
         m.pop();
         // Goldband zwischen den Köpfen
         if (i < 2 && merge < 0.5) {
            m.cube(-0.42, y + hs / 2 - 0.02, -0.42, 0.84, 0.1, 0.84, T_BAND, T_BAND, 0, 0, 16, 16, 63);
         }
         top = Math.max(top, y + s / 2);
      }
      // Jackpot: goldene Tiki Mask wächst aus der Mitte und leuchtet
      if (merge > 0) {
         m.push();
         m.translate(0, base + hs / 2 + gap, 0.05);
         m.rotY(Math.sin(ts * 3) * 0.2);
         m.glow(true);
         m.head(T_MASK, 1.3 * smooth(merge), true);
         m.glow(false);
         m.pop();
      }
      // Federkrone oben: gefächerte Federn
      for (int i = 0; i < 7; i++) {
         double a = (i - 3) * 0.32;
         m.push();
         m.translate(0, top - 0.05, -0.15);
         m.rotZ(a + 0.05 * Math.sin(ts * 4 + i));
         m.face(new double[]{-0.18, 1.0, 0}, new double[]{0.18, 1.0, 0}, new double[]{-0.18, 0, 0}, T_FEATHER, (i % 4) * 4, 0, (i % 4) * 4 + 4, 16, true);
         m.pop();
      }
      // Fackeln links und rechts
      for (int s = -1; s <= 1; s += 2) {
         m.push();
         m.translate(s * 1.3, 0, 0.3);
         m.cube(-0.06, 0, -0.06, 0.12, 1.5, 0.12, T_WOOD, T_WOOD, 0, 0, 16, 16, 63);
         m.glow(true);
         for (int k = 0; k < 3; k++) {
            m.sprite(0.03 * Math.sin(ts * 9 + k), 1.62 + k * 0.13, 0, 0.32 - k * 0.07, ts * (2 + k), FLAME, 0, 0, 8, 8);
         }
         m.glow(false);
         m.pop();
      }
      m.pop();
      facing = yaw;
   }

   // ================================================================ REINDRAKE: roter Rentier-Drache mit Flügeln

   static void drake(Mesh m, double[] p, double yaw, double pitch, long t, double scale) {
      double ts = t / 1000.0;
      Tex body = Tex.block("red_terracotta"), belly = Tex.block("white_terracotta"), horn = Tex.block("stripped_oak_log"),
         wing = Tex.block("red_wool");
      m.push();
      m.translate(p[0], p[1], p[2]);
      m.rotY(Math.toRadians(-yaw));
      m.rotX(pitch);
      m.scale(scale);
      // Rumpf + Bauch
      m.cube(-0.35, -0.3, -0.8, 0.7, 0.6, 1.6, body, body, 0, 0, 16, 16, 63);
      m.cube(-0.3, -0.32, -0.6, 0.6, 0.05, 1.2, belly, belly, 0, 0, 16, 16, 32);
      // Hals + Kopf
      m.push();
      m.translate(0, 0.15, 0.75);
      m.rotX(-0.5 + 0.1 * Math.sin(ts * 3));
      m.cube(-0.15, -0.15, 0, 0.3, 0.3, 0.6, body, body, 0, 0, 16, 16, 63);
      m.translate(0, 0.05, 0.6);
      m.rotX(0.55);
      m.cube(-0.22, -0.18, 0, 0.44, 0.36, 0.5, body, body, 0, 0, 16, 16, 63);
      m.cube(-0.14, -0.14, 0.5, 0.28, 0.22, 0.25, body, body, 0, 0, 16, 16, 63);
      // rote Nase (leuchtet)
      m.color(0xFFFF2020);
      m.glow(true);
      m.cube(-0.06, -0.02, 0.74, 0.12, 0.1, 0.06, WHITE, WHITE, 0, 0, 16, 16, 63);
      m.glow(false);
      // Augen
      m.color(0xFF101010);
      m.cube(-0.23, 0.02, 0.3, 0.02, 0.07, 0.07, WHITE, WHITE, 0, 0, 16, 16, 63);
      m.cube(0.21, 0.02, 0.3, 0.02, 0.07, 0.07, WHITE, WHITE, 0, 0, 16, 16, 63);
      m.color(0xFFFFFFFF);
      // Geweih
      for (int s = -1; s <= 1; s += 2) {
         m.push();
         m.translate(s * 0.15, 0.18, 0.15);
         m.rotZ(-s * 0.4);
         m.cube(-0.04, 0, -0.04, 0.08, 0.4, 0.08, horn, horn, 0, 0, 16, 16, 63);
         m.translate(0, 0.25, 0);
         m.rotZ(-s * 0.7);
         m.cube(-0.03, 0, -0.03, 0.06, 0.22, 0.06, horn, horn, 0, 0, 16, 16, 63);
         m.pop();
      }
      head = m.at(0, 0, 0.3);
      m.pop();
      // Flügel schlagen
      double flap = Math.sin(ts * 9) * 0.7;
      for (int s = -1; s <= 1; s += 2) {
         m.push();
         m.translate(s * 0.33, 0.25, 0.1);
         m.rotZ(s * flap);
         m.color(0xFFE0E0E0);
         m.face(new double[]{0, 0, 0.45}, new double[]{s * 1.4, 0, 0.1}, new double[]{0, 0, -0.45}, wing, 0, 0, 16, 16, true);
         m.color(0xFFFFFFFF);
         m.pop();
      }
      // Schwanz
      m.push();
      m.translate(0, 0, -0.8);
      m.rotX(0.3 + 0.2 * Math.sin(ts * 4));
      m.cube(-0.1, -0.1, -0.7, 0.2, 0.2, 0.7, body, body, 0, 0, 16, 16, 63);
      m.pop();
      // Beine
      for (int s = -1; s <= 1; s += 2) {
         for (int f = -1; f <= 1; f += 2) {
            m.push();
            m.translate(s * 0.22, -0.3, f * 0.5);
            m.rotX(0.4 * Math.sin(ts * 6 + s + f));
            m.cube(-0.07, -0.45, -0.07, 0.14, 0.45, 0.14, body, body, 0, 0, 16, 16, 63);
            m.pop();
         }
      }
      m.pop();
      facing = yaw;
   }
}
