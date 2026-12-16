package net.skynet.qol;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.skynet.gui.Theme;

/**
 * Schlanke Balken für Leben (Rift: Vitality), Mana (mit Overflow) und Defense statt Herzen/Hunger/Rüstung.
 * Die Werte kommen aus der Aktionsleiste (Mixin auf Hud.setOverlayMessage, weil Hypixel ein eigenes Action-Bar-Paket
 * schickt, das an den Chat-Events vorbeigeht). Hypixel nutzt dort ❤/✎/❈ oder eigene Font-Zeichen (U+E0xx).
 */
public final class StatusBars {
   static final Pattern HP = Pattern.compile("^([\\d,]+)/([\\d,]+)[❤](?:\\+[\\d,]+.?)?$");
   static final Pattern VIT = Pattern.compile("^([\\d,]+)/([\\d,]+)$");
   static final Pattern DEF = Pattern.compile("^([\\d,]+)[❈](?: Defense)?$");
   static final Pattern MANA = Pattern.compile("^([\\d,]+)/([\\d,]+)[✎] ?(?:Mana|([\\d,]+)[ʬ])?$");
   static final Pattern OVERFLOW = Pattern.compile("^\\+?([\\d,]+)[ʬ]$");
   static final Pattern RIFT = Pattern.compile("^(.+?)[ф] Left$");
   private static final Pattern SPLIT = Pattern.compile(" {2,}");

   /** Letzte Werte. */
   static final class Stats {
      int hp = -1;
      int maxHp = -1;
      boolean absorb = false;
      int vit = -1;
      int maxVit = -1;
      int def = -1;
      int mana = -1;
      int maxMana = -1;
      int overflow = 0;
      String rift = null;
      String rest = "";
   }

   static Stats last = new Stats();
   static long lastAt = 0L;
   private static float shownHp = -1.0F;
   private static float shownMana = -1.0F;
   private static Component lastIn;
   private static Component lastOut;

   private StatusBars() {
   }

   static int num(String s) {
      try {
         return Integer.parseInt(s.replace(",", ""));
      } catch (NumberFormatException e) {
         return -1;
      }
   }

   /** Zerlegt eine Aktionsleiste (mit oder ohne §-Codes) in Segmente; nicht erkannte bleiben als Rest stehen. */
   static Stats parse(String raw) {
      Stats s = new Stats();
      StringBuilder rest = new StringBuilder();
      for (String seg : SPLIT.split(raw.trim())) {
         String plain = seg.replaceAll("§.", "").trim();
         Matcher m;
         if ((m = HP.matcher(plain)).matches()) {
            s.hp = num(m.group(1));
            s.maxHp = num(m.group(2));
            s.absorb = seg.trim().startsWith("§6");
         } else if ((m = VIT.matcher(plain)).matches()) {
            s.vit = num(m.group(1));
            s.maxVit = num(m.group(2));
         } else if ((m = DEF.matcher(plain)).matches()) {
            s.def = num(m.group(1));
         } else if ((m = MANA.matcher(plain)).matches()) {
            s.mana = num(m.group(1));
            s.maxMana = num(m.group(2));
            if (m.group(3) != null) {
               s.overflow = num(m.group(3));
            }
         } else if ((m = OVERFLOW.matcher(plain)).matches()) {
            s.overflow = num(m.group(1));
         } else if ((m = RIFT.matcher(plain)).matches()) {
            s.rift = m.group(1);
         } else if (!plain.isEmpty()) {
            if (rest.length() > 0) {
               rest.append("     ");
            }
            rest.append(seg.trim());
         }
      }
      s.rest = rest.toString();
      return s;
   }

   static boolean on() {
      return QolConfig.D.statusBars && Gui.inSkyBlock();
   }

   public static boolean fresh() {
      return on() && System.currentTimeMillis() - lastAt < 3000L && (last.hp >= 0 || last.vit >= 0);
   }

   /** Mixin Hud.setOverlayMessage: Werte übernehmen, Aktionsleiste ohne sie zurückgeben. */
   public static Component modify(Component msg) {
      if (msg == null || !on()) {
         return msg;
      }
      if (msg == lastIn) {
         return lastOut; // gleiche Nachricht über zwei Wege (Chat-Paket → Hud)
      }
      Stats s = parse(msg.getString());
      if (s.hp < 0 && s.vit < 0 && s.mana < 0) {
         return msg;
      }
      // Mana fehlt, wenn gerade eine Ability-Meldung angezeigt wird: alten Wert behalten
      if (s.mana < 0 && last.mana >= 0) {
         s.mana = last.mana;
         s.maxMana = last.maxMana;
         s.overflow = last.overflow;
      }
      if (s.hp < 0 && s.vit < 0) {
         s.hp = last.hp;
         s.maxHp = last.maxHp;
         s.absorb = last.absorb;
         s.vit = last.vit;
         s.maxVit = last.maxVit;
      }
      if (s.def < 0) {
         s.def = last.def;
      }
      last = s;
      lastAt = System.currentTimeMillis();
      lastIn = msg;
      lastOut = Component.literal(s.rest);
      return lastOut;
   }

