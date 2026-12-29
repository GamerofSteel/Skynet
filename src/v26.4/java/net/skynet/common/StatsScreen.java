package net.skynet.common;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.Fmt;
import net.skynet.UiScale;
import net.skynet.gui.StatsPage;
import net.skynet.gui.Theme;

/**
 * Stats-Menü im Look der Modul-Menüs (Chrome: Kopf mit Modul-Leiste, Karten, Fußleiste). Zeigt alle gespeicherten
 * Tracker als Karten in der Farbe ihres Moduls, gemauert in 2–3 Spalten, scrollbar. Daten: {@link StatsPage#build()}.
 */
public class StatsScreen extends Screen {
   private static final int AC = -11930;
   private final List<Hit> hits = new ArrayList<>();
   private final long opened = System.currentTimeMillis();
   private List<StatsPage.Sec> secs = List.of();
   private long builtAt;
   private double scroll;
   private int maxScroll;
   private float f = 1.0F;
   private int W;
   private int H;
   private net.minecraft.client.gui.components.EditBox search;
   private static String query = "";
   /** Profil beim Öffnen geholt (init läuft auch beim Ändern der Fenstergröße) */
   private boolean asked;

   public StatsScreen() {
      super(Component.literal("SkyNet Stats"));
   }

   @Override
   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
      // Suchfeld (Koordinaten im skalierten Raum wie im Music-Menü)
      this.search = new net.minecraft.client.gui.components.EditBox(this.font, 16 + 18, Chrome.TOP + 5, 240, 10, Component.literal("Search"));
      this.search.setBordered(false);
      this.search.setMaxLength(60);
      this.search.setTextColor(-1446409);
      this.search.setHint(Component.literal(Fmt.tr("Stats durchsuchen … (z. B. secrets, fairy, floor 7)", "Search stats … (e.g. secrets, fairy, floor 7)")).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
      this.search.setValue(query);
      this.search.setResponder(q -> {
         query = q;
         this.scroll = 0.0;
      });
      this.addRenderableWidget(this.search);
      this.setInitialFocus(this.search);
      if (!this.asked) {
         this.asked = true;
         net.skynet.Profiles.loadMine(false);
      }
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      Chrome.background(g, this.width, this.height, AC);
   }

