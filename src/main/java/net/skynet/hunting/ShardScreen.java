package net.skynet.hunting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;
import net.skynet.accessory.AccBag;
import net.skynet.common.Chrome;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.HudMoveScreen;
import net.skynet.common.ItemSession;
import net.skynet.common.ModuleScreen;
import net.skynet.common.Sessions;
import net.skynet.gui.Theme;

/**
 * Hunting-Menü im Modul-Look: links der Stand aller Attribute und die Schalter, Mitte die Liste (das Günstigste zuerst),
 * rechts das gewählte Attribut mit Kosten und allen Stufen.
 */
public class ShardScreen extends ModuleScreen {
   private static final int AC = ShardPanel.AC;
   private static final int RED = -2071456;
   private static final int ROW = 27;
   private static final int SESSION = 5;
   private static final int HIDDEN = 6;
   /** 0 offen, 1 bereit, 2 zu kaufen, 3 übrig, 4 Stufe 10, dann Session und Ausgeblendetes */
   private static int tab;
   /** 0 nächste Stufe, 1 bis Stufe 10, 2 höchste Stufe, 3 Name */
   private static int sort;
   private static String query = "";
   private static String chosen = "";
   private EditBox search;
   private int detailX;
   private double scroll;
   private int maxScroll;
   private double scrollR;
   private int maxScrollR;
   private List<ShardBook.Goal> list = List.of();
   private ShardBook.View listOf;
   private String listKey = "";

   public ShardScreen() {
      super("SkyNet Hunting", AC);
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
      return new String[]{Fmt.tr("Nächste Stufe", "Next level"), Fmt.tr("Bis Stufe 10", "To level 10"), Fmt.tr("Höchste Stufe", "Highest level"), "Name"};
   }

   private int sortWidth() {
      int w = 0;
      for (String s : sorts()) {
         w = Math.max(w, this.font.width("⇅ " + s) + 16);
      }
      return w;
   }

