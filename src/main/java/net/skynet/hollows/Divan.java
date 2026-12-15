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

/**
 * Metal-Detector-Solver (Mines of Divan, Teile für den Jade Crystal).
 * 5.0.135: aus dem dekompilierten Stand übernommen und neu gebaut. Vorher musste die aus Keeper-Hologrammen geschätzte
 * Minen-Mitte blockgenau stimmen, sonst passte keine Truhe ("Keine passende Stelle" in Dauerschleife). Jetzt wird die
 * Abweichung der Mitte mitgeraten (DivanMath) und nach dem ersten Fund pro Lobby gemerkt.
 */
public final class Divan {
   private static final Pattern TREASURE = Pattern.compile("TREASURE: (\\d+(?:\\.\\d+)?)m");
   private static final Map<String, int[]> KEEPER = Map.of(
      "Diamond", new int[]{33, 0, 3}, "Lapis", new int[]{-33, 0, -3}, "Emerald", new int[]{-3, 0, 33}, "Gold", new int[]{3, 0, -33}
   );
   public static final String[][] PARTS = new String[][]{
      {"Scavenged Lapis Sword", "Lapis"}, {"Scavenged Golden Hammer", "Gold"}, {"Scavenged Diamond Axe", "Diamond"}, {"Scavenged Emerald Hammer", "Emerald"}
   };
   private static int[] center = null;
   private static boolean centerStrong = false;
   private static String centerLobby = "";
   /** gelernte Korrektur der Mitte (nach dem ersten Fund), null = unbekannt */
   private static int[] corr = null;
   private static String solveLobby = "";
   private static List<int[]> possible = new ArrayList<>();
   private static volatile List<int[]> shownCache = null;
   private static boolean fresh = true;
   /** Mitte hat bei diesem Schatz versagt → ohne Mitte suchen */
   private static boolean noCenter = false;
   private static double lastDist = -1.0;
   private static Vec3 lastPos = null;
   public static volatile String status = "";
   private static boolean test = false;

   private Divan() {
   }

   public static int[] keeperOffset(String type) {
      return KEEPER.get(type);
   }

   /** Mitte aus dem Keeper-Muster (ungenauer). */
   static void setCenter(int x, int y, int z) {
      setCenter(x, y, z, false);
   }

   /** strong = aus einem "Keeper of X"-Namen; überschreibt eine Muster-Mitte, kleine Abweichungen (≤3) werden ignoriert. */
   static void setCenter(int x, int y, int z, boolean strong) {
      boolean sameLobby = center != null && centerLobby.equals(Hollows.lobby);
      if (sameLobby) {
         boolean near = Math.abs(center[0] - x) <= 3 && Math.abs(center[1] - y) <= 3 && Math.abs(center[2] - z) <= 3;
         if (near || centerStrong && !strong || centerStrong == strong) {
            if (strong && !centerStrong) {
               centerStrong = true;
            }
            return;
         }
      }
      center = new int[]{x, y, z};
      centerStrong = strong;
      centerLobby = Hollows.lobby;
      if (!sameLobby) {
         corr = null;
      }
      fresh = true;
      noCenter = false;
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
            possible = new ArrayList<>(List.of(
               new int[]{(int)p.x + 14, (int)p.y - 3, (int)p.z + 9, -1, 0, 0, 0}, new int[]{(int)p.x - 20, (int)p.y - 3, (int)p.z + 25, -1, 0, 0, 0}
            ));
            shownCache = null;
            fresh = false;
         } else {
            reset();
         }

