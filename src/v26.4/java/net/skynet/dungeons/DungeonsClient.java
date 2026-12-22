package net.skynet.dungeons;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Chat;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Game;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterExtract;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.skynet.Modules;
import net.skynet.Safe;
import net.skynet.common.Party;

public class DungeonsClient implements ClientModInitializer {
   private static KeyMapping openKey;
   private static volatile boolean pendingOpen = false;
   private static volatile boolean pendingHud = false;
   private static int ticks = 0;

   public static void open() {
      pendingOpen = true;
   }

   public void onInitializeClient() {
      if (Modules.on("dungeons")) {
         Config.load();
         RoomMatcher.loadAsync();
         Quiz.refresh();
         Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_dungeons", "main"));
         openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_dungeons.open", InputConstants.KEY_J, cat));
         ClientCommandRegistrationCallback.EVENT
            .register(
               (ClientCommandRegistrationCallback)(d, access) -> {
                  for (String root : new String[]{"skynetd", "sndungeon"}) {
                     d.register(
                        (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                   root
                                                )
                                                .executes(c -> {
                                                   pendingOpen = true;
                                                   return 1;
                                                }))
                                             .then(ClientCommands.literal("hud").executes(c -> {
                                                pendingHud = true;
                                                return 1;
                                             })))
                                          .then(ClientCommands.literal("debug").executes(c -> {
                                             debug();
                                             return 1;
                                          })))
                                       .then(ClientCommands.literal("rescan").executes(c -> {
                                          DungeonMap.reset();
                                          msg(Theme.tr("§7Dungeon wird neu gescannt.", "§7Rescanning dungeon."));
                                          return 1;
                                       })))
                                    .then(ClientCommands.literal("stats").executes(c -> {
                                       RunStats.printSummary();
                                       return 1;
                                    })))
                                 .then(ClientCommands.literal("test").executes(c -> {
                                    testAlerts();
                                    return 1;
                                 }))
                                 .then(ClientCommands.literal("gamble").then(ClientCommands.argument("floor", StringArgumentType.word()).executes(c -> {
                                    String fl = StringArgumentType.getString(c, "floor").toUpperCase(java.util.Locale.ROOT);
                                    if (fl.equals("DEBUG")) {
                                       Gamble.debug = !Gamble.debug;
                                       msg("§7Gamble-Debug: " + (Gamble.debug ? "§aan" : "§caus"));
                                       return 1;
                                    }

                                    int n = fl.isEmpty() ? 7 : Math.max(1, Math.min(7, fl.charAt(fl.length() - 1) - '0'));
                                    Gamble.test(n, fl.startsWith("M"));
                                    return 1;
                                 }))))
                              .then(ClientCommands.literal("msg270").then(ClientCommands.argument("text", StringArgumentType.greedyString()).executes(c -> {
                                 Config.D.msg270 = StringArgumentType.getString(c, "text");
                                 Config.save();
                                 msg(Theme.tr("§a270-Nachricht: §f", "§a270 message: §f") + Config.D.msg270);
                                 return 1;
                              }))))
                           .then(ClientCommands.literal("msg300").then(ClientCommands.argument("text", StringArgumentType.greedyString()).executes(c -> {
                              Config.D.msg300 = StringArgumentType.getString(c, "text");
                              Config.save();
                              msg(Theme.tr("§a300-Nachricht: §f", "§a300 message: §f") + Config.D.msg300);
                              return 1;
                           })))
                     );
                  }
               }
            );
         ClientReceiveMessageEvents.GAME.register((Game)(message, overlay) -> {
            if (overlay) {
               Safe.run("dungeons actionbar", () -> Dungeon.onActionBar(message.getString()));
            } else {
               Safe.run("dungeons party chat", () -> Party.onChat(message.getString()));
               Safe.run("dungeons chat", () -> Dungeon.onChat(message.getString()));
               Safe.run("dungeons device chat", () -> Devices.onChat(net.skynet.common.Theme.strip(message.getString()).trim()));
               Safe.run("dungeons boss chat", () -> Boss.onChat(net.skynet.common.Theme.strip(message.getString()).trim()));
            }
         });
         ClientReceiveMessageEvents.CHAT.register((Chat)(message, signed, sender, params, time) -> {
            Safe.run("dungeons party chat", () -> Party.onChat(message.getString()));
            Safe.run("dungeons chat", () -> Dungeon.onChat(message.getString()));
         });
         UseBlockCallback.EVENT.register((UseBlockCallback)(player, level, hand, hit) -> {
            if (level.isClientSide() && hit != null) {
               Devices.onUse(hit.getBlockPos());
               Safe.run("dungeons use", () -> {
                  Secrets.onUse(hit.getBlockPos());
                  if (Dungeon.inDungeon) {
                     Extras.onUse(hit.getBlockPos());
                  }

                  Puzzles2.onUse(hit.getBlockPos());
               });
            }

            return InteractionResult.PASS;
         });
         ScreenEvents.AFTER_INIT.register((AfterInit)(client, screen, w, h) -> {
            if (screen instanceof AbstractContainerScreen<?> acs) {
               ScreenEvents.afterForeground(screen).register((sc, g) -> {
                  // afterForeground: VOR dem Item-Tooltip, sonst verdeckt das Panel ihn
                  org.joml.Matrix3x2fStack pose = g.pose();
                  pose.pushMatrix();
                  pose.translate(-pose.m20(), -pose.m21());
                  try {
                     ChestProfit.draw(acs, g, client.font);
                  } catch (Exception ignored) {
                  } finally {
                     pose.popMatrix();
                  }
               });
               ScreenEvents.afterExtract(screen).register((AfterExtract)(sc, g) -> {
                  try {
                     Terminals.draw(acs, g, client.font);
                  } catch (Exception var8) {
                  }
               });
            }
         });
         HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_dungeons", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("dungeons hud", () -> {
            Hud.render(g);
            DungeonsOverlays.masks(g);
         }); });
         ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> Safe.run("dungeons tick", () -> {
            Party.tick(mc);
            if (pendingHud) {
               pendingHud = false;
               mc.gui.setScreen(new HudEditScreen(null));
            }

            while (openKey.consumeClick()) {
               if (mc.gui.screen() == null) {
                  pendingOpen = true;
               }
            }

            if (pendingOpen) {
               pendingOpen = false;
               mc.gui.setScreen(new DungeonsScreen());
            }

            ticks++;
            Livid.tick(mc);
            Safe.run("dungeons devices", () -> Devices.tick(mc));
            Safe.run("dungeons professor", () -> Boss.tick(mc));
            Safe.run("dungeons gamble", () -> Gamble.tick(mc));
            if (Dungeon.inDungeon) {
               Secrets.fastTick(mc);
               Puzzles.fastTick(mc);
               if (ticks % 2 == 0) {
                  RoomMatcher.tick(mc);
               }

               if (ticks % 5 == 0) {
                  Puzzles.tick(mc);
               }
            }

            if (ticks % 10 == 0) {
               Dungeon.tick(mc);
               Secrets.tick(mc);
               Nav.tick(mc);
               if (Dungeon.inDungeon) {
                  Extras.tick(mc);
               }

               Score.tick(mc);
               Minimap.tick(mc);
               RunStats.tick(mc);
            }

            if (ticks % 20 == 5) {
               DungeonMap.tick(mc);
            }

            Doors.tick(mc);
         }));
      }
   }

   public static void msg(String text) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.sendSystemMessage(Component.literal("§c[SkyNet Dungeons] §r" + text));
      }
   }

   public static void title(String title, String sub) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         try {
            mc.gui.hud.setTimes(5, 40, 10);
            mc.gui.hud.setSubtitle(Component.literal(sub));
            mc.gui.hud.setTitle(Component.literal(title));
         } catch (Exception var4) {
         }

         mc.player.playSound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.2F);
      }
   }

   static void testAlerts() {
      msg(Theme.tr("§7Test – so sehen die Meldungen aus (nichts wird gesendet):", "§7Test – this is how the alerts look (nothing is sent):"));
      msg("§a" + Config.D.msg270);
      msg("§a" + Config.D.msg300);
      title("§6§lS+ · 300", Theme.tr("§7Score erreicht", "§7Score reached"));
   }

   private static void debug() {
      msg("§e" + Dungeon.debug);
      msg(
         "§eMap: §f"
            + DungeonMap.status()
            + " §7· Entrance "
            + Dungeon.entranceX
            + ","
            + Dungeon.entranceZ
            + " §7· "
            + Theme.tr("Weg ", "Path ")
            + Math.max(0, DungeonMap.path.size() - 1)
            + Theme.tr(" Räume", " rooms")
      );
      Score.Parts p = Score.compute();
      msg(
         "§eScore: §f"
            + p.total()
            + " §7(Skill "
            + p.skill()
            + ", Explore "
            + p.explore()
            + ", Speed "
            + p.speed()
            + ", Bonus "
            + p.bonus()
            + Theme.tr(", Räume gesamt ", ", total rooms ")
            + p.totalRooms()
            + ", Puzzles "
            + Dungeon.puzzlesDone
            + "/"
            + Dungeon.puzzlesTotal
            + ")"
      );
      msg("§eSecrets: §f" + Secrets.list.size() + Theme.tr(" erkannt · ", " detected · ") + Secrets.roomLine() + " §7· " + Secrets.entityInfo);
      msg(Theme.tr("§eRaum: §f", "§eRoom: §f") + RoomMatcher.status() + (Puzzles.active.isEmpty() ? "" : " §7· Solver: §a" + Puzzles.active));
      if (Puzzles.active.equals("Teleport Maze")) {
         msg("§eMaze: §f" + TeleportMaze.debug());
      }
      msg(Theme.tr("§eTüren: §f", "§eDoors: §f") + Doors.info + " §7· Wither " + Doors.wither.size());
      List<String> l;
      synchronized (Secrets.SKULL_DEBUG) {
         l = new ArrayList<>(Secrets.SKULL_DEBUG);
      }

      for (String s : l) {
         msg("§7Skull " + s);
      }
   }
}
