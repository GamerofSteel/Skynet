package net.skynet.fishing;

import net.skynet.gui.Boxes;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.skynet.common.mesh.Mesh;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Pop3D;
import net.skynet.common.SbItems;
import net.skynet.common.Theme;

/**
 * Drop-Gamble beim Fishing im Stil des Totem-Effekts: echte 3D-Modelle mit Original-SkyBlock-Texturen (Köpfe der Sea
 * Creatures aus dem NEU-Repo, Items aus Hypixels Paket) fliegen vor die Kamera; dazu Szenen in der echten Welt um dich:
 * Kreaturen graben sich durch die Blöcke in deiner Nähe, Blitze schlagen auf echten Boden, Eis überzieht den Boden.
 * Landet immer auf dem echten Drop. Blockiert nichts, alles nur bei dir sichtbar.
 */
public final class FishGamble {
   enum Style { CASE, TIKI, SNIPE, STORM, JAWS, REAPER, SHARK, TIDE, ICE, METEOR, GATOR, GEYSER, SCUTTLE, PHANTOM, INK, HYDRA, DRAKE }

   /** Drop-Name (Teilstring, klein) → Sea Creature. Laut Wiki, im Spiel prüfen; sonst greift „zuletzt gefangen“. */
   private static final String[][] ITEM_TO_CREATURE = {
      {"tiki mask", "Wiki Tiki"}, {"titanoboa shed", "Titanoboa"}, {"thunder shard", "Thunder"}, {"flash", "Thunder"},
      {"radioactive vial", "Lord Jawbus"}, {"jawbus", "Lord Jawbus"}, {"deep sea orb", "Grim Reaper"}, {"reaper scythe", "Grim Reaper"},
      {"phantom rod", "Phantom Fisher"}, {"soul fragment", "Phantom Fisher"}, {"megalodon", "Great White Shark"},
      {"great white shark tooth", "Great White Shark"}, {"emperor's skull", "Sea Emperor"}, {"flying fish", "Sea Emperor"},
      {"hydra head", "Water Hydra"}, {"baby yeti", "Yeti"}, {"reindrake", "Reindrake"}, {"alligator skin", "Alligator"},
      {"burnt text", "Ragnarok"}, {"ragnarock", "Ragnarok"}, {"plhlegblast", "Plhlegblast"}
   };
   /** Beispiel-Drop je Creature (nur für Test-Animationen). */
   private static final Map<String, String> SAMPLE = Map.ofEntries(
      Map.entry("Wiki Tiki", "Tiki Mask"), Map.entry("Titanoboa", "Titanoboa Shed"), Map.entry("Thunder", "Thunder Shards"),
      Map.entry("Lord Jawbus", "Radioactive Vial"), Map.entry("Grim Reaper", "Deep Sea Orb"), Map.entry("Phantom Fisher", "Phantom Rod"),
      Map.entry("Great White Shark", "Megalodon"), Map.entry("Sea Emperor", "Emperor's Skull"), Map.entry("Water Hydra", "Water Hydra Head"),
      Map.entry("Yeti", "Baby Yeti"), Map.entry("Reindrake", "Reindrake Horn"), Map.entry("Alligator", "Alligator Skin"),
      Map.entry("Ragnarok", "Burnt Texts"), Map.entry("Plhlegblast", "Plhlegblast Tentacle"), Map.entry("Fiery Scuttler", "Scuttler Shell"),
      Map.entry("Abyssal Miner", "Abyssal Lantern"), Map.entry("Blue Ringed Octopus", "Octopus Tendril"), Map.entry("Zombie Miner", "Miner Helmet")
   );
   private static final String[] FILLER = {"Lily Pad", "Sponge", "Prismarine Shard", "Ink Sac", "Raw Salmon", "Clay", "Nautilus Shell",
      "Sea Lantern", "Enchanted Book", "Fishing Rod", "Pufferfish", "Tropical Fish", "Bone", "Magma Cream", "Ice"};
   /** Die drei Tiki-Totems aus dem Wiki-Tiki-Kampf (Original-Köpfe) + Ersatzmodelle, falls das Repo fehlt. */
   private static final String[] TIKI_HEADS = {"tiki_mask", "tiki_mask", "tiki_mask"};
   /** Mitgelieferte Original-Köpfe (Skins 1:1 von Hypixel, assets/skynet/textures/item/head). */
   private static final java.util.Set<String> HEADS = java.util.Set.of("tiki_mask", "cheeky_tiki", "shrieky_tiki", "sneaky_tiki", "titanoboa",
      "great_white_shark", "lord_jawbus", "thunder", "grim_reaper", "phantom_fisher", "yeti", "the_loch_emperor", "water_hydra", "ragnarok",
      "alligator", "plhlegblast", "fiery_scuttler", "blue_ringed_octopus");
   /** Mitgelieferte Original-Drops, die bei Hypixel Köpfe sind (Skin 1:1 aus dem NEU-Repo). */
   private static final java.util.Set<String> DROP_HEADS = java.util.Set.of("burnt_texts", "dye_aquamarine", "dye_bone", "dye_carmine",
      "dye_frostbitten", "dye_iceberg", "dye_midnight", "fish_affinity_talisman", "flying_fish", "megalodon", "baby_yeti", "octopus_tendril",
      "radioactive_vial", "scuttler_shell", "tentacle_dye", "water_hydra_head");
   private static final Map<String, ItemStack> ICONS = new HashMap<>();
   private static final Identifier SCOPE = Identifier.withDefaultNamespace("textures/misc/spyglass_scope.png");

   private static Style style;
   private static SeaCreature creature;
   private static String item;
   private static String tier;
   private static ItemStack dropStack;
   private static long startAt;
   private static long seed;
   private static final boolean[] cue = new boolean[160];
   private static final List<Entity> SPAWNED = new ArrayList<>();
   private static long removeAt;
   private static int nextId = -0x5C0000;
   private static int lastHalf = -1;
   private static long lastDig;
   private static final long HOLD = 2600L;
   /** Ausgang der Animation 0–3 (3 = Jackpot), folgt dem echten Drop-Tier. */
   static int level;
   /** Kein Slot mehr nach der Animation – die Szene selbst ist das Gambling. */
   static final long SLOT = 0L;
   private static boolean registered;
   /** Anker der Welt-Szene (beim Start festgehalten, damit sie nicht mit dem Kopf mitwackelt). */
   private static Vec3 origin = Vec3.ZERO;
   private static Vec3 fwd = new Vec3(0.0, 0.0, 1.0);
   private static Vec3 side = new Vec3(1.0, 0.0, 0.0);

   /** Drops, die während einer laufenden Szene kommen: laufen danach, statt sie abzubrechen. */
   private static final java.util.ArrayDeque<Object[]> NEXT = new java.util.ArrayDeque<>();

   private FishGamble() {
   }

   public static boolean running() {
      return style != null;
   }

   /** Gehört dieses Item (Name aufgeräumt und klein) zu einer laufenden oder wartenden Szene? So lange zeigt die Hotbar es nicht. */
   public static boolean hides(String name) {
      if (style == null) {
         return false;
      }
      boolean hit = same(name, item);
      for (Object[] n : NEXT) {
         hit |= same(name, (String)n[1]);
      }
      return hit;
   }

   private static boolean same(String name, String drop) {
      String d = drop == null ? "" : Theme.clean(drop).toLowerCase(Locale.ROOT);
      return !d.isEmpty() && (name.contains(d) || name.contains("enchanted book") && (d.contains("book") || d.matches(".*\\b[ivx]+$")));
   }

   // ------------------------------------------------------------------ Auslöser

   /** Von DropLog aufgerufen, wenn ein Fishing-Drop kommt. */
   public static void onDrop(String dropTier, String dropItem) {
      FishingConfig.Data d = FishingConfig.D;
      if (!d.slot) {
         return;
      }
      SeaCreature c = creatureFor(dropItem);
      if (c == null && Fishing.last != null && System.currentTimeMillis() - Fishing.lastCatch < 180_000L) {
         c = Fishing.last;
      }
      boolean big = isBig(dropTier);
      if (c != null && c.rarity() >= d.slotMinRarity && (big || dropTier.contains("RARE") || creatureFor(dropItem) != null)) {
         gamble(c, dropItem, dropTier);
      } else if (big) {
         gamble(null, dropItem, dropTier);
      }
   }

   /** Erst die Szene (ihr Ausgang zeigt, wie gut der Drop ist), dann der Mini-Slot, dann der Drop in 3D. */
   static void gamble(SeaCreature c, String drop, String t) {
      Minecraft mc = Minecraft.getInstance();
      mc.execute(() -> {
         if (style != null && now() <= revealAt() + SLOT + HOLD + 600L) {
            if (NEXT.size() < 4) {
               NEXT.add(new Object[]{c, drop, t, System.currentTimeMillis()});
            }
         } else {
            start(c, drop, t);
         }
      });
   }

   static String[][] itemToCreature() {
      return ITEM_TO_CREATURE;
   }

   static String[] filler() {
      return FILLER;
   }

   static boolean isBig(String t) {
      return t.startsWith("VERY") || t.startsWith("CRAZY") || t.startsWith("INSANE") || t.startsWith("SUPER") || t.contains("RNGESUS")
         || t.startsWith("PET") || t.startsWith("OUTSTANDING");
   }

   static SeaCreature creatureFor(String drop) {
      String l = drop.toLowerCase(Locale.ROOT);
      for (String[] m : ITEM_TO_CREATURE) {
         if (l.contains(m[0])) {
            return SeaCreature.byName(m[1]);
         }
      }
      return null;
   }

   static Style styleFor(SeaCreature c) {
      if (c == null) {
         return Style.CASE;
      }
      return switch (c.name()) {
         case "Wiki Tiki" -> Style.TIKI;
         case "Titanoboa" -> Style.SNIPE;
         case "Thunder" -> Style.STORM;
         case "Ragnarok" -> Style.METEOR;
         case "Lord Jawbus" -> Style.JAWS;
         case "Alligator" -> Style.GATOR;
         case "Plhlegblast" -> Style.GEYSER;
         case "Fiery Scuttler" -> Style.SCUTTLE;
         case "Grim Reaper" -> Style.REAPER;
         case "Phantom Fisher" -> Style.PHANTOM;
         case "Great White Shark" -> Style.SHARK;
         case "Blue Ringed Octopus" -> Style.INK;
         case "Sea Emperor" -> Style.TIDE;
         case "Water Hydra" -> Style.HYDRA;
         case "Yeti" -> Style.ICE;
         case "Reindrake" -> Style.DRAKE;
         default -> Style.CASE;
      };
   }

   /** NEU-ID des Sea-Creature-Kopfs: „Great White Shark“ → GREAT_WHITE_SHARK_SC. */
   static String scId(String name) {
      String k = name.toUpperCase(Locale.ROOT).replace("'", "").replaceAll("[^A-Z0-9]+", "_").replaceAll("^_|_$", "");
      if (k.equals("SEA_EMPEROR")) {
         k = "THE_LOCH_EMPEROR";
      }
      return k + "_SC";
   }

   /** Test-Animation für eine Sea Creature (Beispiel-Drop). */
   public static void test(SeaCreature c) {
      String drop = c == null ? "Enchanted Book" : SAMPLE.getOrDefault(c.name(), c.name() + " Trophy");
      // Test: sofort, auch wenn gerade eine Szene läuft
      Minecraft.getInstance().execute(() -> {
         net.skynet.common.Clip.test(drop);
         start(c, drop, c != null && c.rarity() >= 5 ? "CRAZY RARE DROP" : "VERY RARE DROP");
      });
   }

   /** Creatures mit eigener Animation (für Test-Buttons). */
   public static List<SeaCreature> custom() {
      List<SeaCreature> out = new ArrayList<>();
      for (SeaCreature c : SeaCreature.ALL) {
         if (styleFor(c) != Style.CASE) {
            out.add(c);
         }
      }
      return out;
   }

   public static String styleName(SeaCreature c) {
      return switch (styleFor(c)) {
         case TIKI -> net.skynet.Fmt.tr("Tiki-Turm", "Tiki tower");
         case SNIPE -> "Sniper";
         case STORM -> net.skynet.Fmt.tr("Gewitter", "Thunderstorm");
         case JAWS -> net.skynet.Fmt.tr("Ausbruch", "Breach");
         case REAPER -> net.skynet.Fmt.tr("Sense", "Scythe");
         case SHARK -> net.skynet.Fmt.tr("Hai-Angriff", "Shark attack");
         case TIDE -> net.skynet.Fmt.tr("Flut", "Flood");
         case ICE -> net.skynet.Fmt.tr("Eisblock", "Ice block");
         case METEOR -> "Meteor";
         case GATOR -> net.skynet.Fmt.tr("Todesrolle", "Death roll");
         case GEYSER -> net.skynet.Fmt.tr("Lava-Geysir", "Lava geyser");
         case SCUTTLE -> net.skynet.Fmt.tr("Krabbler", "Crawler");
         case PHANTOM -> net.skynet.Fmt.tr("Spuk", "Haunting");
         case INK -> net.skynet.Fmt.tr("Tinte", "Ink");
         case HYDRA -> net.skynet.Fmt.tr("Drei Köpfe", "Three heads");
         case DRAKE -> net.skynet.Fmt.tr("Sturzflug", "Dive bomb");
         default -> net.skynet.Fmt.tr("3D-Walze", "3D reel");
      };
   }

   static void start(SeaCreature c, String drop, String t) {
      if (!registered) {
         registered = true;
         Pop3D.add(FishGamble::actors);
         Pop3D.addMesh(FishGamble::meshes);
      }
      cleanup();
      creature = c;
      CreatureFx.rHand = null;
      CreatureFx.lHand = null;
      item = drop;
      tier = t;
      style = styleFor(c);
      dropStack = iconFor(drop, c);
      level = levelOf(c, drop, t);
      startAt = System.currentTimeMillis();
      seed = startAt;
      lastHalf = -1;
      lastDig = 0L;
      java.util.Arrays.fill(cue, false);
      LocalPlayer p = Minecraft.getInstance().player;
      if (p != null) {
         origin = p.position();
         Vec3 l = p.getLookAngle();
         Vec3 f = new Vec3(l.x, 0.0, l.z);
         fwd = f.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : f.normalize();
         side = new Vec3(-fwd.z, 0.0, fwd.x);
      }
      findPond();
      hopAt = -1L;
      finGround = Double.NaN;
      snd("block.beacon.activate", 1.6F, 0.6F);
      net.skynet.common.Clip.begin(drop, Math.max(level + 1, FishSpin.rankOf(t)));
   }

   /**
    * Haupt-Drop je Sea Creature: {Creature, seltenster Drop, wertvollster Drop} (Teilstring, klein).
    * Nur der Haupt-Drop gibt den Jackpot (Szenario komplett), alles andere endet vorher.
    */
   static final String[][] MAIN = {
      {"Wiki Tiki", "tiki mask", "tiki mask"}, {"Titanoboa", "titanoboa shed", "titanoboa shed"},
      {"Thunder", "flash", "thunder shard"}, {"Lord Jawbus", "radioactive vial", "radioactive vial"},
      {"Grim Reaper", "deep sea orb", "deep sea orb"}, {"Phantom Fisher", "phantom rod", "phantom rod"},
      {"Great White Shark", "megalodon", "megalodon"}, {"Sea Emperor", "flying fish", "emperor's skull"},
      {"Water Hydra", "hydra head", "hydra head"}, {"Yeti", "baby yeti", "baby yeti"}, {"Reindrake", "reindrake", "reindrake"},
      {"Alligator", "alligator skin", "alligator skin"}, {"Ragnarok", "burnt text", "ragnarock"},
      {"Plhlegblast", "plhlegblast", "plhlegblast"}, {"Fiery Scuttler", "scuttler shell", "scuttler shell"},
      {"Blue Ringed Octopus", "octopus tendril", "octopus tendril"}
   };

   /** Haupt-Drop der Kreatur je nach Einstellung (seltenster oder wertvollster), sonst null. */
   static String mainDrop(SeaCreature c, boolean byValue) {
      if (c != null) {
         for (String[] m : MAIN) {
            if (m[0].equals(c.name())) {
               return byValue ? m[2] : m[1];
            }
         }
      }
      return null;
   }

