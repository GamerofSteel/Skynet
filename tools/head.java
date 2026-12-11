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
            if (now - finishAt > 2200L) {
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
