package net.skynet.slayer;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.skynet.common.DropLike;

public class SpinScreen extends net.skynet.common.SpinScreen {
   private final Drops.Pending p;
   private final boolean myst;
   private final boolean mystWin;

   public SpinScreen(Drops.Pending p) {
      this(p, Drops.parseSync(p.sync()));
   }

   private SpinScreen(Drops.Pending p, long[] s) {
      super(
         "Slayer RNG",
         new net.skynet.common.SpinScreen.Drop(p.name(), p.id(), p.rank(), p.count(), p.first(), p.from()),
         kind(p.type()),
         s == null
            ? new net.skynet.common.SpinScreen.Settings(Config.D.teaseChance, Config.D.gambleMode, Config.D.spinSec, Config.D.autoCloseSec)
            : new net.skynet.common.SpinScreen.Settings((int)s[2], (int)s[1], (int)s[3], Config.D.autoCloseSec),
         s == null ? ThreadLocalRandom.current().nextLong() : s[0]
      );
      this.p = p;
      this.myst = s != null ? s[4] >= 1L : p.from() == null && Config.D.mystery && Config.D.reveal; // immer ?, sonst verrät das Fehlen die Seltenheit
      this.mystWin = s != null ? s[4] == 2L : Config.D.mysteryWin;
      boolean rev;
      if (p.from() == null) {
         rev = Config.D.reveal;
      } else if (s != null && s.length > 5) {
         rev = s[5] == 1L;
      } else {
         rev = this.myst || Config.D.reveal;
      }

      // Landet der Spin auf „?“, kommt immer der große Reveal (sonst verrät das Fehlen die Seltenheit).
      this.revealAfter = rev && (p.rank() >= 4 || this.myst && this.mystWin);
   }

   private final boolean revealAfter;

   @Override
   protected boolean revealFollows() {
      return this.revealAfter;
   }

   @Override
   protected void miniReveal() {
      RevealScreen r = new RevealScreen(this.p.type(), this.p.name(), this.p.id(), this.p.rank());
      if (this.p.from() == null) {
         r.count(this.p.count(), this.p.first());
      }

      Hud.miniReveal = r.asMini(480, 270, this.p.from());
   }

   @Override
   protected boolean mystery() {
      return this.myst;
   }

   @Override
   protected boolean mysteryOnlyWin() {
      return this.mystWin;
   }

   @Override
   protected Screen afterWin() {
      return Config.D.reveal && this.p.from() == null && (this.p.rank() >= 4 || this.myst && this.mystWin)
         ? new RevealScreen(this.p.type(), this.p.name(), this.p.id(), this.p.rank()).count(this.p.count(), this.p.first())
         : null;
   }

   private static net.skynet.common.SpinScreen.Kind kind(SlayerType t) {
      if (t == null) {
         t = SlayerType.REVENANT;
      }

      return new net.skynet.common.SpinScreen.Kind(t.display, t.color, t.iconId, t.allDrops());
   }

   @Override
   protected int rankColor(int rank) {
      return SkyItems.rankColor(rank);
   }

   @Override
   protected String idOf(DropLike d) {
      return SkyItems.idOf((SlayerType.DropInfo)d);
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
      return 1;
   }

   @Override
   protected String brand() {
      return "SKYNET SLAYER";
   }

   @Override
   protected int accent() {
      return -1750963;
   }
}
