package net.skynet.fishing;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.skynet.common.DropLike;

/**
 * Echtes Gambling für Fishing-Drops: Spin (Karten/Rad/Plinko wie Slayer/Dungeons) über die Drops der Sea Creature,
 * landet auf dem echten Drop – danach startet die 3D-Szene der Kreatur als Reveal.
 */
public class FishSpin extends net.skynet.common.SpinScreen {
   /** Fishing-Drop als Spin-Eintrag. */
   record FishDrop(String name, int rank) implements DropLike {
      @Override
      public String fixedId() {
         return name.toUpperCase(Locale.ROOT).replace("'", "").replaceAll("[^A-Z0-9]+", "_");
      }

      @Override
      public String fallback() {
         return null;
      }

      @Override
      public String coflId() {
         return fixedId();
      }

      @Override
      public List<String> coflIds() {
         return List.of(fixedId());
      }

      @Override
      public int reelWeight() {
         return switch (rank) {
            case 1 -> 40;
            case 2 -> 14;
            case 3 -> 5;
            default -> 2;
         };
      }
   }

   private final SeaCreature creature;
   private final String drop;
   private final String tier;

   static int rankOf(String tier) {
      String t = tier.toUpperCase(Locale.ROOT);
      if (t.contains("RNGESUS") || t.startsWith("INSANE")) {
         return 4;
      }
      if (t.startsWith("CRAZY") || t.startsWith("PET") || t.startsWith("OUTSTANDING")) {
         return 3;
      }
      return t.startsWith("VERY") || t.startsWith("SUPER") ? 2 : 1;
   }

   /** Drop-Tabelle: der echte Drop + Drops der Kreatur + typischer Fishing-Kram. */
   static List<FishDrop> table(SeaCreature c, String drop, int rank) {
      List<FishDrop> t = new ArrayList<>();
      t.add(new FishDrop(drop, rank));
      for (String[] m : FishGamble.itemToCreature()) {
         if (c != null && m[1].equals(c.name())) {
            String n = Character.toUpperCase(m[0].charAt(0)) + m[0].substring(1);
            if (!n.equalsIgnoreCase(drop)) {
               t.add(new FishDrop(titleCase(m[0]), 3));
            }
         }
      }
      for (String f : FishGamble.filler()) {
         t.add(new FishDrop(f, 1));
      }
      t.add(new FishDrop("Enchanted Book", 2));
      t.add(new FishDrop("Lucky Clover Core", 3));
      return t;
   }

   static String titleCase(String s) {
      StringBuilder b = new StringBuilder();
      for (String w : s.split(" ")) {
         if (!w.isEmpty()) {
            b.append(b.length() > 0 ? " " : "").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
         }
      }
      return b.toString();
   }

   public FishSpin(SeaCreature c, String drop, String tier) {
      super(
         "Fishing RNG",
         new net.skynet.common.SpinScreen.Drop(drop, new FishDrop(drop, rankOf(tier)).fixedId(), rankOf(tier), 1, false, null),
         new net.skynet.common.SpinScreen.Kind(
            c != null ? c.name() : "Fishing", c != null ? c.argb() & 0xFFFFFF : 0x3FA9F5, c != null ? c.icon() : "fishing_rod",
            table(c, drop, rankOf(tier))
         ),
         new net.skynet.common.SpinScreen.Settings(
            net.skynet.slayer.Config.D.teaseChance, net.skynet.slayer.Config.D.gambleMode, net.skynet.slayer.Config.D.spinSec,
            net.skynet.slayer.Config.D.autoCloseSec
         ),
         ThreadLocalRandom.current().nextLong()
      );
      this.creature = c;
      this.drop = drop;
      this.tier = tier;
   }

   /** Nach dem Treffer: Fenster zu, 3D-Szene der Kreatur als großer Reveal. */
   @Override
   protected Screen afterWin() {
      Minecraft mc = Minecraft.getInstance();
      mc.execute(() -> {
         if (mc.gui.screen() == this) {
            mc.gui.setScreen(null);
         }
         FishGamble.start(this.creature, this.drop, this.tier);
      });
      return null;
   }

   @Override
   protected boolean mystery() {
      return net.skynet.slayer.Config.D.mystery;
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
      return "SKYNET FISHING";
   }

   @Override
   protected int accent() {
      return this.creature != null ? this.creature.argb() & 0xFFFFFF : 0x3FA9F5;
   }
}
