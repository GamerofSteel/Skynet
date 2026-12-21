package net.skynet.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.Modules;
import net.skynet.SkyNetClient;
import net.skynet.common.Overlays;
import net.skynet.common.Theme;

/**
 * /skynet search: eine Suche über alles in SkyNet – Funktionen (mit Stichwörtern), jede Einstellung, Befehle,
 * Overlays, Tasten, Menüs und alle SkyBlock-Items. Tippfehler und halbe Wörter werden erkannt ({@link Fuzzy}).
 */
public final class UniSearch extends Screen {
   enum Kind {
      MENU("Menu", 0xFFFFC23D, 1.0),
      FEATURE("Feature", 0xFF55D6FF, 1.0),
      SETTING("Setting", 0xFF7CE07C, 0.96),
      COMMAND("Command", 0xFFC792EA, 0.94),
      OVERLAY("Overlay", 0xFFFF9F5A, 0.92),
      KEY("Key", 0xFFE0E0E0, 0.92),
      ITEM("Item", 0xFF8A93A6, 0.84);

      final String label;
      final int color;
      final double weight;

      Kind(String label, int color, double weight) {
         this.label = label;
         this.color = color;
         this.weight = weight;
      }
   }

   static final class Entry {
      Kind kind;
      String title;
      String sub;
      String nTitle;
      String nKeys;
      String action;
      SkyNetSettings.Opt opt;
      Object holder;
      String itemId;
      double score;
   }

   private static final int ROW = 24;
   private static String initial = "";
   private final List<Entry> all = new ArrayList<>();
   private List<Entry> shown = new ArrayList<>();
   private EditBox box;
   private String lastQuery = null;
   private int sel = 0;
   private double scroll = 0.0;
   private int mx;
   private int my;

   public UniSearch(String query) {
      super(Component.literal("SkyNet Search"));
      initial = query == null ? "" : query;
   }

   public boolean isPauseScreen() {
      return false;
   }

   protected void init() {
      if (this.all.isEmpty()) {
         build(this.all);
      }
      String old = this.box == null ? initial : this.box.getValue();
      int w = this.panelW();
      this.box = new EditBox(this.font, (this.width - w) / 2 + 10, 34, w - 20, 16, Component.literal("Search"));
      this.box.setMaxLength(80);
      this.box.setHint(Component.literal("Search settings, features, commands, items… typos are fine").withStyle(ChatFormatting.DARK_GRAY));
      this.box.setValue(old);
      this.addRenderableWidget(this.box);
      this.setInitialFocus(this.box);
   }

   private int panelW() {
      return Math.min(460, this.width - 30);
   }

   // ---------------- Index ----------------

