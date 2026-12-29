package net.skynet.slayer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.skynet.common.Look;

public final class Config {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("skynet-slayer.json");
   public static Config.Data D = new Config.Data();

   private Config() {
   }

   public static void load() {
      try {
         if (Files.exists(FILE)) {
            Config.Data d = (Config.Data)GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), Config.Data.class);
            if (d != null) {
               D = d;
            }

            if (D.stats != null) {
               for (Config.Stat s : D.stats.values()) {
                  if (s != null && s.rngItem != null && !s.rngItem.isEmpty() && SlayerType.info(s.rngItem) == null) {
                     s.rngItem = "";
                     s.rngGoal = -1L;
                     s.rngStored = -1L;
                     s.rngOdds = -1.0;
                  }
               }
            }
         }
      } catch (Exception var3) {
         net.skynet.common.JsonFile.broken(FILE, var3);
      }

      if (D.drops == null) {
         D.drops = new ArrayList<>();
      }

      if (D.fragments == null) {
         D.fragments = new ArrayList<>();
      }

      if (D.mfManual == null) {
         D.mfManual = new java.util.HashSet<>();
      }

      if (D.kills == null) {
         D.kills = new ArrayList<>();
      }

      if (D.stats == null) {
         D.stats = new HashMap<>();
      }

      // Kaputte/handbearbeitete Einträge (null) würden sonst überall NullPointerExceptions auslösen.
      D.stats.values().removeIf(java.util.Objects::isNull);
      D.drops.removeIf(java.util.Objects::isNull);
      D.fragments.removeIf(java.util.Objects::isNull);
      D.kills.removeIf(k -> k == null || k.slayer == null);

      for (List<Config.Drop> l : List.of(D.drops, D.fragments)) {
         for (Config.Drop d : l) {
            if (d.name == null) {
               d.name = "";
            }

            if (d.id == null) {
               d.id = "";
            }

            if (d.slayer == null) {
               d.slayer = "";
            }
         }
      }

      for (Config.Stat s : D.stats.values()) {
         if (s.maxed && !s.exact) {
            s.xp = -1L;
            s.estimated = 0L;
         }
      }

      if (D.learned == null) {
         D.learned = new HashMap<>();
      }

      if (D.looks == null) {
         D.looks = new HashMap<>();
      }

      if (D.common == null) {
         D.common = new HashMap<>();
      }

      if (D.failedCost == null) {
         D.failedCost = new HashMap<>();
      }

      if (D.mfSeen == null) {
         D.mfSeen = new HashMap<>();
      }

      if (D.cocoonCount == null) {
         D.cocoonCount = new HashMap<>();
      }

      if (D.cocoonSaved == null) {
         D.cocoonSaved = new HashMap<>();
      }

      if (D.dropAtKill == null) {
         D.dropAtKill = new HashMap<>();
      }

      if (D.dropAtGuess == null) {
         D.dropAtGuess = new java.util.HashSet<>();
      }

      if (D.minRankBy == null) {
         D.minRankBy = new HashMap<>();
      }

      if (D.contestId == null) {
         D.contestId = "";
      }

      if (D.contest == null) {
         D.contest = new ArrayList<>();
      }
      D.contest.removeIf(c -> c == null || c.uuid == null || !c.uuid.matches("[0-9a-f]{32}") || c.name == null || c.device == null || c.kills == null || c.kills.length != Contest.COUNTERS);

      if (D.costFactor == null) {
         D.costFactor = new HashMap<>();
      }

      if (D.spentTotal == null) {
         D.spentTotal = new HashMap<>();
      }

      for (List<Config.Drop> l : List.of(D.drops, D.fragments)) {
         for (Config.Drop d : l) {
            if (d != null && d.count < 1) {
               d.count = 1;
            }
         }
      }

      if (D.killCount == null) {
         D.killCount = new HashMap<>();

         for (Config.Kill k : D.kills) {
            if (!k.slayer.isEmpty()) {
               D.killCount.merge(k.slayer, 1, Integer::sum);
            }
         }
      }

      D.minRank = Math.max(1, Math.min(4, D.minRank));
      D.spinSec = Math.max(3, Math.min(15, D.spinSec));
      D.teaseChance = Math.max(0, Math.min(100, D.teaseChance));
      D.autoCloseSec = Math.max(0, Math.min(15, D.autoCloseSec));
      D.hudCorner = Math.max(0, Math.min(3, D.hudCorner));
      D.gambleMode = Math.max(0, Math.min(3, D.gambleMode));
      if (D.hudScale < 1 || D.hudScale > 4) {
         D.hudScale = 2;
      }

      while (D.kills.size() > 500) {
         D.kills.remove(0);
      }

      D.statsScale = Math.max(0.4F, Math.min(3.0F, D.statsScale == 0.0F ? 1.0F : D.statsScale));
      D.questScale = Math.max(0.4F, Math.min(3.0F, D.questScale == 0.0F ? 1.0F : D.questScale));

      for (Config.Drop d : D.drops) {
         SlayerType.DropInfo di = SlayerType.info(d.name);
         if (di != null && di.name().equalsIgnoreCase(d.name)) {
            d.rank = di.rank();
         }
      }
   }

   public static Config.Stat stat(SlayerType t) {
      return D.stats.computeIfAbsent(t.name(), k -> new Config.Stat());
   }

   // Performance: Die Datei ist bei langer Historie mehrere 100 KB groß und wurde pro Kill mehrmals im Render-Thread geschrieben (Ruckler).
   // Jetzt: save() merkt nur vor, flush() schreibt höchstens alle 3 s – kompakt serialisiert, Datei-IO im Hintergrund.
   private static final Gson COMPACT = new GsonBuilder().create();
   private static volatile boolean dirty = false;
   private static long lastWrite = 0L;

   public static void save() {
      dirty = true;
   }

   /** Aus dem Client-Tick (now = false) und beim Beenden (now = true) aufrufen. */
   public static void flush(boolean now) {
      long t = System.currentTimeMillis();
      if (!dirty || !now && t - lastWrite < 3000L) {
         return;
      }

      dirty = false;
      lastWrite = t;
      String json;
      try {
         json = COMPACT.toJson(D);
      } catch (Exception e) {
         return;
      }

      if (now) {
         // erst laufende Hintergrund-Schreibvorgänge abwarten, sonst könnte ein älterer Stand danach drüberschreiben
         IO.shutdown();
         try {
            IO.awaitTermination(3L, java.util.concurrent.TimeUnit.SECONDS);
         } catch (InterruptedException var4) {
         }

         write(json);
      } else {
         IO.execute(() -> write(json));
      }
   }

   private static final java.util.concurrent.ExecutorService IO = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
      Thread th = new Thread(r, "SkyNet-SlayerSave");
      th.setDaemon(true);
      return th;
   });

   private static void write(String json) {
      try {
         net.skynet.common.JsonFile.write(FILE, json);
      } catch (Exception var1) {
      }
   }

   public static final class Data {
      public Map<String, List<Config.Learned>> learned = new HashMap<>();
      public Map<String, Look> looks = new HashMap<>();
      public boolean statsPanel = true;
      public boolean statsAlways = false;
      public boolean bossBar = true;
      public boolean profitChart = true;
      public boolean hudDeco = true;
      /** Normale Drops (Rang 0) aus den [Sacks]-Meldungen: Slayer → Item → Menge. */
      public Map<String, Map<String, Long>> common = new HashMap<>();
      /** Kosten fehlgeschlagener Quests je Slayer. */
      public Map<String, Long> failedCost = new HashMap<>();
      /** Cocoon (The Primordial): Anzahl gecocooner Bosse und dadurch gesparte Quest-Kosten je Slayer. */
      public Map<String, Integer> cocoonCount = new HashMap<>();
      public Map<String, Long> cocoonSaved = new HashMap<>();
      /** Ausgaben je Slayer als laufende Summe (ab 5.0.58). */
      public Map<String, Long> spentTotal = new HashMap<>();
      /** Gelernter Rabatt auf Quest-Kosten je Slayer (erkannt / Listenpreis), z. B. 0.912 oder 0.5 bei Aatrox. */
      public Map<String, Double> costFactor = new HashMap<>();
      public Map<String, Config.Stat> stats = new HashMap<>();
      public Map<String, Integer> killCount = null;
      /** „SLAYER:minRank“ → Kill-Stand beim letzten Drop ab diesem Rang (für „Bosse seit …“ ohne 500er-Grenze). */
      public Map<String, Integer> dropAtKill = new HashMap<>();
      /** Schlüssel aus dropAtKill, deren Kill-Stand nur geschätzt ist (Drop älter als der Kill-Verlauf). */
      public java.util.Set<String> dropAtGuess = new java.util.HashSet<>();
      /** „SLAYER|item“ → RNG-Meter-XP-Ziel, gelesen im RNG-Meter-Menü. */
      public Map<String, Long> meterGoal = new HashMap<>();
      public boolean markOwnBoss = true;
      public boolean markOtherBosses = false;
      public boolean markMinibosses = true;
      public boolean beam = true;
      public boolean labels = true;
      public boolean minibossAlert = true;
      public boolean svenSolver = true;
   public boolean voidSolver = true;
      /** Blaze: Schild-Farbe, Dolche, Fire Pillar */
      public boolean blazeSolver = true;
      /** Blaze: Boss, Dämonen und Fire Pillar in der Welt markieren */
      public boolean blazeWorld = true;
      /** Blaze: eigener Ton je Schild-Farbe */
      public boolean blazeSounds = true;
      /** Blaze: „Strike using the …“ ausblenden */
      public boolean hideDaggerWarnings = true;
      /** Vampire: Steak, Holy Ice, Mania */
      public boolean vampireSolver = true;
   /** Special-Zealot-Tracker (End): Anzeige + Position/Größe + Lebenszeit-Zähler */
   public boolean zealotHud = true;
   public float zealotX = -1.0F;
   public float zealotY = -1.0F;
   public float zealotScale = 1.0F;
   public long zealotSince = 0L;
   public long zealotKills = 0L;
   public long zealotSpecials = 0L;
   public long zealotEyes = 0L;
   public long zealotBest = 0L;
      public boolean hud = true;
      public int hudCorner = 0;
      public int hudScale = 2;
      public float statsX = -1.0F;
      public float statsY = -1.0F;
      public float statsScale = 1.0F;
      public float questX = -1.0F;
      public float questY = -1.0F;
      public float questScale = 1.0F;
      public int statsW = 0;
      public int questW = 0;
      public boolean partySend = false;
      /** Weekly Slayer Contest: die eigenen Boss-Zähler der Woche melden (abschaltbar) */
      public boolean weeklyContest = true;
      /** Zufallsnummer dieser Config, siehe Contest.device() */
      public String contestId = "";
      public List<Config.ContestCount> contest = new ArrayList<>();
      public boolean partyRolls = true;
      public boolean miniSpin = true;
      public boolean miniAlways = false;
      public float miniX = -1.0F;
      public float miniY = -1.0F;
      public float miniScale = 1.0F;
      public boolean minibossTracer = true;
      public boolean xpTags = true;
      public int gambleMode = 0;
      public boolean hideIdle = true;
      public boolean spin = true;
      public boolean reveal = true;
      public boolean mystery = true;
      public boolean mysteryWin = false;
      public int minRank = 2;
   /** Spin-Schwelle je Slayer (SlayerType-Name → 1..4); fehlt = minRank */
   public Map<String, Integer> minRankBy = new HashMap<>();
      public boolean onlySlayerDrops = true;
      public boolean hideChatOnSpin = true;
      public int spinSec = 7;
      public int teaseChance = 30;
      public int autoCloseSec = 6;
      public List<Config.Drop> drops = new ArrayList<>();
      public List<Config.Kill> kills = new ArrayList<>();
      public List<Config.Drop> fragments = new ArrayList<>();
      public boolean fragmentAlert = true;
      public java.util.Set<String> mfManual = new java.util.HashSet<>();
      /** Magic Find aus den Drop-Zeilen im Chat, je Slayer gleitend gemittelt */
      public Map<String, Double> mfSeen = new HashMap<>();
   }

   public static final class Drop {
      public String name = "";
      public String id = "";
      public String slayer = "";
      public int rank;
      public double magicFind;
      public long at;
      public boolean manual;
      /** Brutto-Wert (Preis × Menge), beim Drop eingefroren. */
      public double value;
      /** Menge aus „2x …“ bzw. „… x2“ (alte Einträge: 1). */
      public int count = 1;

      public Drop() {
      }

      public Drop(String name, String id, String slayer, int rank, double mf) {
         this.name = name;
         this.id = id;
         this.slayer = slayer;
         this.rank = rank;
         this.magicFind = mf;
         this.at = System.currentTimeMillis();
      }
   }

   public static final class Kill {
      public String slayer = "";
      public int tier;
      public long ms;
      public long at;
      public long spawnMs;
      public long cost;
      public boolean free;

      public Kill() {
      }

      public Kill(String slayer, int tier, long ms) {
         this.slayer = slayer;
         this.tier = tier;
         this.ms = ms;
         this.at = System.currentTimeMillis();
      }
   }

   /** Weekly Slayer Contest: eigene Bosse einer Woche, je Account und Installation */
   public static final class ContestCount {
      /** Montag 00:00 UTC */
      public long start;
      public String uuid = "";
      public String name = "";
      public String device = "";
      /** Reihenfolge siehe Contest.TYPES */
      public int[] kills = new int[Contest.COUNTERS];
      /** Schon gemeldete Bosse, Zeit der letzten Meldung */
      public int sent;
      public long sentAt;
   }

   public static final class Learned {
      public String name = "";
      public int rank;

      public Learned() {
      }

      public Learned(String name, int rank) {
         this.name = name;
         this.rank = rank;
      }
   }

   public static final class Stat {
      public int level = -1;
      public long xp = -1L;
      public long toNext = -1L;
      public boolean maxed;
      public long at;
      public boolean exact;
      public long estimated;
      public long rngStored = -1L;
      public long rngGoal = -1L;
      public String rngItem = "";
      public double rngOdds = -1.0;
      public String lbRank = "";
   }

   /** Spin ab dieser Seltenheit für den Slayer (eigene Einstellung oder global). */
   public static int minRank(SlayerType t) {
      Integer v = t == null || D.minRankBy == null ? null : D.minRankBy.get(t.name());
      return v == null || v < 1 || v > 4 ? D.minRank : v;
   }
}
