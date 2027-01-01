package net.skynet.gui;

import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.Modules;
import net.skynet.common.HudMoveScreen;

/**
 * SkyNet Settings: ein Fenster für alles.
 * - Tastenbelegung aller SkyNet-Tasten ändern (z. B. Slayer-Menü auf B), mit Konflikt-Anzeige.
 * - Module an/aus.
 * - Alle Einstellungen jedes Moduls (automatisch aus den Config-Klassen gelesen) + Suche über alles.
 * Öffnen: Taste (Standard Rechts-Shift), /sns oder /skynetsettings.
 */
public class SkyNetSettings extends Screen {
   /** Kategorie: Schlüssel, Anzeigename, Config-Klasse (Feld D/S + save()), Modul-ID für „an?“ */
   record Cat(String key, String name, String cfg, String module) {
   }

   static final List<Cat> CATS = List.of(
      new Cat("keys", "Keybinds", null, null),
      new Cat("modules", "Modules", null, null),
      new Cat("hud", "HUD positions", null, null),
      new Cat("general", "General", "net.skynet.Store", null),
      new Cat("slayer", "Slayer", "net.skynet.slayer.Config", "slayer"),
      new Cat("dungeons", "Dungeons", "net.skynet.dungeons.Config", "dungeons"),
      new Cat("hollows", "Crystal Hollows", "net.skynet.hollows.Config", "hollows"),
      new Cat("mining", "Mining", "net.skynet.mining.MiningConfig", "mining"),
      new Cat("farming", "Farming", "net.skynet.farming.FarmingConfig", "farming"),
      new Cat("fishing", "Fishing", "net.skynet.fishing.FishingConfig", "fishing"),
      new Cat("foraging", "Foraging", "net.skynet.foraging.ForagingConfig", "foraging"),
      new Cat("hunting", "Hunting", "net.skynet.hunting.ShardConfig", "hunting"),
      new Cat("crimson", "Crimson Isle", "net.skynet.crimson.CrimsonConfig", "crimson"),
      new Cat("hoppity", "Hoppity & Rift", "net.skynet.hoppity.HoppityConfig", "hoppity"),
      new Cat("experiments", "Experiments", "net.skynet.experiments.ExpConfig", "experiments"),
      new Cat("accessories", "Accessories", "net.skynet.accessory.AccConfig", "accessories"),
      new Cat("diana", "Diana", "net.skynet.diana.Config", "diana"),
      new Cat("money", "Money", "net.skynet.money.MoneyConfig", "money"),
      new Cat("bazaar", "Bazaar", "net.skynet.bazaar.BzConfig", "bazaar"),
      new Cat("music", "Music", "net.skynet.music.Config", "music"),
      new Cat("inventory", "Inventory & QoL", "net.skynet.qol.QolConfig", null)
   );

   /** Int-Felder, die einstellbar sind: Name (endsWith) → {min, max, step}. Alles andere ist interner Zustand. */
   private static final Map<String, int[]> RANGE = new LinkedHashMap<>();
   private static final Map<String, String[]> NAMES = new LinkedHashMap<>();

