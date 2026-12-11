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
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Pop3D;
import net.skynet.common.Theme;

/**
 * Drop-Gamble beim Fishing im Stil des Totem-Effekts: echte 3D-Modelle fliegen vor die Kamera und drehen sich,
 * dazu echte Effekte in der Welt (Blitze, Evoker-Kiefer, Seelenfeuer, Feuerwerk, Totem-Partikel). Landet immer auf dem
 * echten Drop. Hohe Sea Creatures haben eine eigene Szene; alles andere bekommt die 3D-Walze. Blockiert nichts.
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
   private static final String[] TIKI = {"tiki_red", "tiki_green", "tiki_blue", "tiki_gold"};
   private static final Map<String, ItemStack> ICONS = new HashMap<>();
   private static final Identifier SCOPE = Identifier.withDefaultNamespace("textures/misc/spyglass_scope.png");

   private static Style style;
   private static SeaCreature creature;
   private static String item;
   private static String tier;
   private static ItemStack dropStack;
   private static long startAt;
   private static long seed;
   private static final boolean[] cue = new boolean[48];
   private static final List<Entity> SPAWNED = new ArrayList<>();
   private static long removeAt;
   private static int nextId = -0x5C0000;
   private static int lastHalf = -1;
   private static final long HOLD = 2600L;
   private static boolean registered;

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
         case TIKI -> "Tiki-Totems";
         case SNIPE -> "Sniper";
         case STORM -> "Gewitter";
         case JAWS -> "Evoker-Kiefer";
         case REAPER -> "Sense";
         case SHARK -> "Hai-Flosse";
         case TIDE -> "Dreizack";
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
      java.util.Arrays.fill(cue, false);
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

   /** Vanilla-Icon einer Sea Creature (Katalog, Fenster). */
   public static ItemStack icon(SeaCreature c) {
      return vanilla(c.icon());
   }

   static ItemStack iconFor(String drop, SeaCreature c) {
      // Original-Hypixel-Textur (Server-Paket / NEU-Repo), sonst Vanilla-Ersatz
      ItemStack real = net.skynet.common.SbItems.forName(drop);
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
         case SNIPE -> 4000L;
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
      switch (style) {
         case TIKI -> tiki(out, t);
         case SNIPE -> snake(out, t);
         case STORM -> spinner(out, t, vanilla("lightning_rod"), -2.4F, 0.0F, true);
         case JAWS -> spinner(out, t, vanilla("magma_block"), -0.4F, 0.0F, false);
         case REAPER -> reaper(out, t);
         case SHARK -> shark(out, t);
         case TIDE -> spinner(out, t, vanilla("trident"), -2.8F, 0.0F, true);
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
         yaw = (float)(28.0 * Math.sin((s - 0.55) * 2.2));
         scale *= (float)(1.0 + 0.04 * Math.sin(s * 6.0));
      } else {
         double k = easeIn((ft - HOLD) / 450.0);
         z = (float)(-2.6 - 6.0 * k);
         y = (float)(-0.25 + 2.6 * k);
         yaw = (float)(28.0 * Math.sin((s - 0.55) * 2.2) + 540.0 * k);
      }
      out.add(new Pop3D.Actor(dropStack, 0.0F, y, z, yaw, (float)(6.0 * Math.cos(s * 4.0)), (float)(5.0 * Math.cos(s * 3.3)), scale));
   }

   // ---------- TIKI: drei Tiki-Totems drehen sich, stoppen nacheinander – alle drei Gold → Tiki Mask
   private static final long[] TIKI_STOP = {1700L, 2500L, 3500L};
   private static final int[] TIKI_TURNS = {5, 7, 10};

   private static void tiki(List<Pop3D.Actor> out, long t) {
      double intro = ease(t / 450.0);
      boolean allDone = t >= TIKI_STOP[2];
      double merge = allDone ? ease((t - 3800.0) / 450.0) : 0.0;
      for (int i = 0; i < 3; i++) {
         float x = (float)((i - 1) * 1.05 * (1.0 - merge));
         float y = (float)(-0.25 - (1.0 - intro) * 2.6 + 0.5 * merge);
         double total = 360.0 * TIKI_TURNS[i];
         double yaw;
         String model;
         if (t < TIKI_STOP[i]) {
            yaw = total * ease(t / (double)TIKI_STOP[i]);
            int half = (int)Math.floor((yaw + 90.0) / 180.0);
            int finalHalf = (int)Math.floor((total + 90.0) / 180.0);
            model = half >= finalHalf ? "tiki_gold" : TIKI[(int)Math.floorMod(seed * 31L + i * 7L + half * 13L, 3L)];
            if (i == 2 && half != lastHalf) {
               lastHalf = half;
               snd("block.wooden_button.click_on", 1.3F + 0.02F * half, 0.35F);
            }
         } else {
            double dt = t - TIKI_STOP[i];
            yaw = total + 14.0 * Math.sin(dt / 55.0) * Math.exp(-dt / 160.0);
            y += (float)(0.18 * Math.sin(Math.min(1.0, dt / 260.0) * Math.PI));
            model = "tiki_gold";
            if (allDone && t < 3800L) {
               yaw += 4.0 * Math.sin(t / 25.0 + i);
            }
         }
         float sc = (float)(0.62 * intro * (1.0 - 0.55 * merge));
         out.add(new Pop3D.Actor(custom(model), x, y, -3.4F, (float)yaw, 0.0F, 0.0F, sc));
      }
   }

   // ---------- SNIPE: Titanoboa schlängelt im Zielfernrohr, Schuss → zerplatzt
   static final long SHOT = 3400L;

   private static double[] snakePos(double ts, double damp) {
      return new double[]{Math.sin(ts * 1.6) * 1.9 * damp, Math.sin(ts * 2.7) * 0.75 * damp - 0.05};
   }

   private static void snake(List<Pop3D.Actor> out, long t) {
      double ts = Math.min(t, SHOT) / 1000.0;
      double damp = t < SHOT - 900L ? 1.0 : Math.max(0.0, 1.0 - ease((t - (SHOT - 900.0)) / 800.0));
      boolean shot = t >= SHOT;
      double blast = shot ? (t - SHOT) / 600.0 : 0.0;
      for (int j = 8; j >= 0; j--) {
         double tj = ts - j * 0.11;
         double[] p = snakePos(tj, damp);
         double[] p2 = snakePos(tj + 0.02, damp);
         double vx = p2[0] - p[0];
         double vy = p2[1] - p[1];
         float yaw = (float)Math.toDegrees(-Math.atan2(vx, 0.012 + Math.abs(vy) * 0.2));
         float pitch = (float)Math.toDegrees(Math.atan2(vy, 0.03)) * 0.3F;
         float x = (float)p[0];
         float y = (float)p[1];
         float z = -4.6F - j * 0.18F;
         float sc = j == 0 ? 0.62F : 0.52F - j * 0.025F;
         if (shot) {
            Random r = new Random(seed + j);
            x += (float)((r.nextDouble() - 0.5) * 5.0 * blast);
            y += (float)((r.nextDouble() - 0.3) * 4.0 * blast - 3.0 * blast * blast);
            yaw += (float)(720.0 * blast * (r.nextBoolean() ? 1 : -1));
            sc *= (float)Math.max(0.0, 1.0 - blast);
         }
         out.add(new Pop3D.Actor(custom(j == 0 ? "snake_head" : "snake_body"), x, y, z, yaw, pitch, 0.0F, sc));
      }
   }

   // ---------- Dreher: ein Modell steigt drehend auf und wird immer schneller (Gewitter, Kiefer, Dreizack)
   private static void spinner(List<Pop3D.Actor> out, long t, ItemStack st, float fromY, float toY, boolean tilt) {
      double k = ease(t / 1600.0);
      double spin = 120.0 * t / 1000.0 + 900.0 * easeIn(t / 3600.0);
      float y = (float)(fromY + (toY - fromY) * k) - 0.25F;
      float pulse = (float)(1.0 + 0.08 * Math.sin(t / 90.0) * (t / 3600.0));
      float shake = t > 2800L ? (float)(Math.sin(t / 18.0) * 0.04) : 0.0F;
      out.add(new Pop3D.Actor(st, shake, y, -3.0F, (float)spin, tilt ? 15.0F : 0.0F, 0.0F, 0.75F * pulse));
   }

   // ---------- REAPER: Wither-Schädel kommt langsam näher, Sense schneidet → wirbelt weg
   private static void reaper(List<Pop3D.Actor> out, long t) {
      double k = ease(t / 2800.0);
      float z = (float)(-9.0 + 6.0 * k);
      float yaw = (float)(40.0 * Math.sin(t / 700.0));
      float sc = 0.9F;
      if (t > 2900L) {
         double c = (t - 2900.0) / 600.0;
         yaw += (float)(1400.0 * c);
         z -= (float)(5.0 * c * c);
         sc *= (float)Math.max(0.0, 1.0 - c);
      }
      out.add(new Pop3D.Actor(vanilla("wither_skeleton_skull"), 0.0F, -0.35F + (float)(0.05 * Math.sin(t / 400.0)), z, yaw, 0.0F, 0.0F, sc));
   }

   // ---------- SHARK: Flosse kreist immer enger um dich, taucht ab
   private static void shark(List<Pop3D.Actor> out, long t) {
      double k = Math.min(1.0, t / 3000.0);
      double ang = t / 1000.0 * (1.6 + 3.2 * k * k);
      double r = 2.3 - 1.2 * k;
      float x = (float)(Math.cos(ang) * r);
      float z = (float)(-4.4 + Math.sin(ang) * r * 0.9);
      float y = -0.95F;
      if (t > 3000L) {
         y -= (float)(easeIn((t - 3000.0) / 500.0) * 2.0);
      }
      float yaw = (float)Math.toDegrees(-ang) + 180.0F;
      ItemStack fin = net.skynet.common.SbItems.forName("Shark Fin");
      out.add(new Pop3D.Actor(fin != null ? fin : custom("shark_fin"), x, y, z, yaw, 0.0F, 0.0F, 0.9F));
   }

   // ---------- ICE: Eisblock bekommt Risse und zerspringt
   private static void ice(List<Pop3D.Actor> out, long t) {
      if (t >= 3000L) {
         return;
      }
      int cracks = (t >= 900L ? 1 : 0) + (t >= 1700L ? 1 : 0) + (t >= 2400L ? 1 : 0);
      float sh = (float)(Math.sin(t / 22.0) * 0.012 * cracks);
      double k = ease(t / 500.0);
      out.add(new Pop3D.Actor(vanilla("packed_ice"), sh, -0.25F, -3.0F, (float)(25.0 + 30.0 * Math.sin(t / 900.0)), 18.0F, sh * 200.0F, (float)(0.8 * k)));
   }

   // ---------- CASE: 3D-Walze – ein Modell dreht sich, bei jeder halben Drehung ein anderes Item, bremst ab, landet auf dem Drop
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
      if (style == Style.SNIPE && t < SHOT + 350L) {
         // Spyglass-Zielfernrohr wie in Minecraft
         double in = ease(t / 350.0);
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
      Vec3 flat = new Vec3(look.x, 0.0, look.z);
      flat = flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
      Random r = new Random();
      if (at(t, 0L, 0)) {
         mc.particleEngine.createTrackingEmitter(p, ParticleTypes.TOTEM_OF_UNDYING, 12);
      }
      switch (style) {
         case TIKI -> {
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
            if (at(t, SHOT - 500L, 1)) {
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
                  double ang = Math.atan2(flat.z, flat.x) + (last ? 0.0 : (r.nextDouble() - 0.5) * 2.6);
                  double d = last ? 5.0 : 8.0 + r.nextDouble() * 6.0;
                  lightning(lv, pos.x + Math.cos(ang) * d, pos.y, pos.z + Math.sin(ang) * d);
               }
            }
            if (t < rv && r.nextFloat() < 0.4F) {
               burst(lv, p.getEyePosition(), ParticleTypes.ELECTRIC_SPARK, 2, 1.4);
            }
         }
         case JAWS -> {
            if (at(t, 150L, 1)) {
               ring(lv, pos, ParticleTypes.LAVA, 20, 2.0, 0.2);
               snd("entity.ravager.roar", 0.7F, 0.6F);
            }
            if (at(t, 300L, 5)) {
               for (int i = 0; i < 12; i++) {
                  double ang = i * Math.PI * 2 / 12;
                  fang(lv, pos.x + Math.cos(ang) * 2.6, pos.y, pos.z + Math.sin(ang) * 2.6, (float)Math.toDegrees(ang));
               }
            }
            for (int i = 0; i < 12; i++) {
               if (at(t, 700L + i * 90L, 6 + i)) {
                  bite(i);
               }
            }
            if (at(t, 1900L, 18)) {
               for (int i = 0; i < 8; i++) {
                  double ang = i * Math.PI * 2 / 8 + 0.3;
                  fang(lv, pos.x + Math.cos(ang) * 1.6, pos.y, pos.z + Math.sin(ang) * 1.6, (float)Math.toDegrees(ang));
               }
            }
            for (int i = 0; i < 8; i++) {
               if (at(t, 2200L + i * 80L, 19 + i)) {
                  bite(12 + i);
               }
            }
            if (t < rv && r.nextFloat() < 0.35F) {
               ring(lv, pos, ParticleTypes.FLAME, 2, 2.0, 0.1);
            }
            if (at(t, 3300L, 27)) {
               cleanup();
            }
         }
         case REAPER -> {
            if (t < rv) {
               double a = t / 140.0;
               for (int k = 0; k < 2; k++) {
                  double aa = a + k * Math.PI;
                  lv.addParticle(ParticleTypes.SOUL_FIRE_FLAME, pos.x + Math.cos(aa) * 1.3, pos.y + (t % 1800L) / 1800.0 * 2.4, pos.z + Math.sin(aa) * 1.3, 0, 0.01, 0);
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
            if (t < 3000L && r.nextFloat() < 0.5F) {
               ring(lv, pos, ParticleTypes.SPLASH, 3, 1.5 + r.nextDouble(), 0.05);
            }
            if (at(t, 3000L, 1)) {
               snd("entity.player.splash.high_speed", 0.9F, 1.0F);
               ring(lv, pos, ParticleTypes.SPLASH, 50, 1.2, 0.1);
            }
         }
         case TIDE -> {
            if (t < rv) {
               ring(lv, pos, ParticleTypes.BUBBLE_COLUMN_UP, 2, 1.3, 0.1);
               if (r.nextFloat() < 0.3F) {
                  ring(lv, pos, ParticleTypes.SPLASH, 3, 1.0, 0.1);
               }
            }
            if (at(t, 2900L, 1)) {
               snd("block.conduit.activate", 1.0F, 1.0F);
            }
         }
         case ICE -> {
            if (t < rv && r.nextFloat() < 0.6F) {
               burst(lv, p.getEyePosition().add(0, 0.8, 0), ParticleTypes.SNOWFLAKE, 2, 2.5);
            }
            BlockParticleOption icep = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
            long[] cr = {900L, 1700L, 2400L};
            for (int i = 0; i < 3; i++) {
               if (at(t, cr[i], 1 + i)) {
                  snd("block.glass.hit", 1.0F + 0.15F * i, 1.0F);
                  burst(lv, p.getEyePosition().add(look.scale(2.5)), icep, 10, 0.5);
               }
            }
            if (at(t, 3000L, 4)) {
               snd("block.glass.break", 0.8F, 1.0F);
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
         Vec3 front = p.getEyePosition().add(flat.scale(5.0));
         Vec3 side = new Vec3(-flat.z, 0.0, flat.x);
         for (int i = 0; i < 3; i++) {
            Vec3 fp = front.add(side.scale((i - 1) * 2.2)).add(0.0, 1.0 + (i == 1 ? 0.8 : 0.0), 0.0);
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
