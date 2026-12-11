package net.skynet.hollows;

public enum Crystal {
   JADE(
      "Jade",
      -13315175,
      "JADE_CRYSTAL",
      "Mines of Divan",
      "Mithril Deposits",
      "Bring den 4 Keepern ihre Teile (Scavenger-Truhen) → Truhe in der Mitte",
      "Give the 4 Keepers their parts (scavenger chests) → chest in the middle"
   ),
   AMBER(
      "Amber",
      -18905,
      "AMBER_CRYSTAL",
      "Goblin Queen's Den",
      "Goblin Holdout",
      "Goblin Egg zu King Yolkar → in den Goblin Queen's Den → Truhe hinter der Queen",
      "Goblin Egg to King Yolkar → into the Goblin Queen's Den → chest behind the Queen"
   ),
   AMETHYST(
      "Amethyst",
      -5796870,
      "AMETHYST_CRYSTAL",
      "Jungle Temple",
      "Jungle",
      "Jungle Key bei Odawa (Sludge Juice) → Jungle Temple → Parkour & Truhe",
      "Jungle Key from Odawa (Sludge Juice) → Jungle Temple → parkour & chest"
   ),
   SAPPHIRE(
      "Sapphire",
      -10696449,
      "SAPPHIRE_CRYSTAL",
      "Lost Precursor City",
      "Precursor Remnants",
      "Die 6 Roboterteile für Professor Robot sammeln → Belohnung",
      "Collect the 6 robot parts for Professor Robot → reward"
   ),
   TOPAZ(
      "Topaz",
      -10390,
      "TOPAZ_CRYSTAL",
      "Khazad-dûm",
      "Magma Fields",
      "Ganz unten in den Magma Fields Bal besiegen → Drop",
      "Defeat Bal at the bottom of the Magma Fields → drop"
   );

   public final String name;
   public final String icon;
   public final String zone;
   public final String region;
   public final int color;
   private final String howDe;
   private final String howEn;

   Crystal(String name, int color, String icon, String zone, String region, String howDe, String howEn) {
      this.name = name;
      this.color = color;
      this.icon = icon;
      this.zone = zone;
      this.region = region;
      this.howDe = howDe;
      this.howEn = howEn;
   }

   public String how() {
      return Theme.tr(this.howDe, this.howEn);
   }

   public static Crystal byName(String s) {
      for (Crystal c : values()) {
         if (s.contains(c.name)) {
            return c;
         }
      }

      return null;
   }

   public enum State {
      NOT_FOUND,
      FOUND,
      PLACED;
   }
}
