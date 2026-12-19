package net.skynet.slayer;

/** Modelle der Reveal-Bühne: Maße und UV wie im Spiel, Texturen aus dem Spiel. Vorn ist -z, y nach oben. */
final class StageModels {
   private final Stage.Atlas a;

   StageModels(Stage.Atlas a) {
      this.a = a;
   }

   // ---------------------------------------------------------------- Figuren

   /** Humanoid; slim = 2 Pixel breite Glieder (Skelette), wide64 = eigene linke Glieder in der Textur. */
   Stage.Model human(int[] t, int[] head, boolean hat, int limb, boolean own) {
      Stage.Model m = new Stage.Model();
      int o = limb / 2;
      m.uv("legR", null, t, 0, 16, -2.0F, 12.0F, 0.0F, -o, -12.0F, -o, limb, 12, limb, 0.0F);
      Stage.Part l = m.uv("legL", null, t, own ? 16 : 0, own ? 48 : 16, 2.0F, 12.0F, 0.0F, -o, -12.0F, -o, limb, 12, limb, 0.0F);
      m.uv("body", null, t, 16, 16, 0.0F, 12.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.0F);
      m.uv("head", "body", head, 0, 0, 0.0F, 12.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8, 8, 8, 0.0F);
      if (hat) {
         m.uv("hat", "head", head, 32, 0, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8, 8, 8, 0.5F).both();
      }
      m.uv("armR", "body", t, 40, 16, -5.0F, 10.0F, 0.0F, limb == 4 ? -3.0F : -1.0F, -10.0F, -o, limb, 12, limb, 0.0F);
      Stage.Part r = m.uv("armL", "body", t, own ? 32 : 40, own ? 48 : 16, 5.0F, 10.0F, 0.0F, -1.0F, -10.0F, -o, limb, 12, limb, 0.0F);
      if (!own) {
         l.mir();
         r.mir();
      }
      return m;
   }

   void armor(Stage.Model m, String chest, String legs, String boots) {
      if (legs != null) {
         int[] t = this.a.mob("equipment/humanoid_leggings/" + legs);
         m.uv("lgB", "body", t, 16, 16, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.5F);
         m.uv("lgR", "legR", t, 0, 16, 0.0F, 0.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4, 12, 4, 0.5F);
         m.uv("lgL", "legL", t, 0, 16, 0.0F, 0.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4, 12, 4, 0.5F).mir();
      }
      if (boots != null) {
         int[] t = this.a.mob("equipment/humanoid/" + boots);
         m.uv("btR", "legR", t, 0, 16, 0.0F, 0.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4, 12, 4, 1.0F);
         m.uv("btL", "legL", t, 0, 16, 0.0F, 0.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4, 12, 4, 1.0F).mir();
      }
      if (chest != null) {
         int[] t = this.a.mob("equipment/humanoid/" + chest);
         m.uv("chB", "body", t, 16, 16, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8, 12, 4, 1.01F);
         m.uv("chR", "armR", t, 40, 16, 0.0F, 0.0F, 0.0F, -3.0F, -10.0F, -2.0F, 4, 12, 4, 1.0F);
         m.uv("chL", "armL", t, 40, 16, 0.0F, 0.0F, 0.0F, -1.0F, -10.0F, -2.0F, 4, 12, 4, 1.0F).mir();
      }
   }

   /** Item als 1 Pixel dicke Platte aus Würfeln, gehalten im Teil parent. */
   void held(Stage.Model m, String parent, String item, float x, float y, float z, float rx, float s) {
      int[] t = this.a.tex("minecraft:textures/item/" + item + ".png", 16, 0xFF40E0D0);
      Stage.Part g = m.block("grip", parent, t, t, x, y, z, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F);
      g.col = 0;
      g.rx = rx;
      for (int j = 0; j < 16; j++) {
         for (int i = 0; i < 16; i++) {
            if (!this.solid(t, i, j)) {
               continue;
            }
            Stage.Part p = m.block("i" + i + "_" + j, "grip", t, t, 0.0F, 0.0F, 0.0F, -0.5F * s, (12 - j) * s, -(i - 2) * s, s, s, s);
            int[] c = {t[0] + i, t[1] + j, 1, 1};
            p.faces = new int[][]{this.solid(t, i, j - 1) ? null : c, this.solid(t, i, j + 1) ? null : c, c, this.solid(t, i + 1, j) ? null : c, c, this.solid(t, i - 1, j) ? null : c};
         }
      }
   }

   private boolean solid(int[] t, int i, int j) {
      return i >= 0 && j >= 0 && i < 16 && j < 16 && this.a.px[(t[1] + j) * Stage.AW + t[0] + i] >>> 24 > 100;
   }

   private void crown(Stage.Model m, float x, float y, float z, float w) {
      int[] t = this.a.block("gold_block");
      String h = "head";
      m.block("crB", h, t, t, x, y, z, -w, 0.0F, -w, 2 * w, 1.6F, 2 * w).glow();
      for (int i = 0; i < 12; i++) {
         float k = -w + (i % 4) * (2 * w - 1.2F) / 3.0F;
         float px = i < 4 ? k : (i < 8 ? (i % 2 == 0 ? -w : w - 1.2F) : k);
         float pz = i < 4 ? -w : (i < 8 ? -w + (i - 3) * (2 * w - 1.2F) / 5.0F : w - 1.2F);
         m.block("cr" + i, h, t, t, x, y, z, px, 1.6F, pz, 1.2F, i % 2 == 0 ? 2.6F : 1.4F, 1.2F).glow();
      }
      int[] g = this.a.block("redstone_block");
      m.block("crG", h, g, g, x, y, z, -0.8F, 0.2F, -w - 0.4F, 1.6F, 1.6F, 0.6F).glow();
   }

