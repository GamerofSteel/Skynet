package net.skynet.diana;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public final class Pet {
   private static final Pattern SUMMON = Pattern.compile("You summoned your (.+?)!");
   private static final Pattern AUTOPET = Pattern.compile("Autopet equipped your \\[Lvl \\d+\\] (.+?)!");
   private static final Pattern TAB = Pattern.compile("^\\[Lvl \\d+\\] (.+)$");
   public static volatile String current = null;
   private static long warnedAt = 0L;
   private static long tabAt = 0L;

   private Pet() {
   }

   public static void onChat(String raw) {
      String s = Theme.clean(raw);
      Matcher m;
      if ((m = AUTOPET.matcher(s)).find() || (m = SUMMON.matcher(s)).find()) {
         current = m.group(1).replaceAll("✦", "").trim();
      } else if (s.startsWith("You despawned your")) {
         current = "";
      }
   }

   public static boolean griffin() {
      String c = current;
      return c != null && c.contains("Griffin");
   }

   public static void tick(Minecraft mc) {
      if (mc.player != null) {
         long now = System.currentTimeMillis();
         if (now - tabAt > 3000L) {
            tabAt = now;
            readTab(mc);
         }

         if (Config.D.enabled && Config.D.petWarn && current != null && !griffin() && Burrows.holdingSpade()) {
            if ("Hub".equalsIgnoreCase(Island.area()) && Mayor.dianaActive()) {
               if (now - warnedAt >= 30000L) {
                  warnedAt = now;

                  try {
                     mc.gui.hud.setTimes(3, 30, 10);
                     mc.gui
                        .hud
                        .setSubtitle(
                           Component.literal(Theme.tr("§7Aktiv: §f", "§7Active: §f") + (current.isEmpty() ? Theme.tr("kein Pet", "no pet") : current))
                        );
                     mc.gui.hud.setTitle(Component.literal("§c" + Theme.tr("Griffin-Pet!", "Griffin Pet!")));
                  } catch (Exception var4) {
                  }

                  mc.player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 1.0F, 0.8F);
               }
            }
         }
      }
   }

   private static void readTab(Minecraft mc) {
      try {
         if (mc.getConnection() == null) {
            return;
         }

         boolean next = false;
         List<PlayerInfo> tab = new ArrayList<>(mc.getConnection().getListedOnlinePlayers());
         tab.sort(Comparator.comparing(pix -> pix.getProfile().name()));

         for (PlayerInfo pi : tab) {
            if (pi.getTabListDisplayName() != null) {
               String s = Theme.clean(pi.getTabListDisplayName().getString());
               if (next) {
                  Matcher m = TAB.matcher(s);
                  if (m.find()) {
                     current = m.group(1).replaceAll("✦", "").trim();
                  } else if (s.toLowerCase().contains("no pet")) {
                     current = "";
                  }

                  return;
               }

               if (s.equals("Pet:")) {
                  next = true;
               }
            }
         }
      } catch (Exception var7) {
      }
   }
}
