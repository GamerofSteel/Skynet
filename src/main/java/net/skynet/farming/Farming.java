package net.skynet.farming;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Chat;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.ItemSession;
import net.skynet.common.Theme;
import net.skynet.common.World;
import net.skynet.slayer.Markers;

/** Farming-Overlay (Crops/h, Coins/h) und Pest-Finder mit Strahlen wie bei Minibossen. */
public final class Farming {
   private static final String[] CROPS = {
      "Wheat", "Seeds", "Carrot", "Potato", "Pumpkin", "Melon", "Sugar Cane", "Cocoa Beans", "Cactus", "Nether Wart", "Red Mushroom",
      "Brown Mushroom", "Mushroom", "Hay Bale", "Box of Seeds", "Sunflower", "Moonflower", "Wild Rose", "Compost", "Cropie", "Squash",
      "Fermento", "Condensed Fermento", "Polished Pumpkin", "Mutant Nether Wart", "Tightly-Tied Hay Bale", "Poisonous Potato"
   };
   private static final String[] NOT = {"Hoe", "Dicer", "Axe", "Minion", "Sack", "Talisman", "Ring", "Artifact", "Helmet", "Chestplate",
      "Leggings", "Boots", "Vacuum", "Bag", "Necklace", "Cloak", "Belt", "Gloves", "Pet", "Rancher", "Spray", "Sprayonator", "Seeds Pack"};
   public static final ItemSession SESSION = new ItemSession("farming", Farming::counts, 60_000L);
   static final String[] PESTS = {"Beetle", "Cricket", "Earthworm", "Fly", "Locust", "Mite", "Mosquito", "Moth", "Rat", "Slug", "Field Mouse",
      "Dragonfly", "Firefly", "Praying Mantis", "Mouse"};
   private static final Pattern PEST_NAME;
   private static final Pattern PEST_SPAWN = Pattern.compile("(?:(\\d+) )?Pests? ha(?:s|ve) (?:appeared|spawned) in Plot - ?([0-9]+)");
   /** Garden-Plots: Reihen von Norden (−z) nach Süden, 96 Blöcke je Plot, Barn (0) in der Mitte. */
   private static final int[][] PLOTS = {
      {21, 13, 9, 14, 22},
      {15, 5, 1, 6, 16},
      {10, 2, 0, 3, 11},
      {17, 7, 4, 8, 18},
      {23, 19, 12, 20, 24}
   };
   /** Sichtbare Pests: {x, y, z, Entfernung} + Name */
   static final List<Object[]> PESTS_SEEN = new ArrayList<>();
   /** Befallene Plots (Nummer → Zeit der Meldung) */
   static final Map<Integer, Long> INFESTED = new LinkedHashMap<>();
   static int alive = -1;
   private static int ticks = 0;

   static {
      PEST_NAME = Pattern.compile("^(?:\\[Lv\\d+\\] )?(?:ൠ ?)?(" + String.join("|", PESTS) + ")\\b.*");
   }

   private Farming() {
   }

   static boolean counts(String item) {
      String n = item.trim();
      for (String x : NOT) {
         if (n.contains(x)) {
            return false;
         }
      }
      for (String c : CROPS) {
         if (n.contains(c)) {
            return true;
         }
      }
      return false;
   }

   public static boolean active() {
      return World.inGarden() || !SESSION.idle();
   }

   public static void reset() {
      SESSION.reset();
   }

   static int[] plotCenter(int plot) {
      for (int r = 0; r < 5; r++) {
         for (int c = 0; c < 5; c++) {
            if (PLOTS[r][c] == plot) {
               return new int[]{(c - 2) * 96, (r - 2) * 96};
            }
         }
      }
      return null;
   }

   static boolean isPest(List<String> names) {
      for (String n : names) {
         if (n.contains("ൠ") || PEST_NAME.matcher(n).matches()) {
            return true;
         }
      }
      return false;
   }

   /** Pest merken, doppelte (Namens-Stand + Kopf-Stand) innerhalb 2 Blöcken zusammenfassen. */
   private static void addPest(Minecraft mc, double x, double y, double z, String name) {
      for (Object[] o : PESTS_SEEN) {
         double dx = (Double)o[0] - x;
         double dz = (Double)o[2] - z;
         if (dx * dx + dz * dz < 4.0) {
            return;
         }
      }
      PESTS_SEEN.add(new Object[]{x, y, z, Math.sqrt(mc.player.distanceToSqr(x, y, z)), name});
   }