   /** Der echte Boss je Slayer. */
   Stage.Model boss(int kind, boolean golden) {
      Stage.Model m;
      switch (kind) {
         case 0 -> {
            int[] z = this.a.mob("zombie/zombie");
            m = this.human(z, this.a.tex("skynet_slayer:textures/boss/revenant.png", 64, 0xFF3A6A3A), true, 4, false);
            this.armor(m, "diamond", "chainmail", "diamond");
            this.held(m, "armR", "diamond_hoe", -1.0F, -9.0F, 0.0F, -0.65F, 1.15F);
            int[] w = this.a.white();
            m.block("eyeR", "head", w, w, 0.0F, 0.0F, 0.0F, -3.0F, 3.0F, -4.12F, 2.0F, 1.0F, 0.2F).glow().bias(0.1F).tint(0xFFD8FFF4);
            m.block("eyeL", "head", w, w, 0.0F, 0.0F, 0.0F, 1.0F, 3.0F, -4.12F, 2.0F, 1.0F, 0.2F).glow().bias(0.1F).tint(0xFFD8FFF4);
            if (golden) {
               this.crown(m, 0.0F, 8.2F, 0.0F, 4.8F);
            }
         }
         case 1 -> {
            m = this.spider("spider/spider");
            if (golden) {
               this.crown(m, 0.0F, 4.0F, -4.0F, 3.6F);
            }
         }
         case 2 -> {
            m = this.wolf("wolf/wolf_angry");
            if (golden) {
               this.crown(m, 0.0F, 3.0F, 0.0F, 2.6F);
            }
         }
         case 3 -> {
            m = this.enderman();
            int[] gl = this.a.block("glass");
            int[] be = this.a.block("beacon");
            int[] ob = this.a.block("obsidian");
            m.block("hold", "body", ob, ob, 0.0F, 22.0F, -5.0F, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F).col = 0;
            m.block("bcO", "hold", ob, ob, 0.0F, 0.0F, 0.0F, -4.5F, -5.0F, -4.5F, 9.0F, 2.0F, 9.0F);
            m.block("bcI", "hold", be, be, 0.0F, 0.0F, 0.0F, -3.5F, -3.0F, -3.5F, 7.0F, 7.0F, 7.0F).glow();
            m.block("bcG", "hold", gl, gl, 0.0F, 0.0F, 0.0F, -5.5F, -5.5F, -5.5F, 11.0F, 11.0F, 11.0F).bias(0.2F);
            if (golden) {
               this.crown(m, 0.0F, 8.2F, 0.0F, 4.4F);
            }
         }
         case 4 -> {
            m = this.blaze();
            if (golden) {
               this.crown(m, 0.0F, 4.1F, 0.0F, 4.4F);
            }
         }
         default -> {
            int[] t = this.a.tex("skynet_slayer:textures/boss/bloodfiend.png", 64, 0xFF601018);
            m = this.human(t, t, true, 4, true);
            m.uv("jack", "body", t, 16, 32, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.25F).both();
            m.uv("slR", "armR", t, 40, 32, 0.0F, 0.0F, 0.0F, -3.0F, -10.0F, -2.0F, 4, 12, 4, 0.25F).both();
            m.uv("slL", "armL", t, 48, 48, 0.0F, 0.0F, 0.0F, -1.0F, -10.0F, -2.0F, 4, 12, 4, 0.25F).both();
            m.uv("paR", "legR", t, 0, 32, 0.0F, 0.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4, 12, 4, 0.25F).both();
            m.uv("paL", "legL", t, 0, 48, 0.0F, 0.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4, 12, 4, 0.25F).both();
            if (golden) {
               this.crown(m, 0.0F, 8.6F, 0.0F, 4.8F);
            }
         }
      }
      return m;
   }

   Stage.Model spider(String tex) {
      int[] t = this.a.mob(tex);
      int[] e = this.a.mob("spider/spider_eyes");
      Stage.Model m = new Stage.Model();
      m.height = 14.0F;
      m.uv("neck", null, t, 0, 0, 0.0F, 9.0F, 0.0F, -3.0F, -3.0F, -3.0F, 6, 6, 6, 0.0F);
      m.uv("abd", "neck", t, 0, 12, 0.0F, 0.0F, 3.0F, -5.0F, -4.0F, 0.0F, 10, 8, 12, 0.0F);
      m.uv("head", "neck", t, 32, 4, 0.0F, 0.0F, -3.0F, -4.0F, -4.0F, -8.0F, 8, 8, 8, 0.0F);
      m.uv("eyes", "head", e, 32, 4, 0.0F, 0.0F, 0.0F, -4.0F, -4.0F, -8.0F, 8, 8, 8, 0.03F).glow();
      for (int i = 0; i < 4; i++) {
         m.uv("r" + i, "neck", t, 18, 0, -4.0F, 0.0F, 2.0F - i, -15.0F, -1.0F, -1.0F, 16, 2, 2, 0.0F).bias(-0.02F);
         m.uv("l" + i, "neck", t, 18, 0, 4.0F, 0.0F, 2.0F - i, -1.0F, -1.0F, -1.0F, 16, 2, 2, 0.0F).mir().bias(-0.02F);
      }
      return m;
   }

