package net.skynet.diana;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.skynet.common.DropLike;

public enum MythMob {
   MINOS_HUNTER("Minos Hunter", -6642758, "HILT_OF_REVELATIONS", List.of("Minos Hunter"), List.of(d("Hilt of Revelations", 3), shard("Minos Hunter Shard"))),
   SIAMESE_LYNXES("Siamese Lynxes", -2051494, "CROCHET_TIGER_PLUSHIE", List.of("Siamese Lynx"), List.of(d("Crochet Tiger Plushie", 4))),
   STRANDED_NYMPH("Stranded Nymph", -10696449, "WASHED_UP_SOUVENIR", List.of("Stranded Nymph"), List.of(d("Washed-up Souvenir", 3))),
   CRETAN_BULL("Cretan Bull", -3570101, "CRETAN_URN", List.of("Cretan Bull"), List.of(d("Cretan Urn", 3), shard("Cretan Bull Shard"))),
   HARPY("Harpy", -4879361, "ANTIQUE_REMEDIES", List.of("Harpy"), List.of(d("Antique Remedies", 3), shard("Harpy Shard"))),
   GAIA_CONSTRUCT("Gaia Construct", -9449638, "DWARF_TURTLE_SHELMET", List.of("Gaia Construct"), List.of(d("Dwarf Turtle Shelmet", 3))),
   MINOTAUR("Minotaur", -2534577, "DAEDALUS_STICK", List.of("Minotaur"), List.of(d("Daedalus Stick", 4), shard("Minotaur Shard"))),
   MINOS_CHAMPION("Minos Champion", -30165, "MINOS_RELIC", List.of("Minos Champion"), List.of(d("Minos Relic", 4))),
   SPHINX(
      "Sphinx",
      -10390,
      "BRAIN_FOOD",
      List.of("Sphinx"),
      List.of(d("Brain Food", 3), book("Looting VII", 3), d("Enchanted Ancient Claw", 1), shard("Sphinx Shard"))
   ),
   MINOS_INQUISITOR("Minos Inquisitor", -43521, "ENCHANTED_BOOK", List.of("Minos Inquisitor"), List.of(book("Chimera I", 3), d("Enchanted Ancient Claw", 1))),
   MANTICORE("Manticore", -1750963, "MANTI_CORE", List.of("Manticore"), List.of(d("Fateful Stinger", 3), d("Manti-core", 4), d("Enchanted Ancient Claw", 1))),
   KING_MINOS(
      "King Minos",
      -18905,
      "CROWN_OF_GREED",
      List.of("King Minos"),
      List.of(d("Crown of Greed", 3), d("Shimmering Wool", 4), d("Enchanted Ancient Claw", 1), shard("King Minos Shard"))
   ),
   TREASURE(
      "Treasure Burrow",
      -12724596,
      "GRIFFIN_FEATHER",
      List.of(),
      List.of(d("Griffin Feather", 0), d("Mythos Fragment", 1), d("Braided Griffin Feather", 4), golden(d("Myth the Fish", 5)))
   );

   public final String display;
   public final String iconId;
   public final int color;
   public final List<String> tags;
   public final List<MythMob.DropInfo> drops;

   private static MythMob.DropInfo d(String n, int r) {
      return new MythMob.DropInfo(n, r, null, null, null);
   }

   private static MythMob.DropInfo book(String n, int r) {
      return new MythMob.DropInfo(n, r, "ENCHANTED_BOOK", "enchanted_book", null);
   }

   private static MythMob.DropInfo shard(String n) {
      return new MythMob.DropInfo(n, 2, "ATTRIBUTE_SHARD", "prismarine_shard", null);
   }

   private static MythMob.DropInfo golden(MythMob.DropInfo d) {
      return new MythMob.DropInfo(d.name(), 5, d.fixedId(), d.fallback(), d.alias());
   }

