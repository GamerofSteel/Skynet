package net.skynet.compat;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;

/** Werte eines Partikel-Pakets, die Getter heißen je Minecraft-Version anders. */
public record Pkt(ParticleOptions type, double x, double y, double z, float ox, float oy, float oz, float speed, int count) {
   public static Pkt of(ClientboundLevelParticlesPacket p) {
      return new Pkt(p.particle(), p.x(), p.y(), p.z(), p.xDist(), p.yDist(), p.zDist(), p.xMaxSpeed(), p.count());
   }
}
