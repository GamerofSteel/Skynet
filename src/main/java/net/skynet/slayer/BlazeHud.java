package net.skynet.slayer;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.common.Overlays;
import net.skynet.qol.BarArt;

/**
 * Anzeige des Blaze-Solvers: unter dem Fadenkreuz in der Mitte der Kristall in der gesuchten Farbe mit den Resttreffern,
 * links und rechts die beiden Dolche mit Taste und aktiver Seite, darüber die eine nächste Aktion.
 * Dazu Klammern am Fadenkreuz (grün = zuschlagen) und ein Rahmen um den richtigen Hotbar-Platz.
 */
final class BlazeHud {
   static final int W = 220;
   static final int H = 84;
   private static final int OK = 0xFF4CF07A;
   private static final int WARN = 0xFFFFC23D;
   private static final int BAD = 0xFFFF4B4B;
   private static final int GREY = 0xFF8D99AE;
   static long wrongAt = 0L;

   private BlazeHud() {
   }

   static int[] rect(int sw, int sh) {
      return new int[]{(sw - W) / 2, sh / 2 + 20, W, H};
   }

   static void render(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      BlazeSolver.State s = BlazeSolver.state();
      BlazeSolver.State sum = s == null ? BlazeSolver.summary() : null;
      if (s == null && sum == null || mc.player == null || Overlays.editing()) {
         return;
      }
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int[] r = rect(sw, sh);
      if (Overlays.begin(g, "slayer_blaze", 1.0F, r[0], r[1], r[2], r[3], sw, sh)) {
         g.pose().pushMatrix();
         g.pose().translate(r[0], r[1]);
         if (s != null) {
            panel(g, mc.font, s);
         } else {
            summary(g, mc.font, sum);
         }
         g.pose().popMatrix();
         Overlays.end(g);
      }
      if (s != null) {
         crosshair(g, sw, sh, s);
         hotbar(g, sw, sh, s);
      }
   }

   /** Vorschau im Overlay-Editor. */
   static void preview(GuiGraphicsExtractor g, Font f) {
      panel(g, f, demo(BlazeLogic.Att.CRYSTAL, 5, 0, BlazeLogic.Att.ASHEN, BlazeLogic.Att.CRYSTAL));
   }

   static BlazeSolver.State demo(BlazeLogic.Att need, int hits, int held, BlazeLogic.Att m0, BlazeLogic.Att m1) {
      BlazeSolver.State s = new BlazeSolver.State();
      BlazeSolver.Foe foe = new BlazeSolver.Foe();
      foe.who = "Boss";
      foe.hp = "84M❤";
      foe.shield = new BlazeLogic.Shield(need, hits, need == null);
      s.foes.add(foe);
      s.target = need == null ? null : foe;
      s.held = held;
      s.slots[0] = 0;
      s.slots[1] = 1;
      s.modes[0] = m0;
      s.modes[1] = m1;
      s.items[0] = new ItemStack(m0 == BlazeLogic.Att.AURIC ? Items.GOLDEN_SWORD : Items.STONE_SWORD);
      s.items[1] = new ItemStack(m1 == BlazeLogic.Att.CRYSTAL ? Items.DIAMOND_SWORD : Items.IRON_SWORD);
      s.act = BlazeLogic.act(need, held, s.slots, s.modes);
      s.startedAt = System.currentTimeMillis() - 42_000L;
      return s;
   }

   private static int actColor(BlazeLogic.Act a) {
      return switch (a) {
         case HIT -> OK;
         case CLICK, SWAP, SWAP_CLICK -> WARN;
         case MISSING -> BAD;
         case WAIT -> GREY;
      };
   }

   private static String key(int slot) {
      if (slot < 0) {
         return "?";
      }
      try {
         return Minecraft.getInstance().options.keyHotbarSlots[slot].getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
      } catch (Throwable t) {
         return String.valueOf(slot + 1);
      }
   }

