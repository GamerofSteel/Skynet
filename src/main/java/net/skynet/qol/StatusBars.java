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
      int h = BarArt.H;
      int y = sh - 53;
      int lx = sw / 2 - 91;
      int rx = sw / 2 + 91 - W;
      Stats s = last;
      long now = System.currentTimeMillis();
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
      BarArt.capsule(px, lx, y, W, base * k, rift ? BarArt.GREEN : BarArt.RED, extra * k, BarArt.GOLD, now);
      BarArt.badge(px, lx, y + h / 2, true, rift ? BarArt.GREEN : (cur > max ? BarArt.GOLD : BarArt.RED), now);
      if (QolConfig.D.statusBarText) {
         label(g, f, fmt(cur) + "/" + fmt(max), lx + 10, lx + W - 4, y + h / 2.0F, cur > max ? 0xFFFFEFB0 : 0xFFFFFFFF);
      }
      if (s.def >= 0) {
         pill(g, f, "❈ " + fmt(s.def), lx + 10, y - 12, 0xFF6BFF8C);
      }

      // Mana: blau bis zum Maximum, Overflow türkis dahinter
      if (s.maxMana > 0) {
         float mt = Math.max(s.maxMana, s.mana + s.overflow);
         float mb = Math.min(s.mana, s.maxMana) / mt;
         float mo = s.overflow > 0 ? s.overflow / mt : 0.0F;
         shownMana = ease(shownMana, mb + mo);
         float km = mb + mo > 0.0F ? shownMana / (mb + mo) : 0.0F;
         BarArt.capsule(px, rx, y, W, mb * km, BarArt.BLUE, mo * km, BarArt.TEAL, now);
         BarArt.badge(px, rx + W, y + h / 2, false, BarArt.BLUE, now);
         if (QolConfig.D.statusBarText) {
            String t = fmt(s.mana) + "/" + fmt(s.maxMana) + (s.overflow > 0 ? " +" + fmt(s.overflow) : "");
            label(g, f, t, rx + 4, rx + W - 10, y + h / 2.0F, 0xFFFFFFFF);
         }
      }
      if (s.rift != null) {
         String t = "ф " + s.rift;
         int tw = Math.round(f.width(t) * 0.9F) + 10;
         pill(g, f, t, rx + W - 10 - tw, y - 12, 0xFF8CFFB0);
      }
   }

   private static float ease(float shown, float target) {
      return shown < 0.0F ? target : shown + (target - shown) * 0.2F;
   }

   static String fmt(int v) {
      return String.format(java.util.Locale.US, "%,d", v);
   }

   /** Text exakt mittig zwischen x0 und x1 um cy, mit dunkler Kontur; volle Größe, nur bei Platzmangel kleiner. */
   private static void label(GuiGraphicsExtractor g, Font f, String t, int x0, int x1, float cy, int col) {
      int w = f.width(t) - 1;
      float sc = Math.min(1.0F, (x1 - x0) / (float)Math.max(1, w));
      float tx = (x0 + x1) / 2.0F - w * sc / 2.0F;
      float ty = cy - 7.0F * sc / 2.0F;
      g.pose().pushMatrix();
      g.pose().translate(tx, ty);
      g.pose().scale(sc, sc);
      int o = 0xF0160828;
      g.text(f, t, -1, 0, o, false);
      g.text(f, t, 1, 0, o, false);
      g.text(f, t, 0, -1, o, false);
      g.text(f, t, 0, 1, o, false);
      g.text(f, t, 0, 0, col, false);
      g.pose().popMatrix();
   }

   /** Kleine Kristall-Pille (Defense, Rift-Zeit). */
   private static void pill(GuiGraphicsExtractor g, Font f, String t, int x, int y, int col) {
      BarArt.Px px = g::fill;
      int tw = Math.round((f.width(t) - 1) * 0.9F);
      int w = tw + 10;
      BarArt.rrect(px, x - 1, y - 1, w + 2, 12, 6, 0xFFE6D2FF, 0xFF8A5CF0, 0xFF3A1D8C);
      BarArt.rrect(px, x, y, w, 10, 5, 0xF02A1A5C, 0xF00A0618);
      BarArt.rrect(px, x + 2, y + 1, w - 4, 2, 1, BarArt.alpha(0xFFFFFFFF, 0x40), BarArt.alpha(0xFFFFFFFF, 0x08));
      label(g, f, t, x + 5, x + w - 5, y + 5.0F, col);
   }
}
