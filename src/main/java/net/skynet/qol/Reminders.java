package net.skynet.qol;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.skynet.Alerts;
import net.skynet.Fmt;
import net.skynet.common.World;

/** Erinnerungen: Forge fertig (auch auf anderen Inseln und nach einem Neustart), Booster Cookie und God Potion laufen ab. */
public final class Reminders {
   /** Tab-Liste, Block "Forges:": "1) Refined Diamond: 5h 20m", "2) Drill Motor: Ready!", "3) EMPTY" */
   static final Pattern SLOT = Pattern.compile("^(\\d)\\) (.+?): (Ready!|(?:\\d+[dhms] ?)+)$");
   static final Pattern FREE = Pattern.compile("^(\\d)\\) (?:EMPTY|LOCKED)$");
   static final Pattern DUR = Pattern.compile("(\\d+) ?(d|h|m|s)");
   private static final Pattern POTION = Pattern.compile("^God Potion (?:expires in (.+)|has expired!)$");
   private static final Pattern COOKIE = Pattern.compile("^Booster Cookie expires in (.+)$");
   private static final long DAY = 86_400_000L;
   private static int ticks;
   private static long potionAt;

   /** gespeichert in skynet-qol.json */
   public static final class Job {
      public String item = "";
      public long end;
      public boolean told;
   }

   private Reminders() {
   }

   /** Dauer in Millisekunden, -1 = keine erkannt */
   static long millis(String s) {
      Matcher m = DUR.matcher(s.replaceAll("(?i) ?days?", "d").replaceAll("(?i) ?hours?", "h").replaceAll("(?i) ?minutes?", "m").replaceAll("(?i) ?seconds?", "s"));
      long t = 0;
      boolean any = false;
      while (m.find()) {
         any = true;
         t += Long.parseLong(m.group(1)) * switch (m.group(2)) {
            case "d" -> DAY;
            case "h" -> 3_600_000L;
            case "m" -> 60_000L;
            default -> 1000L;
         };
      }
      return any ? t : -1L;
   }

   /** Tab-Liste lesen; true = etwas hat sich geaendert */
   static boolean read(List<String> tab, Map<String, Job> jobs, long now) {
      int i = tab.indexOf("Forges:");
      if (i < 0) {
         return false;
      }
      boolean ch = false;
      for (int k = i + 1; k < tab.size() && k <= i + 9; k++) {
         String l = tab.get(k).trim();
         if (l.equals("Info")) {
            continue;
         }
         Matcher f = FREE.matcher(l);
         if (f.matches()) {
            ch |= jobs.remove(f.group(1)) != null;
            continue;
         }
         Matcher m = SLOT.matcher(l);
         if (!m.matches()) {
            break;
         }
         boolean ready = m.group(3).equals("Ready!");
         long left = ready ? 0L : millis(m.group(3));
         Job j = jobs.get(m.group(1));
         // Anzeige ist auf Minuten gerundet: nur bei echter Abweichung neu setzen
         if (j == null || !j.item.equals(m.group(2)) || !ready && Math.abs(j.end - now - left) > 90_000L || ready && j.end > now) {
            boolean told = ready && j != null && j.told && j.item.equals(m.group(2));
            j = new Job();
            j.item = m.group(2);
            j.end = now + left;
            j.told = told;
            jobs.put(m.group(1), j);
            ch = true;
         }
      }
      return ch;
   }

   /** Faellige Teile, jedes genau einmal */
   static List<String> due(Map<String, Job> jobs, long now) {
      List<String> l = new ArrayList<>();
      for (Iterator<Job> it = jobs.values().iterator(); it.hasNext(); ) {
         Job j = it.next();
         if (!j.told && now >= j.end) {
            j.told = true;
            l.add(j.item);
         } else if (j.told && now - j.end > 7 * DAY) {
            it.remove();
         }
      }
      return l;
   }

   /** Restzeit des Cookies aus der Fusszeile, -1 = unbekannt, 0 = nicht aktiv */
   static long cookie(List<String> tab) {
      int i = tab.indexOf("Cookie Buff");
      return i < 0 || i + 1 >= tab.size() ? -1L : tab.get(i + 1).startsWith("Not") ? 0L : millis(tab.get(i + 1));
   }

   static void tick(Minecraft mc) {
      if (mc.player == null || ++ticks % 40 != 0 || !Gui.inSkyBlock()) {
         return;
      }
      QolConfig.Data d = QolConfig.D;
      long now = System.currentTimeMillis();
      if (d.forgeReminder) {
         if (d.forgeJobs == null) {
            d.forgeJobs = new HashMap<>();
         }
         boolean ch = read(World.tab(), d.forgeJobs, now);
         List<String> due = due(d.forgeJobs, now);
         if (!due.isEmpty()) {
            Alerts.show(due.size() == 1 ? Fmt.tr("Forge fertig: ", "Forge done: ") + due.get(0) : due.size() + Fmt.tr(" Forge-Slots fertig", " forge slots done"),
               due.size() == 1 ? Fmt.tr("Abholen in den Dwarven Mines", "Collect it in the Dwarven Mines") : String.join(", ", due));
         }
         if (ch || !due.isEmpty()) {
            QolConfig.save();
         }
      }
      if (d.buffReminder && now - d.cookieTold > DAY / 2) {
         long left = cookie(World.tab());
         if (left > 0 && left < DAY) {
            d.cookieTold = now;
            QolConfig.save();
            Alerts.show(Fmt.tr("Booster Cookie läuft bald ab", "Booster Cookie runs out soon"), Fmt.tr("Noch ", "Left: ") + Fmt.dur(left));
         }
      }
   }

   static void onChat(String s) {
      if (!QolConfig.D.buffReminder) {
         return;
      }
      long now = System.currentTimeMillis();
      Matcher p = POTION.matcher(s);
      if (p.matches()) {
         if (p.group(1) == null) {
            Alerts.show(Fmt.tr("God Potion abgelaufen", "God Potion has expired"), "");
         } else if (now - potionAt > 240_000L) { // Hypixel zaehlt die letzten Sekunden einzeln herunter
            potionAt = now;
            Alerts.show(Fmt.tr("God Potion läuft ab", "God Potion is running out"), p.group(1));
         }
         return;
      }
      Matcher c = COOKIE.matcher(s);
      if (c.matches() && now - QolConfig.D.cookieTold > 600_000L) {
         QolConfig.D.cookieTold = now;
         QolConfig.save();
         Alerts.show(Fmt.tr("Booster Cookie läuft ab", "Booster Cookie is running out"), c.group(1));
      }
   }
}
