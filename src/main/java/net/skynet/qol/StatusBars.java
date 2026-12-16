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

   static boolean fresh() {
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

   /** Ersatz für die Herzen (links): Leben bzw. Vitality in der Rift, darüber Defense. */
   static void health(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      Font f = mc.font;
      int w = mc.getWindow().getGuiScaledWidth();
      int h = mc.getWindow().getGuiScaledHeight();
      Stats s = last;
      boolean rift = s.vit >= 0 && s.hp < 0;
      int cur = rift ? s.vit : s.hp;
      int max = rift ? s.maxVit : s.maxHp;
      float target = max > 0 ? (float)cur / max : 0.0F;
      shownHp = shownHp < 0.0F ? target : shownHp + (target - shownHp) * 0.2F;
      int x = w / 2 - 91;
      int y = h - 33;
      int col = rift ? 0xFF55FF8A : s.absorb ? 0xFFFFC938 : 0xFFFF4D5E;
      line(g, x, y, 81, Math.min(1.0F, shownHp), col, Math.max(0.0F, Math.min(1.0F, shownHp - 1.0F)), 0xFFFFE08A);
      String icon = rift ? "♥" : "❤";
      String txt = QolConfig.D.statusBarText ? " " + cur + "/" + max : "";
      Theme.big(g, f, icon + txt, x, y - 7, 0.6F, col);
      if (s.def >= 0) {
         String d = "❈ " + s.def;
         int dw = (int)Math.ceil(f.width(d) * 0.6F);
         Theme.big(g, f, d, x + 81 - dw, y - 7, 0.6F, 0xFF55FF55);
      }
   }

   /** Ersatz für den Hunger (rechts): Mana mit Overflow, darüber die Rift-Zeit. */
   static void mana(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      Font f = mc.font;
      Stats s = last;
      int w = mc.getWindow().getGuiScaledWidth();
      int h = mc.getWindow().getGuiScaledHeight();
      int x = w / 2 + 10;
      int y = h - 33;
      if (s.maxMana > 0) {
         float target = (float)s.mana / s.maxMana;
         shownMana = shownMana < 0.0F ? target : shownMana + (target - shownMana) * 0.25F;
         float over = s.overflow > 0 ? Math.min(1.0F, (float)s.overflow / s.maxMana) : 0.0F;
         line(g, x, y, 81, Math.min(1.0F, shownMana), 0xFF4DA6FF, over, 0xFF5CFFE0);
         String txt = QolConfig.D.statusBarText ? s.mana + "/" + s.maxMana + (s.overflow > 0 ? " +" + s.overflow : "") + " " : "";
         String m = txt + "✎";
         int mw = (int)Math.ceil(f.width(m) * 0.6F);
         Theme.big(g, f, m, x + 81 - mw, y - 7, 0.6F, 0xFF6CC8FF);
      }
      if (s.rift != null) {
         Theme.big(g, f, "ф " + s.rift, x, y - 7, 0.6F, 0xFF55FF8A);
      }
   }

   /** Schlanker Strich: dunkle Spur, Füllung mit hellem Oberrand, feine 10-%-Kerben, optional Zusatzlinie (Absorption/Overflow). */
   static void line(GuiGraphicsExtractor g, int x, int y, int w, float frac, int col, float extra, int extraCol) {
      int hgt = 4;
      g.fill(x + 1, y, x + w - 1, y + hgt, 0xA0000000);
      g.fill(x, y + 1, x + w, y + hgt - 1, 0xA0000000);
      int fw = Math.round(w * Math.max(0.0F, Math.min(1.0F, frac)));
      if (fw > 1) {
         g.fill(x + 1, y, x + fw - 1, y + hgt, col);
         g.fill(x, y + 1, x + fw, y + hgt - 1, col);
         g.fill(x + 1, y, x + fw - 1, y + 1, Theme.alpha(0xFFFFFFFF, 0x60));
         g.fill(x + 1, y + hgt - 1, x + fw - 1, y + hgt, Theme.alpha(0xFF000000, 0x50));
      }
      for (int i = 1; i < 10; i++) {
         int tx = x + w * i / 10;
         g.fill(tx, y + 1, tx + 1, y + hgt - 1, 0x40000000);
      }
      if (extra > 0.0F) {
         int ew = Math.round(w * extra);
         g.fill(x, y - 1, x + ew, y, extraCol);
      }
   }
}
