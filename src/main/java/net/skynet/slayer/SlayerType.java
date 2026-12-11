package net.skynet.slayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.skynet.common.DropLike;

public enum SlayerType {
   REVENANT(
      "Revenant Horror",
      "Zombie",
      -12723068,
      "REVENANT_FLESH",
      List.of("Revenant Horror", "Atoned Horror"),
      List.of("Revenant Sycophant", "Revenant Champion", "Deformed Revenant", "Atoned Champion", "Atoned Revenant"),
      List.of(
         d("Revenant Flesh", 0),
         d("Foul Flesh", 1),
         rune("Pestilence Rune", 3),
         d("Undead Catalyst", 1),
         x("Revenant Shard", 2, "SHARD_REVENANT", "prismarine_shard", null),
         book("Smite VI", 3),
         d("Beheaded Horror", 3),
         d("Revenant Catalyst", 3),
         d("Revenant Viscera", 2),
         rune("Snake Rune", 3),
         d("Festering Maggot", 3),
         d("Scythe Blade", 4),
         d("Severed Hand", 4),
         x("Shredded Sinew", 4, "SHARD_OF_THE_SHREDDED", null, "Shard of the Shredded"),
         d("Warden Heart", 5),
         paragon(),
         golden(dye("Matcha Dye", "lime_dye"))
      )
   ),
   TARANTULA(
      "Tarantula Broodfather",
      "Spider",
      -5031366,
      "TARANTULA_WEB",
      List.of("Tarantula Broodfather", "Conjoined Brood"),
      List.of("Tarantula Vermin", "Tarantula Beast", "Mutant Tarantula", "Primordial Jockey", "Primordial Viscount"),
      List.of(
         d("Tarantula Web", 0),
         d("Toxic Arrow Poison", 2),
         d("Tarantula Silk", 2),
         d("Spider Catalyst", 2),
         d("Tarantula Catalyst", 3),
         book("Bane of Arthropods VI", 2),
         rune("Bite Rune", 3),
         rune("Darkness Within Rune", 2),
         d("Fly Swatter", 3),
         d("Tarantula Talisman", 3),
         d("Primordial Shard", 3),
         d("Vial of Venom", 3),
         d("Digested Mosquito", 4),
         d("Shriveled Wasp", 4),
         d("Ensnared Snail", 3),
         golden(d("Primordial Eye", 4)),
         paragon(),
         golden(dye("Brick Red Dye", "red_dye"))
      )
   ),
   SVEN(
      "Sven Packmaster",
      "Wolf",
      -2500135,
      "WOLF_TOOTH",
      List.of("Sven Packmaster", "Packmaster Soul"),
      List.of("Pack Enforcer", "Sven Follower", "Sven Alpha", "Primal Soul", "Follower Soul"),
      List.of(
         d("Wolf Tooth", 0),
         d("Hamster Wheel", 1),
         d("Golden Tooth", 1),
         d("Furball", 1),
         rune("Spirit Rune", 2),
         book("Critical VI", 2),
         book("Butcher VI", 2),
         d("Packmaster Shard", 3),
         d("Red Claw Egg", 3),
         x("Grizzly Salmon", 3, "GRIZZLY_BAIT", null, "Grizzly Bait"),
         rune("Couture Rune", 3),
         d("Slayen't Ring", 4),
         d("Bowl of Fresh Air", 3),
         d("Ever Regenerating Heart", 4),
         d("Nature Spirit", 3),
         d("Pointy Eye", 4),
         d("Overflux Capacitor", 3),
         golden(d("Soul of the Omega", 4)),
         golden(d("Plasma Nucleus", 4)),
         paragon(),
         golden(dye("Celeste Dye", "light_blue_dye"))
      )
   ),
   VOIDGLOOM(
      "Voidgloom Seraph",
      "Enderman",
      -3642369,
      "NULL_SPHERE",
      List.of("Voidgloom Seraph"),
      List.of("Voidling Devotee", "Voidling Radical", "Voidcrazed Maniac"),
      List.of(
         d("Null Sphere", 0),
         d("Twilight Arrow Poison", 1),
         rune("Endersnake Rune", 1),
         d("Summoning Eye", 2),
         book("Mana Steal I", 2),
         d("Transmission Tuner", 2),
         d("Null Atom", 2),
         d("Hazmat Enderman", 2),
         d("Pocket Espresso Machine", 3),
         book("Smarty Pants I", 3),
         rune("End Rune", 3),
         d("Handy Blood Chalice", 3),
         d("Sinful Dice", 3),
         d("Etherwarp Merger", 3),
         x("Exceedingly Rare Ender Artifact Upgrade", 4, "EXCEEDINGLY_RARE_ENDER_ARTIFACT_UPGRADER", null, "Exceedingly Rare Ender Artifact Upgrader"),
         golden(d("Judgement Core", 4)),
         golden(d("End Stone Idol", 4)),
         rune("Enchant Rune", 4),
         x("Void Conqueror Enderman Skin", 4, null, "ender_pearl", null),
         paragon(),
         golden(dye("Byzantium Dye", "purple_dye"))
      )
   ),
   INFERNO(
      "Inferno Demonlord",
      "Blaze",
      -30165,
      "DERELICT_ASHE",
      List.of("Inferno Demonlord", "Quazii", "Typhoeus"),
      List.of("Flare Demon", "Kindleheart Demon", "Burningsoul Demon"),
      List.of(
         d("Derelict Ashe", 0),
         x("Wisp's Ice-Flavored Water", 1, null, "splash_potion", null),
         d("Bundle of Magma Arrows", 1),
         d("Mana Disintegrator", 1),
         d("Enchanted Blaze Powder", 1),
         rune("Lavatears Rune", 2),
         d("Inferno Demonlord Shard", 2),
         book("Smoldering VI", 2),
         x("Fine Opal Gemstone", 2, "FINE_OPAL_GEM", null, null),
         d("Scorched Books", 2),
         d("Kelvin Inverter", 2),
         d("Blaze Rod Distillate", 2),
         d("Glowstone Distillate", 2),
         d("Magma Cream Distillate", 2),
         d("Nether Wart Distillate", 2),
         d("Gabagool Distillate", 2),
         d("Archfiend Dice", 2),
         book("Fire Aspect III", 3),
         rune("Fiery Burst Rune", 3),
         d("Scorched Power Crystal", 3),
         book("Duplex I", 3),
         d("High Class Archfiend Dice", 4),
         d("Wilson's Engineering Plans", 4),
         d("Subzero Inverter", 4),
         paragon(),
         dye("Flame Dye", "orange_dye")
      )
   ),
   RIFTSTALKER(
      "Riftstalker Bloodfiend",
      "Vampire",
      -2084533,
      "REDSTONE",
      List.of("Bloodfiend"),
      List.of(),
      List.of(
         x("Coven Seal", 0, null, "name_tag", "Covenant Seal"),
         rune("Soultwist Rune", 2),
         d("Bubba Blister", 2),
         x("Quantum III", 2, "ENCHANTED_BOOK", "enchanted_book", "Quantum"),
         d("Fang-tastic Chocolate Chip", 2),
         d("Guardian Lucky Block", 2),
         d("McGrubber's Burger", 3),
         d("Unfanged Vampire Part", 3),
         x("The One IV", 4, "ENCHANTED_BOOK", "enchanted_book", "The One"),
         dye("Sangria Dye", "red_dye")
      )
   );

