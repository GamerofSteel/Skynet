package net.skynet.money;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.skynet.common.Theme;

/**
 * Alerts pro Money-Methode (nur solange die Methode läuft): großer Titel + Ton.
 * Auslöser = Text in einer System-Chatzeile (Spieler-/Party-Chat wird ignoriert) oder „idle“ (60 s nichts gesammelt).
 */
public final class MoneyAlerts {
   /** {Schlüssel, Anzeige, Chat-Text (klein), Titel} */
   static final String[][] CATALOG = {
      {"ability", "Ability ready", "is now available!", "Ability ready!"},
      {"idle", "Nothing collected 60s", "", "Nothing collected for 60s!"},
      {"pet", "Pet level up", "leveled up to level", "Pet level up!"},
      {"rare", "Rare drop", "rare drop!", "Rare drop!"},
      {"powder", "2x Powder", "2x powder started", "2x Powder started!"},
      {"goblin", "Golden Goblin", "golden goblin", "Golden Goblin!"},
      {"mineshaft", "Mineshaft", "glacite mineshaft", "Mineshaft found!"},
      {"invfull", "Inventory full", "inventory is full", "Inventory full!"}
   };
   private static String title;
   private static String sub;
   private static long until = 0L;
   private static long lastFire = 0L;
   private static boolean idleFired = false;

   private MoneyAlerts() {
   }

   static String[] entry(String key) {
      for (String[] c : CATALOG) {
         if (c[0].equals(key)) {
            return c;
         }
      }
      return null;
   }

   static void fire(String t, String s) {
      long now = System.currentTimeMillis();
      if (t.equals(title) && now - lastFire < 3000L) {
         return; // gleiche Meldung mehrfach in einer Nachricht
      }
      title = t;
      sub = s;
      until = now + 2500L;
      lastFire = now;
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 0.7F);
         mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.3F);
      }
   }

   public static void onChat(String raw) {
      MoneyConfig.Method m = Tracker.active();
      if (m == null || m.alerts.isEmpty() || raw == null) {
         return;
      }
      for (String line : raw.split("\n")) {
         String l = Theme.strip(line).replace(' ', ' ').trim();
         String low = l.toLowerCase(Locale.ROOT);
         int colon = low.indexOf(": ");
         for (String a : m.alerts) {
            String trig;
            String t;
            if (a.startsWith("text:")) {
               trig = a.substring(5).trim().toLowerCase(Locale.ROOT);
               t = a.substring(5).trim();
            } else {
               String[] c = entry(a);
               if (c == null || c[2].isEmpty()) {
                  continue;
               }
               trig = c[2];
               t = c[3];
            }
            int at = trig.isEmpty() ? -1 : low.indexOf(trig);
            // Spieler-/Party-Chat („Name: …“) nicht auslösen lassen
            if (at >= 0 && (colon < 0 || colon > at)) {
               fire(t, l.length() > 60 ? l.substring(0, 60) + "…" : l);
               return;
            }
         }
      }
   }

   public static void tick() {
      MoneyConfig.Method m = Tracker.active();
      if (m == null || !m.alerts.contains("idle") || Tracker.lastGain == 0L) {
         idleFired = false;
         return;
      }
      long since = System.currentTimeMillis() - Tracker.lastGain;
      if (since < 60_000L) {
         idleFired = false;
      } else if (!idleFired) {
         idleFired = true;
         fire("Nothing collected for 60s!", m.name);
      }
   }

   public static void render(GuiGraphicsExtractor g) {
      long left = until - System.currentTimeMillis();
      Minecraft mc = Minecraft.getInstance();
      if (left <= 0L || title == null || mc.player == null) {
         return;
      }
      Font f = mc.font;
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int a = (int)Math.min(255L, left / 2L);
      int col = Math.max(8, a) << 24 | 0xFFB627;
      float sc = 2.2F;
      g.pose().pushMatrix();
      g.pose().translate(sw / 2.0F, sh / 2.0F - 46.0F);
      g.pose().scale(sc, sc);
      g.text(f, title, -f.width(title) / 2, 0, col, true);
      g.pose().popMatrix();
      if (sub != null && !sub.isEmpty()) {
         g.text(f, sub, sw / 2 - f.width(sub) / 2, (int)(sh / 2.0F - 46.0F + 9 * sc + 4), Math.max(8, a) << 24 | 0xC8CCD8, true);
      }
   }
}
