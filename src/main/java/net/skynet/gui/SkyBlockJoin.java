package net.skynet.gui;

import java.util.Locale;
import java.util.Random;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterExtract;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerData.ServerPackStatus;
import net.minecraft.client.multiplayer.ServerData.Type;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.skynet.Fmt;
import net.skynet.Store;

public final class SkyBlockJoin {
   private static final String HOST = "mc.hypixel.net";
   private static final int[] SPARK = new int[]{-18905, -10696449, -5796870, -13315175, -37930};
   private static int stage = 0;
   private static boolean triggered = false;
   private static long started = 0L;
   private static long stageAt = 0L;
   private static long finishAt = 0L;
   private static long inWorldAt = 0L;
   private static boolean commandSent = false;
   private static float shownProgress = 0.0F;
   private static boolean pendingStart = false;
   private static Object lobbyLevel = null;
   private static long newWorldAt = 0L;

   private SkyBlockJoin() {
   }

   public static boolean active() {
      return stage > 0;
   }

   public static void register() {
      ScreenEvents.AFTER_INIT
         .register(
            (AfterInit)(client, screen, w, h) -> {
               if (screen instanceof TitleScreen && !triggered) {
                  triggered = true;
                  acceptHypixelPacks(client);
                  if (Store.S.autoSkyblock && !client.hasShiftDown()) {
                     pendingStart = true;
                  }
               } else {
                  if (stage > 0 && stage < 4) {
                     String n = screen.getClass().getSimpleName();
                     if (n.contains("Disconnected")
                        || n.contains("JoinMultiplayer")
                        || n.contains("SelectWorld")
                        || screen instanceof TitleScreen && System.currentTimeMillis() - started > 1500L) {
                        stop();
                     }
                  }

                  if (stage > 0 && loading(screen)) {
                     ScreenEvents.afterExtract(screen).register((AfterExtract)(s, g, mx, my, pt) -> {
                        if (stage > 0) {
                           draw(g, s.width, s.height);
                        }
                     });
                  }
               }
            }
         );
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet", "skyblock_join"), (g, dt) -> {
         Minecraft mc = Minecraft.getInstance();
         if (stage > 0 && mc.gui.screen() == null) {
            net.skynet.Safe.run("join hud", () -> draw(g, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(mc -> net.skynet.Safe.run("join tick", () -> tick(mc)));
   }

   private static boolean loading(Screen s) {
      String n = s.getClass().getSimpleName();
      return s instanceof ConnectScreen
         || n.contains("Loading")
         || n.contains("Receiving")
         || n.contains("Progress")
         || n.contains("Reconfig")
         || n.contains("GenericMessage")
         || n.contains("Connect");
   }

   private static void start(Minecraft mc, Screen parent) {
      stage = 1;
      started = stageAt = System.currentTimeMillis();
      commandSent = false;
      shownProgress = 0.0F;
      lobbyLevel = null;
      newWorldAt = 0L;
      ServerData sd = new ServerData("Hypixel", "mc.hypixel.net", Type.OTHER);
      sd.setResourcePackStatus(ServerPackStatus.ENABLED);
      ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString("mc.hypixel.net"), sd, false, null);
   }

   private static void acceptHypixelPacks(Minecraft mc) {
      try {
         ServerList list = new ServerList(mc);
         list.load();
         boolean changed = false;

         for (int i = 0; i < list.size(); i++) {
            ServerData d = list.get(i);
            if (d.ip != null && d.ip.toLowerCase(Locale.ROOT).contains("hypixel.net") && d.getResourcePackStatus() != ServerPackStatus.ENABLED) {
               d.setResourcePackStatus(ServerPackStatus.ENABLED);
               changed = true;
            }
         }

         if (changed) {
            list.save();
         }
      } catch (Exception var5) {
      }
   }

   private static void stop() {
      stage = 0;
   }

   private static void setStage(int s) {
      if (stage != s) {
         stage = s;
         stageAt = System.currentTimeMillis();
         if (s == 4) {
            finishAt = stageAt;
         }
      }
   }

   private static boolean inSkyBlock(Minecraft mc) {
      try {
         Objective o = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
         return o != null && o.getDisplayName().getString().replaceAll("§.", "").toUpperCase().contains("SKYBLOCK");
      } catch (Exception e) {
         return false;
      }
   }

   private static void tick(Minecraft mc) {
      if (pendingStart) {
         pendingStart = false;
         if (mc.gui.screen() instanceof TitleScreen ts) {
            start(mc, ts);
         }
      } else if (stage != 0) {
         long now = System.currentTimeMillis();
         if (stage == 4) {
            if (now - finishAt > T_END) {
               stop();
            }
         } else if (mc.player != null && mc.level != null) {
            ServerData cur = mc.getCurrentServer();
            if (!mc.hasSingleplayerServer() && cur != null && cur.ip != null && cur.ip.toLowerCase(Locale.ROOT).contains("hypixel")) {
               if (inWorldAt == 0L) {
                  inWorldAt = now;
               }

               if (inSkyBlock(mc)) {
                  setStage(4);
               } else {
                  if (stage == 1) {
                     setStage(2);
                  }

                  if (stage == 2 && !commandSent && now - inWorldAt > 1800L && mc.player.connection != null) {
                     commandSent = true;
                     lobbyLevel = mc.level;
                     mc.player.connection.sendCommand("skyblock");
                     setStage(3);
                  }

                  if (stage == 3 && mc.level != lobbyLevel && mc.gui.screen() == null) {
                     if (newWorldAt == 0L) {
                        newWorldAt = now;
                     } else if (now - newWorldAt > 2500L) {
                        setStage(4);
                        return;
                     }
                  }

                  if (stage == 3 && now - stageAt > 25000L && mc.gui.screen() == null) {
                     setStage(4);
                  }

                  if (stage == 2 && now - started > 40000L) {
                     stop();
                     mc.player
                        .sendSystemMessage(
                           Component.literal(
                              Fmt.tr(
                                 "§6[SkyNet] §7SkyBlock hat nicht geladen – tippe §f/skyblock§7.", "§6[SkyNet] §7SkyBlock didn't load – type §f/skyblock§7."
                              )
                           )
                        );
                  }
               }
            } else {
               stop();
            }
         } else {
            inWorldAt = 0L;
         }
      }
   }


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
   private static final Identifier NUGGET = Identifier.withDefaultNamespace("textures/item/gold_nugget.png");
   private static final Identifier[] PUFF = new Identifier[8];

   static {
      for (int i = 0; i < 8; i++) {
         PUFF[i] = Identifier.withDefaultNamespace("textures/particle/generic_" + i + ".png");
      }
   }

   /** Pixel-Sprite (Textur tex×tex) zentriert bei Bild-Pixeln, Kantenlänge size. */
   private static void sprite(GuiGraphicsExtractor g, Identifier id, float px, float py, float size, int tex, int col) {
      if ((col >>> 24) < 3) {
         return;
      }
      float s = size * k / tex;
      g.pose().pushMatrix();
      g.pose().translate(X(px) - size * k / 2.0F, Y(py) - size * k / 2.0F);
      g.pose().scale(s, s);
      g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, tex, tex, tex, tex, tex, tex, col);
      g.pose().popMatrix();
   }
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
   /** Saubere Überblende (kein Wirbel): ab T_FADE blendet alles weich aus, Insel wächst leicht. */
   private static final long T_FADE = 2300L;
   private static final long T_END = 3000L;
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
         deg = -28.0F + 74.0F * easeIn((p - 0.35F) / 0.1F);
      } else if (p < 0.6F) {
         deg = 46.0F;
      } else {
         deg = 46.0F * (1.0F - easeInOut((p - 0.6F) / 0.4F));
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
      float vis = intro * (1.0F - easeInOut((e - T_FADE) / (float)(T_END - T_FADE)));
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

      // Ausblenden: Szene zoomt sanft auf die Insel (kein Drehen des Bildschirms)
      float vu = e < 0 ? 0.0F : clamp((e - T_FADE) / (float)(T_END - T_FADE));
      float spin = e < 0 ? 0.0F : clamp((e - T_SPIN) / (float)(T_END - T_SPIN));
      boolean vortex = false;
      g.pose().pushMatrix();
      if (vu > 0.0F) {
         float z = 1.0F + 0.35F * easeInOut(vu);
         g.pose().translate(X(icx), Y(icy));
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

      // (Mini-Inseln entfernt: waren im Originalbild unscharf)

      float oy = IY + iy;
      // ---- Echte 3D-Insel (Minecraft-Texturen): Spieler schlägt den Zombie, Tod, Puff, Drehung ----
      IslandScene.State scn = new IslandScene.State();
      scn.t = t;
      scn.e = e;
      scn.now = now;
      scn.hit = HIT;
      scn.tDeath = T_DEATH;
      scn.tPoof = T_POOF;
      scn.alpha = iA;
      double sway = Math.sin(now / 2600.0) * 0.1;
      double turn = 0.0;
      if (e >= T_SPIN) {
         // sanfter Start, dann immer schneller (stetig, kein Ruckeln)
         turn = Math.PI * 2.0 * (0.22 * spin + 2.6 * spin * spin * spin);
      }
      scn.theta = -0.78 + sway + turn;
      float lift = -36.0F * easeInOut(spin);
      scn.size = 37.0F * k;
      scn.cx = X(icx);
      scn.cy = Y(oy + 392.0F + lift);
      IslandScene.Out io = JoinIsland3D.draw(g, scn);
      float zx = (io.zombieHead[0] - sw / 2.0F) / k + 512.0F;
      float zy = (io.zombieHead[1] - sh / 2.0F) / k + 512.0F;
      float zbx = (io.zombieBody[0] - sw / 2.0F) / k + 512.0F;
      float zby = (io.zombieBody[1] - sh / 2.0F) / k + 512.0F;
      if (e < 0L || e < T_DEATH) {
         float p = e < 0L ? t % HIT / (float)HIT : Math.min(1.0F, 0.38F + e / (float)T_DEATH * 0.24F);
         long hitNo = t / HIT;
         float since = p - 0.47F;
         // Treffer-Funken
         if (since >= 0.0F && since < 0.3F && t > 900L) {
            float hu = 1.0F - since / 0.3F;
            Random hr = new Random(hitNo * 31L);
            for (int i = 0; i < 10; i++) {
               double an = -Math.PI * 0.95 + hr.nextFloat() * Math.PI * 0.9;
               float d = 8.0F + since / 0.3F * (26.0F + hr.nextFloat() * 40.0F);
               dot(g, zx + (float)Math.cos(an) * d, zy + 20.0F + (float)Math.sin(an) * d + since * 60.0F, 5.0F,
                  Theme.alpha(i % 3 == 0 ? -22016 : -5636096, (int)(iA * hu)));
            }
         }
         // Schaden-Zahlen der letzten Treffer schweben hoch
         if (t > 900L) {
            for (int j = 0; j < 3; j++) {
               long n = hitNo - j;
               long age = t - n * HIT - (long)(0.47F * HIT);
               if (n < 1 || age < 0L || age > 1300L) {
                  continue;
               }
               Random dr = new Random(n * 977L);
               float a = 1.0F - age / 1300.0F;
               boolean crit = dr.nextFloat() < 0.45F;
               int dmg = 2000 + dr.nextInt(crit ? 48000 : 9000);
               float dx = zx + (dr.nextFloat() - 0.5F) * 80.0F;
               float dy = zy - 24.0F - age * 0.07F;
               float pop = 1.0F + 0.5F * Math.max(0.0F, 1.0F - age / 180.0F);
               if (crit) {
                  critNumber(g, f, "✧" + fmtDmg(dmg) + "✧", dx, dy, 15.0F * pop, (int)(iA * Math.min(1.0F, a * 2.0F)));
               } else {
                  word(g, f, fmtDmg(dmg), dx, dy, 12.0F * pop, Theme.alpha(-5592406, (int)(iA * Math.min(1.0F, a * 2.0F))));
               }
            }
         }
      } else if (e < T_SPIN) {
         // Todesstoß-Zahl
         critNumber(g, f, "✧" + fmtDmg(742300) + "✧", zx, zy - 30.0F - e * 0.05F, 22.0F * (1.0F + 0.6F * Math.max(0.0F, 1.0F - e / 200.0F)),
            (int)(iA * (1.0F - clamp((e - 700L) / 300.0F))));
         // Puff wie in Minecraft (Partikel-Sprites)
         float pu = clamp((e - T_POOF + 60L) / 560.0F);
         if (pu > 0.0F && pu < 1.0F) {
            Random pr = new Random(99L);
            for (int i = 0; i < 16; i++) {
               double an = pr.nextFloat() * Math.PI * 2.0;
               float d = easeOut(pu) * (24.0F + pr.nextFloat() * 54.0F);
               float px = zbx + (float)Math.cos(an) * d;
               float py = zby + (float)Math.sin(an) * d * 0.6F - pu * (24.0F + pr.nextFloat() * 20.0F);
               int fr = Math.min(7, (int)(pu * 8.0F + pr.nextFloat() * 2.0F));
               sprite(g, PUFF[7 - fr], px, py, 26.0F + 10.0F * pr.nextFloat(), 8, Theme.alpha(i % 4 == 0 ? -3355444 : -1, (int)(iA * (1.0F - pu * 0.6F))));
            }
         }
         // Münzen (Goldnuggets) fliegen
         float cu = clamp((e - T_POOF) / 650.0F);
         if (cu > 0.0F && cu < 1.0F) {
            Random cr = new Random(7L);
            for (int i = 0; i < 12; i++) {
               float vx = (cr.nextFloat() - 0.5F) * 260.0F;
               float vy = -170.0F - cr.nextFloat() * 140.0F;
               sprite(g, NUGGET, zbx + vx * cu, zby + vy * cu + 380.0F * cu * cu, 22.0F, 16, Theme.alpha(-1, (int)(iA * (1.0F - cu))));
            }
         }
      }
      // Logo: Glanz + Sterne (im Wirbel ohne Scissor-Effekte)
      if (vu <= 0.0F) {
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

      // Treffer-Blitz beim Todesstoß
      if (e >= T_DEATH - 40L && e < T_DEATH + 220L) {
         float fl = 1.0F - clamp((e - T_DEATH + 40L) / 260.0F);
         g.fill(0, 0, w, h, Theme.alpha(-1, (int)(110.0F * fl * vis)));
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
