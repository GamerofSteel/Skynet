package net.skynet.dungeons;

import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

public final class Livid {
   private static final BlockPos WOOL_POS = new BlockPos(5, 110, 42);
   private static final Map<String, Object[]> WOOL = Map.of(
      "red_wool",
      new Object[]{"Hockey Livid", -43691},
      "yellow_wool",
      new Object[]{"Arcade Livid", -171},
      "lime_wool",
      new Object[]{"Smile Livid", -11141291},
      "green_wool",
      new Object[]{"Frog Livid", -16733696},
      "blue_wool",
      new Object[]{"Scream Livid", -11184641},
      "magenta_wool",
      new Object[]{"Crossed Livid", -43521},
      "purple_wool",
      new Object[]{"Purple Livid", -5635926},
      "gray_wool",
      new Object[]{"Doctor Livid", -5592406},
      "white_wool",
      new Object[]{"Vendetta Livid", -1}
   );
   private static volatile String name = null;
   private static volatile int color = 0;
   private static volatile Entity target = null;
   private static long blindUntil = 0L;
   private static long bossAt = 0L;
   /** Zeitpunkt von „… but I'll be your undoing.“: erst danach wird die Wolle auf den echten Livid gesetzt, vorher ist sie immer rot. */
   private static volatile long undoingAt = 0L;
   private static String announced = null;

   private Livid() {
   }

   static void reset() {
      name = null;
      color = 0;
      target = null;
      blindUntil = 0L;
      bossAt = 0L;
      undoingAt = 0L;
      announced = null;
   }

   static void onChat(String s) {
      if (s.startsWith("[BOSS] Livid:") && s.contains("be your undoing")) {
         undoingAt = System.currentTimeMillis();
      }
   }

   /** Steht die Wolle fest? Frühestens 4,5 s nach dem letzten Satz und 2 s nach der Blindheit; ohne den Satz (spät dazugekommen) nach 30 s. */
   static boolean ready(long now, long boss, long undoing, long blind) {
      return (undoing != 0L ? now - undoing >= 4500L : now - boss >= 30000L) && (blind == 0L || now - blind >= 2000L);
   }

   static boolean trustRed(long now, long undoing, long blind) {
      return undoing == 0L || blind >= undoing || now - undoing >= 8000L;
   }

   private static boolean active() {
      return Dungeon.inDungeon && Dungeon.inBoss && Dungeon.floorNum() == 5;
   }

   public static void tick(Minecraft mc) {
      if (Config.D.puzzles && active() && mc.player != null && mc.level != null) {
         long now = System.currentTimeMillis();
         if (bossAt == 0L) {
            bossAt = now;
         }

         if (mc.player.hasEffect(MobEffects.BLINDNESS)) {
            blindUntil = now;
         } else if (ready(now, bossAt, undoingAt, blindUntil)) {
            Object[] w = WOOL.get(BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(WOOL_POS).getBlock()).getPath());
            // Rot ist auch die Startfarbe: ohne gesehene Blindheit erst nach 8 s glauben
            if (w != null && ((Integer)w[1] != -43691 || trustRed(now, undoingAt, blindUntil))) {
               name = (String)w[0];
               color = (Integer)w[1];
            }

            if (name != null) {
               Entity best = null;

               for (Entity e : mc.level.entitiesForRendering()) {
                  if (e instanceof Player && e.isAlive() && Theme.clean(e.getName().getString()).equals(name)) {
                     best = e;
                     break;
                  }
               }

               target = best;
               if (best != null && !name.equals(announced)) {
                  announced = name;
                  String cc = chat(color);
                  DungeonsClient.msg(Theme.tr("§fRichtiger Livid: ", "§fCorrect Livid: ") + cc + "§l" + name);
                  DungeonsClient.title(cc + "§l" + name, Theme.tr("§7der richtige Livid", "§7the real Livid"));
               }
            }
         }
      } else {
         if (!Dungeon.inDungeon && (name != null || bossAt != 0L)) {
            reset();
         }
      }
   }

   public static void draw(GuiGraphicsExtractor g, Font f) {
      Entity e = target;
      if (e != null && active() && !e.isRemoved()) {
         int col = color;
         AABB b = e.getBoundingBox().inflate(0.15);

         for (int i = 0; i < 3; i++) {
            double d = i * 0.06;
            Markers.outline(g, b.minX - d, b.minY - d, b.minZ - d, b.maxX + d, b.maxY + d, b.maxZ + d, Theme.alpha(col, 255 - i * 64));
         }

         Markers.beamTo(g, e.getX(), b.maxY, e.getZ(), col);
         Markers.tracerTo(g, e.getX(), e.getY() + 1.0, e.getZ(), col);
         Markers.label(g, f, e.getX(), b.maxY + 0.9, e.getZ(), chat(col) + "§l✔ " + name, col);
      }
   }

   private static String chat(int col) {
      return switch (col) {
         case -16733696 -> "§2";
         case -11184641 -> "§9";
         case -11141291 -> "§a";
         case -5635926 -> "§5";
         case -5592406 -> "§7";
         case -43691 -> "§c";
         case -43521 -> "§d";
         case -171 -> "§e";
         default -> "§f";
      };
   }
}
