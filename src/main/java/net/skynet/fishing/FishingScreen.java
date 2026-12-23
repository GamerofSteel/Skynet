package net.skynet.fishing;

import net.skynet.gui.Boxes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.Fmt;
import net.skynet.common.ItemSession;
import net.skynet.common.SkillScreen;
import net.skynet.gui.Theme;

/** SkyNet Fishing-Menü (Taste Z / /skynetfi menu): Session, Sea-Creature-Katalog je Gebiet, Einstellungen. */
public class FishingScreen extends SkillScreen {
   private static String shown = null;

   public FishingScreen(Screen parent) {
      super("SkyNet Fishing", parent);
   }

   protected String id() {
      return "fishing";
   }

   protected String name() {
      return "Fishing";
   }

   protected String tagline() {
      return Fmt.tr("Sea Creatures · Slot · Since", "Sea creatures · slot · since");
   }

   protected int accent() {
      return -16733526;
   }

   protected ItemStack icon() {
      return net.skynet.common.Chrome.stack(Items.FISHING_ROD);
   }

   protected String status() {
      return Fishing.idle()
         ? Fmt.tr("§7Gerade nicht am Angeln · Gebiet: §f", "§7Not fishing right now · area: §f") + Fishing.group
         : Fmt.tr("§aAm Angeln §7· Gebiet: §f", "§aFishing §7· area: §f") + Fishing.group + (Fishing.last != null ? " §7· " + Fishing.last.colored() : "");
   }

   protected String[][] chips() {
      return new String[][]{
         {Fmt.tr("Lebenszeit", "Lifetime"), ItemSession.num(FishingConfig.D.total)},
         {"Double Hooks", ItemSession.num(FishingConfig.D.doubleHooks)},
         {"Session", String.valueOf(Fishing.sessionTotal)},
         {"Catches/h", ItemSession.num(Fishing.perHour(Fishing.sessionTotal))}
      };
   }

   protected void left(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      int tw = (w - 6) / 2;
      tile(g, x, y, tw, 38, "Catches/h", ItemSession.num(Fishing.perHour(Fishing.sessionTotal)), -16733526);
      tile(g, x + tw + 6, y, tw, 38, "Session", String.valueOf(Fishing.sessionTotal), -1446409);
      tile(g, x, y + 44, tw, 38, Fmt.tr("Aktiv", "Active"), ItemSession.time(Fishing.activeMs), -18905);
      long dh = FishingConfig.D.doubleHooks;
      long tot = Math.max(1L, FishingConfig.D.total);
      tile(g, x + tw + 6, y + 44, tw, 38, "Double Hook", String.format(java.util.Locale.ROOT, "%.1f%%", dh * 100.0 / tot), -43521);
      int yy = y + 92;
      if (Fishing.castAt > 0L) {
         long s = (System.currentTimeMillis() - Fishing.castAt) / 1000L;
         row(g, x, yy, w, Fmt.tr("§7Bobber im Wasser", "§7Bobber in water"), s + "s", -1446409);
         bar(g, x, yy + 10, w, Math.min(1.0F, s / 30.0F), -16733526);
         yy += 18;
      }
      g.text(this.font, Fmt.tr("§7FÄNGE DIESER SESSION", "§7CATCHES THIS SESSION"), x, yy, -7892824, false);
      yy += 12;
      List<Map.Entry<String, Long>> es = new ArrayList<>(Fishing.SESSION.entrySet());
      es.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
      if (es.isEmpty()) {
         g.text(this.font, Fmt.tr("§8Angel etwas, um zu starten…", "§8Fish something to start…"), x, yy, -10656384, false);
      }
      long max = es.isEmpty() ? 1L : Math.max(1L, es.get(0).getValue());
      for (Map.Entry<String, Long> e : es) {
         if (yy > y + h - 14) {
            break;
         }
         SeaCreature c = SeaCreature.byName(e.getKey());
         int col = c == null ? -1 : SeaCreature.ARGB[c.rarity()];
         if (c != null) {
            g.pose().pushMatrix();
            g.pose().translate(x, yy - 3);
            g.pose().scale(0.75F, 0.75F);
            g.item(FishGamble.icon(c), 0, 0);
            g.pose().popMatrix();
         }
         row(g, x + 15, yy, w - 15, (c == null ? "§f" + e.getKey() : c.colored()), "×" + e.getValue(), -1446409);
         bar(g, x + 15, yy + 10, w - 15, e.getValue() / (float)max, col);
         yy += 17;
      }
   }

