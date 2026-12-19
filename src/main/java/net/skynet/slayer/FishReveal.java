package net.skynet.slayer;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Zugang fürs Fishing: zeichnet die 3D-Szenen aus {@link FishStage} im Vollbild. */
public final class FishReveal {
   private static final Map<String, FishReveal> CACHE = new HashMap<>();
   private final FishStage scene;
   private final StageGui gui;

   private FishReveal(String mob) {
      FishStage[] st = new FishStage[1];
      this.gui = new StageGui("fish_" + mob.toLowerCase(java.util.Locale.ROOT).replace(' ', '_'), a -> (st[0] = new FishStage(mob, a)).s);
      this.scene = st[0];
   }

   private static FishReveal of(String mob) {
      if (!FishStage.covers(mob)) {
         return null;
      }
      if (!CACHE.containsKey(mob)) {
         FishReveal r = null;
         try {
            r = new FishReveal(mob);
         } catch (Throwable e) {
            System.err.println("[SkyNet] fishing stage " + mob + ": " + e);
         }
         CACHE.put(mob, r);
      }
      return CACHE.get(mob);
   }

   /** Szene mit den drei Versuchen der Kreatur. false = gibt es nicht, der Aufrufer zeichnet die alte. */
   public static boolean draw(GuiGraphicsExtractor g, String mob, long t, int level, int sw, int sh, double vis) {
      FishReveal r = of(mob);
      if (r == null) {
         return false;
      }
      try {
         r.scene.fade = (float)vis;
         r.scene.build(t, level, sw, sh);
         r.paint(g, sw, sh, vis);
         return true;
      } catch (Throwable e) {
         CACHE.put(mob, null);
         System.err.println("[SkyNet] fishing stage " + mob + ": " + e);
         return false;
      }
   }

   /** Titanoboa: Stärke des Zielfernrohrs (0–1) oder -1, wenn die Szene nicht geht. */
   public static double boa(GuiGraphicsExtractor g, long t, long[] hit, long scopeAt, long lastShot, long missAt, int missPart, int sw, int sh, double vis) {
      FishReveal r = of("Titanoboa");
      if (r == null) {
         return -1.0;
      }
      try {
         r.scene.fade = (float)vis;
         r.scene.buildBoa(t, hit, scopeAt, lastShot, missAt, missPart, sw, sh);
         r.paint(g, sw, sh, vis);
         return r.scene.scope;
      } catch (Throwable e) {
         CACHE.put("Titanoboa", null);
         System.err.println("[SkyNet] fishing stage Titanoboa: " + e);
         return -1.0;
      }
   }

   private void paint(GuiGraphicsExtractor g, int sw, int sh, double vis) {
      int a = (int)(255 * vis) << 24;
      int y = Math.max(0, Math.min(sh, (int)(this.scene.horizon * sh)));
      g.fillGradient(0, 0, sw, y, a | this.scene.sky0, a | this.scene.sky1);
      g.fill(0, y, sw, sh, a | this.scene.fog);
      this.gui.draw(g, true, -5.0F);
      if (this.scene.flash > 0.0F) {
         g.fill(0, 0, sw, sh, (int)(255 * Math.min(1.0, this.scene.flash) * vis) << 24 | this.scene.flashRgb);
      }
   }
}
