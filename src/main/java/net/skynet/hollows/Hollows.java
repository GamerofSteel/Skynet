package net.skynet.hollows;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public final class Hollows {
   private static final net.skynet.common.Cleaner CLEAN = new net.skynet.common.Cleaner("⏣✔✖");
   public static final List<String> ZONES = List.of(
      "Crystal Nucleus",
      "Jungle",
      "Jungle Temple",
      "Mithril Deposits",
      "Mines of Divan",
      "Goblin Holdout",
      "Goblin Queen's Den",
      "Precursor Remnants",
      "Lost Precursor City",
      "Magma Fields",
      "Khazad-dûm",
      "Fairy Grotto",
      "Dragon's Lair",
      "Crystal Hollows"
   );
   public static final List<Hollows.Spot> SPOTS = List.of(
      new Hollows.Spot("Mines of Divan", "Jade · Mines of Divan", "JADE", Crystal.JADE.color),
      new Hollows.Spot("Goblin Queen's Den", "Amber · Goblin Queen's Den", "AMBER", Crystal.AMBER.color),
      new Hollows.Spot("Jungle Temple", "Amethyst · Jungle Temple", "AMETHYST", Crystal.AMETHYST.color),
      new Hollows.Spot("Lost Precursor City", "Sapphire · Lost Precursor City", "SAPPHIRE", Crystal.SAPPHIRE.color),
      new Hollows.Spot("Khazad-dûm", "Topaz · Khazad-dûm (Bal)", "TOPAZ", Crystal.TOPAZ.color),
      new Hollows.Spot("Fairy Grotto", "Fairy Grotto", "FAIRY", -37930),
      new Hollows.Spot("Dragon's Lair", "Golden Dragon · Dragon's Lair", "DRAGON", -10390)
   );
   /** Herkunft "selbst gefunden, aber ungefaehr" */
   static final String AUTO = "Auto";
   public static final int NX = 513;
   public static final int NY = 106;
   public static final int NZ = 513;
   public static final int MIN = 202;
   public static final int MAX = 823;
   public static volatile boolean inHollows = false;
   public static volatile String zone = "";
   public static volatile String lobby = "";
   public static volatile String debug = "";
   public static final Map<Crystal, Crystal.State> STATES = new EnumMap<>(Crystal.class);
   public static volatile long runStart = 0L;
   public static volatile long lastRunMs = 0L;
   private static String lastZone = "";
   private static final Pattern LOBBY = Pattern.compile("\\d{2}/\\d{2}/\\d{2}\\s+(\\S+)");
   private static final Map<String, int[]> BOUNDS;
   private static final Pattern BAL;
   private static final Pattern CRYSTAL_TAG;
   private static long lastSave;
   private static final List<Hollows.Npc> NPCS;
   public static final List<String> SEEN;
   private static volatile long lobbyAt;
   private static volatile long npcSeenAt;
   private static final net.skynet.common.Weak npcLevel = new net.skynet.common.Weak();
   private static final String[][] SPOT;
   private static final String[][] LINKED;
   private static final Set<String> VERIFIED;
   private static String verifiedLobby;
   private static volatile boolean allPlaced;
   private static volatile long lastComplete;
   public static final List<Hollows.Target> TARGETS;

   private Hollows() {
   }

   public static String clean(String s) {
      return CLEAN.of(s);
   }

   public static int placed() {
      int n = 0;

      for (Crystal.State s : STATES.values()) {
         if (s == Crystal.State.PLACED) {
            n++;
         }
      }

      return n;
   }

   public static int found() {
      int n = 0;

      for (Crystal.State s : STATES.values()) {
         if (s != Crystal.State.NOT_FOUND) {
            n++;
         }
      }

      return n;
   }

   public static void tick(Minecraft mc) {
      if (mc.level != null && mc.player != null) {
         String z = "";
         String lb = lobby;
         boolean hollows = false;
         boolean skyblock = false;
         String tabArea = "";
         int lines = 0;

         try {
            Scoreboard sb = mc.level.getScoreboard();
            Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (obj != null) {
               if (clean(obj.getDisplayName().getString()).toUpperCase(Locale.ROOT).contains("SKYBLOCK")) {
                  skyblock = true;
               }

               for (PlayerScoreEntry e : sb.listPlayerScores(obj)) {
                  PlayerTeam t = sb.getPlayersTeam(e.owner());
                  String line;
                  if (t != null) {
                     line = t.getPlayerPrefix().getString() + e.owner() + t.getPlayerSuffix().getString();
                  } else {
                     line = e.display() != null ? e.display().getString() : e.owner();
                  }

                  if (e.display() != null && t != null && clean(line).length() < 3) {
                     line = e.display().getString();
                  }

                  line = clean(line);
                  lines++;

                  for (String zn : ZONES) {
                     if (line.contains(zn) && zn.length() > z.length()) {
                        z = zn;
                     }
                  }

                  Matcher m = LOBBY.matcher(line);
                  if (m.find()) {
                     lb = m.group(1);
                  }
               }
            }
         } catch (Exception var20) {
         }

         try {
            if (mc.getConnection() != null) {
               for (PlayerInfo pi : mc.getConnection().getListedOnlinePlayers()) {
                  Component d = pi.getTabListDisplayName();
                  if (d != null) {
                     String s = clean(d.getString());
                     if (s.contains("Area")) {
                        tabArea = s;
                     }

                     if (s.contains("Crystal Hollows")) {
                        hollows = true;
                     }

                     Crystal c = Crystal.byName(s);
                     if (c != null && s.indexOf(58) > 0 && s.indexOf(c.name) < s.indexOf(58)) {
                        String st = s.substring(s.indexOf(58) + 1).toUpperCase(Locale.ROOT);
                        if (st.contains("PLACED")) {
                           set(c, Crystal.State.PLACED);
                        } else if (st.contains("NOT FOUND")) {
                           set(c, Crystal.State.NOT_FOUND);
                        } else if (st.contains("FOUND")) {
                           set(c, Crystal.State.FOUND);
                        }
                     }
                  }
               }
            }
         } catch (Exception var19) {
         }

         if (hollows) {
            checkAllPlaced();
         }

         if (!z.isEmpty()) {
            hollows = true;
         }

         if (tabArea.isEmpty()) {
            tabArea = net.skynet.common.World.island();
         }

         double px = mc.player.getX();
         double pz = mc.player.getZ();
         double py = mc.player.getY();
         boolean inBounds = px > 230.0 && px < 800.0 && pz > 230.0 && pz < 800.0 && py > 20.0 && py < 200.0;
         if (!hollows && skyblock && inBounds && (tabArea.isEmpty() || tabArea.contains("Hollows"))) {
            hollows = true;
         }

         boolean wideBounds = px > 190.0 && px < 840.0 && pz > 190.0 && pz < 840.0 && py > 20.0 && py < 200.0;
         boolean elsewhere = !hollows && (!tabArea.isEmpty() && !tabArea.contains("Hollows") || !wideBounds);
         if (elsewhere) {
            npcSeenAt = 0L;
         }

         debug = Theme.tr("Scoreboard: ", "Scoreboard: ")
            + lines
            + Theme.tr(" Zeilen", " lines")
            + " · "
            + Theme.tr("Gebiet: ", "Zone: ")
            + (z.isEmpty() ? "–" : z)
            + " · Tab: "
            + (tabArea.isEmpty() ? "–" : tabArea)
            + " · Lobby: "
            + (lb.isEmpty() ? "–" : lb);
         inHollows = hollows || System.currentTimeMillis() - npcSeenAt < 120000L && mc.level != null && npcLevel.is(mc.level);
         zone = z;
         if (!lb.equals(lobby)) {
            if (lobby.isEmpty() && !lb.isEmpty()) {
               boolean changed = false;

               for (Config.WP w : Config.D.waypoints) {
                  if (w.lobby == null || w.lobby.isEmpty()) {
                     w.lobby = lb;
                     changed = true;
                  }
               }

               if (changed) {
                  Config.save();
               }
            }

            lobby = lb;
            VERIFIED.clear();
            lobbyAt = System.currentTimeMillis();
            BOUNDS.clear();
         }

         if (inHollows && !z.equals(lastZone)) {
            onZone(mc, z);
         }

         lastZone = z;
         if (!elsewhere) {
            scanAnchors(mc);
         }

         SkyblockerBridge.tick();
         LobbyShare.tick(mc);
         Compass.tick();
      } else {
         inHollows = false;
      }
   }

   private static void trackBounds(Minecraft mc, String z) {
      Hollows.Spot sp = null;

      for (Hollows.Spot s : SPOTS) {
         if (z.equals(s.zone())) {
            sp = s;
            break;
         }
      }

      if (sp != null) {
         int x = mc.player.getBlockX();
         int y = mc.player.getBlockY();
         int zz = mc.player.getBlockZ();
         int[] b = BOUNDS.computeIfAbsent(z, k -> new int[]{x, x, y, y, zz, zz});
         b[0] = Math.min(b[0], x);
         b[1] = Math.max(b[1], x);
         b[2] = Math.min(b[2], y);
         b[3] = Math.max(b[3], y);
         b[4] = Math.min(b[4], zz);
         b[5] = Math.max(b[5], zz);
         if (b[1] - b[0] >= 12 && b[5] - b[4] >= 12) {
            upsert(
               sp.kind(),
               sp.name(),
               sp.color(),
               (b[0] + b[1]) / 2,
               (b[2] + b[3]) / 2,
               (b[4] + b[5]) / 2,
               2,
               Theme.tr("Mitte des erkundeten Gebiets", "center of explored area")
            );
         }
      }
   }

   private static void scanAnchors(Minecraft mc) {
      double[] kal = new double[4];
      List<String> seen = new ArrayList<>();
      List<Object[]> named = new ArrayList<>();
      List<double[]> stands = new ArrayList<>();
      List<Object[]> npcs = new ArrayList<>();

      try {
         for (Entity e : mc.level.entitiesForRendering()) {
            if (e != mc.player) {
               double x = e.getX();
               double y = e.getY();
               double z = e.getZ();
               if (e instanceof Player pl) {
                  boolean real = mc.getConnection() != null && mc.getConnection().getPlayerInfo(pl.getUUID()) != null;
                  String sk = skinKey(pl);
                  if (!real && sk != null) {
                     npcs.add(new Object[]{sk, x, y, z});
                  }
               }

               boolean any = false;

               for (String n : names(e)) {
                  if (n.length() >= 3 && !n.equals("Armor Stand")) {
                     any = true;
                     if (seen.size() < 80) {
                        seen.add(n + " §8(" + Math.round(Math.sqrt(e.distanceToSqr(mc.player))) + "m, " + (int)x + " " + (int)y + " " + (int)z + ")");
                     }

                     named.add(new Object[]{n, x, y, z});
                  }
               }

               if (!any && e instanceof ArmorStand) {
                  stands.add(new double[]{x, y, z});
               }
            }
         }
      } catch (Exception var19) {
      }

      synchronized (SEEN) {
         SEEN.clear();
         SEEN.addAll(seen);
      }

      boolean learned = false;

      for (Object[] h : named) {
         String n = (String)h[0];
         if (npcKey(n) != null) {
            for (Object[] p : npcs) {
               double dx = (Double)p[1] - (Double)h[1];
               double dz = (Double)p[3] - (Double)h[3];
               double dy = (Double)h[2] - (Double)p[2];
               if (dx * dx + dz * dz < 2.5 && dy > -0.5 && dy < 4.0 && !n.equals(Config.D.npcSkins.get((String)p[0]))) {
                  Config.D.npcSkins.put((String)p[0], n);
                  learned = true;
               }
            }
         }
      }

      if (learned) {
         Config.save();
      }

      for (Object[] p : npcs) {
         String n = Config.D.npcSkins.get((String)p[0]);
         if (n != null) {
            named.add(new Object[]{n, p[1], (Double)p[2] + 2.0, p[3]});
         }
      }

      for (Object[] h : named) {
         handle((String)h[0], (Double)h[1], (Double)h[2], (Double)h[3], kal);
      }

      if (kal[0] >= 3.0) {
         upsert(
            "AMETHYST",
            "Jungle Temple (Amethyst)",
            Crystal.AMETHYST.color,
            (int)(kal[1] / kal[0]),
            (int)(kal[2] / kal[0]),
            (int)(kal[3] / kal[0]),
            3,
            (int)kal[0] + Theme.tr(" Kalhuiki-Mobs (nur im Jungle Temple)", " Kalhuiki mobs (only in the Jungle Temple)")
         );
      }

      divanFromStands(stands);
   }

   private static String npcKey(String n) {
      if (n.contains("Keeper of ")) {
         return "KEEPER";
      }

      if (BAL.matcher(n).find()) {
         return "BAL";
      }

      for (Hollows.Npc p : NPCS) {
         if (n.contains(p.match())) {
            return p.kind();
         }
      }

      return null;
   }

   private static void handle(String n, double x, double y, double z, double[] kal) {
      int ex = (int)Math.floor(x);
      int ey = (int)Math.floor(y);
      int ez = (int)Math.floor(z);
      if (n.contains("Keeper of ")) {
         String type = n.substring(n.indexOf("Keeper of ") + 10).split(" ")[0];
         int[] off = Divan.keeperOffset(type);
         if (off != null) {
            Divan.setCenter(ex + off[0], ey + off[1], ez + off[2], true);
            spot(
               Crystal.JADE,
               ex + off[0],
               ey + off[1],
               ez + off[2],
               5,
               Theme.tr("Mitte der Mines of Divan (aus Keeper of ", "center of the Mines of Divan (from Keeper of ") + type + ")"
            );
            keeper(type, ex, ey, ez, "Keeper of " + type);
         }
      } else if (BAL.matcher(n).find() && ey < 90) {
         spot(Crystal.TOPAZ, ex, ey, ez, 5, Theme.tr("Bal steht hier", "Bal is here"));
      } else if (n.contains("Goblin Queen") && !n.contains("Den")) {
         spot(Crystal.AMBER, ex, ey, ez, 5, Theme.tr("Goblin Queen steht hier", "Goblin Queen is here"));
      } else {
         for (Hollows.Npc p : NPCS) {
            if (n.contains(p.match())) {
               upsert(p.kind(), p.name(), p.color(), ex, ey, ez, 5, p.match());
               break;
            }
         }
      }
   }

   static void spot(Crystal c, int x, int y, int z, int prec, String reason) {
      for (String[] s : SPOT) {
         if (s[0].equals(c.name())) {
            upsert(s[0], s[1], c.color, x, y, z, prec, reason);
         }
      }
   }

   static void crystalSpot(Crystal c, String reason) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && inHollows) {
         if (!c.name().equals("JADE") || !Divan.centerKnown()) {
            spot(c, mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), 6, reason);
         }
      }
   }

   private static void keeper(String type, int x, int y, int z, String reason) {
      upsert("KEEPER_" + type.toUpperCase(Locale.ROOT), "Keeper of " + type + " · Mines of Divan", Crystal.JADE.color, x, y, z, 5, reason);
   }

   private static String skinKey(Player p) {
      try {
         Object prof = p.getGameProfile();

         Object props;
         try {
            props = prof.getClass().getMethod("properties").invoke(prof);
         } catch (NoSuchMethodException ex) {
            props = prof.getClass().getMethod("getProperties").invoke(prof);
         }

         String s = String.valueOf(props);
         int i = s.indexOf("value=");
         if (i < 0) {
            return null;
         }

         int j = s.indexOf(44, i);
         String v = s.substring(i + 6, j < 0 ? Math.min(s.length(), i + 400) : j);
         return v.length() < 20 ? null : Integer.toHexString(v.hashCode());
      } catch (Exception e) {
         return null;
      }
   }

   private static void divanFromStands(List<double[]> stands) {
      List<double[]> pairs = new ArrayList<>();

      for (int i = 0; i < stands.size(); i++) {
         for (int j = i + 1; j < stands.size(); j++) {
            double[] a = stands.get(i);
            double[] b = stands.get(j);
            double dx = a[0] - b[0];
            double dz = a[2] - b[2];
            double dy = Math.abs(a[1] - b[1]);
            if (dx * dx + dz * dz < 0.25 && dy > 0.5 && dy < 1.5) {
               pairs.add(a[1] > b[1] ? a : b);
            }
         }
      }

      if (pairs.size() >= 3) {
         String[] types = new String[]{"Diamond", "Lapis", "Emerald", "Gold"};

         for (double[] p : pairs) {
            for (String t : types) {
               int[] off = Divan.keeperOffset(t);
               double cx = Math.floor(p[0]) + off[0];
               double cz = Math.floor(p[2]) + off[2];
               int match = 0;

               for (double[] q : pairs) {
                  for (String u : types) {
                     int[] o2 = Divan.keeperOffset(u);
                     double qx = Math.floor(q[0]) + o2[0];
                     double qz = Math.floor(q[2]) + o2[2];
                     if (Math.abs(qx - cx) <= 2.0 && Math.abs(qz - cz) <= 2.0 && Math.abs(q[1] - p[1]) < 3.0) {
                        match++;
                        break;
                     }
                  }
               }

               if (match >= 3 && allowed("JADE", (int)cx, (int)p[1], (int)cz)) {
                  Divan.setCenter((int)cx, (int)Math.floor(p[1]), (int)cz);
                  spot(Crystal.JADE, (int)cx, (int)Math.floor(p[1]), (int)cz, 5, Theme.tr("Mitte aus dem Keeper-Muster", "center from keeper pattern"));

                  for (double[] q : pairs) {
                     for (String u : types) {
                        int[] o2 = Divan.keeperOffset(u);
                        if (Math.abs(Math.floor(q[0]) + o2[0] - cx) <= 2.0 && Math.abs(Math.floor(q[2]) + o2[2] - cz) <= 2.0 && Math.abs(q[1] - p[1]) < 3.0) {
                           keeper(
                              u,
                              (int)Math.floor(q[0]),
                              (int)Math.floor(q[1]),
                              (int)Math.floor(q[2]),
                              Theme.tr("Hologramm im Keeper-Muster", "hologram in keeper pattern")
                           );
                        }
                     }
                  }

                  return;
               }
            }
         }
      }
   }

   private static List<String> names(Entity e) {
      List<String> l = new ArrayList<>(3);

      try {
         Component c = e.getCustomName();
         if (c != null) {
            l.add(clean(c.getString()));
         }
      } catch (Exception var12) {
      }

      try {
         String s = clean(e.getDisplayName().getString());
         if (!s.isEmpty() && !l.contains(s)) {
            l.add(s);
         }
      } catch (Exception var11) {
      }

      if (e.getClass().getSimpleName().contains("TextDisplay") || e instanceof Display) {
         for (Class<?> k = e.getClass(); k != null; k = k.getSuperclass()) {
            try {
               Method m = k.getDeclaredMethod("getText");
               m.setAccessible(true);
               if (m.invoke(e) instanceof Component c) {
                  for (String line : c.getString().split("\n")) {
                     String s = clean(line);
                     if (!s.isEmpty() && !l.contains(s)) {
                        l.add(s);
                     }
                  }
               }
               break;
            } catch (Exception var13) {
            }
         }
      }

      return l;
   }

   public static void listNpcs() {
      List<String> l;
      synchronized (SEEN) {
         l = new ArrayList<>(SEEN);
      }

      HollowsClient.msg(
         Theme.tr("§eNamen in der Nähe: §f", "§eNames nearby: §f")
            + l.size()
            + (inHollows ? "" : Theme.tr(" §c(nicht in den Hollows erkannt)", " §c(Hollows not detected)"))
      );

      for (int i = 0; i < Math.min(25, l.size()); i++) {
         HollowsClient.msg("§7- §f" + l.get(i));
      }
   }

   /** Ergebnis des Wishing Compass eintragen. false = passt nicht zum Gebiet. */
   static boolean compass(String kind, int x, int y, int z, int err) {
      if (!allowed(kind, x, y, z)) {
         return false;
      }
      String name = kind;
      int color = -1;
      for (Hollows.Spot s : SPOTS) {
         if (s.kind().equals(kind)) {
            name = s.name();
            color = s.color();
         }
      }
      for (Hollows.Npc p : NPCS) {
         if (p.kind().equals(kind)) {
            name = p.name();
            color = p.color();
         }
      }
      Config.WP have = find(kind);
      if (have != null && have.prec > 4) {
         HollowsClient.msg(Theme.tr("§7Schon genauer bekannt: §f", "§7Already known more precisely: §f") + have.name);
         return true;
      }
      if (have != null) {
         Config.D.waypoints.remove(have);
      }
      Config.WP w = new Config.WP(name, kind, lobby, x, y, z, color, true);
      w.prec = 4;
      Config.D.waypoints.add(w);
      Config.save();
      HollowsClient.msg("§a✔ Wishing Compass: §f" + name + " §8(" + x + " " + y + " " + z + ", ±" + err + ")");
      return true;
   }

   static boolean allowed(String kind, int x, int y, int z) {
      boolean east = x >= 513;
      boolean south = z >= 513;
      boolean deep = y < 64;

      return switch (kind) {
         case "JADE" -> east && !south && !deep;
         case "AMETHYST" -> !east && !south && !deep;
         case "AMBER", "KING" -> !east && south && !deep;
         case "SAPPHIRE" -> east && south && !deep;
         case "TOPAZ" -> y < 80;
         default -> true;
      };
   }

   private static void update(Minecraft mc, String z) {
      for (Hollows.Spot sp : SPOTS) {
         if (z.equals(sp.zone())) {
            if (find(sp.kind()) == null) {
               add(sp.kind(), sp.name(), sp.color(), mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), Theme.tr("betreten", "entered"));
            }

            return;
         }
      }
   }

   static Config.WP find(String kind) {
      for (Config.WP w : Config.D.waypoints) {
         if (kind.equals(w.kind) && lobby.equals(w.lobby) && !w.approx) {
            return w;
         }
      }

      return null;
   }

   static void add(String kind, String name, int color, int x, int y, int z, String reason) {
      if (!lobby.isEmpty() || inHollows) {
         Config.WP w = new Config.WP(name, kind, lobby, x, y, z, color, true);
         Config.D.waypoints.add(w);
         Config.save();
         HollowsClient.msg(Theme.tr("§a✔ Wegpunkt gespeichert: §f", "§a✔ Waypoint saved: §f") + name + " §8(" + reason + ")");
      }
   }

   static void verify(String kind, String name, int color, String reason) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && inHollows) {
         if (!lobby.equals(verifiedLobby)) {
            VERIFIED.clear();
            verifiedLobby = lobby;
         }

         if (VERIFIED.add(kind)) {
            upsert(kind, name, color, mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), 4, reason);
         }
      }
   }

   static void upsert(String kind, String name, int color, int x, int y, int z, int prec, String reason) {
      if (prec > 3 || allowed(kind, x, y, z)) {
         if (prec >= 5) {
            inHollows = true;
            npcSeenAt = System.currentTimeMillis();
            npcLevel.set(Minecraft.getInstance().level);
         }

         Config.WP have = find(kind);
         if (have == null) {
            if (!lobby.isEmpty() || inHollows) {
               add(kind, name, color, x, y, z, reason);
               find(kind).prec = prec;
               if (prec < 4) {
                  find(kind).from = AUTO;
               }
            }
         } else if (have.prec <= prec) {
            int moved = Math.abs(have.x - x) + Math.abs(have.y - y) + Math.abs(have.z - z);
            if (have.prec != prec || moved >= 3) {
               boolean better = prec > have.prec;
               have.x = x;
               have.y = y;
               have.z = z;
               have.prec = prec;
               if (better) {
                  have.name = name;
               }

               if (prec < 4) {
                  have.from = AUTO;
               } else if (have.from != null && !have.from.isEmpty()) {
                  have.from = "";
                  have.name = name;
               }

               if (better) {
                  Config.save();
                  HollowsClient.msg(Theme.tr("§a✔ Wegpunkt genauer: §f", "§a✔ Waypoint refined: §f") + name + " §8(" + reason + ")");
               } else if (System.currentTimeMillis() - lastSave > 5000L) {
                  Config.save();
                  lastSave = System.currentTimeMillis();
               }
            }
         }
      }
   }

   private static String entityName(Entity e) {
      Component c = e.getCustomName();
      String s = c != null ? c.getString() : e.getName().getString();
      return clean(s);
   }

   private static void set(Crystal c, Crystal.State s) {
      Crystal.State old = STATES.put(c, s);
      if (s != Crystal.State.PLACED) {
         allPlaced = false;
      }

      if (!allPlaced && old != s && s == Crystal.State.FOUND && runStart == 0L) {
         runStart = System.currentTimeMillis();
      }

      if (!allPlaced && old == Crystal.State.NOT_FOUND && s == Crystal.State.FOUND && System.currentTimeMillis() - lobbyAt > 15000L) {
         crystalSpot(c, Theme.tr("Crystal hier gefunden", "crystal found here"));
      }
   }

   private static void checkAllPlaced() {
      if (!allPlaced && placed() == Crystal.values().length) {
         complete();
      }
   }

   /** Beim Betreten eines Gebiets sofort einen Wegpunkt setzen; genauere Funde (NPC, Crystal) ersetzen ihn. */
   private static void onZone(Minecraft mc, String z) {
      if (z.isEmpty() || lobby.isEmpty()) {
         return;
      }
      for (Hollows.Spot sp : SPOTS) {
         if (z.startsWith(sp.zone())) {
            int x = mc.player.getBlockX();
            int y = mc.player.getBlockY();
            int zz = mc.player.getBlockZ();
            if (find(sp.kind()) == null && allowed(sp.kind(), x, y, zz)) {
               add(sp.kind(), sp.name(), sp.color(), x, y, zz, Theme.tr("betreten", "entered"));
               find(sp.kind()).from = AUTO;
               Config.save();
            }
            return;
         }
      }
   }

   public static void onChat(String raw) {
      String plain = clean(raw);
      Divan.onChat(plain);
      Compass.onChat(plain);

      for (String[] l : LINKED) {
         if (plain.startsWith(l[0])) {
            switch (l[1]) {
               case "NPC_DOOR":
                  verify("NPC_DOOR", "Kalhuiki Door Guardian · Jungle Temple", Crystal.AMETHYST.color, "Kalhuiki Door Guardian");
                  break;
               case "DRAGON":
                  verify("DRAGON", "Golden Dragon · Dragon's Lair", -10390, "Golden Dragon");
                  break;
               case "KING":
                  verify("KING", "Goblin King · King Yolkar", -18905, "King Yolkar");
                  break;
               case "ODAWA":
                  verify("ODAWA", "Odawa", -13315175, "Odawa");
                  break;
               case "XALX":
                  verify("XALX", "Xalx", -13315175, "Xalx");
            }
         }
      }

      String raw0 = net.skynet.common.Theme.strip(raw);
      if (raw0.startsWith("  ")) {
         Crystal fc = plain.trim().endsWith(" Crystal") ? Crystal.byName(plain.trim()) : null;
         if (fc != null) {
            crystalSpot(fc, Theme.tr("Crystal hier bekommen", "got the crystal here"));
         }
      }

      String s = plain.toUpperCase(Locale.ROOT);
      if (!s.contains("CRYSTAL NUCLEUS LOOT BUNDLE") && !s.contains("CRYSTAL LOOT BUNDLE")) {
         if (s.contains("CRYSTAL") && (s.contains("PLACED") || s.contains("FOUND")) && !s.contains("NOT FOUND")) {
            for (Crystal c : Crystal.values()) {
               if (s.contains(c.name.toUpperCase(Locale.ROOT) + " CRYSTAL")) {
                  set(c, s.contains("PLACED") ? Crystal.State.PLACED : Crystal.State.FOUND);
               }
            }

            checkAllPlaced();
         }
      } else {
         complete();
      }
   }

   public static void complete() {
      long now = System.currentTimeMillis();
      allPlaced = true;
      if (now - lastComplete >= 30000L) {
         lastComplete = now;
         long ms = runStart > 0L ? now - runStart : 0L;
         lastRunMs = ms;
         long bestBefore = Config.best();
         if (ms > 0L) {
            Config.D.runs.add(new Config.Run(ms, now));
            Config.save();
         }

         runStart = 0L;

         for (Crystal c : Crystal.values()) {
            STATES.put(c, Crystal.State.NOT_FOUND);
         }

         boolean newBest = ms > 0L && bestBefore > 0L && ms < bestBefore;
         HollowsClient.msg(
            Theme.tr("§6✦ Crystal Nucleus abgeschlossen!", "§6✦ Crystal Nucleus completed!")
               + (ms > 0L ? Theme.tr(" §7Zeit: §f", " §7Time: §f") + Theme.time(ms) : "")
               + (newBest ? Theme.tr(" §a§lNEUE BESTZEIT! §8(vorher ", " §a§lNEW BEST! §8(was ") + Theme.time(bestBefore) + ")" : "")
         );
      }
   }

   public static List<Config.WP> displayed() {
      return Config.D.divanFocus && Divan.inMines() ? new ArrayList<>(Divan.markers()) : waypoints();
   }

   public static List<Config.WP> waypoints() {
      List<Config.WP> l = new ArrayList<>();
      l.add(new Config.WP("Crystal Nucleus", "NUCLEUS", lobby, 513, 106, 513, -1446409, true));

      for (Config.WP w : Config.D.waypoints) {
         if ((lobby.isEmpty() || w.lobby == null || w.lobby.isEmpty() || lobby.equals(w.lobby)) && shown(w)) {
            l.add(w);
         }
      }

      l.addAll(Divan.markers());
      return l;
   }

   public static void addExactHere(String kind, String name, int color, String reason) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && inHollows) {
         verify(kind, name, color, reason);
      }
   }

   private static boolean shown(Config.WP w) {
      if (!"CUSTOM".equals(w.kind) && (w.from == null || w.from.isEmpty())) {
         if (w.kind != null && w.kind.startsWith("KEEPER_")) {
            return true;
         }

         for (String[] s : SPOT) {
            if (s[0].equals(w.kind)) {
               return w.prec >= 4;
            }
         }

         for (Hollows.Npc p : NPCS) {
            if (p.kind().equals(w.kind)) {
               return w.prec >= 4;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   public static Config.WP waypointFor(Crystal c) {
      switch (c) {
         default:
            String k = c.name();

            for (Config.WP w : waypoints()) {
               if (w.kind != null && (k.endsWith("_") ? w.kind.startsWith(k) : k.equals(w.kind))) {
                  return w;
               }
            }

            return null;
      }
   }

   public static String regionAt(double x, double y, double z) {
      if (y < 64.0) {
         return "Magma Fields";
      } else {
         double cx = Math.abs(x - 513.0);
         double cz = Math.abs(z - 513.0);
         if (cx < 70.0 && cz < 70.0) {
            return "Crystal Nucleus";
         } else if (x < 513.0) {
            return z < 513.0 ? "Jungle" : "Goblin Holdout";
         } else {
            return z < 513.0 ? "Mithril Deposits" : "Precursor Remnants";
         }
      }
   }

   static {
      for (Crystal c : Crystal.values()) {
         STATES.put(c, Crystal.State.NOT_FOUND);
      }

      BOUNDS = new HashMap<>();
      BAL = Pattern.compile("(?<![A-Za-z])Bal(?![A-Za-z])");
      CRYSTAL_TAG = Pattern.compile("(Jade|Amber|Amethyst|Sapphire|Topaz) Crystal");
      lastSave = 0L;
      NPCS = List.of(
         new Hollows.Npc("Kalhuiki Door Guardian", "NPC_DOOR", "Kalhuiki Door Guardian · Jungle Temple", Crystal.AMETHYST.color),
         new Hollows.Npc("Professor Robot", "NPC_ROBOT", "Professor Robot · Lost Precursor City", Crystal.SAPPHIRE.color),
         new Hollows.Npc("King Yolkar", "KING", "King Yolkar · Goblin Holdout", -18905),
         new Hollows.Npc("Xalx", "XALX", "Xalx · Goblin Holdout", -24765),
         new Hollows.Npc("Odawa", "ODAWA", "Odawa · Jungle", -13315175),
         new Hollows.Npc("Sludge", "SLUDGE", "Sludge · Jungle", -8662197),
         new Hollows.Npc("Chunk", "CHUNK", "Chunk · Precursor Remnants", -10696449),
         new Hollows.Npc("Forger", "FORGER", "Forger · Mithril Deposits", -2061748),
         new Hollows.Npc("Golden Dragon", "DRAGON", "Golden Dragon · Dragon's Lair", -10390),
         new Hollows.Npc("Boss Corleone", "CORLEONE", "Boss Corleone", -303249),
         new Hollows.Npc("Key Guardian", "KEY_GUARDIAN", "Key Guardian", -5796870)
      );
      SEEN = new ArrayList<>();
      lobbyAt = System.currentTimeMillis();
      npcSeenAt = 0L;
      SPOT = new String[][]{
         {"JADE", "Jade-Crystal · Mines of Divan"},
         {"AMBER", "Amber-Crystal · Goblin Queen's Den"},
         {"AMETHYST", "Amethyst-Crystal · Jungle Temple"},
         {"SAPPHIRE", "Sapphire-Crystal · Lost Precursor City"},
         {"TOPAZ", "Topaz-Crystal · Khazad-dûm (Bal)"}
      };
      LINKED = new String[][]{
         {"[NPC] Kalhuiki Door Guardian:", "NPC_DOOR"},
         {"[NPC] Golden Dragon:", "DRAGON"},
         {"[NPC] King Yolkar:", "KING"},
         {"[NPC] Odawa:", "ODAWA"},
         {"[NPC] Xalx:", "XALX"}
      };
      VERIFIED = new HashSet<>();
      verifiedLobby = "";
      allPlaced = true;
      lastComplete = 0L;
      TARGETS = List.of(
         new Hollows.Target("SAPPHIRE", "Precursor City (Sapphire)", Crystal.SAPPHIRE.color, 668, 110, 668),
         new Hollows.Target("JADE", "Mines of Divan (Jade)", Crystal.JADE.color, 668, 110, 357),
         new Hollows.Target("AMETHYST", "Jungle Temple (Amethyst)", Crystal.AMETHYST.color, 357, 115, 357),
         new Hollows.Target("KING", "Goblin King · King Yolkar", -18905, 330, 130, 640),
         new Hollows.Target("AMBER", "Goblin Queen's Den (Amber)", Crystal.AMBER.color, 390, 135, 700),
         new Hollows.Target("TOPAZ", "Bal · Khazad-dûm (Topaz)", Crystal.TOPAZ.color, 513, 40, 513)
      );
   }

   private record Npc(String match, String kind, String name, int color) {
   }

   public record Spot(String zone, String name, String kind, int color) {
   }

   public record Target(String kind, String name, int color, int x, int y, int z) {
   }
}