   protected String middleTitle() {
      return Fmt.tr("Sea Creatures · Katalog", "Sea creatures · catalog");
   }

   protected int middle(GuiGraphicsExtractor g, int x, int y, int w) {
      int y0 = y;
      Set<String> groups = new LinkedHashSet<>();
      for (SeaCreature c : SeaCreature.ALL) {
         groups.add(c.group());
      }
      if (shown == null || !groups.contains(shown)) {
         shown = groups.contains(Fishing.group) ? Fishing.group : "Water";
      }
      y += bestiary(g, x, y, w) + 8;
      int gx = x;
      for (String gr : groups) {
         int gw = this.font.width(gr) + 12;
         if (gx + gw > x + w) {
            gx = x;
            y += 17;
         }
         boolean sel = gr.equals(shown);
         boolean hov = over(gx, y, gw, 14);
         Theme.box(g, gx, y, gw, 14, sel ? Theme.alpha(accent(), 200) : (hov ? -14735552 : -15393746), sel ? accent() : -13945515);
         g.text(this.font, gr, gx + 6, y + 3, sel ? -16316145 : -1446409, false);
         if (!sel) {
            this.hits.add(new Hit(gx, y, gw, 14, () -> shown = gr));
         }
         gx += gw + 4;
      }
      y += 22;
      g.text(this.font, Fmt.tr("§7MOB                       GEFANGEN   SEIT", "§7MOB                       CAUGHT     SINCE"), x, y, -7892824, false);
      y += 12;
      long now = System.currentTimeMillis();
      for (SeaCreature c : SeaCreature.ALL) {
         if (!c.group().equals(shown)) {
            continue;
         }
         long n = FishingConfig.D.caught.getOrDefault(c.name(), 0L);
         long since = FishingConfig.D.since.getOrDefault(c.name(), 0L);
         boolean hov = over(x - 4, y - 3, w + 8, 18);
         int col = SeaCreature.ARGB[c.rarity()];
         if (c.rarity() >= 5) {
            g.fill(x - 4, y - 3, x + w + 4, y + 15, Theme.alpha(col, (int)(14 + 10 * Math.sin(now / 300.0))));
         }
         if (hov) {
            if (CreatureFx.hasModel(c.name()) && focus != c) {
               focus = c;
               focusAt = now;
            }
            g.fill(x - 4, y - 3, x + w + 4, y + 15, Theme.alpha(accent(), 30));
            this.tip = List.of(
               Component.literal(c.name()).withColor(col),
               Component.literal(SeaCreature.COLOR[c.rarity()] + SeaCreature.RARITY[c.rarity()] + " §8· " + c.group()),
               Component.literal("§7\"" + c.text() + "\""),
               Component.literal(Fmt.tr("§8Klick: Drop-Animation testen §7(" + FishGamble.styleName(c) + ")", "§8Click: test the drop animation §7(" + FishGamble.styleName(c) + ")"))
            );
            this.hits.add(new Hit(x - 4, y - 3, w + 8, 18, () -> {
               this.onClose();
               FishGamble.test(c);
            }));
         }
         g.item(FishGamble.icon(c), x, y - 3);
         g.text(this.font, net.skynet.common.Theme.fit(this.font, c.colored(), w - 110), x + 20, y + 2, -1, false);
         String ns = n == 0 ? "§8—" : "§f" + ItemSession.num(n);
         g.text(this.font, ns, x + w - 78, y + 2, -1, false);
         String ss = c.rarity() >= 3 ? (since > 0 ? "§7" + since : "§8—") : "";
         g.text(this.font, ss, x + w - this.font.width(ss), y + 2, -1, false);
         y += 18;
      }
      return y - y0 + 4;
   }