   public final String display;
   public final String mob;
   public final String iconId;
   public final int color;
   public final List<String> bosses;
   public final List<String> minibosses;
   public final List<SlayerType.DropInfo> drops;

   private static SlayerType.DropInfo d(String n, int r) {
      return new SlayerType.DropInfo(n, r, null, null, null);
   }

   private static SlayerType.DropInfo golden(SlayerType.DropInfo d) {
      return new SlayerType.DropInfo(d.name(), 5, d.fixedId(), d.fallback(), d.alias());
   }

   private static SlayerType.DropInfo paragon() {
      return new SlayerType.DropInfo("Paragon Shard", 3, "ATTRIBUTE_SHARD", "prismarine_shard", null);
   }

   private static SlayerType.DropInfo x(String n, int r, String id, String fb, String alias) {
      return new SlayerType.DropInfo(n, r, id, fb, alias);
   }

   private static SlayerType.DropInfo book(String n, int r) {
      return new SlayerType.DropInfo(n, r, "ENCHANTED_BOOK", "enchanted_book", null);
   }

   private static SlayerType.DropInfo rune(String n, int r) {
      return new SlayerType.DropInfo(n, r, "RUNE", "player_head", null);
   }

   private static SlayerType.DropInfo dye(String n, String fb) {
      return new SlayerType.DropInfo(n, 4, null, fb, null);
   }

