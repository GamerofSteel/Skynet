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

   private static final int H = 11;
   private static final int W = 88;

   /** Ein HUD-Element für beide Kapseln (links Leben/Vitality, rechts Mana), darüber Defense und Rift-Zeit. */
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
      int y = sh - 49;
      int lx = sw / 2 - 91;
      int rx = sw / 2 + 91 - W;
      Stats s = last;
      long now = System.currentTimeMillis();

      // Leben: rot bis zum Maximum, Absorption gold dahinter
      boolean rift = s.vit >= 0 && s.hp < 0;
      int cur = rift ? s.vit : s.hp;
      int max = Math.max(1, rift ? s.maxVit : s.maxHp);
      float total = Math.max(cur, max);
      float base = Math.min(cur, max) / total;
      float extra = cur > max ? (cur - max) / total : 0.0F;
      shownHp = ease(shownHp, base + extra);
      float scaleHp = (base + extra) > 0 ? shownHp / (base + extra) : 0.0F;
      if (rift) {
         capsule(g, lx, y, W, base * scaleHp, 0xFF8CFFB0, 0xFF1E9E4A, 0.0F, 0, 0, now);
      } else {
         capsule(g, lx, y, W, base * scaleHp, 0xFFFF6B7A, 0xFFC4122E, extra * scaleHp, 0xFFFFE27A, 0xFFE09A00, now);
      }
      if (QolConfig.D.statusBarText) {
         String t = (rift ? "♥ " : "❤ ") + fmt(cur) + "/" + fmt(max);
         text(g, f, t, lx, y, W, cur > max ? 0xFFFFE9A8 : 0xFFFFFFFF);
      }
      if (s.def >= 0) {
         pill(g, f, "❈ " + fmt(s.def), lx, y - 11, 0xFF55FF7A);
      }

      // Mana: blau bis zum Maximum, Overflow türkis dahinter
      if (s.maxMana > 0) {
         float mt = Math.max(s.maxMana, s.mana + s.overflow);
         float mb = Math.min(s.mana, s.maxMana) / mt;
         float mo = s.overflow > 0 ? s.overflow / mt : 0.0F;
         shownMana = ease(shownMana, mb + mo);
         float scaleM = (mb + mo) > 0 ? shownMana / (mb + mo) : 0.0F;
         capsule(g, rx, y, W, mb * scaleM, 0xFF8CD2FF, 0xFF2557D6, mo * scaleM, 0xFF7CFFE8, 0xFF13A89A, now);
         if (QolConfig.D.statusBarText) {
            String t = fmt(s.mana) + "/" + fmt(s.maxMana) + (s.overflow > 0 ? " +" + fmt(s.overflow) : "") + " ✎";
            text(g, f, t, rx, y, W, 0xFFFFFFFF);
         }
      }
      if (s.rift != null) {
         String t = "ф " + s.rift;
         int tw = f.width(t) + 8;
         pill(g, f, t, rx + W - tw, y - 11, 0xFF8CFFB0);
      }
   }

   private static float ease(float shown, float target) {
      return shown < 0.0F ? target : shown + (target - shown) * 0.2F;
   }

   static String fmt(int v) {
      return String.format(java.util.Locale.US, "%,d", v);
   }

   /** Kristall-Kapsel: lila Fassung mit Glow, dunkle Spur, Verlauf-Füllung (+ zweiter Teil), Glanz, feine Kerben, Schimmer. */
   static void capsule(GuiGraphicsExtractor g, int x, int y, int w, float a, int aTop, int aBot, float b, int bTop, int bBot, long now) {
      int r = 5;
      // weicher Schatten + Fassung
      Theme.rrect(g, x - 1, y + 1, w + 2, H + 1, r, 0x40000000);
      Theme.rrect(g, x - 1, y - 1, w + 2, H + 2, r, 0xFF2C1C66, 0xFF160D38);
      float pulse = 0.5F + 0.5F * (float)Math.sin(now / 600.0);
      Theme.ring(g, x - 1, y - 1, w + 2, H + 2, r, Theme.alpha(0xFFB57CFF, (int)(0xB0 + 0x40 * pulse)));
      // Spur
      Theme.rrect(g, x + 1, y + 1, w - 2, H - 2, r - 1, 0xFF0B0820, 0xFF1A1240);
      int iw = w - 2;
      int fa = Math.round(iw * Math.max(0.0F, Math.min(1.0F, a)));
      int fb = Math.round(iw * Math.max(0.0F, Math.min(1.0F - a, b)));
      if (fa + fb > 0) {
         if (fb > 0) {
            Theme.rrect(g, x + 1, y + 1, fa + fb, H - 2, r - 1, bTop, bBot);
         }
         if (fa > 0) {
            Theme.rrect(g, x + 1, y + 1, fa, H - 2, r - 1, aTop, aBot);
         }
         int fw = fa + fb;
         // Glanz oben, Schatten unten
         if (fw > 4) {
            g.fill(x + 3, y + 2, x + fw - 1, y + 3, Theme.alpha(0xFFFFFFFF, 0x70));
            g.fill(x + 3, y + H - 3, x + fw - 1, y + H - 2, Theme.alpha(0xFF000000, 0x40));
         }
         // wandernder Schimmer
         int sx = x + 1 + (int)((now / 14L) % (w + 40)) - 20;
         int s0 = Math.max(x + 2, sx);
         int s1 = Math.min(x + 1 + fw - 1, sx + 5);
         if (s1 > s0) {
            g.fill(s0, y + 2, s1, y + H - 2, Theme.alpha(0xFFFFFFFF, 0x30));
         }
      }
      // feine Kerben alle 10 %
      for (int i = 1; i < 10; i++) {
         int tx = x + 1 + iw * i / 10;
         g.fill(tx, y + 3, tx + 1, y + H - 3, 0x30000000);
      }
   }

   /** Text mittig in der Kapsel, so groß wie möglich (max. volle Schriftgröße). */
   private static void text(GuiGraphicsExtractor g, Font f, String t, int x, int y, int w, int col) {
      float sc = Math.min(1.0F, (w - 8) / (float)Math.max(1, f.width(t)));
      int tw = Math.round(f.width(t) * sc);
      int th = Math.round(8 * sc);
      Theme.big(g, f, t, x + (w - tw) / 2, y + (H - th) / 2 + 1, sc, col);
   }

   /** Kleine Kristall-Pille (Defense, Rift-Zeit). */
   private static void pill(GuiGraphicsExtractor g, Font f, String t, int x, int y, int col) {
      float sc = 0.85F;
      int tw = Math.round(f.width(t) * sc);
      int w = tw + 8;
      Theme.rrect(g, x, y, w, 10, 4, 0xE0160D38, 0xE00B0820);
      Theme.ring(g, x, y, w, 10, 4, Theme.alpha(col, 0xC0));
      Theme.big(g, f, t, x + 4, y + 2, sc, col);
   }
}
