package net.skynet.accessory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;
import net.skynet.UiScale;
import net.skynet.common.Chrome;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.compat.Mc;
import net.skynet.gui.Theme;

/**
 * Accessories-Menü im Modul-Look: links die Übersicht der Tasche und die Schalter, Mitte alles, was fehlt oder besser geht
 * (das Günstigste pro MP zuerst), rechts das gewählte Teil mit Zutaten, Anforderung und allen Stufen seiner Reihe.
 */
public class AccScreen extends Screen {
   private static final int AC = AccPanel.AC;
   private static final int TEXT = -1446409;
   private static final int MUTED = -7892824;
   private static final int DIM = -10656384;
   private static final int GOLD = -11410;
   private static final int MP = -5796870;
   private static final int GREEN = -13315175;
   private static final int RED = -2071456;
   private static final int ROW = 27;
   /** 0 alles, 1 fehlt, 2 Upgrades, 3 Recombobulator, 4 nicht zu kaufen, 5 ausgeblendet */
   private static int tab;
   /** 0 Coins pro MP, 1 Preis, 2 meiste MP, 3 Name */
   private static int sort;
   private static String query = "";
   private static String chosen = "";
   private final List<Hit> hits = new ArrayList<>();
   private final long opened = System.currentTimeMillis();
   private EditBox search;
   private float f = 1.0F;
   private int W;
   private int H;
   private int detailX;
   private double scroll;
   private int maxScroll;
   private double scrollR;
   private int maxScrollR;
   private List<AccCalc.Step> list = List.of();
   private AccBag.View listOf;
   private String listKey = "";
   private List<AccCalc.Step> ladder = List.of();
   private String ladderOf = "";
   private AccBag.View ladderView;

   public AccScreen() {
      super(Component.literal("SkyNet Accessories"));
   }

   @Override
   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
      Cols c = new Cols(this.W);
      this.search = new EditBox(this.font, c.mx + 26, Chrome.TOP + 32, c.mw - 46 - this.sortWidth(), 10, Component.literal("Search"));
      this.search.setBordered(false);
      this.search.setMaxLength(40);
      this.search.setTextColor(TEXT);
      this.search.setHint(Component.literal(Fmt.tr("Accessoire suchen …", "Search accessories …")).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
      this.search.setValue(query);
      this.search.setResponder(q -> {
         query = q;
         this.scroll = 0.0;
      });
      this.addRenderableWidget(this.search);
   }

   /** Schmale Übersicht, breite Liste. */
   private static final class Cols {
      final int lx = 16;
      final int lw;
      final int mx;
      final int mw;
      final int rx;
      final int rw;

      Cols(int w) {
         this.lw = Math.max(190, (int)(w * 0.22));
         this.rw = Math.max(232, (int)(w * 0.27));
         this.mx = this.lx + this.lw + 10;
         this.mw = w - 32 - 20 - this.lw - this.rw;
         this.rx = this.mx + this.mw + 10;
      }
   }

   private static String[] sorts() {
      return new String[]{"Coins/MP", Fmt.tr("Preis", "Price"), Fmt.tr("Meiste MP", "Most MP"), "Name"};
   }

   private int sortWidth() {
      int w = 0;
      for (String s : sorts()) {
         w = Math.max(w, this.font.width("⇅ " + s) + 16);
      }
      return w;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
      Chrome.background(g, this.width, this.height, AC);
   }