   SlayerType(String display, String mob, int color, String iconId, List<String> bosses, List<String> minibosses, List<SlayerType.DropInfo> drops) {
      this.display = display;
      this.mob = mob;
      this.color = color;
      this.iconId = iconId;
      this.bosses = bosses;
      this.minibosses = minibosses;
      this.drops = drops;
   }

   public List<SlayerType.DropInfo> allDrops() {
      return this.drops;
   }

   public SlayerType.DropInfo learn(String name, int rank) {
      List<Config.Learned> l = Config.D.learned.computeIfAbsent(this.name(), k -> new ArrayList<>());

      for (Config.Learned c : l) {
         if (c.name.equalsIgnoreCase(name)) {
            c.rank = Math.max(c.rank, rank);
            return new SlayerType.DropInfo(c.name, c.rank, null, null, null);
         }
      }

      l.add(new Config.Learned(name, rank));
      Config.save();
      return new SlayerType.DropInfo(name, rank, null, null, null);
   }

   public long[] levels() {
      return switch (this) {
         case REVENANT -> new long[]{5L, 15L, 200L, 1000L, 5000L, 20000L, 100000L, 400000L, 1000000L};
         case TARANTULA -> new long[]{5L, 25L, 200L, 1000L, 5000L, 20000L, 100000L, 400000L, 1000000L};
         case RIFTSTALKER -> new long[]{20L, 75L, 240L, 840L, 2400L};
         default -> new long[]{10L, 30L, 250L, 1500L, 5000L, 20000L, 100000L, 400000L, 1000000L};
      };
   }

   public long killXp(int tier) {
      long[] x = this == RIFTSTALKER ? new long[]{10L, 25L, 60L, 120L, 150L} : new long[]{5L, 25L, 100L, 500L, 1500L};
      return tier >= 1 && tier <= x.length ? x[tier - 1] : 0L;
   }

   public long questCost(int tier) {
      long[] c = switch (this) {
         case REVENANT, TARANTULA, SVEN, VOIDGLOOM -> new long[]{2000L, 7500L, 20000L, 50000L, 100000L};
         case INFERNO -> new long[]{10000L, 25000L, 60000L, 150000L, 150000L};
         case RIFTSTALKER -> new long[]{0L, 0L, 0L, 0L, 0L};
      };
      return tier >= 1 && tier <= c.length ? c[tier - 1] : 0L;
   }

   public long spawnXp(int tier) {
      long[] x = switch (this) {
         case REVENANT -> new long[]{100L, 1000L, 2500L, 5000L, 10000L};
         case TARANTULA -> new long[]{250L, 650L, 1500L, 3000L, 10000L};
         case SVEN -> new long[]{250L, 650L, 1500L, 3000L, 3000L};
         case VOIDGLOOM -> new long[]{2750L, 6600L, 11000L, 22000L, 22000L};
         case INFERNO -> new long[]{6000L, 10000L, 14000L, 28000L, 28000L};
         case RIFTSTALKER -> new long[]{360L, 450L, 600L, 750L, 900L};
      };
      return tier >= 1 && tier <= x.length ? x[tier - 1] : 0L;
   }

   public static SlayerType fromChatName(String mob) {
      for (SlayerType t : values()) {
         if (t.mob.equalsIgnoreCase(mob)) {
            return t;
         }
      }

      return null;
   }

   public static SlayerType fromQuestLine(String line) {
      for (SlayerType t : values()) {
         for (String b : t.bosses) {
            if (line.contains(b)) {
               return t;
            }
         }
      }

      return line.contains("Riftstalker") ? RIFTSTALKER : null;
   }

   public static int tierOf(String line) {
      String[] p = line.trim().split(" ");

      return switch (p[p.length - 1]) {
         case "I" -> 1;
         case "II" -> 2;
         case "III" -> 3;
         case "IV" -> 4;
         case "V" -> 5;
         default -> 0;
      };
   }

   public SlayerType.DropInfo findDrop(String chatName) {
      String n = chatName.toLowerCase(Locale.ROOT);
      SlayerType.DropInfo best = null;
      int bl = 0;

      for (SlayerType.DropInfo di : this.allDrops()) {
         int l = di.matchLen(n);
         if (l > bl) {
            bl = l;
            best = di;
         }
      }

      return best;
   }

   public static SlayerType.DropInfo findAny(String chatName) {
      SlayerType.DropInfo best = null;
      int bl = 0;
      String n = chatName.toLowerCase(Locale.ROOT);

      for (SlayerType t : values()) {
         for (SlayerType.DropInfo di : t.allDrops()) {
            int l = di.matchLen(n);
            if (l > bl) {
               bl = l;
               best = di;
            }
         }
      }

      return best;
   }