   private Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r));
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      long now = System.currentTimeMillis();
      if (now - this.builtAt > 2000L) {
         this.secs = StatsPage.build();
         this.builtAt = now;
      }
      Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - Chrome.ease(this.opened)) * 14.0F);
      int filled = 0;
      for (StatsPage.Sec s : this.secs) {
         if (!s.rows().isEmpty()) {
            filled++;
         }
      }
      Chrome.header(g, this.font, this.W, "stats", net.skynet.common.Chrome.stack(net.minecraft.world.item.Items.WRITABLE_BOOK),
         "Stats", Fmt.tr("Alle Tracker · ein Ort", "All trackers · one place"), AC,
         Fmt.tr("Gespeicherte Werte aller Module §8· §7live, Profil beim Öffnen", "Saved values of every module §8· §7live, profile when opened"),
         new String[][]{{Fmt.tr("Tracker", "Trackers"), filled + "/" + this.secs.size()}},
         mx, my, this.adder());
      Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), null,
         List.<Object[]>of(new Object[]{"Session history", (Runnable)() -> this.minecraft.gui.setScreen(new HistoryScreen(null))},
            new Object[]{"Trophies", (Runnable)() -> this.minecraft.gui.setScreen(net.skynet.slayer.SlayerClient.trophies())},
            new Object[]{"Wrapped", (Runnable)() -> this.minecraft.gui.setScreen(net.skynet.slayer.SlayerClient.wrapped())}), this::onClose);

      // Suchfeld-Rahmen
      Theme.box(g, 16, Chrome.TOP, 262, 18, -16052454, this.search.isFocused() ? Theme.alpha(AC, 170) : -13945515);
      g.text(this.font, "⌕", 22, Chrome.TOP + 5, -10656384, false);
      List<StatsPage.Sec> shown = filter(this.secs, query);
      if (!query.isBlank()) {
         int hitsN = 0;
         for (StatsPage.Sec s : shown) {
            hitsN += s.rows().size();
         }
         g.text(this.font, Fmt.tr(hitsN + " Treffer", hitsN + " matches"), 290, Chrome.TOP + 5, -10656384, false);
      }
      String age = Fmt.tr("Profil: ", "Profile: ") + net.skynet.Profiles.mineLabel();
      Chrome.pill(g, this.font, this.W - 16 - this.font.width(age) - 16, Chrome.TOP, age, false, AC, mx, my, this.adder(),
         () -> net.skynet.Profiles.loadMine(true));
      int top = Chrome.TOP + 26;
      int viewH = this.H - 40 - top;
      int left = 16, gap = 12;
      int cols = this.W >= 900 ? 3 : 2;
      int cw = (this.W - 32 - gap * (cols - 1)) / cols;
      int[] colY = new int[cols];
      this.scroll = Math.max(0.0, Math.min(this.scroll, this.maxScroll));
      g.enableScissor(0, top - 2, this.W, top + viewH);
      for (StatsPage.Sec s : shown) {
         int c = 0;
         for (int i = 1; i < cols; i++) {
            if (colY[i] < colY[c]) {
               c = i;
            }
         }
         int rows = Math.max(1, s.rows().size());
         int ch = 28 + rows * 12 + 6;
         int cx = left + c * (cw + gap);
         int cy = top + colY[c] - (int)this.scroll;
         if (cy + ch > top - 2 && cy < top + viewH) {
            this.card(g, s, cx, cy, cw, ch);
         }
         colY[c] += ch + gap;
      }
      g.disableScissor();
      int used = 0;
      for (int v : colY) {
         used = Math.max(used, v);
      }
      this.maxScroll = Math.max(0, used - viewH);
      Chrome.scrollbar(g, this.W - 8, top, viewH, this.scroll, used, AC);
      if (shown.isEmpty()) {
         g.text(this.font, Fmt.tr("Nichts gefunden", "Nothing found"), 16, top + 4, -10656384, false);
      }
      super.extractRenderState(g);
      g.pose().popMatrix();
   }

   private void card(GuiGraphicsExtractor g, StatsPage.Sec s, int x, int y, int w, int h) {
      int ac = s.color();
      for (String[] m : ModuleTabs.MODS) {
         if (m[0].equals(s.id())) {
            ac = Integer.parseInt(m[2]);
         }
      }
      Chrome.card(g, this.font, x, y, w, h, s.title(), ac);
      int ry = y + 28;
      if (s.rows().isEmpty()) {
         g.text(this.font, Fmt.tr("Noch nichts getrackt", "Nothing tracked yet"), x + 12, ry, -10656384, false);
         return;
      }
      for (StatsPage.Row r : s.rows()) {
         boolean sub = r.label().startsWith("  ");
         String label = sub ? r.label().substring(2) : r.label();
         int lx = x + (sub ? 20 : 12);
         if (sub) {
            g.fill(x + 13, ry + 3, x + 16, ry + 4, Theme.alpha(ac, 160));
         }
         String val = net.skynet.common.Theme.fit(this.font, r.value(), (w - 24) * 2 / 3);
         int vw = this.font.width(val);
         g.text(this.font, net.skynet.common.Theme.fit(this.font, label, x + w - 12 - vw - 8 - lx), lx, ry, sub ? -7892824 : -1446409, false);
         g.text(this.font, val, x + w - 12 - vw, ry, r.color(), false);
         ry += 12;
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent re, boolean doubled) {
      MouseButtonEvent e = new MouseButtonEvent(re.x() * this.f, re.y() * this.f, re.buttonInfo());
      double mx = e.x();
      double my = e.y();
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }
      return super.mouseClicked(e, doubled);
   }

   /** Suche: passt der Bereichstitel, bleibt der ganze Bereich; sonst nur passende Zeilen (Name oder Wert). */
   static List<StatsPage.Sec> filter(List<StatsPage.Sec> secs, String q) {
      if (q == null || q.isBlank()) {
         return secs;
      }
      String[] words = q.toLowerCase(java.util.Locale.ROOT).trim().split("\\s+");
      List<StatsPage.Sec> out = new ArrayList<>();
      for (StatsPage.Sec s : secs) {
         if (matches(s.title(), words)) {
            out.add(s);
            continue;
         }
         List<StatsPage.Row> rows = new ArrayList<>();
         for (StatsPage.Row r : s.rows()) {
            if (matches(r.label() + " " + r.value(), words)) {
               rows.add(r);
            }
         }
         if (!rows.isEmpty()) {
            out.add(new StatsPage.Sec(s.id(), s.icon(), s.color(), s.title(), rows));
         }
      }
      return out;
   }

   private static boolean matches(String text, String[] words) {
      String l = Fmt.stripColor(text).toLowerCase(java.util.Locale.ROOT);
      for (String w : words) {
         if (!l.contains(w)) {
            return false;
         }
      }
      return true;
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.scroll = Math.max(0.0, Math.min(this.maxScroll, this.scroll - v * 30.0));
      return true;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
