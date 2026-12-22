package net.skynet.diana;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.common.DropLike;
import net.skynet.common.SpinScreen.Drop;
import net.skynet.common.SpinScreen.Kind;
import net.skynet.common.SpinScreen.Settings;

public class SpinScreen extends net.skynet.common.SpinScreen {
   private final String from;

   public SpinScreen(Drops.Pending p) {
      this(p, net.skynet.slayer.Drops.parseSync(p.sync()));
   }

   private SpinScreen(Drops.Pending p, long[] s) {
      super(
         "Diana RNG",
         new Drop(p.name(), p.id(), p.rank(), p.count(), p.first(), p.from()),
         kind(p.type()),
         s == null
            ? new Settings(Config.D.teaseChance, Config.D.gambleMode, Config.D.spinSec, Config.D.autoCloseSec)
            : new Settings((int)s[2], (int)s[1], (int)s[3], Config.D.autoCloseSec),
         s == null ? java.util.concurrent.ThreadLocalRandom.current().nextLong() : s[0]
      );
      this.from = p.from();
   }

   private static Kind kind(MythMob t) {
      if (t == null) {
         t = MythMob.MINOS_HUNTER;
      }

      return new Kind(t.display, t.color, t.iconId, t.allDrops());
   }

   @Override
   protected int rankColor(int rank) {
      return SkyItems.rankColor(rank);
   }

   @Override
   protected String idOf(DropLike d) {
      return SkyItems.idOf((MythMob.DropInfo)d);
   }

   @Override
   protected void drawItem(GuiGraphicsExtractor g, String id, String name, int x, int y, int size, int color) {
      ItemTex.draw(g, id, name, x, y, size, color);
   }

   @Override
   protected void onFinished(String name) {
      if (this.from == null) { // der Spin eines Mitspielers gibt eigene Items am Boden nicht frei
         Drops.spinFinished(name);
      }
   }

   @Override
   protected int minRollRank() {
      return 0;
   }

   @Override
   protected String brand() {
      return "SKYNET DIANA";
   }

   @Override
   protected int accent() {
      return -12724596;
   }
}
