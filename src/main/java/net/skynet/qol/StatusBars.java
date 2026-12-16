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
      // Vitality (außerhalb der Rift eigene Ressource wie Mana): bei Ability-Meldungen alten Wert halten
      if (s.hp >= 0) {
         if (s.vit >= 0) {
            vitAt = System.currentTimeMillis();
         } else if (last.vit >= 0 && last.hp >= 0 && System.currentTimeMillis() - vitAt < 60_000L) {
            s.vit = last.vit;
            s.maxVit = last.maxVit;
         }
      }
      last = s;
      lastAt = System.currentTimeMillis();
      lastIn = msg;
      lastOut = Component.literal(s.rest);
      return lastOut;
   }
   private static long vitAt;
   private static float shownVit = -1.0F;

   private static final int W = 81;

   /**
    * Schlanke Kristall-Striche wie Vanilla-Herzen/Hunger (links Leben, rechts Mana), direkt über der XP-Leiste.
    * Darüber die Werte: links Leben + Defense, rechts Mana (+ Overflow), in der Rift links die Restzeit.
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
      int y = sh - 35;
      int lx = sw / 2 - 91;
      int rx = sw / 2 + 10;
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
      BarArt.line(px, lx, y, W, base * k, rift ? BarArt.GREEN : BarArt.RED, extra * k, BarArt.GOLD, now);

      boolean hasMana = s.maxMana > 0;
      if (hasMana) {
         float mt = Math.max(s.maxMana, s.mana + s.overflow);
         float mb = Math.min(s.mana, s.maxMana) / mt;
         float mo = s.overflow > 0 ? s.overflow / mt : 0.0F;
         shownMana = ease(shownMana, mb + mo);
         float km = mb + mo > 0.0F ? shownMana / (mb + mo) : 0.0F;
         BarArt.line(px, rx, y, W, mb * km, BarArt.BLUE, mo * km, BarArt.TEAL, now);
      }

      // Beschriftung in voller Größe; zu lang → ohne Kommas, notfalls etwas kleiner (beide Seiten gleich groß)
      boolean txt = QolConfig.D.statusBarText;
      String hpL = (rift ? "♥ " : "❤ ") + (txt ? fit(f, cur, max, W - f.width("❤ ")) : "");
      String manaL = hasMana ? (txt ? fit(f, s.mana, s.maxMana, W - f.width(" ✎")) + " " : "") + "✎" : "";
      float sc = Math.min(1.0F, Math.min(W / (float)Math.max(1, f.width(hpL)), W / (float)Math.max(1, f.width(manaL))));
      sc = Math.max(0.7F, sc);
      float ty = y - 2 - 8 * sc;
      int hpCol = rift ? 0xFF8CFFB0 : cur > max ? 0xFFFFD45A : 0xFFFF7A88;
      label(g, f, hpL, lx, ty, sc, hpCol);
      if (hasMana) {
         label(g, f, manaL, rx + W - f.width(manaL) * sc, ty, sc, 0xFF8CD2FF);
      }
      // außen links: Defense, darunter laufende Vitality mit Mini-Balken; rechts Overflow bzw. Rift-Zeit
      boolean liveVit = !rift && s.vit >= 0 && s.maxVit > 0;
      float defY = liveVit ? ty - 10 * sc : ty;
      if (s.def >= 0) {
         String d = "❈ " + fmt(s.def);
         label(g, f, d, lx - 5 - f.width(d) * sc, defY, sc, 0xFF6BFF8C);
      }
      if (liveVit) {
         String v = "♨ " + fmt(s.vit);
         int dw = s.def >= 0 ? f.width("❈ " + fmt(s.def)) : 0;
         int vw = Math.max(16, Math.round(Math.max(f.width(v), dw) * sc));
         int vx = lx - 5 - vw;
         label(g, f, v, lx - 5 - f.width(v) * sc, ty, sc, 0xFFFF8A70);
         float vt = Math.min(1.0F, (float)s.vit / s.maxVit);
         shownVit = ease(shownVit, vt);
         BarArt.line(px, vx, y, vw, shownVit, BarArt.VITAL, 0.0F, BarArt.VITAL, now);
      } else if (QolConfig.D.vitality >= 0 && !rift) {
         String v = "♨ " + fmt(QolConfig.D.vitality);
         label(g, f, v, lx - 5 - f.width(v) * sc, ty + 9 * sc, sc, 0xFFFF8A70);
      }
      String side = s.rift != null ? "ф " + s.rift : (hasMana && s.overflow > 0 ? "ʬ " + fmt(s.overflow) : null);
      if (side != null) {
         label(g, f, side, rx + W + 5, ty, sc, s.rift != null ? 0xFF8CFFB0 : 0xFF7CFFE8);
      }
   }

   static final Pattern VITALITY = Pattern.compile("(?i)(?:^|\\s)(?:♨ ?)?Vitality:? ?♨? ?([\\d,]+(?:\\.\\d+)?)");
   private static long vitTabAt;

   /** Vitality aus einer Textzeile (Tab-Liste „Vitality: ♨100“ oder Lore „♨ Vitality 100“), sonst -1. */
   static int vitalityOf(String line) {
      Matcher m = VITALITY.matcher(line);
      return m.find() ? (int)Math.round(Double.parseDouble(m.group(1).replace(",", ""))) : -1;
   }

   /** Jede Sekunde Tab-Liste, bei offenem Menü die Lore prüfen; neuer Wert wird gespeichert. */
   public static void tick(Minecraft mc) {
      int v = -1;
      if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s) {
         for (net.minecraft.world.inventory.Slot sl : s.getMenu().slots) {
            if (sl.getItem().isEmpty() || !Gui.name(sl.getItem()).contains("Profile") && !Gui.name(sl.getItem()).contains("Stats")) {
               continue;
            }
            for (String l : Gui.lore(sl.getItem())) {
               v = Math.max(v, vitalityOf(l));
            }
         }
      }
      long now = System.currentTimeMillis();
      if (v < 0 && now - vitTabAt > 1000L && Gui.inSkyBlock()) {
         vitTabAt = now;
         for (String l : net.skynet.common.World.tab()) {
            v = Math.max(v, vitalityOf(l));
         }
      }
      if (v >= 0 && v != QolConfig.D.vitality) {
         QolConfig.D.vitality = v;
         QolConfig.save();
      }
   }

   /** „cur/max“ mit Kommas, wenn es in room passt, sonst ohne. */
   static String fit(Font f, int cur, int max, int room) {
      String t = fmt(cur) + "/" + fmt(max);
      return f == null || f.width(t) <= room ? t : cur + "/" + max;
   }

   private static void label(GuiGraphicsExtractor g, Font f, String t, float x, float y, float sc, int col) {
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(sc, sc);
      g.text(f, t, 0, 0, col, true);
      g.pose().popMatrix();
   }

   private static float ease(float shown, float target) {
      return shown < 0.0F ? target : shown + (target - shown) * 0.2F;
   }

   static String fmt(int v) {
      return String.format(java.util.Locale.US, "%,d", v);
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
