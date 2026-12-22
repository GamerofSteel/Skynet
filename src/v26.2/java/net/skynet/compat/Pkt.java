package net.skynet.compat;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;

/** Werte eines Partikel-Pakets, die Getter heißen je Minecraft-Version anders. */
public record Pkt(ParticleOptions type, double x, double y, double z, float ox, float oy, float oz, float speed, int count) {
   public static Pkt of(ClientboundLevelParticlesPacket p) {
      return new Pkt(p.getParticle(), p.getX(), p.getY(), p.getZ(), p.getXDist(), p.getYDist(), p.getZDist(), p.getMaxSpeed(), p.getCount());
   }
}