   /** Breite eines Balkens: wie Vanilla (Herzen links, Hunger rechts), 10 px Platz fürs XP-Level in der Mitte. */
   private static final int W = 81;

   /**
    * Leben links / Mana rechts in der Reihe der Vanilla-Herzen, Defense und Overflow/Rift-Zeit eine Reihe darüber
    * (wie Rüstung/Luft). Nichts reicht in den Bereich des Item-Namens.
    */
   public static void hud(GuiGraphicsExtractor g) {
      if (!fresh()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.player.isSpectator()) {
         return;
      }
      Font f = mc.font;
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int y = sh - 39;
      int top = sh - 49;
      int lx = sw / 2 - 91;
      int rx = sw / 2 + 10;
      Stats s = last;
      BarArt.Px px = g::fill;

      // Leben: rot bis zum Maximum, Absorption gold dahinter
      boolean rift = s.vit >= 0 && s.hp < 0;
      int cur = rift ? s.vit : s.hp;
      int max = Math.max(1, rift ? s.maxVit : s.maxHp);
      float total = Math.max(cur, max);
      float base = Math.min(cur, max) / total;
      float extra = cur > max ? (cur - max) / total : 0.0F;
      shownHp = ease(shownHp, base + extra);
      float k = base + extra > 0.0F ? shownHp / (base + extra) : 0.0F;
      int[] hpPal = rift ? BarArt.GREEN : BarArt.RED;
      BarArt.bar(px, lx, y, W, base * k, hpPal, extra * k, BarArt.GOLD);
      BarArt.icon(px, BarArt.HEART_ICON, sw / 2 - 102, y, cur > max && !rift ? BarArt.GOLD : hpPal);
      if (QolConfig.D.statusBarText) {
         value(g, f, cur, max, lx, y, W, cur > max ? 0xFFFFE9A0 : 0xFFFFFFFF);
      }

      // Mana: blau bis zum Maximum, Overflow türkis dahinter
      if (s.maxMana > 0) {
         float mt = Math.max(s.maxMana, s.mana + s.overflow);
         float mb = Math.min(s.mana, s.maxMana) / mt;
         float mo = s.overflow > 0 ? s.overflow / mt : 0.0F;
         shownMana = ease(shownMana, mb + mo);
         float km = mb + mo > 0.0F ? shownMana / (mb + mo) : 0.0F;
         BarArt.bar(px, rx, y, W, mb * km, BarArt.BLUE, mo * km, BarArt.TEAL);
         BarArt.icon(px, BarArt.MANA_ICON, sw / 2 + 93, y, BarArt.BLUE);
         if (QolConfig.D.statusBarText) {
            value(g, f, s.mana, s.maxMana, rx, y, W, 0xFFFFFFFF);
         }
      }

      // obere Reihe: Defense links (wie Rüstung), Overflow/Rift-Zeit rechts (wie Luft)
      if (s.def >= 0) {
         BarArt.icon(px, BarArt.SHIELD_ICON, sw / 2 - 102, top, BarArt.GREEN);
         g.text(f, fmt(s.def), lx + 1, top + 1, 0xFF6BFF8C, true);
      }
      String right = s.rift != null ? s.rift : (s.overflow > 0 ? "+" + fmt(s.overflow) : null);
      if (right != null) {
         int col = s.rift != null ? 0xFF8CFFB0 : 0xFF7CFFE8;
         g.text(f, right, sw / 2 + 91 - f.width(right) + 1, top + 1, col, true);
      }
   }

   private static float ease(float shown, float target) {
      return shown < 0.0F ? target : shown + (target - shown) * 0.2F;
   }

   static String fmt(int v) {
      return String.format(java.util.Locale.US, "%,d", v);
   }

   /** „cur/max“ pixelgenau mittig im Balken, normale Schriftgröße; zu lang → ohne Tausenderkommas, notfalls kürzer. */
   private static void value(GuiGraphicsExtractor g, Font f, int cur, int max, int x, int y, int w, int col) {
      String t = text(f, cur, max, w - 6);
      int tw = f.width(t) - 1;
      g.text(f, t, x + (w - tw + 1) / 2, y + 1, col, true);
   }

   static String text(Font f, int cur, int max, int room) {
      String t = fmt(cur) + "/" + fmt(max);
      if (f == null || f.width(t) - 1 <= room) {
         return t;
      }
      t = cur + "/" + max;
      if (f.width(t) - 1 <= room) {
         return t;
      }
      return compact(cur) + "/" + compact(max);
   }

   static String compact(int v) {
      return v >= 1_000_000 ? String.format(java.util.Locale.US, "%.1fM", v / 1e6) : v >= 10_000 ? String.format(java.util.Locale.US, "%.1fk", v / 1e3) : String.valueOf(v);
   }
}