   private Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r, null));
   }

   private static String id(AccCalc.Step s) {
      return s.kind() + ":" + s.id();
   }

   // ---------- Liste ----------

   private List<AccCalc.Step> list(AccBag.View v) {
      String key = tab + "|" + sort + "|" + query;
      if (v == this.listOf && key.equals(this.listKey)) {
         return this.list;
      }
      String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
      List<AccCalc.Step> l = new ArrayList<>();
      for (AccCalc.Step s : tab == 5 ? v.hidden() : v.steps()) {
         boolean in = switch (tab) {
            case 1 -> s.kind() == AccCalc.Kind.NEW;
            case 2 -> s.kind() == AccCalc.Kind.UPGRADE || s.kind() == AccCalc.Kind.CHARGE;
            case 3 -> s.kind() == AccCalc.Kind.RECOMB;
            case 4 -> s.cost() == null;
            default -> true;
         };
         if (in && matches(s, words)) {
            l.add(s);
         }
      }
      if (sort == 1) {
         l.sort(Comparator.comparingInt((AccCalc.Step s) -> s.priced() ? 0 : s.cost() != null ? 1 : 2).thenComparingDouble(s -> s.priced() ? s.cost().coins() : 0.0));
      } else if (sort == 2) {
         l.sort(Comparator.comparingInt(s -> -s.gain()));
      } else if (sort == 3) {
         l.sort(Comparator.comparing(AccCalc.Step::name));
      }
      this.list = l;
      this.listOf = v;
      this.listKey = key;
      return l;
   }

   private static boolean matches(AccCalc.Step s, String[] words) {
      String t = (s.name() + " " + s.tier() + " " + s.kind() + " " + AccText.how(s) + " " + AccText.need(s)).toLowerCase(Locale.ROOT);
      for (String w : words) {
         if (!t.contains(w)) {
            return false;
         }
      }
      return true;
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int rmx, int rmy, float pt) {
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      AccBag.View v = AccBag.view();
      if (tab == 5 && v.hidden().isEmpty()) {
         tab = 0;
      }
      Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - Chrome.ease(this.opened)) * 14.0F);
      int gap = v.bag() == null ? 0 : v.bag().missing();
      String profile = AccBag.profile();
      String state = v.bag() == null ? Fmt.tr("§eÖffne einmal deine Accessory Bag, dann steht hier, was dir fehlt", "§eOpen your Accessory Bag once, then this shows what you are missing")
         : gap > 0 ? Fmt.tr("§eSeite " + gap + " von " + v.bag().pages + " fehlt noch: bitte auch öffnen, sonst fehlt hier etwas", "§ePage " + gap + " of " + v.bag().pages + " not read yet: open it too, or this list is incomplete")
         : Fmt.tr("§7Tasche gelesen §8· §7Preise live aus Bazaar und Auktionshaus", "§7Bag read §8· §7live Bazaar and Auction House prices")
            + (profile.isEmpty() ? "" : " §8· §7" + Fmt.tr("Profil ", "profile ") + profile);
      Chrome.header(g, this.font, this.W, "accessories", Chrome.stack(Items.BUNDLE), "Accessories", Fmt.tr("Fehlende · Upgrades · Preis pro MP", "Missing · upgrades · price per MP"), AC, state,
         v.bag() == null ? new String[0][] : new String[][]{{Fmt.tr("Fehlen", "Missing"), String.valueOf(v.count(AccCalc.Kind.NEW))},
            {"Upgrades", String.valueOf(v.count(AccCalc.Kind.UPGRADE) + v.count(AccCalc.Kind.CHARGE))}, {"MP", Fmt.num(v.result().power())}},
         mx, my, this.adder());
      Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), "accessories",
         List.<Object[]>of(new Object[]{Fmt.tr("Tasche öffnen", "Open bag"), (Runnable)() -> SkyNetClient.run("accessories")}), this::onClose);
      Cols c = new Cols(this.W);
      int top = Chrome.TOP;
      int h = this.H - 40 - top;
      this.detailX = c.rx;
      this.overview(g, c.lx, top, c.lw, h, v, mx, my);
      List<AccCalc.Step> l = this.list(v);
      AccCalc.Step sel = null;
      for (AccCalc.Step s : l) {
         if (id(s).equals(chosen)) {
            sel = s;
         }
      }
      if (sel == null && !l.isEmpty() && v.bag() != null) {
         sel = l.get(0);
      }
      this.middle(g, c.mx, top, c.mw, h, v, l, sel, mx, my);
      this.details(g, c.rx, top, c.rw, h, v, sel, mx, my);
      super.extractRenderState(g, mx, my, pt);
      g.pose().popMatrix();
   }

   private String fit(String s, int w) {
      return net.skynet.common.Theme.fit(this.font, s, w);
   }

   // ---------- Übersicht ----------

   private int row(GuiGraphicsExtractor g, int x, int y, int w, String k, String v, int vc) {
      int vw = this.font.width(v);
      g.text(this.font, this.fit(k, w - vw - 6), x, y, MUTED, false);
      g.text(this.font, v, x + w - vw, y, vc, false);
      return y + 13;
   }

   private void overview(GuiGraphicsExtractor g, int x, int y, int w, int h, AccBag.View v, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, Fmt.tr("Deine Tasche", "Your bag"), AC);
      int ix = x + 12;
      int iw = w - 24;
      int ry = y + 28;
      if (v.bag() == null) {
         ry = this.wrap(g, Fmt.tr("SkyNet kennt deine Accessory Bag noch nicht. Öffne sie einmal und blättere durch alle Seiten, der Inhalt wird dann gemerkt.",
            "SkyNet doesn't know your Accessory Bag yet. Open it once and go through all pages, its content is saved then."), ix, ry, iw, MUTED);
      } else {
         String mp = Fmt.num(v.result().power());
         Theme.big(g, this.font, mp, ix, ry, 2.0F, GOLD);
         g.text(this.font, "MP", ix + this.font.width(mp) * 2 + 5, ry + 8, MP, false);
         ry += 19;
         g.text(this.font, this.fit(Fmt.tr("Accessory Power in der Tasche", "Accessory Power in the bag"), iw), ix, ry, DIM, false);
         ry += 18;
         ry = this.row(g, ix, ry, iw, Fmt.tr("Zählende Accessoires", "Counting accessories"), String.valueOf(v.result().counting().size()), TEXT);
         ry = this.row(g, ix, ry, iw, Fmt.tr("Fehlen", "Missing"), String.valueOf(v.count(AccCalc.Kind.NEW)), TEXT);
         ry = this.row(g, ix, ry, iw, "Upgrades", String.valueOf(v.count(AccCalc.Kind.UPGRADE) + v.count(AccCalc.Kind.CHARGE)), TEXT);
         ry = this.row(g, ix, ry, iw, Fmt.tr("Ohne Recombobulator", "Without recombobulator"), String.valueOf(v.result().count(AccCalc.Kind.RECOMB)), TEXT);
         int idle = v.result().idle().size();
         ry = this.row(g, ix, ry, iw, Fmt.tr("Zählt nicht (Vorstufe)", "Don't count (lower tier)"), String.valueOf(idle), idle > 0 ? RED : GREEN);
         int read = v.bag().read();
         ry = this.row(g, ix, ry, iw, Fmt.tr("Seiten gelesen", "Pages read"), read + "/" + v.bag().pages, read < v.bag().pages ? GOLD : GREEN);
         if (!v.hidden().isEmpty()) {
            boolean hov = mx >= ix - 4 && mx < ix + iw + 4 && my >= ry - 3 && my < ry + 11;
            if (hov || tab == 5) {
               Theme.round(g, ix - 4, ry - 3, iw + 8, 14, Theme.alpha(AC, tab == 5 ? 70 : 35));
            }
            this.row(g, ix, ry, iw, Fmt.tr("Ausgeblendet ▸", "Hidden ▸"), String.valueOf(v.hidden().size()), TEXT);
            this.hits.add(new Hit(ix - 4, ry - 3, iw + 8, 14, () -> this.show(tab == 5 ? 0 : 5), null));
         }
      }
      AccConfig.Data d = AccConfig.D;
      Object[][] rows = {
         {Fmt.tr("Fenster neben der Tasche", "Panel next to the bag"), d.bagPanel, (Runnable)() -> d.bagPanel = !d.bagPanel},
         {Fmt.tr("Recombobulator vorschlagen", "Suggest recombobulators"), d.recombobulatorUpgrades, (Runnable)() -> d.recombobulatorUpgrades = !d.recombobulatorUpgrades},
         {Fmt.tr("Nutzlose Teile umranden", "Outline useless pieces"), d.markUselessPieces, (Runnable)() -> d.markUselessPieces = !d.markUselessPieces}
      };
      int sy = y + h - 8 - rows.length * 21;
      for (Object[] r : rows) {
         boolean on = (Boolean)r[1];
         boolean hov = mx >= ix - 4 && mx < ix + iw + 4 && my >= sy && my < sy + 18;
         Chrome.rowBox(g, ix - 4, sy, iw + 8, 18, on, hov, AC);
         g.text(this.font, this.fit((String)r[0], iw - 26), ix + 2, sy + 5, TEXT, false);
         Chrome.switchAt(g, ix + iw - 20, sy + 4, on, true, AC);
         Runnable act = (Runnable)r[2];
         this.hits.add(new Hit(ix - 4, sy, iw + 8, 18, () -> {
            act.run();
            AccConfig.save();
            Fx.sound("ui.button.click", 1.3F, 0.3F);
         }, null));
         sy += 21;
      }
   }

   private void show(int t) {
      tab = t;
      this.scroll = 0.0;
      this.scrollR = 0.0;
      chosen = "";
   }

   // ---------- Liste zeichnen ----------

   private void middle(GuiGraphicsExtractor g, int x, int y, int w, int h, AccBag.View v, List<AccCalc.Step> l, AccCalc.Step sel, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, tab == 5 ? Fmt.tr("Versteckt", "Hidden") : Fmt.tr("Liste", "List"), AC);
      Chrome.subTabs(g, this.font, x + w, y, new String[]{Fmt.tr("Alle", "All"), Fmt.tr("Fehlen", "Missing"), "Upgrades", "Recomb", Fmt.tr("Kein Kauf", "Not for sale")}, tab, AC, mx, my, this.adder(), this::show);
      int sw = this.sortWidth();
      Theme.box(g, x + 8, y + 27, w - 22 - sw, 18, -16052454, this.search.isFocused() ? Theme.alpha(AC, 170) : -13945515);
      g.text(this.font, "⌕", x + 14, y + 32, DIM, false);
      String s1 = "⇅ " + sorts()[sort];
      int px = x + w - 8 - sw;
      boolean ph = mx >= px && mx < px + sw && my >= y + 27 && my < y + 45;
      Theme.box(g, px, y + 27, sw, 18, ph ? -14735552 : -15393746, ph ? Theme.alpha(AC, 170) : -13945515);
      g.text(this.font, s1, px + (sw - this.font.width(s1)) / 2, y + 32, ph ? TEXT : MUTED, false);
      this.hits.add(new Hit(px, y + 27, sw, 18, () -> this.sortBy(1), () -> this.sortBy(3)));
      int top = y + 51;
      int viewH = h - 57;
      if (v.bag() == null) {
         String b = Fmt.tr("Accessory Bag öffnen", "Open Accessory Bag");
         g.text(this.font, this.fit(Fmt.tr("Noch keine Tasche gelesen", "No bag read yet"), w - 24), x + 12, top + 6, MUTED, false);
         Chrome.pill(g, this.font, x + 12, top + 22, b, true, AC, mx, my, this.adder(), () -> SkyNetClient.run("accessories"));
         return;
      }
      if (l.isEmpty()) {
         String t = !query.isBlank() ? Fmt.tr("Nichts gefunden", "Nothing found") : !v.prices() ? Fmt.tr("Preise laden …", "Loading prices …")
            : Fmt.tr("Hier fehlt dir nichts mehr", "Nothing left to do here");
         g.text(this.font, t, x + 12, top + 6, MUTED, false);
         return;
      }
      int used = l.size() * ROW;
      this.maxScroll = Math.max(0, used - viewH);
      this.scroll = Math.max(0.0, Math.min(this.scroll, this.maxScroll));
      g.enableScissor(x + 1, top, x + w - 1, top + viewH);
      for (int i = (int)this.scroll / ROW; i < l.size(); i++) {
         int ry = top + i * ROW - (int)this.scroll;
         if (ry > top + viewH) {
            break;
         }
         AccCalc.Step s = l.get(i);
         boolean on = s == sel;
         boolean hov = mx >= x + 8 && mx < x + w - 14 && my >= Math.max(top, ry) && my < Math.min(top + viewH, ry + ROW - 3);
         Theme.box(g, x + 8, ry, w - 22, ROW - 3, hov || on ? -14735552 : -15393746, on ? Theme.alpha(AC, 190) : -14735552);
         HudCard.icon(g, AccText.icon(s.id()), x + 12, ry + 4, 16, DIM);
         String per = AccText.perMp(s);
         int pw = per.isEmpty() ? 0 : this.font.width(per + " /MP");
         if (pw > 0) {
            g.text(this.font, per, x + w - 20 - pw, ry + 3, GOLD, false);
            g.text(this.font, " /MP", x + w - 20 - pw + this.font.width(per), ry + 3, DIM, false);
         }
         g.text(this.font, this.fit(AccText.title(s), w - 62 - pw), x + 33, ry + 3, Theme.rarity(s.tier()), false);
         String need = AccText.need(s);
         String how = AccText.how(s);
         String sub = "§b+" + s.gain() + " MP" + (s.cost() == null || s.kind() == AccCalc.Kind.FREE ? "" : " §8· §6" + AccText.price(s)) + " §8· §7" + how + (need.isEmpty() ? "" : Fmt.tr(" §8· braucht §7", " §8· needs §7") + need);
         g.text(this.font, this.fit(sub, w - 58), x + 33, ry + 14, -1, false);
         int hy = Math.max(top, ry);
         this.hits.add(new Hit(x + 8, hy, w - 22, Math.min(top + viewH, ry + ROW - 3) - hy, () -> {
            chosen = id(s);
            this.scrollR = 0.0;
         }, () -> this.toggle(s)));
      }
      g.disableScissor();
      Chrome.scrollbar(g, x + w - 8, top, viewH, this.scroll, used, AC);
   }

   private void sortBy(int by) {
      sort = (sort + by) % sorts().length;
      this.scroll = 0.0;
      Fx.sound("ui.button.click", 1.3F, 0.3F);
   }

   private void toggle(AccCalc.Step s) {
      AccBag.hide(s, tab != 5);
      Fx.sound("ui.button.click", 0.8F, 0.3F);
   }

   // ---------- Einzelheiten ----------

   private int wrap(GuiGraphicsExtractor g, String text, int x, int y, int w, int color) {
      String line = "";
      for (String word : text.split(" ")) {
         String t = line.isEmpty() ? word : line + " " + word;
         if (!line.isEmpty() && this.font.width(t) > w) {
            g.text(this.font, line, x, y, color, false);
            y += 10;
            line = word;
         } else {
            line = t;
         }
      }
      g.text(this.font, line, x, y, color, false);
      return y + 10;
   }

   private int head(GuiGraphicsExtractor g, String s, int x, int y) {
      g.text(this.font, s.toUpperCase(Locale.ROOT), x, y, Theme.mix(AC, MUTED, 0.35F), false);
      return y + 12;
   }

   private void details(GuiGraphicsExtractor g, int x, int y, int w, int h, AccBag.View v, AccCalc.Step s, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, Fmt.tr("Ausgewählt", "Selected"), AC);
      if (s == null) {
         g.text(this.font, Fmt.tr("Nichts ausgewählt", "Nothing selected"), x + 12, y + 28, DIM, false);
         return;
      }
      int ix = x + 12;
      int iw = w - 26;
      int top = y + 24;
      int viewH = h - 24 - 28;
      g.enableScissor(x + 1, top, x + w - 1, top + viewH);
      int ry = top + 4 - (int)this.scrollR;
      int start = ry;
      HudCard.icon(g, AccText.icon(s.id()), ix, ry, 20, DIM);
      g.text(this.font, this.fit(s.name(), iw - 26), ix + 26, ry + 1, Theme.rarity(s.tier()), false);
      String what = switch (s.kind()) {
         case FREE -> Fmt.tr("Liegt in deinem Inventar", "Is in your inventory");
         case NEW -> Fmt.tr("Fehlt dir noch", "You don't have it yet");
         case UPGRADE -> Fmt.tr("Ersetzt ", "Replaces ") + Data.name(s.from().id());
         case RECOMB -> Fmt.tr("Recombobulator drauf", "Put a recombobulator on it");
         case CHARGE -> Fmt.tr("Weiter aufladen", "Charge it further");
      };
      g.text(this.font, this.fit(what, iw - 26), ix + 26, ry + 12, MUTED, false);
      ry += 27;
      int from = s.from() == null ? 0 : s.from().mp();
      ry = this.row(g, ix, ry, iw, "MP", "§b+" + s.gain() + " §8(" + from + " → " + (from + s.gain()) + ")", -1);
      ry = this.row(g, ix, ry, iw, Fmt.tr("Seltenheit", "Rarity"), s.tier().replace('_', ' '), Theme.rarity(s.tier()));
      if (s.cost() != null) {
         ry = this.row(g, ix, ry, iw, Fmt.tr("Kosten", "Cost"), AccText.price(s), GOLD);
         if (s.priced() && s.cost().coins() > 0.0) {
            ry = this.row(g, ix, ry, iw, Fmt.tr("Preis pro MP", "Price per MP"), AccText.perMp(s), GOLD);
         }
      }
      ry = this.row(g, ix, ry, iw, Fmt.tr("Woher", "Source"), AccText.how(s), TEXT);
      String need = AccText.need(s);
      if (!need.isEmpty()) {
         ry = this.wrap(g, Fmt.tr("Braucht: ", "Needs: ") + need, ix, ry, iw, TEXT) + 3;
      }
      if (!AccText.parts(s.cost()).isEmpty()) {
         ry = this.head(g, Fmt.tr("Dafür brauchst du", "What you need"), ix, ry + 5);
         for (AccCalc.Part p : AccText.parts(s.cost())) {
            String[] t = AccText.part(p);
            int pw = this.font.width(t[1]);
            g.text(this.font, this.fit(t[0], iw - pw - 6), ix, ry, -1, false);
            g.text(this.font, t[1], ix + iw - pw, ry, -1, false);
            ry += 11;
         }
      }
      String or = AccText.other(s);
      if (!or.isEmpty()) {
         ry = this.wrap(g, or, ix, ry + 3, iw, DIM);
      }
      ry = this.tiers(g, v, s, ix, ry, iw);
      g.disableScissor();
      int used = ry - start + 6;
      this.maxScrollR = Math.max(0, used - viewH);
      this.scrollR = Math.max(0.0, Math.min(this.scrollR, this.maxScrollR));
      Chrome.scrollbar(g, x + w - 6, top, viewH, this.scrollR, used, AC);
      int by = y + h - 24;
      int bx = ix;
      String b = AccText.button(s);
      if (!b.isEmpty()) {
         bx += Chrome.pill(g, this.font, bx, by, b, true, AC, mx, my, this.adder(), () -> AccText.act(s)) + 6;
      }
      Chrome.pill(g, this.font, bx, by, tab == 5 ? Fmt.tr("Wieder zeigen", "Show again") : Fmt.tr("Ausblenden", "Hide"), false, AC, mx, my, this.adder(), () -> this.toggle(s));
   }

   /** Alle Stufen der Reihe: was du hast, was eine Vorstufe wäre und was die höheren kosten. */
   private int tiers(GuiGraphicsExtractor g, AccBag.View v, AccCalc.Step s, int ix, int ry, int iw) {
      List<String> ids = AccData.ladder(s.family());
      if (ids.size() < 2) {
         return ry;
      }
      if (v != this.ladderView || !s.family().equals(this.ladderOf)) {
         this.ladder = new AccCalc(AccBag.MARKET).ladder(s.family(), v.owned());
         this.ladderOf = s.family();
         this.ladderView = v;
      }
      boolean same = AccData.spot(ids.get(0), "").rank() == AccData.spot(ids.get(ids.size() - 1), "").rank();
      ry = this.head(g, same ? Fmt.tr("Nur eins davon zählt", "Only one of these counts") : Fmt.tr("Alle Stufen", "All tiers"), ix, ry + 7);
      for (String id : ids) {
         AccCalc.Step st = null;
         for (AccCalc.Step l : this.ladder) {
            if (l.id().equals(id)) {
               st = l;
            }
         }
         boolean mine = false;
         for (AccCalc.Own o : v.owned()) {
            mine |= o.id().equals(id);
         }
         String right = mine ? Fmt.tr("§ahast du", "§ayou have it") : st == null ? Fmt.tr("§8nicht nötig", "§8not needed")
            : st.cost() == null ? "§8" + AccText.how(st) : "§6" + AccText.price(st) + (AccText.perMp(st).isEmpty() ? "" : " §8· §e" + AccText.perMp(st) + "/MP");
         int rw = this.font.width(right);
         boolean now = s.id().equals(id);
         if (now) {
            Theme.round(g, ix - 4, ry - 2, iw + 8, 12, Theme.alpha(AC, 40));
         }
         String t = Data.tier(id) == null ? AccData.info(id).tier() : Data.tier(id);
         g.text(this.font, this.fit(Data.name(id), iw - rw - 6), ix, ry, st == null && !mine ? DIM : Theme.rarity(t), false);
         g.text(this.font, right, ix + iw - rw, ry, -1, false);
         ry += 12;
      }
      return ry;
   }

   // ---------- Maus ----------

   @Override
   public boolean mouseClicked(MouseButtonEvent re, boolean doubled) {
      MouseButtonEvent e = new MouseButtonEvent(re.x() * this.f, re.y() * this.f, re.buttonInfo());
      int b = Mc.button(re);
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (e.x() >= h.x() && e.x() < h.x() + h.w() && e.y() >= h.y() && e.y() < h.y() + h.h()) {
            if (b == 1 && h.alt() != null) {
               h.alt().run();
            } else if (b == 0) {
               h.r().run();
            }
            return true;
         }
      }
      return super.mouseClicked(e, doubled);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      if (mx * this.f >= this.detailX) {
         this.scrollR = Math.max(0.0, Math.min(this.maxScrollR, this.scrollR - v * 24.0));
      } else {
         this.scroll = Math.max(0.0, Math.min(this.maxScroll, this.scroll - v * ROW));
      }
      return true;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r, Runnable alt) {
   }
}