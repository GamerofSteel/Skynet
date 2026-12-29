package net.skynet.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.FindNav;
import net.skynet.Fmt;
import net.skynet.Profiles;

public class FinderPage extends Page {
   private static final int CELL = 18;
   private static final String[] FILTERS_DE = new String[]{"Alle", "Inventar", "Ender Chest", "Backpacks", "Sonstige"};
   private static final String[] FILTERS_EN = new String[]{"All", "Inventory", "Ender Chest", "Backpacks", "Other"};
   private static final String[] FILTERS_SHORT = new String[]{"All", "Inv", "E-Chest", "BP", "Other"};
   private EditBox search;
   private String[] filters = FILTERS_EN;
   private int searchW;
   private String query = "";
   private int filter = 0;
   private boolean onlyHits = false;
   private double scroll = 0.0;
   private int seen = -1;
   private int contentH = 0;
   private final Map<String, Profiles.PItem[]> grid = new HashMap<>();
   private final List<int[]> overlays = new ArrayList<>();
   private final List<int[]> counts = new ArrayList<>();
   private Profiles.PItem hover;
   private Profiles.Cont hoverCont;

   @Override
   public String eyebrow() {
      return Fmt.tr("Alle deine Behälter auf einen Blick", "All your storage at a glance");
   }

   @Override
   public String titleA() {
      return "Item-";
   }

   @Override
   public String titleB() {
      return "Finder";
   }

   @Override
   public String title() {
      return "Item-Finder";
   }

   @Override
   public String subtitle() {
      return !Profiles.mineStatus.isEmpty()
         ? Profiles.mineStatus
         : Fmt.tr(
            "Suchen → Treffer leuchten grün · Klick öffnet den Behälter und zeigt dir den Slot",
            "Search → hits glow green · click opens the container and shows you the slot"
         );
   }

   @Override
   public List<Page.Chip> chips() {
      Profiles.Prof p = Profiles.mine;
      if (p == null) {
         return List.of();
      }

      int hits = 0;
      double val = 0.0;

      for (Profiles.PItem it : p.items()) {
         if (!it.cont().isEmpty() && this.match(it)) {
            hits++;
            double v = it.unit();
            if (v > 0.0) {
               val += v * it.count();
            }
         }
      }

      return List.of(
         new Page.Chip(this.query.isBlank() ? "Items" : Fmt.tr("Treffer", "Hits"), String.valueOf(hits), this.query.isBlank() ? -1446409 : -13315175),
         new Page.Chip(Fmt.tr("Wert", "Value"), Fmt.coins(val), -18905)
      );
   }

   /** Breite fürs Suchfeld: Filter, „Hits only“ und „reload“ stehen immer daneben */
   private int room() {
      int rest = 84 + this.font.width(Fmt.tr("Nur Treffer", "Hits only")) + this.font.width(Fmt.tr("neu laden", "reload"));

      for (String o : this.filters) {
         rest += this.font.width(o) + 16;
      }

      return Math.min(Math.min(240, this.w / 3), this.w - rest);
   }

   @Override
   protected void init() {
      this.filters = Fmt.de() ? FILTERS_DE : FILTERS_EN;
      this.searchW = this.room();
      if (this.searchW < 70) {
         this.filters = FILTERS_SHORT;
         this.searchW = Math.max(60, this.room());
      }

      String hint = Fmt.tr("Item suchen, z. B. Hyperion", "Search item, e.g. Hyperion");
      if (this.font.width(hint) > this.searchW - 24) {
         hint = Fmt.tr("Item suchen", "Search item");
      }

      this.search = this.field(
         this.x + 8, this.y + 8, this.searchW, hint, this.query, v -> {
            this.query = v;
            this.scroll = 0.0;
         }
      );
      Profiles.loadMine(false);
   }

