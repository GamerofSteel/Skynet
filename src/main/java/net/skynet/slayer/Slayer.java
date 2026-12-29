package net.skynet.slayer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public final class Slayer {
   public static volatile boolean questActive = false;
   public static volatile SlayerType type = null;
   public static volatile SlayerType lastType = null;
   public static volatile int tier = 0;
   public static volatile Slayer.Status status = Slayer.Status.NONE;
   public static volatile String progress = "";
   public static volatile double progressPct = -1.0;
   public static volatile long bossSpawnAt = 0L;
   public static volatile long completeAt = 0L;
   public static volatile long questStartAt = 0L;
   public static volatile long cocoonAt = 0L;
   public static volatile String rngMeter = "";
   public static volatile String slayerLevel = "";
   public static volatile String debug = "";
   public static volatile int sessionKills = 0;
   /** Cocoon (The Primordial): Bosse und dadurch gesparte Quest-Kosten in dieser Sitzung. */
   public static volatile int sessionCocoons = 0;
   public static volatile long sessionSaved = 0L;
   private static long cocoonCountedAt = 0L;
   public static final long sessionStart = System.currentTimeMillis();
   public static volatile long lastKillMs = 0L;
   public static volatile double combatA = -1.0;
   public static volatile double combatB = -1.0;
   public static volatile double combatExtra = 0.0;
   /** Seit wann combatExtra auf Bestätigung durch das Scoreboard wartet. */
   private static volatile long extraAt = 0L;
   /** Nur schätzen, solange das Scoreboard mitzieht: Diana- und Dungeon-Mobs geben Combat-XP, zählen aber nicht für die Quest. */
   private static volatile boolean extraOk = false;
   public static volatile String combatUnit = "Combat XP";
   public static volatile long lastSpawnMs = 0L;
   private static volatile long lastSpawnFor = 0L;
   private static final Pattern PROGRESS = Pattern.compile("\\(?([\\d.,]+[kKmM]?)\\s*/\\s*([\\d.,]+[kKmM]?)\\)?\\s*(.*)");
   public static volatile boolean killsMode = false;
   public static volatile double xpPerKill = 0.0;
   private static volatile long questCost = 0L;
   private static volatile long costWatchUntil = 0L;
   private static volatile boolean questFree;
   private static volatile boolean questStarted = true;
   private static volatile boolean questCocoon;
   private static final ArrayDeque<long[]> PURSE = new ArrayDeque<>();
   private static final Pattern PURSE_DELTA = Pattern.compile("\\((-[\\d,]+)\\)");
   private static final Pattern PURSE_LINE = Pattern.compile("^(?:Purse|Piggy):\\s*([\\d,]+(?:\\.\\d+)?)");
   private static final Pattern RNG = Pattern.compile("^[^:]*RNG Meter - ([\\d,]{1,15}) Stored XP");
   private static final Pattern LVL = Pattern.compile("^[^:]*?(\\w+ Slayer LVL \\d{1,3}.*)");
   private static final Pattern LVL_NEXT = Pattern.compile("(\\w+) Slayer LVL (\\d{1,3}) - Next LVL in ([\\d,]{1,15}) XP");
   private static final Pattern LVL_MAX = Pattern.compile("(\\w+) Slayer LVL (\\d{1,3}) - LVL MAXED OUT");
   private static final Pattern ACTION_COMBAT = Pattern.compile("\\+([\\d,.]+) Combat");
   private static String lastAction = "";
   private static long lastActionAt = 0L;
   public static volatile long lastActivityAt = 0L;
   private static long lastQuestSeenAt = 0L;
   private static final ArrayDeque<Long> RECENT_KILLS = new ArrayDeque<>();
   private static final int WAKE_KILLS = 3;
   private static final Pattern MENU_TOTAL = Pattern.compile("(?i)total\\s+(?:slayer\\s+)?(?:xp|experience)\\s*:?\\s*([\\d,]+)");
   private static final Pattern MENU_XP = Pattern.compile("(?i)^(?:\\w+\\s+slayer\\s+)?(?:slayer\\s+)?xp\\s*:?\\s*([\\d,]+)(?:\\s*/\\s*[\\d,.]+[kKmM]?)?\\s*$");
   private static final Pattern MENU_LVL = Pattern.compile("(?i)\\b(\\w+) Slayer:?\\s*LVL\\s*(\\d+)");
   private static final Map<String, Long> MENU_SEEN = new HashMap<>();
   private static final Pattern LEADERBOARD = Pattern.compile(
      "^(Revenant Horror|Tarantula Broodfather|Sven Packmaster|Voidgloom Seraph|Inferno Demonlord|Riftstalker Bloodfiend):\\s*([\\d,]+)(.*)$"
   );
   private static final Pattern LB_TOP = Pattern.compile("(?i)top\\s*([\\d.,]+)\\s*%");
   private static final Pattern LB_POS = Pattern.compile("#\\s*([\\d,]+)");
   private static final Pattern FRACTION = Pattern.compile("(\\d[\\d,.]*[kKmM]?)\\s*/\\s*(\\d[\\d,.]*[kKmM]?)");
   private static final Pattern ODDS = Pattern.compile("(?i)(?:odds|chance)\\D*?(\\d+(?:[.,]\\d+)?)\\s*%");
   private static final Pattern SELECTED_DROP = Pattern.compile("(?i)selected(?:\\s+drop)?\\s*:\\s*(.+)");

   private Slayer() {
   }

   /** Cocoon dieses Bosses aktiv: gilt bis zur nächsten Quest, höchstens 60 s. */
   public static boolean cocoonActive() {
      return cocoonAt > 0L && System.currentTimeMillis() - cocoonAt < 60000L;
   }

   /** Boss tot oder fast tot, sein „SLAYER QUEST COMPLETE“ (dort zählt der Kill) kommt aber noch: Hypixel meldet Drops vorher. */
   static boolean killPending() {
      return System.currentTimeMillis() - completeAt > 4000L
         && (status == Slayer.Status.BOSS || status == Slayer.Status.SLAIN || bossSpawnAt > 0L || cocoonActive());
   }

   public static boolean recentlyActive() {
      return questActive || System.currentTimeMillis() - completeAt < 20000L;
   }

   public static boolean bossPhase() {
      return status == Slayer.Status.BOSS || status == Slayer.Status.SLAIN || bossSpawnAt > 0L || System.currentTimeMillis() - completeAt < 20000L;
   }

   public static void tick(Minecraft mc) {
      if (mc.level != null && mc.player != null) {
         List<String> lines = sidebar(mc);
         trackPurse(lines);
         int idx = -1;

         for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith("Slayer Quest")) {
               idx = i;
               break;
            }
         }

         if (idx < 0) {
            if (questActive) {
               questActive = false;
               if (status != Slayer.Status.SLAIN) {
                  status = Slayer.Status.NONE;
               }
            }

            debug = Theme.tr("Keine Slayer-Quest im Scoreboard (", "No slayer quest on the scoreboard (") + lines.size() + Theme.tr(" Zeilen)", " lines)");
         } else {
            String bossLine = idx + 1 < lines.size() ? lines.get(idx + 1) : "";
            SlayerType t = SlayerType.fromQuestLine(bossLine);
            long nowT = System.currentTimeMillis();
            if (!questActive && nowT - lastQuestSeenAt > 15000L) {
               questStartAt = nowT;
               bossSpawnAt = 0L;
            }

            lastQuestSeenAt = nowT;
            questActive = true;
            if (t != null) {
               type = t;
               lastType = t;
               PlayerXp.share(t);
            }

            tier = SlayerType.tierOf(bossLine);
            Slayer.Status st = Slayer.Status.GRINDING;
            String prog = "";
            double pct = -1.0;

            for (int i = idx + 1; i < Math.min(lines.size(), idx + 6); i++) {
               String l = lines.get(i);
               if (l.contains("Slay the boss")) {
                  st = Slayer.Status.BOSS;
               } else if (l.contains("Boss slain")) {
                  st = Slayer.Status.SLAIN;
               }

               Matcher m = PROGRESS.matcher(l);
               if (m.find()) {
                  double a = num(m.group(1));
                  double b = num(m.group(2));
                  if (!(b <= 0.0)) {
                     if (a != combatA || b != combatB) {
                        if (combatA >= 0.0 && b == combatB && a > combatA) {
                           progressKill();
                           extraOk = true;
                        }

                        combatA = a;
                        combatB = b;
                        combatExtra = 0.0;
                     }

                     if (combatExtra > 0.0 && nowT - extraAt > 3000L) {
                        combatExtra = 0.0;
                        extraOk = false;
                     }

                     combatUnit = m.group(3).isBlank() ? "Combat XP" : m.group(3).trim();
                     killsMode = combatUnit.toLowerCase(Locale.ROOT).contains("kill");
                     if (killsMode) {
                        long req = type != null ? type.spawnXp(tier) : 0L;
                        xpPerKill = req > 0L ? req / b : 0.0;
                        prog = fmt(a) + "/" + fmt(b) + " Kills" + (req > 0L ? " §8· §e≈" + fmt(a * xpPerKill) + "/" + fmt(req) + " XP" : "");
                        pct = Math.min(1.0, a / b);
                     } else {
                        double est = Math.min(b, a + combatExtra);
                        prog = fmt(est) + "/" + fmt(b) + " " + combatUnit;
                        pct = Math.min(1.0, est / b);
                     }
                     break;
                  }
               }
            }

            if (st == Slayer.Status.BOSS && bossSpawnAt == 0L) {
               bossSpawnAt = System.currentTimeMillis();
            }

            if (bossSpawnAt > 0L && questStartAt > 0L && lastSpawnFor != bossSpawnAt) {
               lastSpawnFor = bossSpawnAt;
               lastSpawnMs = Math.max(0L, bossSpawnAt - questStartAt);
            }

            if (st != Slayer.Status.GRINDING) {
               combatA = -1.0;
               combatB = -1.0;
               combatExtra = 0.0;
            }

            if (st != status && st != Slayer.Status.GRINDING) {
               lastActivityAt = System.currentTimeMillis();
            }

            status = st;
            progress = prog;
            progressPct = pct;
            debug = (type == null ? "?" : type.display) + " T" + tier + " · " + status + (prog.isEmpty() ? "" : " · " + prog);
         }
      } else {
         questActive = false;
      }
   }

   public static String fmt(double v) {
      if (v >= 1000000.0) {
         return trim(v / 1000000.0) + "M";
      } else {
         return v >= 100000.0 ? trim(v / 1000.0) + "k" : String.format(Locale.ROOT, "%,d", (long)v);
      }
   }

   private static String trim(double v) {
      String s = String.format(Locale.ROOT, "%.2f", v);
      return s.contains(".") ? s.replaceAll("0+$", "").replaceAll("\\.$", "") : s;
   }

   public static void onActionBar(String raw) {
      if (status == Slayer.Status.GRINDING) {
         String s = Theme.strip(raw);
         Matcher m = ACTION_COMBAT.matcher(s);
         if (m.find()) {
            long now = System.currentTimeMillis();
            String key = m.group(0) + s.substring(m.end(), Math.min(s.length(), m.end() + 16));
            if (!key.equals(lastAction) || now - lastActionAt >= 2500L) {
               lastAction = key;
               lastActionAt = now;
               double v = num(m.group(1));
               if (!(v <= 0.0)) {
                  if (extraOk && !killsMode && combatB > 0.0 && v < combatB) {
                     if (combatExtra <= 0.0) {
                        extraAt = now;
                     }
                     combatExtra = Math.min(Math.max(0.0, combatB - combatA), combatExtra + v);
                  }
               }
            }
         }
      }
   }

   private static void trackPurse(List<String> lines) {
      long now = System.currentTimeMillis();
      for (String l : lines) {
         Matcher m = PURSE_LINE.matcher(l);
         if (m.find()) {
            long v = (long)Double.parseDouble(m.group(1).replace(",", ""));
            long[] last = PURSE.peekLast();
            if (last == null || last[1] != v) {
               PURSE.addLast(new long[]{now, v});
            }
            while (PURSE.size() > 2 && now - PURSE.peekFirst()[0] > 30000L) {
               PURSE.pollFirst();
            }
            // Hypixel zeigt die Änderung direkt hinter der Purse: „Purse: 2,067,218 (-91,200)“ → exakt
            Matcher d = PURSE_DELTA.matcher(l);
            if (costWatchUntil > 0L && d.find()) {
               long c = Long.parseLong(d.group(1).replace(",", ""));
               if (plausibleCost(c)) {
                  setQuestCost(c);
               }
            }
            break;
         }
      }
      if (costWatchUntil <= 0L) {
         return;
      }
      // Größter Abfall (Hoch → späteres Tief) von 5 s vor bis 8 s nach „SLAYER QUEST STARTED“.
      // (Vorher: „vorher“ = letzter Wert vor der Meldung – sank die Purse schon kurz davor, galt die Quest als gratis.)
      long start = costWatchUntil - 8000L;
      long peak = -1L;
      long drop = 0L;
      boolean seenBefore = false;
      boolean seenAfter = false;
      for (long[] p : PURSE) {
         if (p[0] < start - 5000L) {
            peak = p[1];
            seenBefore = true;
            continue;
         }
         if (p[0] <= start) {
            seenBefore = true;
         } else if (p[0] > start + 1000L) {
            seenAfter = true;
         }
         if (p[1] > peak) {
            peak = p[1];
         } else if (peak > 0L) {
            drop = Math.max(drop, peak - p[1]);
         }
      }
      if (plausibleCost(drop)) {
         setQuestCost(drop);
      } else if (now >= costWatchUntil) {
         if (drop < 1000L && seenBefore && seenAfter && PURSE.size() >= 1) {
            questFree = true;
         }
         costWatchUntil = 0L;
      }
   }

   /** Abzug passt zu irgendeiner Stufe dieses Slayers (30–105 % des Listenpreises). */
   private static boolean plausibleCost(long c) {
      SlayerType t = type != null ? type : lastType;
      if (t == null || c <= 0L) {
         return false;
      }
      for (int i = 1; i <= 5; i++) {
         long base = t.questCost(i);
         if (base > 0L && c >= base * 0.3 && c <= base * 1.05) {
            return true;
         }
      }
      return false;
   }

   /** Erkannte Kosten übernehmen und Rabattfaktor (Aatrox, Perks, Shards …) für Rückfallwerte lernen. */
   private static void setQuestCost(long c) {
      questCost = c;
      costWatchUntil = 0L;
      SlayerType t = type != null ? type : lastType;
      if (t == null) {
         return;
      }
      int tr = tier > 0 ? tier : 0;
      double best = Double.NaN;
      for (int i = 1; i <= 5; i++) {
         long base = t.questCost(i);
         if (base <= 0L) {
            continue;
         }
         double f = c / (double)base;
         if (f >= 0.3 && f <= 1.05 && (i == tr || Double.isNaN(best))) {
            best = f;
         }
      }
      if (!Double.isNaN(best)) {
         Config.D.costFactor.put(t.name(), best);
      }
   }

   /** Rückfall ohne erkannte Purse-Änderung: Listenpreis × zuletzt gelernter Rabatt. */
   static long fallbackCost(SlayerType t, int tr) {
      if (t == null) {
         return 0L;
      }
      double f = Config.D.costFactor.getOrDefault(t.name(), 1.0);
      return Math.round(t.questCost(tr) * f);
   }

   static long costOf(Config.Kill k) {
      if (k.free) {
         return 0L;
      }

      if (k.cost > 0L) {
         return k.cost;
      }

      SlayerType t;
      try {
         t = SlayerType.valueOf(k.slayer);
      } catch (Exception e) {
         return 0L;
      }

      return t.questCost(k.tier);
   }

   public static double[] money(SlayerType t) {
      return Profit.money(t);
   }

   /** Quest-Kosten: gespeicherte Kills + Hochrechnung für ältere (Liste ist gekappt). */
   static double spent(SlayerType t) {
      // Fortlaufende Summe; einmalig aus der alten Hochrechnung gestartet. Die Hochrechnung selbst sprang,
      // sobald alte Kills (gratis/andere Stufe) aus der 500er-Liste fielen → Millionen-Sprünge pro Boss.
      Long run = Config.D.spentTotal.get(t.name());
      if (run == null) {
         run = (long)spentLegacy(t);
         Config.D.spentTotal.put(t.name(), run);
         Config.save();
      }
      return run;
   }

   static void addSpent(SlayerType t, long c) {
      if (t != null && c > 0L) {
         spent(t);
         Config.D.spentTotal.merge(t.name(), c, Long::sum);
      }
   }

   private static double spentLegacy(SlayerType t) {
      long spent = 0L;
      long listed = 0L;

      for (Config.Kill k : Config.D.kills) {
         if (k.slayer.equals(t.name())) {
            spent += costOf(k);
            listed++;
         }
      }

      int total = kills(t);
      if (total > listed && listed > 0L) {
         spent += (total - listed) * (spent / listed);
      } else if (total > listed) {
         spent += (total - listed) * t.questCost(tier > 0 ? tier : 4);
      }

      return spent + Config.D.failedCost.getOrDefault(t.name(), 0L);
   }

   private static void progressKill() {
      long now = System.currentTimeMillis();
      RECENT_KILLS.addLast(now);

      while (!RECENT_KILLS.isEmpty() && now - RECENT_KILLS.peekFirst() > 90000L) {
         RECENT_KILLS.pollFirst();
      }

      if (!idle() || RECENT_KILLS.size() >= 3) {
         lastActivityAt = now;
      }
   }

   public static boolean idle() {
      if (Config.D.hideIdle && status != Slayer.Status.BOSS && !bossSpawning()) {
         long now = System.currentTimeMillis();
         return now - Math.max(lastActivityAt, completeAt) > 60000L;
      } else {
         return false;
      }
   }

   public static boolean bossSpawning() {
      return status == Slayer.Status.GRINDING && progressPct >= 0.999;
   }

   static double num(String s) {
      s = s.replace(",", "").trim();
      double mul = 1.0;
      if (s.endsWith("k") || s.endsWith("K")) {
         mul = 1000.0;
         s = s.substring(0, s.length() - 1);
      } else if (s.endsWith("m") || s.endsWith("M")) {
         mul = 1000000.0;
         s = s.substring(0, s.length() - 1);
      }

      try {
         return Double.parseDouble(s) * mul;
      } catch (NumberFormatException e) {
         return 0.0;
      }
   }

   static List<String> sidebar(Minecraft mc) {
      List<String> out = new ArrayList<>();

      try {
         Scoreboard sb = mc.level.getScoreboard();
         Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
         if (obj == null) {
            return out;
         }

         List<PlayerScoreEntry> es = new ArrayList<>(sb.listPlayerScores(obj));
         es.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());

         for (PlayerScoreEntry e : es) {
            PlayerTeam t = sb.getPlayersTeam(e.owner());
            String line;
            if (t != null) {
               line = t.getPlayerPrefix().getString() + e.owner() + t.getPlayerSuffix().getString();
            } else {
               line = e.display() != null ? e.display().getString() : e.owner();
            }

            if (e.display() != null && t != null && Theme.clean(line).length() < 3) {
               line = e.display().getString();
            }

            out.add(Theme.clean(line));
         }
      } catch (Exception var9) {
      }

      return out;
   }

   /** Boss gecocoont: Der Re-Kill braucht keine neue Quest → deren Kosten gelten als gespart (Ketten zählen einzeln: Ein Re-Kill dauert länger als 5 s, nur doppelte Meldungen desselben Cocoons fallen weg). */
   private static void countCocoon(String line) {
      long now = System.currentTimeMillis();
      if (now - cocoonCountedAt < 5000L) {
         return;
      }

      SlayerType t = type != null ? type : lastType;
      if (t == null) {
         return;
      }

      cocoonCountedAt = now;
      long saved = questCost > 0L ? questCost : fallbackCost(t, tier > 0 ? tier : 4);
      Config.D.cocoonCount.merge(t.name(), 1, Integer::sum);
      Config.D.cocoonSaved.merge(t.name(), saved, Long::sum);
      sessionCocoons++;
      sessionSaved += saved;
      debug = "Cocoon: " + line;
      Config.save();
      SlayerClient.msg("§aCocoon! §7Quest gespart: §6" + fmt(saved) + " §7(gesamt " + Config.D.cocoonCount.values().stream().mapToInt(Integer::intValue).sum() + "× · §6" + fmt(Config.D.cocoonSaved.values().stream().mapToLong(Long::longValue).sum()) + "§7)");
   }

   /**
    * Cocoon eines Slayer-BOSSES? Nur die Chat-Zeile „YOU COCOONED YOUR SLAYER BOSS“ zählt, Minibosse nicht.
    */
   private static boolean bossCocoon(String lo) {
      // Hypixel: „YOU COCOONED YOUR SLAYER BOSS“ (Miniboss: „… SLAYER MINIBOSS“ → enthält „slayer boss“ nicht).
      return lo.contains("cocooned your slayer boss");
   }

   public static void onChat(String raw) {
      for (String line : Theme.strip(raw).split("\n")) {
         String l = line.trim();
         String lo = l.toLowerCase(Locale.ROOT);
         // Nur echte System-Nachrichten zählen – kein Party-/Guild-/Spieler-Chat (sonst gab es Mini-Spins ohne Cocoon).
         boolean playerChat = l.startsWith("[")
            || l.matches("^(Party|Guild|Co-op|Officer) >.*")
            || l.startsWith("From ")
            || l.startsWith("To ")
            || l.matches("^[A-Za-z0-9_]{1,16}: .*");
         if (!playerChat && lo.contains("cocoon") && bossCocoon(lo)) {
            questCocoon = true;
            if (lo.contains("boss")) {
               cocoonAt = System.currentTimeMillis();
            }
            countCocoon(l);
         }

         if (l.startsWith("SLAYER QUEST STARTED")) {
            lastActivityAt = System.currentTimeMillis();
            questStartAt = System.currentTimeMillis();
            questCost = 0L;
            questFree = false;
            questStarted = true;
            costWatchUntil = questStartAt + 8000L;
            cocoonAt = 0L;
            bossSpawnAt = 0L;
            status = Slayer.Status.GRINDING;
         } else if (l.startsWith("SLAYER QUEST COMPLETE")) {
            long now = System.currentTimeMillis();
            long ms = bossSpawnAt > 0L ? now - bossSpawnAt : 0L;
            completeAt = now;
            status = Slayer.Status.SLAIN;
            sessionKills++;
            lastKillMs = ms;
            SlayerType t = type != null ? type : lastType;
            Config.Kill kill = new Config.Kill(t == null ? "" : t.name(), tier, ms);
            if (bossSpawnAt > 0L && questStartAt > 0L) {
               kill.spawnMs = Math.max(0L, bossSpawnAt - questStartAt);
               lastSpawnMs = kill.spawnMs;
            }

            // Quest-Start nicht gesehen (Relog, Lobby-Wechsel) heißt nicht gratis → Standardkosten.
            kill.free = questStarted && questFree || questCocoon;
            kill.cost = kill.free ? 0L : (questCost > 0L ? questCost : fallbackCost(t, tier));
            if (t != null) {
               spent(t); // Startwert festlegen, bevor der neue Kill in der Liste steht
               addSpent(t, kill.cost);
            }
            Session.add(-kill.cost);
            if (net.skynet.qol.ModUsers.onHypixel(Minecraft.getInstance())) {
               Contest.count(t, tier); // vor kills.add: der allererste Zähler übernimmt die gespeicherten Bosse
            }
            questCost = 0L;
            questFree = false;
            questStarted = false;
            questCocoon = false;
            Config.D.kills.add(kill);

            while (Config.D.kills.size() > 500) {
               Config.D.kills.remove(0);
            }

            if (t != null) {
               Config.D.killCount.merge(t.name(), 1, Integer::sum);
               Config.Stat s = Config.stat(t);
               long gain = t.killXp(tier);
               if (s.xp >= 0L) {
                  s.xp += gain;
                  s.estimated += gain;
               }

               if (s.toNext >= 0L) {
                  s.toNext = Math.max(0L, s.toNext - gain);
               }
            }

            Config.save();
            bossSpawnAt = 0L;
         } else if (l.startsWith("SLAYER QUEST FAILED")) {
            // Bezahlte Quest ohne Kill: Kosten trotzdem als Ausgabe merken.
            SlayerType ft = type != null ? type : lastType;
            if (ft != null && questStarted && !questFree && !questCocoon) {
               long c = questCost > 0L ? questCost : fallbackCost(ft, tier > 0 ? tier : 4);
               spent(ft);
               Config.D.failedCost.merge(ft.name(), c, Long::sum);
               addSpent(ft, c);
               Session.add(-c);
               Config.save();
            }
            questStarted = false;
            questCost = 0L;
            questFree = false;
            questCocoon = false; // sonst gälte der nächste, bezahlte Boss noch als gratis
            costWatchUntil = 0L;
            status = Slayer.Status.NONE;
            bossSpawnAt = 0L;
         } else {
            Matcher m = RNG.matcher(l);
            // Gleiche Zeile kommt auch von Experimentation Table, Dungeons usw. – nur direkt nach „SLAYER QUEST COMPLETE“ zählt sie.
            if (m.find() && completeAt > 0L && System.currentTimeMillis() - completeAt < 15000L) {
               rngMeter = m.group(1);
               SlayerType rt = type != null ? type : lastType;
               if (rt != null) {
                  Config.stat(rt).rngStored = Long.parseLong(m.group(1).replace(",", ""));
                  Config.save();
               }
            }

            m = LVL.matcher(l);
            if (l.contains("Slayer LVL") && m.find()) {
               slayerLevel = m.group(1).replace("→", "").trim();
            }

            onLevelLine(l);
         }
      }
   }

   static boolean onLevelLine(String l) {
      Matcher m = LVL_NEXT.matcher(l);
      Matcher mx = LVL_MAX.matcher(l);
      boolean next = m.find();
      boolean max = !next && mx.find();
      if (!next && !max) {
         return false;
      }

      Matcher r = next ? m : mx;
      SlayerType t = SlayerType.fromChatName(r.group(1));
      if (t == null) {
         return false;
      }

      Config.Stat s = Config.stat(t);
      s.level = Integer.parseInt(r.group(2));
      long[] lv = t.levels();
      if (next) {
         s.toNext = Long.parseLong(m.group(3).replace(",", ""));
         s.maxed = false;
         if (s.level < lv.length) {
            s.xp = Math.max(0L, lv[s.level] - s.toNext);
            s.exact = true;
            s.estimated = 0L;
         }
      } else {
         s.maxed = true;
         s.toNext = 0L;
         if (!s.exact) {
            s.xp = -1L;
            s.estimated = 0L;
         }
      }

      s.at = System.currentTimeMillis();
      Config.save();
      return true;
   }

   public static void setExactXp(SlayerType t, long xp, int level) {
      Config.Stat s = Config.stat(t);
      s.xp = xp;
      s.exact = true;
      s.estimated = 0L;
      long[] lv = t.levels();
      if (level <= 0) {
         level = 0;

         while (level < lv.length && xp >= lv[level]) {
            level++;
         }
      }

      s.level = level;
      s.maxed = level >= lv.length;
      s.toNext = s.maxed ? 0L : Math.max(0L, lv[level] - xp);
      s.at = System.currentTimeMillis();
      Config.save();
   }

   static String rankOf(String rest) {
      Matcher m = LB_POS.matcher(rest);
      if (m.find()) {
         return "#" + m.group(1);
      }

      m = LB_TOP.matcher(rest);
      return m.find() ? "Top " + m.group(1) + "%" : "";
   }

   static Object[] leaderboardLine(String line) {
      Matcher m = LEADERBOARD.matcher(line.trim());
      if (!m.find()) {
         return null;
      }

      for (SlayerType t : SlayerType.values()) {
         if (t.display.equals(m.group(1))) {
            return new Object[]{t, Long.parseLong(m.group(2).replace(",", "")), rankOf(m.group(3))};
         }
      }

      return null;
   }

   private static void applyMenuXp(SlayerType t, long total, int level) {
      Long prev = MENU_SEEN.get(t.name());
      Config.Stat cur = Config.stat(t);
      if (prev == null || prev != total || !cur.exact || cur.estimated != 0L) {
         MENU_SEEN.put(t.name(), total);
         boolean changed = !cur.exact || cur.xp != total;
         setExactXp(t, total, level);
         if (changed) {
            SlayerClient.msg(
               Theme.tr("§7Slayer-XP übernommen: §f", "§7Slayer XP updated: §f")
                  + t.mob
                  + " §e"
                  + String.format(Locale.ROOT, "%,d", total)
                  + " XP §7(LVL "
                  + Config.stat(t).level
                  + ")"
            );
         }
      }
   }

   private static void readRng(String title, ItemStack st, String name) {
      ItemLore lore = (ItemLore)st.get(DataComponents.LORE);
      if (lore != null) {
         boolean meterItem = name.contains("RNG Meter");
         if (meterItem || title.contains("RNG Meter")) {
            String item = meterItem ? "" : name;
            boolean selected = meterItem;
            long a = -1L;
            long b = -1L;
            double odds = -1.0;

            for (Component c : lore.lines()) {
               String l = Theme.clean(c.getString());
               if (l.contains("SELECTED")) {
                  selected = true;
               }

               Matcher om = ODDS.matcher(l);
               if (odds < 0.0 && om.find()) {
                  try {
                     odds = Double.parseDouble(om.group(1).replace(",", "."));
                  } catch (NumberFormatException var22) {
                  }
               }

               Matcher m = SELECTED_DROP.matcher(l);
               if (meterItem && m.find() && !l.toLowerCase(Locale.ROOT).contains("click")) {
                  item = m.group(1).trim();
               }

               m = FRACTION.matcher(l);
               if (b < 0L && m.find()) {
                  double x = num(m.group(1));
                  double y = num(m.group(2));
                  if (y >= 1000.0 && x <= y * 1.01) {
                     a = (long)x;
                     b = (long)y;
                  }
               }
            }

            if (!meterItem && b > 0L && title.contains("RNG Meter")) {
               learnMeter(title, name, b, lore);
            }

            if (selected && b >= 0L) {
               String tl = title.toLowerCase(Locale.ROOT);
               if (!tl.contains("catacombs") && !tl.contains("dungeon") && !tl.contains("floor") && !tl.contains("master mode")) {
                  SlayerType.DropInfo di = item.isEmpty() ? null : SlayerType.info(item);
                  if (item.isEmpty() || di != null) {
                     // Slayer nur aus dem Menütitel oder dem gewählten Drop bestimmen – nie raten (sonst überschreibt z. B.
                     // das RNG-Meter-Item vom Experimentation Table den Fortschritt des zuletzt gespielten Slayers).
                     SlayerType t = SlayerType.fromQuestLine(title);
                     if (t == null) {
                        for (SlayerType c : SlayerType.values()) {
                           if (title.contains(c.mob)) {
                              t = c;
                              break;
                           }
                        }
                     }

                     if (t == null && di != null) {
                        t = SlayerType.ownerOf(di);
                     }

                     if (t == null && item.isEmpty() && tl.contains("slayer")) {
                        t = type != null ? type : lastType;
                     }

                     if (t != null) {
                        Config.Stat s = Config.stat(t);
                        if (s.rngGoal != b || s.rngStored != a || !item.isEmpty() && !item.equals(s.rngItem) || !(odds < 0.0) && odds != s.rngOdds) {
                           if (!item.isEmpty() && !item.equals(s.rngItem)) {
                              s.rngOdds = -1.0;
                           }

                           s.rngGoal = b;
                           s.rngStored = a;
                           if (odds > 0.0) {
                              s.rngOdds = odds;
                           }

                           if (!item.isEmpty()) {
                              s.rngItem = item;
                           }

                           Config.save();
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static final java.util.Set<String> METER_LOGGED = java.util.concurrent.ConcurrentHashMap.newKeySet();

   /** Meter-Ziel jedes Drops im RNG-Meter-Menü merken (für „Bester RNG-Meter“); Lore einmal pro Item ins Log. */
   private static void learnMeter(String title, String name, long goal, ItemLore lore) {
      SlayerType t = SlayerType.fromQuestLine(title);
      if (t == null) {
         for (SlayerType c : SlayerType.values()) {
            if (title.contains(c.mob)) {
               t = c;
               break;
            }
         }
      }
      if (t == null) {
         for (SlayerType c : SlayerType.values()) {
            if (Odds.base(c, name) != null) {
               t = c;
               break;
            }
         }
      }
      if (t == null || Odds.base(t, name) == null) {
         return;
      }
      Long old = Config.D.meterGoal.put(Odds.key(t, name), goal);
      if (old == null || old != goal) {
         Config.save();
      }
      if (METER_LOGGED.add(name)) {
         try {
            java.nio.file.Path f = Minecraft.getInstance().gameDirectory.toPath().resolve("config/skynet/rng-meter-log.txt");
            StringBuilder sb = new StringBuilder("== " + title + " / " + name + " goal=" + goal + "\n");
            for (Component c : lore.lines()) {
               sb.append(Theme.clean(c.getString())).append("\n");
            }
            net.skynet.common.JsonFile.append(f, sb.toString(), 1_000_000L, false);
         } catch (Exception ignored) {
         }
      }
   }

   public static void readMenu(AbstractContainerScreen<?> s) {
      String title = Theme.clean(s.getTitle().getString());

      for (Slot slot : s.getMenu().slots) {
         ItemStack st = slot.getItem();
         if (!st.isEmpty()) {
            String name = Theme.clean(st.getHoverName().getString());

            try {
               readRng(title, st, name);
            } catch (Exception var15) {
            }

            if (name.contains("Leaderboard")) {
               ItemLore lb = (ItemLore)st.get(DataComponents.LORE);
               if (lb != null) {
                  for (Component c : lb.lines()) {
                     Object[] r = leaderboardLine(Theme.clean(c.getString()));
                     if (r != null) {
                        applyMenuXp((SlayerType)r[0], (Long)r[1], -1);
                        String rk = (String)r[2];
                        Config.Stat cs = Config.stat((SlayerType)r[0]);
                        if (!rk.isEmpty() && !rk.equals(cs.lbRank)) {
                           cs.lbRank = rk;
                           Config.save();
                        }
                     }
                  }
               }
            } else {
               SlayerType t = null;

               for (SlayerType c : SlayerType.values()) {
                  if (name.contains(c.display) || name.contains(c.mob + " Slayer")) {
                     t = c;
                     break;
                  }
               }

               if (t != null) {
                  ItemLore lore = (ItemLore)st.get(DataComponents.LORE);
                  if (lore != null) {
                     long total = -1L;
                     int level = -1;

                     for (Component c : lore.lines()) {
                        String l = Theme.clean(c.getString());
                        Matcher m;
                        if ((m = MENU_LVL.matcher(l)).find() && SlayerType.fromChatName(m.group(1)) == t) {
                           level = Integer.parseInt(m.group(2));
                        }

                        if ((m = MENU_TOTAL.matcher(l)).find()) {
                           total = Long.parseLong(m.group(1).replace(",", ""));
                        } else if (total < 0L && (m = MENU_XP.matcher(l)).find()) {
                           total = Long.parseLong(m.group(1).replace(",", ""));
                        }
                     }

                     if (total >= 0L) {
                        long[] lv = t.levels();
                        if (level <= 0 || total >= lv[Math.min(level, lv.length) - 1] && (level >= lv.length || total < lv[level])) {
                           applyMenuXp(t, total, level);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public static int kills(SlayerType t) {
      return t == null ? 0 : Config.D.killCount.getOrDefault(t.name(), 0);
   }

   public static long avgKill(SlayerType t, int tier) {
      return t == null
         ? 0L
         : (long)Config.D.kills.stream().filter(k -> k.slayer.equals(t.name()) && k.tier == tier && k.ms > 0L).mapToLong(k -> k.ms).average().orElse(0.0);
   }

   public static long avgSpawn(SlayerType t, int tier) {
      return t == null
         ? 0L
         : (long)Config.D
            .kills
            .stream()
            .filter(k -> k.slayer.equals(t.name()) && k.tier == tier && k.spawnMs > 0L)
            .mapToLong(k -> k.spawnMs)
            .average()
            .orElse(0.0);
   }

   public static double rngChance(Config.Stat s) {
      if (s.rngGoal > 0L && s.rngStored >= s.rngGoal) {
         return 100.0;
      } else if (!(s.rngOdds <= 0.0) && s.rngGoal > 0L) {
         double p = Math.max(0.0, Math.min(1.0, (double)Math.max(0L, s.rngStored) / s.rngGoal));
         return Math.min(100.0, s.rngOdds * (1.0 + 2.0 * p));
      } else {
         return -1.0;
      }
   }

   public static long bestKill(SlayerType t, int tier) {
      return t == null
         ? 0L
         : Config.D.kills.stream().filter(k -> k.slayer.equals(t.name()) && k.tier == tier && k.ms > 0L).mapToLong(k -> k.ms).min().orElse(0L);
   }

   public static String roman(int n) {
      return switch (n) {
         case 1 -> "I";
         case 2 -> "II";
         case 3 -> "III";
         case 4 -> "IV";
         case 5 -> "V";
         default -> "";
      };
   }

   public enum Status {
      NONE,
      GRINDING,
      BOSS,
      SLAIN;
   }
}
