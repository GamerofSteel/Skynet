package net.skynet.dungeons;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.skynet.common.DropLike;
import net.skynet.slayer.RevealScreen;

/** Dungeon-Gamble-Spin: gleiche Walze/Mystery wie Slayer (Einstellungen aus dem Slayer-Menü), Reveal-Kino je Floor. */
public class DungeonSpin extends net.skynet.common.SpinScreen {
   private final Gamble.Pending p;
   private final boolean myst;

   public DungeonSpin(Gamble.Pending p) {
      super(
         "Dungeon RNG",
         new net.skynet.common.SpinScreen.Drop(p.name(), p.id(), p.rank(), 1, false, null),
         new net.skynet.common.SpinScreen.Kind(
            Gamble.display(p.floor(), p.master()), Gamble.COLOR[p.floor()], Gamble.ICON[p.floor()], Gamble.table(p.floor(), p.master())
         ),
         new net.skynet.common.SpinScreen.Settings(
            net.skynet.slayer.Config.D.teaseChance,
            net.skynet.slayer.Config.D.gambleMode,
            net.skynet.slayer.Config.D.spinSec,
            net.skynet.slayer.Config.D.autoCloseSec
         ),
         ThreadLocalRandom.current().nextLong()
      );
      this.p = p;
      this.myst = net.skynet.slayer.Config.D.mystery && Config.D.gambleReveal;
   }

   @Override
   protected boolean mystery() {
      return this.myst;
   }

   @Override
   protected boolean revealFollows() {
      return Config.D.gambleReveal && (this.p.rank() >= 4 || this.myst && net.skynet.slayer.Config.D.mysteryWin);
   }

   @Override
   protected boolean mysteryOnlyWin() {
      return net.skynet.slayer.Config.D.mysteryWin;
   }

   @Override
   protected Screen afterWin() {
      return Config.D.gambleReveal && (this.p.rank() >= 4 || this.myst && net.skynet.slayer.Config.D.mysteryWin)
         ? RevealScreen.dungeon(this.p.floor(), this.p.master(), this.p.name(), this.p.id(), this.p.rank(), this.p.value())
         : null;
   }

   @Override
   protected int rankColor(int rank) {
      return net.skynet.slayer.SkyItems.rankColor(rank);
   }

   @Override
   protected String idOf(DropLike d) {
      return d.fixedId();
   }

   @Override
   protected void drawItem(GuiGraphicsExtractor g, String id, String name, int x, int y, int size, int color) {
      net.skynet.slayer.ItemTex.draw(g, id, name, x, y, size, color);
   }

   @Override
   protected void onFinished(String name) {
   }

   @Override
   protected int minRollRank() {
      return 1;
   }

   @Override
   protected String brand() {
      return this.p.master() ? "SKYNET MASTER MODE" : "SKYNET DUNGEONS";
   }

   @Override
   protected int accent() {
      return Gamble.COLOR[this.p.floor()];
   }
}