   private boolean match(Profiles.PItem it) {
      String q = this.query.trim().toLowerCase(Locale.ROOT);
      return q.isEmpty() || Profiles.search(it).contains(q);
   }

   private boolean filterOk(Profiles.Cont c) {
      String k = c.key();

      return switch (this.filter) {
         case 1 -> k.equals("inv") || k.equals("armor") || k.equals("equip");
         case 2 -> k.startsWith("ec:");
         case 3 -> k.startsWith("bp:");
         case 4 -> !k.equals("inv") && !k.equals("armor") && !k.equals("equip") && !k.startsWith("ec:") && !k.startsWith("bp:");
         default -> true;
      };
   }

   private void rebuildGrid(Profiles.Prof p) {
      this.grid.clear();
      if (p != null) {
         for (Profiles.Cont c : p.containers()) {
            this.grid.put(c.key(), new Profiles.PItem[Math.max(1, c.size())]);
         }

         for (Profiles.PItem it : p.items()) {
            Profiles.PItem[] arr = this.grid.get(it.cont());
            if (arr != null && it.slot() >= 0 && it.slot() < arr.length) {
               arr[it.slot()] = it;
            }
         }
      }
   }

   private static int displayToSlot(String key, int d, int size) {
      if (key.equals("inv") && size == 36) {
         return d < 27 ? d + 9 : d - 27;
      } else {
         return d;
      }
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      this.hits.clear();
      Profiles.Prof p = Profiles.mine;
      if (this.seen != Profiles.version) {
         this.seen = Profiles.version;
         this.rebuildGrid(p);
      }

      Theme.card(g, this.x, this.y, this.w, 34);
      this.drawField(g, this.search, "⌕");
      int cx = this.x + 8 + this.searchW + 8;
      cx += this.seg(g, cx, this.y + 8, this.filters, this.filter, mx, my, i -> {
         this.filter = i;
         this.scroll = 0.0;
      }) + 6;
      cx += this.toggle(g, cx, this.y + 8, Fmt.tr("Nur Treffer", "Hits only"), this.onlyHits, mx, my, () -> {
         this.onlyHits = !this.onlyHits;
         this.scroll = 0.0;
      }) + 6;
      String l = Profiles.mineLabel();
      int pw = this.font.width(l) + 16;
      if (cx + pw + 8 > this.x + this.w) {
         l = Profiles.mineLoading ? "…" : (Profiles.mineStatus.isEmpty() ? Fmt.tr("neu laden", "reload") : Fmt.tr("§cnochmal", "§cretry"));
         pw = this.font.width(l) + 16;
      }

      this.pill(g, this.x + this.w - 8 - pw, this.y + 8, l, false, mx, my, () -> Profiles.loadMine(true));

      int top = this.y + 42;
      int viewH = this.h - 42;
      this.hover = null;
      this.hoverCont = null;
      if (p == null) {
         Theme.card(g, this.x, top, this.w, viewH);
         g.centeredText(
            this.font,
            Profiles.mineLoading
               ? Fmt.tr("Lade deine Inventare…", "Loading your inventories…")
               : (Profiles.mineStatus.isEmpty() ? "–" : Fmt.stripColor(Profiles.mineStatus)),
            this.x + this.w / 2,
            top + 30,
            -7892824
         );
      } else {
         int cardW = 178;
         int gap = 8;
         int cols = Math.max(1, (this.w + gap) / (cardW + gap));
         int realW = (this.w - (cols - 1) * gap) / cols;
         boolean q = !this.query.isBlank();
         List<Profiles.Cont> shown = new ArrayList<>();
         Iterator colY = p.containers().iterator();

         while (true) {
            Profiles.Cont c;
            while (true) {
               if (!colY.hasNext()) {
                  int[] colYx = new int[cols];
                  g.enableScissor(this.x, top, this.x + this.w, top + viewH);
                  int idx = 0;

                  for (Profiles.Cont cxx : shown) {
                     int col = 0;

                     for (int k = 1; k < cols; k++) {
                        if (colYx[k] < colYx[col]) {
                           col = k;
                        }
                     }

                     int rows = Math.max(1, (cxx.size() + 8) / 9);
                     int ch = 24 + rows * 18 + 8;
                     int cx0 = this.x + col * (realW + gap);
                     int cy0 = top + colYx[col] - (int)this.scroll;
                     colYx[col] += ch + gap;
                     idx++;
                     if (cy0 <= top + viewH && cy0 + ch >= top) {
                        Profiles.PItem[] arr = this.grid.get(cxx.key());
                        int hitsIn = 0;
                        int used = 0;
                        if (arr != null) {
                           for (Profiles.PItem it : arr) {
                              if (it != null) {
                                 used++;
                                 if (q && this.match(it)) {
                                    hitsIn++;
                                 }
                              }
                           }
                        }

                        boolean hasHit = q && hitsIn > 0;
                        Theme.box(g, cx0, cy0, realW, ch, -15789022, hasHit ? Theme.alpha(-13315175, 170) : -14735552);
                        if (hasHit) {
                           g.fill(cx0 + 1, cy0 + 1, cx0 + realW - 1, cy0 + 3, -13315175);
                        }

                        g.text(this.font, Theme.fit(this.font, cxx.label(), realW - 60), cx0 + 8, cy0 + 8, -1446409, false);
                        String info = hasHit ? "§a" + hitsIn + Fmt.tr(" Treffer", " hits") : "§8" + used + "/" + cxx.size();
                        g.text(this.font, info, cx0 + realW - 8 - this.font.width(Fmt.stripColor(info)), cy0 + 8, -7892824, false);
                        int gx = cx0 + (realW - 162) / 2;
                        int gy = cy0 + 22;

                        for (int d = 0; d < cxx.size(); d++) {
                           int sx = gx + d % 9 * 18;
                           int sy = gy + d / 9 * 18;
                           if (cxx.key().equals("inv") && cxx.size() == 36 && d >= 27) {
                              sy += 3;
                           }

                           g.fill(sx, sy, sx + 18 - 1, sy + 18 - 1, -15393746);
                           int slot = displayToSlot(cxx.key(), d, cxx.size());
                           Profiles.PItem it = arr != null && slot < arr.length ? arr[slot] : null;
                           if (it != null) {
                              boolean hit = this.match(it);
                              if (q && hit) {
                                 g.fill(sx, sy, sx + 18 - 1, sy + 18 - 1, Theme.alpha(-13315175, 85));
                              }

                              if (q && !hit) {
                                 Theme.round(g, sx + 6, sy + 6, 5, 5, Theme.alpha(Theme.rarity(Data.tier(it.id())), 80));
                              } else {
                                 Icons.draw(g, it.id(), sx + 1, sy + 1, Theme.rarity(Data.tier(it.id())));
                                 if (it.count() > 1) {
                                    this.counts.add(new int[]{sx, sy, it.count()});
                                 }
                              }

                              boolean hov = over(mx, my, sx, sy, 17, 17) && my >= top && my < top + viewH;
                              this.overlays.add(new int[]{sx, sy, q ? (hit ? 1 : 2) : 0, hov ? 1 : 0});
                              if (hov) {
                                 this.hover = it;
                                 this.hoverCont = cxx;
                                 Profiles.PItem target = it;
                                 Profiles.Cont tc = cxx;
                                 this.hits.add(new Page.Hit(sx, sy, 17, 17, () -> FindNav.go(target, tc)));
                              }
                           }
                        }
                     }
                  }

                  g.nextStratum();

                  for (int[] o : this.overlays) {
                     int sx = o[0];
                     int sy = o[1];
                     if (o[2] == 1) {
                        g.fill(sx, sy, sx + 18 - 1, sy + 1, -13315175);
                        g.fill(sx, sy + 18 - 2, sx + 18 - 1, sy + 18 - 1, -13315175);
                        g.fill(sx, sy, sx + 1, sy + 18 - 1, -13315175);
                        g.fill(sx + 18 - 2, sy, sx + 18 - 1, sy + 18 - 1, -13315175);
                     }

                     if (o[3] == 1) {
                        g.fill(sx, sy, sx + 18 - 1, sy + 18 - 1, 1090519039);
                     }
                  }

                  for (int[] cxx : this.counts) {
                     String n = String.valueOf(cxx[2]);
                     g.text(this.font, n, cxx[0] + 18 - 1 - this.font.width(n), cxx[1] + 18 - 9, -1446409, true);
                  }

                  this.overlays.clear();
                  this.counts.clear();
                  g.disableScissor();
                  this.contentH = 0;

                  for (int v : colYx) {
                     this.contentH = Math.max(this.contentH, v);
                  }

                  this.scroll = Math.max(0.0, Math.min(this.scroll, Math.max(0, this.contentH - viewH)));
                  if (shown.isEmpty()) {
                     g.centeredText(
                        this.font,
                        q ? Fmt.tr("Nichts gefunden.", "Nothing found.") : Fmt.tr("Keine Behälter.", "No containers."),
                        this.x + this.w / 2,
                        top + 30,
                        -7892824
                     );
                  }

                  if (this.contentH > viewH) {
                     int bh = Math.max(20, viewH * viewH / this.contentH);
                     int by = top + (int)((viewH - bh) * (this.scroll / (this.contentH - viewH)));
                     Theme.round(g, this.x + this.w - 3, by, 3, bh, -13945515);
                  }

                  if (this.hover != null) {
                     double v = this.hover.unit() * this.hover.count();
                     List<Component> t = new ArrayList<>();
                     t.add(Component.literal(this.hover.name()).withColor(Theme.rarity(Data.tier(this.hover.id()))));
                     t.add(Component.literal("§7" + this.hover.where()));
                     if (v > 0.0) {
                        t.add(Component.literal(Fmt.tr("§7Wert: §6", "§7Value: §6") + Fmt.coins(v)));
                     }

                     boolean canOpen = this.hoverCont != null
                        && (!this.hoverCont.command().isEmpty() || this.hoverCont.key().equals("inv") || this.hoverCont.key().equals("armor"));
                     t.add(
                        Component.literal(
                           canOpen
                              ? Fmt.tr("§eKlick: hinbringen – der Slot leuchtet grün", "§eClick: take me there – the slot glows green")
                              : Fmt.tr("§eKlick: Slot merken (Behälter selbst öffnen)", "§eClick: remember slot (open the container yourself)")
                        )
                     );
                     this.s.tooltip(g, t, mx, my);
                  }

                  g.text(
                     this.font,
                     "§8"
                        + Fmt.tr(
                           "Stand vom letzten Laden, gilt bis zu 6 Stunden", "Storage from the last load, kept for up to 6 hours"
                        ),
                     this.x,
                     this.y + this.h + 2 - 0,
                     -10656384,
                     false
                  );
                  return;
               }

               c = (Profiles.Cont)colY.next();
               if (this.filterOk(c)) {
                  Profiles.PItem[] arr = this.grid.get(c.key());
                  if (!this.onlyHits || !q) {
                     break;
                  }

                  boolean any = false;
                  if (arr != null) {
                     for (Profiles.PItem it : arr) {
                        if (it != null && this.match(it)) {
                           any = true;
                           break;
                        }
                     }
                  }

                  if (any) {
                     break;
                  }
               }
            }

            shown.add(c);
         }
      }
   }

   @Override
   public boolean click(double mx, double my, int button) {
      return this.clickHits(mx, my);
   }

   @Override
   public boolean scroll(double mx, double my, double v) {
      this.scroll -= v * 18.0 * 2.0;
      return true;
   }
}