   /** Bestiarium: zuletzt angezeigte Kreatur (Hover im Katalog wählt sie). */
   private static SeaCreature focus;
   private static long focusAt;

   /** 3D-Vitrine: die gewählte Sea Creature dreht sich mit ihrem Hypixel-Skin, daneben ihre Werte. Liefert die Höhe. */
   private int bestiary(GuiGraphicsExtractor g, int x, int y, int w) {
      if (focus == null) {
         focus = Fishing.last != null && CreatureFx.hasModel(Fishing.last.name()) ? Fishing.last : SeaCreature.byName("Thunder");
         focusAt = System.currentTimeMillis();
      }
      SeaCreature c = focus;
      if (c == null) {
         return 0;
      }
      int h = 112;
      int col = SeaCreature.ARGB[c.rarity()];
      long now = System.currentTimeMillis();
      Theme.box(g, x - 4, y, w + 8, h, -15393746, Theme.alpha(col, 150));
      int bw = Math.min(124, w / 2);
      // Bühne: Verlauf + Lichtkegel in Seltenheitsfarbe
      g.fillGradient(x - 3, y + 1, x - 3 + bw, y + h - 1, Theme.alpha(col, 26), Theme.alpha(col, 70));
      g.fill(x - 3 + bw / 2 - 30, y + h - 12, x - 3 + bw / 2 + 30, y + h - 8, Theme.alpha(0x000000, 80));
      try {
         // Auftritt: einmal schnell herumwirbeln, dann langsam drehen
         double in = Math.min(1.0, (now - focusAt) / 500.0);
         double spin = now / 1000.0 * 40.0 + 360.0 * (1.0 - in) * (1.0 - in);
         List<net.skynet.common.mesh.Raster.Op> ops = CreatureFx.showOps(c.name(), now, bw, h - 2, spin % 360.0);
         if (ops != null) {
            g.enableScissor(x - 3, y + 1, x - 3 + bw, y + h - 1);
            g.pose().pushMatrix();
            g.pose().translate(x - 3, y + 1);
            net.skynet.common.mesh.MeshGui.draw(g, ops);
            g.pose().popMatrix();
            g.disableScissor();
         }
      } catch (Throwable ignored) {
         // Vitrine darf das Menü nie kaputt machen
      }
      int tx = x + bw + 6, tw = w - bw - 6;
      g.text(this.font, Fmt.tr("§7BESTIARIUM", "§7BESTIARY"), tx, y + 6, -7892824, false);
      g.text(this.font, net.skynet.common.Theme.fit(this.font, c.colored(), tw), tx, y + 18, -1, false);
      g.text(this.font, SeaCreature.COLOR[c.rarity()] + SeaCreature.RARITY[c.rarity()] + " §8· §7" + c.group(), tx, y + 30, -1, false);
      long n = FishingConfig.D.caught.getOrDefault(c.name(), 0L);
      long since = FishingConfig.D.since.getOrDefault(c.name(), 0L);
      row(g, tx, y + 46, tw, Fmt.tr("§7Gefangen", "§7Caught"), n == 0 ? "—" : ItemSession.num(n), -1446409);
      row(g, tx, y + 58, tw, Fmt.tr("§7Fänge seit", "§7Catches since"), since > 0 ? ItemSession.num(since) : "—", -1446409);
      long tot = Math.max(1L, FishingConfig.D.total);
      row(g, tx, y + 70, tw, Fmt.tr("§7Anteil", "§7Share"), n == 0 ? "—" : String.format(java.util.Locale.ROOT, "%.2f%%", n * 100.0 / tot), -1446409);
      // Knopf: Drop-Animation testen
      String b = Fmt.tr("▶ Drop-Animation", "▶ Drop animation");
      int bx = tx, by = y + h - 20, bww = Math.min(tw, this.font.width(b) + 12);
      boolean hov = over(bx, by, bww, 14);
      Theme.box(g, bx, by, bww, 14, hov ? Theme.alpha(col, 120) : -14735552, col);
      g.text(this.font, b, bx + 6, by + 3, -1, false);
      this.hits.add(new Hit(bx, by, bww, 14, () -> testGamble(c)));
      return h;
   }

