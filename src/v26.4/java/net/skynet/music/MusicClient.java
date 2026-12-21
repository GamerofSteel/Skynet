package net.skynet.music;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.skynet.Modules;
import net.skynet.music.audio.AudioPlayer;

public class MusicClient implements ClientModInitializer {
   private static KeyMapping openKey;
   private static KeyMapping toggleKey;
   private static KeyMapping nextKey;
   private static KeyMapping prevKey;
   private static volatile boolean pendingOpen = false;
   private static int ticks = 0;
   public static volatile boolean muteAll = false;

   public static Library active() {
      return Config.D.source == 1 ? SoundCloud.I : Spotify.I;
   }

   public static void open() {
      pendingOpen = true;
   }

   public void onInitializeClient() {
      if (Modules.on("music")) {
         Config.load();
         Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_music", "main"));
         openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_music.open", InputConstants.KEY_U, cat));
         toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_music.toggle", InputConstants.UNKNOWN.getValue(), cat));
         nextKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_music.next", InputConstants.UNKNOWN.getValue(), cat));
         prevKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_music.prev", InputConstants.UNKNOWN.getValue(), cat));
         ClientCommandRegistrationCallback.EVENT
            .register(
               (ClientCommandRegistrationCallback)(d, access) -> {
                  for (String root : new String[]{"skynetm", "music"}) {
                     d.register(
                        (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                            root
                                                         )
                                                         .executes(c -> {
                                                            pendingOpen = true;
                                                            return 1;
                                                         }))
                                                      .then(ClientCommands.literal("play").executes(c -> {
                                                         if (!active().playing()) {
                                                            active().toggle();
                                                         }

                                                         return 1;
                                                      })))
                                                   .then(ClientCommands.literal("pause").executes(c -> {
                                                      if (active().playing()) {
                                                         active().toggle();
                                                      }

                                                      return 1;
                                                   })))
                                                .then(ClientCommands.literal("next").executes(c -> {
                                                   active().next();
                                                   return 1;
                                                })))
                                             .then(ClientCommands.literal("prev").executes(c -> {
                                                active().prev();
                                                return 1;
                                             })))
                                          .then(ClientCommands.literal("now").executes(c -> {
                                             Track t = active().now();
                                             if (t == null) {
                                                msg(Theme.tr("§7Gerade läuft nichts.", "§7Nothing playing."));
                                             } else {
                                                nowPlaying(t);
                                             }

                                             return 1;
                                          })))
                                       .then(ClientCommands.literal("spotify").executes(c -> {
                                          Config.D.source = 0;
                                          Config.save();
                                          msg(Theme.tr("§aQuelle: Spotify", "§aSource: Spotify"));
                                          return 1;
                                       })))
                                    .then(ClientCommands.literal("soundcloud").executes(c -> {
                                       Config.D.source = 1;
                                       Config.save();
                                       msg(Theme.tr("§aQuelle: SoundCloud", "§aSource: SoundCloud"));
                                       return 1;
                                    })))
                                 .then(
                                    ClientCommands.literal("vol").then(ClientCommands.argument("percent", IntegerArgumentType.integer(0, 100)).executes(c -> {
                                       int v = IntegerArgumentType.getInteger(c, "percent");
                                       active().setVolume(v);
                                       Config.save();
                                       msg(Theme.tr("§7Lautstärke: §f", "§7Volume: §f") + v + "%");
                                       return 1;
                                    }))
                                 ))
                              .then(ClientCommands.literal("hud").then(ClientCommands.argument("percent", IntegerArgumentType.integer(50, 200)).executes(c -> {
                                 Config.D.hudSize = IntegerArgumentType.getInteger(c, "percent");
                                 Config.save();
                                 msg(Theme.tr("§7HUD-Größe: §f", "§7HUD size: §f") + Config.D.hudSize + "%");
                                 return 1;
                              }))))
                           .then(ClientCommands.literal("search").then(ClientCommands.argument("query", StringArgumentType.greedyString()).executes(c -> {
                              MusicScreen.openSearch(StringArgumentType.getString(c, "query"));
                              pendingOpen = true;
                              return 1;
                           })))
                     );
                  }
               }
            );
         HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_music", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); net.skynet.Safe.run("music hud", () -> Hud.render(g)); });
         SpinSongs.init();
         ClientTickEvents.END_CLIENT_TICK
            .register(
               (EndTick)mc -> net.skynet.Safe.run("music tick", () -> {
                  while (openKey.consumeClick()) {
                     if (mc.gui.screen() == null) {
                        pendingOpen = true;
                     }
                  }

                  while (toggleKey.consumeClick()) {
                     active().toggle();
                  }

                  while (nextKey.consumeClick()) {
                     active().next();
                  }

                  while (prevKey.consumeClick()) {
                     active().prev();
                  }

                  if (pendingOpen) {
                     pendingOpen = false;
                     mc.gui.setScreen(new MusicScreen());
                  }

                  Spotify.I.tick();
                  SoundCloud.I.tick();
                  float v = Config.D.volume / 100.0F;
                  float g = v * v * mc.options.getSoundSourceVolume(SoundSource.MASTER);
                  if (Config.D.followMcMusic) {
                     g *= mc.options.getSoundSourceVolume(SoundSource.MUSIC);
                  }

                  AudioPlayer.setGain(g);
                  AudioPlayer.setDevice(Config.D.outDevice);
                  AudioPlayer.setEq(new int[]{0, 4, 7, 10, 14}[Config.D.bass], Config.D.treble * 3);
                  AudioPlayer.setSpeed(Config.D.speed / 100.0F);
                  boolean m = Config.D.muteAllMc
                     && (AudioPlayer.active() && !AudioPlayer.paused() || Config.D.source == 0 && Spotify.I.connected() && Spotify.I.playing());
                  if (m && !muteAll) {
                     mc.getSoundManager().stop();
                  }

                  muteAll = m;
                  if (++ticks % 40 == 0 && Config.D.muteMcMusic && AudioPlayer.active() && !AudioPlayer.paused()) {
                     mc.getMusicManager().stopPlaying();
                  }
               })
            );
         ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)mc -> {
            AudioPlayer.stop();
            OAuth.shutdown();
         });
      }
   }

   public static void msg(String text) {
      Minecraft mc = Minecraft.getInstance();
      mc.execute(() -> {
         if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal("§d[SkyNet Music] §r" + text));
         }
      });
   }

   public static void nowPlaying(Track t) {
      msg("§f♪ " + t.title() + (t.artist().isEmpty() ? "" : " §7– " + t.artist()));
   }
}
