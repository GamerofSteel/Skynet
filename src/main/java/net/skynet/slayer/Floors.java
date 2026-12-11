package net.skynet.slayer;

/**
 * Voxel-Bosse der Dungeon-Floors für das Reveal-Kino (Voxel-Kind 11–17 = F1–F7).
 * F1 Bonzo (Clown + Ballon), F2 Scarf (Schal + Stab), F3 Professor (Laborkittel + 4 Guardians),
 * F4 Thorn (schwebender Geist mit Geweih), F5 Livid (Kapuze + Dolch), F6 Sadans Giant (riesig, Diamant-Rüstung, Schwert),
 * F7 Wither (drei Köpfe, Wirbelsäule, Rippen).
 */
final class Floors {
   private Floors() {
   }

   private static void humanoid(Voxel.Model m) {
      m.add("legL", null, -2.0F, 12.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("legR", null, 2.0F, 12.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("body", null, 0.0F, 12.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F);
      m.add("head", "body", 0.0F, 12.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8.0F, 8.0F, 8.0F);
      m.add("eyeL", "head", 0.0F, 0.0F, 0.0F, -3.0F, 3.5F, -4.25F, 2.0F, 1.0F, 0.3F, true);
      m.add("eyeR", "head", 0.0F, 0.0F, 0.0F, 1.0F, 3.5F, -4.25F, 2.0F, 1.0F, 0.3F, true);
      m.add("armL", "body", -6.0F, 10.0F, 0.0F, -2.0F, -10.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("armR", "body", 6.0F, 10.0F, 0.0F, -2.0F, -10.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.eye("head", -2.0F, 4.0F, -4.4F);
      m.eye("head", 2.0F, 4.0F, -4.4F);
      m.height = 32.0F;
   }

   static void model(Voxel.Model m, int kind) {
      switch (kind) {
         case 11 -> {
            humanoid(m);
            m.add("nose", "head", 0.0F, 0.0F, 0.0F, -1.0F, 2.5F, -5.3F, 2.0F, 2.0F, 1.3F);
            m.add("hairL", "head", 0.0F, 0.0F, 0.0F, -5.6F, 2.5F, -2.5F, 1.6F, 5.0F, 6.0F);
            m.add("hairR", "head", 0.0F, 0.0F, 0.0F, 4.0F, 2.5F, -2.5F, 1.6F, 5.0F, 6.0F);
            m.add("hat", "head", 0.0F, 8.0F, 0.0F, -2.5F, 0.0F, -2.5F, 5.0F, 4.0F, 5.0F);
            m.add("pom", "hat", 0.0F, 0.0F, 0.0F, -1.0F, 4.0F, -1.0F, 2.0F, 2.0F, 2.0F, true);
            m.add("ruff", "body", 0.0F, 11.0F, 0.0F, -5.0F, 0.0F, -3.0F, 10.0F, 2.0F, 6.0F);
            m.add("string", null, 8.0F, 12.0F, -1.0F, -0.25F, 0.0F, -0.25F, 0.5F, 20.0F, 0.5F);
            m.add("balloon", "string", 0.0F, 20.0F, 0.0F, -3.0F, 0.0F, -3.0F, 6.0F, 7.0F, 6.0F, true);
         }
         case 12 -> {
            humanoid(m);
            m.add("scarf", "body", 0.0F, 10.0F, 0.0F, -4.6F, 0.0F, -2.6F, 9.2F, 2.5F, 5.2F);
            m.add("tail", "scarf", 2.5F, 0.0F, -2.6F, -1.2F, -9.0F, -0.6F, 2.4F, 9.0F, 0.6F);
            m.add("staff", "armR", 0.0F, -10.0F, 0.0F, -0.6F, -4.0F, -0.6F, 1.2F, 24.0F, 1.2F);
            m.add("orb", "staff", 0.0F, 20.0F, 0.0F, -1.6F, 0.0F, -1.6F, 3.2F, 3.2F, 3.2F, true);
         }
         case 13 -> {
            humanoid(m);
            m.add("glasses", "head", 0.0F, 0.0F, 0.0F, -4.2F, 3.0F, -4.6F, 8.4F, 2.0F, 0.3F);
            m.add("coat", "body", 0.0F, 0.0F, 0.0F, -4.3F, -6.0F, -2.3F, 8.6F, 6.0F, 4.6F);

            for (int i = 0; i < 4; i++) {
               m.add("g" + i, null, 0.0F, 20.0F, 0.0F, -4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 8.0F);
               m.add("ge" + i, "g" + i, 0.0F, 0.0F, 0.0F, -1.5F, -1.5F, -4.4F, 3.0F, 3.0F, 0.5F, true);
               m.add("gs" + i, "g" + i, 0.0F, 0.0F, 0.0F, -0.6F, 4.0F, -0.6F, 1.2F, 2.0F, 1.2F);
               m.add("gt" + i, "g" + i, 0.0F, 0.0F, 4.0F, -1.5F, -1.5F, 0.0F, 3.0F, 3.0F, 6.0F);
               m.eye("g" + i, 0.0F, 0.0F, -4.6F);
            }
         }
         case 14 -> {
            m.add("body", null, 0.0F, 10.0F, 0.0F, -4.0F, 0.0F, -2.5F, 8.0F, 12.0F, 5.0F);
            m.add("wisp", "body", 0.0F, 0.0F, 0.0F, -3.0F, -7.0F, -2.0F, 6.0F, 7.0F, 4.0F);
            m.add("wisp2", "wisp", 0.0F, -7.0F, 0.0F, -1.5F, -6.0F, -1.0F, 3.0F, 6.0F, 2.0F);
            m.add("head", "body", 0.0F, 12.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8.0F, 8.0F, 8.0F);
            m.add("eyeL", "head", 0.0F, 0.0F, 0.0F, -3.0F, 3.5F, -4.25F, 2.0F, 1.0F, 0.3F, true);
            m.add("eyeR", "head", 0.0F, 0.0F, 0.0F, 1.0F, 3.5F, -4.25F, 2.0F, 1.0F, 0.3F, true);
            m.add("antL", "head", -3.0F, 8.0F, 0.0F, -0.6F, 0.0F, -0.6F, 1.2F, 8.0F, 1.2F);
            m.add("antL2", "antL", 0.0F, 4.0F, 0.0F, -3.5F, 0.0F, -0.5F, 3.5F, 1.0F, 1.0F);
            m.add("antL3", "antL2", -3.5F, 0.0F, 0.0F, -0.5F, 0.0F, -0.5F, 1.0F, 3.0F, 1.0F);
            m.add("antR", "head", 3.0F, 8.0F, 0.0F, -0.6F, 0.0F, -0.6F, 1.2F, 8.0F, 1.2F);
            m.add("antR2", "antR", 0.0F, 4.0F, 0.0F, 0.0F, 0.0F, -0.5F, 3.5F, 1.0F, 1.0F);
            m.add("antR3", "antR2", 3.5F, 0.0F, 0.0F, -0.5F, 0.0F, -0.5F, 1.0F, 3.0F, 1.0F);
            m.add("armL", "body", -5.5F, 10.0F, 0.0F, -1.5F, -11.0F, -1.5F, 3.0F, 12.0F, 3.0F);
            m.add("armR", "body", 5.5F, 10.0F, 0.0F, -1.5F, -11.0F, -1.5F, 3.0F, 12.0F, 3.0F);
            m.eye("head", -2.0F, 4.0F, -4.4F);
            m.eye("head", 2.0F, 4.0F, -4.4F);
            m.height = 32.0F;
         }
         case 15 -> {
            humanoid(m);
            m.add("hood", "head", 0.0F, 0.0F, 0.0F, -4.6F, 2.0F, -3.6F, 9.2F, 7.0F, 8.2F);
            m.add("grip", "armR", 0.0F, -9.0F, 0.0F, -0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 3.0F);
            m.add("blade", "grip", 0.0F, 0.0F, -2.0F, -0.6F, -0.4F, -8.0F, 1.2F, 0.8F, 8.0F, true);
         }
         case 16 -> {
            humanoid(m);
            m.add("helm", "head", 0.0F, 0.0F, 0.0F, -4.4F, 5.0F, -4.4F, 8.8F, 3.4F, 8.8F);
            m.add("grip", "armR", 0.0F, -9.0F, 0.0F, -0.5F, -0.5F, -3.0F, 1.0F, 1.0F, 5.0F);
            m.add("guard", "grip", 0.0F, 0.0F, -3.0F, -3.5F, -1.0F, -1.0F, 7.0F, 2.0F, 1.0F);
            m.add("blade", "grip", 0.0F, 0.0F, -4.0F, -1.3F, -0.6F, -22.0F, 2.6F, 1.2F, 22.0F);
         }
         default -> {
            m.add("spine", null, 0.0F, 6.0F, 0.0F, -1.5F, 0.0F, -1.5F, 3.0F, 14.0F, 3.0F);
            m.add("rib0", "spine", 0.0F, 10.0F, 0.0F, -5.0F, 0.0F, -1.5F, 10.0F, 1.5F, 3.0F);
            m.add("rib1", "spine", 0.0F, 7.0F, 0.0F, -4.0F, 0.0F, -1.5F, 8.0F, 1.5F, 3.0F);
            m.add("rib2", "spine", 0.0F, 4.0F, 0.0F, -3.0F, 0.0F, -1.5F, 6.0F, 1.5F, 3.0F);
            m.add("tail", "spine", 0.0F, 0.0F, 0.0F, -1.0F, -7.0F, -1.0F, 2.0F, 7.0F, 2.0F);
            m.add("shoulders", "spine", 0.0F, 14.0F, 0.0F, -10.0F, 0.0F, -2.0F, 20.0F, 3.0F, 4.0F);
            m.add("head", "shoulders", 0.0F, 3.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8.0F, 8.0F, 8.0F);
            m.add("eyeL", "head", 0.0F, 0.0F, 0.0F, -3.0F, 3.5F, -4.25F, 2.0F, 1.0F, 0.3F, true);
            m.add("eyeR", "head", 0.0F, 0.0F, 0.0F, 1.0F, 3.5F, -4.25F, 2.0F, 1.0F, 0.3F, true);
            m.add("headL", "shoulders", -8.0F, 3.0F, 0.0F, -3.0F, 0.0F, -3.0F, 6.0F, 6.0F, 6.0F);
            m.add("headR", "shoulders", 8.0F, 3.0F, 0.0F, -3.0F, 0.0F, -3.0F, 6.0F, 6.0F, 6.0F);
            m.eye("head", -2.0F, 4.0F, -4.4F);
            m.eye("head", 2.0F, 4.0F, -4.4F);
            m.eye("headL", -1.4F, 3.0F, -3.4F);
            m.eye("headL", 1.4F, 3.0F, -3.4F);
            m.eye("headR", -1.4F, 3.0F, -3.4F);
            m.eye("headR", 1.4F, 3.0F, -3.4F);
            m.height = 30.0F;
         }
      }
   }

   private static void paint(RevealArt.Canvas c, Voxel.Part p, int col, float noise, long seed) {
      if (p != null) {
         Voxel.skin(c, p, col, noise, seed);
         Voxel.edges(c, p, 0.8F);
      }
   }

   /** Gesicht (Front des Kopfes): Augenhöhlen + Mund. */
   private static void face(RevealArt.Canvas c, Voxel.Part h, int eye, int mouth) {
      Voxel.fr(c, h, 3, 1.0F, 3.0F, 2.0F, 2.0F, eye);
      Voxel.fr(c, h, 3, 5.0F, 3.0F, 2.0F, 2.0F, eye);
      Voxel.fr(c, h, 3, 2.0F, 6.0F, 4.0F, 1.0F, mouth);
   }

   private static void limbs(RevealArt.Canvas c, Voxel.Model m, int arms, int legs, int hands, int shoes) {
      for (String s : new String[]{"armL", "armR"}) {
         Voxel.Part p = m.p(s);
         if (p != null) {
            paint(c, p, arms, 0.2F, s.hashCode());

            for (int f = 2; f < 6; f++) {
               Voxel.fr(c, p, f, 0.0F, 9.0F, 4.0F, 3.0F, hands);
            }

            Voxel.fr(c, p, 1, 0.0F, 0.0F, 4.0F, 4.0F, hands);
         }
      }

      for (String s : new String[]{"legL", "legR"}) {
         Voxel.Part p = m.p(s);
         if (p != null) {
            paint(c, p, legs, 0.2F, s.hashCode());

            for (int f = 2; f < 6; f++) {
               Voxel.fr(c, p, f, 0.0F, 10.0F, 4.0F, 2.0F, shoes);
            }
         }
      }
   }

   static void skin(RevealArt.Canvas c, Voxel.Model m, int kind) {
      switch (kind) {
         case 11 -> {
            int white = -1052689;
            limbs(c, m, -43691, -11184641, white, -14013910);
            Voxel.Part b = m.p("body");
            paint(c, b, -256, 0.15F, 1L);

            for (int y = 1; y < 12; y += 3) {
               for (int x = (y / 3) % 2; x < 8; x += 3) {
                  Voxel.fr(c, b, 3, x, y, 1.5F, 1.5F, (x + y) % 2 == 0 ? -43691 : -11184641);
               }
            }

            Voxel.Part h = m.p("head");
            paint(c, h, white, 0.08F, 2L);
            Voxel.fr(c, h, 3, 1.0F, 2.0F, 2.0F, 1.0F, -11184641);
            Voxel.fr(c, h, 3, 5.0F, 2.0F, 2.0F, 1.0F, -11184641);
            face(c, h, -15724528, -2293760);
            Voxel.fr(c, h, 3, 1.0F, 5.5F, 6.0F, 1.0F, -2293760);
            paint(c, m.p("nose"), -1179648, 0.1F, 3L);
            paint(c, m.p("hairL"), -12303105, 0.3F, 4L);
            paint(c, m.p("hairR"), -12303105, 0.3F, 5L);
            paint(c, m.p("hat"), -43691, 0.15F, 6L);
            Voxel.bands(c, m.p("hat"), -256, 2, 1);
            Voxel.skin(c, m.p("pom"), -256, 0.1F, 7L);
            paint(c, m.p("ruff"), white, 0.12F, 8L);
            Voxel.skin(c, m.p("string"), -2236963, 0.05F, 9L);
            Voxel.skin(c, m.p("balloon"), -1179648, 0.12F, 10L);
            Voxel.fr(c, m.p("balloon"), 3, 1.0F, 1.0F, 1.5F, 2.0F, -26215);
            Voxel.skin(c, m.p("eyeL"), -1, 0.05F, 11L);
            Voxel.skin(c, m.p("eyeR"), -1, 0.05F, 12L);
         }
         case 12 -> {
            int robe = -14740456;
            limbs(c, m, robe, -15329770, -3954020, -16119286);
            Voxel.Part b = m.p("body");
            paint(c, b, robe, 0.22F, 1L);
            Voxel.fr(c, b, 3, 3.0F, 2.0F, 2.0F, 10.0F, -12639424);
            Voxel.Part h = m.p("head");
            paint(c, h, -3954020, 0.12F, 2L);
            int[] r = Voxel.reg(h, 0);
            c.rect(r[0], r[1], r[0] + r[2], r[1] + r[3], -13426136);
            Voxel.fr(c, h, 3, 0.0F, 0.0F, 8.0F, 2.0F, -13426136);
            face(c, h, -15724528, -9437184);
            paint(c, m.p("scarf"), -5636096, 0.2F, 3L);
            Voxel.bands(c, m.p("scarf"), -9437184, 2, 1);
            paint(c, m.p("tail"), -5636096, 0.2F, 4L);
            paint(c, m.p("staff"), -11583174, 0.3F, 5L);
            Voxel.skin(c, m.p("orb"), -5635926, 0.2F, 6L);
            Voxel.skin(c, m.p("eyeL"), -65536, 0.05F, 7L);
            Voxel.skin(c, m.p("eyeR"), -65536, 0.05F, 8L);
         }
         case 13 -> {
            int coat = -1250068;
            limbs(c, m, coat, -14540218, -2836566, -15132391);
            Voxel.Part b = m.p("body");
            paint(c, b, coat, 0.1F, 1L);
            Voxel.fr(c, b, 3, 3.0F, 0.0F, 2.0F, 12.0F, -12895429);
            Voxel.fr(c, b, 3, 3.5F, 0.0F, 1.0F, 4.0F, -5636096);
            paint(c, m.p("coat"), coat, 0.1F, 2L);
            Voxel.Part h = m.p("head");
            paint(c, h, -2836566, 0.1F, 3L);
            int[] r = Voxel.reg(h, 0);
            c.rect(r[0], r[1], r[0] + r[2], r[1] + r[3], -6250336);
            Voxel.fr(c, h, 2, 0.0F, 0.0F, 8.0F, 3.0F, -6250336);
            Voxel.fr(c, h, 4, 0.0F, 0.0F, 8.0F, 3.0F, -6250336);
            Voxel.fr(c, h, 3, 2.0F, 6.0F, 4.0F, 1.0F, -9408400);
            Voxel.Part gl = m.p("glasses");
            Voxel.skin(c, gl, -15724528, 0.05F, 4L);
            Voxel.fr(c, gl, 3, 0.5F, 0.3F, 3.0F, 1.4F, -6697729);
            Voxel.fr(c, gl, 3, 4.9F, 0.3F, 3.0F, 1.4F, -6697729);
            Voxel.skin(c, m.p("eyeL"), -11141121, 0.05F, 5L);
            Voxel.skin(c, m.p("eyeR"), -11141121, 0.05F, 6L);

            for (int i = 0; i < 4; i++) {
               Voxel.Part g = m.p("g" + i);
               paint(c, g, -10900340, 0.3F, 10 + i);
               Voxel.specks(c, g, -7158355, 0.15F, 20 + i);
               Voxel.bands(c, g, -12620157, 3, 1);
               Voxel.skin(c, m.p("ge" + i), -1, 0.05F, 30 + i);
               Voxel.fr(c, m.p("ge" + i), 3, 1.0F, 1.0F, 1.0F, 1.0F, -13421773);
               paint(c, m.p("gs" + i), -1517645, 0.1F, 40 + i);
               paint(c, m.p("gt" + i), -12620157, 0.3F, 50 + i);
            }
         }
         case 14 -> {
            int pale = -3342388;
            for (String s : new String[]{"body", "wisp", "wisp2", "armL", "armR"}) {
               paint(c, m.p(s), pale, 0.3F, s.hashCode());
               Voxel.specks(c, m.p(s), -7864457, 0.18F, s.hashCode() + 1);
            }

            Voxel.Part h = m.p("head");
            paint(c, h, pale, 0.2F, 2L);
            face(c, h, -16119286, -13421773);
            Voxel.fr(c, h, 3, 3.0F, 4.5F, 2.0F, 1.0F, -7864457);

            for (String s : new String[]{"antL", "antL2", "antL3", "antR", "antR2", "antR3"}) {
               paint(c, m.p(s), -2830409, 0.25F, s.hashCode());
            }

            Voxel.skin(c, m.p("eyeL"), -11141291, 0.05F, 3L);
            Voxel.skin(c, m.p("eyeR"), -11141291, 0.05F, 4L);
         }
         case 15 -> {
            int suit = -15200227;
            limbs(c, m, suit, -15724528, -2302756, -16777216);
            Voxel.Part b = m.p("body");
            paint(c, b, suit, 0.2F, 1L);
            Voxel.fr(c, b, 3, 3.0F, 0.0F, 2.0F, 12.0F, -11206570);
            Voxel.Part h = m.p("head");
            paint(c, h, -2302756, 0.08F, 2L);
            Voxel.fr(c, h, 3, 1.0F, 3.0F, 2.0F, 1.0F, -16777216);
            Voxel.fr(c, h, 3, 5.0F, 3.0F, 2.0F, 1.0F, -16777216);
            Voxel.fr(c, h, 3, 1.0F, 5.0F, 1.0F, 1.0F, -16777216);
            Voxel.fr(c, h, 3, 6.0F, 5.0F, 1.0F, 1.0F, -16777216);
            Voxel.fr(c, h, 3, 2.0F, 6.0F, 4.0F, 1.0F, -16777216);
            paint(c, m.p("hood"), -14286808, 0.25F, 3L);
            paint(c, m.p("grip"), -13426136, 0.2F, 4L);
            Voxel.skin(c, m.p("blade"), -3355393, 0.1F, 5L);
            Voxel.skin(c, m.p("eyeL"), -5635926, 0.05F, 6L);
            Voxel.skin(c, m.p("eyeR"), -5635926, 0.05F, 7L);
         }
         case 16 -> {
            int dia = -14295603;
            int sk = -11765190;
            limbs(c, m, sk, dia, sk, -14540254);
            for (String s : new String[]{"legL", "legR"}) {
               Voxel.bands(c, m.p(s), -15489125, 4, 1);
            }

            Voxel.Part b = m.p("body");
            paint(c, b, dia, 0.18F, 1L);
            Voxel.specks(c, b, -6684673, 0.1F, 2L);
            Voxel.fr(c, b, 3, 3.5F, 0.0F, 1.0F, 12.0F, -15489125);
            Voxel.Part h = m.p("head");
            paint(c, h, sk, 0.28F, 3L);
            Voxel.specks(c, h, -13413078, 0.12F, 4L);
            face(c, h, -15985654, -15069686);
            paint(c, m.p("helm"), dia, 0.18F, 5L);
            Voxel.specks(c, m.p("helm"), -6684673, 0.12F, 6L);
            paint(c, m.p("grip"), -11915754, 0.3F, 7L);
            paint(c, m.p("guard"), -14295603, 0.2F, 8L);
            Voxel.Part bl = m.p("blade");
            Voxel.skin(c, bl, -6684673, 0.12F, 9L);
            Voxel.fr(c, bl, 0, 0.0F, 0.0F, 1.0F, 22.0F, -1);
            Voxel.skin(c, m.p("eyeL"), -22016, 0.05F, 10L);
            Voxel.skin(c, m.p("eyeR"), -22016, 0.05F, 11L);
         }
         default -> {
            int bone = -14013910;
            for (String s : new String[]{"spine", "rib0", "rib1", "rib2", "tail", "shoulders"}) {
               paint(c, m.p(s), bone, 0.3F, s.hashCode());
               Voxel.specks(c, m.p(s), -15724528, 0.2F, s.hashCode() + 7);
            }

            for (String s : new String[]{"head", "headL", "headR"}) {
               Voxel.Part h = m.p(s);
               paint(c, h, -13421773, 0.25F, s.hashCode());
               Voxel.specks(c, h, -15724528, 0.15F, s.hashCode() + 3);
               int[] r = Voxel.reg(h, 3);
               float k = r[2] / 8.0F;
               Voxel.fr(c, h, 3, 1.0F * k, 3.0F * k, 2.0F * k, 2.0F * k, -16777216);
               Voxel.fr(c, h, 3, 5.0F * k, 3.0F * k, 2.0F * k, 2.0F * k, -16777216);
               Voxel.fr(c, h, 3, 2.0F * k, 6.0F * k, 4.0F * k, 1.0F, -16777216);
            }

            Voxel.skin(c, m.p("eyeL"), -2065409, 0.05F, 1L);
            Voxel.skin(c, m.p("eyeR"), -2065409, 0.05F, 2L);
         }
      }
   }

   private static void set(Voxel.Model m, String n, float rx, float ry, float rz) {
      Voxel.Part p = m.p(n);
      if (p != null) {
         p.rx = rx;
         p.ry = ry;
         p.rz = rz;
      }
   }

   /** Fortschritt der Floor-Aktion (0 = Start, 1 = Drop, > 1 danach), von RevealScreen gesetzt. */
   public static float act = 0.0F;

   static void pose(Voxel.Model m, int kind, float ts, float rise, float rage) {
      float br = (float)Math.sin(ts * 2.2);
      float walk = (float)Math.sin(ts * 3.0F) * 0.22F * (1.0F - rise * 0.6F);
      if (kind != 14 && kind != 17) {
         set(m, "legL", walk, 0.0F, 0.0F);
         set(m, "legR", -walk, 0.0F, 0.0F);
         set(m, "armL", -walk - 0.1F * rage, 0.0F, -0.08F - 0.05F * br);
         set(m, "head", 0.06F * (float)Math.sin(ts * 1.4), 0.25F * (float)Math.sin(ts * 0.7), 0.0F);
         m.p("body").oy = br * 0.3F;
      }

      switch (kind) {
         case 11 -> {
            set(m, "armR", -0.15F, 0.0F, 0.25F);
            Voxel.Part s = m.p("string");
            s.rz = 0.08F * (float)Math.sin(ts * 1.6);
            s.rx = 0.05F * (float)Math.sin(ts * 1.1);
            m.p("balloon").oy = 0.6F * (float)Math.sin(ts * 2.0F);
            set(m, "hat", 0.0F, 0.0F, 0.15F * (float)Math.sin(ts * 3.0F));
         }
         case 12 -> {
            set(m, "armR", -0.35F - 0.5F * rage, 0.0F, 0.1F);
            set(m, "tail", 0.15F + 0.1F * (float)Math.sin(ts * 2.5F), 0.0F, 0.05F * br);
            m.p("orb").ry = ts * 2.0F;
         }
         case 13 -> {
            set(m, "armR", -1.2F - 0.4F * rage, 0.0F, 0.2F);

            for (int i = 0; i < 4; i++) {
               Voxel.Part g = m.p("g" + i);
               double an = ts * 0.9 + i * Math.PI / 2.0;
               g.ox = (float)Math.cos(an) * 17.0F;
               g.oz = (float)Math.sin(an) * 12.0F;
               g.oy = 3.0F * (float)Math.sin(ts * 1.6 + i);
               g.ry = 0.35F * (float)Math.sin(ts * 1.2 + i);
               set(m, "gt" + i, 0.0F, 0.4F * (float)Math.sin(ts * 4.0 + i), 0.0F);
            }
         }
         case 14 -> {
            m.p("body").oy = br * 0.9F;
            set(m, "armL", -0.3F + 0.2F * br, 0.0F, -0.3F - 0.2F * rage);
            set(m, "armR", -0.3F - 0.2F * br, 0.0F, 0.3F + 0.2F * rage);
            set(m, "wisp", 0.0F, 0.0F, 0.15F * (float)Math.sin(ts * 2.4F));
            set(m, "wisp2", 0.0F, 0.0F, 0.25F * (float)Math.sin(ts * 2.9F));
            set(m, "head", -0.1F * rage, 0.3F * (float)Math.sin(ts * 0.8), 0.0F);
         }
         case 15 -> set(m, "armR", -1.4F - 0.3F * rage + 0.15F * br, 0.0F, 0.1F);
         case 16 -> {
            set(m, "armR", -0.5F - 0.9F * rage, 0.0F, 0.15F);
            // Aktion: linker Arm greift ins Loch und reißt den Drop heraus.
            float reach = act <= 0.0F ? 0.0F : Math.min(1.0F, act / 0.7F);
            reach = reach * reach * (3.0F - 2.0F * reach);
            float yank = act >= 1.0F ? Math.min(1.0F, (act - 1.0F) * 5.0F) : 0.0F;
            float back = act >= 1.3F ? Math.min(1.0F, (act - 1.3F) * 2.5F) : 0.0F;
            if (reach > 0.0F) {
               set(m, "armL", -1.0F * reach - 1.9F * yank * (1.0F - back), 0.0F, -0.1F + 0.15F * reach);
               set(m, "head", 0.35F * reach * (1.0F - yank), 0.0F, 0.0F);
            }
         }
         default -> {
            m.p("spine").oy = br * 0.5F;
            set(m, "head", -0.1F * rage, 0.2F * (float)Math.sin(ts * 0.7), 0.0F);
            set(m, "headL", 0.0F, 0.45F * (float)Math.sin(ts * 1.3), 0.1F);
            set(m, "headR", 0.0F, -0.45F * (float)Math.sin(ts * 1.1), -0.1F);
            set(m, "tail", 0.3F * (float)Math.sin(ts * 1.8), 0.0F, 0.0F);

            for (int i = 0; i < 3; i++) {
               set(m, "rib" + i, 0.0F, 0.0F, 0.05F * (float)Math.sin(ts * 2.0 + i));
            }
         }
      }
   }
}