   protected void settings(Opts o) {
      FishingConfig.Data d = FishingConfig.D;
      Runnable save = FishingConfig::save;
      o.head(Fmt.tr("Fenster", "Window"));
      o.toggle(Fmt.tr("Fishing-Fenster", "Fishing window"), null, d.hud, () -> d.hud = !d.hud, save);
      o.toggle(Fmt.tr("Bobber-Timer", "Bobber timer"), null, d.showBobber, () -> d.showBobber = !d.showBobber, save);
      o.toggle(Fmt.tr("„Fänge seit“-Liste", "\"Catches since\" list"), Fmt.tr("Fänge seit dem letzten seltenen Mob je Art", "Catches since the last rare mob of each kind"), d.showSince, () -> d.showSince = !d.showSince, save);
      o.stepper(Fmt.tr("„Seit“ ab", "\"Since\" from"), null, () -> RAR[d.sinceMinRarity],
         () -> d.sinceMinRarity = clampI(d.sinceMinRarity - 1, 0, 5), () -> d.sinceMinRarity = clampI(d.sinceMinRarity + 1, 0, 5), save);
      o.stepper(Fmt.tr("Top-Fänge", "Top catches"), Fmt.tr("Wie viele Fänge das Fenster zeigt (0 = keine)", "How many catches the window lists (0 = none)"),
         () -> String.valueOf(d.topCreatures), () -> d.topCreatures = clampI(d.topCreatures - 1, 0, 10), () -> d.topCreatures = clampI(d.topCreatures + 1, 0, 10), save);
      o.toggle(Fmt.tr("Ausblenden ohne Angeln", "Hide when not fishing"), null, d.hideIdle, () -> d.hideIdle = !d.hideIdle, save);
      o.head(Fmt.tr("Drop-Gamble", "Drop gamble"));
      o.toggle(Fmt.tr("Animation bei krassen Drops", "Animation on big drops"), Fmt.tr("Läuft als HUD – landet immer auf dem echten Drop", "Runs on the HUD – always lands on the real drop"), d.slot, () -> d.slot = !d.slot, save);
      o.stepper(Fmt.tr("Eigene Szene ab", "Own scene from"), Fmt.tr("Drops von Sea Creatures ab dieser Seltenheit bekommen ihre eigene Animation", "Drops from sea creatures of this rarity or higher get their own animation"), () -> RAR[d.slotMinRarity],
         () -> d.slotMinRarity = clampI(d.slotMinRarity - 1, 0, 5), () -> d.slotMinRarity = clampI(d.slotMinRarity + 1, 0, 5), save);
      o.toggle(Fmt.tr("Gamble-Töne", "Gamble sounds"), null, d.slotSound, () -> d.slotSound = !d.slotSound, save);
      o.toggle(Fmt.tr("Jackpot = wertvollster Drop", "Jackpot = most valuable drop"),
         Fmt.tr("An: der wertvollste Drop der Kreatur gibt den Jackpot. Aus: der seltenste.", "On: the creature's most valuable drop hits the jackpot. Off: the rarest one."),
         d.jackpotValue, () -> d.jackpotValue = !d.jackpotValue, save);
      o.button(Fmt.tr("▶ Test: Case-Opening", "▶ Test: case opening"), Fmt.tr("Krasser Drop ohne eigene Szene", "Big drop without its own scene"), () -> testGamble(null));
      for (SeaCreature c : FishGamble.custom()) {
         o.button("▶ " + c.colored() + " §8· §7" + FishGamble.styleName(c), null, () -> testGamble(c));
      }
      o.head(Fmt.tr("Alarme", "Alerts"));
      o.toggle(Fmt.tr("Großer Titel", "Big title"), null, d.rareAlert, () -> d.rareAlert = !d.rareAlert, save);
      o.stepper(Fmt.tr("Titel ab", "Title from"), null, () -> RAR[d.alertMinRarity],
         () -> d.alertMinRarity = clampI(d.alertMinRarity - 1, 0, 5), () -> d.alertMinRarity = clampI(d.alertMinRarity + 1, 0, 5), save);
      o.toggle(Fmt.tr("Strahl zu seltenen Mobs", "Beam to rare mobs"), null, d.rareBeam, () -> d.rareBeam = !d.rareBeam, save);
      o.stepper(Fmt.tr("Strahl ab", "Beam from"), null, () -> RAR[d.beamMinRarity],
         () -> d.beamMinRarity = clampI(d.beamMinRarity - 1, 0, 5), () -> d.beamMinRarity = clampI(d.beamMinRarity + 1, 0, 5), save);
      o.toggle(Fmt.tr("Ton bei „!!!“", "Sound on \"!!!\""), Fmt.tr("Wenn ein Fisch anbeißt", "When a fish bites"), d.bobberAlert, () -> d.bobberAlert = !d.bobberAlert, save);
      o.toggle(Fmt.tr("In den Party-Chat", "Share to party chat"), Fmt.tr("Seltene Fänge automatisch in /pc schreiben", "Post rare catches to /pc automatically"), d.partyShare, () -> d.partyShare = !d.partyShare, save);
      o.note(Fmt.tr("§8Klick auf einen Mob im Katalog = seine Drop-Animation testen", "§8Click a mob in the catalog = test its drop animation"));
   }