   Stage.Model wolf(String tex) {
      int[] t = this.a.mob(tex);
      Stage.Model m = new Stage.Model();
      m.height = 17.0F;
      m.uv("body", null, t, 18, 14, 0.0F, 10.0F, 2.0F, -3.0F, -7.0F, -3.0F, 6, 9, 6, 0.0F);
      m.uv("mane", null, t, 21, 0, -1.0F, 10.0F, -3.0F, -3.0F, -3.0F, -3.0F, 8, 6, 7, 0.0F);
      m.uv("legBR", null, t, 0, 18, -2.5F, 8.0F, 7.0F, 0.0F, -8.0F, -1.0F, 2, 8, 2, 0.0F);
      m.uv("legBL", null, t, 0, 18, 0.5F, 8.0F, 7.0F, 0.0F, -8.0F, -1.0F, 2, 8, 2, 0.0F).mir();
      m.uv("legFR", null, t, 0, 18, -2.5F, 8.0F, -4.0F, 0.0F, -8.0F, -1.0F, 2, 8, 2, 0.0F);
      m.uv("legFL", null, t, 0, 18, 0.5F, 8.0F, -4.0F, 0.0F, -8.0F, -1.0F, 2, 8, 2, 0.0F).mir();
      m.uv("tail", null, t, 9, 18, -1.0F, 12.0F, 8.0F, 0.0F, -8.0F, -1.0F, 2, 8, 2, 0.0F);
      m.uv("head", null, t, 0, 0, 0.0F, 10.5F, -7.0F, -3.0F, -3.0F, -2.0F, 6, 6, 4, 0.0F);
      m.uv("earR", "head", t, 16, 14, 0.0F, 0.0F, 0.0F, -3.0F, 3.0F, 0.0F, 2, 2, 1, 0.0F);
      m.uv("earL", "head", t, 16, 14, 0.0F, 0.0F, 0.0F, 1.0F, 3.0F, 0.0F, 2, 2, 1, 0.0F);
      m.uv("snout", "head", t, 0, 10, 0.0F, 0.0F, 0.0F, -1.5F, -3.0F, -5.0F, 3, 3, 4, 0.0F);
      int[] w = this.a.white();
      m.block("eyeR", "head", w, w, 0.0F, 0.0F, 0.0F, -2.0F, 0.0F, -2.06F, 1.0F, 1.0F, 0.1F).glow().bias(0.05F).tint(0xFFFF3020);
      m.block("eyeL", "head", w, w, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, -2.06F, 1.0F, 1.0F, 0.1F).glow().bias(0.05F).tint(0xFFFF3020);
      m.rot("body", -1.5708F, 0.0F, 0.0F);
      m.rot("mane", -1.5708F, 0.0F, 0.0F);
      return m;
   }

   Stage.Model enderman() {
      int[] t = this.a.mob("enderman/enderman");
      int[] e = this.a.mob("enderman/enderman_eyes");
      Stage.Model m = new Stage.Model();
      m.height = 46.0F;
      m.uv("legR", null, t, 56, 0, -2.0F, 30.0F, 0.0F, -1.0F, -30.0F, -1.0F, 2, 30, 2, 0.0F);
      m.uv("legL", null, t, 56, 0, 2.0F, 30.0F, 0.0F, -1.0F, -30.0F, -1.0F, 2, 30, 2, 0.0F).mir();
      m.uv("body", null, t, 32, 16, 0.0F, 27.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.0F);
      m.uv("jaw", "body", t, 0, 16, 0.0F, 11.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8, 8, 8, -0.5F).both().bias(-0.1F);
      m.uv("head", "body", t, 0, 0, 0.0F, 11.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8, 8, 8, 0.0F);
      m.uv("eyes", "head", e, 0, 0, 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8, 8, 8, 0.03F).glow();
      m.uv("armR", "body", t, 56, 0, -5.0F, 10.0F, 0.0F, -1.0F, -28.0F, -1.0F, 2, 30, 2, 0.0F);
      m.uv("armL", "body", t, 56, 0, 5.0F, 10.0F, 0.0F, -1.0F, -28.0F, -1.0F, 2, 30, 2, 0.0F).mir();
      return m;
   }

   Stage.Model blaze() {
      int[] t = this.a.mob("blaze/blaze");
      Stage.Model m = new Stage.Model();
      m.height = 30.0F;
      m.uv("head", null, t, 0, 0, 0.0F, 24.0F, 0.0F, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.0F).glow();
      for (int i = 0; i < 12; i++) {
         m.uv("rod" + i, null, t, 0, 16, 0.0F, 24.0F, 0.0F, -1.0F, -8.0F, -1.0F, 2, 8, 2, 0.0F).glow();
      }
      return m;
   }

