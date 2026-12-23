package net.skynet.common;

import net.skynet.gui.Boxes;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.skynet.Fmt;
import net.skynet.UiScale;
import net.skynet.gui.Theme;

/**
 * Gemeinsames „schönes“ Skill-Menü (Mining/Farming/Fishing): Kopf mit Live-Chips, Tabs zwischen den Skills,
 * links Live-Session, Mitte skill-spezifisch, rechts scrollbare Einstellungen. Unterklassen füllen nur Inhalte.
 */
public abstract class SkillScreen extends Screen {
   /** Zuletzt geöffnetes Skill-Menü (für die Kontext-Taste). */
   public static String last = "mining";
   private static final String[] TABS = {"mining", "farming", "fishing", "foraging"};
   protected final List<Hit> hits = new ArrayList<>();
   protected final Screen parent;
   protected float f = 1.0F;
   protected int W;
   protected int H;
   protected int mx;
   protected int my;
   protected List<Component> tip;
   private double setScroll = 0.0;
   private double midScroll = 0.0;
   protected boolean dropsTab = false;
   private int setX, setY, setW, setH, midX, midY, midW, midH;
   private final long opened = System.currentTimeMillis();

   protected SkillScreen(String title, Screen parent) {
      super(Component.literal(title));
      this.parent = parent;
   }

   // ---- von Unterklassen ----
   protected abstract String id();

   protected abstract String name();

   protected abstract String tagline();

   protected abstract int accent();

   protected abstract ItemStack icon();

   protected abstract String status();

   protected abstract String[][] chips();

   protected abstract void left(GuiGraphicsExtractor g, int x, int y, int w, int h);

   /** Mitte (scrollbar); liefert die benutzte Höhe. */
   protected abstract int middle(GuiGraphicsExtractor g, int x, int y, int w);

   protected abstract String middleTitle();

   protected abstract void settings(Opts o);

   protected abstract void resetSession();

   protected abstract void particles(GuiGraphicsExtractor g, long now, Random r);