   /** Drop-Animation testen (null = Case-Opening). */
   private void testGamble(SeaCreature c) {
      this.onClose();
      FishGamble.test(c);
   }

   protected void resetSession() {
      Fishing.reset();
   }

   protected void particles(GuiGraphicsExtractor g, long now, Random r) {
      Boxes.hold(); // Blasen und Wellen als ein Element
      try {
         this.sea(g, now, r);
      } finally {
         Boxes.release(g);
      }
   }

   private void sea(GuiGraphicsExtractor g, long now, Random r) {
      for (int i = 0; i < 46; i++) {
         float sx = r.nextFloat() * this.width;
         float sp = 10.0F + r.nextFloat() * 18.0F;
         float ph = r.nextFloat() * 1000.0F;
         float y = this.height - (now % 3600000L / 1000.0F * sp + ph * 3.0F) % (this.height + 20);
         int x = (int)(sx + Math.sin(now / 600.0 + ph) * 3.0);
         int s = 1 + i % 3;
         int a = (int)(40.0 + 50.0 * Math.abs(Math.sin(now / 800.0 + ph)));
         Theme.ring(g, x, (int)y, s * 2 + 2, s * 2 + 2, s + 1, Theme.alpha(-5570561, a));
      }
      for (int k = 0; k < 3; k++) {
         int base = this.height - 18 + k * 6;
         int from = 0;
         int last = Integer.MIN_VALUE;
         for (int x = 0; x < this.width; x += 3) {
            int yy = base + (int)(Math.sin(x / 22.0 + now / (600.0 + k * 200) + k) * 3.0);
            if (yy != last) { // gleich hohe Stücke zusammenfassen
               Boxes.add(from, last, x, last + 1, Theme.alpha(-16733526, 40 - k * 10));
               from = x;
               last = yy;
            }
         }
         Boxes.add(from, last, this.width, last + 1, Theme.alpha(-16733526, 40 - k * 10));
      }
   }
}