   /** Stäbe wie im Spiel auf drei Ringen; age in Ticks, wide spreizt sie. */
   static void blazePose(Stage.Model m, float age, float wide) {
      for (int i = 0; i < 12; i++) {
         int r = i / 4;
         float f = (r == 0 ? age * -0.314F : (r == 1 ? 0.785F + age * 0.0942F : 0.471F + age * -0.157F)) + i * 1.5708F;
         float y = r == 0 ? -2.0F + (float)Math.cos((i * 2 + age) * 0.25F) : (r == 1 ? 2.0F + (float)Math.cos((i * 2 + age) * 0.25F) : 11.0F + (float)Math.cos((i * 1.5F + age) * 0.5F));
         float d = (r == 0 ? 9.0F : (r == 1 ? 7.0F : 5.0F)) * wide;
         m.off("rod" + i, (float)Math.cos(f) * d, -y, (float)Math.sin(f) * d);
         m.p("rod" + i).ry = -f;
      }
   }

   Stage.Model bat() {
      int[] t = this.a.mob("bat/bat");
      Stage.Model m = new Stage.Model();
      m.height = 8.0F;
      m.uv("body", null, t, 0, 0, 0.0F, 0.0F, 0.0F, -1.5F, -5.0F, -1.0F, 3, 5, 2, 0.0F);
      m.uv("head", null, t, 0, 7, 0.0F, 0.0F, 0.0F, -2.0F, 0.0F, -1.0F, 4, 3, 2, 0.0F);
      m.uv("earR", "head", t, 1, 15, -1.5F, 2.0F, 0.0F, -2.5F, -1.0F, 0.0F, 3, 5, 0, 0.0F).both();
      m.uv("earL", "head", t, 8, 15, 1.1F, 3.0F, 0.0F, -0.1F, -2.0F, 0.0F, 3, 5, 0, 0.0F).both();
      m.uv("wR", "body", t, 12, 0, -1.5F, 0.0F, 0.0F, -2.0F, -5.0F, 0.0F, 2, 7, 0, 0.0F).both();
      m.uv("tR", "wR", t, 16, 0, -2.0F, 0.0F, 0.0F, -6.0F, -6.0F, 0.0F, 6, 8, 0, 0.0F).both();
      m.uv("wL", "body", t, 12, 7, 1.5F, 0.0F, 0.0F, 0.0F, -5.0F, 0.0F, 2, 7, 0, 0.0F).both();
      m.uv("tL", "wL", t, 16, 8, 2.0F, 0.0F, 0.0F, 0.0F, -6.0F, 0.0F, 6, 8, 0, 0.0F).both();
      return m;
   }

   static void batPose(Stage.Model m, float s) {
      float f = (float)Math.sin(s * 22.0F);
      m.rot("wR", 0.0F, 0.9F * f, 0.0F);
      m.rot("wL", 0.0F, -0.9F * f, 0.0F);
      m.rot("tR", 0.0F, 0.6F * (float)Math.sin(s * 22.0F - 0.9F), 0.0F);
      m.rot("tL", 0.0F, -0.6F * (float)Math.sin(s * 22.0F - 0.9F), 0.0F);
   }

   Stage.Model zombie() {
      int[] z = this.a.mob("zombie/zombie");
      return this.human(z, z, false, 4, false);
   }

   Stage.Model quazii() {
      int[] z = this.a.mob("skeleton/wither_skeleton");
      Stage.Model m = this.human(z, z, false, 2, false);
      this.held(m, "armR", "stone_sword", 0.0F, -9.0F, 0.0F, -0.65F, 1.0F);
      return m;
   }

   Stage.Model typhoeus() {
      int[] z = this.a.mob("piglin/zombified_piglin");
      Stage.Model m = this.human(z, z, false, 4, true);
      Stage.Part h = m.p("head");
      h.x0 = -5.0F;
      h.w = 10.0F;
      h.tw = 10;
      m.uv("snout", "head", z, 31, 1, 0.0F, 0.0F, 0.0F, -2.0F, 0.0F, -5.0F, 4, 4, 1, 0.0F).bias(0.05F);
      m.uv("earL", "head", z, 51, 6, 4.5F, 6.0F, 0.0F, 0.0F, -5.0F, -2.0F, 1, 5, 4, 0.0F).rot(0.0F, 0.0F, 0.5F);
      m.uv("earR", "head", z, 39, 6, -4.5F, 6.0F, 0.0F, -1.0F, -5.0F, -2.0F, 1, 5, 4, 0.0F).rot(0.0F, 0.0F, -0.5F);
      this.held(m, "armR", "golden_sword", -1.0F, -9.0F, 0.0F, -0.65F, 1.0F);
      return m;
   }

   Stage.Model skull() {
      int[] t = this.a.tex("skynet_slayer:textures/boss/nukekubi.png", 64, 0xFF201028);
      Stage.Model m = new Stage.Model();
      m.height = 8.0F;
      m.uv("head", null, t, 0, 0, 0.0F, 0.0F, 0.0F, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.0F);
      m.uv("hat", "head", t, 32, 0, 0.0F, 0.0F, 0.0F, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.5F).both();
      int[] w = this.a.white();
      m.block("eR", "head", w, w, 0.0F, 0.0F, 0.0F, -3.0F, -1.0F, -4.1F, 2.0F, 1.0F, 0.2F).glow().bias(0.1F).tint(0xFFF060FF);
      m.block("eL", "head", w, w, 0.0F, 0.0F, 0.0F, 1.0F, -1.0F, -4.1F, 2.0F, 1.0F, 0.2F).glow().bias(0.1F).tint(0xFFF060FF);
      return m;
   }

