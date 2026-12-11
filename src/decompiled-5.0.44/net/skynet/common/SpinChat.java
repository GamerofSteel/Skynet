package net.skynet.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;

public final class SpinChat {
   private static final List<SpinChat.Held> HELD = new ArrayList<>();
   private static boolean registered = false;
   private static boolean weHid = false;
   private static long lastSpin = 0L;

   private SpinChat() {
   }

   public static synchronized void init() {
      if (!registered) {
         registered = true;
         ClientReceiveMessageEvents.ALLOW_GAME.register((msg, overlay) -> {
            if (overlay) {
               return true;
            }

            String s = msg.getString().toLowerCase(Locale.ROOT);
            if (s.contains("rng meter") && !s.contains("stored xp")) {
               synchronized (HELD) {
                  HELD.add(new SpinChat.Held(msg, System.currentTimeMillis()));
                  return false;
               }
            } else {
               return true;
            }
         });
      }
   }

   private static boolean spinOpen(Minecraft mc) {
      return mc.gui.screen() instanceof Cinematic;
   }

   public static void tick(Minecraft mc) {
      long now = System.currentTimeMillis();
      boolean open = spinOpen(mc);
      if (open) {
         lastSpin = now;
      }

      Hud hud = mc.gui.hud;
      if (open && !hud.isHidden()) {
         hud.toggle();
         weHid = true;
      } else if (!open && weHid) {
         if (hud.isHidden()) {
            hud.toggle();
         }

         weHid = false;
      }

      if (!open && now - lastSpin >= 500L) {
         synchronized (HELD) {
            HELD.removeIf(h -> {
               if (now - h.at() < 2000L) {
                  return false;
               }

               mc.gui.hud.getChat().addClientSystemMessage(h.msg());
               return true;
            });
         }
      }
   }

   private record Held(Component msg, long at) {
   }
}