   /** Drops je Kreatur nach Seltenheit: Gruppe 0 = seltenster (3 Sterne), Gruppe 1 = zweitseltenster (2), andere bekannte = 1. */
   static final Map<String, String[][]> RANK = Map.ofEntries(
      Map.entry("Sea Witch", new String[][]{{"fairy's"}}),
      Map.entry("Carrot King", new String[][]{{"lucky clover core"}, {"rabbit's foot", "rabbit foot"}}),
      Map.entry("Thunder", new String[][]{{"flash"}, {"thunder shard"}}),
      Map.entry("Grim Reaper", new String[][]{{"deep sea orb"}, {"reaper scythe"}}),
      Map.entry("Phantom Fisher", new String[][]{{"phantom rod"}, {"soul fragment"}}),
      Map.entry("Great White Shark", new String[][]{{"megalodon"}, {"great white shark tooth"}}),
      Map.entry("Sea Emperor", new String[][]{{"flying fish"}, {"emperor's skull"}}),
      Map.entry("Ragnarok", new String[][]{{"burnt text"}, {"ragnarock"}})
   );

   /** Leuchtende Sterne = Seltenheit des Drops bei dieser Kreatur: 3 nur beim seltensten (bzw. per Einstellung wertvollsten) Drop. */
   static int levelOf(SeaCreature c, String drop, String t) {
      int byTier = Math.max(0, Math.min(3, FishSpin.rankOf(t) - 1));
      String d = drop.toLowerCase(Locale.ROOT);
      String main = mainDrop(c, FishingConfig.D != null && FishingConfig.D.jackpotValue);
      if (main != null && d.contains(main)) {
         return 3;
      }
      int cap = main != null ? 2 : 3; // Haupt-Drop gesetzt, dieser ist es nicht → höchstens 2
      String[][] r = c == null ? null : RANK.get(c.name());
      if (r != null) {
         for (int i = 0; i < r.length; i++) {
            for (String s : r[i]) {
               if (d.contains(s)) {
                  return Math.min(cap, 3 - i);
               }
            }
         }
         return 1;
      }
      return Math.min(main != null ? 2 : 3, byTier);
   }

   /** leere Stacks (Item-Komponenten noch nicht gebunden) nicht dauerhaft merken */
   private static ItemStack noEmpty(String k, ItemStack s) {
      if (s.isEmpty()) {
         ICONS.remove(k);
      }
      return s;
   }

