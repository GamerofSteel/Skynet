package net.skynet.diana;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.common.DropLike;
import net.skynet.common.SpinScreen.Drop;
import net.skynet.common.SpinScreen.Kind;
import net.skynet.common.SpinScreen.Settings;

public class SpinScreen extends net.skynet.common.SpinScreen {
   public SpinScreen(Drops.Pending p) {
      super(
         "Diana RNG",
         new Drop(p.name(), p.id(), p.rank(), p.count(), p.first(), null),
         kind(p.type()),
         new Settings(Config.D.teaseChance, Config.D.gambleMode, Config.D.spinSec, Config.D.autoCloseSec)
      );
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
      Drops.spinFinished(name);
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
