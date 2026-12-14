package net.skynet.farming;

import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.Fmt;
import net.skynet.common.ItemSession;
import net.skynet.common.SkillScreen;
import net.skynet.common.World;
import net.skynet.gui.Theme;

/** SkyNet Farming-Menü (Taste V / /skynetfa menu): Session, Pest-Karte der 24 Plots, Einstellungen. */
public class FarmingScreen extends SkillScreen {
   private static final int[][] GRID = {{21, 13, 9, 14, 22}, {15, 5, 1, 6, 16}, {10, 2, 0, 3, 11}, {17, 7, 4, 8, 18}, {23, 19, 12, 20, 24}};

   public FarmingScreen(Screen parent) {
      super("SkyNet Farming", parent);
   }

   protected String id() {
      return "farming";
   }

   protected String name() {
      return "Farming";
   }

   protected String tagline() {
      return Fmt.tr("Garden · Crops · Pests", "Garden · crops · pests");
   }

   protected int accent() {
      return -11141291;
   }

   protected ItemStack icon() {
      return net.skynet.common.Chrome.stack(Items.DIAMOND_HOE);
   }

   protected String status() {
      return World.inGarden()
         ? Fmt.tr("§aDu bist im Garden", "§aYou are in the Garden") + (Farming.alive >= 0 ? " §7· §2ൠ " + Farming.alive + " Pests" : "")
         : Fmt.tr("§7Nicht im Garden – Pest-Strahlen erscheinen dort automatisch", "§7Not in the Garden – pest beams appear there automatically");
   }

   protected String[][] chips() {
      ItemSession s = Farming.SESSION;
      return new String[][]{
         {"Crops", ItemSession.num(s.items())},
         {"Pests", String.valueOf(Math.max(0, Farming.alive))},
         {Fmt.tr("Zeit", "Time"), ItemSession.time(s.activeMs)},
         {"Coins/h", ItemSession.coinsFmt(s.perHour(s.estCoins()))}
      };
   }

   protected void left(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      ItemSession s = Farming.SESSION;
      double c = s.estCoins();
      int tw = (w - 6) / 2;
      tile(g, x, y, tw, 38, "Coins/h", ItemSession.coinsFmt(s.perHour(c)), -10390);
      tile(g, x + tw + 6, y, tw, 38, "Crops/h", ItemSession.num(s.perHour(s.estItems())), -11141291);
      tile(g, x, y + 44, tw, 38, "Session", ItemSession.coinsFmt(c), -18905);
      tile(g, x + tw + 6, y + 44, tw, 38, Fmt.tr("Aktiv", "Active"), ItemSession.time(s.activeMs), -1446409);
      int yy = y + 92;
      g.text(this.font, Fmt.tr("§7TOP-CROPS", "§7TOP CROPS"), x, yy, -7892824, false);
      yy += 12;
      List<Map.Entry<String, Long>> top = s.top(10);
      if (top.isEmpty()) {
         g.text(this.font, Fmt.tr("§8Ernte etwas, um zu starten…", "§8Harvest something to start…"), x, yy, -10656384, false);
      }
      long max = top.isEmpty() ? 1L : Math.max(1L, top.get(0).getValue());
      for (Map.Entry<String, Long> e : top) {
         if (yy > y + h - 12) {
            break;
         }
         double p = ItemSession.price(e.getKey());
         row(g, x, yy, w, "§f" + e.getKey() + " §7×" + ItemSession.num(e.getValue()), Double.isNaN(p) ? "–" : ItemSession.coinsFmt(p * e.getValue()), -10390);
         bar(g, x, yy + 10, w, e.getValue() / (float)max, Theme.mix(-11141291, -256, (Math.abs(e.getKey().hashCode()) % 100) / 100.0F));
         yy += 16;
      }
   }

   protected String middleTitle() {
      return Fmt.tr("Pest-Karte · Plots", "Pest map · plots");
   }

