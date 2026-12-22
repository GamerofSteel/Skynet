package net.skynet.hollows;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.skynet.compat.Pkt;
import net.skynet.qol.Gui;
import org.slf4j.LoggerFactory;

/** Wishing Compass: zweimal an verschiedenen Stellen benutzen, der Schnittpunkt der Partikelspuren ist das Ziel. */
public final class Compass {
   private static final double STEP = 1.2;
   private static final double MIN_MOVE = 8.0;
   private static final long QUIET_MS = 400L;
   private static final long TIMEOUT_MS = 5000L;
   private static final List<CompassMath.Line> LINES = new ArrayList<>();
   private static final List<double[]> TRACE = new ArrayList<>();
   private static String target = "";
   private static String lobby = "";
   private static long usedAt;
   private static long lastPoint;
   private static Vec3 from = Vec3.ZERO;
   private static Vec3 lastFrom;
   private static boolean tracing;

   private Compass() {
   }

   static void register() {
      UseItemCallback.EVENT.register((player, level, hand) -> use(player, player.getItemInHand(hand)));
      UseBlockCallback.EVENT.register((player, level, hand, hit) -> use(player, player.getItemInHand(hand)));
   }

   private static InteractionResult use(Player player, ItemStack st) {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (!Config.D.compass || !Hollows.inHollows || player != mc.player || !"WISHING_COMPASS".equals(Gui.sbId(st))) {
            return InteractionResult.PASS;
         }
         return begin(mc);
      } catch (Exception e) {
         LoggerFactory.getLogger("SkyNet Hollows").warn("Wishing Compass", e);
         return InteractionResult.PASS;
      }
   }

   private static InteractionResult begin(Minecraft mc) {
      long now = System.currentTimeMillis();
      if (tracing) { // Rechtsklick auf einen Block meldet sich zweimal
         return now - usedAt < 300L ? InteractionResult.PASS : InteractionResult.FAIL;
      }
      Vec3 at = mc.player.getEyePosition();
      String zone = CompassMath.zone(at.x, at.y, at.z);
      if (zone.isEmpty()) {
         say("§cDer Wishing Compass bringt im Crystal Nucleus nichts. Geh erst in ein Gebiet.", "§cThe Wishing Compass doesn't help in the Crystal Nucleus. Go to an area first.");
         return InteractionResult.FAIL;
      }
      String t = CompassMath.target(zone, hasKey(mc), scent(mc));
      if (!t.equals(target) || !Hollows.lobby.equals(lobby)) {
         LINES.clear();
         lastFrom = null;
         target = t;
         lobby = Hollows.lobby;
      }
      if (lastFrom != null && lastFrom.distanceTo(at) < MIN_MOVE) {
         say("§eGeh mindestens 8 Blöcke zur Seite und benutz ihn dann nochmal.", "§eMove at least 8 blocks to the side, then use it again.");
         return InteractionResult.FAIL;
      }
      TRACE.clear();
      tracing = true;
      usedAt = now;
      lastPoint = now;
      from = at;
      return InteractionResult.PASS;
   }

   public static void onParticle(ClientboundLevelParticlesPacket packet) {
      if (!tracing) {
         return;
      }
      Pkt p = Pkt.of(packet);
      if (p.type().getType() != ParticleTypes.HAPPY_VILLAGER) {
         return;
      }
      double[] q = {p.x(), p.y(), p.z()};
      double[] prev = TRACE.isEmpty() ? new double[]{from.x, from.y, from.z} : TRACE.get(TRACE.size() - 1);
      double d = CompassMath.len(CompassMath.sub(q, prev));
      if (d <= (TRACE.isEmpty() ? 3.0 : STEP) && d > 1e-4 && TRACE.size() < 200) {
         TRACE.add(q);
         lastPoint = System.currentTimeMillis();
      }
   }

   static void onChat(String plain) {
      if (tracing && plain.equals("The Wishing Compass can't seem to locate anything!")) {
         tracing = false;
      }
   }

   static void tick() {
      long now = System.currentTimeMillis();
      if (!tracing || !(TRACE.size() >= 6 && now - lastPoint > QUIET_MS || now - usedAt > TIMEOUT_MS)) {
         return;
      }
      tracing = false;
      CompassMath.Line l = CompassMath.fit(TRACE);
      LoggerFactory.getLogger("SkyNet Hollows").info("Wishing Compass: {} points, target {}, line {}", TRACE.size(), target,
         l == null ? "none" : String.format(Locale.ROOT, "%.2f %.2f %.2f -> %.4f %.4f %.4f, spread %.3f", l.p()[0], l.p()[1], l.p()[2], l.d()[0], l.d()[1], l.d()[2], l.spread()));
      if (l == null) {
         say("§cPartikel des Wishing Compass nicht erkannt, versuch es nochmal.", "§cCouldn't read the Wishing Compass particles, try again.");
         return;
      }
      LINES.add(l);
      lastFrom = from;
      if (LINES.size() < 2) {
         say("§aRichtung gemerkt. Geh mindestens 8 Blöcke zur Seite und benutz ihn nochmal.", "§aDirection saved. Move at least 8 blocks to the side and use it again.");
         return;
      }
      CompassMath.Fix f = CompassMath.cross(LINES);
      if (f == null || f.gap() > 5.0) {
         // unklar, ob beide dasselbe Ziel meinten: mit der neuesten Spur weitermachen
         LINES.clear();
         LINES.add(l);
         say("§eDie Spuren schneiden sich nicht sauber. Geh weiter zur Seite und benutz ihn nochmal.", "§eThe trails don't cross cleanly. Move further to the side and use it again.");
         return;
      }
      int x = (int)Math.floor(f.pos()[0]), y = (int)Math.floor(f.pos()[1]), z = (int)Math.floor(f.pos()[2]);
      if (x < Hollows.MIN || x > Hollows.MAX || z < Hollows.MIN || z > Hollows.MAX || y < 20 || y > 200 || !Hollows.compass(target, x, y, z, Math.max(1, (int)Math.ceil(f.error())))) {
         LINES.clear();
         lastFrom = null;
         say("§cDas Ergebnis liegt außerhalb des Gebiets, bitte nochmal von vorn.", "§cThe result is outside of the area, please start over.");
      }
   }

   private static boolean hasKey(Minecraft mc) {
      for (ItemStack s : mc.player.getInventory().getNonEquipmentItems()) {
         if ("JUNGLE_KEY".equals(Gui.sbId(s))) {
            return true;
         }
      }
      return false;
   }

   private static boolean scent(Minecraft mc) {
      if (mc.getConnection() != null) {
         for (PlayerInfo pi : mc.getConnection().getListedOnlinePlayers()) {
            if (pi.getTabListDisplayName() != null && pi.getTabListDisplayName().getString().contains("King's Scent")) {
               return true;
            }
         }
      }
      return false;
   }

   private static void say(String de, String en) {
      HollowsClient.msg(Theme.tr(de, en));
   }
}