   static void panel(GuiGraphicsExtractor g, Font f, BlazeSolver.State s) {
      long now = System.currentTimeMillis();
      BlazeLogic.Att need = s.target == null ? null : s.target.shield.att();
      int col = need == null ? 0xFF5A6275 : need.color;
      int ac = actColor(s.act);
      float pulse = (float)(0.5 + 0.5 * Math.sin(now / 130.0));
      boolean pillar = s.pillar != null;

      // Aktionszeile
      String act = switch (s.act) {
         case HIT -> "HIT!";
         case CLICK -> "RIGHT CLICK";
         case SWAP -> "PRESS " + key(s.slots[need.dagger]);
         case SWAP_CLICK -> "PRESS " + key(s.slots[need.dagger]) + " + CLICK";
         case MISSING -> "DAGGER MISSING";
         case WAIT -> s.foes.isEmpty() ? "NO SHIELD" : "KILL THE DEMONS";
      };
      if (pillar) {
         act = "FIRE PILLAR";
         ac = now / 160 % 2 == 0 ? BAD : 0xFFFF9A3D;
      }
      int aw = Math.round(f.width("§l" + act) * 1.5F) + 20;
      BarArt.rrect(g, (W - aw) / 2, 0, aw, 17, 4, BarArt.alpha(BarArt.mix(ac, 0xFF10141E, 0.55F), 0xE8), BarArt.alpha(BarArt.mix(ac, 0xFF10141E, 0.78F), 0xE8));
      g.fill((W - aw) / 2 + 4, 16, (W + aw) / 2 - 4, 17, ac);
      Theme.bigCentered(g, f, "§l" + act, W / 2, 3, 1.5F, BarArt.mix(ac, 0xFFFFFFFF, 0.35F));

      // Dolch-Karten
      for (int d = 0; d < 2; d++) {
         boolean want = need != null && need.dagger == d;
         card(g, f, d == 0 ? 0 : W - 78, 22, s, d, want ? need : null, pulse);
      }

      // Kristall in der Mitte
      int cx = W / 2;
      int cy = 43;
      if (need != null) {
         for (int k = 3; k > 0; k--) {
            gem(g, cx, cy, 18 + k * 2, BarArt.alpha(col, (int)((18 + 14 * pulse) * (4 - k) / 3.0F)), BarArt.alpha(col, (int)((18 + 14 * pulse) * (4 - k) / 3.0F)));
         }
      }
      gem(g, cx, cy, 19, 0xFF0B0F18, 0xFF0B0F18);
      gem(g, cx, cy, 17, need == null ? 0xFF3A4152 : BarArt.mix(col, 0xFFFFFFFF, 0.35F), need == null ? 0xFF232937 : need.dark);
      int hits = s.target == null ? -1 : s.target.shield.hits();
      if (hits >= 0) {
         Theme.bigCentered(g, f, "§l" + hits, cx, cy - 7, 2.0F, need == BlazeLogic.Att.SPIRIT ? 0xFF1B2333 : 0xFFFFFFFF);
      } else if (need == null) {
         Theme.bigCentered(g, f, "§l–", cx, cy - 7, 2.0F, GREY);
      }
      // Resttreffer: 8 Splitter
      for (int i = 0; i < BlazeLogic.MAX_HITS; i++) {
         int x = cx - 23 + i * 6;
         boolean on = i < hits;
         BarArt.rrect(g, x, 64, 5, 4, 1, on ? col : 0xFF1A2030, on ? BarArt.mix(col, 0xFF000000, 0.25F) : 0xFF1A2030);
      }

      // Fußzeile: Feuersäule, Dämonen oder Warnung vor den Fire Pits
      if (pillar) {
         String t = String.format(Locale.ROOT, "%.1fs", s.pillarLeft);
         BarArt.rrect(g, 20, 71, W - 40, 12, 3, 0xF02A0D08, 0xF01A0805);
         int bw = (int)((W - 44) * Math.min(1.0, s.pillarLeft / 7.0));
         g.fillGradient(22, 73, 22 + bw, 81, 0xFFFFA23C, 0xFFD02A10);
         String l = s.pillar.hits() + " hits left · " + Math.round(s.pillarDist) + "m";
         g.text(f, l, 26, 73, -1, true);
         g.text(f, "§l" + t, W - 26 - f.width("§l" + t), 73, -1, true);
      } else if (s.pits) {
         String t = "§lFIRE PITS – KEEP MOVING";
         g.text(f, t, (W - f.width(t)) / 2, 73, BarArt.mix(0xFFFF7A2E, 0xFFFFE08A, pulse), true);
      } else {
         int n = Math.min(3, s.foes.size());
         int tw = 0;
         String[] ts = new String[n];
         for (int i = 0; i < n; i++) {
            BlazeSolver.Foe o = s.foes.get(i);
            ts[i] = o.who + (o.hp.isEmpty() ? "" : " " + o.hp);
            tw += f.width(ts[i]) + 14;
         }
         int x = (W - tw) / 2;
         for (int i = 0; i < n; i++) {
            BlazeSolver.Foe o = s.foes.get(i);
            int c = o.shield.immune() ? 0xFF666C7A : o.shield.att().color;
            BarArt.rrect(g, x, 73, 6, 6, 2, c, BarArt.mix(c, 0xFF000000, 0.35F));
            g.text(f, ts[i], x + 9, 72, o == s.target ? 0xFFF2F5FA : GREY, true);
            x += f.width(ts[i]) + 14;
         }
      }
   }