   static {
      RANGE.put("MinRarity", new int[]{0, 5, 1});
      RANGE.put("creatureCap", new int[]{5, 60, 1});
      RANGE.put("topShards", new int[]{0, 10, 1});
      RANGE.put("minRank", new int[]{1, 4, 1});
      RANGE.put("treasureMinRank", new int[]{1, 4, 1});
      RANGE.put("Corner", new int[]{0, 3, 1});
      RANGE.put("corner", new int[]{0, 3, 1});
      RANGE.put("hudScale", new int[]{1, 4, 1});
      RANGE.put("spinSec", new int[]{2, 30, 1});
      RANGE.put("seaLumiesMin", new int[]{1, 4, 1});
      RANGE.put("autoCloseSec", new int[]{0, 30, 1});
      RANGE.put("shareSec", new int[]{10, 300, 5});
      RANGE.put("teaseChance", new int[]{0, 100, 5});
      RANGE.put("teases", new int[]{0, 5, 1});
      RANGE.put("gambleMode", new int[]{0, 3, 1});
      RANGE.put("secretRange", new int[]{10, 100, 5});
      RANGE.put("markerRange", new int[]{50, 2000, 50});
      RANGE.put("mapPx", new int[]{80, 400, 10});
      RANGE.put("mapSize", new int[]{0, 2, 1});
      RANGE.put("mapOpacity", new int[]{10, 100, 5});
      RANGE.put("rarityOpacity", new int[]{20, 100, 5});
      RANGE.put("volume", new int[]{0, 100, 5});
      RANGE.put("volStep", new int[]{1, 20, 1});
      RANGE.put("bass", new int[]{-10, 10, 1});
      RANGE.put("treble", new int[]{-10, 10, 1});
      RANGE.put("speed", new int[]{50, 200, 5});
      RANGE.put("hudSize", new int[]{50, 200, 10});
      RANGE.put("guessMinutes", new int[]{1, 120, 1});
      RANGE.put("maxGuesses", new int[]{1, 50, 1});
      RANGE.put("subGuesses", new int[]{0, 10, 1});
      RANGE.put("beamFrom", new int[]{0, 100, 5});
      RANGE.put("warpMinSave", new int[]{0, 100, 5});
      RANGE.put("alarmLead", new int[]{0, 60, 1});
      RANGE.put("swingSpeed", new int[]{50, 200, 25});
      RANGE.put("useAnimSpeed", new int[]{50, 200, 25});
      RANGE.put("heldItemSize", new int[]{50, 120, 5});
      RANGE.put("lookahead", new int[]{1, 3, 1});
      RANGE.put("topItems", new int[]{0, 10, 1});
      RANGE.put("topCreatures", new int[]{0, 10, 1});
      RANGE.put("maxBeams", new int[]{1, 3, 1});
      RANGE.put("maxOrders", new int[]{1, 14, 1});
      RANGE.put("flipBudget", new int[]{5, 1000, 5});
      RANGE.put("solverSteps", new int[]{1, 3, 1});
      RANGE.put("previewOpacity", new int[]{10, 100, 5});
      RANGE.put("bestOpacity", new int[]{10, 100, 5});
      RANGE.put("manualSweep", new int[]{0, 2500, 10});
      RANGE.put("clipMinRank", new int[]{1, 5, 1});
      NAMES.put("MinRarity", new String[]{"Common", "Uncommon", "Rare", "Epic", "Legendary", "Mythic"});
      NAMES.put("clipMinRank", new String[]{"", "Rare", "Very rare", "Crazy rare", "RNGesus", "Golden"});
   }

   private static String cat = "keys";
   private static double scroll = 0.0;
   private final Screen parent;
   private EditBox search;
   private final List<Hit> hits = new ArrayList<>();
   private KeyMapping listening = null;
   private int contentH = 0;
   private int mx;
   private int my;

   record Hit(int x, int y, int w, int h, Runnable run) {
      boolean in(double px, double py) {
         return px >= this.x && px < this.x + this.w && py >= this.y && py < this.y + this.h;
      }
   }

   public SkyNetSettings(Screen parent, String category) {
      super(Component.literal("SkyNet Settings"));
      this.parent = parent;
      if (category != null) {
         for (Cat c : CATS) {
            if (c.key.equals(category)) {
               cat = category;
               scroll = 0.0;
            }
         }
      }
   }

   private static String preset;

   /** Einstellungen mit vorausgefüllter Suche (aus der universellen Suche). */
   public static Screen find(String query) {
      preset = query;
      return new SkyNetSettings(null, null);
   }

   /** Zum Öffnen aus anderen Modulen. */
   public static Screen create(String category) {
      return new SkyNetSettings(Minecraft.getInstance().gui.screen(), category);
   }

   public boolean isPauseScreen() {
      return false;
   }

   protected void init() {
      String old = this.search == null ? "" : this.search.getValue();
      if (preset != null) {
         old = preset;
         preset = null;
      }
      this.search = new EditBox(this.font, 150, 14, Math.min(220, this.width - 170), 14, Component.literal("Search"));
      this.search.setHint(Component.literal("Search all settings…").withStyle(ChatFormatting.DARK_GRAY));
      this.search.setValue(old);
      this.search.setResponder(s -> scroll = 0.0);
      this.addRenderableWidget(this.search);
   }

