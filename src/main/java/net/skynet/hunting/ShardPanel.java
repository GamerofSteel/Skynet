package net.skynet.hunting;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;

import net.skynet.Fmt;
import net.skynet.Modules;
import net.skynet.Safe;
import net.skynet.common.Fx;
import net.skynet.common.HudBox;
import net.skynet.common.HudCard;
import net.skynet.common.Overlays;
import net.skynet.common.Slots;
import net.skynet.compat.Mc;
import net.skynet.gui.Theme;
import net.skynet.qol.Gui;
import net.skynet.qol.ListPanel;
import net.skynet.qol.QolConfig;

/**
 * Hunting-Helfer: Fenster neben Attribute Menu und Hunting Box mit dem, was als Nächstes aufsteigen kann, das Günstigste zuerst.
 * Klick sucht den Shard im Bazaar, Shift-Klick heftet an, Rechtsklick blendet aus. Menü: /skynethu.
 */
public final class ShardPanel extends ListPanel<ShardBook.Goal> {
   static final int AC = 0xFF5C9DFF;
   static final String ID = "attributes";
   private static final ShardPanel PANEL = new ShardPanel();
   /** Gelesene Seiten dieser Sitzung (Titel → Zeilen), für /skynethu dump. */
   static final Map<String, List<String>> DUMPS = new TreeMap<>();
   private static boolean pending;
   private static int ticks;

   private ShardPanel() {
      super(ID, Fmt.tr("Attribute", "Attributes"), AC);
   }

