package net.skynet.hollows;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Gamble {
   private static final Pattern START = Pattern.compile("^\\s+CRYSTAL NUCLEUS LOOT BUNDLE.*");
   private static final Pattern ITEM = Pattern.compile("^\\s{4}(.+?)(?: x([\\d,]+))?\\s*$");
   private static final Pattern END = Pattern.compile("^▬{20,}\\s*$");
   private static final List<String> IGNORED = List.of("Powder", "Experience", "Coins", "REWARDS", "Rewards");
   private static boolean parsing = false;
   private static long parseStart = 0L;
   private static final List<Object[]> LOOT = new ArrayList<>();
   // Spoiler-Schutz: Loot-Nachricht, RNG-Meter und Rare Drops bleiben versteckt, bis die Walze steht.
   private static final Pattern SPOIL = Pattern.compile("(?i).*(rng meter|crystal nucleus|loot bundle).*");
   private static final Pattern SPOIL_AFTER = Pattern.compile("(?i).*(rare drop|divan's alloy|jade dye|quick claw|flawless .* gemstone|rng meter|pickonimbus).*");
   private static final List<Component> HELD = new ArrayList<>();
   private static long holdUntil = 0L;
   private static boolean spinning = false;

   /** Walze läuft oder Loot-Zeilen werden noch zurückgehalten. */
   public static boolean busy() {
      return spinning || System.currentTimeMillis() < holdUntil;
   }
   private static boolean replaying = false;
   private static long spinAt = 0L;

   private Gamble() {
   }


   /** ALLOW_GAME: parses the loot and hides every spoiler line until the reel has landed. */
   public static boolean allow(Component msg) {
      if (replaying || !Config.D.spin) {
         return true;
      }
      String raw = net.skynet.common.Theme.strip(msg.getString());
      boolean hide = false;
      for (String line : raw.split("\n")) {
         boolean wasParsing = parsing;
         try {
            handle(line);
         } catch (Throwable t) {
            spinning = false; // Walze kam nicht: Zeilen nach dem Timeout freigeben
         }
         if (parsing || wasParsing) {
            hide = true;
         }
      }
      long now = System.currentTimeMillis();
      if (!hide && (Hollows.inHollows || parsing) && SPOIL.matcher(raw).matches()) {
         hide = true;
         holdUntil = Math.max(holdUntil, now + 3000L);
      }
      if (!hide && (spinning || now < holdUntil) && SPOIL_AFTER.matcher(raw).matches()) {
         hide = true;
      }
      if (hide) {
         HELD.add(msg);
      }
      return !hide;
   }

   /** Called when the reel screen closes: the hidden chat lines come back. */
   public static void reveal() {
      spinning = false;
      holdUntil = System.currentTimeMillis() + 400L;
      release();
   }

   private static void release() {
      if (HELD.isEmpty()) {
         return;
      }
      List<Component> l = new ArrayList<>(HELD);
      HELD.clear();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return;
      }
      replaying = true;
      try {
         for (Component c : l) {
            mc.player.sendSystemMessage(c);
         }
      } finally {
         replaying = false;
      }
   }

   public static void onChat(String raw) {
      if (Config.D.spin) {
         for (String line : net.skynet.common.Theme.strip(raw).split("\n")) {
            handle(line);
         }
      }
   }

   private static void handle(String line) {
      if (START.matcher(line).matches()) {
         parsing = true;
         parseStart = System.currentTimeMillis();
         LOOT.clear();
      } else if (parsing) {
         if (END.matcher(line.trim()).matches()) {
            finish();
         } else {
            Matcher m = ITEM.matcher(line);
            if (m.matches()) {
               String name = m.group(1).trim();

               for (String w : IGNORED) {
                  if (name.contains(w)) {
                     return;
                  }
               }

               String id = SkyItems.idOf(name);
               if (id != null) {
                  int amount = 1;
                  if (m.group(2) != null) {
                     try {
                        amount = Integer.parseInt(m.group(2).replace(",", ""));
                     } catch (NumberFormatException var6) {
                     }
                  }

                  LOOT.add(new Object[]{id, amount});
               }
            }
         }
      }
   }

   public static void tick() {
      if (parsing && System.currentTimeMillis() - parseStart > 2000L) {
         finish();
      }
      long now = System.currentTimeMillis();
      if (spinning && now - spinAt > 90000L) {
         reveal();
      }
      if (!spinning && !parsing && now >= holdUntil) {
         release();
      }
   }

   private static void finish() {
      parsing = false;
      spinning = true;
      spinAt = System.currentTimeMillis();
      List<Object[]> loot = new ArrayList<>(LOOT);
      LOOT.clear();
      loot.removeIf(o -> NucleusLoot.GUARANTEED.contains(o[0]));
      if (Config.D.gambleMode == 0) {
         SkyItems.loadPrices()
            .completeOnTimeout(null, 3L, TimeUnit.SECONDS)
            .thenRun(() -> Minecraft.getInstance().execute(() -> open(pick(loot), loot.size())));
      } else {
         open(pick(loot), loot.size());
      }
   }

   static String pick(List<Object[]> loot) {
      if (loot.isEmpty()) {
         return null;
      }

      if (Config.D.gambleMode == 0) {
         String best = null;
         double bv = -1.0;

         for (Object[] o : loot) {
            double v = SkyItems.price((String)o[0]) * ((Integer)o[1]).intValue();
            if (v > bv) {
               bv = v;
               best = (String)o[0];
            }
         }

         if (best != null && bv > 0.0) {
            return best;
         }
      }

      String best = null;

      for (Object[] o : loot) {
         if (best == null || NucleusLoot.weightOf((String)o[0]) < NucleusLoot.weightOf(best)) {
            best = (String)o[0];
         }
      }

      return best;
   }

   private static void open(String winner, int n) {
      String w = winner != null ? winner : NucleusLoot.roll(NucleusLoot.POOL, NucleusLoot.TOTAL, ThreadLocalRandom.current());
      if (winner == null) {
         HollowsClient.msg(
            Theme.tr("§7Kein Loot im Chat erkannt – das Band landet auf einem zufälligen Item.", "§7No loot read from chat – the reel lands on a random item.")
         );
      }

      Minecraft.getInstance().gui.setScreen(new NucleusSpin(w));
   }

   public static void simulate() {
      net.skynet.common.Clip.test(null);
      ThreadLocalRandom r = ThreadLocalRandom.current();
      List<String> lines = new ArrayList<>();
      lines.add("                         CRYSTAL NUCLEUS LOOT BUNDLE");
      lines.add("    REWARDS");
      lines.add("    Mithril Powder x1,500");

      for (String g : new String[]{"Ruby", "Amethyst", "Jade", "Amber", "Sapphire", "Topaz"}) {
         lines.add("    Fine " + g + " Gemstone");
      }

      int rolls = 14 + r.nextInt(7);

      for (int i = 0; i < rolls; i++) {
         String id = NucleusLoot.roll(NucleusLoot.POOL, NucleusLoot.TOTAL, r);
         lines.add("    " + SkyItems.nameOf(id) + (r.nextInt(3) == 0 ? " x" + (2 + r.nextInt(20)) : ""));
      }

      lines.add("▬".repeat(64));
      HollowsClient.msg(
         Theme.tr(
            "§7Simuliere eine Crystal-Nucleus-Loot-Nachricht (nur auf deinem Bildschirm).",
            "§7Simulating a Crystal Nucleus loot message (only on your screen)."
         )
      );

      for (String l : lines) {
         handle(l);
      }
   }

   static String lower(String s) {
      return s.toLowerCase(Locale.ROOT);
   }
}