   static void build(List<Entry> out) {
      // Funktionen und Menüs mit Stichwörtern
      try (InputStream in = UniSearch.class.getResourceAsStream("/assets/skynet/search.txt")) {
         if (in != null) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null;) {
               if (line.isBlank() || line.startsWith("#")) {
                  continue;
               }
               String[] p = line.split("\\|", -1);
               if (p.length < 5) {
                  continue;
               }
               add(out, p[0].equals("Menu") ? Kind.MENU : Kind.FEATURE, p[1], p[2], p[3], p[4]);
            }
         }
      } catch (Exception ignored) {
      }
      // jede Einstellung
      for (SkyNetSettings.Cat c : SkyNetSettings.CATS) {
         if (c.cfg() == null || c.module() != null && !Modules.on(c.module())) {
            continue;
         }
         Object h = SkyNetSettings.holder(c);
         for (SkyNetSettings.Opt o : SkyNetSettings.opts(c)) {
            Entry e = add(out, Kind.SETTING, o.label, c.name(), o.f.getName() + " " + c.name() + " " + c.key(), "find:" + o.label);
            e.opt = o;
            e.holder = h;
         }
         add(out, Kind.MENU, c.name() + " settings", "All options of " + c.name(), c.key() + " options einstellungen", "set:" + c.key());
      }
      // Tasten
      for (KeyMapping km : SkyNetSettings.skynetKeys()) {
         String n = Component.translatable(km.getName()).getString();
         add(out, Kind.KEY, n, "Key: " + km.getTranslatedKeyMessage().getString(), "key taste hotkey bind " + km.getName().replace('.', ' ').replace('_', ' '), "keys");
      }
      // Overlays
      for (Overlays.Entry o : Overlays.all()) {
         add(out, Kind.OVERLAY, o.title, o.group + " window", o.words() + " hud overlay window fenster", "overlay");
      }
      // Befehle direkt aus der Befehlsliste
      commands(out);
      // Items (Preis und Wiki)
      net.skynet.common.ItemData.names().forEach((id, name) -> {
         Entry e = add(out, Kind.ITEM, name, null, id.replace('_', ' '), "item");
         e.itemId = id;
      });
   }

   private static Entry add(List<Entry> out, Kind k, String title, String sub, String keys, String action) {
      Entry e = new Entry();
      e.kind = k;
      e.title = title.replaceAll("§.", "");
      e.sub = sub;
      e.nTitle = Fuzzy.norm(e.title);
      e.nKeys = Fuzzy.norm(keys + " " + (sub == null ? "" : sub));
      e.action = action;
      out.add(e);
      return e;
   }

   private static void commands(List<Entry> out) {
      var d = net.fabricmc.fabric.api.client.command.v2.ClientCommands.getActiveDispatcher();
      if (d == null) {
         return;
      }
      Set<String> seen = new HashSet<>();
      for (CommandNode<?> root : d.getRoot().getChildren()) {
         String n = root.getName();
         if (!(n.startsWith("skynet") || n.equals("sns") || n.equals("mm"))) {
            continue;
         }
         String desc = describe(n);
         walk(out, seen, root, "/" + n, desc, 0);
      }
   }

   private static void walk(List<Entry> out, Set<String> seen, CommandNode<?> node, String path, String desc, int depth) {
      if (node.getCommand() != null && seen.add(path)) {
         boolean arg = path.contains("<");
         add(out, Kind.COMMAND, path, desc, "befehl command " + desc, (arg ? "chat:" : "cmd:") + path.substring(1));
      }
      if (depth >= 2 || path.contains("<")) {
         return;
      }
      for (CommandNode<?> c : node.getChildren()) {
         if (c instanceof LiteralCommandNode<?> l) {
            walk(out, seen, c, path + " " + l.getLiteral(), desc, depth + 1);
         } else if (c instanceof ArgumentCommandNode<?, ?> a) {
            walk(out, seen, c, path + " <" + a.getName() + ">", desc, depth + 1);
         }
      }
   }

   /** Kurzinfo zu einem Befehl: aus der Modul-Liste (letzte Spalte nennt den Befehl). */
   static String describe(String root) {
      for (String[] m : Modules.ALL) {
         for (String part : m[4].split("[ ·]+")) {
            if (part.equals("/" + root)) {
               return m[1].replace("SkyNet ", "") + ": " + m[3];
            }
         }
      }
      return switch (root) {
         case "skynet" -> "SkyNet main menu and tools";
         case "sns", "skynetsettings" -> "SkyNet Settings";
         case "mm", "skynetmm" -> "Money methods";
         case "skynetmuseum" -> "Museum helper";
         case "skynetqol" -> "Inventory & QoL";
         default -> "SkyNet command";
      };
   }

   // ---------------- Suche ----------------

   static List<Entry> search(List<Entry> all, String query) {
      String q = Fuzzy.norm(query);
      List<Entry> l = new ArrayList<>();
      if (q.isEmpty()) {
         for (Entry e : all) {
            if (e.kind == Kind.MENU || e.kind == Kind.FEATURE) {
               e.score = 0;
               l.add(e);
            }
         }
         return l;
      }
      for (Entry e : all) {
         double s = Fuzzy.score(q, e.nTitle, e.nKeys);
         if (s >= 0.5) {
            e.score = s * e.kind.weight;
            l.add(e);
         }
      }
      l.sort(Comparator.comparingDouble((Entry e) -> -e.score).thenComparingInt(e -> e.kind.ordinal()).thenComparingInt(e -> e.title.length()));
      return l.size() > 80 ? new ArrayList<>(l.subList(0, 80)) : l;
   }

   private void refresh() {
      String q = this.box == null ? "" : this.box.getValue();
      if (!q.equals(this.lastQuery)) {
         this.lastQuery = q;
         this.shown = search(this.all, q);
         this.sel = 0;
         this.scroll = 0.0;
      }
   }

   // ---------------- Zeichnen ----------------

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, 0xD80B0E14);
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      this.mx = mx;
      this.my = my;
      this.refresh();
      int w = this.panelW();
      int x = (this.width - w) / 2;
      g.fill(x, 8, x + w, this.height - 8, 0xF0121722);
      g.fill(x, 8, x + w, 9, Theme.GOLD);
      g.text(this.font, "§6§lSkyNet §fSearch", x + 10, 17, -1, false);
      String info = this.box.getValue().isBlank() ? "§8Everything in SkyNet · type to search" : "§8" + this.shown.size() + (this.shown.size() >= 80 ? "+" : "") + " results";
      g.text(this.font, info, x + w - 10 - this.font.width(info), 17, -1, false);
      int top = 56;
      int bottom = this.height - 26;
      int listH = bottom - top;
      int max = Math.max(0, this.shown.size() * ROW - listH);
      this.scroll = Math.max(0.0, Math.min(max, this.scroll));
      g.enableScissor(x, top, x + w, bottom);
      int y = top - (int)this.scroll;
      for (int i = 0; i < this.shown.size(); i++, y += ROW) {
         if (y + ROW < top || y > bottom) {
            continue;
         }
         this.row(g, this.shown.get(i), i, x + 6, y, w - 12);
      }
      g.disableScissor();
      if (this.shown.isEmpty()) {
         g.text(this.font, "§7Nothing found. Try fewer or other words.", x + 12, top + 8, -1, false);
      }
      if (max > 0) {
         int bh = Math.max(20, listH * listH / (this.shown.size() * ROW));
         int by = top + (int)((listH - bh) * (this.scroll / max));
         g.fill(x + w - 4, by, x + w - 2, by + bh, 0x60FFFFFF);
      }
      g.text(this.font, "§8↑↓ select · Enter open · click a setting's switch to toggle it · Esc close", x + 10, this.height - 20, -1, false);
      super.extractRenderState(g);
   }

   private void row(GuiGraphicsExtractor g, Entry e, int i, int x, int y, int w) {
      boolean hov = this.mx >= x && this.mx < x + w && this.my >= y && this.my < y + ROW - 2;
      if (i == this.sel || hov) {
         g.fill(x, y, x + w, y + ROW - 2, i == this.sel ? 0x30FFC23D : 0x18FFFFFF);
      }
      // Art-Chip
      int cw = 50;
      g.fill(x + 4, y + 6, x + 4 + cw, y + 16, Theme.alpha(e.kind.color, 50));
      g.text(this.font, e.kind.label, x + 4 + (cw - this.font.width(e.kind.label)) / 2, y + 7, e.kind.color, false);
      String right = this.right(e);
      int rw = right.isEmpty() ? 0 : this.font.width(right) + 8;
      int tx = x + cw + 12;
      String sub = e.sub;
      if (e.kind == Kind.ITEM) {
         double p = net.skynet.Data.value(e.itemId);
         sub = p > 0.0 ? "Price " + net.skynet.common.ItemSession.coinsFmt(p) + " · Enter opens the wiki" : "Enter opens the wiki";
      }
      if (sub == null || sub.isEmpty()) {
         g.text(this.font, Theme.fit(this.font, "§f" + e.title, w - cw - 16 - rw), tx, y + 7, -1, false);
      } else {
         g.text(this.font, Theme.fit(this.font, "§f" + e.title, w - cw - 16 - rw), tx, y + 2, -1, false);
         g.text(this.font, Theme.fit(this.font, "§7" + sub, w - cw - 16 - rw), tx, y + 12, -1, false);
      }
      if (!right.isEmpty()) {
         g.text(this.font, right, x + w - rw + 2, y + 7, -1, false);
      }
   }

   /** Rechts in der Zeile: aktueller Wert einer Einstellung. */
   private String right(Entry e) {
      if (e.opt == null || e.holder == null) {
         return "";
      }
      try {
         Class<?> t = e.opt.f.getType();
         if (t == boolean.class) {
            return e.opt.f.getBoolean(e.holder) ? "§a● ON" : "§8○ OFF";
         }
         if (t == int.class) {
            int v = e.opt.f.getInt(e.holder);
            return "§e" + (e.opt.names != null && v >= 0 && v < e.opt.names.length ? e.opt.names[v] : String.valueOf(v));
         }
         if (t == float.class) {
            return "§e" + Math.round(e.opt.f.getFloat(e.holder) * 100) + "%";
         }
      } catch (Exception ignored) {
      }
      return "";
   }

   // ---------------- Aktionen ----------------

   private void open(Entry e, boolean onSwitch) {
      Minecraft mc = Minecraft.getInstance();
      net.skynet.common.Fx.sound("ui.button.click", 1.0F, 0.4F);
      if (e.opt != null && e.holder != null && e.opt.f.getType() == boolean.class && onSwitch) {
         try {
            e.opt.f.setBoolean(e.holder, !e.opt.f.getBoolean(e.holder));
            SkyNetSettings.save(e.opt.cat);
         } catch (Exception ignored) {
         }
         return;
      }
      String a = e.action;
      if (a.startsWith("find:")) {
         mc.gui.setScreen(SkyNetSettings.find(a.substring(5)));
      } else if (a.startsWith("set:")) {
         mc.gui.setScreen(SkyNetSettings.create(a.substring(4)));
      } else if (a.equals("keys")) {
         mc.gui.setScreen(SkyNetSettings.create("keys"));
      } else if (a.equals("overlay")) {
         mc.gui.setScreen(new net.skynet.common.OverlayScreen(null));
      } else if (a.startsWith("menu:")) {
         Runnable r = SkyNetSettings.opener(a.substring(5));
         mc.gui.setScreen(null);
         if (r != null) {
            r.run();
         }
      } else if (a.startsWith("tab:")) {
         mc.gui.setScreen(null);
         SkyNetClient.open(Math.max(0, net.skynet.gui.SkyNetScreen.TAB_KEYS.indexOf(a.substring(4))));
      } else if (a.startsWith("cmd:")) {
         mc.gui.setScreen(null);
         SkyNetSettings.clientCommand(a.substring(4));
      } else if (a.startsWith("chat:")) {
         String c = a.substring(5);
         int lt = c.indexOf(" <");
         mc.gui.setScreen(new ChatScreen("/" + (lt > 0 ? c.substring(0, lt) + " " : c + " "), false));
      } else if (a.equals("item") && e.itemId != null) {
         String url = "https://hypixel-skyblock.fandom.com/wiki/Special:Search?query=" + java.net.URLEncoder.encode(e.title, StandardCharsets.UTF_8) + "&go=Go";
         try {
            net.skynet.compat.Mc.openUri(url);
         } catch (Throwable ignored) {
         }
      }
   }

   private int rowAt(double px, double py) {
      int w = this.panelW();
      int x = (this.width - w) / 2;
      if (px < x || px > x + w || py < 56 || py > this.height - 26) {
         return -1;
      }
      int i = (int)((py - 56 + this.scroll) / ROW);
      return i >= 0 && i < this.shown.size() ? i : -1;
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      if (super.mouseClicked(e, doubled)) {
         return true;
      }
      int i = this.rowAt(e.x(), e.y());
      if (i >= 0) {
         int w = this.panelW();
         int x = (this.width - w) / 2;
         this.sel = i;
         this.open(this.shown.get(i), e.x() > x + w - 70);
         return true;
      }
      return false;
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.scroll -= v * ROW * 2;
      return true;
   }

   public boolean keyPressed(KeyEvent e) {
      int k = e.key();
      if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_UP) {
         if (!this.shown.isEmpty()) {
            this.sel = Math.floorMod(this.sel + (k == InputConstants.KEY_DOWN ? 1 : -1), this.shown.size());
            int listH = this.height - 26 - 56;
            this.scroll = Math.max(Math.min(this.scroll, this.sel * ROW), (this.sel + 1) * ROW - listH);
         }
         return true;
      }
      if ((k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) && !this.shown.isEmpty()) {
         this.open(this.shown.get(Math.min(this.sel, this.shown.size() - 1)), false);
         return true;
      }
      return super.keyPressed(e);
   }

   // ---------------- Befehl ----------------

   private static volatile String pending = null;

   /** /skynet search [text]: nach dem Schließen des Chats öffnen. */
   public static void request(String query) {
      pending = query == null ? "" : query;
   }

   public static void tick(Minecraft mc) {
      String p = pending;
      if (p != null && mc.gui.screen() == null) {
         pending = null;
         mc.gui.setScreen(new UniSearch(p));
      }
   }

   static String lower(String s) {
      return s.toLowerCase(Locale.ROOT);
   }
}
