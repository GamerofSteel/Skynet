package net.skynet.fishing;

import java.util.List;
import java.util.Locale;

/**
 * Sea Creatures mit Fang-Meldung (Chat), Seltenheit (0 Common … 5 Mythic), Gebiet und Vanilla-Icon.
 * Wortlaut laut Wiki – einzelne Texte im Spiel prüfen (/skynetfi debug zeigt unerkannte Meldungen nicht an, aber alle Treffer).
 */
public record SeaCreature(String name, int rarity, String group, String icon, String text) {
   public static final String[] RARITY = {"COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC"};
   public static final String[] COLOR = {"§f", "§a", "§9", "§5", "§6", "§d"};
   public static final int[] ARGB = {0xFFFFFFFF, 0xFF55FF55, 0xFF5555FF, 0xFFAA00AA, 0xFFFFAA00, 0xFFFF55FF};

   public static final List<SeaCreature> ALL = List.of(
      // Wasser
      new SeaCreature("Squid", 0, "Water", "ink_sac", "A Squid appeared"),
      new SeaCreature("Sea Walker", 0, "Water", "rotten_flesh", "You caught a Sea Walker"),
      new SeaCreature("Night Squid", 0, "Water", "glow_ink_sac", "Pitch darkness reveals a Night Squid"),
      new SeaCreature("Sea Guardian", 0, "Water", "prismarine_shard", "You stumbled upon a Sea Guardian"),
      new SeaCreature("Sea Witch", 1, "Water", "brewing_stand", "disrupted the Sea Witch's brewing session"),
      new SeaCreature("Sea Archer", 1, "Water", "bow", "You reeled in a Sea Archer"),
      new SeaCreature("Rider of the Deep", 1, "Water", "saddle", "The Rider of the Deep has emerged"),
      new SeaCreature("Catfish", 2, "Water", "cod", "Huh? A Catfish"),
      new SeaCreature("Carrot King", 2, "Water", "golden_carrot", "It's the Carrot King"),
      new SeaCreature("Sea Leech", 2, "Water", "slime_ball", "Gross! A Sea Leech"),
      new SeaCreature("Agarimoo", 2, "Water", "red_mushroom", "it's an Agarimoo"),
      new SeaCreature("Oasis Rabbit", 1, "Water", "rabbit_foot", "An Oasis Rabbit appears from the water"),
      new SeaCreature("Oasis Sheep", 1, "Water", "white_wool", "An Oasis Sheep appears from the water"),
      new SeaCreature("Guardian Defender", 3, "Water", "prismarine_crystals", "You've discovered a Guardian Defender of the sea"),
      new SeaCreature("Deep Sea Protector", 3, "Water", "iron_chestplate", "You have awoken the Deep Sea Protector"),
      new SeaCreature("Water Hydra", 4, "Water", "heart_of_the_sea", "The Water Hydra has come to test your strength"),
      new SeaCreature("Sea Emperor", 4, "Water", "trident", "The Sea Emperor arises from the depths"),
      // Crystal Hollows
      new SeaCreature("Water Worm", 2, "Hollows", "string", "A Water Worm surfaces"),
      new SeaCreature("Poisoned Water Worm", 2, "Hollows", "spider_eye", "A Poisoned Water Worm surfaces"),
      new SeaCreature("Flaming Worm", 2, "Hollows", "blaze_powder", "A flaming worm surfaces from the depths"),
      new SeaCreature("Lava Blaze", 3, "Hollows", "blaze_rod", "A Lava Blaze has surfaced from the depths"),
      new SeaCreature("Lava Pigman", 3, "Hollows", "gold_nugget", "A Lava Pigman arose from the depths"),
      new SeaCreature("Zombie Miner", 4, "Hollows", "iron_pickaxe", "A Zombie miner surfaces"),
      new SeaCreature("Abyssal Miner", 4, "Hollows", "diamond_pickaxe", "An Abyssal Miner breaks out of the water"),
      // Lava (Crimson Isle)
      new SeaCreature("Magma Slug", 0, "Lava", "magma_cream", "From beneath the lava appears a Magma Slug"),
      new SeaCreature("Moogma", 0, "Lava", "beef", "A Moogma appears"),
      new SeaCreature("Fried Chicken", 0, "Lava", "cooked_chicken", "Must be a Fried Chicken"),
      new SeaCreature("Lava Leech", 1, "Lava", "fire_charge", "A small but fearsome Lava Leech emerges"),
      new SeaCreature("Pyroclastic Worm", 1, "Lava", "magma_block", "a Pyroclastic Worm surfaces"),
      new SeaCreature("Fireproof Witch", 1, "Lava", "cauldron", "it's a Fireproof Witch"),
      new SeaCreature("Lava Flame", 2, "Lava", "fire_coral", "A Lava Flame flies out from beneath the lava"),
      new SeaCreature("Fire Eel", 2, "Lava", "cooked_salmon", "A Fire Eel slithers out from the depths"),
      new SeaCreature("Taurus", 3, "Lava", "netherite_scrap", "Taurus and his steed emerge"),
      new SeaCreature("Fiery Scuttler", 4, "Lava", "nautilus_shell", "A Fiery Scuttler inconspicuously waddles up to you"),
      new SeaCreature("Thunder", 5, "Lava", "lightning_rod", "You hear a massive rumble as Thunder emerges"),
      new SeaCreature("Lord Jawbus", 5, "Lava", "bone_block", "Lord Jawbus has arrived"),
      new SeaCreature("Plhlegblast", 5, "Lava", "ghast_tear", "A Plhlegblast appeared"),
      new SeaCreature("Ragnarok", 5, "Lava", "nether_star", "Ragnarok is here"),
      // Winter
      new SeaCreature("Frozen Steve", 0, "Winter", "ice", "Frozen Steve fell into the pond long ago"),
      new SeaCreature("Frosty", 0, "Winter", "snowball", "It's a snowman! He looks harmless"),
      new SeaCreature("Grinch", 1, "Winter", "lime_dye", "The Grinch stole Jerry's Gifts"),
      new SeaCreature("Yeti", 4, "Winter", "snow_block", "What is this creature!?"),
      new SeaCreature("Reindrake", 5, "Winter", "dragon_head", "A Reindrake forms from the depths"),
      // Fishing Festival
      new SeaCreature("Nurse Shark", 1, "Festival", "cod", "you've caught a Nurse Shark"),
      new SeaCreature("Blue Shark", 2, "Festival", "lapis_lazuli", "it's a Blue Shark"),
      new SeaCreature("Tiger Shark", 3, "Festival", "orange_dye", "the wild Tiger Shark"),
      new SeaCreature("Great White Shark", 4, "Festival", "quartz", "a Great White Shark has tracked your scent"),
      // Spooky
      new SeaCreature("Scarecrow", 0, "Spooky", "carved_pumpkin", "Phew! It's only a Scarecrow"),
      new SeaCreature("Nightmare", 2, "Spooky", "black_dye", "you caught a Nightmare"),
      new SeaCreature("Werewolf", 3, "Spooky", "bone", "It must be a full moon, a Werewolf appears"),
      new SeaCreature("Phantom Fisher", 4, "Spooky", "phantom_membrane", "Phantom Fisher has come to haunt you"),
      new SeaCreature("Grim Reaper", 5, "Spooky", "wither_skeleton_skull", "The manifestation of death himself"),
      // Backwater Bayou
      new SeaCreature("Trash Gobbler", 0, "Bayou", "composter", "The Trash Gobbler is hungry for you"),
      new SeaCreature("Dumpster Diver", 1, "Bayou", "barrel", "A Dumpster Diver has emerged from the swamp"),
      new SeaCreature("Banshee", 2, "Bayou", "ghast_tear", "The desolate wail of a Banshee breaks the silence"),
      new SeaCreature("Bayou Sludge", 3, "Bayou", "slime_block", "the Bayou Sludge"),
      new SeaCreature("Alligator", 4, "Bayou", "leather", "It's an Alligator"),
      new SeaCreature("Blue Ringed Octopus", 4, "Bayou", "glow_ink_sac", "It's a Blue Ringed Octopus"),
      new SeaCreature("Titanoboa", 5, "Bayou", "lime_terracotta", "A massive Titanoboa surfaces"),
      new SeaCreature("Wiki Tiki", 5, "Bayou", "totem_of_undying", "you have disturbed the Wiki Tiki")
   );

   public String colored() {
      return COLOR[this.rarity] + this.name;
   }

   public int argb() {
      return ARGB[this.rarity];
   }

   /** Fang-Meldung erkennen (nur Systemzeilen übergeben). */
   public static SeaCreature match(String line) {
      String l = line.toLowerCase(Locale.ROOT);
      for (SeaCreature c : ALL) {
         if (l.contains(c.text.toLowerCase(Locale.ROOT))) {
            return c;
         }
      }
      return null;
   }

   public static SeaCreature byName(String name) {
      for (SeaCreature c : ALL) {
         if (c.name.equalsIgnoreCase(name)) {
            return c;
         }
      }
      return null;
   }
}
