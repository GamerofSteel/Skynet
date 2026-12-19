package net.skynet.gui;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.Modules;
import net.skynet.Store;
import net.skynet.diana.DianaClient;
import net.skynet.dungeons.DungeonsClient;
import net.skynet.hollows.HollowsClient;
import net.skynet.music.MusicClient;
import net.skynet.slayer.SlayerClient;

public class SettingsPage extends Page {
   @Override
   public String eyebrow() {
      return Fmt.tr("SkyNet anpassen", "Customize SkyNet");
   }

   @Override
   public String titleA() {
      return Fmt.tr("Einstellungen", "Settings");
   }

   @Override
   public String subtitle() {
      return Fmt.tr("Alles wird automatisch in config/skynet.json gespeichert", "Everything is saved automatically to config/skynet.json");
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      this.hits.clear();
      int cw = Math.max(220, (this.w - 10) / 2);
      Theme.card(g, this.x, this.y, cw, 216);
      this.toggle(
         g,
         this.x + 10,
         this.y + 120,
         Fmt.tr("Klick sendet Befehl direkt (/bz, /ahs …)", "Click sends command directly (/bz, /ahs …)"),
         Store.S.directCommands,
         mx,
         my,
         () -> {
            Store.S.directCommands = !Store.S.directCommands;
            Store.save();
         }
      );
      this.toggle(
         g,
         this.x + 10,
         this.y + 146,
         Fmt.tr("Lade-Animation beim Hypixel-Join", "Loading animation when joining Hypixel"),
         Store.S.joinAnimation,
         mx,
         my,
         () -> {
            Store.S.joinAnimation = !Store.S.joinAnimation;
            Store.save();
         }
      );
      g.text(this.font, Fmt.tr("UI-Größe", "UI size"), this.x + 12, this.y + 101, -7892824, false);
      this.seg(
         g,
         this.x + 12 + this.font.width(Fmt.tr("UI-Größe", "UI size")) + 8,
         this.y + 96,
         new String[]{Fmt.tr("Klein", "Small"), "Normal", Fmt.tr("Groß", "Large")},
         Store.S.uiSize + 1,
         mx,
         my,
         i -> {
            Store.S.uiSize = i - 1;
            Store.save();
            this.s.relayout();
         }
      );
      g.text(this.font, Fmt.tr("OPTIONEN", "OPTIONS"), this.x + 10, this.y + 10, -10656384, false);
      this.toggle(g, this.x + 10, this.y + 26, Fmt.tr("Preise im Item-Tooltip", "Prices in item tooltips"), Store.S.tooltips, mx, my, () -> {
         Store.S.tooltips = !Store.S.tooltips;
         Store.save();
      });
      g.text(this.font, Fmt.tr("§7Shift = Preis für den ganzen Stapel", "§7Shift = price for the whole stack"), this.x + 12, this.y + 48, -7892824, false);
      int bx = this.x + 10;
      this.pill(g, this.x + cw - 150, this.y + 6, "⚙ All settings & keys", true, mx, my,
         () -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(SkyNetSettings.create("keys")));
      bx += this.pill(g, bx, this.y + 66, Fmt.tr("↻ Preise aktualisieren", "↻ Refresh prices"), true, mx, my, Data::refresh) + 6;
      this.pill(g, bx, this.y + 66, Fmt.tr("Alle Wecker löschen", "Clear all alarms"), false, mx, my, () -> {
         Store.S.alarms.clear();
         Store.save();
      });
      g.text(
         this.font,
         "§7"
            + Fmt.tr("Geladen: ", "Loaded: ")
            + "§f"
            + Data.bazaar.size()
            + " §7Bazaar · §f"
            + Data.lbin.size()
            + " §7BIN · §f"
            + Data.crafts.size()
            + Fmt.tr(" §7Rezepte", " §7recipes"),
         this.x + 12,
         this.y + 192,
         -1446409,
         false
      );
      if (Data.error != null) {
         g.text(
            this.font,
            Theme.fit(this.font, "§c" + Fmt.tr("Letzter Fehler: ", "Last error: ") + Data.error, cw - 24),
            this.x + 12,
            this.y + 204,
            -1446409,
            false
         );
      }

      this.toggle(
         g,
         this.x + 10,
         this.y + 168,
         Fmt.tr("Mods automatisch aktualisieren (Fabric API …)", "Auto-update mods (Fabric API …)"),
         Store.S.autoUpdateMods,
         mx,
         my,
         () -> {
            Store.S.autoUpdateMods = !Store.S.autoUpdateMods;
            Store.save();
         }
      );
      int ay = this.y + 226;
      Theme.card(g, this.x, ay, cw, 206);
      g.text(this.font, Fmt.tr("AUSSEHEN", "APPEARANCE"), this.x + 10, ay + 10, -10656384, false);
      String lbl = Fmt.tr("Items in der Hand", "Held item size");
      g.text(this.font, lbl, this.x + 12, ay + 29, -7892824, false);
      int[] sizes = new int[]{50, 65, 80, 100, 120};
      String[] opts = new String[sizes.length];
      int sel = -1;

      for (int i = 0; i < sizes.length; i++) {
         opts[i] = sizes[i] + "%";
         if (sizes[i] == Store.S.heldItemSize) {
            sel = i;
         }
      }

      this.seg(g, this.x + 12 + this.font.width(lbl) + 8, ay + 24, opts, sel, mx, my, i -> {
         Store.S.heldItemSize = sizes[i];
         Store.save();
      });
      g.text(this.font, Fmt.tr("Stil", "Style"), this.x + 12, ay + 51, -7892824, false);
      int px = this.x + 12 + this.font.width(Fmt.tr("Stil", "Style")) + 8;
      px += this.pill(g, px, ay + 46, "Default", isPreset(100, 0, 0, 0), mx, my, () -> preset(100, 0, 0, 0)) + 5;
      px += this.pill(g, px, ay + 46, "Floating", isPreset(60, -10, 12, -12), mx, my, () -> preset(60, -10, 12, -12)) + 5;
      this.pill(g, px, ay + 46, "Centered", isPreset(55, -24, 10, -14), mx, my, () -> preset(55, -24, 10, -14));
      int sx = this.x + 12;
      sx += this.stepper(g, sx, ay + 70, Fmt.tr("Seite", "Side"), Store.S.heldItemX, mx, my, d -> Store.S.heldItemX = clamp(Store.S.heldItemX + d)) + 10;
      this.stepper(g, sx, ay + 70, Fmt.tr("Höhe", "Height"), Store.S.heldItemY, mx, my, d -> Store.S.heldItemY = clamp(Store.S.heldItemY + d));
      this.stepper(g, this.x + 12, ay + 90, Fmt.tr("Tiefe", "Depth"), Store.S.heldItemZ, mx, my, d -> Store.S.heldItemZ = clamp(Store.S.heldItemZ + d));
      int[] speeds = new int[]{50, 75, 100, 150, 200};
      String[] sp = new String[speeds.length];
      int swSel = -1;
      int useSel = -1;

      for (int i = 0; i < speeds.length; i++) {
         sp[i] = speeds[i] + "%";
         if (speeds[i] == Store.S.swingSpeed) {
            swSel = i;
         }

         if (speeds[i] == Store.S.useAnimSpeed) {
            useSel = i;
         }
      }

      String l1 = Fmt.tr("Schlag-Animation", "Swing speed");
      String l2 = Fmt.tr("Bogen & Benutzen", "Bow & use speed");
      int lw2 = Math.max(this.font.width(l1), this.font.width(l2)) + 8;
      g.text(this.font, l1, this.x + 12, ay + 117, -7892824, false);
      this.seg(g, this.x + 12 + lw2, ay + 112, sp, swSel, mx, my, i -> {
         Store.S.swingSpeed = speeds[i];
         Store.save();
      });
      g.text(this.font, l2, this.x + 12, ay + 139, -7892824, false);
      this.seg(g, this.x + 12 + lw2, ay + 134, sp, useSel, mx, my, i -> {
         Store.S.useAnimSpeed = speeds[i];
         Store.save();
      });
      g.text(
         this.font,
         Fmt.tr("§7Nur die Optik bei dir – Angriffstempo & Spannzeit bleiben gleich.", "§7Visual only, for you – attack speed & draw time stay the same."),
         this.x + 12,
         ay + 158,
         -7892824,
         false
      );
      this.toggle(g, this.x + 10, ay + 172, "FPS Boost", Store.S.fpsBoost, mx, my, () -> {
         Store.S.fpsBoost = !Store.S.fpsBoost;
         Store.save();
      });
      g.text(
         this.font,
         Fmt.tr("§7(SkyBlock: ferne Spieler, Items & XP nicht zeichnen – mehr FPS)", "§7(SkyBlock: don't draw far players, items & XP – more FPS)"),
         this.x + 12,
         ay + 190,
         -7892824,
         false
      );
      int hx = this.x + cw + 10;
      int hw = this.w - cw - 10;
      int mh = this.modsCard(g, hx, this.y, hw, mx, my);
      int hy = this.y + mh + 10;
      int hh = this.h - mh - 10;
      if (hh >= 40) {
         Theme.card(g, hx, hy, hw, hh);
         String[] lines = new String[]{
            Fmt.tr("§8BEFEHLE", "§8COMMANDS"),
            "§f/skynet",
            Fmt.tr("§7öffnet SkyNet (oder Taste §fO§7)", "§7opens SkyNet (or key §fO§7)"),
            "§f/skynet bazaar · npc · craft",
            "§f/skynet preis · portfolio · events",
            Fmt.tr("§7öffnet direkt einen Bereich", "§7opens a section directly"),
            "",
            Fmt.tr("§8TOOLTIPS", "§8TOOLTIPS"),
            Fmt.tr("§7Jedes SkyBlock-Item zeigt Lowest BIN,", "§7Every SkyBlock item shows lowest BIN,"),
            Fmt.tr("§7Bazaar- und NPC-Preis.", "§7bazaar and NPC price."),
            "",
            Fmt.tr("§8DATEN", "§8DATA"),
            Fmt.tr("§7Hypixel & Coflnet, alle 5 Minuten.", "§7Hypixel & Coflnet, every 5 minutes."),
            Fmt.tr("§7Kein API-Key nötig.", "§7No API key needed."),
            "",
            Fmt.tr("§8HYPIXEL-REGELN", "§8HYPIXEL RULES"),
            Fmt.tr("§7Die Mod zeigt nur Infos an. Sie klickt, läuft und", "§7The mod only displays info. It never clicks, moves"),
            Fmt.tr("§7kauft nie selbst. Befehle nur nach deinem Klick", "§7or buys by itself. Commands only after your click"),
            Fmt.tr("§7– außer optional einmal /skyblock beim Start.", "§7– except an optional /skyblock once on start."),
            "",
            Fmt.tr("§8KISTEN", "§8CHESTS"),
            Fmt.tr("§7Liegen Skins in einer Kiste, erscheint oben", "§7If a chest contains skins, a gold"),
            Fmt.tr("§7ein goldener Knopf „Add to Portfolio“.", "§7“Add to Portfolio” button appears."),
            "",
            "§8SkyNet " + Modules.version()
         };
         int ty = hy + 10;

         for (String l : lines) {
            if (ty > hy + hh - 10) {
               break;
            }

            g.text(this.font, Theme.fit(this.font, l, hw - 20), hx + 10, ty, -1446409, false);
            ty += 11;
         }
      }
   }

