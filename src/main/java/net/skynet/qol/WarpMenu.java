package net.skynet.qol;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.skynet.common.Fx;

/** Warp-Karte: Ziele, Suche, Favoriten und das Ersetzen von Hypixels „Fast Travel“. Gezeichnet in {@link WarpScreen}. */
public final class WarpMenu {
   /** cmd = Ziel hinter /warp */
   public record Warp(String cmd, String name, String... alias) {
      String command() {
         return this.cmd.equals("is") ? "is" : "warp " + this.cmd;
      }
   }

   /** x, y = Lage auf der Karte (0–1), w = Breite; warps[0] = Klick auf die Insel */
   public record Isle(String name, float x, float y, int w, String area, Warp... warps) {
   }

   public static final List<Isle> ISLES = List.of(
      new Isle("The End", 0.07F, 0.150F, 74, "the end",
         new Warp("end", "The End"), new Warp("drag", "Dragon's Nest", "dragons", "dragon"), new Warp("void", "Void Sepulture", "sepulture")),
      new Isle("Crimson Isle", 0.24F, 0.150F, 74, "crimson isle",
         new Warp("nether", "Crimson Isle", "isle", "crimson", "ci"), new Warp("kuudra", "Kuudra", "skull", "forgotten skull"), new Warp("smold", "Smoldering Tomb", "smoldering", "blaze"),
         new Warp("wasteland", "Wasteland"), new Warp("dragontail", "Dragontail", "mage"), new Warp("scarleton", "Scarleton", "barbarian")),
      new Isle("Golemforge", 0.41F, 0.150F, 74, "golemforge|gold mine",
         new Warp("golem", "Golemforge", "gold", "gold mine")),
      new Isle("Deep Caverns", 0.58F, 0.150F, 74, "deep caverns",
         new Warp("deep", "Deep Caverns")),
      new Isle("Dwarven Mines", 0.75F, 0.150F, 74, "dwarven mines|glacite mineshafts|mineshaft",
         new Warp("mines", "Dwarven Mines", "dmines", "dwarven", "dwarves", "deeper"), new Warp("forge", "The Forge"), new Warp("basecamp", "Glacite Base Camp", "camp", "base", "tunnel", "glacite", "tunnels", "gt")),
      new Isle("Crystal Hollows", 0.925F, 0.150F, 74, "crystal hollows",
         new Warp("crystals", "Crystal Nucleus", "ch", "cn", "hollows", "nucleus", "nuc")),
      new Isle("Torrhus Canyon", 0.07F, 0.405F, 74, "torrhus canyon|safari",
         new Warp("torrhus", "Torrhus Canyon", "canyon"), new Warp("spring", "Torrhus Springs", "springs"), new Warp("safari", "Critter Safari", "critter")),
      new Isle("Spider's Den", 0.24F, 0.405F, 74, "spider's den",
         new Warp("spider", "Spider's Den", "spiders"), new Warp("nest", "Top of the Nest", "mound", "top"), new Warp("arachne", "Arachne's Sanctuary")),
      new Isle("Hub", 0.50F, 0.530F, 168, "hub",
         new Warp("hub", "Hub", "village"), new Warp("museum", "Museum"), new Warp("castle", "Ruins", "ruins"), new Warp("da", "Dark Auction", "sirius"),
         new Warp("crypts", "Crypts", "crypt", "graveyard", "zombie"), new Warp("wizard", "Wizard Tower", "wiz", "tower"),
         new Warp("elizabeth", "Elizabeth", "community", "bits"), new Warp("stonks", "Stonks Auction", "stock"), new Warp("taylor", "Taylor"),
         new Warp("carnival", "Carnival")),
      new Isle("Farming Islands", 0.76F, 0.405F, 74, "the farming islands|farming islands",
         new Warp("barn", "The Barn", "farming"), new Warp("desert", "Mushroom Desert", "mushroom"), new Warp("trapper", "Trapper's Den", "trap", "trevor"),
         new Warp("glowing", "Glowing Mushroom Cave", "moby")),
      new Isle("Dungeon Hub", 0.925F, 0.405F, 74, "dungeon hub",
         new Warp("dungeon_hub", "Dungeon Hub", "dungeons", "dh", "dhub", "catacombs", "mort")),
      new Isle("Galatea", 0.07F, 0.660F, 74, "moonglade marsh|galatea",
         new Warp("galatea", "Moonglade Marsh", "moonglade"), new Warp("murkwater", "Murkwater Loch", "murk", "loch"), new Warp("restless", "Restless")),
      new Isle("The Park", 0.24F, 0.660F, 74, "the park",
         new Warp("park", "The Park", "trees", "foraging"), new Warp("jungle", "Jungle Island"), new Warp("howl", "Howling Cave", "howling", "wolf", "sven"),
         new Warp("spirit", "Spirit"), new Warp("soul", "Soul")),
      new Isle("Private Island", 0.76F, 0.660F, 74, "private island|your island",
         new Warp("is", "Private Island", "home", "island", "private")),
      new Isle("The Garden", 0.925F, 0.660F, 74, "the garden|garden",
         new Warp("garden", "The Garden", "plots", "farm")),
      new Isle("Lotus Atoll", 0.155F, 0.905F, 74, "lotus atoll",
         new Warp("lotus", "Lotus Atoll", "atoll")),
      new Isle("Backwater Bayou", 0.33F, 0.905F, 74, "backwater bayou",
         new Warp("bayou", "Backwater Bayou", "backwater", "fishing")),
      new Isle("The Rift", 0.67F, 0.905F, 74, "the rift|rift",
         new Warp("rift", "The Rift")),
      new Isle("Jerry's Workshop", 0.845F, 0.905F, 74, "jerry's workshop",
         new Warp("winter", "Jerry's Workshop", "jerry", "workshop"))
   );

