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

   static {
      SkyItems.loadPrices(); // Preise für die Ränge (aus den SkyNet-Daten sofort, sonst im Hintergrund)
   }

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

   /** 5 = golden (Jade Dye, Divan's Alloy, ab 30M), 4 = RNGesus (Quick Claw, Flawless, ab 3M), darunter nach Chance/Wert. */
   static int rank(String id) {
      if ("DYE_JADE".equals(id) || "DIVAN_ALLOY".equals(id)) {
         return 5;
      }
      return Math.max(chanceRank(NucleusLoot.weightOf(id) / (double)NucleusLoot.TOTAL), valueRank(SkyItems.price(id)));
   }

   /** Wie Slayer: je seltener pro Roll, desto höher (unter 0,05 % = RNGesus). */
   static int chanceRank(double p) {
      return p <= 0.00001 ? 5 : p <= 0.0005 ? 4 : p <= 0.005 ? 3 : p <= 0.025 ? 2 : 1;
   }

   /** Wert hebt den Rang an (ab 3M RNGesus, ab 30M golden). */
   static int valueRank(double coins) {
      return coins >= 30_000_000 ? 5 : coins >= 3_000_000 ? 4 : coins >= 300_000 ? 3 : coins >= 30_000 ? 2 : 1;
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
      return true; // RNGesus- und Golden-Drops immer als „?“ in der Walze (wie Slayer)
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