   Stage.Model crystal() {
      int[] t = this.a.mob("end_crystal/end_crystal");
      Stage.Model m = new Stage.Model();
      m.height = 16.0F;
      m.uv("g1", null, t, 0, 0, 0.0F, 0.0F, 0.0F, -4.0F, -4.0F, -4.0F, 8, 8, 8, 2.0F).both().glow();
      m.uv("g2", null, t, 0, 0, 0.0F, 0.0F, 0.0F, -4.0F, -4.0F, -4.0F, 8, 8, 8, 0.6F).both().glow().bias(0.05F);
      m.uv("core", null, t, 32, 0, 0.0F, 0.0F, 0.0F, -4.0F, -4.0F, -4.0F, 8, 8, 8, -1.2F).glow().bias(0.1F);
      return m;
   }

   // ---------------------------------------------------------------- Arm aus dem Grab

   /** Zombiearm: zerrissener Ärmel, Unterarm, Handfläche, vier Finger mit je drei Gliedern, Daumen. Ursprung = Boden. */
   Stage.Model arm(boolean bones) {
      int[] z = this.a.mob("zombie/zombie");
      int[] skin = {z[0] + 40, z[1] + 25, 16, 6};
      int[] slv = {z[0] + 40, z[1] + 20, 16, 4};
      int[] bone = this.a.block("bone_block_side");
      int[] fl = bones ? bone : skin;
      int[] w = this.a.white();
      Stage.Model m = new Stage.Model();
      m.height = 22.0F;
      m.block("up", null, fl, fl, 0.0F, -7.0F, 0.0F, -1.9F, 0.0F, -1.9F, 3.8F, 10.0F, 3.8F);
      m.block("slv", "up", slv, slv, 0.0F, 0.0F, 0.0F, -2.5F, 3.0F, -2.5F, 5.0F, 5.0F, 5.0F);
      for (int i = 0; i < 6; i++) {
         float x = -2.4F + i % 3 * 1.7F;
         m.block("rag" + i, "up", slv, slv, 0.0F, 0.0F, 0.0F, x, 8.0F, i < 3 ? -2.5F : 1.9F, 1.3F, 0.8F + Stage.rnd(i + 5) * 1.6F, 0.6F);
      }
      m.block("fore", "up", fl, fl, 0.0F, 9.5F, 0.0F, -1.55F, -0.5F, -1.55F, 3.1F, 9.5F, 3.1F);
      m.block("scar", "fore", bone, bone, 0.0F, 0.0F, 0.0F, -0.8F, 3.0F, -1.7F, 1.3F, 3.4F, 0.4F).bias(0.03F).tint(0xFFD8C8B0);
      m.block("palm", "fore", fl, fl, 0.0F, 9.0F, 0.0F, -2.4F, 0.0F, -1.0F, 4.8F, 4.2F, 2.0F);
      for (int f = 0; f < 4; f++) {
         float x = -1.85F + f * 1.23F;
         float l = f == 0 ? 2.1F : (f == 3 ? 1.9F : 2.6F);
         m.block("f" + f + "a", "palm", fl, fl, x, 4.0F, 0.0F, -0.5F, -0.2F, -0.6F, 1.0F, l + 0.2F, 1.2F);
         m.block("f" + f + "b", "f" + f + "a", fl, fl, 0.0F, l, 0.0F, -0.45F, -0.1F, -0.5F, 0.9F, l * 0.85F, 1.0F);
         m.block("f" + f + "c", "f" + f + "b", w, w, 0.0F, l * 0.75F, 0.0F, -0.35F, 0.0F, -0.4F, 0.7F, 1.1F, 0.7F).tint(0xFF2E3320);
      }
      m.block("tha", "palm", fl, fl, -2.2F, 1.0F, 0.0F, -0.6F, 0.0F, -0.6F, 1.2F, 2.0F, 1.2F);
      m.block("thb", "tha", fl, fl, 0.0F, 1.9F, 0.0F, -0.5F, 0.0F, -0.5F, 1.0F, 1.6F, 1.0F);
      return m;
   }

   /** bend = Neigung nach vorn, curl 0 offen .. 1 Faust. */
   static void armPose(Stage.Model m, float s, float bend, float side, float curl, float spread) {
      m.rot("up", -bend * 0.45F, 0.0F, side * 0.5F);
      m.rot("fore", -bend * 0.8F + 0.12F * (float)Math.sin(s * 3.1F), 0.2F * (float)Math.sin(s * 1.7F), side * 0.6F);
      m.rot("palm", 0.25F - curl * 0.45F + 0.15F * (float)Math.sin(s * 4.3F), 0.0F, 0.25F * (float)Math.sin(s * 2.3F));
      for (int f = 0; f < 4; f++) {
         float c = Math.max(0.0F, Math.min(1.15F, curl + 0.22F * (float)Math.sin(s * 6.0F + f * 0.9F)));
         m.rot("f" + f + "a", -0.15F - c * 1.2F, 0.0F, (1.5F - f) * 0.2F * spread);
         m.rot("f" + f + "b", -0.2F - c * 1.4F, 0.0F, 0.0F);
         m.rot("f" + f + "c", -0.1F - c * 0.9F, 0.0F, 0.0F);
      }
      m.rot("tha", -0.3F - curl * 0.6F, 0.0F, 0.9F - curl * 0.5F);
      m.rot("thb", -curl * 0.6F, 0.0F, -0.5F);
   }

