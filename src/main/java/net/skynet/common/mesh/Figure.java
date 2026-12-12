package net.skynet.common.mesh;

/**
 * Spieler-Modell mit 64×64-Skin (Kopf, Körper, Arme, Beine + Überzug), wie Hypixel seine Sea Creatures als
 * Spieler-Mobs zeigt. Maße in Skin-Pixeln (16 = 1 Block), Füße bei y = 0, schaut nach +Z.
 * Winkel in Radiant: Arme/Beine positiv = nach vorne, armOut = seitlich abspreizen.
 */
public final class Figure {
   public double headYaw, headPitch, headRoll;
   public double rArm, lArm, rArmOut, lArmOut, rArmTwist, lArmTwist;
   public double rLeg, lLeg, rLegOut, lLegOut;
   /** Oberkörper nach vorne neigen */
   public double lean;
   /** alte 64×32-Skins: linke Gliedmaßen gespiegelt von rechts, ohne Überzug unten */
   public boolean legacy;
   public boolean overlay = true;
   /** Ohne Beine (schwebende Geister) */
   public boolean noLegs;

   /** Weltpunkt der rechten/linken Hand nach {@link #build} (für Waffen, Angeln). */
   public double[] rHand, lHand, headPos;

   public void build(Mesh m, Tex skin) {
      // Beine
      if (!noLegs) {
         limb(m, skin, -4, 0, 12, rLeg, -rLegOut, 0, 0, 16, 0, 32, false, false);
         limb(m, skin, 0, 0, 12, lLeg, lLegOut, 0, 16, 48, 0, 48, legacy, true);
      }
      m.push();
      // Oberkörper: dreht um die Hüfte
      m.translate(0, 12, 0);
      m.rotX(lean);
      m.translate(0, -12, 0);
      m.box(-4, 12, -2, 8, 12, 4, skin, 16, 16, 8, 12, 4, 0);
      if (overlay && !legacy) {
         m.box(-4, 12, -2, 8, 12, 4, skin, 16, 32, 8, 12, 4, 0.25);
      }
      // Arme: Schulter bei y = 22
      rHand = arm(m, skin, -8, rArm, rArmOut, rArmTwist, 40, 16, 40, 32, false);
      lHand = arm(m, skin, 4, lArm, lArmOut, lArmTwist, 32, 48, 48, 48, legacy);
      // Kopf
      m.push();
      m.translate(0, 24, 0);
      m.rotY(headYaw);
      m.rotX(-headPitch);
      m.rotZ(headRoll);
      m.box(-4, 0, -4, 8, 8, 8, skin, 0, 0, 8, 8, 8, 0);
      if (overlay) {
         m.box(-4, 0, -4, 8, 8, 8, skin, 32, 0, 8, 8, 8, 0.5);
      }
      headPos = m.at(0, 4, 0);
      m.pop();
      m.pop();
   }

   private double[] arm(Mesh m, Tex skin, double x0, double fwd, double out, double twist, int u, int v, int ou, int ov, boolean mirror) {
      m.push();
      double px = x0 + 2;
      m.translate(px, 22, 0);
      m.rotZ(out * (x0 < 0 ? -1 : 1));
      m.rotX(-fwd);
      m.rotY(twist);
      m.translate(-px, -22, 0);
      if (mirror) {
         m.boxMirror(x0, 12, -2, 4, 12, 4, skin, 40, 16, 4, 12, 4, 0);
      } else {
         m.box(x0, 12, -2, 4, 12, 4, skin, u, v, 4, 12, 4, 0);
         if (overlay) {
            m.box(x0, 12, -2, 4, 12, 4, skin, ou, ov, 4, 12, 4, 0.25);
         }
      }
      double[] hand = m.at(px, 11, 0);
      m.pop();
      return hand;
   }

   private void limb(Mesh m, Tex skin, double x0, double y0, double h, double fwd, double out, int dummy, int u, int v, int ou, int ov, boolean mirror, boolean left) {
      m.push();
      double px = x0 + 2;
      m.translate(px, 12, 0);
      m.rotZ(out);
      m.rotX(-fwd);
      m.translate(-px, -12, 0);
      if (mirror) {
         m.boxMirror(x0, y0, -2, 4, h, 4, skin, 0, 16, 4, 12, 4, 0);
      } else {
         m.box(x0, y0, -2, 4, h, 4, skin, u, v, 4, 12, 4, 0);
         if (overlay && !legacy) {
            m.box(x0, y0, -2, 4, h, 4, skin, ou, ov, 4, 12, 4, 0.25);
         }
      }
      m.pop();
   }

   /** Gehen: Arme und Beine schwingen gegengleich. */
   public Figure walk(double phase, double amp) {
      double s = Math.sin(phase) * amp;
      rLeg = s;
      lLeg = -s;
      rArm = -s * 0.8;
      lArm = s * 0.8;
      return this;
   }

   /** Zombie-Haltung: Arme nach vorne. */
   public Figure reach(double a, double sway) {
      rArm = a + sway;
      lArm = a - sway;
      return this;
   }

   /**
    * Figur in Welt-Koordinaten bauen: Füße bei x/y/z, Blickrichtung yaw (Minecraft-Grad: 0 = Süden +Z, 90 = Westen -X),
    * Größe scale (1 = Spielergröße), Kippen pitch/roll (rad) um die Körpermitte.
    */
   public void place(Mesh m, Tex skin, double x, double y, double z, double mcYaw, double scale, double pitch, double roll) {
      m.push();
      m.translate(x, y, z);
      // Minecraft-Yaw: 0 = schaut nach +Z, positiv dreht nach -X
      m.rotY(Math.toRadians(-mcYaw));
      m.scale(scale / 16.0);
      if (pitch != 0 || roll != 0) {
         m.translate(0, 16, 0);
         m.rotX(pitch);
         m.rotZ(roll);
         m.translate(0, -16, 0);
      }
      build(m, skin);
      m.pop();
   }
}
