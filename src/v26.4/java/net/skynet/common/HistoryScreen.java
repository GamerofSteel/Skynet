package net.skynet.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.UiScale;
import net.skynet.gui.Theme;

/** Verlauf aller Sessions: Coins je Tag, Vergleich der Methoden, Liste mit Kurve und Abstand zum eigenen Schnitt. */
public class HistoryScreen extends Screen {
   private static final int AC = 0xFFFFD166;
   private static final String[] RANGES = {"7 days", "14 days", "30 days", "All"};
   private static final int[] DAYS = {7, 14, 30, 3650};
   private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
   private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
   private static int range = 1;

   private final List<Hit> hits = new ArrayList<>();
   private final long opened = System.currentTimeMillis();
   private String only;
   private float f = 1.0F;
   private int W;
   private int H;
   private double scroll;
   private int maxScroll;
   private History.Entry ask;

   /** only = Session-ID oder null für alle */
   public HistoryScreen(String only) {
      super(Component.literal("SkyNet History"));
      this.only = only;
   }

   @Override
   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      Chrome.background(g, this.width, this.height, AC);
   }

   private Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r));
   }

   private static int color(String id) {
      if (id.equals("zealot")) {
         return 0xFFFFC020;
      }
      for (String[] m : ModuleTabs.MODS) {
         if (m[0].equals(id)) {
            return Integer.parseInt(m[2]);
         }
      }
      return AC;
   }

   static String title(String id, String name) {
      return !name.isEmpty() ? name : id.equals("zealot") ? "Zealots" : Character.toUpperCase(id.charAt(0)) + id.substring(1);
   }

   private static LocalDate day(long t) {
      return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate();
   }

   private static String amount(History.Entry e, double v) {
      return History.byCount(e.id) ? ItemSession.num(v) + " " + History.unit(e.id) : ItemSession.coinsFmt(v);
   }

   static String span(long ms) {
      long m = ms / 60_000L;
      return m < 60 ? m + "m" : m / 60 + "h " + m % 60 + "m";
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - Chrome.ease(this.opened)) * 14.0F);
      LocalDate today = LocalDate.now();
      long since = range == 3 ? 0L : today.minusDays(DAYS[range] - 1L).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
      List<History.Entry> every = History.list(null, since);
      Set<String> kinds = new LinkedHashSet<>();
      for (String id : new String[]{"mining", "farming", "foraging", "hunting", "fishing", "slayer", "zealot", "diana", "money"}) {
         if (id.equals(this.only) || every.stream().anyMatch(e -> e.id.equals(id))) {
            kinds.add(id);
         }
      }
      List<History.Entry> l = this.only == null ? every : every.stream().filter(e -> e.id.equals(this.only)).toList();
      double coins = 0.0;
      long ms = 0L;
      for (History.Entry e : l) {
         coins += this.counted(e) ? e.coins : 0.0;
         ms += e.ms;
      }
      Chrome.header(g, this.font, this.W, "stats", Chrome.stack(net.minecraft.world.item.Items.CLOCK), "History", "Every session · side by side", AC,
         "Sessions of 3 minutes and more are kept, §7also after a restart", new String[][]{{"Sessions", String.valueOf(l.size())}, {"Active", span(ms)}, {"Coins", ItemSession.coinsFmt(coins)}},
         mx, my, this.adder());
      Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), null,
         List.<Object[]>of(new Object[]{"← Stats", (Runnable)() -> this.minecraft.gui.setScreen(new StatsScreen())}), this::onClose);

      int x = 16;
      x += this.tab(g, x, Chrome.TOP, "All", this.only == null, AC, mx, my, () -> this.pick(null));
      for (String id : kinds) {
         x += this.tab(g, x, Chrome.TOP, title(id, ""), id.equals(this.only), color(id), mx, my, () -> this.pick(id));
      }
      int rx = this.W - 16;
      for (int i = RANGES.length - 1; i >= 0; i--) {
         int k = i;
         rx -= this.font.width(RANGES[i]) + 15;
         this.tab(g, rx, Chrome.TOP, RANGES[i], i == range, AC, mx, my, () -> {
            range = k;
            this.scroll = 0.0;
         });
      }
      int top = Chrome.TOP + 24, bottom = this.H - 40;
      if (l.isEmpty()) {
         Chrome.card(g, this.font, 16, top, this.W - 32, 60, "Nothing here yet", AC);
         g.text(this.font, "Start mining, farming, fishing, a slayer … and your sessions show up here.", 28, top + 32, 0xFFB8C0D0, false);
      } else {
         int half = Math.min(150, (bottom - top - 12) * 2 / 5);
         int lw = (this.W - 44) * 3 / 5;
         this.days(g, l, today, 16, top, lw, half, mx, my);
         this.methods(g, l, 28 + lw, top, this.W - 44 - lw, half);
         this.table(g, l, today, 16, top + half + 12, this.W - 32, bottom - top - half - 12, mx, my);
      }
      super.extractRenderState(g);
      g.pose().popMatrix();
   }

   /** Money zählt oft dasselbe wie Mining, Farming … → in der Summe über alles nur, wenn es allein ausgewählt ist */
   private boolean counted(History.Entry e) {
      return this.only != null || !e.id.equals("money");
   }

   private void pick(String id) {
      this.only = id;
      this.scroll = 0.0;
      this.ask = null;
   }

   private int tab(GuiGraphicsExtractor g, int x, int y, String s, boolean sel, int ac, int mx, int my, Runnable r) {
      int w = this.font.width(s) + 12;
      boolean hov = mx >= x && mx < x + w && my >= y && my < y + 16;
      Theme.box(g, x, y, w, 16, sel ? Theme.alpha(ac, 210) : hov ? Theme.alpha(ac, 70) : -15393746, sel || hov ? ac : -13945515);
      g.text(this.font, s, x + 6, y + 4, sel ? 0xFF10141E : 0xFFD8DEEA, false);
      this.adder().add(x, y, w, 16, () -> {
         r.run();
         Fx.sound("ui.button.click", 1.3F, 0.3F);
      });
      return w + 3;
   }

   private boolean count() {
      return this.only != null && History.byCount(this.only);
   }

   private void days(GuiGraphicsExtractor g, List<History.Entry> l, LocalDate today, int x, int y, int w, int h, int mx, int my) {
      boolean cnt = this.count();
      Chrome.card(g, this.font, x, y, w, h, (cnt ? History.unit(this.only) : "Coins") + " per day", this.only == null ? AC : color(this.only));
      LocalDate first = range == 3 ? day(l.get(l.size() - 1).to) : today.minusDays(DAYS[range] - 1L);
      int n = (int)Math.max(7, Math.min(60, java.time.temporal.ChronoUnit.DAYS.between(first, today) + 1));
      LocalDate start = today.minusDays(n - 1L);
      List<Map<String, Double>> v = new ArrayList<>();
      for (int i = 0; i < n; i++) {
         v.add(new LinkedHashMap<>());
      }
      for (History.Entry e : l) {
         int i = (int)java.time.temporal.ChronoUnit.DAYS.between(start, day(e.to));
         double val = cnt ? e.count : e.coins;
         if (i >= 0 && i < n && val > 0.0 && this.counted(e)) {
            v.get(i).merge(e.id, val, Double::sum);
         }
      }
      double max = 1.0;
      for (Map<String, Double> m : v) {
         max = Math.max(max, m.values().stream().mapToDouble(Double::doubleValue).sum());
      }
      int cx = x + 46, cw = w - 58, cy = y + 26, ch = h - 42;
      for (int i = 0; i <= 2; i++) {
         int ly = cy + ch - ch * i / 2;
         g.fill(cx, ly, cx + cw, ly + 1, 0x22FFFFFF);
         String s = i == 0 ? "0" : cnt ? ItemSession.num(max * i / 2) : ItemSession.coinsFmt(max * i / 2);
         g.text(this.font, s, cx - 5 - this.font.width(s), ly - 4, 0xFF7C869C, false);
      }
      float ease = Chrome.ease(this.opened);
      int hover = -1;
      for (int i = 0; i < n; i++) {
         int bx = cx + cw * i / n, bw = Math.max(2, cx + cw * (i + 1) / n - bx - Math.max(1, cw / n / 5));
         boolean hov = mx >= bx && mx < bx + bw + 1 && my >= cy - 4 && my < cy + ch + 12;
         if (hov) {
            hover = i;
            g.fill(bx - 1, cy - 4, bx + bw + 1, cy + ch, 0x18FFFFFF);
         }
         int by = cy + ch;
         for (Map.Entry<String, Double> e : v.get(i).entrySet()) {
            int bh = Math.max(1, (int)Math.round(e.getValue() / max * ch * ease));
            int c = color(e.getKey());
            g.fillGradient(bx, by - bh, bx + bw, by, Theme.mix(c, -1, hov ? 0.35F : 0.15F), Theme.alpha(c, 170));
            by -= bh;
         }
         LocalDate d = start.plusDays(i);
         int every = Math.max(1, (int)Math.ceil(26.0 / Math.max(1.0, (double)cw / n)));
         if ((n - 1 - i) % every == 0) {
            String s = d.getDayOfMonth() + "." + d.getMonthValue();
            g.text(this.font, s, bx + bw / 2 - this.font.width(s) / 2, cy + ch + 4, i == n - 1 ? 0xFFE8ECF4 : 0xFF7C869C, false);
         }
      }
      if (hover >= 0 && !v.get(hover).isEmpty()) {
         List<String> t = new ArrayList<>();
         t.add("§f" + DAY.format(start.plusDays(hover)));
         v.get(hover).entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed())
            .forEach(e -> t.add("§7" + title(e.getKey(), "") + " §6" + (cnt ? ItemSession.num(e.getValue()) : ItemSession.coinsFmt(e.getValue()))));
         this.tip(g, t, mx, my);
      }
   }

   private void tip(GuiGraphicsExtractor g, List<String> t, int mx, int my) {
      int w = 0;
      for (String s : t) {
         w = Math.max(w, this.font.width(s));
      }
      int x = Math.min(mx + 10, this.W - w - 14), y = my + 8;
      g.nextStratum();
      Theme.box(g, x, y, w + 10, t.size() * 11 + 6, 0xF010141E, Theme.alpha(AC, 170));
      for (int i = 0; i < t.size(); i++) {
         g.text(this.font, t.get(i), x + 5, y + 4 + i * 11, -1, false);
      }
   }

   /** Je Art (Money: je Methode) der Schnitt pro Stunde, beste oben */
   private void methods(GuiGraphicsExtractor g, List<History.Entry> l, int x, int y, int w, int h) {
      boolean cnt = this.count();
      Chrome.card(g, this.font, x, y, w, h, "Average per hour", AC);
      Map<String, double[]> m = new LinkedHashMap<>();
      Map<String, String> ids = new LinkedHashMap<>();
      for (History.Entry e : l) {
         if (this.only == null && History.byCount(e.id)) {
            continue; // Stückzahlen lassen sich nicht mit Coins vergleichen
         }
         String t = title(e.id, e.name);
         double[] a = m.computeIfAbsent(t, k -> new double[3]);
         a[0] += e.value();
         a[1] += e.ms;
         a[2] = Math.max(a[2], e.ms >= 10 * 60_000L ? e.perHour() : 0.0);
         ids.put(t, e.id);
      }
      List<Map.Entry<String, double[]>> s = new ArrayList<>(m.entrySet());
      s.sort(Comparator.comparingDouble(e -> -e.getValue()[0] / Math.max(1.0, e.getValue()[1])));
      if (s.isEmpty()) {
         g.text(this.font, "Pick a session type above", x + 12, y + 30, 0xFF7C869C, false);
         return;
      }
      double top = 0.0;
      for (Map.Entry<String, double[]> e : s) {
         top = Math.max(top, Math.max(e.getValue()[2], e.getValue()[0] / Math.max(1.0, e.getValue()[1]) * 3_600_000.0));
      }
      int ry = y + 26, rowH = 22;
      for (Map.Entry<String, double[]> e : s) {
         if (ry + rowH > y + h) {
            break;
         }
         double[] a = e.getValue();
         double avg = a[0] / Math.max(1.0, a[1]) * 3_600_000.0;
         int c = color(ids.get(e.getKey()));
         String val = (cnt ? ItemSession.num(avg) : ItemSession.coinsFmt(avg)) + "/h";
         String best = a[2] > 0.0 ? "best " + (cnt ? ItemSession.num(a[2]) : ItemSession.coinsFmt(a[2])) + "  " : "";
         int vw = this.font.width(val);
         int bw = this.font.width(best);
         boolean room = w - 24 - vw - bw > 70;
         g.text(this.font, val, x + w - 12 - vw, ry, 0xFFFFD166, false);
         if (room) {
            g.text(this.font, best, x + w - 12 - vw - bw, ry, 0xFF7C869C, false);
         }
         g.text(this.font, net.skynet.common.Theme.fit(this.font, e.getKey(), w - 30 - vw - (room ? bw : 0)), x + 12, ry, 0xFFE8ECF4, false);
         int full = w - 24;
         g.fill(x + 12, ry + 11, x + 12 + full, ry + 15, 0xFF1C2433);
         int b = (int)Math.round(full * Math.max(0.0, a[2] / top));
         g.fill(x + 12, ry + 11, x + 12 + b, ry + 15, Theme.alpha(c, 70));
         g.fill(x + 12, ry + 11, x + 12 + (int)Math.round(full * Math.max(0.0, avg / top) * Chrome.ease(this.opened)), ry + 15, c);
         ry += rowH;
      }
   }

   private void table(GuiGraphicsExtractor g, List<History.Entry> l, LocalDate today, int x, int y, int w, int h, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, "Sessions", this.only == null ? AC : color(this.only));
      int top = y + 24, viewH = h - 28, rowH = 24;
      this.maxScroll = Math.max(0, l.size() * rowH - viewH);
      this.scroll = Math.max(0.0, Math.min(this.scroll, this.maxScroll));
      g.enableScissor(x, top, x + w, top + viewH);
      for (int i = 0; i < l.size(); i++) {
         int ry = top + i * rowH - (int)this.scroll;
         if (ry + rowH < top || ry > top + viewH) {
            continue;
         }
         History.Entry e = l.get(i);
         boolean hov = mx >= x + 6 && mx < x + w - 12 && my >= Math.max(top, ry) && my < Math.min(top + viewH, ry + rowH - 2);
         int c = color(e.id);
         g.fill(x + 6, ry, x + w - 12, ry + rowH - 2, hov ? 0x20FFFFFF : 0x0CFFFFFF);
         g.fill(x + 6, ry, x + 8, ry + rowH - 2, c);
         LocalDate d = day(e.to);
         String when = d.equals(today) ? "Today" : d.equals(today.minusDays(1)) ? "Yesterday" : DAY.format(d);
         g.text(this.font, net.skynet.common.Theme.fit(this.font, title(e.id, e.name), 110), x + 14, ry + 2, 0xFFE8ECF4, false);
         g.text(this.font, when + " " + TIME.format(Instant.ofEpochMilli(e.from).atZone(ZoneId.systemDefault())), x + 14, ry + 12, 0xFF7C869C, false);
         int px = x + 134;
         g.text(this.font, span(e.ms), px, ry + 7, 0xFFB8C0D0, false);
         g.text(this.font, amount(e, e.value()), px + 52, ry + 7, 0xFFE8ECF4, false);
         g.text(this.font, (History.byCount(e.id) ? ItemSession.num(e.perHour()) : ItemSession.coinsFmt(e.perHour())) + "/h", px + 138, ry + 7, 0xFFFFD166, false);
         double avg = History.average(e);
         if (!Double.isNaN(avg)) {
            long p = Math.round((e.perHour() / avg - 1.0) * 100.0);
            g.text(this.font, (p >= 0 ? "▲ " : "▼ ") + Math.abs(p) + "%", px + 208, ry + 7, p >= 0 ? 0xFF55FF8A : 0xFFFF7A6A, false);
         }
         int gx = px + 254, gw = x + w - 74 - gx;
         if (gw > 40) {
            curve(g, e, gx, ry + 2, gw, rowH - 6, c);
         }
         if (History.live(e)) {
            g.text(this.font, "● live", x + w - 62, ry + 7, 0xFF55FF8A, false);
         } else if (hov || this.ask == e) {
            boolean sure = this.ask == e;
            String s = sure ? "Delete?" : "✕";
            int bx = x + w - 20 - this.font.width(s);
            g.text(this.font, s, bx, ry + 7, sure ? 0xFFFF6A6A : 0xFF9AA4B8, false);
            this.adder().add(bx - 4, Math.max(top, ry), this.font.width(s) + 10, rowH - 2, () -> {
               if (this.ask == e) {
                  History.remove(e);
                  this.ask = null;
               } else {
                  this.ask = e;
               }
            });
         }
      }
      g.disableScissor();
      Chrome.scrollbar(g, x + w - 7, top, viewH, this.scroll, l.size() * rowH, AC);
   }

   /** Verlauf einer Session als kleine Fläche */
   private static void curve(GuiGraphicsExtractor g, History.Entry e, int x, int y, int w, int h, int c) {
      int n = e.curve.size() / 2;
      if (n < 2) {
         return;
      }
      float t1 = Math.max(0.01F, e.curve.get(2 * n - 2)), hi = 1.0F, lo = 0.0F;
      for (int i = 0; i < n; i++) {
         hi = Math.max(hi, e.curve.get(2 * i + 1));
         lo = Math.min(lo, e.curve.get(2 * i + 1));
      }
      int zero = y + h - Math.round(h * (0.0F - lo) / (hi - lo));
      int k = 0;
      for (int i = 0; i < w; i++) {
         float t = t1 * i / (w - 1);
         while (k < n - 1 && e.curve.get(2 * k + 2) < t) {
            k++;
         }
         float a = k == 0 && t <= e.curve.get(0) ? 0.0F : e.curve.get(2 * k), va = a == 0.0F ? 0.0F : e.curve.get(2 * k + 1);
         int q = a == 0.0F ? k : Math.min(n - 1, k + 1);
         float b = e.curve.get(2 * q), vb = e.curve.get(2 * q + 1);
         float v = b <= a ? vb : va + (vb - va) * Math.min(1.0F, (t - a) / (b - a));
         int py = y + h - Math.round(h * (v - lo) / (hi - lo));
         g.fill(x + i, Math.min(py, zero), x + i + 1, Math.max(py, zero), Theme.alpha(c, 50));
         g.fill(x + i, py - 1, x + i + 1, py + 1, c);
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent re, boolean doubled) {
      double mx = re.x() * this.f, my = re.y() * this.f;
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }
      this.ask = null;
      return super.mouseClicked(re, doubled);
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