   private static void card(GuiGraphicsExtractor g, Font f, int x, int y, BlazeSolver.State s, int d, BlazeLogic.Att need, float pulse) {
      boolean want = need != null;
      boolean held = s.held == d;
      BlazeLogic.Att a = d == 0 ? BlazeLogic.Att.ASHEN : BlazeLogic.Att.SPIRIT;
      int edge = want ? held && s.act == BlazeLogic.Act.HIT ? OK : BarArt.mix(WARN, 0xFFFFFFFF, pulse * 0.4F) : 0xFF2A3346;
      if (want) {
         BarArt.rrect(g, x - 2, y - 2, 82, 46, 6, BarArt.alpha(edge, (int)(40 + 50 * pulse)));
      }
      BarArt.rrect(g, x, y, 78, 42, 5, edge, BarArt.mix(edge, 0xFF10141E, 0.5F));
      BarArt.rrect(g, x + 1, y + 1, 76, 40, 4, 0xF0182031, 0xF00E1320);
      // Icon und Taste
      ItemStack st = s.items[d];
      if (!st.isEmpty()) {
         net.skynet.common.ItemTex.fitItem(g, st, x + 6, y + 4, 20);
      }
      String k = key(s.slots[d]);
      int kw = Math.max(12, f.width(k) + 6);
      BarArt.rrect(g, x + 72 - kw, y + 5, kw, 12, 3, held ? 0xFFF2F5FA : 0xFF3A465E, held ? 0xFFB9C4D8 : 0xFF283146);
      g.text(f, k, x + 72 - kw + (kw - f.width(k)) / 2, y + 7, held ? 0xFF10141E : 0xFFF2F5FA, false);
      // Rechtsklick nötig: Maus-Symbol
      if (want && (s.act == BlazeLogic.Act.CLICK || s.act == BlazeLogic.Act.SWAP_CLICK)) {
         int mx = x + 33;
         int my = y + 4;
         BarArt.rrect(net.skynet.gui.Boxes::add, mx, my, 11, 16, 4, 0xFFF2F5FA, 0xFFB9C4D8);
         BarArt.rrect(net.skynet.gui.Boxes::add, mx + 1, my + 1, 9, 14, 3, 0xFF1C2332);
         net.skynet.gui.Boxes.add(mx + 6, my + 1, mx + 9, my + 7, BarArt.alpha(WARN, (int)(120 + 135 * pulse)));
         net.skynet.gui.Boxes.add(mx + 5, my + 1, mx + 6, my + 7, 0xFFF2F5FA);
         net.skynet.gui.Boxes.flush(g);
      }
      // beide Seiten, die aktive leuchtet
      BlazeLogic.Att[] sides = {a, a.other()};
      for (int i = 0; i < 2; i++) {
         BlazeLogic.Att o = sides[i];
         int bx = x + 4 + i * 36;
         boolean on = s.modes[d] == o;
         BarArt.rrect(g, bx, y + 27, 34, 11, 3, on ? BarArt.mix(o.color, 0xFFFFFFFF, 0.2F) : 0xFF1B2231, on ? o.dark : 0xFF161B28);
         if (o == need) {
            BarArt.ring(g, bx - 1, y + 26, 36, 13, 4, BarArt.alpha(on ? OK : WARN, (int)(150 + 105 * pulse)));
         }
         String n = o.name().charAt(0) + o.name().substring(1).toLowerCase(Locale.ROOT);
         n = Theme.fit(f, n, 40);
         float sc = Math.min(1.0F, 30.0F / f.width(n));
         int tc = on ? o == BlazeLogic.Att.SPIRIT || o == BlazeLogic.Att.AURIC ? 0xFF141A26 : 0xFFFFFFFF : BarArt.mix(o.color, 0xFF2A3346, 0.45F);
         g.pose().pushMatrix();
         g.pose().translate(bx + 17 - f.width(n) * sc / 2.0F, y + 32.5F - 3.5F * sc);
         g.pose().scale(sc, sc);
         g.text(f, n, 0, 0, tc, false);
         g.pose().popMatrix();
      }
   }

