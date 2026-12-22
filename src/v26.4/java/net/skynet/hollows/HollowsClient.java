package net.skynet.hollows;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStarted;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.StartTick;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.AllowGame;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Chat;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Game;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.skynet.Modules;
import net.skynet.Safe;

public class HollowsClient implements ClientModInitializer {
   private static KeyMapping openKey;
   private static KeyMapping wpKey;
   private static volatile boolean pendingOpen = false;
   private static volatile boolean pendingMove = false;
   private static int ticks = 0;

   public static void open() {
      pendingOpen = true;
   }

   public void onInitializeClient() {
      ClientLifecycleEvents.CLIENT_STARTED.register((ClientStarted)mc -> {
         if (!Modules.on("hollows")) {
            Config.load();
         }

         // Skyblocker laeuft nur noch als Datenquelle im Hintergrund: Bruecke immer an, keine eigenen Schalter mehr
         Config.D.skyblockerBridge = true;
         Config.D.hideSkyblockerDup = true;
         net.skynet.farming.FarmingConfig.D.hideSkyblockerHud = true;
         SkyblockerBridge.probe();
         SkyblockerBridge.tuneSkyblocker();
      });
      if (Modules.on("hollows")) {
         Config.load();
         SkyItems.load();
         CommsHud.register();
         Compass.register();
         Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_hollows", "main"));
         openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_hollows.open", InputConstants.KEY_K, cat));
         wpKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_hollows.waypoint", InputConstants.UNKNOWN.getValue(), cat));
         ClientCommandRegistrationCallback.EVENT
            .register(
               (ClientCommandRegistrationCallback)(d, access) -> {
                  for (String root : new String[]{"skynetch", "hollows"}) {
                     d.register(ClientCommands.literal(root).then(ClientCommands.literal("comms")
                        .executes(c -> {
                           pendingMove = true;
                           return 1;
                        })
                        .then(ClientCommands.literal("reset").executes(c -> {
                           CommsHud.reset();
                           msg("§7Commission timer reset.");
                           return 1;
                        }))));
                     d.register(
                        (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                root
                                             )
                                             .executes(c -> {
                                                pendingOpen = true;
                                                return 1;
                                             }))
                                          .then(ClientCommands.literal("spin").executes(c -> {
                                             Gamble.simulate();
                                             return 1;
                                          })))
                                       .then(ClientCommands.literal("divantest").executes(c -> {
                                          Divan.toggleTest();
                                          return 1;
                                       })))
                                    .then(ClientCommands.literal("npcs").executes(c -> {
                                       Hollows.listNpcs();
                                       return 1;
                                    })))
                                 .then(ClientCommands.literal("start").executes(c -> {
                                    Hollows.runStart = System.currentTimeMillis();
                                    msg(Theme.tr("§aRun-Timer gestartet.", "§aRun timer started."));
                                    return 1;
                                 })))
                              .then(ClientCommands.literal("clear").executes(c -> {
                                 clearLobby();
                                 return 1;
                              })))
                           .then(ClientCommands.literal("wp").then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes(c -> {
                              addHere(StringArgumentType.getString(c, "name"));
                              return 1;
                           })))
                     );
                  }
               }
            );
         Identifier early = Identifier.fromNamespaceAndPath("skynet_hollows", "early");
         ClientReceiveMessageEvents.ALLOW_GAME.addPhaseOrdering(early, Event.DEFAULT_PHASE);
         ClientReceiveMessageEvents.ALLOW_GAME.register(early, (AllowGame)(message, overlay) -> {
            return overlay || Safe.get("hollows gamble hide", () -> Gamble.allow(message), true);
         });
         ClientReceiveMessageEvents.GAME.register((Game)(message, overlay) -> {
            if (!overlay) {
               Safe.run("hollows chat", () -> Hollows.onChat(message.getString()));
               Safe.run("hollows commissions chat", () -> CommsHud.onChat(Hollows.clean(message.getString())));
               Safe.run("hollows waypoint chat", () -> SharedWaypoints.onChat(message.getString()));
            }
         });
         ClientReceiveMessageEvents.CHAT
            .register((Chat)(message, signed, sender, params, time) -> Safe.run("hollows waypoint chat", () -> SharedWaypoints.onChat(message.getString())));
         ClientTickEvents.START_CLIENT_TICK.addPhaseOrdering(early, Event.DEFAULT_PHASE);
         ClientTickEvents.START_CLIENT_TICK.register(early, (StartTick)mc -> Safe.run("hollows bridge start", SkyblockerBridge::tickStart));
         Identifier late = Identifier.fromNamespaceAndPath("skynet_hollows", "late");
         ClientTickEvents.END_CLIENT_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, late);
         ClientTickEvents.END_CLIENT_TICK.register(late, (EndTick)mc -> Safe.run("hollows bridge", SkyblockerBridge::tickEnd));
         HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_hollows", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("hollows hud", () -> {
            Hud.render(g);
            CommsHud.render(g);
         }); });
         ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> Safe.run("hollows tick", () -> {
            while (openKey.consumeClick()) {
               if (mc.gui.screen() == null) {
                  pendingOpen = true;
               }
            }

            while (wpKey.consumeClick()) {
               addHere(Theme.tr("Wegpunkt ", "Waypoint ") + (Config.D.waypoints.size() + 1));
            }

            if (pendingOpen) {
               pendingOpen = false;
               mc.gui.setScreen(new HollowsScreen());
            }

            if (pendingMove) {
               pendingMove = false;
               mc.gui.setScreen(new net.skynet.common.HudMoveScreen(null, "commissions"));
            }

            if (++ticks % 10 == 0) {
               Hollows.tick(mc);
               Safe.run("hollows commissions", () -> CommsHud.tick(mc));
            }

            Gamble.tick();
         }));
      }
   }

   public static void msg(String text) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.sendSystemMessage(Component.literal("§b[SkyNet Hollows] §r" + text));
      }
   }

   public static void addHere(String name) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         Config.D
            .waypoints
            .add(new Config.WP(name, "CUSTOM", Hollows.lobby, mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), -10696449, false));
         Config.save();
         msg(Theme.tr("§a✔ Wegpunkt §f", "§a✔ Waypoint §f") + name + Theme.tr(" §agesetzt.", " §aset."));
      }
   }

   public static void clearLobby() {
      Config.D.waypoints.removeIf(w -> Hollows.lobby.equals(w.lobby));
      Config.save();
      msg(Theme.tr("§7Wegpunkte dieser Lobby gelöscht.", "§7Waypoints of this lobby cleared."));
   }
}