   // ---------------- Zeichnen ----------------

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, 0xE00B0E14);
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      this.mx = mx;
      this.my = my;
      this.hits.clear();
      // Seitenleiste
      g.fill(0, 0, 136, this.height, Theme.SIDE);
      g.text(this.font, "§6§lSkyNet §fSettings", 10, 14, -1, false);
      g.text(this.font, "§8v" + Modules.version(), 10, 26, -1, false);
      int y = 44;
      for (Cat c : CATS) {
         boolean sel = c.key.equals(cat) && this.query().isEmpty();
         boolean hov = mx < 136 && my >= y - 3 && my < y + 13;
         if (sel) {
            g.fill(4, y - 3, 132, y + 13, Theme.alpha(Theme.GOLD, 60));
            g.fill(4, y - 3, 6, y + 13, Theme.GOLD);
         } else if (hov) {
            g.fill(4, y - 3, 132, y + 13, 0x20FFFFFF);
         }
         boolean off = c.module != null && !Modules.on(c.module);
         g.text(this.font, (off ? "§8" : sel ? "§f" : "§7") + c.name + (off ? " §8(off)" : ""), 12, y + 1, -1, false);
         String k = c.key;
         this.hits.add(new Hit(4, y - 3, 128, 16, () -> {
            cat = k;
            scroll = 0.0;
            this.search.setValue("");
         }));
         y += 17;
      }
      // Inhalt
      int cx = 150;
      int cw = Math.min(460, this.width - cx - 14);
      int top = 36;
      g.enableScissor(cx - 4, top, cx + cw + 4, this.height - 6);
      int cy = top + 4 - (int)scroll;
      int start = cy;
      if (!this.query().isEmpty()) {
         cy = this.searchPage(g, cx, cy, cw);
      } else {
         switch (cat) {
            case "keys" -> cy = this.keysPage(g, cx, cy, cw);
            case "modules" -> cy = this.modulesPage(g, cx, cy, cw);
            case "hud" -> cy = this.hudPage(g, cx, cy, cw);
            default -> {
               for (Cat c : CATS) {
                  if (c.key.equals(cat)) {
                     cy = this.configPage(g, c, cx, cy, cw, null);
                  }
               }
            }
         }
      }
      g.disableScissor();
      this.contentH = cy - start;
      int max = Math.max(0, this.contentH - (this.height - top - 10));
      scroll = Math.max(0.0, Math.min(max, scroll));
      if (max > 0) {
         int bh = Math.max(20, (this.height - top - 10) * (this.height - top - 10) / Math.max(1, this.contentH));
         int by = top + (int)((this.height - top - 10 - bh) * (scroll / max));
         g.fill(cx + cw + 6, by, cx + cw + 8, by + bh, 0x60FFFFFF);
      }
      // Hits außerhalb des sichtbaren Bereichs entfernen
      this.hits.removeIf(h -> h.x >= cx - 4 && (h.y + h.h <= top || h.y >= this.height - 6));
      super.extractRenderState(g);
   }

   private String query() {
      return this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
   }

   private int header(GuiGraphicsExtractor g, int x, int y, int w, String title, String sub) {
      g.text(this.font, "§f§l" + title, x, y, -1, false);
      if (sub != null) {
         g.text(this.font, Theme.fit(this.font, "§7" + sub, w), x, y + 12, -1, false);
         y += 12;
      }
      g.fill(x, y + 13, x + w, y + 14, Theme.LINE2);
      return y + 20;
   }

   private boolean over(int x, int y, int w, int h) {
      return this.mx >= x && this.mx < x + w && this.my >= y && this.my < y + h;
   }

   private int button(GuiGraphicsExtractor g, int x, int y, String label, boolean primary, Runnable run) {
      int w = this.font.width(label) + 12;
      boolean hov = this.over(x, y, w, 14);
      g.fill(x, y, x + w, y + 14, primary ? (hov ? Theme.GOLD2 : Theme.GOLD) : (hov ? Theme.LINE2 : Theme.CARD2));
      g.text(this.font, label, x + 6, y + 3, primary ? Theme.ON_GOLD : (hov ? Theme.TEXT : Theme.MUTE), false);
      this.hits.add(new Hit(x, y, w, 14, run));
      return w;
   }

   private void toggle(GuiGraphicsExtractor g, int x, int y, boolean on, Runnable run) {
      int w = 24;
      boolean hov = this.over(x, y, w, 12);
      g.fill(x, y, x + w, y + 12, on ? Theme.alpha(Theme.UP, hov ? 255 : 210) : (hov ? Theme.LINE2 : Theme.CARD2));
      g.fill(on ? x + w - 11 : x + 1, y + 1, on ? x + w - 1 : x + 11, y + 11, on ? 0xFF0B0E14 : Theme.MUTE);
      this.hits.add(new Hit(x - 2, y - 2, w + 4, 16, run));
   }

   // ---------------- Tastenbelegung ----------------

   private int keysPage(GuiGraphicsExtractor g, int x, int y, int w) {
      y = this.header(g, x, y, w, "Keybinds", "Click a key, then press the new one. ESC = cancel, Backspace = unbind. Saved to options.txt.");
      Minecraft mc = Minecraft.getInstance();
      String lastCat = null;
      for (KeyMapping km : skynetKeys()) {
         String c = km.getCategory().label().getString();
         if (!c.equals(lastCat)) {
            lastCat = c;
            g.text(this.font, "§6" + c, x, y + 4, -1, false);
            y += 16;
         }
         boolean hov = this.over(x, y - 2, w, 18);
         if (hov) {
            g.fill(x - 2, y - 2, x + w, y + 16, 0x18FFFFFF);
         }
         g.text(this.font, "§f" + Component.translatable(km.getName()).getString(), x + 6, y + 3, -1, false);
         String conflict = conflict(mc, km);
         int bx = x + w - 200;
         boolean lis = km == this.listening;
         String keyTxt = lis ? "§e> press a key <" : (km.isUnbound() ? "§8not set" : (conflict != null ? "§c" : "§a") + km.getTranslatedKeyMessage().getString());
         int kw = 96;
         boolean khov = this.over(bx, y - 1, kw, 14);
         g.fill(bx, y - 1, bx + kw, y + 13, lis ? Theme.alpha(Theme.GOLD, 90) : (khov ? Theme.LINE2 : Theme.CARD2));
         g.text(this.font, keyTxt, bx + kw / 2 - this.font.width(keyTxt) / 2, y + 2, -1, false);
         this.hits.add(new Hit(bx, y - 1, kw, 14, () -> this.listening = km));
         int rx = bx + kw + 6;
         if (!km.isDefault()) {
            rx += this.button(g, rx, y - 1, "Reset", false, () -> this.bind(km, km.getDefaultKey())) + 4;
         }
         if (!km.isUnbound()) {
            this.button(g, rx, y - 1, "✕", false, () -> this.bind(km, InputConstants.UNKNOWN));
         }
         if (conflict != null) {
            g.text(this.font, Theme.fit(this.font, "§c⚠ also " + conflict, bx - x - 140), x + 140, y + 3, -1, false);
         }
         y += 18;
      }
      return y + 10;
   }

   static List<KeyMapping> skynetKeys() {
      List<KeyMapping> l = new ArrayList<>();
      for (KeyMapping km : Minecraft.getInstance().options.keyMappings) {
         if (km.getName().startsWith("key.skynet")) {
            l.add(km);
         }
      }
      l.sort(java.util.Comparator.comparingInt((KeyMapping k) -> k.getName().startsWith("key.skynet.") ? 0 : 1)
         .thenComparing(k -> k.getCategory().label().getString()));
      return l;
   }

   private static String conflict(Minecraft mc, KeyMapping km) {
      if (km.isUnbound()) {
         return null;
      }
      for (KeyMapping o : mc.options.keyMappings) {
         if (o != km && !o.isUnbound() && o.same(km)) {
            return Component.translatable(o.getName()).getString();
         }
      }
      return null;
   }

   private void bind(KeyMapping km, InputConstants.Key key) {
      Minecraft mc = Minecraft.getInstance();
      km.setKey(key);
      KeyMapping.resetMapping();
      mc.options.save();
      this.listening = null;
   }

   // ---------------- Module ----------------

   private int modulesPage(GuiGraphicsExtractor g, int x, int y, int w) {
      y = this.header(g, x, y, w, "Modules", "Turn whole parts of SkyNet on or off. Takes effect after a restart.");
      for (String[] m : Modules.ALL) {
         String id = m[0];
         boolean run = Modules.on(id);
         boolean want = Modules.wanted(id);
         g.text(this.font, (want ? "§f" : "§7") + m[1], x + 6, y, -1, false);
         g.text(this.font, Theme.fit(this.font, "§8" + m[3] + " · " + m[4], w - 120), x + 6, y + 11, -1, false);
         if (run != want) {
            g.text(this.font, "§6after restart", x + w - 110, y + 4, -1, false);
         }
         this.toggle(g, x + w - 30, y + 3, want, () -> Modules.set(id, !Modules.wanted(id)));
         y += 26;
      }
      if (Modules.restartNeeded()) {
         g.text(this.font, "§6⟳ Restart Minecraft for the change to apply", x + 6, y + 4, -1, false);
         y += 16;
      }
      return y + 10;
   }

   // ---------------- HUD ----------------

   private int hudPage(GuiGraphicsExtractor g, int x, int y, int w) {
      y = this.header(g, x, y, w, "HUD positions", "Every overlay in one place: move, resize, hide, search. Also: /skynet overlay");
      this.button(g, x + 6, y, "Open overlay editor", true, () -> this.minecraft.gui.setScreen(new net.skynet.common.OverlayScreen(this)));
      y += 22;
      Object[][] more = {
         {"Slayer HUD (also width)", "skynets hud"}
      };
      for (Object[] o : more) {
         String cmd = (String)o[1];
         this.button(g, x + 6, y, "Move " + o[0], false, () -> {
            this.minecraft.gui.setScreen(null);
            clientCommand(cmd);
         });
         y += 20;
      }
      return y + 10;
   }

   // ---------------- Config per Reflection ----------------

   static final class Opt {
      Cat cat;
      Field f;
      String label;
      int[] range;
      String[] names;
   }

   private static final Map<String, List<Opt>> OPTS = new LinkedHashMap<>();

   static Object holder(Cat c) {
      try {
         Class<?> k = Class.forName(c.cfg);
         for (String n : new String[]{"D", "S"}) {
            try {
               Field f = k.getField(n);
               if (Modifier.isStatic(f.getModifiers())) {
                  return f.get(null);
               }
            } catch (NoSuchFieldException ignored) {
            }
         }
      } catch (Throwable ignored) {
      }
      return null;
   }

   static void save(Cat c) {
      try {
         Class<?> k = Class.forName(c.cfg);
         Method m = k.getMethod("save");
         m.invoke(null);
      } catch (Throwable ignored) {
      }
   }

   static String label(String field) {
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < field.length(); i++) {
         char ch = field.charAt(i);
         if (i > 0 && Character.isUpperCase(ch) && !Character.isUpperCase(field.charAt(i - 1))) {
            b.append(' ');
            b.append(Character.toLowerCase(ch));
         } else {
            b.append(i == 0 ? Character.toUpperCase(ch) : ch);
         }
      }
      return b.toString().replace("hud", "HUD").replace("Hud", "HUD").replace(" mf", " MF").replace("rng", "RNG");
   }

   static List<Opt> opts(Cat c) {
      List<Opt> cached = OPTS.get(c.key);
      if (cached != null) {
         return cached;
      }
      Object h = holder(c);
      if (h == null) {
         return List.of(); // nicht merken: später nochmal versuchen
      }
      List<Opt> l = scan(c, h.getClass());
      OPTS.put(c.key, l);
      return l;
   }

   /** Einstellbare Felder einer Config-Datenklasse. */
   static List<Opt> scan(Cat c, Class<?> type) {
      {
         List<Opt> l = new ArrayList<>();
         for (Field f : type.getFields()) {
            int mod = f.getModifiers();
            if (Modifier.isStatic(mod) || Modifier.isTransient(mod) || Modifier.isFinal(mod) || f.getName().equals("keyDefaulted")
               || f.getName().toLowerCase(Locale.ROOT).contains("skyblocker")) {
               continue;
            }
            Class<?> t = f.getType();
            Opt o = new Opt();
            o.cat = c;
            o.f = f;
            o.label = label(f.getName());
            if (t == boolean.class) {
               l.add(o);
            } else if (t == int.class) {
               for (Map.Entry<String, int[]> e : RANGE.entrySet()) {
                  if (f.getName().endsWith(e.getKey())) {
                     o.range = e.getValue();
                     o.names = NAMES.get(e.getKey());
                     break;
                  }
               }
               if (o.range != null) {
                  l.add(o);
               }
            } else if (t == float.class && f.getName().endsWith("Scale")) {
               o.range = new int[]{5, 30, 1};
               l.add(o);
            }
         }
         return l;
      }
   }

   private int configPage(GuiGraphicsExtractor g, Cat c, int x, int y, int w, String filter) {
      boolean run = c.module == null || Modules.on(c.module);
      if (filter == null) {
         y = this.header(g, x, y, w, c.name, run ? "All options of this part. More (lists, positions) in its own menu." : "This part is turned off (Modules).");
         int bx = x;
         Runnable open = opener(c.key);
         if (open != null && run) {
            bx += this.button(g, bx, y, "Open " + c.name + " menu", true, open) + 6;
         }
         if (List.of("mining", "farming", "fishing", "foraging", "hunting", "hollows", "bazaar", "crimson", "hoppity").contains(c.key) && run) {
            String id = c.key.equals("hollows") ? "commissions" : c.key;
            this.button(g, bx, y, "Move window", false, () -> this.minecraft.gui.setScreen(new HudMoveScreen(this, id)));
         }
         y += 22;
      }
      if (!run) {
         return y + 10;
      }
      Object h = holder(c);
      for (Opt o : opts(c)) {
         if (filter != null && !this.matches(o, filter)) {
            continue;
         }
         y = this.optRow(g, o, h, x, y, w);
      }
      return y + 8;
   }

   private boolean matches(Opt o, String q) {
      return o.label.toLowerCase(Locale.ROOT).contains(q) || o.f.getName().toLowerCase(Locale.ROOT).contains(q) || o.cat.name.toLowerCase(Locale.ROOT).contains(q)
         || Fuzzy.score(Fuzzy.norm(q), Fuzzy.norm(o.label), Fuzzy.norm(o.f.getName() + " " + o.cat.name)) >= 0.55;
   }

   private int optRow(GuiGraphicsExtractor g, Opt o, Object h, int x, int y, int w) {
      if (h == null) {
         return y;
      }
      boolean hov = this.over(x, y - 2, w, 16);
      if (hov) {
         g.fill(x - 2, y - 2, x + w, y + 14, 0x14FFFFFF);
      }
      g.text(this.font, Theme.fit(this.font, "§f" + o.label, w - 130), x + 6, y + 2, -1, false);
      try {
         Class<?> t = o.f.getType();
         if (t == boolean.class) {
            boolean v = o.f.getBoolean(h);
            this.toggle(g, x + w - 30, y, v, () -> this.set(o, h, !v));
         } else if (t == int.class) {
            int v = o.f.getInt(h);
            String vs = o.names != null && v >= 0 && v < o.names.length ? o.names[v] : String.valueOf(v);
            this.stepper(g, x + w - 120, y - 1, vs, () -> this.set(o, h, Math.max(o.range[0], v - o.range[2])),
               () -> this.set(o, h, Math.min(o.range[1], v + o.range[2])));
         } else if (t == float.class) {
            float v = o.f.getFloat(h);
            this.stepper(g, x + w - 120, y - 1, Math.round(v * 100.0F) + "%", () -> this.set(o, h, Math.max(0.5F, Math.round((v - 0.1F) * 10.0F) / 10.0F)),
               () -> this.set(o, h, Math.min(3.0F, Math.round((v + 0.1F) * 10.0F) / 10.0F)));
         }
      } catch (Throwable ignored) {
      }
      return y + 17;
   }

   private void stepper(GuiGraphicsExtractor g, int x, int y, String value, Runnable minus, Runnable plus) {
      this.button(g, x, y, "−", false, minus);
      int vw = 84;
      g.text(this.font, "§e" + value, x + 18 + vw / 2 - this.font.width(value) / 2, y + 3, -1, false);
      this.button(g, x + 18 + vw, y, "+", false, plus);
   }

   private void set(Opt o, Object h, Object v) {
      try {
         o.f.set(h, v);
         save(o.cat);
      } catch (Throwable ignored) {
      }
   }

   private int searchPage(GuiGraphicsExtractor g, int x, int y, int w) {
      String q = this.query();
      y = this.header(g, x, y, w, "Search: " + q, null);
      int found = 0;
      // Tasten
      for (KeyMapping km : skynetKeys()) {
         String n = Component.translatable(km.getName()).getString();
         if (n.toLowerCase(Locale.ROOT).contains(q)) {
            g.text(this.font, "§6Key §f" + n + " §7= §a" + km.getTranslatedKeyMessage().getString(), x + 6, y + 2, -1, false);
            this.hits.add(new Hit(x, y - 2, w, 16, () -> {
               cat = "keys";
               this.search.setValue("");
            }));
            y += 17;
            found++;
         }
      }
      for (Cat c : CATS) {
         if (c.cfg == null || c.module != null && !Modules.on(c.module)) {
            continue;
         }
         Object h = holder(c);
         boolean head = false;
         for (Opt o : opts(c)) {
            if (this.matches(o, q)) {
               if (!head) {
                  head = true;
                  g.text(this.font, "§6" + c.name, x, y + 4, -1, false);
                  y += 16;
               }
               y = this.optRow(g, o, h, x, y, w);
               found++;
            }
         }
      }
      if (found == 0) {
         g.text(this.font, "§8Nothing found.", x + 6, y + 2, -1, false);
         y += 16;
      }
      return y;
   }

   /** Eigenen Client-Befehl (z. B. „skynets hud“) direkt ausführen, ohne Server. */
   static void clientCommand(String cmd) {
      Minecraft mc = Minecraft.getInstance();
      try {
         if (mc.getConnection() != null) {
            net.fabricmc.fabric.api.client.command.v2.ClientCommands.getActiveDispatcher()
               .execute(cmd, (net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource)(Object)mc.getConnection().getSuggestionsProvider());
         }
      } catch (Throwable t) {
         net.skynet.common.Fx.msg("§6[SkyNet]", "§cCould not run /" + cmd);
      }
   }

   static Runnable opener(String key) {
      return switch (key) {
         case "general" -> () -> Minecraft.getInstance().gui.setScreen(new SkyNetScreen(0));
         case "slayer" -> net.skynet.slayer.SlayerClient::open;
         case "dungeons" -> net.skynet.dungeons.DungeonsClient::open;
         case "hollows" -> net.skynet.hollows.HollowsClient::open;
         case "diana" -> net.skynet.diana.DianaClient::open;
         case "music" -> net.skynet.music.MusicClient::open;
         case "money" -> net.skynet.money.MoneyClient::open;
         case "bazaar" -> net.skynet.bazaar.BazaarClient::open;
         case "accessories" -> net.skynet.accessory.AccPanel::open;
         case "hunting" -> net.skynet.hunting.ShardPanel::open;
         default -> null;
      };
   }

   // ---------------- Eingabe ----------------

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      if (this.listening != null) {
         if (net.skynet.compat.Mc.button(e) >= 2) {
            this.bind(this.listening, InputConstants.Type.MOUSE.getOrCreate(e.button()));
         } else {
            this.listening = null;
         }
         return true;
      }
      if (super.mouseClicked(e, doubled)) {
         return true;
      }
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (h.in(e.x(), e.y())) {
            h.run.run();
            net.skynet.common.Fx.sound("ui.button.click", 1.0F, 0.4F);
            return true;
         }
      }
      return false;
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      if (mx > 136) {
         scroll -= v * 24.0;
         return true;
      }
      return super.mouseScrolled(mx, my, h, v);
   }

   public boolean keyPressed(KeyEvent e) {
      if (this.listening != null) {
         if (e.key() == InputConstants.KEY_ESCAPE) {
            this.listening = null;
         } else if (e.key() == InputConstants.KEY_BACKSPACE || e.key() == InputConstants.KEY_DELETE) {
            this.bind(this.listening, InputConstants.UNKNOWN);
         } else {
            this.bind(this.listening, InputConstants.getKey(e));
         }
         return true;
      }
      return super.keyPressed(e);
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent instanceof SkyNetSettings ? null : this.parent);
   }
}
