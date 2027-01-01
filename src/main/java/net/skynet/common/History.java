package net.skynet.common;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Verlauf aller Sessions (config/skynet/history.json). Liest alle paar Sekunden die Zähler der Module und schreibt sie fort;
 * ein neuer Eintrag beginnt nach einem Reset, nach {@link #GAP} ohne Aktivität oder mit einer anderen Money-Methode.
 */
public final class History {
   /** so lange ohne aktive Zeit → die nächste Aktivität ist eine neue Session */
   static final long GAP = 45 * 60_000L;
   /** kürzere Sessions verschwinden, sobald sie vorbei sind */
   static final long MIN = 3 * 60_000L;
   private static final int CAP = 3000, POINTS = 40;

   /** Stand eines Zählers: aktive Zeit, Coins, Stückzahl */
   public record Now(String name, long ms, double coins, double count) {
   }

   public static final class Entry {
      public String id = "";
      /** Money: Name der Methode, sonst leer */
      public String name = "";
      public long from, to, ms;
      public double coins, count;
      /** Verlauf: abwechselnd Minuten und Wert */
      public List<Float> curve = new ArrayList<>();
      transient long baseMs;
      transient double baseCoins, baseCount;
      transient long rawMs;

      public double value() {
         return byCount(this.id) ? this.count : this.coins;
      }

      public double perHour() {
         return this.ms < 60_000L ? 0.0 : this.value() * 3_600_000.0 / this.ms;
      }
   }

   /** Einheit je Session; bei manchen zählt die Stückzahl mehr als die Coins */
   private static final Map<String, String> UNIT = Map.of("zealot", "kills", "diana", "burrows", "fishing", "creatures", "slayer", "bosses");

   private static final Map<String, Supplier<Now>> SRC = new LinkedHashMap<>();
   private static final Map<String, Entry> LIVE = new HashMap<>();
   static final List<Entry> ALL = new ArrayList<>();
   private static final Gson GSON = new Gson();
   static Path file;
   private static boolean loaded = false, dirty = false;
   private static long lastPoll = 0L, lastSave = 0L;

   private History() {
   }

   public static boolean byCount(String id) {
      return id.equals("zealot") || id.equals("diana") || id.equals("fishing");
   }

   public static String unit(String id) {
      return byCount(id) ? UNIT.get(id) : "coins";
   }

   private static void init() {
      item("mining", () -> net.skynet.mining.Mining.SESSION);
      item("farming", () -> net.skynet.farming.Farming.SESSION);
      item("foraging", () -> net.skynet.foraging.Foraging.SESSION);
      item("hunting", () -> net.skynet.hunting.Hunt.SESSION);
      SRC.put("fishing", net.skynet.fishing.Fishing::history);
      SRC.put("slayer", () -> new Now("", net.skynet.slayer.Session.activeMs(), net.skynet.slayer.Session.profit(), net.skynet.slayer.Session.kills()));
      SRC.put("zealot", net.skynet.slayer.ZealotTracker::history);
      SRC.put("diana", () -> new Now("", net.skynet.diana.Stats.active(), net.skynet.diana.Stats.sCoins, net.skynet.diana.Stats.sBurrows));
      SRC.put("money", () -> {
         var m = net.skynet.money.Tracker.active();
         return m == null ? null : new Now(m.name, net.skynet.money.Tracker.activeTime(), net.skynet.money.Tracker.sessionCoins(), net.skynet.money.Tracker.sessionItems());
      });
      net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
         poll();
         save();
      });
   }

   private static void item(String id, Supplier<ItemSession> s) {
      SRC.put(id, () -> new Now("", s.get().activeMs, s.get().coins(), s.get().items()));
   }

   public static synchronized void load() {
      if (loaded) {
         return;
      }
      loaded = true;
      if (file == null) {
         file = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("history.json");
      }
      try {
         if (Files.exists(file)) {
            List<Entry> l = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<List<Entry>>() { }.getType());
            for (Entry e : l == null ? List.<Entry>of() : l) {
               if (e != null && e.id != null && e.ms >= MIN) {
                  e.name = e.name == null ? "" : e.name;
                  e.curve = e.curve == null ? new ArrayList<>() : e.curve;
                  ALL.add(e);
               }
            }
         }
      } catch (Exception e) {
         JsonFile.broken(file, e);
      }
   }

   public static synchronized void save() {
      lastSave = System.currentTimeMillis();
      if (!dirty) {
         return;
      }
      dirty = false;
      while (ALL.size() > CAP) {
         ALL.remove(0);
      }
      try {
         JsonFile.later(file, GSON.toJson(ALL));
      } catch (Exception e) {
         dirty = true;
      }
   }

   private static java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> open = null;

   /** Nach dem Chat öffnen: der schließt sich erst nach dem Befehl */
   public static void show() {
      open = () -> new HistoryScreen(null);
   }

   public static void showWrapped() {
      open = net.skynet.slayer.SlayerClient::wrapped;
   }

   public static void showTrophies() {
      open = net.skynet.slayer.SlayerClient::trophies;
   }

   static void tick() {
      if (open != null) {
         net.minecraft.client.Minecraft.getInstance().gui.setScreen(open.get());
         open = null;
      }
      long now = System.currentTimeMillis();
      if (now - lastPoll < 5000L) {
         return;
      }
      lastPoll = now;
      if (SRC.isEmpty()) {
         load();
         init();
      }
      poll();
      if (now - lastSave > 60_000L) {
         save();
      }
   }

   private static void poll() {
      SRC.forEach((id, s) -> {
         try {
            step(id, s.get(), System.currentTimeMillis());
         } catch (Exception | LinkageError ignored) {
            // Modul abgeschaltet
         }
      });
   }

   /** Ein Messwert. n == null: Zähler läuft gerade nicht. */
   static synchronized void step(String id, Now n, long now) {
      Entry e = LIVE.get(id);
      if (n == null) {
         close(id);
         return;
      }
      if (e != null && (n.ms() < e.rawMs || !n.name().equals(e.name))) {
         close(id); // zurückgesetzt oder andere Methode
         e = null;
      }
      if (e == null) {
         if (n.ms() <= 0L) {
            return;
         }
         e = new Entry();
         e.id = id;
         e.name = n.name();
         e.from = now - Math.min(n.ms(), 60_000L);
         LIVE.put(id, e);
         ALL.add(e);
      } else if (n.ms() > e.rawMs && now - e.to > GAP) {
         Entry o = e;
         close(id);
         e = new Entry();
         e.id = id;
         e.name = n.name();
         e.from = now;
         e.baseMs = o.rawMs;
         e.baseCoins = o.baseCoins + o.coins;
         e.baseCount = o.baseCount + o.count;
         LIVE.put(id, e);
         ALL.add(e);
      } else if (n.ms() == e.rawMs) {
         return; // steht still
      }
      e.rawMs = n.ms();
      e.ms = n.ms() - e.baseMs;
      e.coins = n.coins() - e.baseCoins;
      e.count = n.count() - e.baseCount;
      e.to = now;
      point(e);
      dirty |= e.ms >= MIN;
   }

   private static void point(Entry e) {
      List<Float> c = e.curve;
      float min = e.ms / 60_000.0F, v = (float)e.value();
      int n = c.size();
      // Abstand der Punkte wächst mit der Session, damit immer höchstens POINTS stehen bleiben
      if (n >= 4 && min - c.get(n - 4) < min / POINTS) {
         c.set(n - 2, min);
         c.set(n - 1, v);
         return;
      }
      c.add(min);
      c.add(v);
      if (c.size() > POINTS * 4) {
         List<Float> half = new ArrayList<>();
         for (int i = 0; i < c.size(); i += 2) {
            if (i / 2 % 2 == 0 || i == c.size() - 2) {
               half.add(c.get(i));
               half.add(c.get(i + 1));
            }
         }
         e.curve = half;
      }
   }

   private static void close(String id) {
      Entry e = LIVE.remove(id);
      if (e != null && e.ms < MIN) {
         ALL.remove(e);
      }
   }

   public static synchronized void remove(Entry e) {
      ALL.remove(e);
      LIVE.values().remove(e);
      dirty = true;
   }

   /** Fertige und laufende Sessions ab MIN, neueste zuerst */
   public static synchronized List<Entry> list(String id, long since) {
      load();
      List<Entry> l = new ArrayList<>();
      for (Entry e : ALL) {
         if (e.ms >= MIN && e.to >= since && (id == null || id.equals(e.id))) {
            l.add(e);
         }
      }
      l.sort((a, b) -> Long.compare(b.to, a.to));
      return l;
   }

   public static synchronized boolean live(Entry e) {
      return LIVE.containsValue(e);
   }

   /** Schnitt je Stunde über alle anderen Sessions derselben Art, nach Zeit gewichtet; NaN, wenn es noch keine gibt */
   public static synchronized double average(Entry e) {
      load();
      double v = 0.0;
      long ms = 0L;
      for (Entry o : ALL) {
         if (o != e && o.ms >= MIN && o.id.equals(e.id) && o.name.equals(e.name)) {
            v += o.value();
            ms += o.ms;
         }
      }
      return ms < 10 * 60_000L || v <= 0.0 ? Double.NaN : v * 3_600_000.0 / ms;
   }

   /** Laufende Session gegen den eigenen Schnitt, in Prozent; NaN = noch kein Vergleich */
   public static synchronized double pace(String id) {
      Entry e = LIVE.get(id);
      if (e == null || e.ms < 5 * 60_000L) {
         return Double.NaN;
      }
      double a = average(e);
      return Double.isNaN(a) ? Double.NaN : (e.perHour() / a - 1.0) * 100.0;
   }
}
