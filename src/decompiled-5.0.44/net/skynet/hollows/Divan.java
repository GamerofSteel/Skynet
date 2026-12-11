package net.skynet.hollows;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.skynet.hollows.Config.WP;

public final class Divan {
   private static final Pattern TREASURE = Pattern.compile("TREASURE: (\\d+(?:\\.\\d+)?)m");
   private static final Map<String, int[]> KEEPER = Map.of(
      "Diamond", new int[]{33, 0, 3}, "Lapis", new int[]{-33, 0, -3}, "Emerald", new int[]{-3, 0, 33}, "Gold", new int[]{3, 0, -33}
   );
   private static final int[][] CHESTS = new int[][]{
      {-38, -22, 26},
      {38, -22, -26},
      {-40, -22, 18},
      {-41, -20, 22},
      {-5, -21, 16},
      {40, -22, -30},
      {-42, -20, -28},
      {-43, -22, -40},
      {42, -19, -41},
      {43, -21, -16},
      {-1, -22, -20},
      {6, -21, 28},
      {7, -21, 11},
      {7, -21, 22},
      {-12, -21, -44},
      {12, -22, 31},
      {12, -22, -22},
      {12, -21, 7},
      {12, -21, -43},
      {-14, -21, 43},
      {-14, -21, 22},
      {-17, -21, 20},
      {-20, -22, 0},
      {1, -21, 20},
      {19, -22, 29},
      {20, -22, 0},
      {20, -21, -26},
      {-23, -22, 40},
      {22, -21, -14},
      {-24, -22, 12},
      {23, -22, 26},
      {23, -22, -39},
      {24, -22, 27},
      {25, -22, 17},
      {29, -21, -44},
      {-31, -21, -12},
      {-31, -21, -40},
      {30, -21, -25},
      {-32, -21, -40},
      {-36, -20, 42},
      {-37, -21, -14},
      {-37, -21, -22}
   };
   public static final String[][] PARTS = new String[][]{
      {"Scavenged Lapis Sword", "Lapis"}, {"Scavenged Golden Hammer", "Gold"}, {"Scavenged Diamond Axe", "Diamond"}, {"Scavenged Emerald Hammer", "Emerald"}
   };
   private static int[] center = null;
   private static String centerLobby = "";
   private static List<int[]> possible = new ArrayList<>();
   private static boolean fresh = true;
   private static double lastDist = -1.0;
   private static Vec3 lastPos = null;
   public static volatile String status = "";
   private static boolean test = false;

   private Divan() {
   }

   public static int[] keeperOffset(String type) {
      return KEEPER.get(type);
   }

   static void setCenter(int x, int y, int z) {
      if (center == null || !centerLobby.equals(Hollows.lobby)) {
         center = new int[]{x, y, z};
         centerLobby = Hollows.lobby;
         fresh = true;
      }
   }

   public static boolean inMines() {
      return test || Hollows.inHollows && "Mines of Divan".equals(Hollows.zone);
   }

   public static void toggleTest() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         test = !test;
         if (test) {
            Vec3 p = mc.player.position();
            possible = new ArrayList<>(List.of(new int[]{(int)p.x + 14, (int)p.y - 3, (int)p.z + 9}, new int[]{(int)p.x - 20, (int)p.y - 3, (int)p.z + 25}));
            fresh = false;
         } else {
            reset();
         }

