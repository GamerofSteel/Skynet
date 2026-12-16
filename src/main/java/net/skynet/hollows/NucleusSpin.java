package net.skynet.hollows;

import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.common.DropLike;

/** Crystal-Nucleus-Gamble: dieselbe Walze wie Slayer/Dungeons (Reel, Wheel, Plinko, Mystery, Tease). */
public class NucleusSpin extends net.skynet.common.SpinScreen {
   static final int ACCENT = 0xFFC77DFF;

   public NucleusSpin(String winnerId) {
      super(
         "Crystal Nucleus",
         new net.skynet.common.SpinScreen.Drop(NucleusLoot.prettyName(winnerId), winnerId, rank(winnerId), 1, false, null),
         new net.skynet.common.SpinScreen.Kind("Crystal Nucleus", ACCENT, "FLAWLESS_AMETHYST_GEM", table()),
         new net.skynet.common.SpinScreen.Settings(
            net.skynet.slayer.Config.D.teaseChance,
            net.skynet.slayer.Config.D.gambleMode,
            net.skynet.slayer.Config.D.spinSec,
            net.skynet.slayer.Config.D.autoCloseSec
         ),
         ThreadLocalRandom.current().nextLong()
      );
   }

   /** 5 = Jade Dye / Divan's Alloy (golden), 4 = Flawless (RNGesus), 3 = Quick Claw / Fine, 2 = selten, 1 = Rest. */
   static int rank(String id) {
      if ("DYE_JADE".equals(id) || "DIVAN_ALLOY".equals(id)) {
         return 5;
      }
      int w = NucleusLoot.weightOf(id);
      return w <= 60 ? 4 : (w <= 820 ? 3 : (w <= 2500 ? 2 : 1));
   }

   static List<Loot> table() {
      List<Loot> l = new ArrayList<>();
      for (Entry<String, Integer> e : NucleusLoot.POOL.entrySet()) {
         l.add(new Loot(NucleusLoot.prettyName(e.getKey()), rank(e.getKey()), e.getKey()));
      }
      l.sort((a, b) -> b.rank() - a.rank());
      return l;
   }

   public record Loot(String name, int rank, String id) implements DropLike {
      @Override
      public String fixedId() {
         return this.id;
      }

      @Override
      public String fallback() {
         return null;
      }

      @Override
      public String coflId() {
         return this.id;
      }

      @Override
      public List<String> coflIds() {
         return List.of(this.id);
      }

      @Override
      public int reelWeight() {
         return switch (this.rank) {
            case 1 -> 400;
            case 2 -> 120;
            case 3 -> 30;
            case 4 -> 6;
            default -> 1;
         };
      }
   }

   @Override
   protected boolean mystery() {
      return net.skynet.slayer.Config.D.mystery;
   }

   @Override
   protected boolean mysteryOnlyWin() {
      return net.skynet.slayer.Config.D.mysteryWin;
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
      WebIcons.draw(g, id, x, y, size, color);
   }

   @Override
   protected void onFinished(String name) {
      Gamble.reveal();
   }

   @Override
   protected int minRollRank() {
      return 1;
   }

   @Override
   protected String brand() {
      return "SKYNET CRYSTAL HOLLOWS";
   }

   @Override
   protected int accent() {
      return ACCENT;
   }
}