   protected int middle(GuiGraphicsExtractor g, int x, int y, int w) {
      int y0 = y;
      long now = System.currentTimeMillis();
      Minecraft mc = Minecraft.getInstance();
      int me = mc.player == null || !World.inGarden() ? -1 : Farming.plotAt(mc.player.getX(), mc.player.getZ());
      int cell = Math.max(22, Math.min(46, (w - 8) / 5));
      int gx = x + (w - cell * 5) / 2;
      for (int r = 0; r < 5; r++) {
         for (int c = 0; c < 5; c++) {
            int plot = GRID[r][c];
            int px = gx + c * cell;
            int py = y + r * cell;
            boolean inf = Farming.INFESTED.containsKey(plot);
            boolean barn = plot == 0;
            int bg = barn ? -13421773 : -15393746;
            if (inf) {
               float pu = (float)(0.5 + 0.5 * Math.sin(now / 260.0 + plot));
               bg = Theme.mix(-15393746, -43691, 0.35F + 0.35F * pu);
            }
            boolean hov = over(px, py, cell - 2, cell - 2);
            Theme.box(g, px, py, cell - 2, cell - 2, hov ? Theme.mix(bg, -1, 0.12F) : bg, plot == me ? -10390 : (inf ? -43691 : -13945515));
            String lab = barn ? "⌂" : String.valueOf(plot);
            g.text(this.font, lab, px + (cell - 2) / 2 - this.font.width(lab) / 2, py + (cell - 2) / 2 - 4, inf ? -1 : (barn ? -7892824 : -1446409), false);
            if (inf) {
               g.text(this.font, "ൠ", px + 2, py + 2, -11141291, false);
            }
            if (plot == me) {
               g.fill(px + cell / 2 - 3, py + cell - 7, px + cell / 2 + 1, py + cell - 5, -10390);
            }
            if (hov && !barn) {
               this.tip = List.of(
                  Component.literal("Plot " + plot),
                  Component.literal(inf ? Fmt.tr("§cBefallen – Pests hier", "§cInfested – pests here") : Fmt.tr("§aSauber", "§aClean")),
                  Component.literal("§8" + Fmt.tr("Mitte ", "Center ") + Farming.plotCenter(plot)[0] + " / " + Farming.plotCenter(plot)[1])
               );
            }
         }
      }
      y += cell * 5 + 6;
      g.text(this.font, Fmt.tr("§6▢ §7du  §c▢ §7befallen  §8⌂ Barn", "§6▢ §7you  §c▢ §7infested  §8⌂ barn"), x, y, -1, false);
      y += 16;
      g.text(this.font, Fmt.tr("§7PESTS IN DER NÄHE", "§7PESTS NEARBY"), x, y, -7892824, false);
      y += 12;
      if (Farming.PESTS_SEEN.isEmpty()) {
         g.text(this.font, Fmt.tr("§8Keine geladen", "§8None loaded"), x, y, -1, false);
         y += 12;
      }
      for (Object[] p : Farming.PESTS_SEEN) {
         int plot = Farming.plotAt((Double)p[0], (Double)p[2]);
         row(g, x, y, w, "§2ൠ §f" + p[4] + " §8· Plot " + (plot < 0 ? "?" : plot), Math.round((Double)p[3]) + "m", -11141291);
         y += 12;
      }
      y += 6;
      row(g, x, y, w, Fmt.tr("§7Pests gesehen (Lebenszeit)", "§7Pests seen (lifetime)"), String.valueOf(FarmingConfig.D.pestsSeen), -1446409);
      y += 14;
      return y - y0 + 4;
   }