         HollowsClient.msg(
            test
               ? Theme.tr("§eDivan-Test an – 2 Test-Schatzstellen gesetzt. ", "§eDivan test on – 2 test treasure spots set. ") + info()
               : Theme.tr("§7Divan-Test aus.", "§7Divan test off.")
         );
      }
   }

   /** Debug: Mitte, Quelle, gelernte Korrektur. */
   static String info() {
      return "§8[" + (center == null ? Theme.tr("Mitte unbekannt", "center unknown")
         : Theme.tr("Mitte ", "center ") + center[0] + " " + center[1] + " " + center[2] + (centerStrong ? " Keeper" : " Muster"))
         + (corr == null ? "" : " · " + Theme.tr("Korrektur ", "correction ") + corr[0] + "/" + corr[1] + "/" + corr[2]) + "]";
   }

   public static void reset() {
      possible = new ArrayList<>();
      shownCache = null;
      fresh = true;
      noCenter = false;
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
               if (!solveLobby.equals(Hollows.lobby)) {
                  solveLobby = Hollows.lobby;
                  if (!test) {
                     reset();
                  }
               }

               int before = candidates();
               if (d == lastDist && lastPos != null && pos.distanceToSqr(lastPos) < 1.0E-6) {
                  update(d, pos);
               }

               lastDist = d;
               lastPos = pos;
               int now = candidates();
               if (now == 0 && before > 0 && fresh) {
                  HollowsClient.msg(Theme.tr("§cKeine passende Stelle mehr – neue Messung startet. ", "§cNo matching spot left – starting a new measurement. ") + info());
               }
               if (now != before && now > 0) {
                  if (now == 1) {
                     HollowsClient.msg(
                        (unsureDepth()
                           ? Theme.tr("§a✔ Schatz gefunden – hier runtergraben (Tiefe ±" + depthSpan() + ")!", "§a✔ Treasure located – dig down here (depth ±" + depthSpan() + ")!")
                           : Theme.tr("§a✔ Schatz gefunden – die Stelle ist markiert!", "§a✔ Treasure located – the spot is marked!")) + " " + info()
                     );
                  } else if (now <= 8) {
                     HollowsClient.msg(
                        "§e" + now + Theme.tr(" mögliche Stellen – geh ein paar Blöcke weiter und bleib kurz stehen.", " possible spots – move a few blocks and stand still briefly.")
                     );
                  }
               }
            }
         }
      }
   }

   private static void update(double d, Vec3 p) {
      shownCache = null;
      if (fresh) {
         fresh = false;
         possible = new ArrayList<>();
         if (centerKnown() && !noCenter) {
            if (corr != null) {
               possible = DivanMath.fromCenter(center, corr, p.x, p.y, p.z, d);
            }
            if (possible.isEmpty()) {
               corr = null;
               possible = DivanMath.fromCenter(center, null, p.x, p.y, p.z, d);
            }
            if (possible.isEmpty()) {
               noCenter = true;
            }
         }
         if (possible.isEmpty()) {
            possible = DivanMath.around(p.x, p.y, p.z, d);
         }
      } else {
         DivanMath.filter(possible, p.x, p.y, p.z, d);
         if (possible.isEmpty() && corr != null) {
            // gelernte Korrektur passt nicht (z. B. falsche Mitte) → beim nächsten Stillstehen ohne sie
            corr = null;
         } else if (possible.isEmpty() && centerKnown()) {
            noCenter = true;
         }
      }

      shownCache = null;
      if (possible.isEmpty()) {
         fresh = true;
         status = Theme.tr("§cKeine passende Stelle – Messung wird neu gestartet.", "§cNo matching spot – restarting measurement.");
      } else {
         int n = candidates();
         status = (n == 1 ? Theme.tr("Schatz markiert", "Treasure marked") : n + Theme.tr(" mögliche Stellen", " possible spots")) + " " + info();
      }
   }

   public static void onChat(String plain) {
      if (inMines() && (plain.startsWith("You found") || plain.contains("with your Metal Detector"))) {
         learnCorrection();
         reset();
      }
   }

   /** Beim Fund steht der Spieler direkt an der Truhe: nächsten Kandidaten nehmen und seine Korrektur merken. */
   private static void learnCorrection() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || possible.isEmpty() || !centerKnown()) {
         return;
      }
      int[] u = DivanMath.uniqueCorr(possible);
      if (u == null) {
         Vec3 p = mc.player.position();
         int[] best = null;
         double bd = 36.0;
         for (int[] c : possible) {
            double dd = p.distanceToSqr(c[0] + 0.5, c[1] - 0.5, c[2] + 0.5);
            if (c[3] >= 0 && dd < bd) {
               bd = dd;
               best = c;
            }
         }
         if (best != null) {
            u = new int[]{best[4], best[5], best[6]};
         }
      }
      if (u != null) {
         corr = u;
      }
   }

   /** Angezeigte Stellen (eine pro Spalte), gecacht: HUD und Marker fragen mehrmals pro Frame. */
   private static List<int[]> shown() {
      List<int[]> s = shownCache;
      if (s == null) {
         s = DivanMath.collapse(possible);
         shownCache = s;
      }
      return s;
   }

   private static boolean unsureDepth() {
      return DivanMath.distinct(possible).size() > 1;
   }

   private static int depthSpan() {
      return Math.max(1, (DivanMath.span(DivanMath.distinct(possible)) + 1) / 2);
   }

   public static List<WP> markers() {
      List<WP> l = new ArrayList<>();
      List<int[]> s = shown();
      if (Config.D.metalDetector && inMines() && !s.isEmpty() && s.size() <= 8) {
         boolean one = s.size() == 1;

         for (int[] c : s) {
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
      }
      return l;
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
      return shown().size();
   }

   public static boolean centerKnown() {
      return center != null && centerLobby.equals(Hollows.lobby);
   }
}
