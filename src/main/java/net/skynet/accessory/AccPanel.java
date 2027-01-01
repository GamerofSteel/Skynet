package net.skynet.accessory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.Fmt;
import net.skynet.Modules;
import net.skynet.Safe;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.ItemData;
import net.skynet.common.Overlays;
import net.skynet.common.Slots;
import net.skynet.compat.Mc;
import net.skynet.gui.Theme;
import net.skynet.qol.Gui;
import net.skynet.qol.SidePanel;

/**
 * Accessory-Helfer: Fenster neben der Accessory Bag mit dem, was fehlt oder besser geht, das Günstigste pro MP zuerst.
 * Klick öffnet Auktionshaus, Bazaar oder Rezept, Rechtsklick blendet aus, Mausrad blättert. Menü: /skynetac.
 */
public final class AccPanel {
   static final int AC = 0xFFFF7AC6;
   static final String ID = "accessories";
   private static final int W = 196;
   private static final int ROW = 22;
   private static final int HEAD = 34;
   private static boolean pending;
   private static int ticks;

   private AccPanel() {
   }

   public static void register() {
      if (!Modules.on("accessories")) {
         return;
      }
      AccConfig.load();
      ItemData.load(); // Icons und Namen, auch wenn sonst kein Teil die Liste lädt
      Overlays.free(ID, "Accessory helper", "Accessories", "accessory bag missing upgrades magical power mp talisman", () -> AccConfig.D.bagPanel, on -> {
         AccConfig.D.bagPanel = on;
         AccConfig.save();
      }, (g, f, sw, sh) -> {
         int left = (sw - 176) / 2;
         int x = left + 180 + W <= sw ? left + 180 : Math.max(2, left - 4 - W);
         return new Overlays.Part(new int[]{x, Math.max(0, (sh - 222) / 2) + (x > left ? 24 : 0), W, HEAD + ROW * 6 + 16}, null);
      });
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (screen instanceof AbstractContainerScreen<?> acs && !Gui.foreign(screen)) {
            net.skynet.qol.PanelHook.draw(acs, "accessories", (g, mx, my) -> draw(acs, g, mx, my));
            ScreenMouseEvents.allowMouseClick(screen).register((sc, e) -> Safe.get("accessories click", () -> !click(acs, e.x(), e.y(), Mc.button(e)), true));
            ScreenMouseEvents.allowMouseScroll(screen).register((sc, x, y, sx, sy) -> Safe.get("accessories scroll", () -> !scroll(acs, x, y, sy), true));
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("accessories tick", () -> {
         if (pending) {
            pending = false;
            mc.gui.setScreen(new AccScreen());
         }
         if (++ticks % 100 == 0) {
            AccConfig.flush();
         }
      }));
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> AccConfig.flush());
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynetac").executes(c -> {
         pending = true;
         return 1;
      }).then(ClientCommands.literal("dump").executes(c -> {
         dump();
         return 1;
      })).then(ClientCommands.literal("reset").executes(c -> {
         AccBag.reset();
         msg(Fmt.tr("§7Gemerkte Tasche gelöscht. Öffne sie einmal neu.", "§7Saved bag deleted. Open it once again."));
         return 1;
      }))));
   }

   /** Zum Öffnen aus anderen Menüs. */
   public static void open() {
      pending = true;
   }

   private static void msg(String s) {
      Fx.msg("§d[SkyNet Accessories]", s);
   }

   // ---------- Lage ----------

   /** x, y, w, h im Maßstab base. */
   private record Geo(float base, float x, float y, int h, int rows, float sw, float sh) {
   }

   private static final net.skynet.common.Weak shownOn = new net.skynet.common.Weak();
   private static Geo geo;
   private static List<AccCalc.Step> visible = List.of();
   private static int from;
   private static AccBag.View listOf;
   private static List<AccCalc.Step> list = List.of();

   /** Rechts neben der Tasche unter der Suche, sonst links; wird bei wenig Platz kleiner. */
   private static Geo place(AbstractContainerScreen<?> s, int steps, boolean warn) {
      int l = Gui.left(s);
      int r = l + Gui.width(s);
      int roomR = s.width - r - 6;
      int roomL = l - 6;
      boolean right = roomR >= W || roomR >= roomL;
      float base = Math.min(1.0F, (right ? roomR : roomL) / (float)W);
      if (base < 0.45F) {
         return null;
      }
      float y = Gui.top(s) + (right ? 24 : 0);
      int fixed = HEAD + 16 + (warn ? 12 : 0);
      int rows = Math.max(1, Math.min(8, (int)(((s.height - 4 - y) / base - fixed) / ROW)));
      rows = Math.min(rows, Math.max(1, steps));
      float x = right ? r + 4 : l - 4 - W * base;
      return new Geo(base, x / base, y / base, fixed + rows * ROW, rows, s.width / base, s.height / base);
   }

   // ---------- Zeichnen ----------

   static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, int mx, int my) {
      if (!AccBag.isBag(s) || !Gui.inSkyBlock()) {
         return;
      }
      AccBag.scan(s);
      remember(s);
      AccBag.View v = AccBag.view();
      if (AccConfig.D.markUselessPieces) {
         marks(s, g, v);
      }
      if (!AccConfig.D.bagPanel) {
         geo = null;
         return;
      }
      int gap = v.bag() == null ? 1 : v.bag().missing();
      if (listOf != v) {
         listOf = v;
         list = v.steps().stream().filter(x -> x.cost() != null).toList(); // gibt es nicht zu kaufen: steht im Menü
      }
      List<AccCalc.Step> steps = list;
      Geo p = place(s, steps.size(), gap > 0);
      geo = p;
      shownOn.set(s);
      if (p == null) {
         return;
      }
      from = Math.max(0, Math.min(from, steps.size() - p.rows));
      visible = steps.subList(from, Math.min(steps.size(), from + p.rows));
      AccCalc.Step hover = null;
      g.pose().pushMatrix();
      g.pose().scale(p.base, p.base);
      try {
         if (Overlays.begin(g, ID, p.base, p.x, p.y, W, p.h, p.sw, p.sh)) {
            try {
               g.pose().translate(p.x, p.y);
               double[] at = local(mx, my);
               hover = body(g, Minecraft.getInstance().font, v, steps.size(), gap, p, (int)at[0], (int)at[1]);
            } finally {
               Overlays.end(g);
            }
         } else {
            geo = null;
         }
      } finally {
         g.pose().popMatrix();
      }
      if (hover != null) {
         List<Component> tip = AccText.tipClick(hover);
         tip.add(Component.literal(Fmt.tr("§8Rechtsklick: ausblenden", "§8Right-click: hide")));
         g.setComponentTooltipForNextFrame(Minecraft.getInstance().font, tip, mx, my);
         if (hover.from() != null) {
            mark(s, g, hover.from());
         }
      }
   }

   private static AccCalc.Step body(GuiGraphicsExtractor g, Font f, AccBag.View v, int total, int gap, Geo p, int mx, int my) {
      new SidePanel("Accessories", AC).paint(g, f, W, p.h);
      String mp = v.result().power() + " MP";
      g.text(f, "§l" + mp, W - 7 - f.width("§l" + mp), 5, 0xFFFFC23D, true);
      int fresh = v.count(AccCalc.Kind.NEW);
      int up = v.count(AccCalc.Kind.UPGRADE) + v.count(AccCalc.Kind.CHARGE);
      g.text(f, "§f" + fresh + Fmt.tr(" §7fehlen  §f", " §7missing  §f") + up + Fmt.tr(" §7Upgrades", " §7upgrades"), 7, 21, -1, false);
      String per = Fmt.tr("Coins/MP", "coins/MP");
      g.text(f, per, W - 7 - f.width(per), 21, 0xFF8D99AE, false);
      int y = HEAD;
      if (gap > 0) {
         g.text(f, fit(f, Fmt.tr("⚠ Öffne auch Seite " + gap, "⚠ Open page " + gap + " as well"), W - 14), 7, y, 0xFFFFC23D, false);
         y += 12;
      }
      AccCalc.Step hover = null;
      if (visible.isEmpty()) {
         g.text(f, !v.prices() ? Fmt.tr("Preise laden …", "Loading prices …") : Fmt.tr("Nichts mehr zu kaufen", "Nothing left to buy"), 7, y + 6, 0xFF8D99AE, false);
      }
      for (AccCalc.Step s : visible) {
         boolean hov = mx >= 3 && mx < W - 3 && my >= y && my < y + ROW;
         if (hov) {
            hover = s;
            g.fill(3, y - 1, W - 3, y + ROW - 2, 0x26FFFFFF);
         }
         HudCard.icon(g, AccText.icon(s.id()), 6, y + 1, 16, 0xFF8D99AE);
         String per1 = AccText.perMp(s);
         g.text(f, per1, W - 7 - f.width(per1), y + 1, 0xFFFFC23D, true);
         g.text(f, fit(f, AccText.title(s), W - 40 - f.width(per1)), 26, y + 1, Theme.rarity(s.tier()), true);
         g.text(f, fit(f, "§b+" + s.gain() + " MP §8· §6" + AccText.price(s) + " §8· §7" + AccText.how(s), W - 33), 26, y + 11, -1, false);
         y += ROW;
      }
      int fy = p.h - 13;
      String left = v.result().idle().isEmpty() ? "" : Fmt.tr(v.result().idle().size() + " zählen nicht", v.result().idle().size() + " don't count");
      String pages = total > p.rows ? (from + 1) + "–" + Math.min(total, from + p.rows) + " / " + total + " ⇅" : "";
      g.text(f, pages, 7, fy, 0xFF8D99AE, false);
      g.text(f, left, W - 7 - f.width(left), fy, 0xFFE06060, false);
      return hover;
   }

   private static String fit(Font f, String s, int w) {
      return net.skynet.common.Theme.fit(f, s, w);
   }

   // ---------- Slots markieren ----------

   private static final Map<Integer, AccCalc.Own> SLOTS = new TreeMap<>();
   private static int slotSig;

   /** Welches Teil in welchem Slot liegt (nur bei Änderungen neu gelesen). */
   private static void remember(AbstractContainerScreen<?> s) {
      List<Slot> slots = s.getMenu().slots;
      int n = Math.max(0, slots.size() - 36);
      int sig = System.identityHashCode(s);
      for (int i = 0; i < n; i++) {
         ItemStack st = slots.get(i).getItem();
         sig = sig * 31 + (st.isEmpty() ? 0 : System.identityHashCode(st));
      }
      if (sig == slotSig) {
         return;
      }
      slotSig = sig;
      SLOTS.clear();
      List<String> lines = new ArrayList<>();
      for (int i = 0; i < n; i++) {
         ItemStack st = slots.get(i).getItem();
         AccCalc.Own o = AccBag.piece(st, true);
         if (o != null) {
            SLOTS.put(i, o);
         }
         if (!st.isEmpty()) {
            lines.add("#" + i + " " + Gui.name(st) + " | id=" + Gui.sbId(st) + " | " + o + " | " + String.join(" / ", Gui.lore(st)));
         }
      }
      DUMPS.put(Gui.title(s), lines);
   }

   private static void marks(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, AccBag.View v) {
      List<AccCalc.Own> idle = v.result().idle();
      if (idle.isEmpty()) {
         return;
      }
      Set<AccCalc.Own> first = new HashSet<>();
      for (Map.Entry<Integer, AccCalc.Own> e : SLOTS.entrySet()) {
         AccCalc.Own o = e.getValue();
         if (idle.contains(o) && !(v.result().counting().contains(o) && first.add(o))) {
            Slots.frame(s, g, s.getMenu().slots.get(e.getKey()), 0xFFE04040);
         }
      }
   }

   private static void mark(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, AccCalc.Own o) {
      for (Map.Entry<Integer, AccCalc.Own> e : SLOTS.entrySet()) {
         if (e.getValue().equals(o)) {
            Slots.fill(s, g, s.getMenu().slots.get(e.getKey()), 0x50FFC83D);
            Slots.frame(s, g, s.getMenu().slots.get(e.getKey()), 0xFFFFC83D);
            return;
         }
      }
   }

   // ---------- Maus ----------

   private static double[] local(double mx, double my) {
      double[] at = Overlays.inside(ID, mx, my, geo.base, geo.x, geo.y, W, geo.h, geo.sw, geo.sh);
      return new double[]{at[0] - geo.x, at[1] - geo.y};
   }

   private static boolean over(AbstractContainerScreen<?> s, double[] at) {
      return at[0] >= 0 && at[0] < W && at[1] >= 0 && at[1] < geo.h;
   }

   private static boolean ready(AbstractContainerScreen<?> s) {
      return geo != null && shownOn.is(s) && AccBag.isBag(s);
   }

   /** true = Klick gehört dem Fenster. */
   private static boolean click(AbstractContainerScreen<?> s, double mx, double my, int button) {
      if (!ready(s)) {
         return false;
      }
      double[] at = local(mx, my);
      if (!over(s, at)) {
         return false;
      }
      int top = geo.h - 16 - geo.rows * ROW;
      int i = (int)Math.floor((at[1] - top) / ROW);
      if (at[1] >= top && i < visible.size()) {
         AccCalc.Step st = visible.get(i);
         if (button == 1) {
            AccBag.hide(st, true);
            Fx.sound("ui.button.click", 0.8F, 0.3F);
         } else if (button == 0) {
            AccText.act(st);
         }
      }
      return true;
   }

   private static boolean scroll(AbstractContainerScreen<?> s, double mx, double my, double dy) {
      if (!ready(s) || !over(s, local(mx, my))) {
         return false;
      }
      from = Math.max(0, from - (int)Math.signum(dy) * 2);
      return true;
   }

   // ---------- Dump ----------

   /** Gelesene Seiten dieser Sitzung (Titel → Zeilen), für /skynetac dump. */
   private static final Map<String, List<String>> DUMPS = new TreeMap<>();

   private static void dump() {
      try {
         List<String> all = new ArrayList<>();
         AccBag.View v = AccBag.view();
         all.add("Power " + v.result().power() + ", Seiten " + (v.bag() == null ? "0" : v.bag().read() + "/" + v.bag().pages) + ", Preise " + v.prices()
            + ", fehlen " + v.count(AccCalc.Kind.NEW) + ", Upgrades " + v.count(AccCalc.Kind.UPGRADE));
         DUMPS.forEach((t, l) -> {
            all.add("");
            all.add(t);
            all.addAll(l);
         });
         all.add("");
         for (AccCalc.Step s : v.result().steps()) {
            all.add(s.kind() + " " + s.id() + " " + s.tier() + " +" + s.gain() + " | " + AccText.price(s) + " | " + AccText.perMp(s) + " | " + AccText.how(s));
         }
         Path p = FabricLoader.getInstance().getConfigDir().resolve("skynet-accessories-dump.txt");
         Files.writeString(p, String.join("\n", all));
         msg("§7" + DUMPS.size() + Fmt.tr(" Seiten gespeichert: ", " pages saved: ") + "§fconfig/skynet-accessories-dump.txt");
      } catch (Throwable t) {
         msg(Fmt.tr("§cDump fehlgeschlagen: ", "§cDump failed: ") + t.getMessage());
      }
   }
}