   @Override
   protected void build() {
      Cols c = new Cols(this.W);
      this.search = new EditBox(this.font, c.mx + 26, Chrome.TOP + 32, c.mw - 46 - this.sortWidth(), 10, Component.literal("Search"));
      this.search.setBordered(false);
      this.search.setMaxLength(40);
      this.search.setTextColor(TEXT);
      this.search.setHint(Component.literal(Fmt.tr("Attribut oder Shard …", "Attribute or shard …")).withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
      this.search.setValue(query);
      this.search.setResponder(q -> {
         query = q;
         this.scroll = 0.0;
      });
      this.addRenderableWidget(this.search);
      this.searchBox();
   }

   // ---------- Liste ----------

   private static boolean hidden(ShardBook.Goal a) {
      return ShardConfig.D.hidden.contains(a.shard().ability());
   }

   private static boolean pinned(ShardBook.Goal a) {
      return ShardConfig.D.pinned.contains(a.shard().ability());
   }

   private static boolean in(ShardBook.Goal a) {
      return switch (tab) {
         case 1 -> a.ready() && !hidden(a);
         case 2 -> !a.maxed() && !a.ready() && !a.locked() && a.price() > 0.0 && !hidden(a);
         case 3 -> a.spare() > 0;
         case 4 -> a.maxed();
         case SESSION -> Hunt.count(a.shard()) > 0L;
         case HIDDEN -> !a.maxed() && hidden(a);
         default -> !a.maxed() && !hidden(a);
      };
   }

   private List<ShardBook.Goal> list(ShardBook.View v) {
      String key = tab + "|" + sort + "|" + query + (tab == SESSION ? "|" + Hunt.SESSION.items() : "");
      if (v == this.listOf && key.equals(this.listKey)) {
         return this.list;
      }
      String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
      List<ShardBook.Goal> l = new ArrayList<>();
      for (ShardBook.Goal a : v.all()) {
         if (in(a) && (tab == SESSION || matches(a, words))) {
            l.add(a);
         }
      }
      Comparator<ShardBook.Goal> by = tab == SESSION ? Comparator.comparingDouble(a -> -Hunt.value(a.shard())) : switch (sort) {
         case 2 -> Comparator.comparingInt((ShardBook.Goal a) -> -a.level()).thenComparing(ShardBook.order(false));
         case 3 -> Comparator.comparing(a -> a.shard().ability());
         default -> tab == 3 ? Comparator.comparingDouble((ShardBook.Goal a) -> -a.spare() * ShardBook.price(a.shard(), true)) : ShardBook.order(sort == 1);
      };
      l.sort(Comparator.comparing((ShardBook.Goal a) -> tab > 2 || !pinned(a)).thenComparing(by));
      this.list = l;
      this.listOf = v;
      this.listKey = key;
      return l;
   }

   private static boolean matches(ShardBook.Goal a, String[] words) {
      Shards.Shard s = a.shard();
      String t = (s.ability() + " " + s.name() + " shard " + s.rarity() + " " + s.side() + " " + s.family() + " " + ShardConfig.I.effects.getOrDefault(s.ability(), "")).toLowerCase(Locale.ROOT);
      for (String w : words) {
         if (!t.contains(w)) {
            return false;
         }
      }
      return true;
   }

   private void show(int t) {
      tab = t;
      this.scroll = 0.0;
      this.scrollR = 0.0;
      chosen = "";
      this.searchBox();
   }

   /** Der Session-Reiter hat kein Suchfeld. */
   private void searchBox() {
      boolean on = tab != SESSION;
      this.search.setVisible(on);
      if (!on && this.getFocused() == this.search) {
         this.setFocused(null);
      }
   }

   private void sortBy(int by) {
      sort = (sort + by) % sorts().length;
      this.scroll = 0.0;
      Fx.sound("ui.button.click", 1.3F, 0.3F);
   }

   private static void toggle(java.util.Set<String> set, ShardBook.Goal a, float pitch) {
      ShardBook.toggle(set, a.shard());
      Fx.sound("ui.button.click", pitch, 0.3F);
   }

   // ---------- Zeichnen ----------

   @Override
   protected void draw(GuiGraphicsExtractor g, int mx, int my) {
      ShardBook.View v = ShardBook.view();
      int out = 0;
      for (ShardBook.Goal a : v.all()) {
         out += !a.maxed() && hidden(a) ? 1 : 0;
      }
      if (tab == HIDDEN && out == 0) {
         tab = 0;
      }
      String hint = ShardPanel.hint(v);
      String profile = AccBag.profile();
      String state = !hint.isEmpty() ? "§e" + hint.replace("⚠ ", "") + Fmt.tr(", dann stimmt die Liste", ", then this list is complete")
         : Fmt.tr("§7Attribute gelesen §8· §7Preise live aus dem Bazaar", "§7Attributes read §8· §7live Bazaar prices") + (profile.isEmpty() ? "" : " §8· §7" + Fmt.tr("Profil ", "profile ") + profile);
      Chrome.header(g, this.font, this.W, "hunting", Chrome.stack(Items.PRISMARINE_SHARD), "Hunting", Fmt.tr("Attribute · Shards · nächste Stufe", "Attributes · shards · next level"), AC, state,
         v.known() ? new String[][]{{Fmt.tr("Bereit", "Ready"), String.valueOf(v.ready())}, {"MAX", v.maxed() + "/" + v.all().size()}, {Fmt.tr("Stufen", "Levels"), v.percent()}} : new String[0][], mx, my, this.adder());
      Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), "hunting",
         List.<Object[]>of(new Object[]{"Hunting Box", (Runnable)() -> SkyNetClient.run("hb")}, new Object[]{"Attribute Menu", (Runnable)() -> SkyNetClient.run("attributemenu")}), this::onClose);
      Cols c = new Cols(this.W);
      int top = Chrome.TOP;
      int h = this.H - 40 - top;
      this.detailX = c.rx;
      this.overview(g, c.lx, top, c.lw, h, v, out, mx, my);
      List<ShardBook.Goal> l = this.list(v);
      ShardBook.Goal sel = null;
      for (ShardBook.Goal a : l) {
         if (a.shard().ability().equals(chosen)) {
            sel = a;
         }
      }
      if (sel == null && !l.isEmpty() && (tab != SESSION || chosen.isEmpty())) {
         sel = l.get(0);
      }
      this.middle(g, c.mx, top, c.mw, h, v, l, sel, mx, my);
      this.details(g, c.rx, top, c.rw, h, sel, mx, my);
   }

   private void overview(GuiGraphicsExtractor g, int x, int y, int w, int h, ShardBook.View v, int out, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, Fmt.tr("Deine Attribute", "Your attributes"), AC);
      int ix = x + 12;
      int iw = w - 24;
      int ry = y + 28;
      if (!v.known()) {
         this.wrap(g, Fmt.tr("SkyNet kennt deine Attribute noch nicht. Öffne einmal das Attribute Menu und blättere durch alle Seiten, danach die Hunting Box. Der Stand wird dann gemerkt.",
            "SkyNet doesn't know your attributes yet. Open the Attribute Menu once and go through all pages, then the Hunting Box. Everything is saved then."), ix, ry, iw, MUTED);
      } else {
         int full = v.all().size() * Shards.MAX;
         Theme.big(g, this.font, v.percent(), ix, ry, 2.0F, GOLD);
         g.text(this.font, this.fit(Fmt.tr("aller Stufen", "of all levels"), iw - 6 - this.font.width(v.percent()) * 2), ix + this.font.width(v.percent()) * 2 + 6, ry + 8, DIM, false);
         ry += 21;
         Theme.round(g, ix, ry, iw, 4, -15393746);
         Theme.round(g, ix, ry, Math.max(3, (int)(iw * (double)v.levels() / full)), 4, AC);
         ry += 11;
         ry = this.row(g, ix, ry, iw, Fmt.tr("Stufen", "Levels"), Fmt.num(v.levels()) + "§8/" + Fmt.num(full), TEXT);
         ry = this.row(g, ix, ry, iw, Fmt.tr("Auf Stufe 10", "At level 10"), v.maxed() + "§8/" + v.all().size(), TEXT);
         ry = this.row(g, ix, ry, iw, Fmt.tr("Sofort bereit", "Ready now"), String.valueOf(v.ready()), v.ready() > 0 ? GREEN : TEXT);
         ry = this.row(g, ix, ry, iw, Fmt.tr("Alles auf 10 kostet", "Cost to max all"), v.prices() ? Fmt.coins(v.maxCost()) + (v.unpriced() > 0 ? "+" : "") : "…", GOLD);
         ry = this.row(g, ix, ry, iw, Fmt.tr("Übrige Shards", "Spare shards"), Fmt.coins(v.spare()), v.spare() > 0.0 ? GREEN : TEXT);
         int read = v.state().read.size();
         ry = this.row(g, ix, ry, iw, "Attribute Menu", read + "/" + Math.max(1, v.state().pages), v.state().missing() > 0 ? GOLD : GREEN);
         ry = this.row(g, ix, ry, iw, "Hunting Box", v.state().box ? Fmt.tr("gelesen", "read") : Fmt.tr("fehlt", "not read"), v.state().box ? GREEN : GOLD);
         if (out > 0) {
            boolean hov = mx >= ix - 4 && mx < ix + iw + 4 && my >= ry - 3 && my < ry + 11;
            if (hov || tab == HIDDEN) {
               Theme.round(g, ix - 4, ry - 3, iw + 8, 14, Theme.alpha(AC, tab == HIDDEN ? 70 : 35));
            }
            this.row(g, ix, ry, iw, Fmt.tr("Ausgeblendet ▸", "Hidden ▸"), String.valueOf(out), TEXT);
            this.hit(ix - 4, ry - 3, iw + 8, 14, () -> this.show(tab == HIDDEN ? 0 : HIDDEN), null);
         }
      }
      ShardConfig.Data d = ShardConfig.D;
      Object[][] rows = {
         {Fmt.tr("Fenster neben den Menüs", "Panel next to the menus"), d.menuPanel, (Runnable)() -> d.menuPanel = !d.menuPanel},
         {Fmt.tr("Session-Fenster", "Session window"), d.hud, (Runnable)() -> d.hud = !d.hud},
         {Fmt.tr("Mit Kauf-Order rechnen", "Use buy order prices"), d.buyOrderPrices, (Runnable)() -> d.buyOrderPrices = !d.buyOrderPrices},
         {Fmt.tr("Bereite Attribute markieren", "Mark ready attributes"), d.markReady, (Runnable)() -> d.markReady = !d.markReady},
         {Fmt.tr("Übrige Shards markieren", "Mark spare shards"), d.markSpareShards, (Runnable)() -> d.markSpareShards = !d.markSpareShards}
      };
      int sy = y + h - 8 - rows.length * 21;
      for (Object[] r : rows) {
         boolean on = (Boolean)r[1];
         boolean hov = mx >= ix - 4 && mx < ix + iw + 4 && my >= sy && my < sy + 18;
         Chrome.rowBox(g, ix - 4, sy, iw + 8, 18, on, hov, AC);
         g.text(this.font, this.fit((String)r[0], iw - 26), ix + 2, sy + 5, TEXT, false);
         Chrome.switchAt(g, ix + iw - 20, sy + 4, on, true, AC);
         Runnable act = (Runnable)r[2];
         this.hit(ix - 4, sy, iw + 8, 18, () -> {
            act.run();
            ShardConfig.save();
            Fx.sound("ui.button.click", 1.3F, 0.3F);
         }, null);
         sy += 21;
      }
   }

   private void middle(GuiGraphicsExtractor g, int x, int y, int w, int h, ShardBook.View v, List<ShardBook.Goal> l, ShardBook.Goal sel, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, tab == HIDDEN ? Fmt.tr("Versteckt", "Hidden") : Fmt.tr("Liste", "List"), AC);
      Chrome.subTabs(g, this.font, x + w, y, new String[]{Fmt.tr("Offen", "Open"), Fmt.tr("Bereit", "Ready"), Fmt.tr("Kaufen", "To buy"), Fmt.tr("Übrig", "Spare"), "MAX", "Session"}, tab, AC, mx, my, this.adder(), this::show);
      if (tab == SESSION) {
         this.session(g, x, y + 27, w, h - 27, v, sel, mx, my);
         return;
      }
      int sw = this.sortWidth();
      Theme.box(g, x + 8, y + 27, w - 22 - sw, 18, -16052454, this.search.isFocused() ? Theme.alpha(AC, 170) : -13945515);
      g.text(this.font, "⌕", x + 14, y + 32, DIM, false);
      String s1 = "⇅ " + sorts()[sort];
      int px = x + w - 8 - sw;
      boolean ph = mx >= px && mx < px + sw && my >= y + 27 && my < y + 45;
      Theme.box(g, px, y + 27, sw, 18, ph ? -14735552 : -15393746, ph ? Theme.alpha(AC, 170) : -13945515);
      g.text(this.font, s1, px + (sw - this.font.width(s1)) / 2, y + 32, ph ? TEXT : MUTED, false);
      this.hit(px, y + 27, sw, 18, () -> this.sortBy(1), () -> this.sortBy(3));
      int top = y + 51;
      int viewH = h - 57;
      if (!v.known()) {
         g.text(this.font, this.fit(Fmt.tr("Noch keine Attribute gelesen", "No attributes read yet"), w - 24), x + 12, top + 6, MUTED, false);
         Chrome.pill(g, this.font, x + 12, top + 22, Fmt.tr("Attribute Menu öffnen", "Open Attribute Menu"), true, AC, mx, my, this.adder(), () -> SkyNetClient.run("attributemenu"));
         return;
      }
      if (l.isEmpty()) {
         String t = !query.isBlank() ? Fmt.tr("Nichts gefunden", "Nothing found") : switch (tab) {
            case 1 -> Fmt.tr("Gerade kann nichts aufsteigen", "Nothing can level up right now");
            case 2 -> v.prices() ? Fmt.tr("Nichts zu kaufen", "Nothing to buy") : Fmt.tr("Preise laden …", "Loading prices …");
            case 3 -> Fmt.tr("Keine übrigen Shards", "No spare shards");
            case 4 -> Fmt.tr("Noch nichts auf Stufe 10", "Nothing at level 10 yet");
            default -> Fmt.tr("Alles auf Stufe 10", "Everything is level 10");
         };
         g.text(this.font, t, x + 12, top + 6, MUTED, false);
         return;
      }
      boolean max = sort == 1;
      int used = l.size() * ROW;
      this.maxScroll = Math.max(0, used - viewH);
      this.scroll = Math.max(0.0, Math.min(this.scroll, this.maxScroll));
      g.enableScissor(x + 1, top, x + w - 1, top + viewH);
      for (int i = (int)this.scroll / ROW; i < l.size(); i++) {
         int ry = top + i * ROW - (int)this.scroll;
         if (ry > top + viewH) {
            break;
         }
         ShardBook.Goal a = l.get(i);
         boolean on = a == sel;
         boolean hov = mx >= x + 8 && mx < x + w - 14 && my >= Math.max(top, ry) && my < Math.min(top + viewH, ry + ROW - 3);
         Theme.box(g, x + 8, ry, w - 22, ROW - 3, hov || on ? -14735552 : -15393746, on ? Theme.alpha(AC, 190) : -14735552);
         HudCard.icon(g, ShardIcons.of(a.shard()), x + 12, ry + 4, 16, DIM);
         String cost = tab == 3 ? "§a" + Fmt.coins(a.spare() * ShardBook.price(a.shard(), true)) : ShardText.cost(a, max);
         int cw = this.font.width(cost);
         g.text(this.font, cost, x + w - 20 - cw, ry + 3, -1, false);
         String pin = pinned(a) ? "§e★ §r" : "";
         String lvl = " §8" + (max && !a.maxed() ? ShardText.roman(a.level()) + " → X" : ShardText.step(a));
         int room = w - 62 - cw;
         g.text(this.font, pin + this.fit(a.shard().ability(), room - this.font.width(pin + lvl)) + lvl, x + 33, ry + 3, Theme.rarity(a.shard().rarity()), false);
         String sub = tab == 3 ? "§7" + a.shard().name() + " §8· §f" + Fmt.num(a.spare()) + Fmt.tr(" §7übrig von ", " §7spare of ") + Fmt.num(a.own()) : ShardText.line(a, max, this.font, w - 58);
         g.text(this.font, this.fit(sub, w - 58), x + 33, ry + 14, -1, false);
         int hy = Math.max(top, ry);
         this.hit(x + 8, hy, w - 22, Math.min(top + viewH, ry + ROW - 3) - hy, () -> {
            chosen = a.shard().ability();
            this.scrollR = 0.0;
         }, () -> toggle(ShardConfig.D.hidden, a, 0.8F));
      }
      g.disableScissor();
      Chrome.scrollbar(g, x + w - 8, top, viewH, this.scroll, used, AC);
   }

   /** Was in dieser Session gefangen wurde, das Wertvollste zuerst. */
   private void session(GuiGraphicsExtractor g, int x, int y, int w, int h, ShardBook.View v, ShardBook.Goal sel, int mx, int my) {
      ItemSession s = Hunt.SESSION;
      double coins = s.coins();
      long n = s.items();
      Object[][] tiles = {
         {"Coins/h", ItemSession.coinsFmt(s.perHour(coins)), GOLD},
         {"Shards/h", ItemSession.num(s.perHour(n)), AC},
         {Fmt.tr("Wert", "Value"), ItemSession.coinsFmt(coins), GOLD},
         {Fmt.tr("Aktive Zeit", "Active time"), ItemSession.time(s.activeMs), TEXT}
      };
      int tw = (w - 16 - 6 * (tiles.length - 1)) / tiles.length;
      int tx = x + 8;
      for (Object[] t : tiles) {
         int col = (Integer)t[2];
         Theme.box(g, tx, y, tw, 30, Theme.alpha(-15393746, 190), Theme.alpha(col, 90));
         g.text(this.font, this.fit((String)t[0], tw - 12), tx + 6, y + 5, MUTED, false);
         g.text(this.font, this.fit((String)t[1], tw - 12), tx + 6, y + 17, col, false);
         tx += tw + 6;
      }
      int top = y + 36;
      int bottom = y + h - 26;
      var l = s.top(Integer.MAX_VALUE);
      if (l.isEmpty()) {
         this.wrap(g, Fmt.tr("Noch nichts gefangen. Sobald du Shards fängst, bezirzt oder geteilt bekommst, läuft die Session von selbst. Gekauftes und Fusioniertes zählt nicht.",
            "Nothing caught yet. The session starts by itself as soon as you catch or charm shards or get them from loot share. Bought and fused shards don't count."), x + 12, top + 4, w - 24, MUTED);
      }
      int used = l.size() * ROW;
      this.maxScroll = Math.max(0, used - (bottom - top));
      this.scroll = Math.max(0.0, Math.min(this.scroll, this.maxScroll));
      g.enableScissor(x + 1, top, x + w - 1, bottom);
      for (int i = (int)this.scroll / ROW; i < l.size(); i++) {
         int ry = top + i * ROW - (int)this.scroll;
         if (ry > bottom) {
            break;
         }
         Shards.Shard sh = Hunt.shard(l.get(i).getKey());
         if (sh == null) {
            continue;
         }
         ShardBook.Goal a = v.of(sh.ability());
         boolean on = a != null && a == sel;
         boolean hov = mx >= x + 8 && mx < x + w - 14 && my >= Math.max(top, ry) && my < Math.min(bottom, ry + ROW - 3);
         Theme.box(g, x + 8, ry, w - 22, ROW - 3, hov || on ? -14735552 : -15393746, on ? Theme.alpha(AC, 190) : -14735552);
         HudCard.icon(g, ShardIcons.of(sh), x + 12, ry + 4, 16, DIM);
         double worth = Hunt.value(sh);
         String cost = worth > 0.0 ? "§6" + Fmt.coins(worth) : "§8–";
         int cw = this.font.width(cost);
         g.text(this.font, cost, x + w - 20 - cw, ry + 3, -1, false);
         String many = " §7x" + Fmt.num(l.get(i).getValue());
         g.text(this.font, this.fit(sh.name(), w - 62 - cw - this.font.width(many)) + many, x + 33, ry + 3, Theme.rarity(sh.rarity()), false);
         String sub = a == null ? Fmt.tr("§8Attribut noch nicht gelesen", "§8Attribute not read yet") : "§7" + sh.ability() + " §8· " + (a.maxed() ? "§aMAX" : a.locked() ? "§c" + a.req()
            : "§7" + ShardText.step(a) + " §8· " + (a.ready() ? Fmt.tr("§a✔ bereit", "§a✔ ready") : "§f" + Fmt.num(a.own()) + "§7/" + Fmt.num(a.left()) + Hunt.eta(a)));
         g.text(this.font, this.fit(sub, w - 58), x + 33, ry + 14, -1, false);
         int hy = Math.max(top, ry);
         this.hit(x + 8, hy, w - 22, Math.min(bottom, ry + ROW - 3) - hy, () -> {
            chosen = sh.ability();
            this.scrollR = 0.0;
         }, null);
      }
      g.disableScissor();
      Chrome.scrollbar(g, x + w - 8, top, bottom - top, this.scroll, used, AC);
      int bx = x + 10;
      int by = bottom + 4;
      bx += Chrome.pill(g, this.font, bx, by, Fmt.tr("↺ Neue Session", "↺ New session"), false, AC, mx, my, this.adder(), () -> {
         Sessions.reset(Hunt.ID);
         Fx.sound("block.note_block.bass", 0.8F, 0.5F);
      }) + 6;
      Chrome.pill(g, this.font, bx, by, Fmt.tr("✥ Fenster verschieben", "✥ Move window"), false, AC, mx, my, this.adder(), () -> this.minecraft.gui.setScreen(new HudMoveScreen(this, Hunt.ID)));
   }

   private void details(GuiGraphicsExtractor g, int x, int y, int w, int h, ShardBook.Goal a, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, Fmt.tr("Ausgewählt", "Selected"), AC);
      if (a == null) {
         g.text(this.font, Fmt.tr("Nichts ausgewählt", "Nothing selected"), x + 12, y + 28, DIM, false);
         return;
      }
      Shards.Shard s = a.shard();
      int ix = x + 12;
      int iw = w - 26;
      int top = y + 24;
      int viewH = h - 24 - 28;
      g.enableScissor(x + 1, top, x + w - 1, top + viewH);
      int ry = top + 4 - (int)this.scrollR;
      int start = ry;
      HudCard.icon(g, ShardIcons.of(s), ix, ry, 20, DIM);
      g.text(this.font, this.fit(s.ability() + (a.level() > 0 ? " " + ShardText.roman(a.level()) : ""), iw - 26), ix + 26, ry + 1, Theme.rarity(s.rarity()), false);
      g.text(this.font, this.fit(s.name() + " Shard · " + s.side() + (s.family().isEmpty() ? "" : " · " + s.family()), iw - 26), ix + 26, ry + 12, MUTED, false);
      ry += 27;
      String effect = ShardConfig.I.effects.getOrDefault(s.ability(), "");
      if (!effect.isEmpty()) {
         ry = this.wrap(g, effect, ix, ry, iw, TEXT) + 4;
      }
      if (a.locked()) {
         ry = this.wrap(g, a.req(), ix, ry, iw, RED) + 4;
      }
      ry = this.row(g, ix, ry, iw, Fmt.tr("Du hast", "You have"), ShardText.shards(a.own()), TEXT);
      if (!a.maxed()) {
         if (a.reach() > a.level()) {
            ry = this.row(g, ix, ry, iw, Fmt.tr("Reicht bis Stufe", "Enough for level"), ShardText.roman(a.reach()), GREEN);
         }
         ry = this.row(g, ix, ry, iw, a.level() == 0 ? Fmt.tr("Freischalten", "Unlock") : Fmt.tr("Nächste Stufe", "Next level"), this.need(a, false), TEXT);
         ry = this.row(g, ix, ry, iw, Fmt.tr("Bis Stufe 10", "To level 10"), this.need(a, true), TEXT);
      }
      if (a.spare() > 0) {
         ry = this.row(g, ix, ry, iw, Fmt.tr("Übrig", "Spare"), Fmt.num(a.spare()) + " §8· §6" + Fmt.coins(a.spare() * ShardBook.price(s, true)), GREEN);
      }
      double buy = ShardBook.price(s, false);
      double order = ShardBook.price(s, true);
      if (buy > 0.0 || order > 0.0) {
         ry = this.row(g, ix, ry, iw, Fmt.tr("Sofortkauf", "Instant buy"), buy > 0.0 ? Fmt.coins(buy) : "–", GOLD);
         ry = this.row(g, ix, ry, iw, Fmt.tr("Kauf-Order", "Buy order"), order > 0.0 ? Fmt.coins(order) : "–", GOLD);
      } else {
         ry = this.wrap(g, Fmt.tr("Gerade kein Angebot im Bazaar", "No Bazaar offer right now"), ix, ry, iw, DIM) + 3;
      }
      ry = this.head(g, Fmt.tr("Alle Stufen", "All levels"), ix, ry + 5);
      int have = a.own();
      for (int i = 1; i <= s.steps().length; i++) {
         boolean done = a.level() >= i;
         boolean now = a.level() == i - 1;
         int n = now ? a.left() : s.steps()[i - 1];
         if (now) {
            Theme.round(g, ix - 4, ry - 2, iw + 8, 12, Theme.alpha(AC, 40));
         }
         int miss = done ? 0 : Math.max(0, n - have); // vorhandene Shards decken die nächsten Stufen
         have -= done ? 0 : n - miss;
         String right = done ? "§a✔" : miss == 0 ? Fmt.tr("§abereit", "§aready") : a.price() > 0.0 ? "§6" + Fmt.coins(miss * a.price()) : "§8–";
         g.text(this.font, ShardText.roman(i), ix, ry, done ? GREEN : now ? TEXT : MUTED, false);
         g.text(this.font, ShardText.shards(n), ix + 34, ry, done ? DIM : now ? TEXT : MUTED, false);
         g.text(this.font, right, ix + iw - this.font.width(right), ry, -1, false);
         ry += 11;
      }
      g.disableScissor();
      int used = ry - start + 6;
      this.maxScrollR = Math.max(0, used - viewH);
      this.scrollR = Math.max(0.0, Math.min(this.scrollR, this.maxScrollR));
      Chrome.scrollbar(g, x + w - 6, top, viewH, this.scrollR, used, AC);
      int by = y + h - 24;
      int bx = ix;
      if (ShardText.tradable(a)) {
         bx += Chrome.pill(g, this.font, bx, by, "Bazaar", true, AC, mx, my, this.adder(), () -> ShardText.act(a)) + 6;
      }
      if (!a.maxed()) {
         bx += Chrome.pill(g, this.font, bx, by, pinned(a) ? Fmt.tr("Lösen", "Unpin") : Fmt.tr("Anheften", "Pin"), false, AC, mx, my, this.adder(), () -> toggle(ShardConfig.D.pinned, a, 1.3F)) + 6;
         Chrome.pill(g, this.font, bx, by, hidden(a) ? Fmt.tr("Zeigen", "Show") : Fmt.tr("Ausblenden", "Hide"), false, AC, mx, my, this.adder(), () -> toggle(ShardConfig.D.hidden, a, 0.8F));
      }
   }

   /** „3 Shards · 37.2k“, mit Haken, wenn schon genug da ist. */
   private String need(ShardBook.Goal a, boolean max) {
      int n = a.missing(max);
      double c = a.cost(max);
      return ShardText.shards(max ? a.toMax() : a.left()) + (n == 0 ? " §a✔" : c > 0.0 ? " §8· §6" + Fmt.coins(c) : "");
   }

   @Override
   protected void scroll(double mx, double dy) {
      if (mx >= this.detailX) {
         this.scrollR = Math.max(0.0, Math.min(this.maxScrollR, this.scrollR - dy * 24.0));
      } else {
         this.scroll = Math.max(0.0, Math.min(this.maxScroll, this.scroll - dy * ROW));
      }
   }
}