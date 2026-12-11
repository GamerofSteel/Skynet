
   // ---------------------------------------------------------------------------------------------
   // Szene wie das Discord-Profilbild: Himmel+Logo (Platte), Insel und Mini-Inseln als eigene Ebenen.
   // Beim Laden schlägt der Spieler den Zombie (Spitzhacke schwingt, Treffer-Zahlen). Fertig geladen:
   // Todesstoß, Zombie kippt um und verpufft, die Insel dreht sich immer schneller, Wirbel, rein ins Spiel.
   // Koordinaten in Bild-Pixeln des 1024er Originals; die Platte ist 2048 breit (512 px Rand je Seite).
   // ---------------------------------------------------------------------------------------------
   private static final Identifier SKY = tex("sky");
   private static final Identifier ISLAND = tex("island");
   private static final Identifier ISLAND_NOPICK = tex("island_nopick");
   private static final Identifier ISLAND_BASE = tex("island_base");
   private static final Identifier ZOMBIE = tex("zombie");
   private static final Identifier ZOMBIE_HURT = tex("zombie_hurt");
   private static final Identifier PICK = tex("pick");
   private static final Identifier MINI_L = tex("mini_left");
   private static final Identifier MINI_R = tex("mini_right");
   private static final Identifier LOGO_HI = tex("logo_hi");
   private static final int[] LEAF = new int[]{-1406925, -748264, -2201313, -18905};
   private static final int[] CRIT = new int[]{-1, -256, -22016, -43691, -22016, -256};
   /** Insel-Ursprung im Bild, Zombie/Spitzhacke relativ zur Insel. */
   private static final float IX = 296.0F;
   private static final float IY = 24.0F;
   private static final float ZX = 201.0F;
   private static final float ZY = 266.0F;
   private static final float PX = 106.0F;
   private static final float PY = 253.0F;
   private static final float PIVX = 16.0F;
   private static final float PIVY = 77.0F;
   private static final long HIT = 1100L;
   /** Ablauf nach dem Laden (ms ab finishAt). */
   private static final long T_DEATH = 260L;
   private static final long T_POOF = 800L;
   private static final long T_SPIN = 1000L;
   private static final long T_VORTEX = 2100L;
   private static final long T_FLASH = 3300L;
   private static final long T_END = 4100L;
   private static float sw;
   private static float sh;
   private static float k;

   private static Identifier tex(String n) {
      return Identifier.fromNamespaceAndPath("skynet", "textures/gui/join/" + n + ".png");
   }

   /** Bild-Pixel -> Bildschirm. */
   private static float X(float px) {
      return sw / 2.0F + (px - 512.0F) * k;
   }

   private static float Y(float py) {
      return sh / 2.0F + (py - 512.0F) * k;
   }

   private static void pic(GuiGraphicsExtractor g, Identifier id, float px, float py, int tw, int th, int A) {
      picT(g, id, px, py, tw, th, A, px, py, 1.0F, 1.0F, 0.0F);
   }

   /** Textur bei (px,py), um (cx,cy) gedreht (rad) und skaliert (sx/sy, negativ = gespiegelt). */
   private static void picT(GuiGraphicsExtractor g, Identifier id, float px, float py, int tw, int th, int A, float cx, float cy, float sx, float sy, float rot) {
      if (A > 2) {
         g.pose().pushMatrix();
         g.pose().translate(X(cx), Y(cy));
         if (rot != 0.0F) {
            g.pose().rotate(rot);
         }
         g.pose().scale(k * sx, k * sy);
         g.pose().translate(px - cx, py - cy);
         g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, tw, th, tw, th, tw, th, Theme.alpha(-1, Math.min(255, A)));
         g.pose().popMatrix();
      }
   }

   /** Quadrat in Bild-Pixeln. */
   private static void dot(GuiGraphicsExtractor g, float px, float py, float size, int col) {
      int x0 = Math.round(X(px - size / 2.0F));
      int y0 = Math.round(Y(py - size / 2.0F));
      int s = Math.max(1, Math.round(size * k));
      g.fill(x0, y0, x0 + s, y0 + s, col);
   }

   /** Funkel-Stern (4 Zacken) in Bild-Pixeln. */
   private static void twinkle(GuiGraphicsExtractor g, float px, float py, float r, int col) {
      int cx = Math.round(X(px));
      int cy = Math.round(Y(py));
      int R = Math.round(r * k);
      if (R < 1) {
         return;
      }
      g.fill(cx - R, cy, cx + R + 1, cy + 1, col);
      g.fill(cx, cy - R, cx + 1, cy + R + 1, col);
      int q = Math.max(1, R / 3);
      g.fill(cx - q, cy - q, cx + q + 1, cy + q + 1, Theme.alpha(col, (col >>> 24) / 2));
   }

   /** Text in Bild-Pixeln (Höhe ≈ size), zentriert. */
   private static void word(GuiGraphicsExtractor g, Font f, String s, float px, float py, float size, int col) {
      float sc = size * k / 8.0F;
      g.pose().pushMatrix();
      g.pose().translate(X(px), Y(py));
      g.pose().scale(sc, sc);
      g.text(f, s, -f.width(s) / 2, -4, col, true);
      g.pose().popMatrix();
   }

   /** Schwung-Winkel der Spitzhacke (rad) in einer Schlag-Phase 0..1. */
   private static float swing(float p) {
      float deg;
      if (p < 0.35F) {
         deg = -28.0F * easeOut(p / 0.35F);
      } else if (p < 0.45F) {
         deg = -28.0F + 110.0F * easeIn((p - 0.35F) / 0.1F);
      } else if (p < 0.6F) {
         deg = 82.0F;
      } else {
         deg = 82.0F * (1.0F - easeInOut((p - 0.6F) / 0.4F));
      }
      return (float)Math.toRadians(deg);
   }

   private static String fmtDmg(int v) {
      return String.format(Locale.ROOT, "%,d", v);
   }

   /** SkyBlock-Krit-Zahl „✧12,345✧“ in Regenbogen-Gold. */
   private static void critNumber(GuiGraphicsExtractor g, Font f, String s, float px, float py, float size, int a) {
      float sc = size * k / 8.0F;
      g.pose().pushMatrix();
      g.pose().translate(X(px), Y(py));
      g.pose().scale(sc, sc);
      int x = -f.width(s) / 2;
      for (int i = 0; i < s.length(); i++) {
         String ch = s.substring(i, i + 1);
         g.text(f, ch, x, -4, Theme.alpha(CRIT[i % CRIT.length], a), true);
         x += f.width(ch);
      }
      g.pose().popMatrix();
   }

   private static void draw(GuiGraphicsExtractor g, int w, int h) {
      Font f = Minecraft.getInstance().font;
      long now = System.currentTimeMillis();
      long t = now - started;
      long e = stage == 4 ? now - finishAt : -1L;
      float intro = clamp(t / 700.0F);
      float vis = intro * (1.0F - clamp((e - T_FLASH - 350L) / 450.0F));
      if (vis <= 0.01F) {
         return;
      }
      int A = (int)(255.0F * vis);
      sw = w;
      sh = h;
      k = Math.max(h / 1024.0F, w / 2048.0F);
      g.fill(0, 0, w, h, Theme.alpha(-16249066, A));

      float bobIs = (float)Math.sin(now / 1100.0) * 7.0F;
      float rise = easeOut(clamp((t - 100L) / 1300.0F));
      float iy = bobIs + (1.0F - rise) * 260.0F;
      int iA = (int)(A * clamp((t - 100L) / 500.0F));
      float icx = IX + 270.0F;
      float icy = IY + 353.0F + iy;

      // Wirbel: ganze Szene dreht und zoomt
      float vu = e < 0 ? 0.0F : clamp((e - T_VORTEX) / (float)(T_END - T_VORTEX));
      float spin = e < 0 ? 0.0F : clamp((e - T_SPIN) / (float)(T_END - T_SPIN));
      boolean vortex = vu > 0.0F;
      g.pose().pushMatrix();
      if (vortex) {
         float rot = (float)(vu * vu * Math.PI * 5.0);
         float z = 1.0F + 3.2F * vu * vu * vu;
         g.pose().translate(X(icx), Y(icy));
         g.pose().rotate(rot);
         g.pose().scale(z, z);
         g.pose().translate(-X(icx), -Y(icy));
      }

      // Himmel + Logo
      pic(g, SKY, -512.0F, 0.0F, 2048, 1024, A);

      // Mond
      float mp = (float)(0.5 + 0.5 * Math.sin(now / 1300.0));
      for (int r = 4; r >= 1; r--) {
         int rad = Math.round((52 + r * 14 + mp * 6) * k);
         Theme.rrect(g, Math.round(X(300)) - rad, Math.round(Y(258)) - rad, rad * 2, rad * 2, rad, Theme.alpha(-6992, (int)(A * (0.025 + 0.02 * mp))));
      }

      // Sterne
      Random r = new Random(4242L);
      for (int i = 0; i < 46; i++) {
         float px = -500 + r.nextFloat() * 2024;
         float py = 10 + r.nextFloat() * 430;
         if (Math.hypot(px - 300, py - 258) < 110 || px > 330 && px < 760 && py > 20) {
            continue;
         }
         double ph = now / (700.0 + r.nextInt(900)) + r.nextFloat() * 6.28;
         float tw = (float)Math.pow(Math.max(0.0, Math.sin(ph)), 8.0);
         if (tw > 0.05F) {
            twinkle(g, px, py, 2.0F + 5.0F * tw, Theme.alpha(-1, (int)(A * tw * 0.9)));
         }
      }

      // Sternschnuppe
      long cyc = now % 5200L;
      if (cyc < 800L && !vortex) {
         float q = cyc / 800.0F;
         float sx = 760 + (now / 5200L % 3L) * 150 + q * 300;
         float sy = 40 + q * 150;
         for (int i = 0; i < 16; i++) {
            float b = i / 16.0F;
            dot(g, sx - b * 70, sy - b * 35, 3.0F, Theme.alpha(-1, (int)(A * (1.0F - b) * Math.sin(Math.PI * q))));
         }
      }

      // Mini-Inseln: schweben, im Wirbel zur Mitte gesogen
      float suck = easeIn(vu);
      float mlx = 40.0F + (icx - 120.0F - 40.0F) * suck;
      float mly = 396.0F + (float)Math.sin(now / 1500.0 + 1.0) * 9.0F + (icy - 494.0F) * suck;
      float mrx = 850.0F + (icx - 70.0F - 850.0F) * suck;
      float mry = 280.0F + (float)Math.sin(now / 1700.0 + 2.6) * 8.0F + (icy - 358.0F) * suck;
      pic(g, MINI_L, mlx, mly, 160, 196, (int)(A * (1.0F - suck)));
      pic(g, MINI_R, mrx, mry, 140, 156, (int)(A * (1.0F - suck)));

      float ox = IX;
      float oy = IY + iy;
      if (e < 0L || e < T_DEATH) {
         // ---- Kampf: Spieler schlägt den Zombie ----
         float p = e < 0L ? t % HIT / (float)HIT : Math.min(1.0F, 0.35F + e / (float)T_DEATH * 0.25F);
         pic(g, ISLAND_NOPICK, ox, oy, 540, 706, iA);
         long hitNo = t / HIT;
         float since = p - 0.43F;
         if (since >= 0.0F && since < 0.3F && t > 900L) {
            float hu = 1.0F - since / 0.3F;
            pic(g, ZOMBIE_HURT, ox + ZX, oy + ZY, 148, 241, (int)(iA * 0.75F * hu));
            Random hr = new Random(hitNo * 31L);
            for (int i = 0; i < 9; i++) {
               double an = -Math.PI * 0.9 + hr.nextFloat() * Math.PI * 0.8;
               float d = 10.0F + since / 0.3F * (30.0F + hr.nextFloat() * 40.0F);
               float gx = ox + 300.0F + (float)Math.cos(an) * d;
               float gy = oy + 330.0F + (float)Math.sin(an) * d + since * 60.0F;
               dot(g, gx, gy, 5.0F, Theme.alpha(i % 3 == 0 ? -22016 : -5636096, (int)(iA * hu)));
            }
         }
         picT(g, PICK, ox + PX, oy + PY, 120, 85, iA, ox + PX + PIVX, oy + PY + PIVY, 1.0F, 1.0F, swing(p));
         // Schaden-Zahlen der letzten Treffer schweben hoch
         if (t > 900L) {
            for (int j = 0; j < 3; j++) {
               long n = hitNo - j;
               long age = t - n * HIT - (long)(0.43F * HIT);
               if (n < 1 || age < 0L || age > 1300L) {
                  continue;
               }
               Random dr = new Random(n * 977L);
               float a = 1.0F - age / 1300.0F;
               boolean crit = dr.nextFloat() < 0.45F;
               int dmg = 2000 + dr.nextInt(crit ? 48000 : 9000);
               float dx = ox + 290.0F + (dr.nextFloat() - 0.5F) * 90.0F;
               float dy = oy + 250.0F - age * 0.07F;
               float pop = 1.0F + 0.5F * Math.max(0.0F, 1.0F - age / 180.0F);
               if (crit) {
                  critNumber(g, f, "✧" + fmtDmg(dmg) + "✧", dx, dy, 15.0F * pop, (int)(iA * Math.min(1.0F, a * 2.0F)));
               } else {
                  word(g, f, fmtDmg(dmg), dx, dy, 12.0F * pop, Theme.alpha(-5592406, (int)(iA * Math.min(1.0F, a * 2.0F))));
               }
            }
         }
      } else if (e < T_SPIN) {
         // ---- Tod: rot, kippt um, verpufft ----
         pic(g, ISLAND_BASE, ox, oy, 540, 706, iA);
         picT(g, PICK, ox + PX, oy + PY, 120, 85, iA, ox + PX + PIVX, oy + PY + PIVY, 1.0F, 1.0F, swing(0.6F + clamp((e - T_DEATH) / 600.0F) * 0.4F));
         float fall = easeIn(clamp((e - T_DEATH) / 420.0F));
         float fade = 1.0F - clamp((e - T_POOF) / 180.0F);
         float fx = ox + ZX + 102.0F;
         float fy = oy + ZY + 236.0F;
         picT(g, ZOMBIE, ox + ZX, oy + ZY, 148, 241, (int)(iA * fade), fx, fy, 1.0F, 1.0F, (float)Math.toRadians(88.0F * fall));
         picT(g, ZOMBIE_HURT, ox + ZX, oy + ZY, 148, 241, (int)(iA * fade * 0.8F), fx, fy, 1.0F, 1.0F, (float)Math.toRadians(88.0F * fall));
         critNumber(g, f, "✧" + fmtDmg(742300) + "✧", ox + 290.0F, oy + 230.0F - e * 0.05F, 22.0F * (1.0F + 0.6F * Math.max(0.0F, 1.0F - e / 200.0F)), (int)(iA * (1.0F - clamp((e - 700L) / 300.0F))));
         // Rauch-Puff
         float pu = clamp((e - T_POOF + 80L) / 420.0F);
         if (pu > 0.0F && pu < 1.0F) {
            Random pr = new Random(99L);
            for (int i = 0; i < 18; i++) {
               double an = pr.nextFloat() * Math.PI * 2.0;
               float d = easeOut(pu) * (40.0F + pr.nextFloat() * 70.0F);
               float sx2 = fx + 60.0F + (float)Math.cos(an) * d;
               float sy2 = fy - 50.0F + (float)Math.sin(an) * d * 0.6F - pu * 30.0F;
               dot(g, sx2, sy2, 10.0F + 12.0F * pu, Theme.alpha(i % 4 == 0 ? -3355444 : -1, (int)(iA * 0.8F * (1.0F - pu))));
            }
         }
         // Münzen fliegen
         float cu = clamp((e - T_POOF) / 600.0F);
         if (cu > 0.0F && cu < 1.0F) {
            Random cr = new Random(7L);
            for (int i = 0; i < 12; i++) {
               float vx = (cr.nextFloat() - 0.5F) * 260.0F;
               float vy = -160.0F - cr.nextFloat() * 140.0F;
               float cx2 = fx + 40.0F + vx * cu;
               float cy2 = fy - 80.0F + vy * cu + 380.0F * cu * cu;
               dot(g, cx2, cy2, 7.0F, Theme.alpha(i % 2 == 0 ? -10390 : -2344, (int)(iA * (1.0F - cu))));
            }
         }
      } else {
         // ---- Dreht sich immer schneller ----
         float turns = 0.15F + 4.5F * spin * spin;
         double th = turns * Math.PI * 2.0;
         float sx = (float)Math.cos(th);
         if (Math.abs(sx) < 0.04F) {
            sx = sx < 0 ? -0.04F : 0.04F;
         }
         float lift = -40.0F * easeInOut(spin);
         picT(g, ISLAND_BASE, ox, oy + lift, 540, 706, iA, icx, icy + lift, sx, 1.0F, 0.0F);
         picT(g, PICK, ox + PX, oy + PY + lift, 120, 85, iA, icx, icy + lift, sx, 1.0F, 0.0F);
         // Bewegungsunschärfe: Nachbild
         if (spin > 0.25F) {
            float sx2 = (float)Math.cos(th - 0.5);
            picT(g, ISLAND_BASE, ox, oy + lift, 540, 706, (int)(iA * 0.35F * spin), icx, icy + lift, sx2, 1.0F, 0.0F);
         }
      }

      // Wasserfall, Gischt, Blätter, Münz-Funkeln (nur solange die Insel steht)
      if (e < T_SPIN) {
         int fx0 = Math.round(X(388));
         int fx1 = Math.round(X(452));
         int fy0 = Math.round(Y(560 + 24 + iy));
         int fy1 = Math.round(Y(700 + 24 + iy));
         if (fx1 > fx0 + 1 && fy1 > fy0 + 1 && iA > 10) {
            g.enableScissor(fx0, fy0, fx1, fy1);
            for (int i = 0; i < 9; i++) {
               float ph = (now / 900.0F + i * 0.37F + (i * 7 % 5) * 0.11F) % 1.0F;
               float lx = 392 + (i * 23 % 56);
               float ly = 560 + 24 + iy + ph * 150.0F - 10.0F;
               int x0 = Math.round(X(lx));
               int y0 = Math.round(Y(ly));
               g.fill(x0, y0, x0 + Math.max(1, Math.round(4 * k)), y0 + Math.max(2, Math.round(16 * k)), Theme.alpha(-1, (int)(iA * 0.35)));
            }
            g.disableScissor();
         }
         for (int i = 0; i < 8; i++) {
            float ph = (now / 1100.0F + i * 0.29F) % 1.0F;
            float px = 395 + i * 8 + (float)Math.sin(i * 2.1 + now / 400.0) * 4.0F;
            float py = 718 + iy - ph * 26.0F;
            dot(g, px, py, 4.0F - ph * 2.0F, Theme.alpha(-1, (int)(iA * 0.6 * (1.0F - ph))));
         }
         for (int i = 0; i < 10; i++) {
            float ph = (now / (3600.0F + i * 310) + i * 0.173F) % 1.0F;
            float px = 380 + (i * 97 % 330) + (float)Math.sin(ph * 9.0 + i) * 14.0F;
            float py = 250 + iy * 0.6F + ph * 330.0F;
            float a = Math.min(1.0F, ph * 6.0F) * (1.0F - ph);
            dot(g, px, py, 7.0F, Theme.alpha(LEAF[i % LEAF.length], (int)(iA * a)));
         }
         float cp = (float)Math.pow(Math.max(0.0, Math.sin(now / 520.0)), 6.0);
         float cp2 = (float)Math.pow(Math.max(0.0, Math.sin(now / 520.0 + 2.2)), 6.0);
         if (cp > 0.05F) {
            twinkle(g, 618, 307 + iy, 4 + 10 * cp, Theme.alpha(-2344, (int)(iA * cp)));
         }
         if (cp2 > 0.05F) {
            twinkle(g, 783, 307 + iy, 4 + 10 * cp2, Theme.alpha(-37930, (int)(iA * cp2)));
         }
      }

      // Logo: Glanz + Sterne (im Wirbel ohne Scissor-Effekte)
      if (!vortex) {
         long lc = (t < 2600L ? t + 2400L : (now % 3600L) + 1400L);
         float sweep = clamp((lc - 1600L) / 900.0F);
         if (sweep > 0.0F && sweep < 1.0F) {
            float cx = 186 + (658 + 160) * easeInOut(sweep) - 80;
            for (int s = -6; s <= 6; s++) {
               int x0 = Math.round(X(cx + s * 7));
               int x1 = Math.round(X(cx + s * 7 + 7));
               int a = (int)(A * 0.9 * (1.0F - Math.abs(s) / 7.0F) * Math.sin(Math.PI * sweep));
               if (x1 > x0 && a > 4) {
                  g.enableScissor(x0, Math.round(Y(716)), x1, Math.round(Y(948)));
                  pic(g, LOGO_HI, 186.0F, 716.0F, 658, 232, a);
                  g.disableScissor();
               }
            }
         }
      }
      float st = (float)(0.5 + 0.5 * Math.sin(now / 380.0));
      twinkle(g, 722, 739, 10 + 12 * st, Theme.alpha(-1, (int)(A * (0.55 + 0.45 * st))));
      float dm = (float)(0.5 + 0.5 * Math.sin(now / 600.0 + 1.0));
      twinkle(g, 512, 906, 6 + 10 * dm, Theme.alpha(-6992, (int)(A * 0.7 * dm)));
      g.pose().popMatrix();

      // Wirbel-Overlay: Spiralstreifen + dunkle Ringe, die nach innen ziehen
      if (vortex) {
         float cx = X(icx);
         float cy = Y(icy);
         float maxR = (float)Math.hypot(w, h) * 0.75F;
         for (int ring = 0; ring < 6; ring++) {
            float rr = (1.0F - ((now / 900.0F + ring / 6.0F) % 1.0F)) * maxR;
            int a = (int)(A * vu * 0.25F * (rr / maxR));
            if (rr > 6 && a > 2) {
               Theme.ring(g, (int)(cx - rr), (int)(cy - rr), (int)(rr * 2), (int)(rr * 2), (int)rr, Theme.alpha(ring % 2 == 0 ? -7059262 : -18905, a));
            }
         }
         Random vr = new Random(5L);
         for (int i = 0; i < 160; i++) {
            float base = vr.nextFloat();
            float sp = 0.5F + vr.nextFloat() * 0.8F;
            float q = (base + now / 1000.0F * sp * (0.4F + 1.6F * vu)) % 1.0F;
            float rad = (1.0F - q) * maxR;
            double an = vr.nextFloat() * Math.PI * 2.0 + q * (4.0 + 6.0 * vu) + vu * vu * 12.0;
            double an2 = an - 0.18 - 0.25 * vu;
            float rad2 = rad + 18.0F + 40.0F * vu;
            int col = i % 5 == 0 ? -18905 : (i % 5 == 1 ? -7059262 : (i % 5 == 2 ? -2344 : -1));
            int a = (int)(A * Math.min(1.0F, vu * 2.0F) * (0.3F + 0.7F * q));
            line(g, cx + (float)Math.cos(an) * rad, cy + (float)Math.sin(an) * rad, cx + (float)Math.cos(an2) * rad2, cy + (float)Math.sin(an2) * rad2, 1 + i % 2, Theme.alpha(col, a));
         }
         // Rand verdunkeln: Tunnel
         int dark = (int)(A * 0.55F * vu);
         for (int b = 0; b < 8; b++) {
            int inset = (int)(b * Math.min(w, h) * 0.04F);
            g.fill(0, 0, w, inset + 1, Theme.alpha(-16777216, dark / 8));
            g.fill(0, h - inset - 1, w, h, Theme.alpha(-16777216, dark / 8));
            g.fill(0, 0, inset + 1, h, Theme.alpha(-16777216, dark / 8));
            g.fill(w - inset - 1, 0, w, h, Theme.alpha(-16777216, dark / 8));
         }
      }

      // Startblende
      float open = clamp(t / 900.0F);
      if (open < 1.0F) {
         g.fill(0, 0, w, h, Theme.alpha(-16249066, (int)(255 * (1.0F - easeOut(open)))));
      }

      // Fortschritt (verschwindet mit dem Wirbel)
      if (t >= 900L) {
         int B = (int)(A * clamp((t - 900L) / 500.0F) * (1.0F - clamp(vu * 3.0F)));
         float target = switch (stage) {
            case 1 -> 0.25F;
            case 2 -> 0.5F;
            case 3 -> 0.85F;
            case 4 -> 1.0F;
            default -> 0.0F;
         };
         float creep = Math.min(0.15F, (now - stageAt) / 20000.0F);
         float goal = Math.min(stage == 4 ? 1.0F : target + creep, 1.0F);
         shownProgress = shownProgress + (goal - shownProgress) * 0.08F;
         if (B > 4) {
            int bw = Math.min(260, (int)(w * 0.4));
            int bx = w / 2 - bw / 2;
            int by = Math.min(h - 30, Math.round(sh / 2.0F + (962 - 512) * k));
            Theme.rrect(g, bx - 2, by - 2, bw + 4, 9, 4, Theme.alpha(-16777216, (int)(B * 0.45)));
            Theme.rrect(g, bx, by, bw, 5, 2, Theme.alpha(-12896189, B));
            int fw = Math.max(5, (int)(bw * shownProgress));
            Theme.rrect(g, bx, by, fw, 5, 2, Theme.alpha(-2344, B), Theme.alpha(-1406925, B));
            Theme.hgrad(g, bx, by, fw, 2, Theme.alpha(-1, (int)(B * 0.4)), Theme.alpha(-1, 0));
            int sx = (int)(now / 3L % (fw + 40)) - 20;
            if (sx > 0 && sx < fw - 6) {
               g.fill(bx + sx, by + 1, bx + sx + 6, by + 4, Theme.alpha(-1, (int)(B * 0.4)));
            }
            String label = switch (stage) {
               case 1 -> Fmt.tr("Verbinde mit Hypixel", "Connecting to Hypixel");
               case 2 -> Fmt.tr("Betrete die Lobby", "Entering the lobby");
               case 3 -> Fmt.tr("Reise nach SkyBlock", "Travelling to SkyBlock");
               case 4 -> Fmt.tr("Willkommen auf deiner Insel!", "Welcome to your island!");
               default -> "";
            };
            String dots = stage == 4 ? "" : ".".repeat((int)(now / 400L % 4L));
            int lw = f.width(label + "...");
            g.text(f, label + dots, w / 2 - lw / 2, by + 10, Theme.alpha(stage == 4 ? -2344 : -334106, B), true);
            if (stage != 4 && by + 22 < h - 10) {
               String hint = Fmt.tr("Shift im Hauptmenü halten = nicht automatisch verbinden", "Hold Shift on the title screen = don't auto-join");
               g.text(f, hint, w / 2 - f.width(hint) / 2, h - 11, Theme.alpha(-1, (int)(B * 0.45)), true);
            }
         }
      }

      // Treffer-Blitz beim Todesstoß + weißer Übergang ins Spiel
      if (e >= T_DEATH - 40L && e < T_DEATH + 220L) {
         float fl = 1.0F - clamp((e - T_DEATH + 40L) / 260.0F);
         g.fill(0, 0, w, h, Theme.alpha(-1, (int)(110.0F * fl * vis)));
      }
      if (e >= T_FLASH - 300L) {
         float up = clamp((e - T_FLASH + 300L) / 350.0F);
         float down = clamp((e - T_FLASH - 350L) / 450.0F);
         g.fill(0, 0, w, h, Theme.alpha(-2344, (int)(255.0F * up * (1.0F - down))));
      }
   }

   private static void line(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int w, int col) {
      float len = (float)Math.hypot(x1 - x0, y1 - y0);
      if (!(len < 1.0F)) {
         int n = (int)Math.min(400.0F, len);
         int h = w / 2;
         int lx = Integer.MIN_VALUE;
         int ly = Integer.MIN_VALUE;
         for (int i = 0; i <= n; i++) {
            int x = Math.round(x0 + (x1 - x0) * i / n);
            int y = Math.round(y0 + (y1 - y0) * i / n);
            if (x != lx || y != ly) {
               lx = x;
               ly = y;
               if (x >= -10 && y >= -10 && x <= 5000 && y <= 5000) {
                  g.fill(x - h, y - h, x - h + w, y - h + w, col);
               }
            }
         }
      }
   }

   private static float clamp(float v) {
      return Math.max(0.0F, Math.min(1.0F, v));
   }

   private static float easeInOut(float t) {
      t = clamp(t);
      return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 3.0) / 2.0F;
   }

   private static float easeOut(float t) {
      t = clamp(t);
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }

   private static float easeIn(float t) {
      t = clamp(t);
      return t * t * t;
   }
}
