package net.skynet.slayer;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.AllowGame;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Game;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.skynet.Modules;
import net.skynet.Safe;
import net.skynet.common.Cinematic;
import net.skynet.common.LocalIcons;
import net.skynet.common.Party;
import net.skynet.common.SkyblockerFx;
import net.skynet.common.SpinChat;

public class SlayerClient implements ClientModInitializer {
   private static KeyMapping openKey;
   private static volatile boolean pendingOpen = false;
   private static volatile boolean pendingHud = false;
   private static volatile boolean pendingZealot = false;
   private static int ticks = 0;

   public static net.minecraft.client.gui.screens.Screen wrapped() {
      return new WrappedScreen();
   }

   public static net.minecraft.client.gui.screens.Screen trophies() {
      return new TrophyScreen();
   }

   public static void open() {
      pendingOpen = true;
   }

   public void onInitializeClient() {
      if (Modules.on("slayer")) {
         Config.load();
         Drops.repairHistory();
         SkyItems.load();
         LocalIcons.SLAYER.reload();
         ItemTex.prefetch();
         Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_slayer", "main"));
         openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_slayer.open", InputConstants.KEY_N, cat));
         ClientCommandRegistrationCallback.EVENT
            .register(
               (ClientCommandRegistrationCallback)(d, access) -> {
                  for (String root : new String[]{"skynets", "snslayer"}) {
                     d.register(
                        (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                root
                                             )
                                             .executes(c -> {
                                                pendingOpen = true;
                                                return 1;
                                             }))
                                          .then(((LiteralArgumentBuilder)ClientCommands.literal("spin").executes(c -> {
                                             Drops.simulate(null);
                                             return 1;
                                          })).then(ClientCommands.argument("slayer", StringArgumentType.word()).executes(c -> {
                                             Drops.simulate(parse(StringArgumentType.getString(c, "slayer")));
                                             return 1;
                                          }))))
                                       .then(
                                          ClientCommands.literal("setxp")
                                             .then(
                                                ClientCommands.argument("slayer", StringArgumentType.word())
                                                   .then(ClientCommands.argument("xp", StringArgumentType.greedyString()).executes(c -> {
                                                      SlayerType t = parse(StringArgumentType.getString(c, "slayer"));
                                                      String raw = StringArgumentType.getString(c, "xp").replace(" ", "");
                                                      long xp = raw.matches("(?i).*[km]$")
                                                         ? (long)Slayer.num(raw.replace(",", "."))
                                                         : (long)Slayer.num(raw.replaceAll("[.,]", ""));
                                                      if (t != null && xp >= 0L) {
                                                         Slayer.setExactXp(t, xp, -1);
                                                         msg(
                                                            "§a"
                                                               + t.mob
                                                               + " Slayer: §e"
                                                               + String.format(Locale.ROOT, "%,d", xp)
                                                               + " XP §7(LVL "
                                                               + Config.stat(t).level
                                                               + ")"
                                                         );
                                                         return 1;
                                                      } else {
                                                         msg(
                                                            Theme.tr(
                                                               "§cBeispiel: /skynets setxp zombie 21,345,678", "§cExample: /skynets setxp zombie 21,345,678"
                                                            )
                                                         );
                                                         return 0;
                                                      }
                                                   }))
                                             )
                                       ))
                                    .then(ClientCommands.literal("icons").executes(c -> {
                                       LocalIcons.SLAYER.reload();
                                       ItemTex.clearCache();
                                       msg(Theme.tr("§7Eigene Bilder neu geladen. Ordner: §f", "§7Own images reloaded. Folder: §f") + LocalIcons.SLAYER.DIR);
                                       return 1;
                                    })))
                                 .then(ClientCommands.literal("boss").executes(c -> {
                                    for (String l : Entities.dump(Minecraft.getInstance())) {
                                       msg("§7" + l);
                                    }
                                    return 1;
                                 }))
                                 .then(ClientCommands.literal("blaze").executes(c -> {
                                    for (String l : BlazeSolver.dump()) {
                                       msg("§7" + l);
                                    }
                                    return 1;
                                 }))
                                 .then(ClientCommands.literal("sven").executes(c -> {
                                    for (String l : SvenSolver.dump(Minecraft.getInstance())) {
                                       msg("§7" + l);
                                    }
                                    return 1;
                                 }).then(ClientCommands.literal("toggle").executes(c -> {
                                    Config.D.svenSolver = !Config.D.svenSolver;
                                    Config.save();
                                    msg("§7Sven T5 solver: " + (Config.D.svenSolver ? "§aon" : "§coff"));
                                    return 1;
                                 })))
                                 .then(ClientCommands.literal("void").executes(c -> {
                                    for (String l : VoidSolver.dump()) {
                                       msg("§7" + l);
                                    }
                                    return 1;
                                 }).then(ClientCommands.literal("toggle").executes(c -> {
                                    Config.D.voidSolver = !Config.D.voidSolver;
                                    Config.save();
                                    msg("§7Voidgloom solver: " + (Config.D.voidSolver ? "§aon" : "§coff"));
                                    return 1;
                                 })))
                                 .then(ClientCommands.literal("zealot").executes(c -> {
                                    pendingZealot = true;
                                    return 1;
                                 }).then(ClientCommands.literal("toggle").executes(c -> {
                                    Config.D.zealotHud = !Config.D.zealotHud;
                                    Config.save();
                                    msg("§7Special Zealot tracker: " + (Config.D.zealotHud ? "§aon" : "§coff"));
                                    return 1;
                                 })).then(ClientCommands.literal("debug").executes(c -> {
                                    for (String l : ZealotTracker.dump(Minecraft.getInstance())) {
                                       msg("§7" + l);
                                    }
                                    return 1;
                                 })).then(ClientCommands.literal("session").executes(c -> {
                                    ZealotTracker.resetSession();
                                    msg("§7Zealot session reset.");
                                    return 1;
                                 })).then(ClientCommands.literal("since").then(ClientCommands.argument("kills", StringArgumentType.word()).executes(c -> {
                                    try {
                                       Config.D.zealotSince = Long.parseLong(StringArgumentType.getString(c, "kills").replace(",", ""));
                                       Config.save();
                                       msg("§7Kills since last Special Zealot: §f" + Config.D.zealotSince);
                                    } catch (NumberFormatException ex) {
                                       msg("§cExample: /skynets zealot since 250");
                                    }
                                    return 1;
                                 }))))
                                 .then(ClientCommands.literal("session").executes(c -> {
                                    Session.reset();
                                    msg(Theme.tr("§7Session zurückgesetzt.", "§7Session reset."));
                                    return 1;
                                 }))
                                 .then(ClientCommands.literal("sacks").executes(c -> {
                                    Profit.debug = !Profit.debug;
                                    msg("§7Sack-Debug: " + (Profit.debug ? "§aan" : "§caus"));
                                    return 1;
                                 }))
                                 .then(ClientCommands.literal("hud").executes(c -> {
                                    pendingHud = true;
                                    return 1;
                                 })))
                              .then(ClientCommands.literal("debug").executes(c -> {
                                 msg("§e" + Slayer.debug);
                                 msg("§e" + Entities.info);
                                 return 1;
                              })))
                           .then(ClientCommands.literal("reset").executes(c -> {
                              Slayer.sessionKills = 0;
                              Slayer.sessionCocoons = 0;
                              Slayer.sessionSaved = 0L;
                              Slayer.lastKillMs = 0L;
                              msg(Theme.tr("§7Sitzungs-Zähler zurückgesetzt.", "§7Session counter reset."));
                              return 1;
                           }))
                     );
                  }
               }
            );
         ClientReceiveMessageEvents.ALLOW_GAME
            .register(
               (AllowGame)(message, overlay) -> overlay
                  || !Safe.get("slayer xp chat", () -> PlayerXp.onChat(Theme.strip(message.getString()).replaceAll("\\s+", " ").trim()), false)
                     && !Safe.get("blaze chat", () -> BlazeSolver.onChat(Theme.strip(message.getString()).trim()), false)
            );
         SpinChat.init();
         ClientReceiveMessageEvents.GAME.register((Game)(message, overlay) -> {
            String s = message.getString();
            if (overlay) {
               Safe.run("slayer actionbar", () -> Slayer.onActionBar(s));
            } else {
               Safe.run("slayer party chat", () -> Party.onChat(s));
               Safe.run("slayer chat", () -> Slayer.onChat(s));
               Safe.run("slayer drops chat", () -> Drops.onChat(s));
               Safe.run("slayer sacks", () -> Profit.onChat(message));
               Safe.run("zealot chat", () -> ZealotTracker.onChat(s));
            }
         });
         HudElementRegistry.replaceElement(VanillaHudElements.CHAT, old -> (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); 
            // Chat aus bei jeder Gambling-Animation: Spin-/Reveal-Fenster, anstehender Spin, Mini-Spin im HUD, Fishing-Gamble
            boolean gamble = Minecraft.getInstance().gui.screen() instanceof Cinematic || Drops.spinPending() || Hud.mini != null
               || net.skynet.fishing.FishGamble.running();
            if (!Config.D.hideChatOnSpin || !gamble) {
               old.extractRenderState(g);
            }
         });
         // Hotbar (und Item-Name darüber) schon ausblenden, sobald ein Spin ansteht – sonst sieht man das Item vor der Animation
         HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, old -> (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); 
            if (!Drops.spinSoon()) {
               old.extractRenderState(g);
            }
         });
         HudElementRegistry.replaceElement(VanillaHudElements.HELD_ITEM_TOOLTIP, old -> (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); 
            if (!Drops.spinSoon() && !HotbarVeil.handHidden()) {
               old.extractRenderState(g);
            }
         });
         HudElementRegistry.addLast(
            Identifier.fromNamespaceAndPath("skynet_slayer", "hud"),
            (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("slayer hud", () -> Hud.render(g, dt.getGameTimeDeltaPartialTick(true)))
         ; });
         HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_slayer", "sven"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); SlayerOverlays.hints(g, "sven hud", () -> SvenSolver.hud(g)); });
         HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_slayer", "void"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); SlayerOverlays.hints(g, "void hud", () -> VoidSolver.hud(g)); });
         HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_slayer", "blaze"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("blaze hud", () -> BlazeHud.render(g)); });
         HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_slayer", "vampire"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("vampire hud", () -> VampireSolver.render(g)); });
         HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_slayer", "zealot"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("zealot hud", () -> ZealotTracker.hud(g)); });
         net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClientSide()) {
               Safe.run("zealot hit", () -> ZealotTracker.onAttack(entity));
            }
            return net.minecraft.world.InteractionResult.PASS;
         });
         net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            Safe.run("slayer contest", Contest::quit);
            Config.flush(true);
         });
         ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> Safe.run("slayer tick", () -> {
            Party.tick(mc);

            while (openKey.consumeClick()) {
               if (mc.gui.screen() == null) {
                  pendingOpen = true;
               }
            }

            if (pendingOpen) {
               pendingOpen = false;
               mc.gui.setScreen(new SlayerScreen());
            }

            if (pendingHud) {
               pendingHud = false;
               mc.gui.setScreen(new HudEditScreen(null));
            }

            if (pendingZealot) {
               pendingZealot = false;
               mc.gui.setScreen(new ZealotMoveScreen());
            }

            Safe.run("sven solver", () -> SvenSolver.tick(mc));
            Safe.run("void solver", () -> VoidSolver.tick(mc));
            Safe.run("blaze solver", () -> BlazeSolver.tick(mc));
            Safe.run("vampire solver", () -> VampireSolver.tick(mc));
            Safe.run("zealot tracker", () -> ZealotTracker.tick(mc));
            ticks++;
            if (ticks % 10 == 0) {
               Safe.run("slayer scoreboard", () -> Slayer.tick(mc));
            }

            if (ticks % 4 == 0) {
               Safe.run("slayer entities", () -> Entities.tick(mc));
            }

            if (ticks % 20 == 0) {
               Safe.run("slayer contest", () -> Contest.tick(mc));
            }

            if (ticks % 10 == 0 && mc.gui.screen() instanceof AbstractContainerScreen<?> acs) {
               try {
                  Slayer.readMenu(acs);
               } catch (Exception var3) {
               }
            }

            if (ticks % 600 == 0) {
               ItemTex.clearCache();
            }

            // Einzeln geschützt: ein Fehler in einem Teil darf Spins/Drops nicht blockieren.
            Safe.run("slayer drops", () -> Drops.tick(mc));
            if (Config.D.spin) {
               Safe.run("slayer fx", SkyblockerFx::tick);
            }

            Safe.run("slayer spinchat", () -> SpinChat.tick(mc));
            Safe.run("slayer save", () -> Config.flush(false));
         }));
      }
   }

   static SlayerType parse(String s) {
      String l = s.toLowerCase(Locale.ROOT);

      for (SlayerType t : SlayerType.values()) {
         if (t.name().toLowerCase(Locale.ROOT).startsWith(l) || t.mob.toLowerCase(Locale.ROOT).startsWith(l)) {
            return t;
         }
      }
      return switch (l) {
         case "rev" -> SlayerType.REVENANT;
         case "tara", "spider" -> SlayerType.TARANTULA;
         case "eman", "void" -> SlayerType.VOIDGLOOM;
         case "demon", "demonlord" -> SlayerType.INFERNO;
         case "rift", "vamp", "bloodfiend" -> SlayerType.RIFTSTALKER;
         default -> null;
      };
   }

   public static void msg(String text) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.sendSystemMessage(Component.literal("§c[SkyNet Slayer] §r" + text));
      }
   }
}
