package net.skynet.experiments;

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/**
 * Mitschrift der letzten Experiment-Fenster in config/skynet-experiments-log.txt (je Spiel das letzte): was der Server in
 * welchem Slot gezeigt hat und was der Solver daraus gemacht hat. Damit lässt sich prüfen, ob Hypixel etwas geändert hat.
 * Nur die Slots der Kiste, nichts aus dem eigenen Inventar.
 */
final class ExpLog {
   private static final int MAX = 100_000;
   private static final Map<String, String> DONE = new LinkedHashMap<>();
   private static final Set<String> OTHER = new HashSet<>();
   private static final ItemStack[] LAST = new ItemStack[54];
   private static final String[] TEXT = new String[54];
   private static StringBuilder cur;
   private static String kind = "";
   private static long t0;

   private ExpLog() {
   }

   static void open(String k, String title) {
      kind = k;
      t0 = System.currentTimeMillis();
      cur = new StringBuilder("== ").append(title).append(new SimpleDateFormat("  dd.MM. HH:mm:ss").format(new Date(t0))).append('\n');
      Arrays.fill(LAST, null);
      Arrays.fill(TEXT, "");
   }

   /** Nur, was sich seit dem letzten Mal geändert hat. */
   static void slots(ItemStack[] now) {
      if (cur == null) {
         return;
      }
      for (int i = 0; i < LAST.length; i++) {
         ItemStack st = now[i];
         if (st == LAST[i]) {
            continue;
         }
         LAST[i] = st;
         String t = st.isEmpty() ? "-" : Experiments.id(st) + " x" + st.getCount() + (st.hasFoil() ? " *" : "") + "  " + Experiments.name(st);
         if (!t.equals(TEXT[i])) {
            TEXT[i] = t;
            line(String.format(Locale.ROOT, "%2d %s", i, t));
         }
      }
   }

   static void note(String s) {
      line("   > " + s);
   }

   private static void line(String s) {
      if (cur != null && cur.length() < MAX) {
         cur.append(String.format(Locale.ROOT, "%8.3f  ", (System.currentTimeMillis() - t0) / 1000.0)).append(s).append('\n');
      }
   }

   /** Fenster am Tisch, die kein Spiel sind, einmal ins Spiel-Log. Steht dort doch eins, hat Hypixel den Titel geändert. */
   static void other(String title) {
      if (OTHER.size() < 20 && OTHER.add(title)) {
         LoggerFactory.getLogger("SkyNet").info("[SkyNet] experiment window without solver: {}", title);
      }
   }

   static void close() {
      if (cur == null) {
         return;
      }
      DONE.remove(kind);
      DONE.put(kind, cur.toString());
      cur = null;
      Arrays.fill(LAST, null);
      Path p = FabricLoader.getInstance().getConfigDir().resolve("skynet-experiments-log.txt");
      String v = FabricLoader.getInstance().getModContainer("skynet").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
      String all = "SkyNet " + v + ", last experiments (time in s, slot, item, * = glowing)\n\n" + String.join("\n", DONE.values());
      CompletableFuture.runAsync(() -> {
         try {
            Files.writeString(p, all);
         } catch (Exception e) {
            LoggerFactory.getLogger("SkyNet").warn("[SkyNet] could not write {}: {}", p.getFileName(), e.toString());
         }
      });
   }
}