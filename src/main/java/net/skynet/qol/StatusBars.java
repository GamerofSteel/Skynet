package net.skynet.qol;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.skynet.gui.Theme;

/**
 * Kristall-Leisten für Leben, Mana (mit Overflow) und Defense statt Herzen/Hunger. Die Werte kommen aus der Aktionsleiste;
 * dort werden sie danach entfernt, der Rest (Skill-XP, Ability-Meldungen, Rift-Zeit …) bleibt stehen.
 * Ohne frische Werte (> 3 s) zeigt Minecraft wieder die normalen Herzen.
 */
public final class StatusBars {
   static final Pattern HP = Pattern.compile("(?:§([0-9a-fA-F]))?([\\d,]+)/([\\d,]+)❤");
   static final Pattern DEF = Pattern.compile("(?:§a)?([\\d,]+)(?:§.)*❈ Defense");
   static final Pattern MANA = Pattern.compile("(?:§b)?([\\d,]+)/([\\d,]+)✎(?: Mana)?");
   static final Pattern OVERFLOW = Pattern.compile("(?:§3)?([\\d,]+)ʬ");

   /** Letzte Werte. */
   static final class Stats {
      int hp = -1;
      int maxHp = -1;
      boolean absorb = false;
      int def = -1;
      int mana = -1;
      int maxMana = -1;
      int overflow = 0;
      String rest = "";
   }

   static Stats last = new Stats();
   static long lastAt = 0L;
   private static float shownHp = -1.0F;
   private static float shownMana = -1.0F;
   private static long lastFrame = 0L;

   private StatusBars() {
   }

   static int num(String s) {
      try {
         return Integer.parseInt(s.replace(",", ""));
      } catch (NumberFormatException e) {
         return -1;
      }
   }

   /** Zerlegt eine Aktionsleiste (mit §-Codes). */
   static Stats parse(String raw) {
      Stats s = new Stats();
      String rest = raw;
      Matcher m = HP.matcher(raw);
      if (m.find()) {
         s.hp = num(m.group(2));
         s.maxHp = num(m.group(3));
         s.absorb = m.group(1) != null && m.group(1).equalsIgnoreCase("6");
         rest = rest.replace(m.group(0), "");
      }
      m = DEF.matcher(raw);
      if (m.find()) {
         s.def = num(m.group(1));
         rest = rest.replace(m.group(0), "");
      }
      m = MANA.matcher(raw);
      if (m.find()) {
         s.mana = num(m.group(1));
         s.maxMana = num(m.group(2));
         rest = rest.replace(m.group(0), "");
      }
      m = OVERFLOW.matcher(raw);
      if (m.find()) {
         s.overflow = num(m.group(1));
         rest = rest.replace(m.group(0), "");
      }
      // leere Farbcodes und Lücken aufräumen
      rest = rest.replaceAll("(?:§.)+(\\s|$)", "$1").replaceAll("\\s{3,}", "     ").trim();
      if (rest.replaceAll("§.", "").isBlank()) {
         rest = "";
      }
      s.rest = rest;
      return s;
   }

   static boolean fresh() {
      return QolConfig.D.statusBars && Gui.inSkyBlock() && System.currentTimeMillis() - lastAt < 3000L && last.hp >= 0;
   }

   /** Aktionsleiste ändern (Fabric MODIFY_GAME). */
   static Component modify(Component msg, boolean overlay) {
      if (!overlay || !QolConfig.D.statusBars || !Gui.inSkyBlock()) {
         return msg;
      }
      String raw = msg.getString();
      if (raw.indexOf('❤') < 0) {
         return msg;
      }
      Stats s = parse(raw);
      if (s.hp < 0) {
         return msg;
      }
      // Mana fehlt, wenn gerade eine Ability-Meldung angezeigt wird: alten Wert behalten
      if (s.mana < 0 && last.mana >= 0) {
         s.mana = last.mana;
         s.maxMana = last.maxMana;
      }
      if (s.def < 0) {
         s.def = last.def;
      }
      last = s;
      lastAt = System.currentTimeMillis();
      return Component.literal(s.rest);
   }