   // ---------------------------------------------------------------- Deko

   private int id;

   private Stage.Part b(Stage.Model m, int[] t, float x, float y, float z, float w, float h, float d) {
      return m.block("q" + this.id++, null, t, t, 0.0F, 0.0F, 0.0F, x, y, z, w, h, d);
   }

   Stage.Model grave(int v) {
      Stage.Model m = new Stage.Model();
      int[] s = this.a.block(v % 2 == 0 ? "mossy_stone_bricks" : "stone");
      int[] c = this.a.block("cobblestone");
      int[] d = this.a.block("deepslate");
      switch (v) {
         case 0, 1 -> {
            this.b(m, c, -7.0F, 0.0F, -3.0F, 14.0F, 3.0F, 6.0F);
            this.b(m, s, -5.5F, 3.0F, -1.5F, 11.0F, 11.0F, 3.0F);
            this.b(m, s, -4.5F, 14.0F, -1.5F, 9.0F, 2.0F, 3.0F);
            this.b(m, s, -3.0F, 16.0F, -1.5F, 6.0F, 1.3F, 3.0F);
            this.b(m, d, -0.8F, 6.0F, -1.9F, 1.6F, 8.0F, 0.8F).bias(0.05F);
            this.b(m, d, -2.8F, 10.0F, -1.9F, 5.6F, 1.6F, 0.8F).bias(0.05F);
         }
         case 2 -> {
            this.b(m, c, -4.0F, 0.0F, -3.0F, 8.0F, 3.0F, 6.0F);
            this.b(m, s, -1.5F, 3.0F, -1.5F, 3.0F, 16.0F, 3.0F);
            this.b(m, s, -6.0F, 12.0F, -1.4F, 4.5F, 3.0F, 2.8F);
            this.b(m, s, 1.5F, 12.0F, -1.4F, 4.5F, 3.0F, 2.8F);
         }
         default -> {
            this.b(m, c, -7.0F, 0.0F, -7.0F, 14.0F, 4.0F, 14.0F);
            this.b(m, s, -5.0F, 4.0F, -5.0F, 10.0F, 12.0F, 10.0F);
            this.b(m, s, -4.0F, 16.0F, -4.0F, 8.0F, 12.0F, 8.0F);
            this.b(m, c, -5.0F, 28.0F, -5.0F, 10.0F, 2.0F, 10.0F);
            this.b(m, s, -2.0F, 30.0F, -2.0F, 4.0F, 5.0F, 4.0F);
         }
      }
      return m;
   }

   /** Kahler Baum aus Balken, je Seed anders. */
   Stage.Model deadTree(int seed) {
      Stage.Model m = new Stage.Model();
      int[] l = this.a.block("dark_oak_log");
      this.branch(m, l, null, 0.0F, 0.0F, 14.0F, 5.0F, 0.0F, 0.0F, 0, seed);
      return m;
   }

   private void branch(Stage.Model m, int[] l, String parent, float py, float tilt, float len, float w, float ry, float lean, int depth, int seed) {
      String n = "t" + this.id++;
      Stage.Part p = m.block(n, parent, l, l, 0.0F, py, 0.0F, -w / 2.0F, -w * 0.3F, -w / 2.0F, w, len + w * 0.3F, w);
      p.rot(tilt, ry, lean);
      if (depth >= 4) {
         return;
      }
      int kids = depth == 0 ? 1 : 2;
      for (int k = 0; k < kids; k++) {
         int q = seed * 31 + depth * 7 + k * 13 + this.id;
         this.branch(m, l, n, len * (depth == 0 || k == 0 ? 0.97F : 0.7F), (Stage.rnd(q) - 0.5F) * (depth == 0 ? 0.3F : 1.0F), len * (0.62F + 0.2F * Stage.rnd(q + 1)), w * 0.68F, Stage.rnd(q + 2) * 3.0F, (k == 0 ? -1 : 1) * (depth == 0 ? 0.12F : 0.35F + 0.4F * Stage.rnd(q + 3)), depth + 1, seed + k);
      }
   }