   protected void settings(Opts o) {
      FarmingConfig.Data d = FarmingConfig.D;
      Runnable save = FarmingConfig::save;
      o.head(Fmt.tr("Fenster", "Window"));
      o.toggle(Fmt.tr("Farming-Fenster", "Farming window"), Fmt.tr("Coins/h, Crops/h, Pests und Top-Crops im HUD", "Coins/h, crops/h, pests and top crops on the HUD"), d.hud, () -> d.hud = !d.hud, save);
      o.toggle(Fmt.tr("Inventar mitzählen", "Count inventory"), null, d.inventory, () -> d.inventory = !d.inventory, save);
      o.toggle(Fmt.tr("Skyblocker-Farming-HUD aus", "Hide Skyblocker farming HUD"), Fmt.tr("Skyblocker bleibt installiert, nur sein Farming-Fenster wird versteckt", "Skyblocker stays installed, only its farming window is hidden"), d.hideSkyblockerHud, () -> d.hideSkyblockerHud = !d.hideSkyblockerHud, save);
      o.toggle(Fmt.tr("Pest-Zeile", "Pest line"), Fmt.tr("Lebende Pests, befallene Plots, nächster Pest", "Alive pests, infested plots, nearest pest"), d.pestLine, () -> d.pestLine = !d.pestLine, save);
      o.stepper(Fmt.tr("Top-Crops", "Top crops"), Fmt.tr("Wie viele Crops das Fenster zeigt (0 = keine)", "How many crops the window lists (0 = none)"),
         () -> String.valueOf(d.topItems), () -> d.topItems = clampI(d.topItems - 1, 0, 10), () -> d.topItems = clampI(d.topItems + 1, 0, 10), save);
      o.toggle(Fmt.tr("Pausiert ausblenden", "Hide while paused"), null, d.hideIdle, () -> d.hideIdle = !d.hideIdle, save);
      o.head("Pests");
      o.toggle(Fmt.tr("Strahl zu Pests", "Beam to pests"), Fmt.tr("Lichtsäule über jedem Pest wie bei Minibossen", "Light beam above every pest like minibosses"), d.pestBeam, () -> d.pestBeam = !d.pestBeam, save);
      o.stepper(Fmt.tr("Strahlen (nächste Pests)", "Beams (nearest pests)"), Fmt.tr("Nur der nächste Pest bekommt die Linie, so viele die nächsten bekommen einen Strahl", "Only the nearest pest gets the tracer, this many nearest get a beam"),
         () -> String.valueOf(d.maxBeams), () -> d.maxBeams = clampI(d.maxBeams - 1, 1, 3), () -> d.maxBeams = clampI(d.maxBeams + 1, 1, 3), save);
      o.toggle(Fmt.tr("Linie zum nächsten Pest", "Tracer to nearest pest"), null, d.pestTracer, () -> d.pestTracer = !d.pestTracer, save);
      o.toggle(Fmt.tr("Namensschild", "Label"), Fmt.tr("Name + Entfernung über dem Pest", "Name + distance above the pest"), d.pestLabels, () -> d.pestLabels = !d.pestLabels, save);
      o.toggle(Fmt.tr("Pest-Plots markieren", "Mark pest plots"), Fmt.tr("Schild über jedem befallenen Plot; ohne geladenen Pest führt der Strahl zum nächsten Plot", "Label above every infested plot; with no pest loaded the beam leads to the nearest plot"), d.plotBeam, () -> d.plotBeam = !d.plotBeam, save);
      o.toggle(Fmt.tr("Titel beim Spawn", "Title on spawn"), null, d.pestAlert, () -> d.pestAlert = !d.pestAlert, save);
      o.toggle(Fmt.tr("Ton beim Spawn", "Sound on spawn"), null, d.pestSound, () -> d.pestSound = !d.pestSound, save);
      o.note(Fmt.tr("§8/skynetfa pests = Erkennung prüfen", "§8/skynetfa pests = check detection"));
   }

   protected void resetSession() {
      Farming.reset();
   }

   protected void particles(GuiGraphicsExtractor g, long now, Random r) {
      int[] cols = {-11141291, -16733696, -256, -22016};
      for (int i = 0; i < 34; i++) {
         float sx = r.nextFloat() * this.width;
         float sp = 5.0F + r.nextFloat() * 10.0F;
         float ph = r.nextFloat() * 1000.0F;
         float y = (now / 1000.0F * sp + ph * 3.0F) % (this.height + 20) - 10;
         int x = (int)(sx + Math.sin(now / 900.0 + ph) * 12.0);
         int a = (int)(50.0 + 60.0 * Math.abs(Math.sin(now / 700.0 + ph)));
         int c = Theme.alpha(cols[i % cols.length], a);
         boolean flip = Math.sin(now / 400.0 + ph) > 0;
         g.fill(x, (int)y, x + 3, (int)y + 1, c);
         g.fill(flip ? x + 1 : x, (int)y + 1, flip ? x + 4 : x + 2, (int)y + 2, c);
      }
   }
}