   public static void register() {
      if (!Modules.on("hunting")) {
         return;
      }
      ShardConfig.load();
      var moved = QolConfig.D.overlays == null ? null : QolConfig.D.overlays.remove(Hunt.ID); // hieß in 5.0.225 so
      if (moved != null) {
         QolConfig.D.overlays.putIfAbsent(ID, moved);
      }
      HudBox box = HudBox.registerCard(Hunt.ID, "Hunting", AC, 0.005F, 0.30F, () -> ShardConfig.D.hudPos, ShardConfig::save, Hunt::visible, Hunt::card);
      box.reset = () -> {
         Hunt.reset();
         msg(Fmt.tr("§7Session zurückgesetzt.", "§7Session reset."));
      };
      Mc.hud("skynet_hunting", g -> Safe.run("hunting hud", () -> box.render(g)));
      Overlays.free(ID, "Attribute helper", "Hunting", "attribute menu hunting box shards level syphon", () -> ShardConfig.D.menuPanel, on -> {
         ShardConfig.D.menuPanel = on;
         ShardConfig.save();
      }, (g, f, sw, sh) -> sample(sw, sh));
      Overlays.box(box, "Hunting", "window session shards coins hour", () -> ShardConfig.D.hud, on -> ShardConfig.D.hud = on);
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> PANEL.attach(screen));
      ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
         if (!overlay) {
            Safe.run("hunting chat", () -> ShardBook.chat(Gui.strip(msg.getString())));
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("hunting tick", () -> {
         if (pending) {
            pending = false;
            mc.gui.setScreen(new ShardScreen());
         }
         Hunt.SESSION.tick(mc, true);
         if (++ticks % 100 == 0) {
            ShardConfig.flush();
         }
      }));
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> ShardConfig.flush());
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynethu").executes(c -> {
         pending = true;
         return 1;
      }).then(ClientCommands.literal("dump").executes(c -> {
         dump();
         return 1;
      })).then(ClientCommands.literal("reset").executes(c -> {
         ShardBook.reset();
         msg(Fmt.tr("§7Gemerkte Attribute gelöscht. Öffne das Attribute Menu einmal neu.", "§7Saved attributes deleted. Open the Attribute Menu once again."));
         return 1;
      }))));
   }

   /** Zum Öffnen aus anderen Menüs. */
   public static void open() {
      pending = true;
   }

   private static void msg(String s) {
      Fx.msg("§9[SkyNet Hunting]", s);
   }

   // ---------- Fenster ----------

   @Override
   protected boolean on(AbstractContainerScreen<?> s) {
      String t = Gui.plainTitle(s);
      return t.equals("Attribute Menu") || t.equals("Hunting Box") || t.equals("Fusion Box");
   }

   @Override
   protected void before(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      ShardBook.scan(s);
      boolean menu = ShardBook.isAttributes(s) && ShardConfig.D.markReady;
      boolean box = ShardBook.isBox(s) && ShardConfig.D.markSpareShards;
      if (!menu && !box) {
         return;
      }
      ShardBook.View v = ShardBook.view();
      for (Map.Entry<Integer, String> e : ShardBook.SLOTS.entrySet()) {
         ShardBook.Goal a = v.of(e.getValue());
         Slot sl = a == null ? null : slot(s, e.getKey());
         if (sl != null && (menu ? a.ready() : a.spare() > 0)) {
            Slots.frame(s, g, sl, menu ? 0xFF40FF60 : 0xFFFFC83D);
         }
      }
   }

   private static Slot slot(AbstractContainerScreen<?> s, int i) {
      List<Slot> l = s.getMenu().slots;
      return i < l.size() && !l.get(i).getItem().isEmpty() ? l.get(i) : null;
   }

   @Override
   protected boolean enabled() {
      return ShardConfig.D.menuPanel;
   }

   @Override
   protected List<ShardBook.Goal> rows() {
      return ShardBook.view().open();
   }

   @Override
   protected String[] head() {
      ShardBook.View v = ShardBook.view();
      return new String[]{v.percent(), "§a" + v.ready() + Fmt.tr(" §7bereit  §f", " §7ready  §f") + v.open().size() + Fmt.tr(" §7offen", " §7open"),
         "⇅ " + (ShardConfig.D.sortByLevelTen ? Fmt.tr("bis Stufe 10", "to level 10") : Fmt.tr("nächste Stufe", "next level"))};
   }

   @Override
   protected String warning() {
      return hint(ShardBook.view());
   }

   /** Was noch geöffnet werden muss, damit alles stimmt; leer = nichts. */
   static String hint(ShardBook.View v) {
      int p = v.state().missing();
      if (p > 0) {
         return v.state().pages <= 1 ? Fmt.tr("⚠ Öffne einmal dein Attribute Menu", "⚠ Open your Attribute Menu once") : Fmt.tr("⚠ Attribute Menu: Seite " + p + " öffnen", "⚠ Attribute Menu: open page " + p);
      }
      return v.state().box ? "" : Fmt.tr("⚠ Öffne einmal deine Hunting Box", "⚠ Open your Hunting Box once");
   }

   @Override
   protected String empty() {
      ShardBook.View v = ShardBook.view();
      return !v.known() ? Fmt.tr("Noch nichts gelesen", "Nothing read yet") : Fmt.tr("Alles auf Stufe 10", "Everything is level 10");
   }

   @Override
   protected String foot() {
      double v = ShardBook.view().spare();
      return v > 0.0 ? Fmt.tr("übrig §6", "left over §6") + Fmt.coins(v) : "";
   }

   @Override
   protected void row(GuiGraphicsExtractor g, Font f, ShardBook.Goal a, int y) {
      boolean max = ShardConfig.D.sortByLevelTen;
      HudCard.icon(g, ShardIcons.of(a.shard()), 6, y + 1, 16, 0xFF8D99AE);
      String cost = ShardText.cost(a, max);
      g.text(f, cost, W - 7 - f.width(cost), y + 1, -1, true);
      String pin = ShardConfig.D.pinned.contains(a.shard().ability()) ? "§e★ §r" : "";
      String lvl = " §8" + (max ? ShardText.roman(a.level()) : ShardText.step(a));
      int room = W - 40 - f.width(cost);
      g.text(f, pin + fit(f, a.shard().ability(), room - f.width(pin + lvl)) + lvl, 26, y + 1, Theme.rarity(a.shard().rarity()), true);
      g.text(f, fit(f, ShardText.line(a, max, f, W - 33), W - 33), 26, y + 11, -1, false);
   }

   @Override
   protected List<Component> tip(ShardBook.Goal a) {
      List<Component> l = ShardText.tip(a);
      if (ShardText.tradable(a)) {
         l.add(Component.literal(Fmt.tr("§eKlick: im Bazaar suchen", "§eClick: search the Bazaar")));
      }
      boolean pin = ShardConfig.D.pinned.contains(a.shard().ability());
      l.add(Component.literal(pin ? Fmt.tr("§8Shift-Klick: lösen · Rechtsklick: ausblenden", "§8Shift-click: unpin · Right-click: hide")
         : Fmt.tr("§8Shift-Klick: anheften · Rechtsklick: ausblenden", "§8Shift-click: pin · Right-click: hide")));
      return l;
   }

   @Override
   protected void click(ShardBook.Goal a, int button) {
      if (button == 1) {
         ShardBook.toggle(ShardConfig.D.hidden, a.shard());
         Fx.sound("ui.button.click", 0.8F, 0.3F);
      } else if (button == 0 && Minecraft.getInstance().hasShiftDown()) {
         ShardBook.toggle(ShardConfig.D.pinned, a.shard());
         Fx.sound("ui.button.click", 1.3F, 0.3F);
      } else if (button == 0) {
         ShardText.act(a);
      }
   }

   @Override
   protected void headClick() {
      ShardConfig.D.sortByLevelTen = !ShardConfig.D.sortByLevelTen;
      ShardConfig.save();
      Fx.sound("ui.button.click", 1.3F, 0.3F);
   }

   @Override
   protected void hover(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, ShardBook.Goal a) {
      for (Map.Entry<Integer, String> e : ShardBook.SLOTS.entrySet()) {
         Slot sl = e.getValue().equals(a.shard().ability()) ? slot(s, e.getKey()) : null;
         if (sl != null) {
            Slots.fill(s, g, sl, 0x50FFC83D);
            Slots.frame(s, g, sl, 0xFFFFC83D);
         }
      }
   }

   // ---------- Dump ----------

   static void dump() {
      try {
         List<String> all = new ArrayList<>();
         ShardBook.View v = ShardBook.view();
         all.add("Stufen " + v.levels() + ", bekannt " + v.all().size() + "/" + Shards.all().size() + ", MAX " + v.maxed() + ", bereit " + v.ready() + ", Seiten " + v.state().read + "/" + v.state().pages
            + ", komplett " + v.state().complete + ", Box " + v.state().box + ", Preise " + v.prices());
         DUMPS.forEach((t, l) -> {
            all.add("");
            all.add(t);
            all.addAll(l);
         });
         all.add("");
         for (ShardBook.Goal a : v.open()) {
            all.add(a.shard().ability() + " " + ShardText.step(a) + " | " + a.own() + "/" + a.left() + " | " + Gui.strip(ShardText.cost(a, false)) + " | " + Gui.strip(ShardText.cost(a, true)) + " | " + a.req());
         }
         Path p = FabricLoader.getInstance().getConfigDir().resolve("skynet-hunting-dump.txt");
         Files.writeString(p, String.join("\n", all));
         msg("§7" + DUMPS.size() + Fmt.tr(" Seiten gespeichert: ", " pages saved: ") + "§fconfig/skynet-hunting-dump.txt");
      } catch (Throwable t) {
         msg(Fmt.tr("§cDump fehlgeschlagen: ", "§cDump failed: ") + t.getMessage());
      }
   }
}