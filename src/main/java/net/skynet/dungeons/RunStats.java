package net.skynet.dungeons;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public final class RunStats {
   public static final Map<String, RunStats.P> PLAYERS = new LinkedHashMap<>();
   public static final Map<String, String> PARTY = new LinkedHashMap<>();
   public static volatile long summaryUntil = 0L;
   public static volatile long summaryAt = 0L;
   public static final long SUMMARY_MS = 10000L;
   public static volatile String summaryTitle = "";
   public static volatile String summaryScore = "";
   public static volatile String summaryRank = "";
   public static volatile String summaryTime = "";
   private static final Pattern TAB_MEMBER = Pattern.compile(
      "\\[\\d+\\]\\s*(?:\\[[^\\]]+\\]\\s*)?([A-Za-z0-9_]{2,16})\\b[^(]*\\((Archer|Berserk|Healer|Mage|Tank|DEAD|EMPTY)(?:\\s+([IVXLC0-9]+))?\\)"
   );
   private static volatile boolean summaryShown = false;
   private static volatile long essenceChatAt = 0L;
   private static final Pattern DEATH = Pattern.compile("☠\\s+(\\w{1,16})\\s");
   private static final Pattern ESSENCE = Pattern.compile("(\\w{1,16}) found a Wither Essence");
   private static final Pattern TEAM_SCORE = Pattern.compile("Team Score:\\s*(\\d+)\\s*\\(([^)]+)\\)");

   private RunStats() {
   }

   static void reset() {
      synchronized (PLAYERS) {
         PLAYERS.clear();
         PARTY.clear();
      }

      summaryShown = false;
      summaryUntil = 0L;
   }

   private static void readParty(Minecraft mc) {
      if (mc.getConnection() != null) {
         Map<String, String> found = new LinkedHashMap<>();

         try {
            for (PlayerInfo pi : mc.getConnection().getListedOnlinePlayers()) {
               Component d = pi.getTabListDisplayName();
               if (d != null) {
                  Matcher m = TAB_MEMBER.matcher(Theme.clean(d.getString()));
                  if (m.find() && !m.group(2).equals("EMPTY")) {
                     found.put(m.group(1), m.group(2) + (m.group(3) != null ? " " + m.group(3) : ""));
                  }
               }
            }
         } catch (Exception var8) {
         }

         if (!found.isEmpty()) {
            synchronized (PLAYERS) {
               for (Entry<String, String> e : found.entrySet()) {
                  if (!e.getValue().startsWith("DEAD") || !PARTY.containsKey(e.getKey())) {
                     PARTY.put(e.getKey(), e.getValue());
                  }
               }
            }
         }
      }
   }

   static boolean inParty(String name) {
      synchronized (PLAYERS) {
         if (PARTY.isEmpty()) {
            return true;
         }

         for (String p : PARTY.keySet()) {
            if (p.equalsIgnoreCase(name)) {
               return true;
            }
         }

         return false;
      }
   }

   private static RunStats.P of(String name) {
      synchronized (PLAYERS) {
         return PLAYERS.computeIfAbsent(name, k -> new RunStats.P());
      }
   }

   private static String self() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player == null ? "You" : Theme.clean(mc.player.getName().getString());
   }

   private static List<Player> party(Minecraft mc) {
      List<Player> l = new ArrayList<>();
      if (mc.level != null && mc.getConnection() != null) {
         for (Player p : mc.level.players()) {
            if (!p.isSpectator()
               && (p == mc.player || p.getUUID().version() == 4)
               && mc.getConnection().getPlayerInfo(p.getUUID()) != null
               && inParty(Theme.clean(p.getName().getString()))) {
               l.add(p);
            }
         }

         return l;
      } else {
         return l;
      }
   }

   static void tick(Minecraft mc) {
      if (Dungeon.inDungeon) {
         readParty(mc);
         synchronized (PLAYERS) {
            for (String n : PARTY.keySet()) {
               PLAYERS.computeIfAbsent(n, k -> new RunStats.P());
            }
         }

         for (Player p : party(mc)) {
            RunStats.P st = of(Theme.clean(p.getName().getString()));
            st.uuid = p.getUUID();
         }

         synchronized (PLAYERS) {
            for (Entry<String, String> e : PARTY.entrySet()) {
               RunStats.P st = PLAYERS.get(e.getKey());
               if (st != null && !e.getValue().startsWith("DEAD")) {
                  st.cls = e.getValue();
               }
            }
         }
      }
   }

   static void creditSecret(BlockPos pos, String category, double r) {
      if (!category.equals("wither") || System.currentTimeMillis() - essenceChatAt >= 3000L) {
         Minecraft mc = Minecraft.getInstance();
         Player best = null;
         double bd = r * r;

         for (Player p : party(mc)) {
            double d = pos.distToCenterSqr(p.getX(), p.getY(), p.getZ());
            if (d < bd) {
               bd = d;
               best = p;
            }
         }

         if (best != null) {
            of(Theme.clean(best.getName().getString())).secrets++;
         }
      }
   }

   static void creditRoom(Set<Long> cells) {
      Minecraft mc = Minecraft.getInstance();

      for (Player p : party(mc)) {
         long k = (long)Dungeon.cellX(p.getX()) << 32 | Dungeon.cellZ(p.getZ()) & 4294967295L;
         if (cells.contains(k)) {
            of(Theme.clean(p.getName().getString())).rooms++;
         }
      }
   }

   public static void onChat(String raw) {
      if (Dungeon.inDungeon) {
         String s = net.skynet.common.Theme.strip(raw);
         Matcher m;
         if ((m = DEATH.matcher(s)).find()) {
            String n = m.group(1);
            // „☠ Defeated Livid in 04m 46s“ ist die Zusammenfassung, kein Tod
            if (!n.equals("Defeated")) of(n.equals("You") ? self() : n).deaths++;
         }

         if ((m = ESSENCE.matcher(s)).find()) {
            essenceChatAt = System.currentTimeMillis();
            of(m.group(1)).secrets++;
         }

         if ((m = TEAM_SCORE.matcher(s)).find() && !summaryShown) {
            summaryShown = true;
            summaryScore = m.group(1);
            summaryRank = m.group(2).trim();
            summaryTime = Dungeon.elapsedSec >= 0 ? Theme.time(Dungeon.elapsedSec * 1000L) : "";
            summaryTitle = "Score " + summaryScore + " (" + summaryRank + ")" + (summaryTime.isEmpty() ? "" : " · " + summaryTime);
            summaryAt = System.currentTimeMillis();
            summaryUntil = summaryAt + 10000L;
            printSummary();
         }
      }
   }

   public static List<Entry<String, RunStats.P>> sorted() {
      List<Entry<String, RunStats.P>> l;
      synchronized (PLAYERS) {
         l = new ArrayList<>(PLAYERS.entrySet());
      }

      l.removeIf(e -> !inParty(e.getKey()));
      l.sort(
         (a, b) -> a.getValue().secrets != b.getValue().secrets
            ? Integer.compare(b.getValue().secrets, a.getValue().secrets)
            : Integer.compare(b.getValue().rooms, a.getValue().rooms)
      );
      return l;
   }

   public static void printSummary() {
      List<Entry<String, RunStats.P>> l = sorted();
      DungeonsClient.msg("§6§l" + Theme.tr("Run-Übersicht", "Run summary") + (summaryTitle.isEmpty() ? "" : " §7· §f" + summaryTitle));
      if (l.isEmpty()) {
         DungeonsClient.msg(Theme.tr("§7Noch keine Daten.", "§7No data yet."));
      } else {
         for (Entry<String, RunStats.P> e : l) {
            RunStats.P p = e.getValue();
            DungeonsClient.msg(
               String.format(
                  "§f%-16s §e%2d §7Secrets  §b%2d §7%s  %s%d §7%s",
                  e.getKey(),
                  p.secrets,
                  p.rooms,
                  Theme.tr("Räume", "rooms"),
                  p.deaths > 0 ? "§c" : "§8",
                  p.deaths,
                  Theme.tr("Tode", "deaths")
               )
            );
         }

         DungeonsClient.msg(
            Theme.tr("§8Secrets/Räume der anderen sind geschätzt (wer am nächsten dran war).", "§8Other players' secrets/rooms are estimated (closest player).")
         );
      }
   }

   public static final class P {
      public int secrets;
      public int rooms;
      public int deaths;
      public String cls = "";
      public UUID uuid;
   }
}