   /** Ersatz für die Herzen (links). */
   static void health(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      int w = mc.getWindow().getGuiScaledWidth();
      int h = mc.getWindow().getGuiScaledHeight();
      long now = System.currentTimeMillis();
      float dt = lastFrame == 0L ? 1.0F : Math.min(1.0F, (now - lastFrame) / 120.0F);
      lastFrame = now;
      Stats s = last;
      float target = s.maxHp > 0 ? (float)s.hp / s.maxHp : 0.0F;
      shownHp = shownHp < 0.0F ? target : shownHp + (target - shownHp) * dt;
      int x = w / 2 - 91;
      int y = h - 39;
      int top = s.absorb ? 0xFFFFD25C : 0xFFFF5C6C;
      int bot = s.absorb ? 0xFFC88A00 : 0xFFB0102C;
      bar(g, x, y, 81, Math.min(1.0F, shownHp), top, bot, Math.max(0.0F, Math.min(1.0F, shownHp - 1.0F)), 0xFFFFE08A, now);
      if (QolConfig.D.statusBarText) {
         label(g, mc.font, x, y, 81, (s.absorb ? "§6" : "§c") + s.hp + "§7/§c" + s.maxHp + " ❤");
      }
      if (s.def >= 0) {
         Font f = mc.font;
         String d = "§a❈ " + s.def;
         int dw = f.width(d) + 8;
         Gui.panel(g, x, y - 12, dw, 10, 0xFF55FF55, 0.0F);
         Theme.big(g, f, d, x + 4, y - 10, 0.75F, -1);
      }
   }

   /** Ersatz für den Hunger (rechts). */
   static void mana(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      Stats s = last;
      if (s.maxMana <= 0) {
         return;
      }
      int w = mc.getWindow().getGuiScaledWidth();
      int h = mc.getWindow().getGuiScaledHeight();
      long now = System.currentTimeMillis();
      float target = (float)s.mana / s.maxMana;
      shownMana = shownMana < 0.0F ? target : shownMana + (target - shownMana) * 0.25F;
      int x = w / 2 + 10;
      int y = h - 39;
      float over = s.overflow > 0 ? Math.min(1.0F, (float)s.overflow / s.maxMana) : 0.0F;
      bar(g, x, y, 81, Math.min(1.0F, shownMana), 0xFF6CC8FF, 0xFF1C4ED8, over, 0xFF5CFFE0, now);
      if (QolConfig.D.statusBarText) {
         label(g, mc.font, x, y, 81, "§b" + s.mana + "§7/§b" + s.maxMana + (s.overflow > 0 ? " §3+" + s.overflow : "") + " ✎");
      }
   }

   /** Kristall-Kapsel: dunkle Fassung, Füllung mit Verlauf, wandernder Glanz, optionaler Zusatzteil (Absorption/Overflow). */
   static void bar(GuiGraphicsExtractor g, int x, int y, int w, float frac, int top, int bot, float extra, int extraCol, long now) {
      int hgt = 7;
      Theme.rrect(g, x - 1, y - 1, w + 2, hgt + 2, 4, 0xE00E0A2A);
      Theme.ring(g, x - 1, y - 1, w + 2, hgt + 2, 4, 0xC07A4CFF);
      int fw = Math.round((w - 2) * Math.max(0.0F, Math.min(1.0F, frac)));
      if (fw > 0) {
         Theme.rrect(g, x + 1, y + 1, fw, hgt - 2, 2, top, bot);
         // Glanzlinie oben
         g.fill(x + 2, y + 1, x + 1 + fw - 1, y + 2, Theme.alpha(0xFFFFFFFF, 0x50));
         // wandernder Glanz
         int sx = x + 1 + (int)((now / 12L) % (w + 30)) - 15;
         int a = Math.max(x + 1, sx);
         int b = Math.min(x + 1 + fw, sx + 6);
         if (b > a) {
            g.fill(a, y + 1, b, y + hgt - 1, Theme.alpha(0xFFFFFFFF, 0x40));
         }
      }
      if (extra > 0.0F) {
         int ew = Math.round((w - 2) * extra);
         Theme.rrect(g, x + 1, y + 1, ew, 2, 1, extraCol);
      }
      // Kristallsplitter am Ende der Füllung
      if (fw > 2) {
         Gui.sparkle(g, x + fw, y + hgt / 2, 1, Theme.alpha(0xFFFFFFFF, (int)(0x70 + 0x50 * Math.sin(now / 250.0))));
      }
   }

   private static void label(GuiGraphicsExtractor g, Font f, int x, int y, int w, String s) {
      float sc = 0.6F;
      int tw = (int)(f.width(s) * sc);
      Theme.big(g, f, s, x + (w - tw) / 2, y + 1, sc, -1);
   }
}
