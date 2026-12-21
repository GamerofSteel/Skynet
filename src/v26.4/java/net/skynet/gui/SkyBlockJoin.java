package net.skynet.gui;

import java.util.Locale;
import java.util.Random;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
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
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.skynet.Fmt;
import net.skynet.Store;

public final class SkyBlockJoin {
   private static final String HOST = "mc.hypixel.net";
   private static final int[] SPARK = new int[]{-18905, -10696449, -5796870, -13315175, -37930};
   private static int stage = 0;
   private static long started = 0L;
   private static long stageAt = 0L;
   private static long finishAt = 0L;
   private static long inWorldAt = 0L;
   private static float shownProgress = 0.0F;
   private static boolean triggered = false;

   private SkyBlockJoin() {
   }

   public static boolean active() {
      return stage > 0;
   }

   /**
    * Nur noch Lade-Animation: startet, wenn man SELBST auf Hypixel verbindet. Kein Auto-Connect, kein
    * automatisches „/skyblock“ (Hypixel-Regeln: keine Befehle ohne Eingabe des Spielers).
    */
   public static void register() {
      ScreenEvents.AFTER_INIT.register((AfterInit)(client, screen, w, h) -> {
         if (screen instanceof TitleScreen && !triggered) {
            triggered = true;
            acceptHypixelPacks(client);
         }
         if (stage > 0 && stage < 4) {
            String n = screen.getClass().getSimpleName();
            if (n.contains("Disconnected") || n.contains("JoinMultiplayer") || n.contains("SelectWorld") || screen instanceof TitleScreen) {
               stop();
            }
         }
         if (stage > 0 && loading(screen)) {
            ScreenEvents.afterExtract(screen).register((AfterExtract)(s, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); 
               if (stage > 0) {
                  draw(g, s.width, s.height);
               }
            });
         }
      });
      ClientPlayConnectionEvents.INIT.register((handler, client) -> net.skynet.Safe.run("join start", () -> {
         ServerData sd = handler.getServerData();
         if (Store.S.joinAnimation && stage == 0 && sd != null && sd.ip != null && sd.ip.toLowerCase(Locale.ROOT).contains("hypixel")) {
            start();
         }
      }));
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet", "skyblock_join"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); 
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

   private static void start() {
      stage = 1;
      started = stageAt = System.currentTimeMillis();
      inWorldAt = 0L;
      shownProgress = 0.0F;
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

   /** Ablauf ohne eigene Befehle: Verbinden (1) → Welt da (2) → nach kurzer Ruhe fertig (4). */
   private static void tick(Minecraft mc) {
      if (stage == 0) {
         return;
      }
      long now = System.currentTimeMillis();
      if (stage == 4) {
         if (now - finishAt > T_END) {
            stop();
         }
      } else if (mc.player != null && mc.level != null) {
         if (stage == 1) {
            setStage(2);
         }
         if (mc.gui.screen() != null) {
            inWorldAt = 0L;
         } else if (inWorldAt == 0L) {
            inWorldAt = now;
         } else if (now - inWorldAt > 500L) {
            setStage(4);
         }
      } else if (now - started > 40000L) {
         stop();
      }
   }


   // ---------------------------------------------------------------------------------------------
   // Schlichter Lade-Bildschirm: Nachthimmel, Logo, SKYNET, ein Ladebalken. Kurz einblenden, schnell wieder weg.
   // ---------------------------------------------------------------------------------------------
   private static final long T_FADE = 250L;
   private static final long T_END = 700L;

   private static void draw(GuiGraphicsExtractor g, int w, int h) {
      Font f = Minecraft.getInstance().font;
      long now = System.currentTimeMillis();
      long t = now - started;
      long e = stage == 4 ? now - finishAt : -1L;
      float intro = clamp(t / 200.0F);
      float vis = intro * (1.0F - easeInOut((e - T_FADE) / (float)(T_END - T_FADE)));
      if (vis <= 0.01F) {
         return;
      }
      int A = (int)(255.0F * vis);
      Mystic.background(g, w, h, now, A);
      g.fill(0, 0, w, h, Theme.alpha(0xFF04050F, (int)(70.0F * vis)));

      float s = Math.max(44.0F, Math.min(84.0F, h * 0.17F));
      float ww = Math.min(w * 0.6F, s * 3.0F);
      float total = s + 10.0F + ww * Mystic.WORD_H / Mystic.WORD_W + 26.0F;
      float top = h / 2.0F - total / 2.0F;
      Mystic.logo(g, w / 2.0F, top, s, now, A);
      float wy = top + s + 6.0F;
      Mystic.wordmark(g, w / 2.0F, wy, ww, A);

      float goal = stage == 4 ? 1.0F : (stage == 2 ? 0.8F : 0.35F);
      shownProgress += (goal - shownProgress) * 0.08F;
      int bw = (int)Math.max(120.0F, ww * 0.9F);
      int bx = w / 2 - bw / 2;
      int by = (int)(wy + ww * Mystic.WORD_H / Mystic.WORD_W + 8.0F);
      g.fill(bx, by, bx + bw, by + 3, Theme.alpha(0xFF2A2060, (int)(200.0F * vis)));
      int fw = (int)(bw * shownProgress);
      if (fw > 0) {
         Theme.hgrad(g, bx, by, fw, 3, Theme.alpha(0xFF38D8FF, A), Theme.alpha(0xFFFFC938, A));
      }
      if (stage != 4) {
         int sx = (int)(now / 6L % (bw + 40)) - 20;
         int x0 = Math.max(0, sx);
         int x1 = Math.min(bw, sx + 24);
         if (x1 > x0) {
            g.fill(bx + x0, by, bx + x1, by + 3, Theme.alpha(-1, (int)(120.0F * vis)));
         }
      }
      String label = switch (stage) {
         case 1 -> Fmt.tr("Verbinde mit Hypixel", "Connecting to Hypixel");
         case 2 -> Fmt.tr("Betrete die Lobby", "Entering the lobby");
         case 4 -> Fmt.tr("Bereit", "Ready");
         default -> "";
      };
      g.text(f, label, w / 2 - f.width(label) / 2, by + 8, Theme.alpha(stage == 4 ? 0xFFFFE6A7 : 0xFFB9B3E0, A), true);
   }

   private static float clamp(float v) {
      return Math.max(0.0F, Math.min(1.0F, v));
   }

   private static float easeInOut(float t) {
      t = clamp(t);
      return t < 0.5F ? 4.0F * t * t * t : 1.0F - (float)Math.pow(-2.0F * t + 2.0F, 3.0) / 2.0F;
   }
}