   private int modsCard(GuiGraphicsExtractor g, int cx, int cy, int cw, int mx, int my) {
      String[][] all = Modules.ALL;
      boolean restart = Modules.restartNeeded();
      int rowH = 28;
      int ch = 30 + all.length * rowH + (restart ? 18 : 6);
      Theme.card(g, cx, cy, cw, ch);
      g.text(this.font, "SKYNET MODS", cx + 10, cy + 10, -10656384, false);
      String hint = Fmt.tr("§7alles in einer Datei · Hauptmenü immer an", "§7all in one file · main menu always on");
      g.text(
         this.font, Theme.fit(this.font, hint, cw - this.font.width("SKYNET MODS") - 30), cx + 18 + this.font.width("SKYNET MODS"), cy + 10, -7892824, false
      );
      int ry = cy + 26;

      for (String[] m : all) {
         String id = m[0];
         boolean running = Modules.on(id);
         boolean want = Modules.wanted(id);
         boolean rowHov = over(mx, my, cx + 4, ry - 2, cw - 8, rowH - 2);
         if (rowHov) {
            Theme.rrect(g, cx + 4, ry - 2, cw - 8, rowH - 2, 3, Theme.alpha(-15393746, 192));
         }

         int dot = running && want ? -13315175 : (want ? -18905 : -10656384);
         Theme.rrect(g, cx + 12, ry + 4, 6, 6, 3, dot);
         int sw = 30;
         int sx = cx + cw - 12 - sw;
         int sy = ry + 4;
         boolean swHov = over(mx, my, sx, sy, sw, 14);
         Theme.pill(g, sx, sy, sw, 14, want ? Theme.alpha(-13315175, swHov ? 255 : 204) : (swHov ? -13945515 : -15393746), want ? -13315175 : -13945515);
         Theme.rrect(g, want ? sx + sw - 13 : sx + 2, sy + 2, 10, 10, 5, want ? -16316145 : -7892824);
         this.hits.add(new Page.Hit(sx - 2, sy - 2, sw + 4, 18, () -> Modules.set(id, !Modules.wanted(id))));
         int right = sx - 6;
         if (running) {
            String lbl = Fmt.tr("Öffnen", "Open");
            int pw = this.font.width(lbl) + 16;
            right = sx - 6 - pw;
            this.pill(g, right, ry + 2, lbl, false, mx, my, () -> openPart(id));
            right -= 6;
         } else {
            String off = want ? Fmt.tr("§6nach Neustart", "§6after restart") : Fmt.tr("§8aus", "§8off");
            right = sx - 8 - this.font.width(off);
            g.text(this.font, off, right, ry + 7, -7892824, false);
            right -= 6;
         }

         int tw = right - (cx + 24);
         g.text(this.font, Theme.fit(this.font, m[1], tw), cx + 24, ry + 1, running && want ? -1446409 : -7892824, false);
         g.text(this.font, Theme.fit(this.font, "§7" + Fmt.tr(m[2], m[3]) + " §8· " + m[4], tw), cx + 24, ry + 12, -7892824, false);
         ry += rowH;
      }

      if (restart) {
         g.text(
            this.font,
            Theme.fit(this.font, Fmt.tr("§6⟳ Minecraft neu starten, damit die Änderung greift", "§6⟳ Restart Minecraft for the change to apply"), cw - 20),
            cx + 12,
            ry + 2,
            -18905,
            false
         );
      }

      return ch;
   }