   Stage.Model spruce(int v) {
      Stage.Model m = new Stage.Model();
      int[] l = this.a.block("spruce_log");
      int[] g = this.a.block("spruce_leaves");
      int[] s = this.a.block("snow");
      for (int i = 0; i < 4; i++) {
         this.b(m, l, -3.0F, i * 14.0F, -3.0F, 6.0F, 14.0F, 6.0F);
      }
      int tiers = 5 + v;
      for (int i = 0; i < tiers; i++) {
         float w = 34.0F - i * (28.0F / tiers) - (i % 2) * 4.0F;
         float y = 14.0F + i * 9.5F;
         this.b(m, g, -w / 2, y, -w / 2, w, 8.0F, w).tint(0xFF4E7350);
         this.b(m, s, -w / 2 + 0.4F, y + 8.0F, -w / 2 + 0.4F, w - 0.8F, 1.6F, w - 0.8F);
         for (int k = 0; k < 4; k++) {
            float q = (Stage.rnd(i * 4 + k + v * 50) - 0.5F) * (w - 8.0F);
            this.b(m, s, k < 2 ? q : (k == 2 ? -w / 2 - 0.3F : w / 2 - 2.0F), y + 5.0F, k < 2 ? (k == 0 ? -w / 2 - 0.3F : w / 2 - 2.0F) : q, k < 2 ? 5.0F : 2.4F, 3.5F, k < 2 ? 2.4F : 5.0F);
         }
      }
      this.b(m, g, -3.0F, 14.0F + tiers * 9.5F, -3.0F, 6.0F, 7.0F, 6.0F).tint(0xFF4E7350);
      this.b(m, s, -2.0F, 21.0F + tiers * 9.5F, -2.0F, 4.0F, 2.0F, 4.0F);
      return m;
   }

   /** Spitzer Fels aus gestapelten, leicht verdrehten Blöcken (Stalagmit, Eisdorn, Basaltsäule, Kristall). */
   Stage.Model spike(String tex, int seed, int tiers, float w, float step, float shrink) {
      Stage.Model m = new Stage.Model();
      int[] t = this.a.block(tex);
      float y = 0.0F;
      float cx = 0.0F;
      float cz = 0.0F;
      for (int i = 0; i < tiers; i++) {
         float s = Math.max(1.6F, w * (1.0F - shrink * i / tiers));
         Stage.Part p = m.block("s" + i, null, t, t, cx, y, cz, -s / 2, 0.0F, -s / 2, s, step + 0.5F, s);
         p.ry = (Stage.rnd(seed * 17 + i) - 0.5F) * 0.5F;
         y += step;
         cx += (Stage.rnd(seed * 19 + i) - 0.5F) * 1.6F;
         cz += (Stage.rnd(seed * 23 + i) - 0.5F) * 1.6F;
      }
      m.height = y;
      return m;
   }

   /** Themensäule mit Schale. */
   Stage.Model pillar(String base, String shaft, String trim) {
      Stage.Model m = new Stage.Model();
      int[] b = this.a.block(base);
      int[] s = this.a.block(shaft);
      int[] t = this.a.block(trim);
      this.b(m, b, -8.0F, 0.0F, -8.0F, 16.0F, 5.0F, 16.0F);
      this.b(m, t, -6.5F, 5.0F, -6.5F, 13.0F, 2.5F, 13.0F);
      for (int i = 0; i < 2; i++) {
         this.b(m, s, -5.0F, 7.5F + i * 15.0F, -5.0F, 10.0F, 15.0F, 10.0F);
      }
      this.b(m, t, -5.8F, 21.0F, -5.8F, 11.6F, 2.5F, 11.6F).bias(0.05F);
      this.b(m, t, -6.5F, 37.5F, -6.5F, 13.0F, 2.5F, 13.0F);
      this.b(m, b, -8.0F, 40.0F, -8.0F, 16.0F, 4.0F, 16.0F);
      for (int i = 0; i < 4; i++) {
         this.b(m, t, i % 2 == 0 ? -8.0F : 5.0F, 44.0F, i < 2 ? -8.0F : 5.0F, 3.0F, 3.0F, 3.0F);
      }
      m.height = 44.0F;
      return m;
   }

   /** Sarg, steht oder liegt; lid dreht um die lange linke Kante. */
   Stage.Model coffin(String wood, String trim) {
      Stage.Model m = new Stage.Model();
      int[] w = this.a.block(wood);
      int[] t = this.a.block(trim);
      int[] r = this.a.block("red_wool");
      int[] g = this.a.block("gold_block");
      m.block("back", null, r, r, 0.0F, 0.0F, 0.0F, -6.0F, 0.0F, 3.0F, 12.0F, 34.0F, 1.5F).bias(-0.3F);
      m.block("sl", null, w, w, 0.0F, 0.0F, 0.0F, -7.5F, 0.0F, -4.0F, 1.5F, 34.0F, 8.5F);
      m.block("sr", null, w, w, 0.0F, 0.0F, 0.0F, 6.0F, 0.0F, -4.0F, 1.5F, 34.0F, 8.5F);
      m.block("bt", null, w, w, 0.0F, 0.0F, 0.0F, -7.5F, -1.0F, -4.0F, 15.0F, 1.5F, 8.5F);
      m.block("tp", null, w, w, 0.0F, 0.0F, 0.0F, -7.5F, 34.0F, -4.0F, 15.0F, 1.5F, 8.5F);
      m.block("lid", null, w, w, -7.5F, 0.0F, -4.0F, 0.0F, 0.0F, -1.6F, 15.0F, 35.0F, 1.6F).bias(0.35F);
      m.block("lt1", "lid", t, t, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, -2.1F, 13.0F, 2.0F, 0.6F).bias(0.4F);
      m.block("lt2", "lid", t, t, 0.0F, 0.0F, 0.0F, 1.0F, 32.0F, -2.1F, 13.0F, 2.0F, 0.6F).bias(0.4F);
      m.block("lc1", "lid", g, g, 0.0F, 0.0F, 0.0F, 6.5F, 14.0F, -2.3F, 2.0F, 14.0F, 0.8F).bias(0.42F);
      m.block("lc2", "lid", g, g, 0.0F, 0.0F, 0.0F, 3.5F, 22.0F, -2.3F, 8.0F, 2.0F, 0.8F).bias(0.42F);
      return m;
   }