         HollowsClient.msg(
            test
               ? Theme.tr("§eDivan-Test an – 2 Test-Schatzstellen gesetzt.", "§eDivan test on – 2 test treasure spots set.")
               : Theme.tr("§7Divan-Test aus.", "§7Divan test off.")
         );
      }
   }

   public static void reset() {
      possible = new ArrayList<>();
      fresh = true;
      lastDist = -1.0;
      status = "";
   }

   public static void onActionBar(String raw) {
      if (Config.D.metalDetector && inMines()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            Matcher m = TREASURE.matcher(Hollows.clean(raw));
            if (m.find()) {
               double d = Double.parseDouble(m.group(1));
               Vec3 pos = mc.player.position();
               if (!centerLobby.equals(Hollows.lobby)) {
                  center = null;
               }

               int before = possible.size();
               if (d == lastDist && lastPos != null && pos.distanceToSqr(lastPos) < 1.0E-6) {
                  update(d, pos);
               }

               lastDist = d;
               lastPos = pos;
               if (possible.size() != before && !possible.isEmpty()) {
                  if (possible.size() == 1) {
                     HollowsClient.msg(Theme.tr("§a✔ Schatz gefunden – die Stelle ist markiert!", "§a✔ Treasure located – the spot is marked!"));
                  } else {
                     HollowsClient.msg(
                        "§e"
                           + possible.size()
                           + Theme.tr(
                              " mögliche Stellen – geh ein paar Blöcke weiter und bleib kurz stehen.",
                              " possible spots – move a few blocks and stand still briefly."
                           )
                     );
                  }
               }
            }
         }
      }
   }

   private static void update(double d, Vec3 p) {
      if (fresh) {
         fresh = false;
         possible = new ArrayList<>();
         if (center != null) {
            for (int[] o : CHESTS) {
               int[] c = new int[]{center[0] + o[0], center[1] + o[1] + 1, center[2] + o[2]};
               if (Math.abs(p.distanceTo(new Vec3(c[0], c[1], c[2])) - d) < 0.25) {
                  possible.add(c);
               }
            }
         } else {
            for (int x = (int)(-d); x <= d; x++) {
               for (int z = (int)(-d); z <= d; z++) {
                  int[] c = new int[]{(int)p.x + x, (int)p.y, (int)p.z + z};
                  if (Math.abs(p.distanceTo(new Vec3(c[0], c[1], c[2])) - d) < 0.25) {
                     possible.add(c);
                  }
               }
            }
         }
      } else {
         possible.removeIf(cx -> Math.abs(p.distanceTo(new Vec3(cx[0], cx[1], cx[2])) - d) >= 0.25);
      }

      if (possible.isEmpty()) {
         fresh = true;
         status = Theme.tr("§cKeine passende Stelle – Messung wird neu gestartet.", "§cNo matching spot – restarting measurement.");
      } else {
         status = possible.size() == 1 ? Theme.tr("Schatz markiert", "Treasure marked") : possible.size() + Theme.tr(" mögliche Stellen", " possible spots");
      }
   }

   public static void onChat(String plain) {
      if (inMines() && plain.startsWith("You found")) {
         reset();
      }
   }

   public static List<WP> markers() {
      List<WP> l = new ArrayList<>();
      if (Config.D.metalDetector && inMines() && !possible.isEmpty() && possible.size() <= 8) {
         boolean one = possible.size() == 1;

         for (int[] c : possible) {
            WP w = new WP(
               one ? Theme.tr("Schatz", "Treasure") : Theme.tr("Schatz?", "Treasure?"),
               "TREASURE",
               Hollows.lobby,
               c[0],
               c[1] - 1,
               c[2],
               one ? -10390 : -1446409,
               true
            );
            w.prec = 4;
            l.add(w);
         }

         return l;
      } else {
         return l;
      }
   }

   public static boolean[] partsHeld() {
      boolean[] have = new boolean[PARTS.length];
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return have;
      }

      Inventory inv = mc.player.getInventory();

      for (int i = 0; i < inv.getContainerSize(); i++) {
         ItemStack st = inv.getItem(i);
         if (!st.isEmpty()) {
            String n = Hollows.clean(st.getHoverName().getString()).toLowerCase(Locale.ROOT);

            for (int k = 0; k < PARTS.length; k++) {
               if (n.contains(PARTS[k][0].toLowerCase(Locale.ROOT))) {
                  have[k] = true;
               }
            }
         }
      }

      return have;
   }

   public static WP target() {
      List<WP> l = markers();
      Minecraft mc = Minecraft.getInstance();
      if (!l.isEmpty() && mc.player != null) {
         Vec3 p = mc.player.position();
         WP best = null;
         double bd = Double.MAX_VALUE;

         for (WP w : l) {
            double d = p.distanceToSqr(w.x + 0.5, w.y + 0.5, w.z + 0.5);
            if (d < bd) {
               bd = d;
               best = w;
            }
         }

         return best;
      } else {
         return null;
      }
   }

   public static int candidates() {
      return possible.size();
   }

   public static boolean centerKnown() {
      return center != null && centerLobby.equals(Hollows.lobby);
   }
}