   /** Kristall: Raute aus Zeilen mit hellerer linker Facette. */
   private static void gem(GuiGraphicsExtractor g, int cx, int cy, int r, int hi, int lo) {
      for (int dy = -r; dy <= r; dy++) {
         int w = r - Math.abs(dy);
         w = Math.min(w, r * 3 / 4);
         if (w <= 0) {
            continue;
         }
         float t = (dy + r) / (2.0F * r);
         int c = BarArt.mix(hi, lo, t);
         if (hi >>> 24 != 255) {
            g.fill(cx - w, cy + dy, cx + w, cy + dy + 1, BarArt.alpha(hi, hi >>> 24));
            continue;
         }
         int m = w / 3;
         g.fill(cx - w, cy + dy, cx - m, cy + dy + 1, BarArt.mix(c, 0xFFFFFFFF, 0.22F));
         g.fill(cx - m, cy + dy, cx + m, cy + dy + 1, c);
         g.fill(cx + m, cy + dy, cx + w, cy + dy + 1, BarArt.mix(c, 0xFF000000, 0.2F));
      }
   }

   /** Klammern am Fadenkreuz: grün = zuschlagen, gelb = erst wechseln, rot = gerade falsch getroffen. */
   private static void crosshair(GuiGraphicsExtractor g, int sw, int sh, BlazeSolver.State s) {
      if (s.act == BlazeLogic.Act.WAIT && s.pillar == null) {
         return;
      }
      boolean bad = System.currentTimeMillis() - wrongAt < 350L;
      int c = bad ? BAD : actColor(s.act);
      int cx = sw / 2;
      int cy = sh / 2;
      int o = bad ? 9 : 11;
      for (int sx = -1; sx <= 1; sx += 2) {
         for (int sy = -1; sy <= 1; sy += 2) {
            int x = cx + sx * o;
            int y = cy + sy * o;
            g.fill(Math.min(x, x - sx * 5), y, Math.max(x, x - sx * 5) + 1, y + 1, c);
            g.fill(x, Math.min(y, y - sy * 5), x + 1, Math.max(y, y - sy * 5) + 1, c);
         }
      }
   }

   private static void hotbar(GuiGraphicsExtractor g, int sw, int sh, BlazeSolver.State s) {
      BlazeLogic.Att need = s.target == null ? null : s.target.shield.att();
      if (need == null || s.slots[need.dagger] < 0 || s.act == BlazeLogic.Act.HIT) {
         return;
      }
      int x = sw / 2 - 91 + s.slots[need.dagger] * 20;
      int y = sh - 22;
      int a = (int)(150 + 105 * Math.sin(System.currentTimeMillis() / 130.0));
      BarArt.ring(g, x, y, 22, 22, 3, BarArt.alpha(need.color, Math.max(60, Math.min(255, a))));
      BarArt.ring(g, x + 1, y + 1, 20, 20, 2, BarArt.alpha(WARN, Math.max(60, Math.min(255, a))));
   }

   /** Nach dem Kampf: Note, Zeit, falsche Treffer, Wechsel. */
   static void summary(GuiGraphicsExtractor g, Font f, BlazeSolver.State s) {
      String gr = BlazeLogic.grade(s.wrong);
      int c = s.wrong == 0 ? 0xFFFFD23F : s.wrong <= 8 ? OK : WARN;
      int w = 164;
      int x = (W - w) / 2;
      BarArt.rrect(g, x, 8, w, 46, 5, c, BarArt.mix(c, 0xFF10141E, 0.6F));
      BarArt.rrect(g, x + 1, 9, w - 2, 44, 4, 0xF0182031, 0xF00E1320);
      Theme.bigCentered(g, f, "§l" + gr, x + 24, 21, 2.2F, c);
      g.text(f, s.wrong == 0 ? "§lPerfect daggers" : "§lBlaze fight done", x + 48, 14, 0xFFF2F5FA, true);
      g.text(f, "Wrong hits " + s.wrong, x + 48, 26, s.wrong == 0 ? OK : 0xFFF2F5FA, true);
      g.text(f, "Dagger swaps " + s.swaps, x + 48, 37, GREY, true);
   }
}
