package net.skynet.fishing;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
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
   enum Style { CASE, TIKI, SNIPE, STORM, JAWS, REAPER, SHARK, TIDE, ICE }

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
   private static final String[] TIKI_NEU = {"CHEEKY_TIKI_MONSTER", "SHRIEKY_TIKI_MONSTER", "SNEAKY_TIKI_MONSTER"};
   private static final String[] TIKI_FB = {"tiki_red", "tiki_green", "tiki_blue"};
   private static final Map<String, ItemStack> ICONS = new HashMap<>();
   private static final Identifier SCOPE = Identifier.withDefaultNamespace("textures/misc/spyglass_scope.png");

   private static Style style;
   private static SeaCreature creature;
   private static String item;
   private static String tier;
   private static ItemStack dropStack;
   private static long startAt;
   private static long seed;
   private static final boolean[] cue = new boolean[64];
   private static final List<Entity> SPAWNED = new ArrayList<>();
   private static long removeAt;
   private static int nextId = -0x5C0000;
   private static int lastHalf = -1;
   private static long lastDig;
   private static final long HOLD = 2600L;
   private static boolean registered;
   /** Anker der Welt-Szene (beim Start festgehalten, damit sie nicht mit dem Kopf mitwackelt). */
   private static Vec3 origin = Vec3.ZERO;
   private static Vec3 fwd = new Vec3(0.0, 0.0, 1.0);
   private static Vec3 side = new Vec3(1.0, 0.0, 0.0);

   private FishGamble() {
   }

   public static boolean running() {
      return style != null;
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
         start(c, dropItem, dropTier);
      } else if (big) {
         start(null, dropItem, dropTier);
      }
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
         case "Thunder", "Ragnarok" -> Style.STORM;
         case "Lord Jawbus", "Alligator", "Plhlegblast", "Fiery Scuttler" -> Style.JAWS;
         case "Grim Reaper", "Phantom Fisher" -> Style.REAPER;
         case "Great White Shark", "Blue Ringed Octopus" -> Style.SHARK;
         case "Sea Emperor", "Water Hydra" -> Style.TIDE;
         case "Yeti", "Reindrake" -> Style.ICE;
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
      start(c, drop, c != null && c.rarity() >= 5 ? "CRAZY RARE DROP" : "VERY RARE DROP");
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
         case TIKI -> "Tiki-Turm";
         case SNIPE -> "Sniper";
         case STORM -> "Gewitter";
         case JAWS -> "Ausbruch";
         case REAPER -> "Sense";
         case SHARK -> "Hai-Angriff";
         case TIDE -> "Flut";
         case ICE -> "Eisblock";
         default -> "3D-Walze";
      };
   }

   static void start(SeaCreature c, String drop, String t) {
      if (!registered) {
         registered = true;
         Pop3D.add(FishGamble::actors);
      }
      cleanup();
      creature = c;
      item = drop;
      tier = t;
      style = styleFor(c);
      dropStack = iconFor(drop, c);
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
      snd("block.beacon.activate", 1.6F, 0.6F);
   }

   static ItemStack custom(String model) {
      return ICONS.computeIfAbsent("skynet:" + model, k -> {
         ItemStack s = new ItemStack(Items.TOTEM_OF_UNDYING);
         s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("skynet", model));
         return s;
      });
   }

   static ItemStack vanilla(String id) {
      return ICONS.computeIfAbsent(id, k -> {
         try {
            Identifier rid = Identifier.withDefaultNamespace(k);
            if (BuiltInRegistries.ITEM.containsKey(rid)) {
               return new ItemStack((Item)BuiltInRegistries.ITEM.getValue(rid));
            }
         } catch (Throwable ignored) {
         }
         return new ItemStack(Items.TROPICAL_FISH);
      });
   }

   /** Original-Kopf per NEU-ID, sonst Ersatz. */
   static ItemStack neu(String id, ItemStack fallback) {
      ItemStack s = SbItems.forId(id);
      return s != null ? s : fallback;
   }

   /** Kopf der aktuellen Sea Creature (Original-Textur). */
   static ItemStack mob(ItemStack fallback) {
      return creature == null ? fallback : neu(scId(creature.name()), fallback);
   }

   /** Vanilla-Icon einer Sea Creature (Katalog, Fenster). */
   public static ItemStack icon(SeaCreature c) {
      return vanilla(c.icon());
   }

   static ItemStack iconFor(String drop, SeaCreature c) {
      // Original-Hypixel-Textur (Server-Paket / NEU-Repo), sonst Vanilla-Ersatz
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
         case TIKI -> 4300L;
         case SNIPE -> 4200L;
         case SHARK -> 3700L;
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

   /** Oberkante des Bodens (fest oder Wasser) bei x/z, gesucht um die Höhe des Spielers. */
   private static double surface(ClientLevel lv, double x, double z) {
      int top = (int)Math.floor(origin.y) + 3;
      for (int y = top; y > top - 10; y--) {
         BlockState st = lv.getBlockState(BlockPos.containing(x, y, z));
         if (st.blocksMotion() || !st.getFluidState().isEmpty()) {
            return y + 1.0;
         }
      }
      return origin.y;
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
         if (t < rv + HOLD + 500L) {
            finale(out, t - rv);
         }
         return;
      }
      ClientLevel lv = Minecraft.getInstance().level;
      if (lv == null) {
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
         default -> reel(out, t, rv);
      }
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

   private static int tikiWin() {
      return (int)Math.floorMod(seed, 3L);
   }

   private static ItemStack tikiHead(int v) {
      return neu(TIKI_NEU[v], custom(TIKI_FB[v]));
   }

   private static void tiki(List<Pop3D.Actor> out, long t) {
      double rise = ease(t / 600.0);
      boolean allDone = t >= TIKI_STOP[2];
      double merge = allDone ? ease((t - 3800.0) / 450.0) : 0.0;
      float sc = (float)(1.05 * (1.0 - 0.6 * merge));
      float gap = 0.52F * sc;
      float base = (float)(-0.95 - (1.0 - rise) * 2.4 + 0.6 * merge);
      for (int i = 0; i < 3; i++) {
         double total = 360.0 * TIKI_TURNS[i];
         double yaw;
         int face;
         float bump = 0.0F;
         if (t < TIKI_STOP[i]) {
            yaw = total * ease(t / (double)TIKI_STOP[i]);
            int half = (int)Math.floor((yaw + 90.0) / 180.0);
            int finalHalf = (int)Math.floor((total + 90.0) / 180.0);
            face = half >= finalHalf ? tikiWin() : (int)Math.floorMod(seed * 31L + i * 7L + half * 13L, 3L);
            if (i == 2 && half != lastHalf) {
               lastHalf = half;
               snd("block.wooden_button.click_on", 1.3F + 0.02F * half, 0.35F);
            }
         } else {
            double dt = t - TIKI_STOP[i];
            yaw = total + 14.0 * Math.sin(dt / 55.0) * Math.exp(-dt / 160.0);
            bump = (float)(0.12 * Math.sin(Math.min(1.0, dt / 240.0) * Math.PI));
            face = tikiWin();
            if (allDone && t < 3800L) {
               yaw += 5.0 * Math.sin(t / 25.0 + i);
            }
         }
         float y = base + i * gap * (float)(1.0 - merge) + bump;
         out.add(new Pop3D.Actor(tikiHead(face), 0.0F, y, -3.1F, (float)yaw, 0.0F, 0.0F, sc));
      }
   }

   // ---------- SNIPE: die Titanoboa (Original-Kopf, Kette aus Segmenten) gräbt sich erst durch die Blöcke um dich,
   // dann siehst du sie im Spyglass-Zielfernrohr schlängeln – Schuss → zerplatzt.
   static final long SCOPE_AT = 1700L;
   static final long SHOT = 3600L;

   private static Vec3 boaWorld(ClientLevel lv, double ts) {
      double a = -1.1 + ts * 1.5;
      double r = 4.2 + Math.sin(ts * 2.3) * 0.6;
      Vec3 p = rel(Math.cos(a) * r + 1.5, Math.sin(a) * r, 0.0);
      double g = surface(lv, p.x, p.z);
      return new Vec3(p.x, g - 0.35 + Math.max(0.0, Math.sin(ts * 5.0)) * 0.9, p.z);
   }

   private static double[] snakePos(double ts, double damp) {
      return new double[]{Math.sin(ts * 1.6) * 1.9 * damp, Math.sin(ts * 2.7) * 0.75 * damp - 0.05};
   }

   private static void snipe(List<Pop3D.Actor> out, ClientLevel lv, long t) {
      ItemStack head = mob(custom("snake_head"));
      if (t < SCOPE_AT) {
         double ts = t / 1000.0;
         for (int j = 7; j >= 0; j--) {
            double tj = ts - j * 0.09;
            if (tj < 0.0) {
               continue;
            }
            Vec3 p = boaWorld(lv, tj);
            Vec3 q = boaWorld(lv, tj + 0.03);
            float yaw = (float)Math.toDegrees(Math.atan2(-(q.x - p.x), q.z - p.z));
            out.add(Pop3D.Actor.at(head, p, yaw, 0.0F, 0.0F, j == 0 ? 1.5F : 1.25F - j * 0.05F));
         }
         return;
      }
      double ts = Math.min(t - SCOPE_AT, SHOT - SCOPE_AT) / 1000.0;
      double damp = t < SHOT - 900L ? 1.0 : Math.max(0.0, 1.0 - ease((t - (SHOT - 900.0)) / 800.0));
      boolean shot = t >= SHOT;
      double blast = shot ? (t - SHOT) / 600.0 : 0.0;
      for (int j = 8; j >= 0; j--) {
         double tj = ts - j * 0.11;
         double[] p = snakePos(tj, damp);
         double[] p2 = snakePos(tj + 0.02, damp);
         float yaw = (float)Math.toDegrees(-Math.atan2(p2[0] - p[0], 0.012 + Math.abs(p2[1] - p[1]) * 0.2));
         float x = (float)p[0];
         float y = (float)p[1];
         float z = -4.6F - j * 0.18F;
         float sc = j == 0 ? 0.8F : 0.68F - j * 0.03F;
         if (shot) {
            Random r = new Random(seed + j);
            x += (float)((r.nextDouble() - 0.5) * 5.0 * blast);
            y += (float)((r.nextDouble() - 0.3) * 4.0 * blast - 3.0 * blast * blast);
            yaw += (float)(720.0 * blast * (r.nextBoolean() ? 1 : -1));
            sc *= (float)Math.max(0.0, 1.0 - blast);
         }
         out.add(new Pop3D.Actor(head, x, y, z, yaw, 0.0F, 0.0F, sc));
      }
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
      double ang = t / 1000.0 * (1.5 + 2.6 * k * k) - 1.2;
      double r = 7.0 - 4.2 * k;
      Vec3 p = origin.add(fwd.scale(Math.cos(ang) * r)).add(side.scale(Math.sin(ang) * r));
      return new Vec3(p.x, surface(lv, p.x, p.z), p.z);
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
         out.add(Pop3D.Actor.at(fin, p.add(0.0, 0.25 + 0.05 * Math.sin(t / 120.0), 0.0), yaw, 0.0F, (float)(8.0 * Math.sin(t / 200.0)), 1.6F));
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
      long t = now();
      long rv = revealAt();
      if (removeAt > 0L && System.currentTimeMillis() > removeAt) {
         cleanup();
      }
      if (t > rv + HOLD + 600L || mc.player == null || mc.level == null) {
         style = null;
         cleanup();
         return;
      }
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      Font f = mc.font;
      world(mc, t, rv);
      overlay(g, f, sw, sh, t, rv);
      // kleine Kopfzeile während des Gambles
      if (t < rv) {
         int a = (int)(255 * Math.min(1.0, t / 300.0));
         String head = (creature != null ? SeaCreature.COLOR[creature.rarity()] + "§l" + creature.name().toUpperCase(Locale.ROOT) : "§3§lFISHING DROP")
            + " §8· " + net.skynet.common.DropLog.color(tier) + tier;
         g.text(f, head, sw / 2 - f.width(head) / 2, 12, Theme.alpha(-1, a), true);
      }
   }

   private static void overlay(GuiGraphicsExtractor g, Font f, int sw, int sh, long t, long rv) {
      if (style == Style.SNIPE && t >= SCOPE_AT && t < SHOT + 350L) {
         // Spyglass-Zielfernrohr wie in Minecraft
         double in = ease((t - SCOPE_AT) / 350.0);
         double out = t > SHOT ? (t - SHOT) / 350.0 : 0.0;
         int a = (int)(255 * Math.max(0.0, Math.min(in, 1.0 - out)));
         int sz = (int)(Math.min(sw, sh) * (1.35 - 0.35 * in));
         int x0 = (sw - sz) / 2;
         int y0 = (sh - sz) / 2;
         g.blit(RenderPipelines.GUI_TEXTURED, SCOPE, x0, y0, 0.0F, 0.0F, sz, sz, sz, sz, Theme.alpha(-1, a));
         int black = Theme.alpha(0xFF000000, a);
         g.fill(0, 0, sw, y0, black);
         g.fill(0, y0 + sz, sw, sh, black);
         g.fill(0, y0, x0, y0 + sz, black);
         g.fill(x0 + sz, y0, sw, y0 + sz, black);
         boolean lock = t > SHOT - 500L;
         int cc = Theme.alpha(lock ? 0xFFFF3030 : 0xFFE0E0E0, a);
         int cx = sw / 2;
         int cy = sh / 2;
         g.fill(cx - 14, cy, cx - 4, cy + 1, cc);
         g.fill(cx + 5, cy, cx + 15, cy + 1, cc);
         g.fill(cx, cy - 14, cx + 1, cy - 4, cc);
         g.fill(cx, cy + 5, cx + 1, cy + 15, cc);
         g.fill(cx - 1, cy - 1, cx + 2, cy + 2, cc);
         String s = lock ? "§c§lLOCKED" : "§7tracking…";
         g.text(f, s, cx - f.width(s) / 2, cy + 22, Theme.alpha(-1, a), true);
         if (t >= SHOT && t < SHOT + 140L) {
            g.fill(0, 0, sw, sh, Theme.alpha(-1, (int)(200 * (1.0 - (t - SHOT) / 140.0))));
         }
         if (t >= SHOT) {
            String hs = "§c§lHEADSHOT!";
            g.text(f, hs, cx - f.width(hs) / 2, cy - 30, Theme.alpha(-1, a), true);
         }
      }
      if (style == Style.STORM) {
         for (long b : new long[]{400L, 1100L, 1800L, 2900L}) {
            if (t >= b && t < b + 120L) {
               g.fill(0, 0, sw, sh, Theme.alpha(0xFFE6ECFF, (int)(110 * (1.0 - (t - b) / 120.0))));
            }
         }
      }
      if ((style == Style.SHARK && t >= 3550L && t < 3800L) || (style == Style.JAWS && t >= 3400L && t < 3650L)) {
         // Biss: roter Rand
         int a = (int)(170 * (1.0 - Math.abs(t - (style == Style.SHARK ? 3620.0 : 3470.0)) / 200.0));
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
      if (t >= rv && t < rv + 160L) {
         g.fill(0, 0, sw, sh, Theme.alpha(-1, (int)(90 * (1.0 - (t - rv) / 160.0))));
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
                  snd("block.note_block.bell", 0.8F + 0.25F * i, 1.0F);
                  snd("block.wood.place", 0.8F, 1.0F);
                  ring(lv, pos, ParticleTypes.HAPPY_VILLAGER, 14, 1.2, 1.0);
               }
            }
            if (at(t, 3800L, 4)) {
               snd("entity.evoker.prepare_summon", 1.4F, 0.8F);
               ring(lv, pos, ParticleTypes.TOTEM_OF_UNDYING, 40, 1.4, 1.2);
            }
         }
         case SNIPE -> {
            if (t < SCOPE_AT) {
               // Boa gräbt sich durch die Blöcke: wo der Kopf im Boden steckt, fliegen Blockteile
               Vec3 h = boaWorld(lv, t / 1000.0);
               if (h.y < surface(lv, h.x, h.z) + 0.2) {
                  dig(lv, h, 3);
                  digSound(lv, h);
               }
            }
            if (at(t, SCOPE_AT, 1)) {
               snd("item.spyglass.use", 1.0F, 1.0F);
            }
            if (at(t, SHOT, 2)) {
               snd("item.crossbow.shoot", 0.7F, 1.0F);
               snd("entity.firework_rocket.blast", 0.8F, 1.0F);
               Vec3 c = p.getEyePosition().add(look.scale(4.0));
               for (int i = 0; i < 30; i++) {
                  lv.addParticle(ParticleTypes.CRIT, c.x, c.y, c.z, (r.nextDouble() - 0.5) * 0.8, (r.nextDouble() - 0.3) * 0.8, (r.nextDouble() - 0.5) * 0.8);
               }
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
                  lv.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, g.x + (r.nextDouble() - 0.5) * 1.2, g.y + r.nextDouble() * 2.5, g.z + (r.nextDouble() - 0.5) * 1.2, 0.0, 0.2, 0.0);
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
         default -> {
         }
      }
      // Finale: Totem-Sound, Totem-Partikel, Feuerwerk, Titel
      if (at(t, rv, 46)) {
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
            lv.createFireworks(fp.x, fp.y, fp.z, 0.0, 0.0, 0.0, List.of(new FireworkExplosion(i == 1 ? FireworkExplosion.Shape.STAR : FireworkExplosion.Shape.LARGE_BALL,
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