   public static Screen open(String id, Screen parent) {
      last = id;
      return switch (id) {
         case "farming" -> new net.skynet.farming.FarmingScreen(parent);
         case "fishing" -> new net.skynet.fishing.FishingScreen(parent);
         case "foraging" -> new net.skynet.foraging.ForagingScreen(parent);
         default -> new net.skynet.mining.MiningScreen(parent);
      };
   }

   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void extractBackground(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, -200865520);
      long now = System.currentTimeMillis();
      int a = accent();
      float pu = (float)(0.5 + 0.5 * Math.sin(now / 1400.0));
      g.fillGradient(0, 0, this.width, this.height / 3, Theme.alpha(a, (int)(22 + 14 * pu)), Theme.alpha(a, 0));
      g.fillGradient(0, this.height * 2 / 3, this.width, this.height, Theme.alpha(a, 0), Theme.alpha(a, 18));
      particles(g, now, new Random(7L));
      // (eigene Skill-Partikel; die anderen Modul-Menüs nutzen Chrome.background)
   }

   // ---- Bausteine ----
   protected boolean over(int x, int y, int w, int h) {
      return this.mx >= x && this.mx < x + w && this.my >= y && this.my < y + h;
   }

   protected int pill(GuiGraphicsExtractor g, int x, int y, String label, boolean primary, Runnable r) {
      int w = this.font.width(label) + 16;
      boolean hov = over(x, y, w, 18);
      if (primary) {
         Theme.round(g, x, y, w, 18, hov ? Theme.mix(accent(), -1, 0.3F) : accent());
      } else {
         Theme.box(g, x, y, w, 18, hov ? -14735552 : -15393746, hov ? Theme.alpha(accent(), 170) : -13945515);
      }
      g.text(this.font, label, x + 8, y + 5, primary ? -16316145 : (hov ? -1446409 : -7892824), false);
      this.hits.add(new Hit(x, y, w, 18, r));
      return w;
   }

   protected void card(GuiGraphicsExtractor g, int x, int y, int w, int h, String title) {
      Chrome.card(g, this.font, x, y, w, h, title, accent());
   }

   /** Große Kennzahl-Kachel mit animiertem Zählerglanz. */
   protected void tile(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, String value, int color) {
      boolean hov = over(x, y, w, h);
      Theme.box(g, x, y, w, h, hov ? -15393746 : Theme.alpha(-15393746, 190), Theme.alpha(color, hov ? 200 : 110));
      g.fillGradient(x + 1, y + 1, x + w - 1, y + h / 2, Theme.alpha(color, 26), Theme.alpha(color, 0));
      g.text(this.font, label, x + 7, y + 6, -7892824, false);
      float sc = Math.min(1.8F, Math.max(1.0F, (w - 14) / (float)Math.max(1, this.font.width(value))));
      sc = Math.min(sc, (h - 18) / 9.0F);
      Theme.big(g, this.font, value, x + 7, y + h - 6 - (int)(8 * sc), Math.max(1.0F, sc), color);
   }

   /** Zeile: links Text, rechts Wert. */
   protected void row(GuiGraphicsExtractor g, int x, int y, int w, String l, String r, int rc) {
      int rw = this.font.width(r);
      g.text(this.font, net.skynet.common.Theme.fit(this.font, l, w - rw - 8), x, y, -1446409, false);
      g.text(this.font, r, x + w - rw, y, rc, false);
   }

   /** Fortschrittsbalken 0..1. */
   protected void bar(GuiGraphicsExtractor g, int x, int y, int w, float p, int color) {
      Theme.rrect(g, x, y, w, 4, 2, -14735552);
      int fw = Math.max(3, (int)(w * Math.max(0.0F, Math.min(1.0F, p))));
      Theme.rrect(g, x, y, fw, 4, 2, color, Theme.mix(color, -16777216, 0.3F));
   }

   // ---- Einstellungen ----
   private static final int[] PALETTE = {0x40C4FF, 0x55FF55, 0xFFD23F, 0xFF8A3D, 0xFF5555, 0xFF6BD6, 0xB07CFF, 0xFFFFFF};
   public final class Opts {
      private final GuiGraphicsExtractor g;
      private final int x;
      private final int w;
      int y;

      Opts(GuiGraphicsExtractor g, int x, int y, int w) {
         this.g = g;
         this.x = x;
         this.y = y;
         this.w = w;
      }

      public void head(String t) {
         this.y += 4;
         this.g.text(SkillScreen.this.font, "§l" + t, this.x, this.y, accent(), false);
         this.g.fill(this.x, this.y + 11, this.x + this.w, this.y + 12, Theme.alpha(accent(), 70));
         this.y += 16;
      }

      public void toggle(String label, String desc, boolean on, Runnable flip, Runnable save) {
         boolean hov = over(this.x, this.y, this.w, 18) && inSettings();
         Theme.box(this.g, this.x, this.y, this.w, 18, hov ? -15393746 : -15789022, on ? Theme.alpha(accent(), 140) : -14735552);
         int sx = this.x + this.w - 26;
         Theme.rrect(this.g, sx, this.y + 5, 20, 8, 4, on ? Theme.alpha(accent(), 220) : -13945515);
         Theme.rrect(this.g, on ? sx + 12 : sx, this.y + 4, 10, 10, 5, on ? -1 : -7892824);
         this.g.text(SkillScreen.this.font, net.skynet.common.Theme.fit(SkillScreen.this.font, label, this.w - 36), this.x + 7, this.y + 5, on ? -1446409 : -7892824, false);
         if (inSettings()) {
            SkillScreen.this.hits.add(new Hit(this.x, this.y, this.w, 18, () -> {
               flip.run();
               save.run();
               Fx.sound("ui.button.click", on ? 0.8F : 1.3F, 0.4F);
            }));
            if (hov && desc != null) {
               SkillScreen.this.tip = List.of(Component.literal(label).withColor(accent()), Component.literal("§7" + desc));
            }
         }
         this.y += 21;
      }

      public void stepper(String label, String desc, Supplier<String> val, Runnable minus, Runnable plus, Runnable save) {
         boolean hov = over(this.x, this.y, this.w, 18) && inSettings();
         Theme.box(this.g, this.x, this.y, this.w, 18, hov ? -15393746 : -15789022, -14735552);
         this.g.text(SkillScreen.this.font, net.skynet.common.Theme.fit(SkillScreen.this.font, label, this.w - 90), this.x + 7, this.y + 5, -1446409, false);
         String v = val.get();
         int bx = this.x + this.w - 16;
         btn(bx, "+", () -> {
            plus.run();
            save.run();
         });
         int vw = Math.max(34, SkillScreen.this.font.width(v) + 6);
         this.g.text(SkillScreen.this.font, v, bx - 2 - vw / 2 - SkillScreen.this.font.width(v) / 2, this.y + 5, Theme.mix(accent(), -1, 0.35F), false);
         btn(bx - vw - 16, "−", () -> {
            minus.run();
            save.run();
         });
         if (hov && desc != null) {
            SkillScreen.this.tip = List.of(Component.literal(label).withColor(accent()), Component.literal("§7" + desc));
         }
         this.y += 21;
      }

      private void btn(int bx, String s, Runnable r) {
         boolean hov = over(bx, this.y + 2, 14, 14) && inSettings();
         Theme.box(this.g, bx, this.y + 2, 14, 14, hov ? Theme.alpha(accent(), 120) : -15393746, -13945515);
         this.g.text(SkillScreen.this.font, s, bx + 7 - SkillScreen.this.font.width(s) / 2, this.y + 5, -1446409, false);
         if (inSettings()) {
            SkillScreen.this.hits.add(new Hit(bx, this.y + 2, 14, 14, () -> {
               r.run();
               Fx.sound("ui.button.click", 1.5F, 0.3F);
            }));
         }
      }

      /** Farbwahl: feste Farben und ein Regenbogen-Streifen für alles dazwischen. */
      public void color(String label, Supplier<Integer> val, java.util.function.IntConsumer set, Runnable save) {
         Theme.box(this.g, this.x, this.y, this.w, 36, -15789022, -14735552);
         int cur = 0xFF000000 | val.get();
         this.g.text(SkillScreen.this.font, label, this.x + 7, this.y + 6, -1446409, false);
         Theme.box(this.g, this.x + this.w - 26, this.y + 4, 20, 11, cur, -1);
         int n = PALETTE.length;
         int sx = this.x + 40;
         int step = Math.max(8, Math.min(15, (this.w - 72) / n));
         for (int i = 0; i < n; i++) {
            int c = PALETTE[i];
            boolean sel = (cur & 0xFFFFFF) == c;
            Theme.box(this.g, sx + i * step, this.y + 4, step - 2, 11, 0xFF000000 | c, sel ? -1 : -13945515);
            this.pick(sx + i * step, this.y + 4, step - 2, 11, () -> c, set, save);
         }
         int hx = this.x + 7;
         int hw = this.w - 14;
         for (int i = 0; i < hw; i++) {
            Boxes.add(hx + i, this.y + 21, hx + i + 1, this.y + 30, 0xFF000000 | java.awt.Color.HSBtoRGB(i / (float)hw, 0.8F, 1.0F));
         }
         Boxes.flush(this.g);
         this.pick(hx, this.y + 21, hw, 9, () -> java.awt.Color.HSBtoRGB(Math.max(0, Math.min(hw - 1, SkillScreen.this.mx - hx)) / (float)hw, 0.8F, 1.0F) & 0xFFFFFF, set, save);
         this.y += 39;
      }

      private void pick(int px, int py, int pw, int ph, Supplier<Integer> c, java.util.function.IntConsumer set, Runnable save) {
         if (inSettings()) {
            SkillScreen.this.hits.add(new Hit(px, py, pw, ph, () -> {
               set.accept(c.get());
               save.run();
               Fx.sound("ui.button.click", 1.4F, 0.3F);
            }));
         }
      }

      /** Aktions-Knopf über die ganze Breite. */
      public void button(String label, String desc, Runnable r) {
         boolean hov = over(this.x, this.y, this.w, 18) && inSettings();
         Theme.box(this.g, this.x, this.y, this.w, 18, hov ? Theme.alpha(accent(), 150) : Theme.alpha(accent(), 70), accent());
         int lw = SkillScreen.this.font.width(label);
         this.g.text(SkillScreen.this.font, label, this.x + this.w / 2 - lw / 2, this.y + 5, hov ? -1 : -1446409, false);
         if (inSettings()) {
            SkillScreen.this.hits.add(new Hit(this.x, this.y, this.w, 18, r));
            if (hov && desc != null) {
               SkillScreen.this.tip = List.of(Component.literal(label).withColor(accent()), Component.literal("§7" + desc));
            }
         }
         this.y += 21;
      }

      public void note(String s) {
         this.g.text(SkillScreen.this.font, net.skynet.common.Theme.fit(SkillScreen.this.font, s, this.w), this.x, this.y + 2, -10656384, false);
         this.y += 13;
      }
   }

   private boolean inSettings() {
      return this.mx >= this.setX && this.mx < this.setX + this.setW && this.my >= this.setY && this.my < this.setY + this.setH;
   }

   public static int clampI(int v, int lo, int hi) {
      return Math.max(lo, Math.min(hi, v));
   }

   public static final String[] RAR = {"Common", "Uncommon", "Rare", "Epic", "Legendary", "Mythic"};

   // ---- Aufbau ----
   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      this.mx = (int)(rmx * this.f);
      this.my = (int)(rmy * this.f);
      this.hits.clear();
      this.tip = null;
      long now = System.currentTimeMillis();
      float in = Math.min(1.0F, (now - this.opened) / 260.0F);
      float ease = 1.0F - (1.0F - in) * (1.0F - in) * (1.0F - in);
      g.pose().pushMatrix();
      g.pose().scale(1.0F / this.f, 1.0F / this.f);
      g.pose().translate(0.0F, (1.0F - ease) * 14.0F);
      int ac = accent();

      // Kopf (gemeinsam mit allen Modul-Menüs)
      Chrome.header(g, this.font, this.W, id(), icon(), name(), tagline(), ac, status(), chips(), this.mx, this.my,
         (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r)));
      int top = 82;
      int bottom = this.H - 40;
      int ch = bottom - top;
      int leftW = Math.max(230, (int)(this.W * 0.30));
      int rightW = Math.max(220, (int)(this.W * 0.27));
      int midW = this.W - 32 - leftW - rightW - 24;
      int lx = 16;
      int mxx = lx + leftW + 12;
      int rx = mxx + midW + 12;

      card(g, lx, top, leftW, ch, Fmt.tr("Live-Session", "Live session"));
      left(g, lx + 10, top + 24, leftW - 20, ch - 32);

      card(g, mxx, top, midW, ch, this.dropsTab ? "Drops" : middleTitle());
      // Umschalter in der Kartenkopfzeile: Übersicht | Drops
      int sx2 = mxx + midW - 8;
      for (int i = 1; i >= 0; i--) {
         String lab = i == 0 ? Fmt.tr("Übersicht", "Overview") : "Drops";
         int tw = this.font.width(lab) + 12;
         sx2 -= tw;
         boolean sel = (i == 1) == this.dropsTab;
         boolean hov = over(sx2, top + 5, tw, 14);
         Theme.box(g, sx2, top + 5, tw, 14, sel ? Theme.alpha(ac, 200) : (hov ? -14735552 : -15393746), sel ? ac : -13945515);
         g.text(this.font, lab, sx2 + 6, top + 8, sel ? -16316145 : -1446409, false);
         boolean toDrops = i == 1;
         if (!sel) {
            this.hits.add(new Hit(sx2, top + 5, tw, 14, () -> {
               this.dropsTab = toDrops;
               this.midScroll = 0.0;
            }));
         }
         sx2 -= 4;
      }
      this.midX = mxx;
      this.midY = top + 22;
      this.midW = midW;
      this.midH = ch - 26;
      g.enableScissor(mxx + 2, this.midY, mxx + midW - 2, this.midY + this.midH);
      int used = this.dropsTab
         ? drops(g, mxx + 10, this.midY + 2 - (int)this.midScroll, midW - 20)
         : middle(g, mxx + 10, this.midY + 2 - (int)this.midScroll, midW - 20);
      g.disableScissor();
      this.midScroll = Math.max(0.0, Math.min(this.midScroll, Math.max(0, used - this.midH + 6)));
      scrollbar(g, mxx + midW - 5, this.midY, this.midH, this.midScroll, used);

      card(g, rx, top, rightW, ch, Fmt.tr("Einstellungen", "Settings"));
      this.setX = rx;
      this.setY = top + 22;
      this.setW = rightW;
      this.setH = ch - 26;
      g.enableScissor(rx + 2, this.setY, rx + rightW - 2, this.setY + this.setH);
      Opts o = new Opts(g, rx + 10, this.setY + 2 - (int)this.setScroll, rightW - 24);
      settings(o);
      g.disableScissor();
      int setUsed = o.y + (int)this.setScroll - this.setY;
      this.setScroll = Math.max(0.0, Math.min(this.setScroll, Math.max(0, setUsed - this.setH + 6)));
      scrollbar(g, rx + rightW - 5, this.setY, this.setH, this.setScroll, setUsed);

      // Fußleiste
      List<Object[]> extra = new ArrayList<>();
      extra.add(new Object[]{Fmt.tr("↺ Session zurücksetzen", "↺ Reset session"), (Runnable)() -> {
         resetSession();
         Fx.sound("block.note_block.bass", 0.8F, 0.5F);
      }});
      extra.add(new Object[]{Fmt.tr("✥ Fenster verschieben", "✥ Move window"), (Runnable)() -> this.minecraft.gui.setScreen(new HudMoveScreen(this, id()))});
      Chrome.footer(g, this.font, this.W, this.H, ac, this.mx, this.my, (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r)), id(), extra, this::onClose);

      if (this.tip != null) {
         g.setComponentTooltipForNextFrame(this.font, this.tip, rmx, rmy);
      }
      g.pose().popMatrix();
   }

   /** Drop-Übersicht (Lebenszeit + Session) aus {@link DropLog}. */
   protected int drops(GuiGraphicsExtractor g, int x, int y, int w) {
      int y0 = y;
      java.util.Map<String, DropLog.Entry> m = DropLog.map(id());
      java.util.Map<String, Long> ses = DropLog.SESSION.getOrDefault(id(), java.util.Map.of());
      List<DropLog.Entry> es = new ArrayList<>(m.values());
      es.sort((a, b) -> Long.compare(b.last, a.last));
      double total = 0.0;
      long cnt = 0L;
      for (DropLog.Entry e : es) {
         double p = ItemSession.price(e.name);
         if (!Double.isNaN(p)) {
            total += p * e.count;
         }
         cnt += e.count;
      }
      int tw = (w - 6) / 2;
      tile(g, x, y, tw, 36, Fmt.tr("Drops (Lebenszeit)", "Drops (lifetime)"), ItemSession.num(cnt), accent());
      tile(g, x + tw + 6, y, tw, 36, Fmt.tr("Wert", "Value"), ItemSession.coinsFmt(total), -10390);
      y += 44;
      if (es.isEmpty()) {
         g.text(this.font, Fmt.tr("§8Noch keine Drops – RARE DROP!, PET DROP! und", "§8No drops yet – RARE DROP!, PET DROP! and"), x, y, -1, false);
         g.text(this.font, Fmt.tr("§8Treasure-Fänge erscheinen hier automatisch.", "§8treasure catches show up here automatically."), x, y + 11, -1, false);
         return 70;
      }
      g.text(this.font, Fmt.tr("§7DROP                              ANZAHL      WERT", "§7DROP                              COUNT       VALUE"), x, y, -7892824, false);
      y += 12;
      long now = System.currentTimeMillis();
      for (DropLog.Entry e : es) {
         boolean hov = over(x - 4, y - 3, w + 8, 15);
         if (now - e.last < 60_000L) {
            g.fill(x - 4, y - 3, x + w + 4, y + 12, Theme.alpha(-10390, (int)(18 + 12 * Math.sin(now / 250.0))));
         }
         if (hov) {
            g.fill(x - 4, y - 3, x + w + 4, y + 12, Theme.alpha(accent(), 30));
            long ago = (now - e.last) / 60_000L;
            this.tip = List.of(
               Component.literal(DropLog.color(e.tier) + e.name),
               Component.literal("§7" + e.tier + " §8· " + Fmt.tr("zuletzt vor ", "last ") + (ago < 60 ? ago + " min" : ago / 60 + " h") + Fmt.tr("", " ago"))
            );
         }
         long s = ses.getOrDefault(e.name, 0L);
         g.text(this.font, net.skynet.common.Theme.fit(this.font, DropLog.color(e.tier) + e.name, w - 120), x, y, -1, false);
         g.text(this.font, "§f" + ItemSession.num(e.count) + (s > 0 ? " §a+" + s : ""), x + w - 112, y, -1, false);
         double p = ItemSession.price(e.name);
         String v = Double.isNaN(p) ? "§8–" : "§6" + ItemSession.coinsFmt(p * e.count);
         g.text(this.font, v, x + w - this.font.width(v), y, -1, false);
         y += 15;
      }
      return y - y0 + 4;
   }

   private void scrollbar(GuiGraphicsExtractor g, int x, int y, int h, double scroll, int used) {
      if (used > h) {
         int th = Math.max(16, h * h / used);
         int ty = y + (int)((h - th) * (scroll / Math.max(1, used - h)));
         g.fill(x, y, x + 2, y + h, Theme.alpha(-1, 20));
         g.fill(x, ty, x + 2, ty + th, Theme.alpha(accent(), 200));
      }
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      double x = e.x() * this.f;
      double y = e.y() * this.f;
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (x >= h.x() && x < h.x() + h.w() && y >= h.y() && y < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }
      return super.mouseClicked(e, doubled);
   }

   /** ESC oder die eigene Menü-Taste schließt immer (auch wenn ein anderes Mod-Overlay Tasten abfängt). */
   public boolean keyPressed(net.minecraft.client.input.KeyEvent e) {
      if (e.key() == InputConstants.KEY_ESCAPE) {
         this.onClose();
         return true;
      }
      for (net.minecraft.client.KeyMapping km : this.minecraft.options.keyMappings) {
         if (km.getName().equals("key.skynet_" + id() + ".open") && !km.isUnbound() && km.matches(e)) {
            this.onClose();
            return true;
         }
      }
      return super.keyPressed(e);
   }

   public boolean shouldCloseOnEsc() {
      return true;
   }

   public boolean mouseScrolled(double x, double y, double h, double v) {
      double sx = x * this.f;
      double sy = y * this.f;
      if (sx >= this.setX && sx < this.setX + this.setW && sy >= this.setY && sy < this.setY + this.setH) {
         this.setScroll -= v * 24.0;
      } else if (sx >= this.midX && sx < this.midX + this.midW && sy >= this.midY && sy < this.midY + this.midH) {
         this.midScroll -= v * 24.0;
      }
      this.setScroll = Math.max(0.0, this.setScroll);
      this.midScroll = Math.max(0.0, this.midScroll);
      return true;
   }

   public record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