   static KeyMapping key;
   private static volatile boolean open = false;
   private static boolean swap = false;
   private static long original = 0L;
   private static long sentAt = 0L;

   private WarpMenu() {
   }

   public static void request() {
      open = true;
   }

   static void register() {
      // Modern Warp Menu ersetzt dasselbe Menü: dann nur über Taste und Befehl öffnen, sonst streiten sich beide
      boolean other = FabricLoader.getInstance().isModLoaded("modernwarpmenu");
      ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
         if (!other && QolConfig.D.warpMenu && screen.getClass() == ContainerScreen.class && screen.getTitle().getString().equals("Fast Travel")
            && System.currentTimeMillis() > original && Gui.inSkyBlock()) {
            swap = true;
         }
      });
   }

   static void tick(Minecraft mc) {
      while (key.consumeClick()) {
         open |= mc.gui.screen() == null;
      }
      if (swap) {
         swap = false;
         if (mc.player != null && mc.gui.screen() instanceof ContainerScreen) {
            mc.player.closeContainer();
            open = true;
         }
      }
      if (open) {
         open = false;
         mc.gui.setScreen(new WarpScreen());
      }
   }

   /** Ein Klick = ein Befehl. */
   static void go(Warp w) {
      send(w.command());
   }

   /** Hypixels eigenes Menü, ohne es wieder zu ersetzen. */
   static void openOriginal() {
      original = System.currentTimeMillis() + 5000L;
      send("warp");
   }

   private static void send(String cmd) {
      long now = System.currentTimeMillis();
      if (now - sentAt < 500L) {
         return;
      }
      sentAt = now;
      Minecraft mc = Minecraft.getInstance();
      mc.gui.setScreen(null);
      if (mc.getConnection() == null) {
         return;
      }
      if (!Gui.inSkyBlock()) {
         Fx.msg("§d[SkyNet]", "§7Warps only work on SkyBlock.");
         return;
      }
      mc.getConnection().sendCommand(cmd);
   }

   // ---------------- Favoriten ----------------

   static boolean favorite(Warp w) {
      return QolConfig.D.warpFavorites.contains(w.cmd());
   }

   static void toggle(Warp w) {
      List<String> f = QolConfig.D.warpFavorites;
      if (!f.remove(w.cmd()) && f.size() < 9) {
         f.add(w.cmd());
      }
      QolConfig.save();
   }

   static List<Warp> favorites() {
      List<Warp> out = new ArrayList<>();
      for (String c : QolConfig.D.warpFavorites) {
         for (Isle i : ISLES) {
            for (Warp w : i.warps()) {
               if (w.cmd().equals(c)) {
                  out.add(w);
               }
            }
         }
      }
      return out;
   }

   static Isle isle(Warp w) {
      for (Isle i : ISLES) {
         if (List.of(i.warps()).contains(w)) {
            return i;
         }
      }
      return ISLES.get(0);
   }

   static boolean here(Isle i, String island) {
      String s = island.toLowerCase(Locale.ROOT).trim();
      return !s.isEmpty() && List.of(i.area().split("\\|")).contains(s);
   }

   // ---------------- Suche ----------------

   private static String norm(String s) {
      return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
   }

   /** Genaue Namen und Kürzel zuerst, dann Wortanfänge, dann Teilwörter, dann Tippfehler. */
   static int score(Isle i, Warp w, String query) {
      String q = norm(query);
      if (q.isEmpty()) {
         return 0;
      }
      int best = 0;
      List<String> own = new ArrayList<>(List.of(w.alias()));
      own.add(w.cmd());
      own.add(w.name());
      for (String s : own) {
         String n = norm(s);
         best = Math.max(best, n.equals(q) ? 100 : n.startsWith(q) ? 80 : n.contains(q) ? 50 : near(n, q) || n.length() > q.length() && near(n.substring(0, q.length()), q) ? 30 : 0);
      }
      String n = norm(i.name());
      int isle = n.equals(q) ? 70 : n.startsWith(q) || n.startsWith("the" + q) ? 60 : n.contains(q) ? 40 : 0;
      return Math.max(best, isle == 0 ? 0 : w == i.warps()[0] ? isle + 15 : isle - 15);
   }

   static List<Warp> search(String query) {
      List<Warp> out = new ArrayList<>();
      java.util.Map<Warp, Integer> pts = new java.util.IdentityHashMap<>();
      for (Isle i : ISLES) {
         for (Warp w : i.warps()) {
            int s = score(i, w, query);
            if (s > 0) {
               pts.put(w, s);
               out.add(w);
            }
         }
      }
      out.sort((a, b) -> pts.get(b) - pts.get(a));
      return out;
   }

   /** Ein Tippfehler (falscher, fehlender, zusätzlicher oder vertauschter Buchstabe) ab 4 Zeichen. */
   private static boolean near(String a, String b) {
      if (b.length() < 4 || Math.abs(a.length() - b.length()) > 1) {
         return false;
      }
      int i = 0;
      int min = Math.min(a.length(), b.length());
      while (i < min && a.charAt(i) == b.charAt(i)) {
         i++;
      }
      String ra = a.substring(i);
      String rb = b.substring(i);
      if (ra.length() == rb.length()) {
         return ra.length() < 2 || ra.substring(1).equals(rb.substring(1))
            || ra.charAt(0) == rb.charAt(1) && ra.charAt(1) == rb.charAt(0) && ra.substring(2).equals(rb.substring(2));
      }
      return ra.length() > rb.length() ? ra.substring(1).equals(rb) : rb.substring(1).equals(ra);
   }
}