   private static void openPart(String id) {
      switch (id) {
         case "dungeons":
            DungeonsClient.open();
            break;
         case "hollows":
            HollowsClient.open();
            break;
         case "slayer":
            SlayerClient.open();
            break;
         case "diana":
            DianaClient.open();
            break;
         case "music":
            MusicClient.open();
            break;
         case "bazaar":
            net.skynet.bazaar.BazaarClient.open();
            break;
         case "money":
            net.skynet.money.MoneyClient.open();
            break;
         default:
            net.minecraft.client.Minecraft.getInstance().gui.setScreen(
               id.equals("mining") || id.equals("farming") || id.equals("fishing") || id.equals("foraging") ? net.skynet.common.SkillScreen.open(id, null) : SkyNetSettings.create(id));
      }
   }

   private static boolean isPreset(int size, int x, int y, int z) {
      return Store.S.heldItemSize == size && Store.S.heldItemX == x && Store.S.heldItemY == y && Store.S.heldItemZ == z;
   }

   private static void preset(int size, int x, int y, int z) {
      Store.S.heldItemSize = size;
      Store.S.heldItemX = x;
      Store.S.heldItemY = y;
      Store.S.heldItemZ = z;
      Store.save();
   }

   private static int clamp(int v) {
      return Math.max(-40, Math.min(40, v));
   }

   private int stepper(GuiGraphicsExtractor g, int px, int py, String label, int value, int mx, int my, IntConsumer step) {
      g.text(this.font, label, px, py + 5, -7892824, false);
      int cx = px + Math.max(36, this.font.width(label) + 6);
      cx += this.pill(g, cx, py, "−", false, mx, my, () -> {
         step.accept(-2);
         Store.save();
      }) + 4;
      String v = (value > 0 ? "+" : "") + value;
      g.text(this.font, v, cx + 14 - this.font.width(v) / 2, py + 5, value == 0 ? -1446409 : -11410, false);
      cx += 32;
      cx += this.pill(g, cx, py, "+", false, mx, my, () -> {
         step.accept(2);
         Store.save();
      });
      return cx - px;
   }

   @Override
   public boolean click(double mx, double my, int button) {
      return this.clickHits(mx, my);
   }
}