   MythMob(String display, int color, String iconId, List<String> tags, List<MythMob.DropInfo> own) {
      this.display = display;
      this.color = color;
      this.iconId = iconId;
      this.tags = tags;
      if (!own.isEmpty() && !tags.isEmpty()) {
         List<MythMob.DropInfo> all = new ArrayList<>(own);
         all.addAll(MythMob.Common.LIST);
         this.drops = List.copyOf(all);
      } else {
         this.drops = own;
      }
   }

   public boolean isMob() {
      return this != TREASURE;
   }

   public boolean elusive() {
      return this == MINOS_INQUISITOR || this == SPHINX || this == MANTICORE || this == KING_MINOS;
   }

   public List<MythMob.DropInfo> allDrops() {
      return this.drops;
   }

   public MythMob.DropInfo findDrop(String chatName) {
      String n = chatName.toLowerCase(Locale.ROOT);
      MythMob.DropInfo best = null;
      int bl = 0;

      for (MythMob.DropInfo di : this.drops) {
         int l = di.matchLen(n);
         if (l > bl) {
            bl = l;
            best = di;
         }
      }

      return best;
   }

   public static MythMob.DropInfo findAny(String chatName) {
      MythMob.DropInfo best = null;
      int bl = 0;
      String n = chatName.toLowerCase(Locale.ROOT);

      for (MythMob t : values()) {
         for (MythMob.DropInfo di : t.drops) {
            int l = di.matchLen(n);
            if (l > bl) {
               bl = l;
               best = di;
            }
         }
      }

      return best;
   }

   public static MythMob ownerOf(MythMob.DropInfo di) {
      for (MythMob t : values()) {
         for (MythMob.DropInfo d : t.drops) {
            if (d.name().equals(di.name())) {
               return t;
            }
         }
      }

      return null;
   }

   public static MythMob.DropInfo info(String name) {
      if (name == null) {
         return null;
      }

      MythMob.DropInfo di = findAny(name);
      return di != null && di.matchLen(name.toLowerCase(Locale.ROOT)) > 0 ? di : null;
   }

   public static MythMob fromTag(String clean) {
      MythMob best = null;
      int bl = 0;

      for (MythMob t : values()) {
         for (String tag : t.tags) {
            if (clean.contains(tag) && tag.length() > bl) {
               bl = tag.length();
               best = t;
            }
         }
      }

      return best;
   }

   private static final class Common {
      static final List<MythMob.DropInfo> LIST = List.of(
         MythMob.d("Ancient Claw", 0), MythMob.d("Enchanted Gold Ingot", 0), MythMob.golden(MythMob.d("Mythological Dye", 5))
      );
   }

   public record DropInfo(String name, int rank, String fixedId, String fallback, String alias) implements DropLike {
      @Override
      public int reelWeight() {
         return switch (this.rank) {
            case 0 -> 140;
            case 1 -> 160;
            case 2 -> 50;
            case 3 -> 12;
            case 4 -> 3;
            default -> 1;
         };
      }

      boolean matches(String lowerChat) {
         return this.matchLen(lowerChat) > 0;
      }

      @Override
      public String coflId() {
         String up = this.name.toUpperCase(Locale.ROOT).replace("'", "");
         if ("ENCHANTED_BOOK".equals(this.fixedId)) {
            return "ENCHANTED_BOOK";
         } else if (this.name.endsWith(" Dye")) {
            return "DYE_" + up.replace(" DYE", "").replaceAll("[^A-Z0-9]+", "_");
         } else {
            return this.name.endsWith(" Shard") ? "SHARD_" + up.replace(" SHARD", "").replaceAll("[^A-Z0-9]+", "_") : SkyItems.idOf(this);
         }
      }

      @Override
      public List<String> coflIds() {
         String c = this.coflId();
         return c == null ? List.of() : List.of(c);
      }

      int matchLen(String lowerChat) {
         int a = lowerChat.contains(this.name.toLowerCase(Locale.ROOT)) ? this.name.length() : 0;
         int b = this.alias != null && lowerChat.contains(this.alias.toLowerCase(Locale.ROOT)) ? this.alias.length() : 0;
         return Math.max(a, b);
      }
   }
}