   static ItemStack custom(String model) {
      return noEmpty("skynet:" + model, ICONS.computeIfAbsent("skynet:" + model, k -> {
         ItemStack s = net.skynet.common.Chrome.stack(Items.TOTEM_OF_UNDYING);
         if (s.isEmpty()) {
            return s;
         }
         s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("skynet", model));
         return s;
      }));
   }

   static ItemStack vanilla(String id) {
      return noEmpty(id, ICONS.computeIfAbsent(id, k -> {
         try {
            Identifier rid = Identifier.withDefaultNamespace(k);
            if (BuiltInRegistries.ITEM.containsKey(rid)) {
               return new ItemStack((Item)BuiltInRegistries.ITEM.getValue(rid));
            }
         } catch (Throwable ignored) {
         }
         return net.skynet.common.Chrome.stack(Items.TROPICAL_FISH);
      }));
   }

   /** Original-Kopf per NEU-ID, sonst Ersatz. */
   static ItemStack neu(String id, ItemStack fallback) {
      ItemStack s = SbItems.forId(id);
      return s != null ? s : fallback;
   }

   /** Mitgelieferter Original-Kopf. */
   static ItemStack head(String key) {
      return custom("head_" + key);
   }

   /** Kopf der aktuellen Sea Creature: mitgeliefert (sicher), sonst NEU-Repo, sonst Ersatz. */
   static ItemStack mob(ItemStack fallback) {
      return creature == null ? fallback : mob(creature, fallback);
   }

   static ItemStack mob(SeaCreature c, ItemStack fallback) {
      String sc = scId(c.name());
      String key = sc.substring(0, sc.length() - 3).toLowerCase(Locale.ROOT);
      if (key.equals("reindrake")) {
         key = "yeti";
      }
      return HEADS.contains(key) ? head(key) : neu(sc, fallback);
   }

   /** Vanilla-Icon einer Sea Creature (Katalog, Fenster). */
   public static ItemStack icon(SeaCreature c) {
      return vanilla(c.icon());
   }

   static ItemStack iconFor(String drop, SeaCreature c) {
      // Original-Hypixel-Textur: Hypixels Paket (im Jar), mitgelieferter Kopf, NEU-Repo, sonst Vanilla-Ersatz
      ItemStack pk = SbItems.pack(drop);
      if (pk != null) {
         return pk;
      }
      if (drop.toLowerCase(Locale.ROOT).contains("tiki mask")) {
         return head("tiki_mask");
      }
      String hk = SbItems.key(drop).replaceAll("_(i|ii|iii|iv|v)$", "");
      if (DROP_HEADS.contains(hk)) {
         return head(hk);
      }
      ItemStack real = SbItems.forName(drop);
      if (real != null) {
         return real;
      }
      String l = drop.toLowerCase(Locale.ROOT);
      String id;
      if (l.contains("tiki") || l.contains("mask")) {
         return custom("tiki_mask");
      } else if (l.contains("shed") || l.contains("skin")) {
         id = "lime_dye";
      } else if (l.contains("book") || l.matches(".*\\b[ivx]+$")) {
         id = "enchanted_book";
      } else if (l.contains("vial") || l.contains("potion")) {
         id = "experience_bottle";
      } else if (l.contains("shard")) {
         id = "prismarine_shard";
      } else if (l.contains("tooth") || l.contains("bone") || l.contains("horn")) {
         id = "bone";
      } else if (l.contains("skull") || l.contains("head")) {
         id = "skeleton_skull";
      } else if (l.contains("scythe")) {
         id = "iron_hoe";
      } else if (l.contains("rod")) {
         id = "fishing_rod";
      } else if (l.contains("orb")) {
         id = "ender_eye";
      } else if (l.contains("dye")) {
         id = "magenta_dye";
      } else if (l.contains("text") || l.contains("paper")) {
         id = "paper";
      } else if (l.contains("shell")) {
         id = "nautilus_shell";
      } else if (l.contains("lantern")) {
         id = "sea_lantern";
      } else if (l.contains("tendril") || l.contains("tentacle")) {
         id = "glow_ink_sac";
      } else if (l.contains("baby") || l.contains("megalodon") || l.contains("flying fish")) {
         id = "name_tag";
      } else {
         id = l.replace(' ', '_').replaceAll("[^a-z_]", "");
         if (!BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(id))) {
            id = c != null ? c.icon() : "tropical_fish";
         }
      }
      return vanilla(id);
   }

   // ------------------------------------------------------------------ Ablauf

   private static long revealAt() {
      boolean tease = tier != null && (tier.startsWith("CRAZY") || tier.startsWith("INSANE") || tier.contains("RNGESUS"));
      return switch (style) {
         case TIKI, STORM, JAWS, REAPER, SHARK, TIDE, ICE, METEOR, GATOR, GEYSER, SCUTTLE, PHANTOM, INK, HYDRA, DRAKE -> full() ? MobScene.endAt(level) + 300L : (style == Style.TIKI ? 4300L : 3600L);
         case SNIPE -> lastShot() + 1800L;
         case CASE -> tease ? 4300L : 3500L;
         default -> 3600L;
      };
   }

   private static long now() {
      return System.currentTimeMillis() - startAt;
   }

   private static double ease(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return 1.0 - Math.pow(1.0 - t, 3.0);
   }

   private static double easeIn(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return t * t * t;
   }

   /** Einmal-Ereignis ab Zeitpunkt when. */
   private static boolean at(long t, long when, int id) {
      if (t >= when && !cue[id]) {
         cue[id] = true;
         return true;
      }
      return false;
   }

   // ------------------------------------------------------------------ Welt-Hilfen

   /** Weltpunkt relativ zum Anker: vorne/rechts in Blöcken. */
   private static Vec3 rel(double front, double right, double up) {
      return origin.add(fwd.scale(front)).add(side.scale(right)).add(0.0, up, 0.0);
   }

   /** Boden-Block? (fest oder Flüssigkeit; Laub/Pflanzen zählen nicht, sonst landet alles in Baumkronen). */
   private static boolean ground(BlockState st) {
      return !st.is(net.minecraft.tags.BlockTags.LEAVES) && (net.skynet.compat.Mc.solid(st) || !st.getFluidState().isEmpty());
   }

   /**
    * Oberkante des Bodens bei x/z: der begehbare Boden (Block mit Luft darüber), der der Spielerhöhe am nächsten ist –
    * so folgt alles Stufen hoch und runter und landet weder auf Höhlendecken noch in Baumkronen.
    */
   static double surface(ClientLevel lv, double x, double z) {
      int oy = (int)Math.floor(origin.y);
      double best = origin.y;
      int bestD = Integer.MAX_VALUE;
      for (int y = oy + 4; y >= oy - 8; y--) {
         BlockState st = lv.getBlockState(BlockPos.containing(x, y, z));
         BlockState up = lv.getBlockState(BlockPos.containing(x, y + 1, z));
         if (ground(st) && !ground(up)) {
            int d = Math.abs(y + 1 - oy);
            if (d < bestD) {
               bestD = d;
               best = y + (st.getFluidState().isEmpty() ? 1.0 : 0.9);
            }
         }
      }
      return best;
   }

   private static boolean isWater(ClientLevel lv, double x, double y, double z) {
      BlockState st = lv.getBlockState(BlockPos.containing(x, y - 0.3, z));
      return !st.getFluidState().isEmpty() && !st.is(Blocks.LAVA);
   }

   /** Wasser im Umkreis von 4 Blöcken (Mittelpunkt + Größe) – dann schwimmt die Flosse dort, sonst um dich herum. */
   private static Vec3 pond;
   private static double pondR;

   private static void findPond() {
      pond = null;
      ClientLevel lv = Minecraft.getInstance().level;
      if (lv == null) {
         return;
      }
      double sx = 0.0;
      double sz = 0.0;
      double sy = 0.0;
      int n = 0;
      for (int dx = -4; dx <= 4; dx++) {
         for (int dz = -4; dz <= 4; dz++) {
            if (dx * dx + dz * dz > 16) {
               continue;
            }
            double x = Math.floor(origin.x) + dx + 0.5;
            double z = Math.floor(origin.z) + dz + 0.5;
            double y = surface(lv, x, z);
            if (Math.abs(y - origin.y) < 3.0 && isWater(lv, x, y, z)) {
               sx += x;
               sz += z;
               sy += y;
               n++;
            }
         }
      }
      if (n >= 4) {
         pond = new Vec3(sx / n, sy / n, sz / n);
         // Radius aus der Wasserfläche, höchstens so groß, dass die Flosse im 4-Block-Umkreis bleibt
         double maxR = Math.max(1.0, 4.5 - Math.hypot(pond.x - origin.x, pond.z - origin.z));
         pondR = Math.max(1.0, Math.min(Math.min(2.6, Math.sqrt(n / Math.PI)), maxR));
      }
   }

   private static double yawTo(Vec3 from, Vec3 to) {
      return Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
   }

   private static float faceMe(Vec3 g) {
      return (float)yawTo(g, origin);
   }

   /** Was an diesem Punkt im Boden steckt, spritzt hoch: Blockteile, Wasser oder Lava. */
   private static void dig(ClientLevel lv, Vec3 p, int n) {
      BlockState st = lv.getBlockState(BlockPos.containing(p.x, p.y - 0.3, p.z));
      Random r = new Random();
      if (!st.getFluidState().isEmpty()) {
         for (int i = 0; i < n; i++) {
            lv.addParticle(st.is(Blocks.LAVA) ? ParticleTypes.LAVA : ParticleTypes.SPLASH, p.x + (r.nextDouble() - 0.5) * 0.8, p.y + 0.1, p.z + (r.nextDouble() - 0.5) * 0.8, 0.0, 0.2, 0.0);
            lv.addParticle(ParticleTypes.BUBBLE, p.x + (r.nextDouble() - 0.5) * 0.6, p.y - 0.3, p.z + (r.nextDouble() - 0.5) * 0.6, 0.0, 0.1, 0.0);
         }
      } else if (!st.isAir()) {
         BlockParticleOption o = new BlockParticleOption(ParticleTypes.BLOCK, st);
         for (int i = 0; i < n; i++) {
            lv.addParticle(o, p.x + (r.nextDouble() - 0.5) * 0.9, p.y + r.nextDouble() * 0.3, p.z + (r.nextDouble() - 0.5) * 0.9,
               (r.nextDouble() - 0.5) * 0.3, 0.25 + r.nextDouble() * 0.2, (r.nextDouble() - 0.5) * 0.3);
         }
      }
   }

   /** Grab-Geräusch je nach Boden, höchstens alle 220 ms. */
   private static void digSound(ClientLevel lv, Vec3 p) {
      long n = System.currentTimeMillis();
      if (n - lastDig < 220L) {
         return;
      }
      lastDig = n;
      BlockState st = lv.getBlockState(BlockPos.containing(p.x, p.y - 0.3, p.z));
      snd(!st.getFluidState().isEmpty() ? "entity.player.swim" : "block.rooted_dirt.break", 0.8F + (float)Math.random() * 0.3F, 0.5F);
   }

   // ------------------------------------------------------------------ 3D-Modelle

   /** 3D-Modelle dieses Frames (aufgerufen aus dem Render-Pass). */
   static void actors(List<Pop3D.Actor> out) {
      if (style == null) {
         return;
      }
      long t = now();
      long rv = revealAt();
      if (t >= rv) {
         if (t >= rv + SLOT && t < rv + SLOT + HOLD + 500L) {
            finale(out, t - rv - SLOT);
         }
         return;
      }
      if (full()) {
         return;
      }
      ClientLevel lv = Minecraft.getInstance().level;
      if (lv == null) {
         return;
      }
      if (Pop3D.meshOk() && figActors(out, t)) {
         return;
      }
      switch (style) {
         case TIKI -> tiki(out, t);
         case SNIPE -> snipe(out, lv, t);
         case STORM -> spinner(out, t, mob(vanilla("lightning_rod")), -2.4F, 0.1F, 0.0F);
         case JAWS -> erupt(out, lv, t);
         case REAPER -> reaper(out, t);
         case SHARK -> shark(out, lv, t);
         case TIDE -> tide(out, lv, t);
         case ICE -> ice(out, t);
         case METEOR -> meteor(out, lv, t);
         case GATOR -> gator(out, lv, t);
         case GEYSER -> geyser(out, lv, t);
         case SCUTTLE -> scuttle(out, lv, t);
         case PHANTOM -> phantom(out, lv, t);
         case INK -> ink(out, lv, t);
         case HYDRA -> hydra(out, lv, t);
         case DRAKE -> drake(out, lv, t);
         default -> reel(out, t, rv);
      }
   }

   // ------------------------------------------------------------------ 3D-Kreaturen (CreatureFx)

   private static double[] v(Vec3 p) {
      return new double[]{p.x, p.y, p.z};
   }

   private static Vec3 ground(ClientLevel lv, Vec3 p) {
      return new Vec3(p.x, surface(lv, p.x, p.z), p.z);
   }

   /** Welt-Geometrie: die Kreatur als animierte Figur mit ihrem Hypixel-Skin (ersetzt die alten Dreh-Köpfe). */
   static void meshes(Mesh m) {
      if (style == null || origin == null || full()) {
         return;
      }
      long t = now();
      if (t >= revealAt()) {
         return;
      }
      ClientLevel lv = Minecraft.getInstance().level;
      if (lv == null) {
         return;
      }
      double[] eye = {origin.x, origin.y + 1.62, origin.z};
      try {
         switch (style) {
            case TIKI -> {
               Vec3 g = ground(lv, rel(4.2, 0.0, 0.0));
               double[] yaw = new double[3], bump = new double[3];
               double merge = tikiState(t, yaw, bump, false);
               m.clipY = g.y;
               CreatureFx.totem(m, v(g), faceMe(g), t, yaw, bump, ease(t / 700.0), merge);
            }
            case STORM -> {
               Vec3 g = ground(lv, rel(5.0, 0.0, 0.0));
               m.clipY = g.y;
               CreatureFx.thunder(m, v(g), faceMe(g), t, eye);
            }
            case JAWS -> {
               Vec3 g = eruptAt(lv);
               m.clipY = g.y;
               CreatureFx.jawbus(m, v(g), faceMe(g), t, eye);
            }
            case REAPER -> {
               Vec3 far = ground(lv, rel(10.0, 0.0, 0.0)), near = ground(lv, rel(3.2, 0.0, 0.0));
               CreatureFx.reaper(m, v(far), v(near), faceMe(near), t);
            }
            case SHARK -> {
               Vec3 g = finAt(lv, 2700L);
               m.clipY = g.y;
               CreatureFx.shark(m, v(g), faceMe(g), t, eye);
            }
            case TIDE -> {
               Vec3 g = eruptAt(lv);
               m.clipY = g.y;
               CreatureFx.emperor(m, v(g), faceMe(g), t);
            }
            case ICE -> {
               Vec3 g = ground(lv, rel(3.6, 0.0, 0.0));
               CreatureFx.yeti(m, v(g), faceMe(g), t);
            }
            case METEOR -> {
               Vec3 g = craterAt(lv);
               m.clipY = g.y;
               CreatureFx.ragnarok(m, v(g), faceMe(g), t, eye);
            }
            case GATOR -> {
               Vec3 p = gatorAt(lv, Math.min(t, 2400L));
               Vec3 q = gatorAt(lv, Math.min(t, 2400L) + 60L);
               m.clipY = p.y - 0.15;
               CreatureFx.gator(m, v(p), t < 2400L ? yawTo(p, q) : faceMe(p), faceMe(p), t, eye);
            }
            case GEYSER -> {
               Vec3 g = eruptAt(lv);
               m.clipY = g.y;
               CreatureFx.phleg(m, v(g), faceMe(g), t);
            }
            case SCUTTLE -> {
               if (t < 2600L) {
                  Vec3 p = crabAt(lv, t);
                  boolean under = (t > 900L && t < 1150L) || (t > 1800L && t < 2050L);
                  m.clipY = p.y;
                  CreatureFx.scuttler(m, v(p), faceMe(p) + 90.0, t, under ? -0.9 : Math.abs(Math.sin(t / 70.0)) * 0.25, 1.5);
               } else if (t >= 3000L) {
                  Vec3 g = ground(lv, rel(3.0, 0.0, 0.0));
                  double k = CreatureFx.clamp01((t - 3000.0) / 450.0);
                  m.clipY = g.y;
                  double[] p = CreatureFx.leap(v(g.add(0.0, -1.0, 0.0)), eye, k * 0.7, 1.0);
                  CreatureFx.scuttler(m, p, faceMe(g), t, 0.0, 1.4);
               }
            }
            case PHANTOM -> {
               if (t >= 3000L) {
                  Vec3 g = ground(lv, rel(2.2, 0.0, 0.0));
                  CreatureFx.phantom(m, v(g.add(0.0, 0.4, 0.0)), faceMe(g), t, 1.0, true);
               } else {
                  for (int i = PHANTOM_T.length - 1; i >= 0; i--) {
                     long a = PHANTOM_T[i];
                     long b = i + 1 < PHANTOM_T.length ? PHANTOM_T[i + 1] : 3000L;
                     if (t >= a && t < b) {
                        double in = ease((t - a) / 140.0);
                        double flick = (t - a) % 260L < 30L ? 0.15 : 1.0;
                        Vec3 p = phantomAt(lv, i).add(0.0, -0.6, 0.0);
                        CreatureFx.phantom(m, v(p), faceMe(p), t, in * flick, false);
                     }
                  }
               }
            }
            case INK -> {
               Vec3 g = pond != null ? pond : eruptAt(lv);
               double k = ease(t / 1200.0);
               double puff = t > 2500L && t < 2800L ? Math.sin((t - 2500.0) / 300.0 * Math.PI) * 0.25 : 0.0;
               Vec3 c = g.add(0.0, -0.6 + 2.4 * k + 0.12 * Math.sin(t / 260.0), 0.0);
               m.clipY = g.y - 0.2;
               CreatureFx.octopus(m, v(c), faceMe(c), t, 1.8, puff);
            }
            case HYDRA -> {
               Vec3 g = hydraBase(lv, 1);
               m.clipY = g.y;
               CreatureFx.hydra(m, v(g), faceMe(g), t, eye);
            }
            case DRAKE -> {
               Vec3 g = craterAt(lv);
               if (t < 2300L) {
                  Vec3 p = drakeAt(t), q = drakeAt(t + 50L);
                  CreatureFx.drake(m, v(p), yawTo(p, q), 0.15, t, 1.6);
               } else if (t < 2900L) {
                  double k = easeIn((t - 2300.0) / 600.0);
                  Vec3 a = drakeAt(2300L);
                  Vec3 p = a.add(g.subtract(a).scale(k)).add(0.0, 1.2 * (1.0 - k), 0.0);
                  m.clipY = g.y;
                  CreatureFx.drake(m, v(p), yawTo(a, g), 0.9 * k, t, 1.6);
               } else {
                  double k = ease((t - 2900.0) / 500.0);
                  m.clipY = g.y;
                  CreatureFx.drake(m, v(g.add(0.0, -0.2 + 1.4 * k, 0.0)), faceMe(g), -0.25 * k, t, 1.6);
               }
            }
            default -> {
            }
         }
      } finally {
         m.clipY = Double.NaN;
         m.color(0xFFFFFFFF);
      }
   }

   /**
    * Items in den Händen der 3D-Figuren (Sense, Dreizack, Angel) und Reste, die Items bleiben (Meteor, Haifischflosse).
    * false = Stil hat keine Figur → alte Darstellung.
    */
   private static boolean figActors(List<Pop3D.Actor> out, long t) {
      ClientLevel lv = Minecraft.getInstance().level;
      switch (style) {
         case STORM, JAWS, ICE, GATOR, GEYSER, SCUTTLE, INK, HYDRA, DRAKE -> {
            return true;
         }
         case TIKI -> {
            // nur der Walzen-Klick; die Köpfe sind Teil des 3D-Totems
            tikiState(t, new double[3], new double[3], true);
            return true;
         }
         case REAPER -> {
            hold(out, vanilla("netherite_hoe"), CreatureFx.rHand, t < 3150L ? 1.3F : (float)Math.max(0.0, 1.3 - (t - 3150.0) / 300.0), -80.0F);
            return true;
         }
         case TIDE -> {
            hold(out, vanilla("trident"), CreatureFx.rHand, 1.4F, -90.0F);
            return true;
         }
         case PHANTOM -> {
            hold(out, vanilla("fishing_rod"), CreatureFx.rHand, 1.1F, -70.0F);
            return true;
         }
         case SHARK -> {
            if (t < 3000L && lv != null) {
               shark(out, lv, t);
            }
            return true;
         }
         case METEOR -> {
            if (t < IMPACT && lv != null) {
               meteor(out, lv, t);
            }
            return true;
         }
         default -> {
            return false;
         }
      }
   }

   private static void hold(List<Pop3D.Actor> out, ItemStack st, double[] hand, float scale, float pitch) {
      if (hand == null || scale <= 0.01F) {
         return;
      }
      out.add(Pop3D.Actor.at(st, new Vec3(hand[0], hand[1], hand[2]), (float)CreatureFx.facing + 90.0F, pitch, 0.0F, scale));
   }

   /** Finale: der echte Drop fliegt drehend heran wie ein Totem, schwebt, fliegt weg. */
   private static void finale(List<Pop3D.Actor> out, long ft) {
      double s = ft / 1000.0;
      float z;
      float y;
      float yaw;
      float scale = 0.95F;
      if (ft < 550L) {
         double k = ease(ft / 550.0);
         z = (float)(-16.0 + 13.4 * k);
         y = (float)(-0.25 - (1.0 - k) * 1.6);
         yaw = (float)(900.0 * (1.0 - k));
      } else if (ft < HOLD) {
         z = -2.6F;
         y = (float)(-0.25 + 0.05 * Math.sin(s * 3.0));
         yaw = (float)(24.0 * Math.sin((s - 0.55) * 2.2));
         scale *= (float)(1.0 + 0.04 * Math.sin(s * 6.0));
      } else {
         double k = easeIn((ft - HOLD) / 450.0);
         z = (float)(-2.6 - 6.0 * k);
         y = (float)(-0.25 + 2.6 * k);
         yaw = (float)(24.0 * Math.sin((s - 0.55) * 2.2) + 540.0 * k);
      }
      out.add(new Pop3D.Actor(dropStack, 0.0F, y, z, yaw, (float)(5.0 * Math.cos(s * 4.0)), (float)(4.0 * Math.cos(s * 3.3)), scale));
   }

   // ---------- TIKI: Totem-Turm wie im Video – drei Original-Tiki-Köpfe übereinander, jeder dreht sich und wechselt das
   // Gesicht, sie stoppen von unten nach oben; alle drei gleich = Jackpot → der Turm schrumpft zur Tiki Mask.
   private static final long[] TIKI_STOP = {1700L, 2500L, 3500L};
   private static final int[] TIKI_TURNS = {5, 7, 10};

   /** 0–2 = Cheeky/Shrieky/Sneaky Tiki, 3 = Tiki Mask (Jackpot). */
   private static ItemStack tikiHead(int v) {
      return v >= 3 ? head("tiki_mask") : head(TIKI_HEADS[v]);
   }

   /** Drehung und Hüpfer der drei Totem-Köpfe (unten → oben); liefert merge (Jackpot-Verschmelzung). */
   private static double tikiState(long t, double[] yaw, double[] bump, boolean sound) {
      boolean allDone = t >= TIKI_STOP[2];
      for (int i = 0; i < 3; i++) {
         double total = 360.0 * TIKI_TURNS[i];
         double tot = total + (i < level ? 0.0 : 180.0);
         if (t < TIKI_STOP[i]) {
            yaw[i] = tot * ease(t / (double)TIKI_STOP[i]);
            bump[i] = 0.0;
            int half = (int)Math.floor((yaw[i] + 90.0) / 180.0);
            if (sound && i == 2 && half != lastHalf) {
               lastHalf = half;
               snd("block.wooden_button.click_on", 1.3F + 0.02F * half, 0.35F);
            }
         } else {
            double dt = t - TIKI_STOP[i];
            boolean hit = i < level;
            yaw[i] = tot + 14.0 * Math.sin(dt / 55.0) * Math.exp(-dt / 160.0);
            bump[i] = hit ? 0.18 * Math.sin(Math.min(1.0, dt / 240.0) * Math.PI) : -0.12 * Math.min(1.0, dt / 200.0);
            if (allDone && level >= 3 && t < 3800L) {
               yaw[i] += 5.0 * Math.sin(t / 25.0 + i);
            }
         }
      }
      return allDone && level >= 3 ? ease((t - 3800.0) / 450.0) : 0.0;
   }

   private static void tiki(List<Pop3D.Actor> out, long t) {
      double rise = ease(t / 600.0);
      boolean allDone = t >= TIKI_STOP[2];
      double merge = allDone && level >= 3 ? ease((t - 3800.0) / 450.0) : 0.0;
      // groß und nah wie im Video: drei Köpfe füllen fast den Bildschirm
      float sc = (float)(1.8 * (1.0 - 0.5 * merge));
      float gap = 0.5F * sc + 0.02F;
      float base = (float)(-gap - (1.0 - rise) * 3.0 + gap * merge);
      for (int i = 0; i < 3; i++) {
         double total = 360.0 * TIKI_TURNS[i];
         double yaw;
         int face;
         float bump = 0.0F;
         double tot = total + (i < level ? 0.0 : 180.0);
         if (t < TIKI_STOP[i]) {
            yaw = tot * ease(t / (double)TIKI_STOP[i]);
            int half = (int)Math.floor((yaw + 90.0) / 180.0);
            int finalHalf = (int)Math.floor((total + 90.0) / 180.0);
            face = 3;
            if (i == 2 && half != lastHalf) {
               lastHalf = half;
               snd("block.wooden_button.click_on", 1.3F + 0.02F * half, 0.35F);
            }
         } else {
            double dt = t - TIKI_STOP[i];
            boolean hit = i < level;
            // Treffer: dreht sich zu dir um (Gesicht vorne); Niete: bleibt mit dem Rücken zu dir stehen und sackt ab
            yaw = tot + 14.0 * Math.sin(dt / 55.0) * Math.exp(-dt / 160.0);
            bump = hit ? (float)(0.12 * Math.sin(Math.min(1.0, dt / 240.0) * Math.PI)) : (float)(-0.08 * Math.min(1.0, dt / 200.0));
            face = 3;
            if (allDone && level >= 3 && t < 3800L) {
               yaw += 5.0 * Math.sin(t / 25.0 + i);
            }
         }
         float y = base + i * gap * (float)(1.0 - merge) + bump;
         out.add(new Pop3D.Actor(tikiHead(face), 0.0F, y, -3.0F, (float)yaw, 0.0F, 0.0F, sc));
      }
   }

   // ---------- Vollbild-Szenen für alle anderen Sea Creatures (MobScene): Hypixel-Looks, eigene Umgebung, 3 Versuche.

   /** Läuft diese Animation als Vollbild-Szene? */
   static boolean full() {
      return style != null && style != Style.SNIPE && style != Style.CASE && creature != null && MobScene.covers(creature.name());
   }

   /** Sounds je Kreatur: {Auftauchen, Angriff, Treffer, Tod}. */
   private static String[] mobSounds() {
      return switch (creature.name()) {
         case "Thunder" -> new String[]{"entity.elder_guardian.curse", "entity.lightning_bolt.thunder", "entity.elder_guardian.hurt", "entity.elder_guardian.death"};
         case "Lord Jawbus" -> new String[]{"block.lava.extinguish", "entity.blaze.shoot", "entity.iron_golem.hurt", "entity.iron_golem.death"};
         case "Plhlegblast" -> new String[]{"block.lava.extinguish", "entity.squid.squirt", "entity.squid.hurt", "entity.squid.death"};
         case "Ragnarok" -> new String[]{"entity.skeleton_horse.ambient", "entity.generic.explode", "entity.skeleton_horse.hurt", "entity.skeleton_horse.death"};
         case "Fiery Scuttler" -> new String[]{"block.lava.pop", "entity.blaze.shoot", "entity.magma_cube.hurt", "entity.magma_cube.death"};
         case "Grim Reaper" -> new String[]{"entity.wither.ambient", "entity.player.attack.sweep", "entity.player.hurt", "entity.wither_skeleton.death"};
         case "Phantom Fisher" -> new String[]{"entity.phantom.ambient", "entity.fishing_bobber.throw", "entity.phantom.hurt", "entity.phantom.death"};
         case "Yeti" -> new String[]{"entity.polar_bear.warning", "entity.snow_golem.shoot", "entity.polar_bear.hurt", "entity.polar_bear.death"};
         case "Reindrake" -> new String[]{"entity.ender_dragon.growl", "entity.ender_dragon.shoot", "entity.ender_dragon.hurt", "entity.ender_dragon.growl"};
         case "Great White Shark" -> new String[]{"entity.player.splash.high_speed", "entity.dolphin.attack", "entity.player.hurt", "entity.player.death"};
         case "Blue Ringed Octopus" -> new String[]{"entity.glow_squid.ambient", "entity.squid.squirt", "entity.glow_squid.hurt", "entity.glow_squid.death"};
         case "Sea Emperor" -> new String[]{"entity.guardian.ambient", "entity.skeleton.shoot", "entity.skeleton.hurt", "entity.guardian.death"};
         case "Water Hydra" -> new String[]{"entity.zombie.ambient", "entity.player.attack.sweep", "entity.zombie.hurt", "entity.zombie.death"};
         case "Alligator" -> new String[]{"entity.player.splash", "entity.player.attack.strong", "entity.player.hurt", "entity.player.death"};
         default -> new String[]{"entity.armor_stand.place", "item.firecharge.use", "entity.armor_stand.hit", "entity.armor_stand.break"};
      };
   }

   /** Hai am Teich: Wasser plätschert, Pose zuckt, Biss, Flucht oder Sprung ins Gesicht. */
   private static void sharkCues(long t, int hits, long miss) {
      if (at(t, 300L, 100)) {
         snd("entity.fishing_bobber.splash", 1.0F, 0.8F);
         snd("ambient.underwater.enter", 1.0F, 0.4F);
      }
      for (int k = 0; k < 3; k++) {
         if (k > hits || k == hits && miss < 0L) {
            break;
         }
         if (at(t, MobScene.ATK[k] + 250L, 101 + k)) {
            snd("entity.fishing_bobber.splash", 1.3F, 0.5F);
         }
         if (at(t, MobScene.ATT[k] - 350L, 104 + k)) {
            snd("block.note_block.basedrum", 0.6F, 0.9F);
         }
         if (k < hits && at(t, MobScene.ATT[k], 111 + k)) {
            snd("entity.generic.splash", 1.0F + 0.1F * k, 0.9F);
            snd("entity.fishing_bobber.retrieve", 1.0F, 0.8F);
         }
      }
      if (miss >= 0L && at(t, miss + 100L, 115)) {
         snd("entity.dolphin.swim", 0.8F, 0.8F);
         snd("block.note_block.bass", 0.5F, 1.0F);
      }
      if (level >= 3) {
         if (at(t, MobScene.ATT[2] + 350L, 117)) {
            snd("entity.player.splash.high_speed", 0.9F, 1.0F);
            snd("entity.guardian.attack", 1.2F, 0.6F);
         }
         if (at(t, MobScene.finaleAt("Great White Shark"), 118)) {
            snd("entity.dolphin.attack", 0.6F, 1.0F);
            snd("entity.player.hurt", 0.8F, 1.0F);
            snd("entity.generic.explode", 1.6F, 0.4F);
         }
      }
   }

   /** Ton-Spur der Szene (Cue-Nummern ab 100). */
   private static void mobCues(long t) {
      String[] s = mobSounds();
      int hits = MobScene.hits(level);
      long miss = MobScene.missAt(level);
      if (creature.name().equals("Great White Shark")) {
         sharkCues(t, hits, miss);
         return;
      }
      // Auftauchen und Finale wie in FishStage
      boolean lava = MobScene.spec(creature.name()).env() == MobScene.LAVA;
      if (at(t, 430L, 120)) {
         snd("entity.generic.splash", 0.6F, 1.0F);
         snd(lava ? "item.bucket.empty_lava" : "entity.player.splash.high_speed", 0.7F, 1.0F);
      }
      if (level >= 3 && at(t, MobScene.ATT[2] + 550L, 127)) {
         snd("entity.firework_rocket.large_blast", 0.7F, 1.0F);
         snd("entity.firework_rocket.twinkle", 1.0F, 0.8F);
      }
      if (at(t, 150L, 100)) {
         snd(s[0], 0.9F, 0.9F);
         snd(MobScene.spec(creature.name()).env() == MobScene.LAVA ? "block.lava.pop" : "entity.player.splash.high_speed", 0.8F, 0.7F);
      }
      for (int k = 0; k < 3; k++) {
         long a = MobScene.ATK[k];
         boolean runs = (miss < 0L || a < miss) && (level < 3 || a < MobScene.dieAt());
         if (runs && at(t, a + 120L, 101 + k)) {
            snd(s[0], 1.2F + 0.1F * k, 0.45F);
         }
         long imp = MobScene.ATT[k];
         if (k < hits && at(t, imp, 111 + k)) {
            snd(s[1], 0.85F + 0.1F * k, 1.0F);
            snd("block.note_block.chime", 0.9F + 0.2F * k, 0.9F);
            snd("entity.experience_orb.pickup", 1.0F + 0.15F * k, 0.6F);
         }
         if (k == hits && miss >= 0L && at(t, imp, 115)) {
            snd("block.fire.extinguish", 0.8F, 0.7F);
            snd("block.note_block.bass", 0.5F, 1.0F);
         }
      }
      if (miss >= 0L && at(t, miss + 500L, 116)) {
         MobScene.Spec sp = MobScene.spec(creature.name());
         snd(sp.esc() == MobScene.VANISH ? "entity.enderman.teleport" : sp.esc() == MobScene.FLYAWAY ? "entity.ender_dragon.flap" : "entity.player.splash.high_speed", 0.9F, 0.8F);
      }
      if (level >= 3) {
         if (at(t, MobScene.ATT[2] + 560L, 117)) {
            snd(s[0], 1.0F, 0.9F);
            snd("ui.toast.challenge_complete", 1.0F, 0.6F);
         }
      }
   }

   /** Vollbild: Himmel, 3D-Szene, Namensschild mit Lebensbalken, Versuche, Schadenszahlen, HIT/MISS. */
   private static void mobScene(GuiGraphicsExtractor g, Font f, int sw, int sh, long t, long rv) {
      long end = MobScene.endAt(level);
      double fin = Math.min(1.0, t / 250.0);
      double fout = t > end - 150L ? Math.max(0.0, 1.0 - (t - end + 150L) / Math.max(1.0, rv - end + 150.0)) : 1.0;
      double vis = Math.max(0.0, Math.min(fin, fout));
      if (vis <= 0.0) {
         return;
      }
      int A = (int)(255 * vis);
      if (!net.skynet.slayer.FishReveal.draw(g, creature.name(), t, level, sw, sh, vis)) {
      MobScene.In in = new MobScene.In();
      in.t = t;
      in.seed = seed;
      in.sw = sw;
      in.sh = sh;
      in.alpha = A;
      in.mob = creature.name();
      in.level = level;
      MobScene.Frame fr = MobScene.frame(in);
      g.fillGradient(0, 0, sw, sh * 11 / 20, tint(fr.sky0, A), tint(fr.sky1, A));
      g.fill(0, sh * 11 / 20, sw, sh, tint(fr.fog, A));
      net.skynet.common.mesh.MeshGui.draw(g, fr.ops);
      if (fr.flash > 0.0) {
         g.fill(0, 0, sw, sh, tint(fr.flashRgb, (int)(255 * Math.min(1.0, fr.flash) * vis)));
      }
      }
      // Vignette
      g.fillGradient(0, 0, sw, sh / 4, tint(0x000000, A / 2), tint(0x000000, 0));
      g.fillGradient(0, sh * 3 / 4, sw, sh, tint(0x000000, 0), tint(0x000000, A / 2));
      MobScene.Spec sp = MobScene.spec(creature.name());
      int hits = MobScene.hits(level);
      long miss = MobScene.missAt(level);
      boolean dead = level >= 3 && t >= MobScene.ATT[2];
      // Aufgabe der Kreatur + drei Versuche
      String[] sc = scenario();
      String task = sc[1] + net.skynet.Fmt.tr(sc[2], sc[3]);
      g.text(f, task, sw / 2 - f.width(task) / 2, 26, tint(0xFFFFFF, A), true);
      for (int i = 0; i < 3; i++) {
         long at = MobScene.ATT[i];
         boolean on = t >= at && (i < hits || i == hits && miss >= 0L);
         String st = !on ? (miss >= 0L && i > hits && t >= miss ? "§8✖" : "§8" + sc[0]) : (i < hits ? sc[1] + "§l" + sc[0] : "§c§l✖");
         float pop = on ? (float)(1.0 + 0.7 * Math.max(0.0, 1.0 - (t - at) / 220.0)) : 1.0F;
         g.pose().pushMatrix();
         g.pose().translate(sw / 2.0F + (i - 1) * 18.0F, 44.0F);
         g.pose().scale(1.4F * pop, 1.4F * pop);
         g.text(f, st, -f.width(st) / 2, -4, tint(0xFFFFFF, A), true);
         g.pose().popMatrix();
      }
      // MISS / Tod
      if (miss >= 0L && t >= miss) {
         double e = (t - miss) / 1000.0;
         float pop = (float)(1.0 + 1.2 * Math.max(0.0, 1.0 - e / 0.18));
         float shake = (float)(Math.sin(t / 22.0) * 3.0 * Math.max(0.0, 1.0 - e / 0.5));
         String ms = "§c§l✖ " + net.skynet.Fmt.tr("DANEBEN", "MISS");
         g.pose().pushMatrix();
         g.pose().translate(sw / 2.0F + shake, sh * 0.36F);
         g.pose().scale(3.2F * pop, 3.2F * pop);
         g.text(f, ms, -f.width(ms) / 2, -4, tint(0xFFFFFF, A), true);
         g.pose().popMatrix();
         if (e > 0.35) {
            String what = switch (sp.esc()) {
               case MobScene.VANISH -> net.skynet.Fmt.tr("ist verschwunden", "vanished");
               case MobScene.FLYAWAY -> net.skynet.Fmt.tr("ist davongeflogen", "flew away");
               default -> net.skynet.Fmt.tr("ist abgetaucht", "got away");
            };
            String sub = "§7" + sp.name() + " " + what;
            g.text(f, sub, sw / 2 - f.width(sub) / 2, (int)(sh * 0.36F) + 22, tint(0xFFFFFF, (int)(A * Math.min(1.0, (e - 0.35) / 0.3))), true);
         }
      } else if (dead && t > MobScene.finaleAt(sp.name())) {
         double e = (t - MobScene.finaleAt(sp.name())) / 1000.0;
         String ks = MobScene.finaleText(sp.name());
         float pop = (float)(1.0 + 0.8 * Math.max(0.0, 1.0 - e / 0.2));
         g.pose().pushMatrix();
         g.pose().translate(sw / 2.0F, sh * 0.36F);
         g.pose().scale(2.6F * pop, 2.6F * pop);
         g.text(f, ks, -f.width(ks) / 2, -4, tint(0xFFFFFF, A), true);
         g.pose().popMatrix();
      }
   }

   /** Hypixel-Krit-Zahl: ✧, Ziffern im Farbverlauf weiß → gelb → gold → rot. */
   private static String crit(String n) {
      String[] cols = {"§f", "§f", "§e", "§6", "§c", "§c"};
      StringBuilder b = new StringBuilder("§f✧");
      int d = 0;
      for (char ch : n.toCharArray()) {
         b.append(cols[Math.min(cols.length - 1, d * cols.length / Math.max(1, n.length()))]).append(ch);
         d++;
      }
      return b.append("§c✧").toString();
   }

   // ---------- SNIPE: Titanoboa als 3D-Vollbild-Szene (BoaScene): Bayou-Fluss, die Boa taucht auf und schwimmt von dir weg,
   // liegt dann wie eine Linie im Fluss; das Fadenkreuz schießt Teil für Teil vom nahen Schwanz bis zum fernen Kopf –
   // die letzten drei Schüsse immer langsamer. Kein Jackpot = irgendwann ein Fehlschuss („MISS“), die Boa taucht ab.
   static final long SCOPE_AT = 1200L;
   static final long SHOT = 2000L;
   /** Schusszeitpunkte (Schwanz → Kopf); die letzten drei mit wachsender Pause zum Mitfiebern. */
   static final long[] SHOT_T = {2000L, 2450L, 2900L, 3350L, 3800L, 4550L, 5500L, 6750L};

   /** Treffer vor dem Fehlschuss: Jackpot alle 8 (7 Teile + Kopf), sonst 7 (Kopf verfehlt), 5 oder 3. */
   static int boaHits() {
      return level >= 3 ? 8 : level == 2 ? 7 : level == 1 ? 5 : 3;
   }

   /** Schüsse insgesamt (Treffer + evtl. der Fehlschuss). */
   static int shots() {
      return Math.min(8, boaHits() + 1);
   }

   /** Zeitpunkt, zu dem Teil j (0 = Kopf, 7 = Schwanzende) getroffen wird, sonst -1. */
   static long hitAt(int j) {
      int idx = 7 - j;
      return idx < boaHits() ? SHOT_T[idx] : -1L;
   }

   /** Fehlschuss: Zeitpunkt (-1 = keiner) und verfehltes Teil. */
   static long missAt() {
      return boaHits() >= 8 ? -1L : SHOT_T[boaHits()];
   }

   static int missPart() {
      return 7 - boaHits();
   }

   static long lastShot() {
      return SHOT_T[shots() - 1];
   }

   /** 3D gibt es für die Boa nicht mehr – alles läuft im Vollbild-Overlay. */
   private static void snipe(List<Pop3D.Actor> out, ClientLevel lv, long t) {
   }

   /** Titanoboa: echte 3D-Szene (BoaScene) im Vollbild, darüber Zielfernrohr, Zähler und Blitz. */
   private static void boaScene(GuiGraphicsExtractor g, Font f, int sw, int sh, long t, long rv) {
      double fin = Math.min(1.0, t / 250.0);
      long endShot = lastShot() + (missAt() >= 0L ? 1300L : 1000L);
      double fout = t > endShot ? Math.max(0.0, 1.0 - (t - endShot) / Math.max(1.0, rv - endShot)) : 1.0;
      double vis = Math.max(0.0, Math.min(fin, fout));
      if (vis <= 0.0) {
         return;
      }
      int A = (int)(255 * vis);
      BoaScene.In in = new BoaScene.In();
      in.t = t;
      in.seed = seed;
      in.sw = sw;
      in.sh = sh;
      in.alpha = A;
      in.scopeAt = SCOPE_AT;
      in.lastShot = lastShot();
      in.missAt = missAt();
      in.missPart = missPart();
      for (int j = 0; j <= 7; j++) {
         in.hit[j] = hitAt(j);
      }
      double stage = net.skynet.slayer.FishReveal.boa(g, t, in.hit, SCOPE_AT, lastShot(), missAt(), missPart(), sw, sh, vis);
      BoaScene.Frame fr = new BoaScene.Frame();
      if (stage >= 0.0) {
         fr.scope = stage;
         fr.headshot = hitAt(0) >= 0L && t >= hitAt(0);
         for (int k = 0; k < shots(); k++) {
            fr.armed |= t >= SHOT_T[k] - 260L && t < SHOT_T[k] + 60L;
         }
         for (int j = 1; j < 8; j++) {
            fr.hits += in.hit[j] >= 0L && t >= in.hit[j] ? 1 : 0;
         }
      } else {
      fr = BoaScene.frame(in);
      // Himmel (Dunst über dem Bayou), dann die 3D-Szene
      g.fillGradient(0, 0, sw, sh * 11 / 20, tint(BoaScene.SKY_TOP, A), tint(BoaScene.SKY_LOW, A));
      g.fill(0, sh * 11 / 20, sw, sh, tint(BoaScene.FOG, A));
      net.skynet.common.mesh.MeshGui.draw(g, fr.ops);
      // Lichtstrahlen durchs Blätterdach
      double ts = t / 1000.0;
      for (int i = 0; i < 4; i++) {
         float bx = (float)(sw * (0.12 + 0.26 * i) + 30 * Math.sin(ts * 0.3 + i));
         for (int y = 0; y < sh * 0.62; y += 4) {
            int x = (int)(bx + y * 0.42F);
            Boxes.add(x, y, x + 18 + y / 16, y + 4, tint(0xFFF4C8, (int)(A * (0.05 + 0.025 * Math.sin(ts * 1.2 + i)) * (1.0 - fr.scope))));
         }
         Boxes.flush(g);
      }
      }
      // Zielfernrohr: schwarzer Rand außerhalb des Kreises + Spyglass-Ring
      if (fr.scope > 0.01) {
         int sa = (int)(A * Math.min(1.0, fr.scope * 1.3));
         int R = (int)(sh * 0.47);
         int cx = sw / 2, cy = sh / 2;
         g.fill(0, 0, sw, Math.max(0, cy - R), tint(0x000000, sa));
         g.fill(0, cy + R, sw, sh, tint(0x000000, sa));
         for (int dy = -R; dy < R; ) {
            int hw = (int)Math.sqrt(Math.max(0, R * R - dy * dy));
            int e = dy + 1;
            while (e < R && (int)Math.sqrt(Math.max(0, R * R - e * e)) == hw) {
               e++; // gleich breite Zeilen zusammen
            }
            Boxes.add(0, cy + dy, cx - hw, cy + e, tint(0x000000, sa));
            Boxes.add(cx + hw, cy + dy, sw, cy + e, tint(0x000000, sa));
            dy = e;
         }
         Boxes.flush(g);
         g.blit(GuiPipeline.TEXTURED, SCOPE, cx - R, cy - R, 0.0F, 0.0F, 2 * R, 2 * R, 256, 256, 256, 256, tint(0xFFFFFF, sa));
         // Fadenkreuz: rot kurz vor dem Schuss
         int cc = tint(fr.armed ? 0xFF3030 : 0x101010, sa);
         int gap = 6;
         g.fill(cx - R, cy, cx - gap, cy + 1, cc);
         g.fill(cx + gap + 1, cy, cx + R, cy + 1, cc);
         g.fill(cx, cy - R, cx + 1, cy - gap, cc);
         g.fill(cx, cy + gap + 1, cx + 1, cy + R, cc);
         for (int k = 1; k <= 4; k++) {
            int o = k * R / 5;
            g.fill(cx - 2, cy + o, cx + 3, cy + o + 1, cc);
            g.fill(cx + o, cy - 2, cx + o + 1, cy + 3, cc);
            g.fill(cx - o, cy - 2, cx - o + 1, cy + 3, cc);
         }
         if (fr.armed) {
            g.fill(cx - 1, cy - 1, cx + 2, cy + 2, tint(0xFF3030, sa));
         }
      }
      // Leuchtspur jedes Schusses: vom Gewehr unten rechts zur Bildmitte (beim Fehlschuss knapp daneben)
      for (int k = 0; k < shots(); k++) {
         long st = SHOT_T[k];
         if (t >= st && t < st + 90L) {
            boolean miss = st == missAt();
            float e = (t - st) / 90.0F;
            float x0 = sw * 0.78F, y0 = sh * 1.02F, x1 = sw / 2.0F + (miss ? sh * 0.11F : 0), y1 = sh / 2.0F - (miss ? sh * 0.06F : 0);
            for (int s = 0; s < 14; s++) {
               float q = s / 14.0F;
               if (q > e + 0.35F || q < e - 0.35F) {
                  continue;
               }
               int x = (int)(x0 + (x1 - x0) * q), y = (int)(y0 + (y1 - y0) * q);
               int sz = Math.max(1, (int)(3 * (1 - q)) + 1);
               g.fill(x - sz, y - sz, x + sz, y + sz, tint(0xFFF2B0, (int)(A * (1 - Math.abs(q - e) / 0.35F))));
            }
         }
      }
      if (fr.flash > 0.0) {
         g.fill(0, 0, sw, sh, tint(0xFFFFFF, (int)(255 * fr.flash * vis)));
      }
      // Vignette oben
      g.fillGradient(0, 0, sw, sh / 5, tint(0x000000, A / 3), tint(0x000000, 0));
      long ma = missAt();
      boolean missed = ma >= 0L && t >= ma;
      String hs = fr.headshot ? "§c§lHEADSHOT!" : (t >= SCOPE_AT ? "§e§l" + fr.hits + "/7 §7" + net.skynet.Fmt.tr("Teile", "parts") : "");
      if (!hs.isEmpty()) {
         g.pose().pushMatrix();
         g.pose().translate(sw / 2.0F, 30.0F);
         g.pose().scale(1.5F, 1.5F);
         g.text(f, hs, -f.width(hs) / 2, 0, tint(0xFFFFFF, A), true);
         g.pose().popMatrix();
      }
      // Fehlschuss: großes „MISS“ mit Wackeln, darunter was es bedeutet
      if (missed) {
         double e = (t - ma) / 1000.0;
         float pop = (float)(1.0 + 1.2 * Math.max(0.0, 1.0 - e / 0.18));
         float shake = (float)(Math.sin(t / 22.0) * 3.0 * Math.max(0.0, 1.0 - e / 0.5));
         String ms = "§c§lMISS!";
         g.pose().pushMatrix();
         g.pose().translate(sw / 2.0F + shake, sh * 0.34F);
         g.pose().scale(3.2F * pop, 3.2F * pop);
         g.text(f, ms, -f.width(ms) / 2, -4, tint(0xFFFFFF, A), true);
         g.pose().popMatrix();
         if (e > 0.35) {
            String sub = net.skynet.Fmt.tr("§7Die Titanoboa ist abgetaucht – kein Titanoboa Shed", "§7The Titanoboa got away – no Titanoboa Shed");
            g.text(f, sub, sw / 2 - f.width(sub) / 2, (int)(sh * 0.34F) + 22, tint(0xFFFFFF, (int)(A * Math.min(1.0, (e - 0.35) / 0.3))), true);
         }
      } else if (fr.headshot && t - hitAt(0) > 300L) {
         String sub = "§6§l✦ Titanoboa Shed ✦";
         g.text(f, sub, sw / 2 - f.width(sub) / 2, 52, tint(0xFFFFFF, A), true);
      }
   }

   private static int tint(int rgb, int a) {
      return (a & 0xFF) << 24 | rgb & 0xFFFFFF;
   }


   // ---------- Dreher: Kopf der Kreatur steigt drehend auf und wird immer schneller
   private static void spinner(List<Pop3D.Actor> out, long t, ItemStack st, float fromY, float toY, float pitch) {
      double k = ease(t / 1600.0);
      double spin = 120.0 * t / 1000.0 + 900.0 * easeIn(t / 3600.0);
      float y = (float)(fromY + (toY - fromY) * k) - 0.25F;
      float pulse = (float)(1.0 + 0.08 * Math.sin(t / 90.0) * (t / 3600.0));
      float shake = t > 2800L ? (float)(Math.sin(t / 18.0) * 0.04) : 0.0F;
      out.add(new Pop3D.Actor(st, shake, y, -3.0F, (float)spin, pitch, 0.0F, 1.0F * pulse));
   }

   // ---------- JAWS: der Boden vor dir bricht auf, die Kreatur bricht aus den echten Blöcken hervor und springt dich an
   private static Vec3 eruptAt(ClientLevel lv) {
      Vec3 p = rel(4.0, 0.0, 0.0);
      return new Vec3(p.x, surface(lv, p.x, p.z), p.z);
   }

   private static void erupt(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack head = mob(vanilla("magma_block"));
      Vec3 g = eruptAt(lv);
      float yaw = (float)Math.toDegrees(Math.atan2(-(origin.x - g.x), origin.z - g.z));
      if (t < 2900L) {
         double k = ease((t - 900.0) / 900.0);
         float shake = (float)(Math.sin(t / 30.0) * 0.06 * (t < 900L ? t / 900.0 : 1.0));
         Vec3 p = g.add(side.scale(shake)).add(0.0, -0.8 + 1.9 * k + 0.08 * Math.sin(t / 150.0), 0.0);
         out.add(Pop3D.Actor.at(head, p, yaw + (float)(15.0 * Math.sin(t / 300.0)), 0.0F, 0.0F, 2.2F));
      } else {
         // Sprung zur Kamera
         double k = easeIn((t - 2900.0) / 600.0);
         float z = (float)(-4.0 + 3.2 * k);
         out.add(new Pop3D.Actor(head, 0.0F, (float)(-0.3 + 0.4 * Math.sin(k * Math.PI)), z, 0.0F, (float)(-20.0 * k), 0.0F, 1.1F));
      }
   }

   // ---------- REAPER: Kopf der Kreatur kommt langsam näher, Sense schneidet → wirbelt weg
   private static void reaper(List<Pop3D.Actor> out, long t) {
      double k = ease(t / 2800.0);
      float z = (float)(-9.0 + 6.0 * k);
      float yaw = (float)(40.0 * Math.sin(t / 700.0));
      float sc = 1.2F;
      if (t > 2900L) {
         double c = (t - 2900.0) / 600.0;
         yaw += (float)(1400.0 * c);
         z -= (float)(5.0 * c * c);
         sc *= (float)Math.max(0.0, 1.0 - c);
      }
      out.add(new Pop3D.Actor(mob(vanilla("wither_skeleton_skull")), 0.0F, -0.35F + (float)(0.05 * Math.sin(t / 400.0)), z, yaw, 0.0F, 0.0F, sc));
   }

   // ---------- SHARK: Flosse zieht durch die echten Blöcke/das Wasser um dich, Kreise werden enger – dann springt der Hai dich an
   private static Vec3 finAt(ClientLevel lv, long t) {
      double k = Math.min(1.0, t / 2700.0);
      double ang = t / 1000.0 * (1.6 + 2.4 * k * k) - 1.2;
      Vec3 c;
      double r;
      if (pond != null) {
         // im Wasser in der Nähe kreisen
         c = pond;
         r = pondR * (1.0 - 0.35 * k);
      } else {
         // sonst durch die Blöcke um dich herum (max. 4 Blöcke weit)
         c = origin.add(fwd.scale(0.6));
         r = 3.8 - 1.4 * k;
      }
      Vec3 p = c.add(fwd.scale(Math.cos(ang) * r)).add(side.scale(Math.sin(ang) * r));
      return new Vec3(p.x, surface(lv, p.x, p.z), p.z);
   }

   private static double finGround = Double.NaN;
   private static double hopFrom;
   private static double hopTo;
   private static long hopAt = -1L;
   private static final long HOP = 320L;

   /** Höhe der Flosse: folgt dem Boden; an einer Stufe springt sie im Bogen aus den Blöcken auf die neue Höhe. */
   private static double finY(ClientLevel lv, Vec3 p, long t) {
      double gy = p.y;
      if (Double.isNaN(finGround)) {
         finGround = gy;
      }
      if (Math.abs(gy - finGround) > 0.3 && (hopAt < 0L || t - hopAt > HOP)) {
         hopFrom = finGround;
         hopTo = gy;
         hopAt = t;
         dig(lv, new Vec3(p.x, Math.max(hopFrom, hopTo), p.z), 10);
         snd(isWater(lv, p.x, hopFrom, p.z) ? "entity.dolphin.jump" : "block.rooted_dirt.break", 1.1F, 0.6F);
      }
      finGround = gy;
      if (hopAt >= 0L && t - hopAt < HOP) {
         double k = (t - hopAt) / (double)HOP;
         return hopFrom + (hopTo - hopFrom) * k + Math.sin(k * Math.PI) * (0.6 + Math.abs(hopTo - hopFrom) * 0.5);
      }
      return gy;
   }

   private static void shark(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack fin = SbItems.forName("Shark Fin");
      if (fin == null) {
         fin = custom("shark_fin");
      }
      ItemStack head = mob(custom("shark_fin"));
      if (t < 2700L) {
         Vec3 p = finAt(lv, t);
         Vec3 q = finAt(lv, t + 40L);
         float yaw = (float)Math.toDegrees(Math.atan2(-(q.x - p.x), q.z - p.z));
         double y = finY(lv, p, t);
         out.add(Pop3D.Actor.at(fin, new Vec3(p.x, y + 0.1 + 0.05 * Math.sin(t / 120.0), p.z), yaw, 0.0F, (float)(8.0 * Math.sin(t / 200.0)), 1.6F));
      } else if (t < 3000L) {
         // taucht ab
         Vec3 p = finAt(lv, 2700L);
         double k = (t - 2700.0) / 300.0;
         out.add(Pop3D.Actor.at(fin, p.add(0.0, 0.25 - 0.9 * k, 0.0), 0.0F, 0.0F, 0.0F, 1.6F));
      } else {
         // Sprung aus dem Boden direkt auf dich zu
         double k = easeIn((t - 3000.0) / 650.0);
         float z = (float)(-6.0 + 5.2 * k);
         float y = (float)(-1.6 + 1.5 * Math.sin(Math.min(1.0, k * 1.3) * Math.PI * 0.6));
         out.add(new Pop3D.Actor(head, 0.0F, y, z, 0.0F, (float)(-35.0 + 30.0 * k), 0.0F, 1.2F));
      }
   }

   // ---------- TIDE: Wasser steigt aus dem Boden, die Kreatur reitet drehend auf einer Wassersäule hoch
   private static void tide(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      Vec3 g = eruptAt(lv);
      double k = ease(t / 2600.0);
      Vec3 p = g.add(0.0, -0.6 + 2.6 * k, 0.0);
      float yaw = (float)(90.0 * t / 1000.0 + 600.0 * easeIn(t / 3600.0));
      out.add(Pop3D.Actor.at(mob(vanilla("trident")), p, yaw, 0.0F, 0.0F, 2.0F));
   }

   /** Sprung aus der Welt direkt auf die Kamera (Kamera-Raum). */
   private static void lunge(List<Pop3D.Actor> out, ItemStack st, long t, long from, long dur, float startZ, float sc) {
      double k = easeIn((t - from) / (double)dur);
      float z = (float)(startZ + (-0.9 - startZ) * k);
      float y = (float)(-0.9 + 0.8 * Math.sin(Math.min(1.0, k * 1.2) * Math.PI * 0.6));
      out.add(new Pop3D.Actor(st, 0.0F, y, z, 0.0F, (float)(-30.0 + 30.0 * k), 0.0F, sc));
   }

   // ---------- METEOR (Ragnarok): stürzt brennend vom Himmel, schlägt vor dir ein, steigt aus dem Krater
   private static final long IMPACT = 1500L;

   private static Vec3 craterAt(ClientLevel lv) {
      Vec3 p = rel(4.5, 0.0, 0.0);
      return new Vec3(p.x, surface(lv, p.x, p.z), p.z);
   }

   private static void meteor(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack head = mob(vanilla("magma_block"));
      Vec3 g = craterAt(lv);
      if (t < IMPACT) {
         double k = easeIn(t / (double)IMPACT);
         Vec3 sky = g.add(side.scale(-7.0)).add(fwd.scale(4.0)).add(0.0, 16.0, 0.0);
         Vec3 p = sky.add(g.subtract(sky).scale(k));
         out.add(Pop3D.Actor.at(head, p, (float)(t * 0.9), (float)(t * 0.6), 0.0F, 1.8F));
      } else if (t < 3000L) {
         double k = ease((t - IMPACT - 500.0) / 1000.0);
         float shake = (float)(Math.sin(t / 25.0) * 0.05 * (1.0 - k));
         Vec3 p = g.add(side.scale(shake)).add(0.0, -0.9 + 2.0 * k, 0.0);
         out.add(Pop3D.Actor.at(head, p, faceMe(g) + (float)(10.0 * Math.sin(t / 200.0)), 0.0F, 0.0F, 2.2F));
      } else {
         lunge(out, head, t, 3000L, 550L, -4.5F, 1.1F);
      }
   }

   // ---------- GATOR (Alligator): schwimmt halb versunken im Zickzack heran, Todesrolle, schnappt zu
   private static Vec3 gatorAt(ClientLevel lv, long t) {
      double k = ease(Math.min(1.0, t / 2400.0));
      double front = 8.0 - 5.5 * k;
      double right = Math.sin(t / 380.0) * 1.6 * (1.0 - k * 0.7);
      if (pond != null) {
         Vec3 to = pond.subtract(origin);
         right += to.dot(side) * (1.0 - k);
      }
      Vec3 p = rel(Math.min(front, 4.5 + 3.5 * (1.0 - k)), Math.max(-3.5, Math.min(3.5, right)), 0.0);
      return new Vec3(p.x, surface(lv, p.x, p.z), p.z);
   }

   private static void gator(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack head = mob(vanilla("turtle_scute"));
      if (t < 2400L) {
         Vec3 p = gatorAt(lv, t);
         Vec3 q = gatorAt(lv, t + 60L);
         float yaw = (float)yawTo(p, q);
         out.add(Pop3D.Actor.at(head, p.add(0.0, -0.25 + 0.06 * Math.sin(t / 140.0), 0.0), yaw, 0.0F, (float)(10.0 * Math.sin(t / 180.0)), 1.9F));
      } else if (t < 3100L) {
         Vec3 p = gatorAt(lv, 2400L);
         double k = (t - 2400.0) / 700.0;
         out.add(Pop3D.Actor.at(head, p.add(0.0, 0.1 + 0.3 * Math.sin(k * Math.PI), 0.0), faceMe(p), 0.0F, (float)(1080.0 * ease(k)), 1.9F));
      } else {
         lunge(out, head, t, 3100L, 400L, -3.5F, 1.15F);
      }
   }

   // ---------- GEYSER (Plhlegblast): der Boden brodelt, ein Lava-Geysir schleudert die Kreatur hoch, sie fällt zurück und taucht wieder auf
   private static void geyser(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack head = mob(vanilla("magma_cream"));
      Vec3 g = eruptAt(lv);
      if (t < 1100L) {
         return;
      }
      if (t < 2700L) {
         double s = (t - 1100.0) / 1600.0;
         double h = 7.0 * 4.0 * s * (1.0 - s) - 0.8;
         out.add(Pop3D.Actor.at(head, g.add(0.0, h, 0.0), (float)(t * 0.7), (float)(t * 0.4), 0.0F, 2.0F));
      } else {
         double k = ease((t - 2900.0) / 700.0);
         out.add(Pop3D.Actor.at(head, g.add(0.0, -0.9 + 1.9 * k + 0.08 * Math.sin(t / 160.0), 0.0), faceMe(g), 0.0F, 0.0F, 2.1F));
      }
   }

   // ---------- SCUTTLE (Fiery Scuttler): krabbelt seitwärts im Halbkreis über den echten Boden, gräbt sich ein, platzt vor dir heraus
   private static Vec3 crabAt(ClientLevel lv, long t) {
      double ang = -1.3 + 2.6 * Math.min(1.0, t / 2600.0) + 0.15 * Math.sin(t / 90.0);
      double r = 3.4;
      Vec3 p = origin.add(fwd.scale(Math.cos(ang) * r)).add(side.scale(Math.sin(ang) * r));
      return new Vec3(p.x, surface(lv, p.x, p.z), p.z);
   }

   private static void scuttle(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack head = mob(vanilla("magma_block"));
      if (t < 2600L) {
         Vec3 p = crabAt(lv, t);
         // kleine Hüpfer; zweimal kurz eingegraben
         boolean under = (t > 900L && t < 1150L) || (t > 1800L && t < 2050L);
         double hop = under ? -0.7 : Math.abs(Math.sin(t / 70.0)) * 0.25;
         float yaw = faceMe(p) + 90.0F;
         out.add(Pop3D.Actor.at(head, p.add(0.0, hop, 0.0), yaw, 0.0F, (float)(12.0 * Math.sin(t / 70.0)), 1.6F));
      } else if (t < 3000L) {
         return;
      } else {
         // springt von unten ins Bild
         double k = ease((t - 3000.0) / 450.0);
         out.add(new Pop3D.Actor(head, 0.0F, (float)(-2.2 + 2.0 * k), -2.6F, (float)(720.0 * (1.0 - k)), 0.0F, 0.0F, 1.1F));
      }
   }

   // ---------- PHANTOM (Phantom Fisher): taucht flackernd an immer näheren Stellen um dich auf, zuletzt direkt vor dir
   private static final long[] PHANTOM_T = {200L, 900L, 1600L, 2300L};
   private static final double[] PHANTOM_D = {4.0, 3.4, 2.8, 2.3};

   private static Vec3 phantomAt(ClientLevel lv, int i) {
      double ang = Math.floorMod(seed * 7L + i * 131L, 628L) / 100.0;
      if (i == PHANTOM_T.length - 1) {
         ang = 0.0;
      }
      Vec3 p = origin.add(fwd.scale(Math.cos(ang) * PHANTOM_D[i])).add(side.scale(Math.sin(ang) * PHANTOM_D[i]));
      return new Vec3(p.x, surface(lv, p.x, p.z) + 1.0, p.z);
   }

   private static void phantom(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack head = mob(vanilla("phantom_membrane"));
      if (t >= 3000L) {
         double k = ease((t - 3000.0) / 300.0);
         float jit = (float)(Math.sin(t / 15.0) * 0.03);
         out.add(new Pop3D.Actor(head, jit, -0.25F, (float)(-2.2 + 0.6 * k), 0.0F, 0.0F, jit * 300.0F, 1.0F));
         return;
      }
      for (int i = PHANTOM_T.length - 1; i >= 0; i--) {
         long a = PHANTOM_T[i];
         long b = i + 1 < PHANTOM_T.length ? PHANTOM_T[i + 1] : 3000L;
         if (t >= a && t < b) {
            double in = ease((t - a) / 140.0);
            double flick = (t - a) % 260L < 30L ? 0.0 : 1.0;
            Vec3 p = phantomAt(lv, i).add(0.0, 0.1 * Math.sin(t / 200.0), 0.0);
            out.add(Pop3D.Actor.at(head, p, faceMe(p) + (float)(8.0 * Math.sin(t / 60.0)), 0.0F, 0.0F, (float)(1.7 * in * flick)));
         }
      }
   }

   // ---------- INK (Blue Ringed Octopus): steigt auf, acht Tentakel winden sich, spritzt dir Tinte ins Gesicht
   private static void ink(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack head = mob(vanilla("ink_sac"));
      ItemStack arm = DROP_HEADS.contains("octopus_tendril") ? head("octopus_tendril") : vanilla("glow_ink_sac");
      Vec3 g = pond != null ? new Vec3(pond.x, pond.y, pond.z) : eruptAt(lv);
      double k = ease(t / 1200.0);
      double puff = t > 2500L && t < 2800L ? Math.sin((t - 2500.0) / 300.0 * Math.PI) * 0.25 : 0.0;
      Vec3 c = g.add(0.0, -0.6 + 1.8 * k + 0.12 * Math.sin(t / 260.0), 0.0);
      float yaw = faceMe(c);
      out.add(Pop3D.Actor.at(head, c, yaw, 0.0F, 0.0F, (float)(1.8 * (1.0 + puff))));
      for (int i = 0; i < 8; i++) {
         double a = i * Math.PI / 4.0 + t / 900.0;
         double reach = 0.75 + 0.25 * Math.sin(t / 180.0 + i);
         Vec3 tp = c.add(Math.cos(a) * reach, -0.65 + 0.25 * Math.sin(t / 150.0 + i * 1.7), Math.sin(a) * reach);
         out.add(Pop3D.Actor.at(arm, tp, (float)Math.toDegrees(-a), (float)(40.0 * Math.sin(t / 200.0 + i)), 0.0F, (float)(0.75 * k)));
      }
   }

   // ---------- HYDRA (Water Hydra): drei Köpfe steigen nacheinander auf, wiegen sich auf Hälsen, schnappen der Reihe nach
   private static Vec3 hydraBase(ClientLevel lv, int i) {
      Vec3 c = pond != null ? pond : rel(4.0, 0.0, 0.0);
      Vec3 p = c.add(side.scale((i - 1) * 1.6)).add(fwd.scale(i == 1 ? 0.6 : 0.0));
      return new Vec3(p.x, surface(lv, p.x, p.z), p.z);
   }

   private static void hydra(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack head = mob(vanilla("prismarine_crystals"));
      if (t >= 3200L) {
         lunge(out, head, t, 3200L, 450L, -4.0F, 1.2F);
         return;
      }
      for (int i = 0; i < 3; i++) {
         long rise = 200L + i * 350L;
         if (t < rise) {
            continue;
         }
         double k = ease((t - rise) / 700.0);
         Vec3 b = hydraBase(lv, i);
         double sway = Math.sin(t / 320.0 + i * 2.1) * 0.35;
         long snap = 2000L + i * 400L;
         double bite = t >= snap && t < snap + 350L ? Math.sin((t - snap) / 350.0 * Math.PI) : 0.0;
         Vec3 top = b.add(side.scale(sway)).add(0.0, -0.8 + (2.4 + i % 2 * 0.4) * k, 0.0).add(origin.subtract(b).normalize().scale(1.4 * bite));
         // Hals aus Segmenten
         for (int j = 1; j <= 3; j++) {
            double f = j / 4.0;
            Vec3 n = b.add(top.subtract(b).scale(f)).add(side.scale(Math.sin(t / 320.0 + i * 2.1 + f) * 0.15));
            out.add(Pop3D.Actor.at(head, n, faceMe(n), 0.0F, 0.0F, (float)(0.9 * k)));
         }
         out.add(Pop3D.Actor.at(head, top, faceMe(top), (float)(-25.0 * bite), 0.0F, (float)(1.7 * k)));
      }
   }

   // ---------- DRAKE (Reindrake): kreist hoch am Himmel, stürzt im Sturzflug vor dir in den Boden, richtet sich auf
   private static Vec3 drakeAt(long t) {
      double a = t / 1000.0 * 2.2;
      return origin.add(fwd.scale(Math.cos(a) * 5.0 + 1.0)).add(side.scale(Math.sin(a) * 5.0)).add(0.0, 6.0 + Math.sin(t / 300.0) * 0.5, 0.0);
   }

   private static void drake(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack head = mob(vanilla("snow_block"));
      Vec3 g = craterAt(lv);
      if (t < 2300L) {
         Vec3 p = drakeAt(t);
         Vec3 q = drakeAt(t + 50L);
         out.add(Pop3D.Actor.at(head, p, (float)yawTo(p, q), 15.0F, (float)(-25.0), 1.8F));
      } else if (t < 2900L) {
         double k = easeIn((t - 2300.0) / 600.0);
         Vec3 a = drakeAt(2300L);
         Vec3 p = a.add(g.subtract(a).scale(k));
         out.add(Pop3D.Actor.at(head, p, (float)yawTo(a, g), (float)(60.0 * k), 0.0F, 1.8F));
      } else {
         double k = ease((t - 3000.0) / 500.0);
         Vec3 p = g.add(0.0, -0.5 + 1.6 * k, 0.0);
         out.add(Pop3D.Actor.at(head, p, faceMe(g), 0.0F, 0.0F, 2.1F));
      }
   }

   // ---------- ICE: die Kreatur steckt in einem Eisblock, der bekommt Risse und zerspringt
   private static void ice(List<Pop3D.Actor> out, long t) {
      int cracks = (t >= 900L ? 1 : 0) + (t >= 1700L ? 1 : 0) + (t >= 2400L ? 1 : 0);
      float sh = (float)(Math.sin(t / 22.0) * 0.012 * cracks);
      double k = ease(t / 500.0);
      float yaw = (float)(25.0 + 30.0 * Math.sin(t / 900.0));
      if (t < 3000L) {
         out.add(new Pop3D.Actor(mob(vanilla("snowball")), sh, -0.25F, -3.0F, yaw, 0.0F, sh * 200.0F, (float)(0.8 * k)));
         out.add(new Pop3D.Actor(vanilla("ice"), sh, -0.25F, -2.95F, yaw, 18.0F, sh * 200.0F, (float)(1.25 * k)));
      } else {
         // frei: brüllt dich kurz an
         double c = (t - 3000.0) / 600.0;
         out.add(new Pop3D.Actor(mob(vanilla("snowball")), 0.0F, -0.25F, (float)(-3.0 + 1.2 * ease(c)), 0.0F, 0.0F, 0.0F, 1.0F));
      }
   }

   // ---------- CASE: 3D-Walze – bei jeder halben Drehung ein anderes Item, bremst ab, landet auf dem Drop
   private static void reel(List<Pop3D.Actor> out, long t, long rv) {
      boolean tease = rv > 4000L;
      int turns = tease ? 9 : 7;
      double total = 360.0 * turns;
      double yaw = total * ease(t / (double)rv);
      int half = (int)Math.floor((yaw + 90.0) / 180.0);
      int finalHalf = (int)Math.floor((total + 90.0) / 180.0);
      ItemStack st;
      if (half >= finalHalf) {
         st = dropStack;
      } else if (tease && half == finalHalf - 1) {
         st = vanilla("nether_star");
      } else {
         st = iconFor(FILLER[(int)Math.floorMod(seed + half * 17L, (long)FILLER.length)], null);
      }
      if (half != lastHalf) {
         lastHalf = half;
         snd("ui.button.click", 1.5F + Math.min(0.5F, half * 0.02F), 0.3F);
      }
      float bob = (float)(0.04 * Math.sin(t / 200.0));
      out.add(new Pop3D.Actor(st, 0.0F, -0.25F + bob, -3.0F, (float)yaw, 0.0F, 0.0F, (float)(0.85 * ease(t / 350.0))));
   }

   // ------------------------------------------------------------------ HUD + Welt-Effekte (jeden Frame)

   public static void render(GuiGraphicsExtractor g) {
      if (style == null) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      net.skynet.common.Clip.draw();
      net.skynet.Safe.sceneUntil = System.nanoTime() + 200_000_000L;
      long t = now();
      long rv = revealAt();
      if (t >= rv + SLOT + HOLD) {
         net.skynet.common.Clip.end(mc.player != null && mc.level != null); // danach fliegt das Item weg
      }
      if (removeAt > 0L && System.currentTimeMillis() > removeAt) {
         cleanup();
      }
      if (t > rv + SLOT + HOLD + 600L || mc.player == null || mc.level == null) {
         style = null;
         net.skynet.common.Clip.end(false);
         cleanup();
         if (mc.player == null || mc.level == null) {
            NEXT.clear();
         }
         for (Object[] n = NEXT.poll(); n != null; n = NEXT.poll()) {
            if (System.currentTimeMillis() - (Long)n[3] < 60_000L) {
               start((SeaCreature)n[0], (String)n[1], (String)n[2]);
               break;
            }
         }
         return;
      }
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      Font f = mc.font;
      world(mc, t, rv);
      overlay(g, f, sw, sh, t, rv);
      if (t < rv && style != Style.TIKI && style != Style.SNIPE && !full()) {
         luck(g, f, sw, t, rv);
      }
      // kleine Kopfzeile während des Gambles
      if (t < rv + SLOT) {
         int a = (int)(255 * Math.min(1.0, t / 300.0));
         // nur die Kreatur – der Drop-Tier würde das Ergebnis vorab verraten
         String head = creature != null ? SeaCreature.COLOR[creature.rarity()] + "§l" + creature.name().toUpperCase(Locale.ROOT) : "§3§lFISHING DROP";
         g.text(f, head, sw / 2 - f.width(head) / 2, 12, Theme.alpha(-1, a), true);
      }
   }

   /** Szenario je Kreatur: {Symbol, Farbe, Aufgabe DE, Aufgabe EN}. Alle drei Versuche müssen klappen = Haupt-Drop. */
   private static String[] scenario() {
      return switch (style) {
         case STORM -> new String[]{"⚡", "§b", "Thunder muss 3 Blitze rufen", "Thunder must call 3 bolts"};
         case JAWS -> new String[]{"☢", "§a", "Jawbus muss 3× zuschlagen", "Jawbus must strike 3 times"};
         case REAPER -> new String[]{"☠", "§5", "3 Sensenhiebe müssen sitzen", "3 scythe swings must land"};
         case SHARK -> new String[]{"▼", "§c", "Der Hai muss 3× anbeißen", "The shark must bite 3 times"};
         case TIDE -> new String[]{"≈", "§3", "Der Emperor muss 3 Pfeile schießen", "The Emperor must fire 3 arrows"};
         case ICE -> new String[]{"❄", "§f", "Der Yeti muss 3 Brocken werfen", "The Yeti must throw 3 chunks"};
         case METEOR -> new String[]{"☄", "§6", "Ragnarok muss 3× aufschlagen", "Ragnarok must slam 3 times"};
         case GATOR -> new String[]{"▲", "§2", "3 Todesrollen müssen klappen", "3 death rolls must land"};
         case GEYSER -> new String[]{"♨", "§c", "3 Geysire müssen ausbrechen", "3 geysers must erupt"};
         case SCUTTLE -> new String[]{"✶", "§6", "Der Scuttler muss 3× Lava spucken", "The Scuttler must spit lava 3 times"};
         case PHANTOM -> new String[]{"☽", "§d", "Die Phantom-Angel muss 3× auswerfen", "The phantom rod must cast 3 times"};
         case INK -> new String[]{"●", "§9", "3 Tintenstöße müssen treffen", "3 ink bursts must hit"};
         case HYDRA -> new String[]{"✿", "§b", "3 Schwerthiebe müssen sitzen", "3 sword slashes must land"};
         case DRAKE -> new String[]{"✦", "§c", "3 Feuerstöße müssen treffen", "3 fire blasts must hit"};
         case TIKI -> new String[]{"☺", "§6", "Alle Tiki-Köpfe müssen sich umdrehen", "All Tiki heads must turn around"};
         default -> new String[]{"✦", "§6", "3 Sterne müssen leuchten", "3 stars must light up"};
      };
   }

   /** Drei Versuche nacheinander: Treffer leuchten, Nieten werden zum ✖. So viele Treffer, wie der Drop wert ist – alle drei nur beim Haupt-Drop. */
   private static void luck(GuiGraphicsExtractor g, Font f, int sw, long t, long rv) {
      String[] sc = scenario();
      String task = sc[1] + net.skynet.Fmt.tr(sc[2], sc[3]);
      g.text(f, task, sw / 2 - f.width(task) / 2, 44, Theme.alpha(-1, (int)(255 * Math.min(1.0, t / 400.0))), true);
      for (int i = 0; i < 3; i++) {
         long at = (long)(rv * (0.42 + 0.17 * i));
         boolean on = t >= at;
         boolean win = i < level;
         if (on && at(t, at, 50 + i)) {
            if (win) {
               snd("block.note_block.chime", 0.9F + 0.2F * i, 0.8F);
            } else {
               snd("block.note_block.bass", 0.6F, 0.8F);
            }
         }
         String st = on ? (win ? sc[1] + "§l" + sc[0] : "§4§l✖") : "§8" + sc[0];
         float pop = on ? (float)(1.0 + 0.6 * Math.max(0.0, 1.0 - (t - at) / 220.0)) : 1.0F;
         g.pose().pushMatrix();
         g.pose().translate(sw / 2.0F + (i - 1) * 16.0F, 30.0F);
         g.pose().scale(1.4F * pop, 1.4F * pop);
         g.text(f, st, -f.width(st) / 2, -4, -1, true);
         g.pose().popMatrix();
      }
   }

   private static void overlay(GuiGraphicsExtractor g, Font f, int sw, int sh, long t, long rv) {
      if (full()) {
         mobScene(g, f, sw, sh, t, rv);
         return;
      }
      if (style == Style.SNIPE) {
         boaScene(g, f, sw, sh, t, rv);
      }
      if (style == Style.STORM) {
         for (long b : new long[]{400L, 1100L, 1800L, 2900L}) {
            if (t >= b && t < b + 120L) {
               g.fill(0, 0, sw, sh, Theme.alpha(0xFFE6ECFF, (int)(110 * (1.0 - (t - b) / 120.0))));
            }
         }
      }
      if (style == Style.PHANTOM && t < rv) {
         // Spuk: Rand wird dunkel, kurzes Flackern bei jedem Erscheinen
         int a = (int)(150 * Math.min(1.0, t / 1500.0));
         int b = sh / 6;
         for (int i = 0; i < 6; i++) {
            int c = Theme.alpha(0xFF05000F, a * (6 - i) / 6);
            int o = b * i / 6;
            g.fill(0, o, sw, o + b / 6, c);
            g.fill(0, sh - o - b / 6, sw, sh - o, c);
            g.fill(o, 0, o + b / 6, sh, c);
            g.fill(sw - o - b / 6, 0, sw - o, sh, c);
         }
         for (long p : PHANTOM_T) {
            if (t >= p && t < p + 60L) {
               g.fill(0, 0, sw, sh, Theme.alpha(0xFF000000, 120));
            }
         }
      }
      if (style == Style.INK && t >= 2550L && t < rv) {
         // Tinte spritzt aufs Bild und läuft herunter
         double k = ease((t - 2550.0) / 250.0);
         double fade = Math.max(0.0, 1.0 - (t - 2900.0) / 700.0);
         Random r = new Random(seed);
         for (int i = 0; i < 14; i++) {
            int cx = (int)(sw * (0.15 + 0.7 * r.nextDouble()));
            int cy = (int)(sh * (0.15 + 0.6 * r.nextDouble()));
            int rad = (int)((sh * (0.06 + 0.1 * r.nextDouble())) * k);
            int drip = (int)(Math.max(0.0, t - 2800.0) / 1000.0 * sh * (0.1 + 0.2 * r.nextDouble()));
            int c = Theme.alpha(i % 4 == 0 ? 0xFF10204A : 0xFF06060C, (int)(235 * fade));
            g.fill(cx - rad, cy - rad / 2, cx + rad, cy + rad / 2, c);
            g.fill(cx - rad / 2, cy - rad, cx + rad / 2, cy + rad, c);
            g.fill(cx - rad / 6, cy, cx + rad / 6, cy + rad + drip, c);
         }
      }
      long biteT = switch (style) {
         case SHARK -> 3620L;
         case JAWS -> 3470L;
         case GATOR -> 3480L;
         case HYDRA -> 3620L;
         case METEOR -> 3520L;
         default -> -1L;
      };
      if (biteT > 0L && Math.abs(t - biteT) < 200L) {
         // Biss: roter Rand
         int a = (int)(170 * (1.0 - Math.abs(t - biteT) / 200.0));
         int c = Theme.alpha(0xFFB00000, Math.max(0, a));
         int b = sh / 9;
         g.fill(0, 0, sw, b, c);
         g.fill(0, sh - b, sw, sh, c);
         g.fill(0, b, b, sh - b, c);
         g.fill(sw - b, b, sw, sh - b, c);
      }
      if (style == Style.REAPER && t >= 2900L && t < 3250L) {
         // Sensen-Schnitt quer über den Bildschirm
         double k = ease((t - 2900.0) / 160.0);
         int a = (int)(255 * (1.0 - Math.max(0.0, (t - 3060.0) / 190.0)));
         int n = (int)(k * 60);
         for (int i = 0; i < n; i++) {
            float x = sw * 0.15F + i * sw * 0.7F / 60.0F;
            float y = sh * 0.75F - i * sh * 0.5F / 60.0F;
            g.fill((int)x, (int)y - 1, (int)x + Math.max(2, sw / 60), (int)y + 2, Theme.alpha(0xFFE8E0FF, a));
         }
      }
      if (t >= rv + SLOT && t < rv + SLOT + 160L) {
         g.fill(0, 0, sw, sh, Theme.alpha(-1, (int)(90 * (1.0 - (t - rv - SLOT) / 160.0))));
      }
   }

   /** Echte Effekte in der Welt um den Spieler. */
   private static void world(Minecraft mc, long t, long rv) {
      LocalPlayer p = mc.player;
      ClientLevel lv = mc.level;
      Vec3 pos = p.position();
      Vec3 look = p.getLookAngle();
      Random r = new Random();
      if (at(t, 0L, 0)) {
         mc.particleEngine.createTrackingEmitter(p, ParticleTypes.TOTEM_OF_UNDYING, 12);
      }
      if (full()) {
         mobCues(t);
         finaleFx(mc, t, rv);
         return;
      }
      switch (style) {
         case TIKI -> {
            // Turm bricht vor dir aus dem Boden
            Vec3 g = rel(3.0, 0.0, 0.0);
            g = new Vec3(g.x, surface(lv, g.x, g.z), g.z);
            if (t < 600L) {
               dig(lv, g, 3);
               digSound(lv, g);
            }
            for (int i = 0; i < 3; i++) {
               if (at(t, TIKI_STOP[i], 1 + i)) {
                  snd("block.wood.place", 0.8F, 1.0F);
                  if (i < level) {
                     snd("block.note_block.bell", 0.8F + 0.25F * i, 1.0F);
                     ring(lv, pos, ParticleTypes.HAPPY_VILLAGER, 14, 1.2, 1.0);
                  } else {
                     snd("block.note_block.bass", 0.5F, 1.0F);
                     ring(lv, pos, ParticleTypes.SMOKE, 10, 1.2, 1.0);
                  }
               }
            }
            if (level >= 3 && at(t, 3800L, 4)) {
               snd("entity.evoker.prepare_summon", 1.4F, 0.8F);
               ring(lv, pos, ParticleTypes.TOTEM_OF_UNDYING, 40, 1.4, 1.2);
            }
         }
         case SNIPE -> {
            if (at(t, 120L, 4)) {
               snd("entity.player.splash.high_speed", 0.6F, 0.9F);
               snd("ambient.underwater.exit", 0.8F, 0.8F);
            }
            if (at(t, 250L, 3)) {
               snd("entity.cat.hiss", 0.55F, 0.9F);
            }
            if (at(t, 1600L, 5)) {
               snd("entity.cat.hiss", 0.45F, 1.0F);
            }
            if (at(t, lastShot() + 320L, 6)) {
               snd("item.spyglass.stop_using", 1.0F, 1.0F);
            }
            for (int j = 7; j >= 0; j--) {
               long ha = hitAt(j);
               if (ha >= 0L && at(t, ha + 420L, 40 + (7 - j))) {
                  snd("entity.generic.splash", 0.9F + 0.05F * j, 0.5F);
               }
            }
            if (at(t, SCOPE_AT, 1)) {
               snd("item.spyglass.use", 1.0F, 1.0F);
            }
            for (int j = 7; j >= 0; j--) {
               long ha = hitAt(j);
               if (ha >= 0L && at(t, ha, 54 + (7 - j))) {
                  snd("item.crossbow.shoot", 0.8F + 0.05F * (7 - j), 0.7F);
                  snd(j == 0 ? "entity.firework_rocket.large_blast" : "entity.arrow.hit_player", j == 0 ? 0.8F : 1.2F, 0.8F);
               }
            }
            if (at(t, SHOT, 2)) {
               snd("item.crossbow.shoot", 0.7F, 1.0F);
               snd("entity.firework_rocket.blast", 0.8F, 1.0F);
            }
            // Spannung vor den letzten drei Schüssen: Herzschlag
            for (int k = 5; k < shots(); k++) {
               for (int b = 1; b <= 2; b++) {
                  if (at(t, SHOT_T[k] - 260L * b, 70 + k * 2 + b)) {
                     snd("block.note_block.basedrum", 0.6F, 0.9F);
                  }
               }
            }
            long ma = missAt();
            if (ma >= 0L && at(t, ma, 66)) {
               snd("item.crossbow.shoot", 0.8F, 0.8F);
               snd("entity.arrow.hit", 1.6F, 0.6F);
               snd("block.note_block.bass", 0.5F, 1.0F);
            }
            if (ma >= 0L && at(t, ma + 450L, 67)) {
               snd("entity.player.splash.high_speed", 0.6F, 1.0F);
               snd("entity.cat.hiss", 0.4F, 0.9F);
            }
         }
         case STORM -> {
            long[] bolts = {400L, 1100L, 1800L, 2900L};
            for (int i = 0; i < bolts.length; i++) {
               if (at(t, bolts[i], 1 + i)) {
                  boolean last = i == bolts.length - 1;
                  double ang = (last ? 0.0 : (r.nextDouble() - 0.5) * 2.6);
                  double d = last ? 5.0 : 7.0 + r.nextDouble() * 6.0;
                  Vec3 h = rel(Math.cos(ang) * d, Math.sin(ang) * d, 0.0);
                  Vec3 gp = new Vec3(h.x, surface(lv, h.x, h.z), h.z);
                  lightning(lv, gp.x, gp.y, gp.z);
                  dig(lv, gp, 25);
                  burst(lv, gp.add(0.0, 0.3, 0.0), ParticleTypes.FLAME, 8, 1.0);
               }
            }
            if (t < rv && r.nextFloat() < 0.4F) {
               burst(lv, p.getEyePosition(), ParticleTypes.ELECTRIC_SPARK, 2, 1.4);
            }
         }
         case JAWS -> {
            Vec3 g = eruptAt(lv);
            if (t < 1800L) {
               // Boden bebt und bricht auf
               dig(lv, g.add(side.scale((r.nextDouble() - 0.5) * 2.0)), t < 900L ? 2 : 5);
               digSound(lv, g);
            }
            if (at(t, 150L, 1)) {
               snd("entity.ravager.roar", 0.7F, 0.6F);
            }
            if (at(t, 900L, 2)) {
               snd("entity.generic.explode", 0.7F, 0.8F);
               dig(lv, g, 40);
               burst(lv, g.add(0.0, 0.5, 0.0), ParticleTypes.LAVA, 14, 1.5);
            }
            if (at(t, 300L, 5)) {
               for (int i = 0; i < 12; i++) {
                  double ang = i * Math.PI * 2 / 12;
                  fang(lv, pos.x + Math.cos(ang) * 2.6, pos.y, pos.z + Math.sin(ang) * 2.6, (float)Math.toDegrees(ang));
               }
            }
            for (int i = 0; i < 12; i++) {
               if (at(t, 1000L + i * 90L, 6 + i)) {
                  bite(i);
               }
            }
            if (t < rv && r.nextFloat() < 0.35F) {
               ring(lv, pos, ParticleTypes.FLAME, 2, 2.0, 0.1);
            }
            if (at(t, 3300L, 27)) {
               cleanup();
            }
            if (at(t, 3400L, 28)) {
               snd("entity.ravager.attack", 0.8F, 1.0F);
            }
         }
         case REAPER -> {
            if (t < rv) {
               double a = t / 140.0;
               for (int k = 0; k < 2; k++) {
                  double aa = a + k * Math.PI;
                  lv.addParticle(ParticleTypes.SOUL_FIRE_FLAME, pos.x + Math.cos(aa) * 1.3, pos.y + (t % 1800L) / 1800.0 * 2.4, pos.z + Math.sin(aa) * 1.3, 0, 0.01, 0);
               }
               // Seelen steigen aus dem Boden ringsum
               if (r.nextFloat() < 0.5F) {
                  double aa = r.nextDouble() * Math.PI * 2;
                  double dd = 2.0 + r.nextDouble() * 4.0;
                  Vec3 gp = new Vec3(pos.x + Math.cos(aa) * dd, 0.0, pos.z + Math.sin(aa) * dd);
                  gp = new Vec3(gp.x, surface(lv, gp.x, gp.z), gp.z);
                  lv.addParticle(ParticleTypes.SOUL, gp.x, gp.y + 0.1, gp.z, 0.0, 0.05, 0.0);
                  dig(lv, gp, 1);
               }
            }
            if (at(t, 300L, 1)) {
               snd("entity.wither.ambient", 1.3F, 0.5F);
            }
            if (at(t, 2900L, 2)) {
               snd("entity.player.attack.sweep", 0.6F, 1.0F);
               snd("entity.player.attack.crit", 0.6F, 1.0F);
               Vec3 c = p.getEyePosition().add(look.scale(2.0));
               lv.addParticle(ParticleTypes.SWEEP_ATTACK, c.x, c.y - 0.2, c.z, 0, 0, 0);
            }
         }
         case SHARK -> {
            if (t < 2700L) {
               Vec3 fp = finAt(lv, t);
               dig(lv, fp, 2);
               digSound(lv, fp);
            }
            if (at(t, 2700L, 1)) {
               snd("entity.player.splash.high_speed", 0.9F, 1.0F);
               dig(lv, finAt(lv, 2700L), 30);
            }
            if (at(t, 3000L, 2)) {
               // Sprung: Boden vor dir platzt auf
               Vec3 gp = rel(3.0, 0.0, 0.0);
               gp = new Vec3(gp.x, surface(lv, gp.x, gp.z), gp.z);
               dig(lv, gp, 45);
               snd("entity.generic.splash", 0.8F, 1.0F);
            }
            if (at(t, 3550L, 3)) {
               snd("entity.evoker_fangs.attack", 0.7F, 1.0F);
               snd("entity.player.hurt", 1.0F, 0.6F);
            }
         }
         case TIDE -> {
            Vec3 g = eruptAt(lv);
            if (t < rv) {
               for (int i = 0; i < 3; i++) {
                  lv.addParticle(new net.minecraft.core.particles.BubbleColumnUpParticleOptions(0.0F), g.x + (r.nextDouble() - 0.5) * 1.2, g.y + r.nextDouble() * 2.5, g.z + (r.nextDouble() - 0.5) * 1.2, 0.0, 0.2, 0.0);
               }
               lv.addParticle(ParticleTypes.SPLASH, g.x + (r.nextDouble() - 0.5) * 1.5, g.y + 0.2, g.z + (r.nextDouble() - 0.5) * 1.5, 0.0, 0.3, 0.0);
               if (t < 1500L) {
                  dig(lv, g, 2);
                  digSound(lv, g);
               }
            }
            if (at(t, 2900L, 1)) {
               snd("block.conduit.activate", 1.0F, 1.0F);
            }
         }
         case ICE -> {
            // Frost kriecht über den echten Boden ringsum
            if (t < 3000L) {
               double rad = 1.0 + 6.0 * Math.min(1.0, t / 2500.0);
               for (int i = 0; i < 3; i++) {
                  double aa = r.nextDouble() * Math.PI * 2;
                  Vec3 gp = new Vec3(pos.x + Math.cos(aa) * rad, 0.0, pos.z + Math.sin(aa) * rad);
                  gp = new Vec3(gp.x, surface(lv, gp.x, gp.z), gp.z);
                  lv.addParticle(ParticleTypes.SNOWFLAKE, gp.x, gp.y + 0.1, gp.z, 0.0, 0.02, 0.0);
                  lv.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), gp.x, gp.y + 0.05, gp.z, 0.0, 0.05, 0.0);
               }
            }
            if (t < rv && r.nextFloat() < 0.6F) {
               burst(lv, p.getEyePosition().add(0, 0.8, 0), ParticleTypes.SNOWFLAKE, 2, 2.5);
            }
            BlockParticleOption icep = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState());
            long[] cr = {900L, 1700L, 2400L};
            for (int i = 0; i < 3; i++) {
               if (at(t, cr[i], 1 + i)) {
                  snd("block.glass.hit", 1.0F + 0.15F * i, 1.0F);
                  burst(lv, p.getEyePosition().add(look.scale(2.5)), icep, 10, 0.5);
               }
            }
            if (at(t, 3000L, 4)) {
               snd("block.glass.break", 0.8F, 1.0F);
               snd("entity.polar_bear.warning", 0.8F, 1.0F);
               burst(lv, p.getEyePosition().add(look.scale(2.5)), icep, 60, 1.0);
            }
         }
         case METEOR -> {
            Vec3 g = craterAt(lv);
            if (t < IMPACT) {
               double k = easeIn(t / (double)IMPACT);
               Vec3 sky = g.add(side.scale(-7.0)).add(fwd.scale(4.0)).add(0.0, 16.0, 0.0);
               Vec3 h = sky.add(g.subtract(sky).scale(k));
               burst(lv, h, ParticleTypes.FLAME, 4, 0.6);
               burst(lv, h, ParticleTypes.LARGE_SMOKE, 2, 0.6);
            }
            if (at(t, 100L, 1)) {
               snd("entity.blaze.shoot", 0.5F, 1.0F);
            }
            if (at(t, IMPACT, 2)) {
               snd("entity.generic.explode", 0.6F, 1.0F);
               snd("entity.wither.break_block", 0.7F, 0.6F);
               lv.addParticle(ParticleTypes.EXPLOSION_EMITTER, g.x, g.y + 0.5, g.z, 0, 0, 0);
               dig(lv, g, 60);
               for (int i = 0; i < 16; i++) {
                  double a = i * Math.PI / 8.0;
                  Vec3 rp = new Vec3(g.x + Math.cos(a) * 1.8, 0.0, g.z + Math.sin(a) * 1.8);
                  rp = new Vec3(rp.x, surface(lv, rp.x, rp.z), rp.z);
                  dig(lv, rp, 4);
                  lv.addParticle(ParticleTypes.FLAME, rp.x, rp.y + 0.1, rp.z, 0.0, 0.05, 0.0);
               }
            }
            if (t > IMPACT && t < rv && r.nextFloat() < 0.6F) {
               ring(lv, g, ParticleTypes.FLAME, 1, 1.4, 0.05);
               lv.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, g.x, g.y + 0.2, g.z, 0.0, 0.07, 0.0);
            }
            if (at(t, 3000L, 3)) {
               snd("entity.ravager.roar", 0.9F, 0.8F);
            }
         }
         case GATOR -> {
            if (t < 2400L) {
               Vec3 gp = gatorAt(lv, t);
               dig(lv, gp, 2);
               digSound(lv, gp);
            }
            if (at(t, 2400L, 1)) {
               snd("entity.player.splash.high_speed", 0.7F, 1.0F);
               dig(lv, gatorAt(lv, 2400L), 30);
            }
            if (at(t, 3100L, 2)) {
               snd("entity.evoker_fangs.attack", 0.6F, 1.0F);
            }
            if (at(t, 3450L, 3)) {
               snd("entity.player.hurt", 1.0F, 0.6F);
            }
         }
         case GEYSER -> {
            Vec3 g = eruptAt(lv);
            if (t < 1100L) {
               burst(lv, g.add(0.0, 0.1, 0.0), ParticleTypes.LAVA, 1, 0.8);
               lv.addParticle(ParticleTypes.SMOKE, g.x + (r.nextDouble() - 0.5), g.y + 0.1, g.z + (r.nextDouble() - 0.5), 0.0, 0.05, 0.0);
               dig(lv, g, 1);
               digSound(lv, g);
            }
            if (at(t, 1100L, 1)) {
               snd("block.lava.extinguish", 0.6F, 1.0F);
               snd("entity.generic.explode", 1.2F, 0.6F);
               dig(lv, g, 40);
            }
            if (t >= 1100L && t < 2300L) {
               for (int i = 0; i < 4; i++) {
                  double h = r.nextDouble() * 6.0;
                  lv.addParticle(i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.LAVA, g.x + (r.nextDouble() - 0.5) * 0.6, g.y + h, g.z + (r.nextDouble() - 0.5) * 0.6, 0.0, 0.3, 0.0);
               }
            }
            if (at(t, 2650L, 2)) {
               snd("block.lava.pop", 0.6F, 1.0F);
               dig(lv, g, 25);
            }
         }
         case SCUTTLE -> {
            if (t < 2600L) {
               Vec3 cp = crabAt(lv, t);
               lv.addParticle(ParticleTypes.FLAME, cp.x, cp.y + 0.05, cp.z, 0.0, 0.02, 0.0);
               boolean under = (t > 900L && t < 1150L) || (t > 1800L && t < 2050L);
               if (under || r.nextFloat() < 0.3F) {
                  dig(lv, cp, under ? 4 : 1);
               }
               if (r.nextFloat() < 0.25F) {
                  snd("entity.spider.step", 1.6F, 0.3F);
               }
            }
            if (at(t, 2600L, 1)) {
               snd("block.gravel.break", 0.8F, 1.0F);
               dig(lv, crabAt(lv, 2600L), 25);
            }
            if (at(t, 3000L, 2)) {
               Vec3 gp = rel(2.0, 0.0, 0.0);
               gp = new Vec3(gp.x, surface(lv, gp.x, gp.z), gp.z);
               dig(lv, gp, 40);
               burst(lv, gp.add(0.0, 0.4, 0.0), ParticleTypes.FLAME, 20, 1.2);
               snd("entity.magma_cube.jump", 0.8F, 1.0F);
            }
         }
         case PHANTOM -> {
            for (int i = 0; i < PHANTOM_T.length; i++) {
               if (at(t, PHANTOM_T[i], 1 + i)) {
                  Vec3 pp = phantomAt(lv, i);
                  burst(lv, pp, ParticleTypes.SOUL, 14, 1.0);
                  burst(lv, pp, ParticleTypes.REVERSE_PORTAL, 20, 1.2);
                  dig(lv, new Vec3(pp.x, pp.y - 1.0, pp.z), 6);
                  snd("entity.enderman.teleport", 0.6F + 0.1F * i, 0.8F);
               }
            }
            if (at(t, 3000L, 6)) {
               snd("entity.phantom.bite", 0.7F, 1.0F);
               snd("entity.vex.charge", 0.6F, 1.0F);
            }
            if (t < rv && r.nextFloat() < 0.5F) {
               ring(lv, pos, ParticleTypes.SCULK_SOUL, 1, 2.5, 0.2);
            }
         }
         case INK -> {
            Vec3 g = pond != null ? pond : eruptAt(lv);
            if (t < 1200L) {
               dig(lv, g, 2);
               digSound(lv, g);
            }
            if (t < rv && r.nextFloat() < 0.5F) {
               lv.addParticle(ParticleTypes.BUBBLE, g.x + (r.nextDouble() - 0.5), g.y + 0.3, g.z + (r.nextDouble() - 0.5), 0.0, 0.1, 0.0);
            }
            if (at(t, 2500L, 1)) {
               snd("entity.squid.squirt", 0.7F, 1.0F);
               Vec3 c = p.getEyePosition().add(look.scale(1.5));
               for (int i = 0; i < 40; i++) {
                  lv.addParticle(ParticleTypes.SQUID_INK, c.x, c.y, c.z, (r.nextDouble() - 0.5) * 0.4, (r.nextDouble() - 0.5) * 0.4, (r.nextDouble() - 0.5) * 0.4);
               }
            }
         }
         case HYDRA -> {
            for (int i = 0; i < 3; i++) {
               Vec3 b = hydraBase(lv, i);
               long rise = 200L + i * 350L;
               if (at(t, rise, 1 + i)) {
                  dig(lv, b, 30);
                  snd("entity.player.splash", 0.7F + 0.15F * i, 1.0F);
               }
               if (t > rise && t < 3200L && r.nextFloat() < 0.4F) {
                  dig(lv, b, 1);
                  lv.addParticle(ParticleTypes.FALLING_WATER, b.x + (r.nextDouble() - 0.5) * 0.4, b.y + 1.0 + r.nextDouble(), b.z + (r.nextDouble() - 0.5) * 0.4, 0, 0, 0);
               }
               if (at(t, 2000L + i * 400L, 5 + i)) {
                  snd("entity.elder_guardian.ambient", 1.2F + 0.15F * i, 0.6F);
               }
            }
         }
         case DRAKE -> {
            if (t < 2900L) {
               Vec3 h = t < 2300L ? drakeAt(t) : drakeAt(2300L).add(craterAt(lv).subtract(drakeAt(2300L)).scale(easeIn((t - 2300.0) / 600.0)));
               burst(lv, h, ParticleTypes.SNOWFLAKE, 3, 0.8);
               if (r.nextFloat() < 0.15F) {
                  snd("entity.ender_dragon.flap", 1.3F, 0.4F);
               }
            }
            if (at(t, 2300L, 1)) {
               snd("entity.phantom.swoop", 0.7F, 1.0F);
            }
            if (at(t, 2900L, 2)) {
               Vec3 g = craterAt(lv);
               snd("block.snow.break", 0.6F, 1.0F);
               snd("entity.generic.explode", 1.4F, 0.5F);
               dig(lv, g, 50);
               burst(lv, g.add(0.0, 0.5, 0.0), new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), 60, 2.5);
            }
            if (t < rv && r.nextFloat() < 0.5F) {
               burst(lv, p.getEyePosition().add(0, 1.5, 0), ParticleTypes.SNOWFLAKE, 2, 4.0);
            }
         }
         default -> {
         }
      }
      finaleFx(mc, t, rv);
   }

   /** Finale (alle Stile, auch Vollbild-Szenen): Totem-Sound, Totem-Partikel, Feuerwerk, Titel mit dem Item-Namen. */
   private static void finaleFx(Minecraft mc, long t, long rv) {
      LocalPlayer p = mc.player;
      ClientLevel lv = mc.level;
      Vec3 look = p.getLookAngle();
      if (at(t, rv + SLOT, 150)) { // eigene Cue: 40–47 belegt die Titanoboa
         snd("item.totem.use", 1.0F, 0.9F);
         snd("entity.player.levelup", 1.2F, 0.6F);
         mc.particleEngine.createTrackingEmitter(p, ParticleTypes.TOTEM_OF_UNDYING, 40);
         int c1 = accentRgb();
         Vec3 lf = new Vec3(look.x, 0.0, look.z);
         lf = lf.lengthSqr() < 1.0E-4 ? fwd : lf.normalize();
         Vec3 sd = new Vec3(-lf.z, 0.0, lf.x);
         Vec3 front = p.getEyePosition().add(lf.scale(5.0));
         for (int i = 0; i < 3; i++) {
            Vec3 fp = front.add(sd.scale((i - 1) * 2.2)).add(0.0, 1.0 + (i == 1 ? 0.8 : 0.0), 0.0);
            net.skynet.compat.Mc.fireworks(lv, fp, List.of(new FireworkExplosion(i == 1 ? FireworkExplosion.Shape.STAR : FireworkExplosion.Shape.LARGE_BALL,
               IntList.of(c1, 0xFFFFFF), IntList.of(0xFFD700), true, true)));
         }
         String name = net.skynet.common.DropLog.color(tier) + "§l" + item;
         String sub = (creature != null ? SeaCreature.COLOR[creature.rarity()] + creature.name() + " §8· " : "") + "§7" + tier;
         net.skynet.common.Fx.title(name, sub, 50);
      }
   }

   private static int accentRgb() {
      return switch (net.skynet.common.DropLog.color(tier)) {
         case "§d" -> 0xFF55FF;
         case "§c" -> 0xFF5555;
         case "§5" -> 0xAA00AA;
         case "§6" -> 0xFFAA00;
         case "§9" -> 0x5555FF;
         default -> 0x55FF55;
      };
   }

   private static void ring(ClientLevel lv, Vec3 c, ParticleOptions p, int n, double r, double y) {
      Random rr = new Random();
      for (int i = 0; i < n; i++) {
         double a = rr.nextDouble() * Math.PI * 2;
         lv.addParticle(p, c.x + Math.cos(a) * r, c.y + y + rr.nextDouble() * 0.3, c.z + Math.sin(a) * r, 0.0, 0.05, 0.0);
      }
   }

   private static void burst(ClientLevel lv, Vec3 c, ParticleOptions p, int n, double spread) {
      Random rr = new Random();
      for (int i = 0; i < n; i++) {
         lv.addParticle(p, c.x + (rr.nextDouble() - 0.5) * spread, c.y + (rr.nextDouble() - 0.5) * spread, c.z + (rr.nextDouble() - 0.5) * spread,
            (rr.nextDouble() - 0.5) * 0.2, rr.nextDouble() * 0.15, (rr.nextDouble() - 0.5) * 0.2);
      }
   }

   /** Rein optischer Blitz nur bei dir (kein Server, kein Schaden). */
   private static void lightning(ClientLevel lv, double x, double y, double z) {
      LightningBolt b = new LightningBolt(EntityTypes.LIGHTNING_BOLT, lv);
      b.setPos(x, y, z);
      b.setVisualOnly(true);
      spawn(lv, b, 2500L);
   }

   /** Evoker-Kiefer nur bei dir (rein optisch). */
   private static void fang(ClientLevel lv, double x, double y, double z, float yaw) {
      EvokerFangs f = new EvokerFangs(EntityTypes.EVOKER_FANGS, lv);
      f.setPos(x, y, z);
      f.setYRot(yaw);
      spawn(lv, f, 3500L);
   }

   private static void bite(int idx) {
      int n = 0;
      for (Entity e : SPAWNED) {
         if (e instanceof EvokerFangs f) {
            if (n == idx) {
               f.handleEntityEvent((byte)4);
               return;
            }
            n++;
         }
      }
   }

   private static void spawn(ClientLevel lv, Entity e, long life) {
      e.setId(nextId--);
      if (nextId < -0x5FFFFF) {
         nextId = -0x5C0000;
      }
      lv.addEntity(e);
      SPAWNED.add(e);
      removeAt = Math.max(removeAt, System.currentTimeMillis() + life);
   }

   /** Alle optischen Effekt-Entities wieder entfernen. */
   static void cleanup() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         for (Entity e : SPAWNED) {
            if (!e.isRemoved()) {
               mc.level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
            }
         }
      }
      SPAWNED.clear();
      removeAt = 0L;
   }

   private static void snd(String id, float pitch, float vol) {
      if (FishingConfig.D.slotSound) {
         net.skynet.common.Fx.sound(id, pitch, vol);
      }
   }
}
