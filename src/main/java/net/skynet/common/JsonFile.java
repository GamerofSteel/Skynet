package net.skynet.common;

import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.slf4j.LoggerFactory;

/**
 * Sicheres Speichern der Config-Dateien, ohne das Bild anzuhalten.
 * soon(): vormerken, höchstens alle 3 s wird der Inhalt im Client-Thread erzeugt und im Hintergrund geschrieben.
 * later(): fertigen Inhalt im Hintergrund schreiben, je Datei zählt nur der letzte Stand.
 * write(): sofort schreiben. Immer erst in .tmp, dann atomar ersetzen – ein Absturz kann die Datei nicht zerstören.
 * close(): beim Beenden alles Offene schreiben, danach schreibt jeder Aufruf sofort.
 * broken(): unlesbare Datei als .broken-<Zeit> sichern, bevor sie mit Standardwerten überschrieben würde (sonst wäre z. B. der Drop-Verlauf weg).
 */
public final class JsonFile {
   private static final long EVERY = 3000L;
   private static final int TRIES = 5;
   private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "SkyNet-Save");
      t.setDaemon(true);
      return t;
   });
   /** Wartende Stände und Dateien, an denen gerade gearbeitet wird; beides nur unter synchronized (QUEUE). */
   private static final Map<Path, String> QUEUE = new HashMap<>();
   private static final Set<Path> BUSY = new HashSet<>();
   private static final Map<Path, Supplier<String>> SOON = new ConcurrentHashMap<>();
   private static final Map<Path, Long> LAST = new ConcurrentHashMap<>();
   private static volatile boolean closing = false;

   static {
      try {
         Runtime.getRuntime().addShutdownHook(new Thread(JsonFile::close, "SkyNet-SaveExit"));
      } catch (IllegalStateException e) {
         closing = true; // Spiel endet schon: ab hier wird sofort geschrieben
      }
   }

   private JsonFile() {
   }

   public static synchronized void write(Path file, String json) throws Exception {
      synchronized (QUEUE) {
         QUEUE.remove(file); // ein älterer wartender Stand darf diesen nicht überschreiben
      }
      put(file, json);
   }

   private static void put(Path file, String json) throws Exception {
      Files.createDirectories(file.getParent());
      Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
      Files.writeString(tmp, json, StandardCharsets.UTF_8);

      try {
         Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException e) {
         Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   public static void soon(Path file, Supplier<String> json) {
      SOON.put(file, json);
      if (closing) {
         now(file);
      }
   }

   /** Vorgemerktes dieser Datei nicht erst beim nächsten Takt schreiben, z. B. nach einem seltenen Drop. */
   public static void now(Path file) {
      Supplier<String> s = SOON.remove(file);
      if (s == null) {
         return;
      }
      LAST.put(file, System.currentTimeMillis());
      String json;
      try {
         json = s.get();
      } catch (RuntimeException e) {
         SOON.putIfAbsent(file, s); // Daten wurden gerade geändert: beim nächsten Takt noch einmal
         return;
      }
      later(file, json);
   }

   /** Jeden Client-Tick. */
   public static void tick() {
      if (SOON.isEmpty()) {
         return;
      }
      long t = System.currentTimeMillis();
      for (Path p : new ArrayList<>(SOON.keySet())) {
         if (t - LAST.getOrDefault(p, 0L) >= EVERY) {
            now(p);
         }
      }
   }

   public static void later(Path file, String json) {
      synchronized (QUEUE) {
         QUEUE.put(file, json);
         if (!closing && !BUSY.add(file)) {
            return; // der laufende Auftrag nimmt den neuen Stand mit
         }
      }
      io(() -> drain(file, closing ? 20L : 60L));
   }

   private static void drain(Path file, long wait) {
      int fail = 0;
      while (true) {
         String s;
         synchronized (QUEUE) {
            s = QUEUE.get(file);
            if (s == null || fail >= TRIES) {
               BUSY.remove(file); // nach Dauerfehler bleibt der Stand liegen: nächstes Speichern oder close()
               return;
            }
         }
         if (put1(file, s, fail == TRIES - 1)) {
            fail = 0;
         } else {
            fail++;
            try {
               Thread.sleep(wait << fail); // z. B. hält ein Virenscanner die Datei kurz fest
            } catch (InterruptedException e) {
               fail = TRIES;
            }
         }
      }
   }

   private static synchronized boolean put1(Path file, String json, boolean log) {
      synchronized (QUEUE) {
         if (QUEUE.get(file) != json) {
            return true; // überholt
         }
      }
      try {
         put(file, json);
      } catch (Exception e) {
         if (log) {
            LoggerFactory.getLogger("SkyNet").warn("Could not save {}", file.getFileName(), e);
         }
         return false;
      }
      synchronized (QUEUE) {
         if (QUEUE.get(file) == json) {
            QUEUE.remove(file);
         }
      }
      return true;
   }

   public static void close() {
      closing = true;
      for (Path p : new ArrayList<>(SOON.keySet())) {
         for (int i = 0; i < 3 && SOON.containsKey(p); i++) {
            now(p);
         }
      }
      List<Path> open;
      synchronized (QUEUE) {
         open = new ArrayList<>(QUEUE.keySet());
      }
      for (Path p : open) {
         drain(p, 20L);
      }
      IO.shutdown();
      try {
         IO.awaitTermination(3L, TimeUnit.SECONDS);
      } catch (InterruptedException e) {
         // Spiel endet
      }
   }

   /** Zeilen im Hintergrund an ein Protokoll hängen; über max Bytes wird es zu <Name>.old.txt (keep) oder neu begonnen. */
   public static void append(Path file, String text, long max, boolean keep) {
      io(() -> {
         try {
            Files.createDirectories(file.getParent());
            if (Files.exists(file) && Files.size(file) > max) {
               if (keep) {
                  Files.move(file, file.resolveSibling(file.getFileName().toString().replace(".txt", ".old.txt")), StandardCopyOption.REPLACE_EXISTING);
               } else {
                  Files.delete(file);
               }
            }
            Files.writeString(file, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
         } catch (Exception e) {
            // Protokolle sind verzichtbar
         }
      });
   }

   /** Andere kleine Datei-Arbeit im selben Hintergrund-Thread; beim Beenden sofort. */
   public static void io(Runnable r) {
      if (!closing) {
         try {
            IO.execute(r);
            return;
         } catch (RejectedExecutionException e) {
            // endet gerade
         }
      }
      r.run();
   }

   public static void broken(Path file, Throwable t) {
      try {
         if (Files.exists(file) && Files.size(file) > 0L) {
            Path b = file.resolveSibling(file.getFileName() + ".broken-" + System.currentTimeMillis());
            Files.copy(file, b, StandardCopyOption.REPLACE_EXISTING);
            LoggerFactory.getLogger("SkyNet").warn("{} unreadable, backup saved as {}", file.getFileName(), b.getFileName(), t);
         }
      } catch (Exception e) {
      }
   }
}
