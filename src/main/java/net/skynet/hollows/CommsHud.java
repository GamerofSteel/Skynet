package net.skynet.hollows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.skynet.Fmt;
import net.skynet.common.HudBox;
import net.skynet.common.HudCard;
import net.skynet.common.World;
import net.skynet.qol.Gui;

/** Fenster oben links: aktuelle Commissions mit Fortschritt, HotM-XP pro Stunde und Zeit pro Commission. */
public final class CommsHud {
   /** ab HotM 3 (Patch 0.19.3); der echte Wert kommt aus dem Commissions-Menü */
   private static final int DEFAULT_XP = 400;
   static final Comms RUN = new Comms();
   private static boolean widget = true;
   private static final net.skynet.common.Weak readMenu = new net.skynet.common.Weak();
   private static HudBox box;

   private CommsHud() {
   }

   static void register() {
      box = HudBox.registerCard("commissions", "Commissions", -10696449, 0.005F, 0.01F, () -> Config.D.commsPos, Config::save, CommsHud::visible, CommsHud::card);
      box.reserve = () -> mapSpace(true);
   }

   private static boolean here() {
      return Hollows.inHollows || Config.D.commissionsInDwarvenMines && World.inMines();
   }

   private static boolean visible() {
      return Config.D.commissions && here();
   }

   static void render(GuiGraphicsExtractor g) {
      box.render(g);
   }

   /** Platz, den die Minimap oben links bzw. rechts belegt (GUI-Pixel). */
   public static int mapSpace(boolean left) {
      if (!Hud.active() && !Config.D.mapAlways || !Config.D.minimap && !Config.D.timer || Config.D.mapCorner != (left ? 1 : 0)) {
         return 0;
      }
      int size = Config.D.minimap ? Math.max(40, Config.D.mapPx / Math.max(1, Config.D.hudScale)) : 0;
      double s = Math.min(1.0, Config.D.hudScale / (double)Minecraft.getInstance().getWindow().getGuiScale());
      return (int)Math.ceil((Math.max(size, Config.D.timer ? 102 : 0) + 14) * s);
   }

   static void tick(Minecraft mc) {
      if (mc.player == null) {
         return;
      }
      if (here()) {
         List<Comms.Entry> l = Comms.parse(World.tab());
         widget = l != null;
         RUN.update(l, System.currentTimeMillis());
      }
      if (mc.gui.screen() instanceof AbstractContainerScreen<?> s && Gui.title(s).equals("Commissions")) {
         if (!readMenu.is(s)) {
            learn(s);
         }
      } else {
         readMenu.set(null);
      }
   }

   static void onChat(String plain) {
      if (here()) {
         RUN.chat(plain, System.currentTimeMillis());
      }
   }

   static void reset() {
      RUN.reset();
   }

   /** HotM-XP pro Commission aus dem Menü lernen (kleinster Wert, ein Tagesbonus soll nicht hochgerechnet werden). */
   private static void learn(AbstractContainerScreen<?> s) {
      int min = 0;
      StringBuilder raw = new StringBuilder();
      for (Slot sl : s.getMenu().slots) {
         if (sl.container instanceof Inventory || sl.getItem().isEmpty()) {
            continue;
         }
         List<String> lore = Gui.lore(sl.getItem());
         if (lore.isEmpty()) {
            continue;
         }
         raw.append(Gui.name(sl.getItem())).append('\n');
         for (String l : lore) {
            raw.append("   ").append(l).append('\n');
            int x = Comms.xp(l);
            min = x > 0 && (min == 0 || x < min) ? x : min;
         }
      }
      if (raw.isEmpty()) {
         return; // noch leer, nächster Tick
      }
      if (min > 0) {
         readMenu.set(s);
         if (min != Config.D.commissionHotmXp) {
            Config.D.commissionHotmXp = min;
            Config.save();
         }
      }
      try {
         Path f = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("commissions-debug.txt");
         Files.createDirectories(f.getParent());
         String txt = "hotm xp read: " + min + "\n\n" + raw;
         if (!Files.exists(f) || !Files.readString(f).equals(txt)) {
            Files.writeString(f, txt);
         }
      } catch (Exception ignored) {
      }
   }

   private static int color(double p) {
      return p >= 100.0 ? HudCard.GREEN : p >= 66.0 ? 0xFFFFE066 : p >= 33.0 ? 0xFFFFA940 : HudCard.RED;
   }

   static HudCard card(boolean preview) {
      List<Comms.Entry> l = RUN.entries();
      if (preview && l.isEmpty()) {
         l = List.of(new Comms.Entry("Jade Gemstone Collector", 35), new Comms.Entry("Chest Looter", 72.5), new Comms.Entry("Goblin Slayer", 100));
      }
      return build(l, RUN, widget || preview, Config.D.commissionHotmXp, System.currentTimeMillis());
   }

   static HudCard build(List<Comms.Entry> l, Comms run, boolean widget, int learned, long now) {
      boolean paused = run.paused(now);
      HudCard c = new HudCard("Commissions", HudCard.item("ROYAL_PIGEON", net.minecraft.world.item.Items.WRITABLE_BOOK), -10696449).sub(run.done() + " done").live(!paused);
      if (!widget) {
         c.banner("Not in your tab list", HudCard.RED);
         c.note("Turn on the Commissions widget.");
      } else if (l.isEmpty()) {
         c.note("Loading…");
      }
      for (Comms.Entry e : l) {
         String p = e.done() ? "DONE" : (e.pct() % 1.0 == 0.0 ? String.valueOf((int)e.pct()) : String.format(java.util.Locale.US, "%.1f", e.pct())) + "%";
         c.progress(e.name(), p, e.pct() / 100.0, color(e.pct()));
      }
      long avg = run.avg(now);
      int xp = learned > 0 ? learned : DEFAULT_XP;
      c.tiles(HudCard.Glyph.POWDER, avg <= 0L ? "–" : (learned > 0 ? "" : "~") + Fmt.num(run.xpPerHour(now, xp)), "HotM XP/h", 0xFF6FE3FF,
         HudCard.Glyph.CLOCK, avg <= 0L ? "–" : net.skynet.common.Theme.time(avg), "Average", 0xFFF2F5FA);
      return c;
   }
}