   public static void tick(Minecraft mc) {
      SESSION.inventory = FarmingConfig.D.inventory;
      boolean garden = World.inGarden();
      SESSION.tick(mc, garden);
      if (++ticks % 10 != 0) {
         return;
      }
      if (ticks % 40 == 0) {
         SkyblockerHud.apply(FarmingConfig.D.hideSkyblockerHud);
      }
      PESTS_SEEN.clear();
      if (!garden || mc.level == null || mc.player == null) {
         INFESTED.clear();
         alive = -1;
         return;
      }
      List<Vec3> heads = new ArrayList<>();
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e == mc.player) {
            continue;
         }
         List<String> names = World.names(e);
         if (!names.isEmpty() && isPest(names)) {
            Vec3 p = e.position();
            String n = names.get(0).replace("ൠ", "").trim();
            addPest(mc, p.x, p.y - (e instanceof net.minecraft.world.entity.decoration.ArmorStand ? 1.0 : 0.0), p.z, n);
         } else if (e instanceof net.minecraft.world.entity.decoration.ArmorStand as && names.isEmpty()
            && as.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.PLAYER_HEAD)) {
            heads.add(as.position());
         }
      }
      // Pests ohne Namensschild: unsichtbarer Rüstungsständer mit Kopf, fliegt über den Plots,
      // nicht direkt bei einem Spieler (Pets laufen dem Spieler hinterher).
      for (Vec3 h : heads) {
         if (Math.abs(h.x) > 240.0 || Math.abs(h.z) > 240.0 || h.y < 67.0 || h.y > 120.0) {
            continue;
         }
         boolean nearPlayer = false;
         for (net.minecraft.world.entity.player.Player pl : mc.level.players()) {
            if (pl.distanceToSqr(h) < 16.0) {
               nearPlayer = true;
               break;
            }
         }
         if (!nearPlayer) {
            addPest(mc, h.x, h.y + 1.4, h.z, "Pest");
         }
      }
      // Tab-Liste: „Alive: 3“, „Plots: 4, 12“
      long a = World.tabNumber("Alive:");
      alive = (int)a;
      for (String l : World.tab()) {
         if (l.startsWith("Plots:")) {
            java.util.Set<Integer> now = new java.util.HashSet<>();
            for (String part : l.substring(6).split(",")) {
               String d = part.replaceAll("[^0-9]", "");
               if (!d.isEmpty() && d.length() < 3) {
                  now.add(Integer.parseInt(d));
               }
            }
            INFESTED.keySet().retainAll(now);
            for (int p : now) {
               INFESTED.putIfAbsent(p, System.currentTimeMillis());
            }
         }
      }
      if (alive == 0) {
         INFESTED.clear();
      }
      INFESTED.values().removeIf(t -> System.currentTimeMillis() - t > 30 * 60_000L);
   }

   public static void onChat(Component msg) {
      if (World.inGarden()) {
         SESSION.onChat(msg);
      }
      for (String raw : Theme.strip(msg.getString()).split("\n")) {
         String l = raw.trim();
         if (l.isEmpty() || Chat.isPlayer(l)) {
            continue;
         }
         Matcher m = PEST_SPAWN.matcher(l);
         if (m.find()) {
            int plot = Integer.parseInt(m.group(2));
            int n = m.group(1) == null ? 1 : Integer.parseInt(m.group(1));
            INFESTED.put(plot, System.currentTimeMillis());
            FarmingConfig.D.pestsSeen += n;
            FarmingConfig.save();
            if (FarmingConfig.D.pestAlert) {
               Fx.title("§2§lൠ PEST" + (n > 1 ? " ×" + n : ""), "§aPlot " + plot, 40);
            }
            if (FarmingConfig.D.pestSound) {
               Fx.sound("entity.silverfish.ambient", 0.8F, 1.0F);
               Fx.sound("block.note_block.pling", 1.6F, 0.8F);
            }
         }
      }
   }

   /** Strahlen/Linien zu Pests (im HUD gezeichnet). */
   public static void drawWorld(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.gui.screen() != null || PESTS_SEEN.isEmpty() && INFESTED.isEmpty()) {
         return;
      }
      FarmingConfig.Data d = FarmingConfig.D;
      if (!d.pestBeam && !d.pestTracer && !d.pestLabels && !d.plotBeam) {
         return;
      }
      Markers.begin();
      int col = 0xFF55FF55;
      // Nur der nächste Pest bekommt Linie + Strahl, die nächsten (bis maxBeams) einen Strahl; Rest nur Schild.
      List<Object[]> ps = new ArrayList<>(PESTS_SEEN);
      ps.sort((a, b) -> Double.compare((Double)a[3], (Double)b[3]));
      List<Integer> covered = new ArrayList<>();
      int beams = Math.max(1, Math.min(3, d.maxBeams));
      for (int i = 0; i < ps.size(); i++) {
         Object[] p = ps.get(i);
         double x = (Double)p[0];
         double y = (Double)p[1];
         double z = (Double)p[2];
         String label = d.pestLabels ? "§aൠ " + p[4] + " §7" + Math.round((Double)p[3]) + "m" : null;
         Markers.point(g, x, y, z, col, label, d.pestTracer && i == 0, d.pestBeam && i < beams);
         covered.add(plotAt(x, z));
      }
      // Befallene Plots ohne geladenen Pest: immer als Schild markiert; ist gar kein Pest geladen,
      // führt der Strahl zum nächsten befallenen Plot.
      if (d.plotBeam) {
         double best = Double.MAX_VALUE;
         int bestPlot = -1;
         for (int plot : new ArrayList<>(INFESTED.keySet())) {
            int[] c = plotCenter(plot);
            if (c == null || covered.contains(plot)) {
               continue;
            }
            double dd = mc.player.distanceToSqr(c[0] + 0.5, mc.player.getY(), c[1] + 0.5);
            if (dd < best) {
               best = dd;
               bestPlot = plot;
            }
         }
         for (int plot : new ArrayList<>(INFESTED.keySet())) {
            int[] c = plotCenter(plot);
            if (c == null || covered.contains(plot)) {
               continue;
            }
            boolean lead = ps.isEmpty() && plot == bestPlot;
            Markers.point(g, c[0] + 0.5, 72.0, c[1] + 0.5, 0xFFFFAA00, "§6ൠ Pest-Plot " + plot, d.pestTracer && lead, d.pestBeam && lead);
         }
      }
   }

   static int plotAt(double x, double z) {
      int c = (int)Math.floor((x + 240.0) / 96.0);
      int r = (int)Math.floor((z + 240.0) / 96.0);
      return c >= 0 && c < 5 && r >= 0 && r < 5 ? PLOTS[r][c] : -1;
   }

  static HudCard card(boolean preview) {
      ItemSession s = SESSION;
      double coins = s.estCoins();
      double crops = s.estItems();
      HudCard c = new HudCard("Farming", HudCard.item("MELON_DICER_3", net.minecraft.world.item.Items.GOLDEN_HOE), 0xFF55FF55)
         .sub(ItemSession.num(crops) + " crops · " + ItemSession.time(s.activeMs)).live(!s.idle());
      c.tiles(HudCard.Glyph.COIN, ItemSession.coinsFmt(s.perHour(coins)), "Coins/h", HudCard.GOLD,
         net.skynet.common.Chrome.stack(net.minecraft.world.item.Items.WHEAT), ItemSession.num(s.perHour(crops)), "Crops/h", 0xFF7CF08A);
      if (FarmingConfig.D.pestLine && (alive >= 0 || !INFESTED.isEmpty() || preview)) {
         double near = Double.MAX_VALUE;
         for (Object[] p : PESTS_SEEN) {
            near = Math.min(near, (Double)p[3]);
         }
         List<String> ps = new ArrayList<>();
         for (int p : INFESTED.keySet()) {
            ps.add(String.valueOf(p));
         }
         int n = Math.max(0, alive);
         c.row(HudCard.Glyph.BUG, n + (n == 1 ? " Pest" : " Pests"), n > 0 ? 0xFFFF9F5A : 0xFF7CF08A, near < Double.MAX_VALUE ? Math.round(near) + "m away" : "",
            ps.isEmpty() ? "" : (ps.size() == 1 ? "Plot " : "Plots ") + String.join(", ", ps), 0xFFF2F5FA);
      }
      List<Map.Entry<String, Long>> top = s.top(Math.max(0, Math.min(10, FarmingConfig.D.topItems)));
      if (!top.isEmpty()) {
         c.section("Session " + ItemSession.coinsFmt(coins));
      } else if (preview || s.idle()) {
         c.note("Farm something to start…");
      }
     for (Map.Entry<String, Long> e : top) {
         double p = ItemSession.price(e.getKey());
         c.row(HudCard.named(e.getKey()), e.getKey(), 0xFFF2F5FA, "x" + ItemSession.num(e.getValue()), Double.isNaN(p) ? "" : ItemSession.coinsFmt(p * e.getValue()), HudCard.GOLD);
      }
      return c;
   }

   static String lower(String s) {
      return s.toLowerCase(Locale.ROOT);
   }
}