   public static SlayerType ownerOf(SlayerType.DropInfo di) {
      for (SlayerType t : values()) {
         for (SlayerType.DropInfo d : t.allDrops()) {
            if (d.name().equals(di.name())) {
               return t;
            }
         }
      }

      return null;
   }

   public static SlayerType.DropInfo info(String name) {
      SlayerType.DropInfo di = findAny(name);
      return di != null && di.matchLen(name.toLowerCase(Locale.ROOT)) > 0 ? di : null;
   }

   public record DropInfo(String name, int rank, String fixedId, String fallback, String alias) implements DropLike {
      public static final String PARAGON_WIKI = "https://hypixelskyblock.minecraft.wiki/images/Paragon_Shard.png";
      private static final Set<String> WIKI_FIRST = Set.of("End Rune", "Inferno Demonlord Shard", "Packmaster Shard");
      public static final String PRIMORDIAL_WIKI = "https://hypixelskyblock.minecraft.wiki/images/Primordial_Shard.png";

      @Override
      public int reelWeight() {
         return switch (this.rank) {
            case 0 -> 400;
            case 1 -> 160;
            case 2 -> 50;
            case 3 -> 12;
            case 4 -> 3;
            default -> 1;
         };
      }

      boolean matches(String lowerChat) {
         return lowerChat.contains(this.name.toLowerCase(Locale.ROOT)) || this.alias != null && lowerChat.contains(this.alias.toLowerCase(Locale.ROOT));
      }

      @Override
      public String coflId() {
         String up = this.name.toUpperCase(Locale.ROOT).replace("'", "");
         if ("RUNE".equals(this.fixedId)) {
            if (this.name.startsWith("Pestilence")) {
               return "RUNE_ZOMBIE_SLAYER";
            } else {
               return this.name.equals("End Rune") ? "RUNE" : "RUNE_" + up.replace(" RUNE", "").replaceAll("[^A-Z0-9]+", "_");
            }
         } else if ("ENCHANTED_BOOK".equals(this.fixedId)) {
            return "ENCHANTED_BOOK";
         } else if (this.name.endsWith(" Dye")) {
            return "DYE_" + up.replace(" DYE", "").replaceAll("[^A-Z0-9]+", "_");
         } else if (this.name.equals("Void Conqueror Enderman Skin")) {
            return "PET_SKIN_ENDERMAN_SLAYER";
         } else {
            return this.fallback != null && this.fixedId == null ? null : SkyItems.idOf(this);
         }
      }

      public static String wikiUrl(String name) {
         return "https://hypixelskyblock.minecraft.wiki/images/" + name.replace(' ', '_').replace("'", "%27") + ".png";
      }

      @Override
      public List<String> coflIds() {
         if (this.name.equals("Paragon Shard")) {
            return List.of("https://hypixelskyblock.minecraft.wiki/images/Paragon_Shard.png", "SHARD_PARAGON");
         }

         if (this.name.equals("Primordial Shard")) {
            return List.of("https://hypixelskyblock.minecraft.wiki/images/Primordial_Shard.png", "SHARD_PRIMORDIAL");
         }

         List<String> l = new ArrayList<>();
         // Dyes: Wiki-Bild zuerst. Der im Inventar gespeicherte Look (Kopf/Hypixel-Modell) sieht ohne Hypixel-Ressourcenpaket falsch aus.
         if (WIKI_FIRST.contains(this.name) || this.name.endsWith(" Dye")) {
            l.add(wikiUrl(this.name));
         }

         String c = this.coflId();
         if (c != null) {
            l.add(c);
         }

         if (!l.contains(wikiUrl(this.name))) {
            l.add(wikiUrl(this.name));
         }
         // manche Wiki-Bilder gibt es nur als (animiertes) GIF, z. B. Ever Regenerating Heart
         l.add(wikiUrl(this.name).replaceAll("\\.png$", ".gif"));

         return l;
      }

      int matchLen(String lowerChat) {
         int a = lowerChat.contains(this.name.toLowerCase(Locale.ROOT)) ? this.name.length() : 0;
         int b = this.alias != null && lowerChat.contains(this.alias.toLowerCase(Locale.ROOT)) ? this.alias.length() : 0;
         return Math.max(a, b);
      }
   }
}
