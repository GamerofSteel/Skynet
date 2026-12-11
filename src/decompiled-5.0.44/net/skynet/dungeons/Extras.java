package net.skynet.dungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class Extras {
   private static volatile BlockPos clickPos = null;
   private static volatile long clickAt = 0L;
   private static volatile List<Extras.Key> keys = new ArrayList<>();
   private static volatile List<Entity> starred = new ArrayList<>();
   static final int[] STAR_COLS = new int[]{-2080517, -50373, -11717, -12845206, -14494746, -1};
   static final String[] STAR_NAMES = new String[]{"Pink", "Rot", "Gelb", "Grün", "Cyan", "Weiß"};
   private static long bonzoEnd;
   private static long spiritEnd;
   private static long phoenixEnd;

   private Extras() {
   }

   static void onUse(BlockPos pos) {
      if (Config.D.secretClicked) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null && mc.player != null) {
            BlockState st = mc.level.getBlockState(pos);
            if (st.getBlock() instanceof ChestBlock
               || st.getBlock() instanceof LeverBlock
               || st.getBlock() instanceof SkullBlock
               || st.getBlock() instanceof WallSkullBlock) {
               if (!pos.equals(clickPos) || System.currentTimeMillis() - clickAt >= 1500L) {
                  clickPos = pos.immutable();
                  clickAt = System.currentTimeMillis();
                  mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.8F, 1.8F);
               }
            }
         }
      }
   }

   static void tick(Minecraft mc) {
      if ((Config.D.keyHighlight || Config.D.starredMobs) && mc.level != null && mc.player != null && !Dungeon.inBoss) {
         List<Extras.Key> out = new ArrayList<>();
         List<Entity> tags = new ArrayList<>();
         List<Entity> direct = new ArrayList<>();

         for (Entity e : mc.level.entitiesForRendering()) {
            if (Config.D.starredMobs
               && e instanceof Player
               && e != mc.player
               && e.isAlive()
               && e.getName().getString().contains("Shadow Assassin")
               && e.distanceToSqr(mc.player) < 2304.0) {
               direct.add(e);
            } else if (e instanceof ArmorStand && e.hasCustomName() && e.getCustomName() != null) {
               String n = Theme.clean(e.getCustomName().getString());
               boolean w = n.contains("Wither Key");
               boolean b = n.contains("Blood Key");
               if ((w || b) && Config.D.keyHighlight) {
                  out.add(new Extras.Key(e.getX(), e.getY(), e.getZ(), b));
               }

               if (Config.D.starredMobs && e.getCustomName().getString().contains("✯") && e.distanceToSqr(mc.player) < 2304.0) {
                  tags.add(e);
               }
            }
         }

         keys = out;
         List<Entity> st = new ArrayList<>(direct);

         for (Entity t : tags) {
            Entity best = null;
            double bd = 9.0;

            for (Entity e : mc.level.getEntities(t, t.getBoundingBox().inflate(1.0, 3.0, 1.0))) {
               if (e instanceof LivingEntity && !(e instanceof ArmorStand) && e != mc.player && e.isAlive()) {
                  double d = Math.pow(e.getX() - t.getX(), 2.0) + Math.pow(e.getZ() - t.getZ(), 2.0) + Math.pow(t.getY() - e.getY() - 2.0, 2.0) * 0.3;
                  if (e.getY() <= t.getY() + 0.5 && d < bd) {
                     bd = d;
                     best = e;
                  }
               }
            }

            if (best != null) {
               st.add(best);
            }
         }

         st.sort((a, b) -> Double.compare(a.distanceToSqr(mc.player), b.distanceToSqr(mc.player)));
         starred = st.size() > 12 ? new ArrayList<>(st.subList(0, 12)) : st;
      } else {
         keys = new ArrayList<>();
         starred = new ArrayList<>();
      }
   }

   static void onChat(String s) {
      long now = System.currentTimeMillis();
      if (s.contains("Bonzo's Mask saved your life")) {
         bonzoEnd = now + (s.contains("⚚") ? 180000 : 360000);
      } else if (s.contains("Spirit Mask saved your life")) {
         spiritEnd = now + 30000L;
      } else if (s.contains("Phoenix Pet saved you")) {
         phoenixEnd = now + 60000L;
      }

      if (Config.D.bloodDoneAlert && s.startsWith("[BOSS] The Watcher:") && s.contains("You have proven yourself")) {
         DungeonsClient.title("§c§lBLOOD " + Theme.tr("FERTIG", "DONE"), Theme.tr("§7Watcher besiegt – ab zum Boss", "§7Watcher cleared – go to the boss"));
      }
   }

   static void draw(GuiGraphicsExtractor g, Font f) {
      long now = System.currentTimeMillis();
      BlockPos p = clickPos;
      if (p != null && now - clickAt < 1200L) {
         int a = (int)(255.0 * (1.0 - (now - clickAt) / 1200.0));
         Markers.outline(
            g, p.getX() - 0.03, p.getY() - 0.03, p.getZ() - 0.03, p.getX() + 1.03, p.getY() + 1.03, p.getZ() + 1.03, Theme.alpha(5635959, Math.max(32, a))
         );
         if (now - clickAt < 700L) {
            Markers.label(g, f, p.getX() + 0.5, p.getY() + 1.3, p.getZ() + 0.5, "§a§l✔ Secret", 5635959);
         }
      }

      if (Config.D.starredMobs && !Dungeon.inBoss) {
         int col = STAR_COLS[Math.max(0, Math.min(STAR_COLS.length - 1, Config.D.starColor))];

         for (Entity e : starred) {
            if (e.isAlive() && !e.isRemoved()) {
               AABB b = e.getBoundingBox().inflate(0.08);
               if (Config.D.starFill) {
                  Markers.fillBox(g, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, col);
               } else {
                  Markers.outline(g, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, col);
               }
            }
         }
      }

      for (Extras.Key k : keys) {
         int col = k.blood() ? -1750963 : 6022010;
         Markers.outline(g, k.x() - 0.4, k.y() - 0.6, k.z() - 0.4, k.x() + 0.4, k.y() + 0.2, k.z() + 0.4, col);
         Markers.beamTo(g, k.x(), k.y(), k.z(), col);
         Markers.label(g, f, k.x(), k.y() + 0.8, k.z(), k.blood() ? "§c§lBLOOD KEY" : "§a§lWITHER KEY", col);
      }
   }

   static void hud(GuiGraphicsExtractor g) {
      if (Config.D.maskTimers && Dungeon.inDungeon) {
         Minecraft mc = Minecraft.getInstance();
         long now = System.currentTimeMillis();
         StringBuilder sb = new StringBuilder();
         add(sb, "§6Bonzo", bonzoEnd - now);
         add(sb, "§fSpirit", spiritEnd - now);
         add(sb, "§cPhoenix", phoenixEnd - now);
         if (!sb.isEmpty()) {
            String s = sb.toString();
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();
            g.text(mc.font, s, (w - mc.font.width(s)) / 2, h / 2 + 14, -1, true);
         }
      }
   }

   private static void add(StringBuilder sb, String name, long left) {
      if (left > 0L) {
         if (!sb.isEmpty()) {
            sb.append(" §8· ");
         }

         sb.append(name).append(" §7").append(String.format(Locale.ROOT, "%d:%02d", left / 60000L, left / 1000L % 60L));
      }
   }

   static void reset() {
      keys = new ArrayList<>();
      starred = new ArrayList<>();
      clickPos = null;
   }

   private record Key(double x, double y, double z, boolean blood) {
   }
}