   Stage.Model fence() {
      Stage.Model m = new Stage.Model();
      int[] i = this.a.block("iron_block");
      for (int k = 0; k < 7; k++) {
         this.b(m, i, -16.0F + k * 5.0F, 0.0F, -0.6F, 1.2F, 15.0F + k % 2 * 2.0F, 1.2F).tint(0xFF50545C);
         this.b(m, i, -16.4F + k * 5.0F, 15.0F + k % 2 * 2.0F, -1.0F, 2.0F, 1.4F, 2.0F).tint(0xFF707680);
      }
      this.b(m, i, -16.0F, 4.0F, -0.4F, 32.0F, 1.2F, 0.8F).tint(0xFF44484F);
      this.b(m, i, -16.0F, 12.0F, -0.4F, 32.0F, 1.2F, 0.8F).tint(0xFF44484F);
      return m;
   }

   Stage.Model lamp(String lantern) {
      Stage.Model m = new Stage.Model();
      int[] i = this.a.block("dark_oak_log");
      int[] f = this.a.frame(lantern, 0);
      int[] side = {f[0], f[1] + 2, 6, 7};
      this.b(m, i, -1.5F, 0.0F, -1.5F, 3.0F, 30.0F, 3.0F);
      this.b(m, i, -1.2F, 27.0F, -9.0F, 2.4F, 2.4F, 8.0F);
      m.block("lan", null, side, side, 0.0F, 24.0F, -7.0F, -3.0F, -7.0F, -3.0F, 6.0F, 7.0F, 6.0F).glow();
      m.block("ch", "lan", i, i, 0.0F, 0.0F, 0.0F, -0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F);
      return m;
   }

   /** Kokon: eingesponnene Beute am Faden, hängt nach unten. */
   Stage.Model cocoon() {
      Stage.Model m = new Stage.Model();
      int[] w = this.a.block("white_wool");
      int[] c = this.a.block("cobweb");
      m.block("a", null, w, w, 0.0F, 0.0F, 0.0F, -2.5F, -5.0F, -2.5F, 5.0F, 5.0F, 5.0F).tint(0xFFC8C8C0);
      m.block("b", "a", w, w, 0.0F, -5.0F, 0.0F, -4.0F, -14.0F, -4.0F, 8.0F, 14.0F, 8.0F).tint(0xFFD8D8D0);
      m.block("c", "b", w, w, 0.0F, -14.0F, 0.0F, -3.0F, -5.0F, -3.0F, 6.0F, 5.0F, 6.0F).tint(0xFFB8B8B0);
      m.block("w1", "b", c, c, 0.0F, 0.0F, 0.0F, -4.6F, -13.0F, -4.6F, 9.2F, 12.0F, 9.2F).both();
      return m;
   }

   Stage.Model egg() {
      Stage.Model m = new Stage.Model();
      int[] w = this.a.block("white_wool");
      int[] c = this.a.block("cobweb");
      m.block("o", null, w, w, 0.0F, 6.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F).col = 0;
      m.block("a", "o", w, w, 0.0F, 0.0F, 0.0F, -5.0F, -6.0F, -5.0F, 10.0F, 12.0F, 10.0F).tint(0xFFE4D8C8);
      m.block("b", "o", w, w, 0.0F, 0.0F, 0.0F, -4.0F, 6.0F, -4.0F, 8.0F, 2.0F, 8.0F).tint(0xFFE4D8C8);
      m.block("c", "o", w, w, 0.0F, 0.0F, 0.0F, -6.0F, -4.0F, -4.0F, 12.0F, 8.0F, 8.0F).tint(0xFFD4C8B8);
      m.block("w", "o", c, c, 0.0F, 0.0F, 0.0F, -6.4F, -6.0F, -6.4F, 12.8F, 13.0F, 12.8F).both().bias(0.1F);
      return m;
   }

   Stage.Model chandelier() {
      Stage.Model m = new Stage.Model();
      int[] i = this.a.block("iron_block");
      int[] c = this.a.block("red_wool");
      m.block("rod", null, i, i, 0.0F, 0.0F, 0.0F, -0.6F, -24.0F, -0.6F, 1.2F, 24.0F, 1.2F).tint(0xFF504038);
      m.block("hub", "rod", i, i, 0.0F, -24.0F, 0.0F, -2.5F, -3.0F, -2.5F, 5.0F, 3.0F, 5.0F).tint(0xFF604838);
      for (int k = 0; k < 6; k++) {
         Stage.Part p = m.block("a" + k, "hub", i, i, 0.0F, -1.5F, 0.0F, 0.0F, -0.6F, -0.6F, 13.0F, 1.2F, 1.2F).tint(0xFF504038);
         p.ry = k * 1.0472F;
         m.block("c" + k, "a" + k, c, c, 12.0F, 0.0F, 0.0F, -1.0F, 0.6F, -1.0F, 2.0F, 4.0F, 2.0F);
      }
      return m;
   }
}
