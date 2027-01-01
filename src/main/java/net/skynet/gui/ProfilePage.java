package net.skynet.gui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.Accessories;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.PfPrices;
import net.skynet.ProfileStats;
import net.skynet.Profiles;
import net.skynet.SkyNetClient;
import net.skynet.Store;

public class ProfilePage extends TablePage {
   private static final Map<String, String> SK_ICON = Map.ofEntries(
      Map.entry("FARMING", "WHEAT"),
      Map.entry("MINING", "STONE_PICKAXE"),
      Map.entry("COMBAT", "STONE_SWORD"),
      Map.entry("FORAGING", "SAPLING"),
      Map.entry("FISHING", "FISHING_ROD"),
      Map.entry("ENCHANTING", "ENCHANTMENT_TABLE"),
      Map.entry("ALCHEMY", "BREWING_STAND_ITEM"),
      Map.entry("TAMING", "BONE"),
      Map.entry("CARPENTRY", "WORKBENCH"),
      Map.entry("HUNTING", "BOW"),
      Map.entry("RUNECRAFTING", "MAGMA_CREAM"),
      Map.entry("SOCIAL", "EMERALD")
   );
   private static final String[] CLS_ICON = new String[]{"GOLDEN_APPLE", "BLAZE_ROD", "IRON_SWORD", "BOW", "IRON_CHESTPLATE"};
   private static final String[] SL_ICON = new String[]{"REVENANT_FLESH", "TARANTULA_WEB", "WOLF_TOOTH", "NULL_SPHERE", "DERELICT_ASHE", "COVEN_SEAL"};
   private static final long[][] SLAYER_LV = new long[][]{
      {5L, 15L, 200L, 1000L, 5000L, 20000L, 100000L, 400000L, 1000000L},
      {5L, 25L, 200L, 1000L, 5000L, 20000L, 100000L, 400000L, 1000000L},
      {10L, 30L, 250L, 1500L, 5000L, 20000L, 100000L, 400000L, 1000000L},
      {10L, 30L, 250L, 1500L, 5000L, 20000L, 100000L, 400000L, 1000000L},
      {10L, 30L, 250L, 1500L, 5000L, 20000L, 100000L, 400000L, 1000000L},
      {20L, 75L, 240L, 840L, 2400L}
   };
   private static final Map<String, String> COLL_ICON = Map.ofEntries(
      Map.entry("INK_SACK:3", "ENCHANTED_COCOA"),
      Map.entry("INK_SACK:4", "ENCHANTED_LAPIS_LAZULI"),
      Map.entry("LOG:1", "ENCHANTED_SPRUCE_LOG"),
      Map.entry("LOG:2", "ENCHANTED_BIRCH_LOG"),
      Map.entry("LOG:3", "ENCHANTED_JUNGLE_LOG"),
      Map.entry("LOG_2", "ENCHANTED_ACACIA_LOG"),
      Map.entry("LOG_2:1", "ENCHANTED_DARK_OAK_LOG"),
      Map.entry("RAW_FISH:1", "ENCHANTED_RAW_SALMON"),
      Map.entry("RAW_FISH:2", "ENCHANTED_CLOWNFISH"),
      Map.entry("RAW_FISH:3", "ENCHANTED_PUFFERFISH"),
      Map.entry("SAND:1", "ENCHANTED_RED_SAND")
   );
   private static final Map<String, String> COLL_NAME = Map.ofEntries(
      Map.entry("LOG", "Oak Wood"),
      Map.entry("LOG:1", "Spruce Wood"),
      Map.entry("LOG:2", "Birch Wood"),
      Map.entry("LOG:3", "Jungle Wood"),
      Map.entry("LOG_2", "Acacia Wood"),
      Map.entry("LOG_2:1", "Dark Oak Wood"),
      Map.entry("INK_SACK:3", "Cocoa Beans"),
      Map.entry("INK_SACK:4", "Lapis Lazuli"),
      Map.entry("RAW_FISH", "Raw Fish"),
      Map.entry("RAW_FISH:1", "Raw Salmon"),
      Map.entry("RAW_FISH:2", "Clownfish"),
      Map.entry("RAW_FISH:3", "Pufferfish"),
      Map.entry("SAND:1", "Red Sand"),
      Map.entry("POTATO_ITEM", "Potato"),
      Map.entry("CARROT_ITEM", "Carrot"),
      Map.entry("MUSHROOM_COLLECTION", "Mushroom"),
      Map.entry("NETHER_STALK", "Nether Wart"),
      Map.entry("ENDER_STONE", "End Stone"),
      Map.entry("MYCEL", "Mycelium"),
      Map.entry("SULPHUR", "Gunpowder"),
      Map.entry("QUARTZ", "Nether Quartz"),
      Map.entry("PORK", "Raw Porkchop"),
      Map.entry("RAW_CHICKEN", "Raw Chicken"),
      Map.entry("GEMSTONE_COLLECTION", "Gemstone"),
      Map.entry("SUGAR_CANE", "Sugar Cane"),
      Map.entry("SEEDS", "Seeds")
   );
   private static final Map<Item, ItemStack> STACKS = new HashMap<>();
   private static final int NAV_H = 18;
   private static final int SB = 112;
   private static final Map<String, Integer> SEC_COL = Map.ofEntries(
      Map.entry("ov", -18905),
      Map.entry("nw", -11410),
      Map.entry("sk", -10696449),
      Map.entry("eq", -5796870),
      Map.entry("dg", -4944641),
      Map.entry("sl", -303249),
      Map.entry("mi", -13315175),
      Map.entry("pe", -37930),
      Map.entry("ci", -30147),
      Map.entry("fa", -4855725),
      Map.entry("fi", -11556609),
      Map.entry("ri", -3642369),
      Map.entry("co", -11410),
      Map.entry("mo", -7892824)
   );
   private EditBox nameBox;
   private int view = 0;
   private int accMode = 0;
   private int seenProf = -1;
   private int seenPlayer = -1;
   private int seenData = -1;
   private int seenView = -1;
   private int ownCount = 0;
   private int missCount = 0;
   /** Zeilen der Liste: fehlende, Upgrades und Recombobulator */
   private int missRows = 0;
   private int seenNw = -1;
   private int seenNwData = -1;
   private boolean autoLoaded = false;
   private double scrollY = 0.0;
   private double scrollTo = 0.0;
   private int contentH = 0;
   private long loadedAt = 0L;
   private long dragAt = 0L;
   private long lastFrame = 0L;
   private float yaw = 0.5F;
   private float pitch = 0.15F;
   private int skinX;
   private int skinY;
   private int skinW;
   private int skinH;
   private int top;
   private int cx0;
   private int cw0;
   private final Map<String, Integer> secY = new HashMap<>();
   private String activeSec = "ov";
   private List<Component> tip;
   private final List<ProfilePage.NW> nw = new ArrayList<>();
   private double nwTotal = 0.0;

   public ProfilePage() {
      this.sortCol = 3;
   }

   @Override
   public String eyebrow() {
      return Fmt.tr("SkyBlock-Profil", "SkyBlock profile");
   }

   @Override
   public String titleA() {
      return Profiles.current == null ? "SkyBlock-" : Profiles.current.name();
   }

   @Override
   public String titleB() {
      return Profiles.current == null ? Fmt.tr("Profil", "Profile") : "";
   }

   @Override
   public String title() {
      return Fmt.tr("SkyBlock-Profil", "SkyBlock profile");
   }

   @Override
   public String subtitle() {
      return Profiles.status.isEmpty()
         ? Fmt.tr("Über Coflnet · lädt beim Öffnen, gilt 6 Stunden", "Via Coflnet · loads when you open it, kept for 6 hours")
         : Profiles.status;
   }

   private static double purse(Profiles.Prof p) {
      if (Profiles.isMe(p)) {
         double l = Profiles.livePurse();
         if (l >= 0.0) {
            return l;
         }
      }

      return p.purse();
   }

   @Override
   public List<Page.Chip> chips() {
      Profiles.Prof p = Profiles.current;
      return p == null
         ? List.of()
         : List.of(
            new Page.Chip("SkyBlock Lvl", String.valueOf((int)p.sbLevel()), -10696449),
            new Page.Chip("Magical Power", String.valueOf(p.magicalPower()), -5796870),
            new Page.Chip(Fmt.tr("Skill-Ø", "Skill avg"), String.format(Locale.ROOT, "%.1f", skillAvg(p, ProfileStats.of(p))), -18905)
         );
   }

   private String[][] nav() {
      return new String[][]{
         {"ov", Fmt.tr("Übersicht", "Overview"), "EXP_BOTTLE"},
         {"nw", Fmt.tr("Vermögen", "Networth"), "GOLD_BLOCK"},
         {"sk", "Skills", "STONE_SWORD"},
         {"eq", Fmt.tr("Ausrüstung", "Gear"), "DIAMOND_CHESTPLATE"},
         {"dg", "Dungeons", "SKELETON_KEY"},
         {"sl", "Slayer", "REVENANT_FLESH"},
         {"mi", "Mining", "STONE_PICKAXE"},
         {"pe", "Pets", "BONE"},
         {"ci", "Crimson Isle", "BLAZE_POWDER"},
         {"fa", "Farming", "WHEAT"},
         {"fi", "Fishing", "FISHING_ROD"},
         {"ri", "Rift", "RIFT_PRISM"},
         {"co", "Collections", "PAINTING"},
         {"mo", Fmt.tr("Weiteres", "More"), "ENDER_CHEST"}
      };
   }

   private static int secCol(String id) {
      return SEC_COL.getOrDefault(id, -18905);
   }

   private void setView(int v) {
      if (v != this.view) {
         this.view = v;
         this.scroll = 0.0;
         if (v == 1) {
            this.sortCol = 3;
            this.sortDir = -1;
         } else if (v == 2) {
            this.accMode = 0;
            this.sortCol = 4;
            this.sortDir = 1;
         }
      }
   }

   private void header(GuiGraphicsExtractor g, int mx, int my) {
      this.drawField(g, this.nameBox, "☺");
      this.pill(g, this.x + 136, this.y - 1, Profiles.loading ? "…" : Fmt.tr("Laden", "Load"), true, mx, my, () -> Profiles.load(this.nameBox.getValue()));
      Profiles.Prof p = Profiles.current;
      String[] tabs = new String[]{
         Fmt.tr("Profil", "Profile"),
         "Items" + (p == null ? "" : " · " + p.items().size()),
         "Accessories" + (p == null ? "" : " · " + this.missCount + Fmt.tr(" fehlen", " missing"))
      };
      int tw = 4;

      for (String t : tabs) {
         tw += this.font.width(t) + 16;
      }

      int tx = Math.max(this.x + 196, this.x + this.w - tw);
      this.seg(g, tx, this.y - 1, tabs, this.view, mx, my, this::setView);
   }

   private void sidebar(GuiGraphicsExtractor g, int mx, int my) {
      String[][] n = this.nav();
      int sy = this.top;
      int sh = this.y + this.h - this.top;
      Theme.rrect(g, this.x, sy, 112, sh, 5, Theme.alpha(-15789022, 240));
      Theme.ring(g, this.x, sy, 112, sh, 5, -14735552);
      int ih = Math.max(13, Math.min(19, (sh - 30) / n.length));
      int iy = sy + 6;
      Theme.spaced(g, this.font, Fmt.tr("BEREICHE", "SECTIONS"), this.x + 9, iy + 2, -10656384, 1);
      iy += 14;

      for (int i = 0; i < n.length; i++) {
         String id = n[i][0];
         boolean on = id.equals(this.activeSec);
         boolean hov = over(mx, my, this.x + 4, iy, 104, ih);
         int col = secCol(id);
         if (on) {
            Theme.rrect(g, this.x + 4, iy, 104, ih, 4, Theme.alpha(-15393746, 240));
         } else if (hov) {
            Theme.rrect(g, this.x + 4, iy, 104, ih, 4, Theme.alpha(-15393746, 144));
         }

         if (on) {
            Theme.rrect(g, this.x + 112 - 12, iy + ih / 2 - 2, 4, 4, 2, col);
         }

         if (ih >= 16) {
            Icons.draw(g, n[i][2], this.x + 9, iy + (ih - 16) / 2, -7892824);
         }

         g.text(
            this.font, Theme.fit(this.font, n[i][1], 68), this.x + (ih >= 16 ? 29 : 12), iy + (ih - 8) / 2, on ? -1446409 : (hov ? -1446409 : -7892824), false
         );
         this.hits.add(new Page.Hit(this.x + 4, iy, 104, ih, () -> {
            Integer y0 = this.secY.get(id);
            if (y0 != null) {
               this.scrollTo = y0.intValue();
            }
         }));
         iy += ih;
      }
   }

   @Override
   protected int aboveSpace() {
      return 24;
   }

   @Override
   protected int searchWidth() {
      return Math.min(220, this.w / 3);
   }

   @Override
   protected void init() {
      String def = Store.S.lastPlayer.isEmpty() ? Minecraft.getInstance().getUser().getName() : Store.S.lastPlayer;
      this.nameBox = this.field(this.x, this.y, 132, Fmt.tr("Minecraft-Name", "Minecraft name"), def, null);
      super.init();
      if (!this.autoLoaded && Profiles.current == null && !Profiles.loading) {
         this.autoLoaded = true;
         Profiles.load(def);
      } else {
         Profiles.refresh(false);
      }
   }

   @Override
   protected TablePage.Col[] cols() {
      if (this.view == 2) {
         return this.accMode == 0
            ? new TablePage.Col[]{
               new TablePage.Col("Accessory", 30, false),
               new TablePage.Col("Rarity", 11, false),
               new TablePage.Col("MP", 6, true),
               new TablePage.Col(Fmt.tr("Preis", "Price"), 10, true),
               new TablePage.Col("Coins/MP", 10, true),
               new TablePage.Col(Fmt.tr("Art", "Type"), 8, false)
            }
            : new TablePage.Col[]{
               new TablePage.Col("Accessory", 30, false),
               new TablePage.Col("Rarity", 11, false),
               new TablePage.Col("MP", 6, true),
               new TablePage.Col(Fmt.tr("Wert", "Value"), 10, true),
               new TablePage.Col(Fmt.tr("Fundort", "Location"), 18, false)
            };
      } else {
         return new TablePage.Col[]{
            new TablePage.Col("Item", 30, false),
            new TablePage.Col(Fmt.tr("Anz.", "Qty"), 6, true),
            new TablePage.Col(Fmt.tr("Fundort", "Location"), 22, false),
            new TablePage.Col(Fmt.tr("Wert", "Value"), 11, true)
         };
      }
   }

   @Override
   protected void fill(List<TablePage.Row> out) {
      Profiles.Prof p = Profiles.current;
      if (p != null) {
         if (this.view == 2) {
            for (Accessories.Acc a : this.accMode == 0 ? Accessories.missing(p) : Accessories.owned(p)) {
               TablePage.Row r = itemRow(this.accMode == 0 ? 6 : 5, a.id());
               int col = Theme.rarity(a.tier());
               r.set(0, a.name(), Double.NaN, col);
               r.data = a;
               r.set(1, (a.tier() == null ? "–" : a.tier().replace('_', ' ')) + (a.recomb() ? " ✦" : ""), Double.NaN, col)
                  .set(2, String.valueOf(a.mp()), a.mp(), -5796870)
                  .set(3, a.price() > 0.0 ? Fmt.coins(a.price()) : "–", a.price() > 0.0 ? a.price() : Double.NaN, -11410);
               if (this.accMode == 0) {
                  r.set(4, Fmt.coins(a.coinsPerMp()), a.coinsPerMp(), -10696449).set(5, a.where(), Double.NaN, -7892824);
               } else {
                  r.set(4, a.where(), Double.NaN, -7892824);
               }

               out.add(r);
            }
         } else {
            for (Profiles.PItem it : p.items()) {
               double v = it.unit() * it.count();
               TablePage.Row r = itemRow(4, it.id());
               r.set(0, it.name(), Double.NaN, Theme.rarity(Data.tier(it.id())));
               r.search = Profiles.search(it);
               if (it.skin()) {
                  r.badge = "SKIN";
               }

               r.data = it;
               r.set(1, String.valueOf(it.count()), it.count(), -1446409)
                  .set(2, it.where(), Double.NaN, -7892824)
                  .set(3, v > 0.0 ? Fmt.coins(v) : "–", v > 0.0 ? v : Double.NaN, -11410);
               out.add(r);
            }
         }
      }
   }

   /** guenstigster Weg zu +50 Magical Power: MP, Coins, Anzahl */
   private double[] plan = new double[3];

   @Override
   protected void controls(GuiGraphicsExtractor g, int cx, int cy, int mx, int my) {
      if (this.view == 2) {
         this.seg(
            g,
            cx,
            cy,
            new String[]{Fmt.tr("Fehlend & Upgrades (", "Missing & upgrades (") + this.missRows + ")", Fmt.tr("Vorhanden (", "Owned (") + this.ownCount + ")"},
            this.accMode,
            mx,
            my,
            i -> {
               this.accMode = i;
               this.sortCol = i == 0 ? 4 : 2;
               this.sortDir = i == 0 ? 1 : -1;
               this.rebuild();
            }
         );
         if (this.accMode == 0 && this.plan[2] > 0) {
            String t = Fmt.tr("§7Günstigste §d+", "§7Cheapest §d+") + (int)this.plan[0] + " MP§7: §6" + Fmt.coins(this.plan[1]) + " §8(" + (int)this.plan[2] + ")";
            int tx = this.x + this.w - 6 - this.font.width(t);
            if (tx > cx + 230) {
               g.text(this.font, t, tx, cy + 5, -1, false);
            }
         }
      }
   }

   @Override
   protected List<Component> tip(TablePage.Row r) {
      if (r.data instanceof Accessories.Acc a) {
         if (a.step() != null) {
            return net.skynet.accessory.AccText.tipClick(a.step());
         }
         return List.of(
            Component.literal(a.name()).withColor(r.colors[0]),
            Component.literal("§5" + a.mp() + " Magical Power"),
            Component.literal("§7" + a.where())
         );
      } else {
         Profiles.PItem it = (Profiles.PItem)r.data;
         return List.of(
            Component.literal(it.name()).withColor(r.colors[0]),
            Component.literal("§8" + it.id()),
            Component.literal(Fmt.tr("§7Fundort: §f", "§7Location: §f") + it.where()),
            Component.literal(Fmt.tr("§eRechtsklick: ins Portfolio", "§eRight-click: add to portfolio"))
         );
      }
   }

   @Override
   protected void clicked(TablePage.Row r, int button) {
      if (r.data instanceof Accessories.Acc a) {
         if (this.accMode == 0) {
            net.skynet.accessory.AccText.act(a.step());
         }
      } else if (button == 1) {
         Profiles.PItem it = (Profiles.PItem)r.data;
         if (Store.addUnique(it.id(), it.uuid())) {
            Store.save();
            PfPrices.refresh(false);
            SkyNetClient.msg("§a+1 " + it.name() + Fmt.tr(" im Portfolio", " in your portfolio"));
         } else {
            SkyNetClient.msg(Fmt.tr("§7Schon im Portfolio.", "§7Already in your portfolio."));
         }
      }
   }

   @Override
   protected String emptyText() {
      if (Profiles.current == null) {
         return Profiles.loading ? Fmt.tr("Lade Profil…", "Loading profile…") : Fmt.tr("Kein Profil geladen.", "No profile loaded.");
      } else {
         return super.emptyText();
      }
   }

   private double anim(double v) {
      float t = Math.min(1.0F, (float)(System.currentTimeMillis() - this.loadedAt) / 900.0F);
      return v * (1.0 - Math.pow(1.0F - t, 3.0));
   }

   private float grow() {
      return Math.min(1.0F, (float)(System.currentTimeMillis() - this.loadedAt) / 1100.0F);
   }

   private void pico(GuiGraphicsExtractor g, String id, int ix, int iy, float phase, boolean hover) {
      float bob = hover ? (float)Math.sin(System.currentTimeMillis() / 300.0 + phase) * 1.2F : 0.0F;
      float sc = hover ? 1.15F : 1.0F;
      g.pose().pushMatrix();
      g.pose().translate(ix + 8, iy + 8 + bob);
      g.pose().scale(sc, sc);
      Icons.draw(g, id, -8, -8, -7892824);
      g.pose().popMatrix();
   }

   private boolean vis(int yy, int hh) {
      return yy + hh >= this.top && yy <= this.y + this.h;
   }

   private void bar(GuiGraphicsExtractor g, int bx, int by, int bw, double p, int col) {
      Theme.rrect(g, bx, by, bw, 4, 2, -14735552);
      int fw = (int)(bw * Math.max(0.0, Math.min(1.0, p)) * this.grow());
      if (fw > 0) {
         Theme.rrect(g, bx, by, Math.max(3, fw), 4, 2, col);
         int gx = bx + (int)(System.currentTimeMillis() / 6L % (bw + 40) - 20L);
         if (gx > bx && gx < bx + fw - 2) {
            g.fill(gx, by, gx + 2, by + 4, 1728053247);
         }
      }
   }

   private static String mmss(double ms) {
      if (!(ms > 0.0)) {
         return "–";
      }

      long s = Math.round(ms / 1000.0);
      return s / 60L + ":" + String.format("%02d", s % 60L);
   }

   private static String loadoutNo(String key) {
      return key.equals("mining") ? "1" : key.substring("mining_".length());
   }

   private static double skillAvg(Profiles.Prof p, ProfileStats st) {
      Set<String> set = Set.of("FARMING", "MINING", "COMBAT", "FORAGING", "FISHING", "ENCHANTING", "ALCHEMY", "TAMING", "CARPENTRY");
      int farmCap = 50 + Math.min(10, (int)st.n("jacobs_contest", "perks", "farming_level_cap"));
      int tameCap = 50 + Math.min(10, st.count("pets_data", "pet_care", "pet_types_sacrificed"));
      double sum = 0.0;
      int n = 0;

      for (Profiles.SkillLv s : p.skills()) {
         if (set.contains(s.key())) {
            Data.Skill d0 = Data.skills.get(s.key());
            int cap = s.key().equals("FARMING") ? Math.min(s.max(), farmCap) : (s.key().equals("TAMING") ? Math.min(s.max(), tameCap) : s.max());
            sum += d0 == null ? s.level() + s.progress() : Profiles.level(s.xp(), d0.cum(), cap);
            n++;
         }
      }

      return n == 0 ? 0.0 : sum / n;
   }

   private static String title(String s) {
      return s != null && !s.isEmpty() ? Data.pretty(s.toUpperCase(Locale.ROOT)) : "–";
   }

   private int tiles(GuiGraphicsExtractor g, boolean d, int gx, int gy, int gw, List<ProfilePage.T> ts, int mx, int my) {
      if (ts.isEmpty()) {
         return 0;
      }

      int cols = Math.max(1, (gw + 8) / 178);
      int tw = (gw - (cols - 1) * 8) / cols;
      int th = 50;
      int rows = (ts.size() + cols - 1) / cols;
      if (d) {
         for (int i = 0; i < ts.size(); i++) {
            ProfilePage.T t = ts.get(i);
            int tx = gx + i % cols * (tw + 8);
            int ty = gy + i / cols * (th + 8);
            if (this.vis(ty, th)) {
               boolean hov = over(mx, my, tx, ty, tw, th);
               Theme.box(g, tx, ty, tw, th, Theme.alpha(-16118246, hov ? 192 : 128), hov ? Theme.alpha(t.color(), 170) : -14735552);
               this.pico(g, t.icon(), tx + 10, ty + 8, i * 0.7F, hov);
               g.text(this.font, Theme.fit(this.font, t.label(), tw - 40), tx + 32, ty + 8, -7892824, false);
               String v = Theme.fit(this.font, t.value(), (int)((tw - 20) / 1.6F));
               Theme.big(g, this.font, v, tx + 10, ty + 24, 1.6F, t.color());
               if (!t.sub().isEmpty()) {
                  g.text(this.font, Theme.fit(this.font, t.sub(), tw - 20), tx + 10, ty + th - 10, -10656384, false);
               }
            }
         }
      }

      return rows * (th + 8) - 8;
   }

   private int skills(GuiGraphicsExtractor g, boolean d, int gx, int gy, int gw, List<ProfilePage.SK> ss, int mx, int my) {
      if (ss.isEmpty()) {
         return 0;
      }

      int cols = Math.max(1, (gw + 8) / 218);
      int cw = (gw - (cols - 1) * 8) / cols;
      int ch = 46;
      int rows = (ss.size() + cols - 1) / cols;
      if (d) {
         for (int i = 0; i < ss.size(); i++) {
            ProfilePage.SK s = ss.get(i);
            int cx = gx + i % cols * (cw + 8);
            int cy = gy + i / cols * (ch + 8);
            if (this.vis(cy, ch)) {
               boolean max = s.lv() >= s.max();
               boolean hov = over(mx, my, cx, cy, cw, ch);
               int col = !max && !s.gold() ? -10696449 : -18905;
               Theme.box(g, cx, cy, cw, ch, hov ? -15393746 : Theme.alpha(-15393746, 200), max ? Theme.alpha(-18905, 153) : (hov ? -13945515 : -14735552));
               this.pico(g, s.icon(), cx + 8, cy + 8, i * 0.6F, hov);
               g.text(this.font, Theme.fit(this.font, s.name(), cw - 80), cx + 30, cy + 8, -1446409, false);
               String lv = String.valueOf((int)Math.floor(this.anim(s.lv())));
               Theme.big(g, this.font, lv, cx + cw - 10 - (int)(this.font.width(lv) * 1.4F), cy + 6, 1.4F, max ? -18905 : -1446409);
               this.bar(g, cx + 30, cy + 22, cw - 40, max ? 1.0 : s.lv() - Math.floor(s.lv()), col);
               String sub = s.sub().isEmpty()
                  ? (max ? "MAX" : String.format(Locale.ROOT, "%.0f%%", (s.lv() - Math.floor(s.lv())) * 100.0) + Fmt.tr(" bis ", " to ") + ((int)s.lv() + 1))
                  : s.sub();
               g.text(this.font, Theme.fit(this.font, sub, cw - 40), cx + 30, cy + 31, -10656384, false);
            }
         }
      }

      return rows * (ch + 8) - 8;
   }

   private int chips(GuiGraphicsExtractor g, boolean d, int gx, int gy, int gw, List<ProfilePage.CH> cs, int mx, int my) {
      if (cs.isEmpty()) {
         return 0;
      }

      int cx = gx;
      int cy = gy;

      for (int i = 0; i < cs.size(); i++) {
         ProfilePage.CH c = cs.get(i);
         int cw = 26 + this.font.width(c.text()) + (c.bold().isEmpty() ? 0 : this.font.width(c.bold()) + 5);
         if (cx + cw > gx + gw && cx > gx) {
            cx = gx;
            cy += 24;
         }

         if (d && this.vis(cy, 20)) {
            boolean hov = over(mx, my, cx, cy, cw, 20);
            Theme.pill(g, cx, cy, cw, 20, hov ? -15393746 : Theme.alpha(-16118246, 160), c.off() ? -14735552 : (hov ? -13945515 : Theme.alpha(-13945515, 170)));
            this.pico(g, c.icon(), cx + 4, cy + 2, i * 0.4F, hov);
            g.text(this.font, c.text(), cx + 22, cy + 6, c.off() ? -10656384 : -1446409, false);
            if (!c.bold().isEmpty()) {
               g.text(this.font, c.bold(), cx + 27 + this.font.width(c.text()), cy + 6, -11410, true);
            }
         }

         cx += cw + 6;
      }

      return cy - gy + 20;
   }

   private int floors(GuiGraphicsExtractor g, boolean d, int gx, int gy, int gw, List<String[]> fs, int mx, int my) {
      if (fs.isEmpty()) {
         return 0;
      }

      int cols = Math.max(1, (gw + 6) / 102);
      int cw = (gw - (cols - 1) * 6) / cols;
      int ch = 46;
      int rows = (fs.size() + cols - 1) / cols;
      if (d) {
         for (int i = 0; i < fs.size(); i++) {
            String[] f = fs.get(i);
            int cx = gx + i % cols * (cw + 6);
            int cy = gy + i / cols * (ch + 6);
            if (this.vis(cy, ch)) {
               boolean hov = over(mx, my, cx, cy, cw, ch);
               Theme.box(g, cx, cy, cw, ch, Theme.alpha(-16118246, hov ? 192 : 128), hov ? -13945515 : -14735552);
               Theme.big(g, this.font, f[0], cx + 8, cy + 6, 1.3F, -11410);
               g.text(this.font, f[1], cx + cw - 8 - this.font.width(f[1]), cy + 8, -1446409, true);
               g.text(this.font, Theme.fit(this.font, f[2], cw - 12), cx + 8, cy + 22, -13315175, false);
               g.text(this.font, Theme.fit(this.font, f[3], cw - 12), cx + 8, cy + 33, -7892824, false);
            }
         }
      }

      return rows * (ch + 6) - 6;
   }

   private int eyebrow(GuiGraphicsExtractor g, boolean d, int ex, int ey, String s) {
      if (d && this.vis(ey, 10)) {
         Theme.spaced(g, this.font, s.toUpperCase(Locale.ROOT), ex, ey, -7892824, 1);
      }

      return 14;
   }

   private int line(GuiGraphicsExtractor g, boolean d, int lx, int ly, String s) {
      if (d && this.vis(ly, 10)) {
         g.text(this.font, s, lx, ly, -7892824, false);
      }

      return 14;
   }

   private int section(GuiGraphicsExtractor g, String id, String icon, String ttl, String right, int sy, int idx, ProfilePage.Body body) {
      int bw = this.cw0 - 28;
      int bh = body.run(false, this.cx0 + 14, sy + 34, bw);
      int hh = 34 + bh + 14;
      int col = secCol(id);
      this.secY.put(id, sy - (this.top - (int)this.scrollY));
      float t = Math.max(0.0F, Math.min(1.0F, (float)(System.currentTimeMillis() - this.loadedAt - idx * 60) / 420.0F));
      int off = (int)((1.0 - (1.0 - Math.pow(1.0F - t, 3.0))) * 18.0);
      int yy = sy + off;
      if (this.vis(yy, hh)) {
         Theme.card(g, this.cx0, yy, this.cw0, hh);
         Theme.hgrad(g, this.cx0 + 6, yy + 1, this.cw0 - 12, 2, Theme.alpha(col, 204), Theme.alpha(col, 0));
         Theme.rrect(g, this.cx0 + 12, yy + 9, 18, 18, 5, Theme.alpha(col, 42), Theme.alpha(col, 16));
         if (icon != null) {
            this.pico(g, icon, this.cx0 + 13, yy + 10, idx, false);
         }

         Theme.big(g, this.font, ttl, this.cx0 + 37, yy + 12, 1.15F, -1446409);
         if (!right.isEmpty()) {
            String r = Theme.fit(this.font, right, this.cw0 - 70 - (int)(this.font.width(ttl) * 1.15F));
            g.text(this.font, r, this.cx0 + this.cw0 - 14 - this.font.width(r), yy + 14, -7892824, false);
         }

         g.fill(this.cx0 + 12, yy + 30, this.cx0 + this.cw0 - 12, yy + 31, Theme.alpha(-14735552, 170));
         body.run(true, this.cx0 + 14, yy + 34, bw);
      }

      return hh + 10;
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      this.tip = null;
      Profiles.Prof p = Profiles.current;
      if (this.seenPlayer != Profiles.player) {
         this.seenPlayer = Profiles.player;
         this.loadedAt = System.currentTimeMillis();
         this.scrollY = this.scrollTo = 0.0;
      }

      // auch bei neuen Preisen: das Profil selbst lädt nicht mehr von allein neu
      if (this.seenProf != Profiles.version || this.seenView != this.view || this.seenData != Data.version) {
         this.seenProf = Profiles.version;
         this.seenData = Data.version;
         this.seenView = this.view;
         this.ownCount = p == null ? 0 : Accessories.owned(p).size();
         List<Accessories.Acc> miss = p == null ? List.of() : Accessories.missing(p);
         this.missRows = miss.size();
         this.missCount = (int)miss.stream().filter(a -> a.step() != null && a.step().kind() == net.skynet.accessory.AccCalc.Kind.NEW).count();
         this.plan = Accessories.plan(miss, 50);
         this.rebuild();
      }

      this.search.setVisible(this.view != 0);
      if (this.view != 0) {
         super.render(g, mx, my);
      } else {
         this.hits.clear();
         this.top = this.y + 18 + 6;
         boolean side = this.w >= 380 && p != null;
         this.cx0 = side ? this.x + 112 + 8 : this.x;
         this.cw0 = side ? this.w - 112 - 8 : this.w;
         if (p != null) {
            this.networth(p);
         }

         this.scrollY = this.scrollY + (this.scrollTo - this.scrollY) * 0.25;
         g.enableScissor(this.cx0, this.top, this.x + this.w, this.y + this.h);
         int cy = this.top - (int)this.scrollY;
         if (p == null) {
            Theme.card(g, this.cx0, cy, this.cw0, 60);
            g.centeredText(
               this.font,
               Profiles.loading
                  ? Profiles.status
                  : (
                     Profiles.status.isEmpty()
                        ? Fmt.tr("Kein Profil geladen – Namen eingeben und „Laden“ drücken.", "No profile loaded – enter a name and press \"Load\".")
                        : Profiles.status
                  ),
               this.cx0 + this.cw0 / 2,
               cy + 26,
               -7892824
            );
            this.contentH = 60;
         } else {
            int start = cy;
            cy = this.hero(g, p, cy, mx, my);
            cy = this.sections(g, p, ProfileStats.of(p), cy, mx, my);
            this.contentH = cy - start;
            int maxS0 = Math.max(0, this.contentH - (this.y + this.h - this.top));

            for (String[] n : this.nav()) {
               Integer sy = this.secY.get(n[0]);
               if (sy != null && sy.intValue() <= this.scrollY + 30.0) {
                  this.activeSec = n[0];
               }
            }

            if (maxS0 > 0 && this.scrollY >= maxS0 - 4) {
               this.activeSec = this.nav()[this.nav().length - 1][0];
            }
         }

         g.disableScissor();
         if (side) {
            this.sidebar(g, mx, my);
         }

         int maxS = Math.max(0, this.contentH - (this.y + this.h - this.top));
         this.scrollTo = Math.max(0.0, Math.min(this.scrollTo, maxS));
         if (maxS > 0) {
            int trackH = this.y + this.h - this.top;
            int th = Math.max(20, trackH * trackH / Math.max(1, this.contentH));
            int ty = this.top + (int)((trackH - th) * (this.scrollY / maxS));
            Theme.rrect(g, this.x + this.w + 3, ty, 3, th, 1, Theme.alpha(secCol(this.activeSec), 153));
         }
      }

      this.header(g, mx, my);
      if (this.tip != null) {
         this.s.tooltip(g, this.tip, mx, my);
      }
   }

   private static int levelColor(int lv) {
      int[] c = new int[]{-5592406, -1, -171, -11141291, -16733696, -11141121, -16733526, -11184641, -43521, -5635926, -22016, -43691, -5636096};
      return c[Math.max(0, Math.min(c.length - 1, lv / 40))];
   }

   private int hero(GuiGraphicsExtractor g, Profiles.Prof p, int cy, int mx, int my) {
      ProfileStats st = ProfileStats.of(p);
      int lv = (int)(st.sbXp / 100.0);
      int lc = levelColor(lv);
      double slayTot = 0.0;

      for (Profiles.Slayer s : p.slayers()) {
         slayTot += s.xp();
      }

      String[][] kpi = new String[][]{
         {Fmt.tr("Vermögen", "Networth"), Fmt.coins(this.anim(this.nwTotal)), "GOLD_BLOCK", Integer.toString(-11410)},
         {Fmt.tr("Skill-Ø", "Skill avg"), String.format(Locale.ROOT, "%.2f", this.anim(skillAvg(p, st))), "ENCHANTED_BOOK", Integer.toString(-10696449)},
         {"Catacombs", String.format(Locale.ROOT, "%.1f", this.anim(ProfileStats.cataLevel(st.cataXp))), "SKELETON_KEY", Integer.toString(-4944641)},
         {"Slayer XP", Fmt.coins(this.anim(slayTot)), "REVENANT_FLESH", Integer.toString(-303249)},
         {"Magical Power", Fmt.num(this.anim(p.magicalPower())), "HEGEMONY_ARTIFACT", Integer.toString(-5796870)},
         {"HOTM", Fmt.tr("Stufe ", "Tier ") + st.hotmLv, "DIVAN_DRILL", Integer.toString(-13315175)}
      };
      int ix = this.cx0 + 146;
      int iw = this.cx0 + this.cw0 - 12 - ix;
      int kcols = Math.max(2, Math.min(kpi.length, (iw + 6) / 98));
      int krows = (kpi.length + kcols - 1) / kcols;
      int kw = (iw - (kcols - 1) * 6) / kcols;
      int kh = 30;
      int hh = Math.max(150, 76 + krows * (kh + 6) + 30);
      if (this.vis(cy, hh)) {
         long now = System.currentTimeMillis();
         Theme.card(g, this.cx0, cy, this.cw0, hh);
         Theme.hgrad(g, this.cx0 + 6, cy + 1, this.cw0 - 12, 2, Theme.alpha(lc, 204), Theme.alpha(lc, 16));
         this.skinW = 118;
         this.skinH = hh - 16;
         this.skinX = this.cx0 + 12;
         this.skinY = cy + 8;
         Theme.rrect(g, this.skinX, this.skinY, this.skinW, this.skinH, 6, Theme.alpha(-16316145, 96), Theme.alpha(-16316145, 96));
         Theme.rrect(g, this.skinX, this.skinY + this.skinH - 34, this.skinW, 34, 6, Theme.alpha(lc, 0), Theme.alpha(lc, 34));
         Theme.ring(g, this.skinX, this.skinY, this.skinW, this.skinH, 6, Theme.alpha(-14735552, 204));
         boolean fresh = Profiles.currentFresh();
         String st0 = Profiles.refreshing ? Fmt.tr("aktualisiere…", "updating…") : Profiles.currentAge() + Fmt.tr(" · neu laden", " · reload");
         int sw = this.font.width(st0) + 26;
         int sx = this.cx0 + this.cw0 - 12 - sw;
         int sy0 = cy + 9;
         boolean shov = over(mx, my, sx, sy0, sw, 16);
         Theme.pill(g, sx, sy0, sw, 16, Theme.alpha(-16118246, shov ? 224 : 160), shov ? -13945515 : -14735552);
         float blink = Profiles.refreshing ? (float)(0.5 + 0.5 * Math.sin(now / 150.0)) : 1.0F;
         Theme.rrect(g, sx + 7, sy0 + 5, 6, 6, 3, Theme.alpha(fresh ? -13315175 : -18905, (int)(80.0F + 175.0F * blink)));
         g.text(this.font, st0, sx + 18, sy0 + 4, shov ? -1446409 : -7892824, false);
         this.hits.add(new Page.Hit(sx, sy0, sw, 16, () -> Profiles.refresh(true)));
         if (shov) {
            this.tip = List.of(
               Component.literal(Fmt.tr("§aKlick: jetzt neu laden", "§aClick: reload now")),
               Component.literal(Fmt.tr("§7Gilt 6 Stunden, danach lädt es beim Öffnen der Seite neu.", "§7Kept for 6 hours. After that it reloads when you open this page.")),
               Component.literal(Fmt.tr("§8Hypixel speichert Inventare erst nach ein paar Minuten.", "§8Hypixel saves inventories with a few minutes' delay."))
            );
         }

         float dt = this.lastFrame == 0L ? 0.0F : Math.min(0.1F, (float)(now - this.lastFrame) / 1000.0F);
         this.lastFrame = now;
         if (now - this.dragAt > 2500L) {
            this.yaw += dt * 0.55F;
         }

         int cxm = this.skinX + this.skinW / 2;
         int feet = this.skinY + this.skinH - 10;

         for (int k = 0; k < 5; k++) {
            Theme.rrect(g, cxm - 26 + k * 4, feet - 2 + k / 2, 52 - k * 8, 6 - k, 3, 637534208);
         }

         float scale = Math.min(this.skinH - 22, 150) / 34.0F;
         if (SkinView.ready(p.uuid())) {
            SkinView.draw(g, p.uuid(), cxm, feet, scale, this.yaw, this.pitch, (float)Math.sin(now / 380.0) * 0.3F);
         } else {
            g.centeredText(this.font, Fmt.tr("Lade Skin…", "Loading skin…"), cxm, this.skinY + this.skinH / 2 - 4, -10656384);
         }

         if (over(mx, my, this.skinX, this.skinY, this.skinW, this.skinH)) {
            g.text(this.font, "⟲", this.skinX + 4, this.skinY + 4, Theme.alpha(-1446409, 153), false);
         }

         String klasse = st.selectedClass.isEmpty() ? "" : title(st.selectedClass).toUpperCase(Locale.ROOT);
         String cap = Fmt.tr("SKYBLOCK-PROFIL", "SKYBLOCK PROFILE") + (klasse.isEmpty() ? "" : " · " + klasse);
         if (this.font.width(cap) + cap.length() > sx - 6 - ix) {
            // zu wenig Platz neben dem Knopf: nur die Klasse
            cap = this.font.width(klasse) + klasse.length() > sx - 6 - ix ? "" : klasse;
         }

         Theme.spaced(g, this.font, cap, ix, cy + 12, -7892824, 1);
         String badge = String.valueOf(lv);
         int bwid = this.font.width(badge) + 14;
         Theme.pill(g, ix, cy + 26, bwid, 20, Theme.alpha(lc, 48), Theme.alpha(lc, 204));
         g.text(this.font, badge, ix + 7, cy + 32, lc, true);
         Theme.big(g, this.font, Theme.fit(this.font, p.name(), (int)((iw - bwid - 8) / 2.2F)), ix + bwid + 8, cy + 26, 2.2F, -1446409);
         int pbw = Math.min(160, iw);
         this.bar(g, ix, cy + 52, pbw, st.sbXp % 100.0 / 100.0, lc);
         String meta = (int)(st.sbXp % 100.0)
            + "/100 XP  ·  "
            + Fmt.tr("seit ", "since ")
            + (st.firstJoin > 0L ? DateFormat.getDateInstance(2).format(new Date(st.firstJoin)) : "–")
            + "  ·  "
            + p.fairy()
            + " Fairy Souls";
         g.text(this.font, Theme.fit(this.font, meta, iw - pbw - 8), ix + pbw + 8, cy + 50, -7892824, false);

         for (int i = 0; i < kpi.length; i++) {
            int kx = ix + i % kcols * (kw + 6);
            int ky = cy + 66 + i / kcols * (kh + 6);
            int col = Integer.parseInt(kpi[i][3]);
            boolean hov = over(mx, my, kx, ky, kw, kh);
            Theme.box(g, kx, ky, kw, kh, Theme.alpha(-16118246, hov ? 208 : 144), hov ? Theme.alpha(col, 170) : -14735552);
            g.fill(kx + 1, ky + 4, kx + 3, ky + kh - 4, Theme.alpha(col, 204));
            this.pico(g, kpi[i][2], kx + 6, ky + 7, i * 0.8F, hov);
            g.text(this.font, Theme.fit(this.font, kpi[i][0], kw - 30), kx + 26, ky + 5, -7892824, false);
            g.text(this.font, Theme.fit(this.font, kpi[i][1], kw - 30), kx + 26, ky + 17, col, true);
            if (hov && i == 0) {
               this.tip = this.nwTip(p);
            }
         }

         int by2 = cy + 66 + krows * (kh + 6) + 2;
         boolean livePurse = Profiles.isMe(p) && Profiles.livePurse() >= 0.0;
         String money = "Purse " + (livePurse ? "§a● " : "") + "§6" + Fmt.coins(purse(p)) + "§7  ·  Bank §6" + (p.bank() > 0.0 ? Fmt.coins(p.bank()) : "–");
         g.text(this.font, "§7" + money, ix, by2 + 5, -1446409, false);
         long skins = p.items().stream().filter(Profiles.PItem::skin).count();
         if (skins > 0L && by2 + 18 <= cy + hh) {
            String lbl = Fmt.tr("Skins → Portfolio (", "Skins → portfolio (") + skins + ")";
            this.pill(g, this.cx0 + this.cw0 - 12 - this.font.width(lbl) - 16, by2, lbl, false, mx, my, this::skinsToPortfolio);
         }
      }

      return cy + hh + 10;
   }

   private List<Component> nwTip(Profiles.Prof p) {
      List<Component> t = new ArrayList<>();
      t.add(Component.literal(Fmt.tr("Geschätztes Vermögen", "Estimated networth")).withColor(-11410));

      for (ProfilePage.NW n : this.nw) {
         if (n.value() > 0.0) {
            t.add(Component.literal("§7" + n.label() + ": §6" + Fmt.coins(n.value())));
         }
      }

      t.add(Component.literal(Fmt.tr("§8Marktwert der Items (ohne Enchants/Sterne)", "§8Market value of items (without enchants/stars)")));
      return t;
   }

   private void networth(Profiles.Prof p) {
      if (this.seenNw != Profiles.version || this.seenNwData != Data.version) {
         this.seenNw = Profiles.version;
         this.seenNwData = Data.version;
         ProfileStats st = ProfileStats.of(p);
         Map<String, double[]> by = new LinkedHashMap<>();
         String[][] order = new String[][]{
            {"inv", Fmt.tr("Inventar", "Inventory"), "CHEST"},
            {"armor", Fmt.tr("Rüstung", "Armor"), "DIAMOND_CHESTPLATE"},
            {"equip", "Equipment", "GOLD_NUGGET"},
            {"wardrobe", "Wardrobe", "LEATHER_CHESTPLATE"},
            {"ec", "Ender Chest", "ENDER_CHEST"},
            {"bp", "Backpacks", "LARGE_BACKPACK"},
            {"acc", "Accessory Bag", "HEGEMONY_ARTIFACT"},
            {"pets", "Pets", "BONE"},
            {"vault", Fmt.tr("Tresor", "Vault"), "IRON_BLOCK"},
            {"misc", Fmt.tr("Taschen", "Bags"), "POTION"}
         };

         for (String[] o : order) {
            by.put(o[0], new double[1]);
         }

         for (Profiles.PItem it : p.items()) {
            double v = it.unit();
            if (v > 0.0) {
               String c = it.cont() == null ? "" : it.cont();
               String k = c.startsWith("ec") ? "ec" : (c.startsWith("bp") ? "bp" : (c.isEmpty() ? "pets" : (by.containsKey(c) ? c : "misc")));
               by.get(k)[0] += v * it.count();
            }
         }

         double sacks = 0.0;
         JsonObject sc = st.o("inventory", "sacks_counts");
         if (sc != null) {
            for (Entry<String, JsonElement> e : sc.entrySet()) {
               try {
                  double n = e.getValue().getAsDouble();
                  if (n > 0.0) {
                     double v = Data.value(e.getKey());
                     if (v > 0.0) {
                        sacks += v * n;
                     }
                  }
               } catch (Exception var14) {
               }
            }
         }

         double ess = 0.0;

         for (Entry<String, Double> e : st.essence.entrySet()) {
            double v = Data.value(ProfileStats.essenceId(e.getKey()));
            if (v > 0.0) {
               ess += v * e.getValue();
            }
         }

         this.nw.clear();
         this.nw.add(new ProfilePage.NW("Purse", "GOLD_INGOT", purse(p), -11410));
         this.nw.add(new ProfilePage.NW("Bank", "GOLD_BLOCK", p.bank(), -18905));
         int[] cols = new int[]{-10696449, -5796870, -4944641, -11556609, -3642369, -2061748, -37930, -37930, -7892824, -7892824};

         for (int i = 0; i < order.length; i++) {
            this.nw.add(new ProfilePage.NW(order[i][1], order[i][2], by.get(order[i][0])[0], cols[i]));
         }

         this.nw.add(new ProfilePage.NW("Sacks", "LARGE_ENCHANTED_AGRONOMY_SACK", sacks, -13315175));
         this.nw.add(new ProfilePage.NW(Fmt.tr("Essenz", "Essence"), "ESSENCE_WITHER", ess, -4855725));
         this.nw.removeIf(nx -> !(nx.value() > 0.0));
         this.nw.sort((a, b) -> Double.compare(b.value(), a.value()));
         this.nwTotal = 0.0;

         for (ProfilePage.NW n : this.nw) {
            this.nwTotal = this.nwTotal + n.value();
         }
      }
   }

   private int nwBars(GuiGraphicsExtractor g, boolean d, int bx, int by, int bw, int mx, int my) {
      if (this.nw.isEmpty()) {
         return this.line(g, d, bx, by, Fmt.tr("Keine Preisdaten – Preise werden noch geladen.", "No price data – prices are still loading."));
      }

      double max = this.nw.get(0).value();
      int rh = 20;
      int labW = Math.min(110, bw / 4);
      int valW = 120;

      for (int i = 0; i < this.nw.size(); i++) {
         ProfilePage.NW n = this.nw.get(i);
         int ry = by + i * rh;
         if (d && this.vis(ry, rh)) {
            boolean hov = over(mx, my, bx, ry, bw, rh - 2);
            if (hov) {
               Theme.rrect(g, bx - 4, ry - 1, bw + 8, rh, 4, Theme.alpha(-15393746, 192));
            }

            this.pico(g, n.icon(), bx, ry + 1, i * 0.4F, hov);
            g.text(this.font, Theme.fit(this.font, n.label(), labW - 22), bx + 22, ry + 5, -1446409, false);
            int barX = bx + labW;
            int barW = Math.max(20, bw - labW - valW - 8);
            Theme.rrect(g, barX, ry + 6, barW, 6, 3, Theme.alpha(-14735552, 204));
            int fw = (int)(barW * (n.value() / Math.max(1.0, max)) * this.grow());
            if (fw > 0) {
               Theme.rrect(g, barX, ry + 6, Math.max(4, fw), 6, 3, Theme.alpha(n.color(), 224), Theme.alpha(n.color(), 144));
            }

            String pct = String.format(Locale.ROOT, "%.1f%%", 100.0 * n.value() / Math.max(1.0, this.nwTotal));
            String val = Fmt.coins(n.value());
            g.text(this.font, val, bx + bw - 44 - this.font.width(val), ry + 5, -11410, true);
            g.text(this.font, pct, bx + bw - this.font.width(pct), ry + 5, -10656384, false);
         }
      }

      int hgt = this.nw.size() * rh;
      if (d && this.vis(by + hgt, 12)) {
         g.text(
            this.font,
            Theme.fit(
               this.font,
               Fmt.tr(
                  "Marktwert (Bazaar / Lowest BIN) ohne Enchants, Sterne & Upgrades – echte Werte liegen oft höher.",
                  "Market value (Bazaar / lowest BIN) without enchants, stars & upgrades – real values are often higher."
               ),
               bw
            ),
            bx,
            by + hgt + 2,
            -10656384,
            false
         );
      }

      return hgt + 12;
   }

   private void skinsToPortfolio() {
      Profiles.Prof p = Profiles.current;
      if (p != null) {
         int added = 0;
         int dup = 0;

         for (Profiles.PItem it : p.items()) {
            if (it.skin()) {
               if (Store.addUnique(it.id(), it.uuid().isEmpty() ? p.uuid() + ":" + it.where() : it.uuid())) {
                  added++;
               } else {
                  dup++;
               }
            }
         }

         Store.save();
         PfPrices.refresh(false);
         SkyNetClient.msg(
            "§a"
               + added
               + Fmt.tr(" Skin(s) ins Portfolio übernommen", " skin(s) added to your portfolio")
               + (dup > 0 ? " §7(" + dup + Fmt.tr(" schon drin", " already in it") + ")" : "")
         );
      }
   }

   private int sections(GuiGraphicsExtractor g, Profiles.Prof p, ProfileStats st, int cy, int mx, int my) {
      int idx = 0;
      double slayTot = 0.0;

      for (Profiles.Slayer s : p.slayers()) {
         slayTot += s.xp();
      }

      List<ProfilePage.T> ov = new ArrayList<>();
      ov.add(
         new ProfilePage.T(
            "SkyBlock-Level",
            String.format(Locale.ROOT, "%.2f", this.anim(st.sbXp / 100.0)),
            Fmt.num(st.sbXp) + " XP",
            "EXP_BOTTLE",
            levelColor((int)(st.sbXp / 100.0))
         )
      );
      if (p.magicalPower() > 0) {
         ov.add(new ProfilePage.T("Magical Power", Fmt.num(this.anim(p.magicalPower())), "Power: " + p.selectedPower(), "HEGEMONY_ARTIFACT", -5796870));
      }

      ov.add(
         new ProfilePage.T(
            "Accessories", String.valueOf(this.ownCount), this.missCount + Fmt.tr(" fehlen noch", " still missing"), "TALISMAN_ENRICHMENT_SWAPPER", -5796870
         )
      );
      ov.add(new ProfilePage.T("Fairy Souls", String.valueOf((int)this.anim(p.fairy())), "", "FAIRY_SOUL", -37930));
      ov.add(
         new ProfilePage.T(
            Fmt.tr("Minion-Stufen", "Minion tiers"),
            String.valueOf(st.minions),
            Fmt.tr("einzigartig gecraftet", "unique crafted"),
            "COBBLESTONE_GENERATOR_1",
            -1446409
         )
      );
      ov.add(new ProfilePage.T("Collections", String.valueOf(st.collections), Fmt.tr("freigeschaltet", "unlocked"), "PAINTING", -11410));
      ov.add(
         new ProfilePage.T(
            "Pets", String.valueOf(st.pets.size()), !st.pets.isEmpty() && st.pets.get(0).active() ? "★ " + title(st.pets.get(0).type()) : "", "BONE", -37930
         )
      );
      if (st.kills > 0.0) {
         ov.add(
            new ProfilePage.T(
               "Kills",
               Fmt.coins(this.anim(st.kills)),
               Fmt.num(st.deaths) + Fmt.tr(" Tode", " deaths") + (st.deaths > 0.0 ? String.format(Locale.ROOT, " · K/D %.1f", st.kills / st.deaths) : ""),
               "IRON_SWORD",
               -1446409
            )
         );
      }

      if (st.highestCrit > 0.0) {
         ov.add(new ProfilePage.T(Fmt.tr("Höchster Krit", "Highest crit"), Fmt.coins(st.highestCrit), Fmt.tr("Schaden", "damage"), "DIAMOND_SWORD", -303249));
      }

      double best = st.n("bestiary", "milestone", "last_claimed_milestone");
      if (best > 0.0) {
         ov.add(new ProfilePage.T("Bestiary", Fmt.num(best), Fmt.tr("Meilenstein", "milestone"), "MONSTER_EGG", -13315175));
      }

      String firstJ = st.firstJoin > 0L ? DateFormat.getDateInstance(2).format(new Date(st.firstJoin)) : "–";
      long days = st.firstJoin > 0L ? (System.currentTimeMillis() - st.firstJoin) / 86400000L : 0L;
      cy += this.section(
         g,
         "ov",
         "EXP_BOTTLE",
         Fmt.tr("Übersicht", "Overview"),
         Fmt.tr("Erster Beitritt ", "First joined ") + firstJ + (days > 0L ? " · " + Fmt.num(days) + Fmt.tr(" Tage", " days") : ""),
         cy,
         idx++,
         (d, bx, by, bw) -> this.tiles(g, d, bx, by, bw, ov, mx, my)
      );
      cy += this.section(
         g,
         "nw",
         "GOLD_BLOCK",
         Fmt.tr("Vermögen", "Networth"),
         "≈ " + Fmt.coins(this.nwTotal) + Fmt.tr(" gesamt", " total"),
         cy,
         idx++,
         (d, bx, by, bw) -> this.nwBars(g, d, bx, by, bw, mx, my)
      );
      List<ProfilePage.SK> sk = new ArrayList<>();
      int farmCap = 50 + Math.min(10, (int)st.n("jacobs_contest", "perks", "farming_level_cap"));
      int tameCap = 50 + Math.min(10, st.count("pets_data", "pet_care", "pet_types_sacrificed"));

      for (Profiles.SkillLv s : p.skills()) {
         Data.Skill d0 = Data.skills.get(s.key());
         int cap = s.key().equals("FARMING") ? Math.min(s.max(), farmCap) : (s.key().equals("TAMING") ? Math.min(s.max(), tameCap) : s.max());
         double lv = d0 == null ? s.level() + s.progress() : Profiles.level(s.xp(), d0.cum(), cap);
         sk.add(
            new ProfilePage.SK(
               s.name(), lv, cap, Fmt.coins(s.xp()) + " XP" + (cap < s.max() ? " · Cap " + cap : ""), SK_ICON.getOrDefault(s.key(), "BOOK"), false
            )
         );
      }

      cy += this.section(
         g,
         "sk",
         "STONE_SWORD",
         "Skills",
         Fmt.tr("Ø ", "avg ") + String.format(Locale.ROOT, "%.2f", skillAvg(p, st)),
         cy,
         idx++,
         (d, bx, by, bw) -> this.skills(g, d, bx, by, bw, sk, mx, my)
      );
      List<Profiles.PItem> armor = new ArrayList<>();
      List<Profiles.PItem> equip = new ArrayList<>();
      List<Profiles.PItem> hotbar = new ArrayList<>();
      List<Profiles.PItem> accs = new ArrayList<>();

      for (Profiles.PItem it : p.items()) {
         if ("armor".equals(it.cont())) {
            armor.add(it);
         } else if ("equip".equals(it.cont())) {
            equip.add(it);
         } else if ("inv".equals(it.cont()) && it.slot() < 9) {
            hotbar.add(it);
         } else if ("acc".equals(it.cont())) {
            accs.add(it);
         }
      }

      armor.sort((a, b) -> Integer.compare(b.slot(), a.slot()));
      hotbar.sort((a, b) -> Integer.compare(a.slot(), b.slot()));
      boolean hasInv = !armor.isEmpty() || !equip.isEmpty() || !hotbar.isEmpty() || !accs.isEmpty();
      cy += this.section(
         g,
         "eq",
         "DIAMOND_CHESTPLATE",
         Fmt.tr("Ausrüstung", "Gear"),
         hasInv ? Fmt.tr("Fahr über ein Item für Details", "Hover an item for details") : "",
         cy,
         idx++,
         (d, bx, by, bw) -> {
            if (!hasInv) {
               return this.line(g, d, bx, by, Fmt.tr("Die Inventar-API dieses Spielers ist ausgeschaltet.", "This player's inventory API is off."));
            }

            int half = (bw - 10) / 2;
            int ly = by;
            this.eyebrow(g, d, bx, ly, Fmt.tr("Rüstung", "Armor"));
            this.eyebrow(g, d, bx + half + 10, ly, "Equipment");
            int a = this.itemList(g, d, bx, ly + 14, half, armor, mx, my);
            int ex = this.itemList(g, d, bx + half + 10, ly + 14, half, equip, mx, my);
            ly += 14 + Math.max(a, ex) + 10;
            if (!hotbar.isEmpty()) {
               ly += this.eyebrow(g, d, bx, ly, "Hotbar");
               ly += this.slots(g, d, bx, ly, bw, hotbar, mx, my) + 10;
            }

            if (!accs.isEmpty()) {
               ly += this.eyebrow(g, d, bx, ly, Fmt.tr("Accessoires · ", "Accessories · ") + accs.size() + " · " + p.magicalPower() + " Magical Power");
               ly += this.slots(g, d, bx, ly, bw, accs, mx, my);
            }

            return ly - by;
         }
      );
      List<ProfilePage.SK> dg = new ArrayList<>();
      dg.add(new ProfilePage.SK("Catacombs", ProfileStats.cataLevel(st.cataXp), 50, Fmt.coins(st.cataXp) + " XP", "SKELETON_KEY", false));
      String[] cls = ProfileStats.classes();
      double clsSum = 0.0;

      for (int i = 0; i < cls.length; i++) {
         double lv = ProfileStats.cataLevel(st.classLv.getOrDefault(cls[i], 0.0));
         clsSum += Math.floor(lv);
         boolean sel = cls[i].equalsIgnoreCase(st.selectedClass);
         dg.add(
            new ProfilePage.SK(
               title(cls[i]), lv, 50, sel ? Fmt.tr("★ ausgewählt", "★ selected") : Fmt.coins(st.classLv.getOrDefault(cls[i], 0.0)) + " XP", CLS_ICON[i], sel
            )
         );
      }

      double classAvg = clsSum / 5.0;
      List<String[]> fl = new ArrayList<>();
      List<String[]> ml = new ArrayList<>();
      double runs = 0.0;

      for (int f = 0; f < 8; f++) {
         runs += st.floorComp[f] + st.masterComp[f];
         if (st.floorComp[f] > 0.0 || st.floorFast[f] > 0.0) {
            fl.add(
               new String[]{
                  "F" + f,
                  Fmt.num(st.floorComp[f]) + "×",
                  "S+ " + mmss(st.floorFast[f]),
                  "S " + mmss(st.n("dungeons", "dungeon_types", "catacombs", "fastest_time_s", String.valueOf(f)))
               }
            );
         }

         if (f > 0 && (st.masterComp[f] > 0.0 || st.masterFast[f] > 0.0)) {
            ml.add(
               new String[]{
                  "M" + f,
                  Fmt.num(st.masterComp[f]) + "×",
                  "S+ " + mmss(st.masterFast[f]),
                  "S " + mmss(st.n("dungeons", "dungeon_types", "master_catacombs", "fastest_time_s", String.valueOf(f)))
               }
            );
         }
      }

      String dRight = (st.selectedClass.isEmpty() ? "" : Fmt.tr("Klasse: ", "Class: ") + title(st.selectedClass) + " · ")
         + (st.secrets > 0.0 ? Fmt.num(st.secrets) + " Secrets · " : "")
         + Fmt.num(runs)
         + " Runs";
      double runsAll = runs;
      double watcher = st.n("dungeons", "dungeon_types", "catacombs", "watcher_kills");
      cy += this.section(
         g,
         "dg",
         "SKELETON_KEY",
         "Dungeons",
         dRight,
         cy,
         idx++,
         (d, bx, by, bw) -> {
            int ly = by + this.skills(g, d, bx, by, bw, dg, mx, my) + 8;
            ly += this.line(
                  g,
                  d,
                  bx,
                  ly,
                  Fmt.tr("Klassen-Ø ", "Class avg ")
                     + String.format(Locale.ROOT, "%.1f", classAvg)
                     + " · "
                     + Fmt.num(watcher)
                     + " Watcher Kills"
                     + (
                        runsAll > 0.0 && st.secrets > 0.0
                           ? String.format(Locale.ROOT, Fmt.tr(" · %.1f Secrets/Run", " · %.1f secrets/run"), st.secrets / runsAll)
                           : ""
                     )
               )
               + 2;
            ly += this.eyebrow(g, d, bx, ly, "Catacombs");
            ly += fl.isEmpty() ? this.line(g, d, bx, ly, Fmt.tr("Noch keine Floors", "No floors yet")) : this.floors(g, d, bx, ly, bw, fl, mx, my) + 8;
            if (!ml.isEmpty()) {
               ly += this.eyebrow(g, d, bx, ly, "Master Mode");
               ly += this.floors(g, d, bx, ly, bw, ml, mx, my);
            }

            return ly - by;
         }
      );
      List<ProfilePage.SK> sl = new ArrayList<>();

      for (int k = 0; k < p.slayers().size(); k++) {
         Profiles.Slayer s = p.slayers().get(k);
         long[] t = SLAYER_LV[Math.min(k, SLAYER_LV.length - 1)];
         double lv = s.level();
         if (s.level() < t.length) {
            double prev = s.level() == 0 ? 0.0 : t[s.level() - 1];
            lv += (s.xp() - prev) / Math.max(1.0, t[s.level()] - prev);
         }

         double[] kl = k < st.slayerKills.size() ? st.slayerKills.get(k) : new double[5];
         StringBuilder ks = new StringBuilder();

         for (int i = 0; i < 5; i++) {
            if (kl[i] > 0.0) {
               ks.append(" · ").append("T").append(i + 1).append(" ").append(Fmt.coins(kl[i]));
            }
         }

         String xpS = Fmt.coins(s.xp()) + (s.level() < t.length ? "/" + Fmt.coins(t[s.level()]) : "") + " XP";
         sl.add(
            new ProfilePage.SK(
               s.name(), lv, t.length, s.xp() <= 0.0 ? Fmt.tr("Noch keine Kills", "No kills yet") : xpS + ks, SL_ICON[Math.min(k, SL_ICON.length - 1)], false
            )
         );
      }

      cy += this.section(
         g,
         "sl",
         "REVENANT_FLESH",
         "Slayer",
         Fmt.num(slayTot) + Fmt.tr(" XP gesamt", " XP total"),
         cy,
         idx++,
         (d, bx, by, bw) -> this.skills(g, d, bx, by, bw, sl, mx, my)
      );
      String earned = Fmt.tr("gesamt verdient", "total earned");
      List<ProfilePage.T> mi = new ArrayList<>();
      mi.add(new ProfilePage.T("Heart of the Mountain", Fmt.tr("Stufe ", "Tier ") + st.hotmLv, Fmt.coins(st.hotmXp) + " XP", "DIVAN_DRILL", -13315175));
      double hotf = st.n("skill_tree", "experience", "foraging");
      if (hotf > 0.0) {
         mi.add(new ProfilePage.T("Heart of the Forest", Fmt.coins(hotf) + " XP", "", "FIG_LOG", -13315175));
      }

      mi.add(
         new ProfilePage.T(Fmt.tr("Mithril-Pulver", "Mithril powder"), Fmt.coins(this.anim(st.powder[0] + st.powderSpent[0])), earned, "MITHRIL_ORE", -11141291)
      );
      mi.add(
         new ProfilePage.T(
            Fmt.tr("Gemstone-Pulver", "Gemstone powder"), Fmt.coins(this.anim(st.powder[1] + st.powderSpent[1])), earned, "ROUGH_RUBY_GEM", -43521
         )
      );
      mi.add(
         new ProfilePage.T(Fmt.tr("Glacite-Pulver", "Glacite powder"), Fmt.coins(this.anim(st.powder[2] + st.powderSpent[2])), earned, "GLACITE", -11141121)
      );
      int fossils = st.count("glacite_player_data", "fossils_donated");
      if (fossils > 0) {
         mi.add(new ProfilePage.T(Fmt.tr("Fossilien gespendet", "Fossils donated"), String.valueOf(fossils), "", "CLAW_FOSSIL", -1446409));
      }

      double shafts = st.n("glacite_player_data", "mineshafts_entered");
      if (shafts > 0.0) {
         mi.add(new ProfilePage.T("Mineshafts", Fmt.num(shafts), Fmt.tr("betreten", "entered"), "GLACITE_JEWEL", -10696449));
      }

      List<ProfilePage.CH> crys = new ArrayList<>();
      JsonObject cr = st.o("mining_core", "crystals");
      if (cr != null) {
         for (Entry<String, JsonElement> e : cr.entrySet()) {
            if (e.getValue().isJsonObject()) {
               JsonObject c = e.getValue().getAsJsonObject();
               int found = c.has("total_found") ? c.get("total_found").getAsInt() : 0;
               String k = e.getKey().toUpperCase(Locale.ROOT);
               crys.add(new ProfilePage.CH(k, title(k.replace("_CRYSTAL", "")), String.valueOf(found), found == 0));
            }
         }
      }

      if (cr != null) {
         int nuc = Integer.MAX_VALUE;

         for (String k : new String[]{"jade_crystal", "amber_crystal", "amethyst_crystal", "sapphire_crystal", "topaz_crystal"}) {
            JsonObject c = cr.has(k) && cr.get(k).isJsonObject() ? cr.getAsJsonObject(k) : null;
            nuc = Math.min(nuc, c != null && c.has("total_placed") ? c.get("total_placed").getAsInt() : 0);
         }

         if (nuc > 0 && nuc != Integer.MAX_VALUE) {
            mi.add(new ProfilePage.T("Nucleus Runs", Fmt.num(nuc), Fmt.tr("alle 5 Kristalle platziert", "all 5 crystals placed"), "DIVAN_FRAGMENT", -5796870));
         }
      }

      cy += this.section(
         g,
         "mi",
         "STONE_PICKAXE",
         "Mining",
         Fmt.tr("Tokens: ", "Tokens: ")
            + (int)st.tokensSpent
            + Fmt.tr(" ausgegeben", " spent")
            + (st.tokens > 0.0 ? " · " + (int)st.tokens + Fmt.tr(" frei", " free") : "")
            + (st.ability.isEmpty() ? "" : " · " + title(st.ability)),
         cy,
         idx++,
         (d, bx, by, bw) -> {
            int ly = by + this.tiles(g, d, bx, by, bw, mi, mx, my) + 10;
            if (!crys.isEmpty()) {
               ly += this.eyebrow(g, d, bx, ly, Fmt.tr("Kristalle", "Crystals"));
               ly += this.chips(g, d, bx, ly, bw, crys, mx, my) + 10;
            }

            ly += this.eyebrow(
               g,
               d,
               bx,
               ly,
               Fmt.tr("Heart of the Mountain – Baum", "Heart of the Mountain – tree")
                  + (st.trees.size() > 1 ? Fmt.tr(" · aktiv: Loadout ", " · active: loadout ") + loadoutNo(st.activeTree) : "")
            );
            List<String> used = st.usedTrees();
            if (used.size() > 1) {
               String[] opts = new String[used.size()];
               int sel = 0;

               for (int i = 0; i < used.size(); i++) {
                  opts[i] = "Loadout " + loadoutNo(used.get(i)) + (used.get(i).equals(st.activeTree) ? " ★" : "");
                  if (used.get(i).equals(st.shownTree)) {
                     sel = i;
                  }
               }

               if (d && this.vis(ly, 18)) {
                  this.seg(g, bx, ly, opts, sel, mx, my, ix -> st.selectTree(used.get(ix)));
               }

               ly += 24;
            }

            if (st.nodes.isEmpty()) {
               ly += this.line(
                  g, d, bx, ly, Fmt.tr("Keine HOTM-Daten (Mining-API aus oder nie freigeschaltet).", "No HOTM data (mining API off or never unlocked).")
               );
            } else {
               ly += this.hotmTree(g, d, st, bx, ly, bw, mx, my);
            }

            return ly - by;
         }
      );
      int sacr = st.count("pets_data", "pet_care", "pet_types_sacrificed");
      cy += this.section(
         g,
         "pe",
         "BONE",
         "Pets",
         st.pets.size() + " Pets" + (sacr > 0 ? Fmt.tr(" · " + sacr + "/10 an George abgegeben", " · " + sacr + "/10 given to George") : ""),
         cy,
         idx++,
         (d, bx, by, bw) -> this.pets(g, d, st, bx, by, bw, mx, my)
      );
      List<ProfilePage.T> ci = new ArrayList<>();
      ci.add(new ProfilePage.T(Fmt.tr("Mage-Ruf", "Mage reputation"), Fmt.num(st.mageRep), "", "MAGMA_CREAM", -5796870));
      ci.add(new ProfilePage.T(Fmt.tr("Barbaren-Ruf", "Barbarian reputation"), Fmt.num(st.barbRep), "", "BLAZE_ROD", -303249));
      double dojo = 0.0;
      JsonObject dj = st.o("nether_island_player_data", "dojo");
      if (dj != null) {
         for (Entry<String, JsonElement> e : dj.entrySet()) {
            if (e.getKey().startsWith("dojo_points_")) {
               try {
                  dojo += e.getValue().getAsDouble();
               } catch (Exception var81) {
               }
            }
         }
      }

      if (dojo > 0.0) {
         ci.add(new ProfilePage.T(Fmt.tr("Dojo-Punkte", "Dojo points"), Fmt.num(dojo), Fmt.tr("alle Prüfungen", "all tests"), "IRON_SWORD", -18905));
      }

      String[][] kt = new String[][]{{"none", "Basic"}, {"hot", "Hot"}, {"burning", "Burning"}, {"fiery", "Fiery"}, {"infernal", "Infernal"}};
      List<String[]> kd = new ArrayList<>();

      for (String[] k : kt) {
         double w0 = st.n("nether_island_player_data", "kuudra_completed_tiers", "highest_wave_" + k[0]);
         kd.add(
            new String[]{
               k[1],
               Fmt.num(st.n("nether_island_player_data", "kuudra_completed_tiers", k[0])) + "×",
               Fmt.tr("beste Welle ", "best wave ") + (w0 > 0.0 ? Fmt.num(w0) : "–"),
               ""
            }
         );
      }

      cy += this.section(
         g,
         "ci",
         "BLAZE_POWDER",
         "Crimson Isle",
         st.faction.isEmpty() ? "" : Fmt.tr("Fraktion: ", "Faction: ") + title(st.faction),
         cy,
         idx++,
         (d, bx, by, bw) -> {
            int ly = by + this.tiles(g, d, bx, by, bw, ci, mx, my) + 10;
            ly += this.eyebrow(g, d, bx, ly, "Kuudra");
            ly += this.floors(g, d, bx, ly, bw, kd, mx, my);
            return ly - by;
         }
      );
      List<ProfilePage.T> fa = new ArrayList<>();
      fa.add(
         new ProfilePage.T(
            "Level Cap", "+" + (int)st.n("jacobs_contest", "perks", "farming_level_cap") + "/10", Fmt.tr("Anita-Upgrades", "Anita upgrades"), "WHEAT", -18905
         )
      );
      fa.add(
         new ProfilePage.T(
            "Double Drops", (int)st.n("jacobs_contest", "perks", "double_drops") + "/15", Fmt.tr("Anita-Upgrades", "Anita upgrades"), "ENCHANTED_WHEAT", -18905
         )
      );
      fa.add(
         new ProfilePage.T(
            Fmt.tr("Medaillen", "Medals"),
            st.medalGold + "G " + st.medalSilver + "S " + st.medalBronze + "B",
            Fmt.tr("im Inventar", "in inventory"),
            "GOLD_INGOT",
            -11410
         )
      );
      double copper = st.n("garden_player_data", "copper");
      if (copper > 0.0) {
         fa.add(new ProfilePage.T("Copper", Fmt.num(copper), "Garden", "COPPER", -2061748));
      }

      int gh = st.count("garden_player_data", "analyzed_greenhouse_crops");
      if (gh > 0) {
         fa.add(new ProfilePage.T(Fmt.tr("Gewächshaus", "Greenhouse"), String.valueOf(gh), Fmt.tr("Pflanzen analysiert", "crops analysed"), "SEEDS", -13315175));
      }

      List<ProfilePage.CH> br = new ArrayList<>();

      for (String b : new String[]{"diamond", "platinum", "gold", "silver", "bronze"}) {
         int n = st.count("jacobs_contest", "unique_brackets", b);
         if (n > 0) {
            br.add(new ProfilePage.CH("GOLD_INGOT", title(b), n + " Crops", false));
         }
      }

      cy += this.section(g, "fa", "WHEAT", "Farming & Garden", "", cy, idx++, (d, bx, by, bw) -> {
         int ly = by + this.tiles(g, d, bx, by, bw, fa, mx, my);
         if (!br.isEmpty()) {
            ly += 10;
            ly += this.eyebrow(g, d, bx, ly, Fmt.tr("Beste Platzierung pro Crop", "Best bracket per crop"));
            ly += this.chips(g, d, bx, ly, bw, br, mx, my);
         }

         return ly - by;
      });
      List<ProfilePage.T> fi = new ArrayList<>();
      String[] tfr = new String[]{"Bronze", Fmt.tr("Silber", "Silver"), "Gold", Fmt.tr("Diamant", "Diamond")};
      int rank = 0;
      JsonObject tf = st.o("trophy_fish");
      if (tf != null && tf.has("rewards") && tf.get("rewards").isJsonArray()) {
         for (JsonElement e : tf.getAsJsonArray("rewards")) {
            try {
               rank = Math.max(rank, e.getAsInt());
            } catch (Exception var80) {
            }
         }
      }

      fi.add(
         new ProfilePage.T(
            "Trophy Fish",
            Fmt.num(st.n("trophy_fish", "total_caught")),
            rank > 0 ? "Trophy Hunter: " + tfr[Math.min(3, rank - 1)] : "",
            "FISHING_ROD",
            -10696449
         )
      );
      double fished = st.n("player_stats", "items_fished", "total");
      if (fished > 0.0) {
         fi.add(new ProfilePage.T(Fmt.tr("Items geangelt", "Items fished"), Fmt.num(fished), "", "RAW_FISH", -1446409));
      }

      double sea = st.n("player_stats", "sea_creature_kills");
      if (sea <= 0.0) {
         sea = st.n("player_stats", "sea_creature_kills", "total");
      }

      if (sea > 0.0) {
         fi.add(new ProfilePage.T(Fmt.tr("Seekreaturen", "Sea creatures"), Fmt.num(sea), Fmt.tr("getötet", "killed"), "PRISMARINE_SHARD", -10696449));
      }

      double tr0 = st.n("player_data", "fishing_treasure_caught");
      if (tr0 > 0.0) {
         fi.add(new ProfilePage.T(Fmt.tr("Schätze", "Treasures"), Fmt.num(tr0), Fmt.tr("geangelt", "fished"), "CHEST", -18905));
      }

      cy += this.section(g, "fi", "FISHING_ROD", "Fishing", "", cy, idx++, (d, bx, by, bw) -> this.tiles(g, d, bx, by, bw, fi, mx, my));
      List<ProfilePage.T> ri = List.of(
         new ProfilePage.T("Motes", Fmt.coins(st.n("currencies", "motes_purse")), "", "MOTES", -5796870),
         new ProfilePage.T("Enigma Souls", String.valueOf(st.count("rift", "enigma", "found_souls")), Fmt.tr("gefunden", "found"), "ENIGMA_SOUL", -5796870),
         new ProfilePage.T("Timecharms", st.count("rift", "gallery", "secured_trophies") + "/8", Fmt.tr("gesichert", "secured"), "RIFT_PRISM", -3642369),
         new ProfilePage.T("McGrubber Burger", (int)st.n("rift", "castle", "grubber_stacks") + "/5", Fmt.tr("gegessen", "eaten"), "MCGRUBBER_BURGER", -18905)
      );
      cy += this.section(g, "ri", "RIFT_PRISM", "Rift", "", cy, idx++, (d, bx, by, bw) -> this.tiles(g, d, bx, by, bw, ri, mx, my));
      List<ProfilePage.CH> co = new ArrayList<>();
      JsonObject col = st.o("collection");
      if (col != null) {
         List<Entry<String, JsonElement>> es = new ArrayList<>(col.entrySet());
         es.sort((a, b) -> Double.compare(b.getValue().getAsDouble(), a.getValue().getAsDouble()));

         for (int i = 0; i < Math.min(36, es.size()); i++) {
            String k = es.get(i).getKey();
            String nm = COLL_NAME.getOrDefault(k, k.contains(":") ? title(k.replaceAll(":\\d+$", "")) : Data.name(k));
            co.add(new ProfilePage.CH(COLL_ICON.getOrDefault(k, k.replaceAll(":.*", "")), nm, Fmt.coins(es.get(i).getValue().getAsDouble()), false));
         }
      }

      int colN = col == null ? 0 : col.size();
      cy += this.section(g, "co", "PAINTING", "Collections", colN + " Collections", cy, idx++, (d, bx, by, bw) -> {
         int ly = by + this.chips(g, d, bx, by, bw, co, mx, my);
         if (colN > 36) {
            ly += 6 + this.line(g, d, bx, ly + 6, "+ " + (colN - 36) + Fmt.tr(" weitere", " more"));
         }

         return ly - by;
      });
      List<ProfilePage.T> es = new ArrayList<>();
      List<Entry<String, Double>> ess = new ArrayList<>(st.essence.entrySet());
      ess.removeIf(ex -> (Double)ex.getValue() <= 0.0);
      ess.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

      for (Entry<String, Double> e : ess) {
         es.add(new ProfilePage.T(title(e.getKey()), Fmt.coins(this.anim(e.getValue())), "", ProfileStats.essenceId(e.getKey()), -1446409));
      }

      List<ProfilePage.T> au = new ArrayList<>();
      if (st.n("player_stats", "auctions", "created") > 0.0 || st.n("player_stats", "auctions", "won") > 0.0) {
         au.add(
            new ProfilePage.T(
               Fmt.tr("Erstellt", "Created"),
               Fmt.num(st.n("player_stats", "auctions", "created")),
               Fmt.num(st.n("player_stats", "auctions", "completed")) + Fmt.tr(" verkauft", " sold"),
               "GOLD_NUGGET",
               -1446409
            )
         );
         au.add(
            new ProfilePage.T(
               Fmt.tr("Gewonnen", "Won"),
               Fmt.num(st.n("player_stats", "auctions", "won")),
               Fmt.num(st.n("player_stats", "auctions", "bids")) + Fmt.tr(" Gebote", " bids"),
               "GOLD_INGOT",
               -1446409
            )
         );
         au.add(new ProfilePage.T(Fmt.tr("Ausgegeben", "Spent"), Fmt.coins(st.n("player_stats", "auctions", "gold_spent")), "Coins", "GOLD_BLOCK", -303249));
         au.add(
            new ProfilePage.T(Fmt.tr("Eingenommen", "Earned"), Fmt.coins(st.n("player_stats", "auctions", "gold_earned")), "Coins", "ENCHANTED_GOLD", -13315175)
         );
         double hb = st.n("player_stats", "auctions", "highest_bid");
         if (hb > 0.0) {
            au.add(new ProfilePage.T(Fmt.tr("Höchstes Gebot", "Highest bid"), Fmt.coins(hb), "", "DIAMOND", -10696449));
         }
      }

      return cy + this.section(g, "mo", "ENDER_CHEST", Fmt.tr("Weiteres", "More"), "", cy, idx++, (d, bx, by, bw) -> {
         int ly = by;
         if (!es.isEmpty()) {
            ly += this.eyebrow(g, d, bx, ly, Fmt.tr("Essenz", "Essence"));
            ly += this.tiles(g, d, bx, ly, bw, es, mx, my) + 12;
         }

         if (!au.isEmpty()) {
            ly += this.eyebrow(g, d, bx, ly, Fmt.tr("Auktionshaus", "Auction house"));
            ly += this.tiles(g, d, bx, ly, bw, au, mx, my);
         }

         if (ly == by) {
            ly += this.line(g, d, bx, ly, "–");
         }

         return ly - by;
      });
   }

   private int itemList(GuiGraphicsExtractor g, boolean d, int lx, int ly, int lw, List<Profiles.PItem> its, int mx, int my) {
      if (its.isEmpty()) {
         return this.line(g, d, lx, ly, "–");
      }

      for (int i = 0; i < its.size(); i++) {
         Profiles.PItem it = its.get(i);
         int yy = ly + i * 22;
         if (d && this.vis(yy, 20)) {
            boolean hov = over(mx, my, lx, yy, lw, 20);
            Theme.box(g, lx, yy, lw, 20, hov ? -15393746 : Theme.alpha(-16118246, 128), hov ? -13945515 : -14735552);
            this.pico(g, it.id(), lx + 3, yy + 2, i, hov);
            g.text(this.font, Theme.fit(this.font, it.name(), lw - 28), lx + 22, yy + 6, Theme.rarity(Data.tier(it.id())), false);
            if (hov) {
               this.tip = this.itemTip(it);
            }
         }
      }

      return its.size() * 22 - 2;
   }

   private int slots(GuiGraphicsExtractor g, boolean d, int sx, int sy, int sw, List<Profiles.PItem> its, int mx, int my) {
      int cell = 22;
      int cols = Math.max(1, sw / cell);
      int rows = (its.size() + cols - 1) / cols;
      if (d) {
         for (int i = 0; i < its.size(); i++) {
            Profiles.PItem it = its.get(i);
            int cx = sx + i % cols * cell;
            int cy = sy + i / cols * cell;
            if (this.vis(cy, 20)) {
               boolean hov = over(mx, my, cx, cy, 20, 20);
               Theme.box(g, cx, cy, 20, 20, Theme.alpha(-16118246, 160), hov ? -18905 : Theme.alpha(Theme.rarity(Data.tier(it.id())), 102));
               this.pico(g, it.id(), cx + 2, cy + 2, i * 0.3F, hov);
               if (hov) {
                  this.tip = this.itemTip(it);
               }
            }
         }
      }

      return rows * cell - 2;
   }

   private List<Component> itemTip(Profiles.PItem it) {
      double v = it.unit();
      List<Component> t = new ArrayList<>();
      t.add(Component.literal(it.name()).withColor(Theme.rarity(Data.tier(it.id()))));
      t.add(Component.literal("§8" + it.id()));
      if (v > 0.0) {
         t.add(Component.literal(Fmt.tr("§7Wert: §6", "§7Value: §6") + Fmt.coins(v * it.count())));
      }

      t.add(Component.literal("§7" + it.where()));
      return t;
   }

   private int pets(GuiGraphicsExtractor g, boolean d, ProfileStats st, int px, int py, int pw, int mx, int my) {
      if (st.pets.isEmpty()) {
         return this.line(g, d, px, py, Fmt.tr("Keine Pets.", "No pets."));
      }

      int n = Math.min(48, st.pets.size());
      int cols = Math.max(1, (pw + 6) / 196);
      int cw = (pw - (cols - 1) * 6) / cols;
      int ch = 32;
      int rows = (n + cols - 1) / cols;
      long now = System.currentTimeMillis();
      if (d) {
         for (int i = 0; i < n; i++) {
            ProfileStats.Pet pt = st.pets.get(i);
            int cx = px + i % cols * (cw + 6);
            int cy = py + i / cols * (ch + 6);
            if (this.vis(cy, ch)) {
               int col = Theme.rarity(pt.tier());
               boolean hov = over(mx, my, cx, cy, cw, ch);
               if (pt.active()) {
                  Theme.rrect(g, cx - 2, cy - 2, cw + 4, ch + 4, 6, Theme.alpha(col, (int)(37.0 + 64.0 * (0.5 + 0.5 * Math.sin(now / 300.0)))));
               }

               Theme.box(g, cx, cy, cw, ch, hov ? -15393746 : Theme.alpha(-16118246, 144), Theme.alpha(col, pt.active() ? 255 : 85));
               String icon = pt.skin().isEmpty() ? "PET_" + pt.type() : "PET_SKIN_" + pt.skin();
               this.pico(g, icon, cx + 6, cy + 8, i * 0.5F, hov);
               int lv = ProfileStats.petLevel(pt.exp(), pt.tier(), pt.type());
               g.text(
                  this.font, Theme.fit(this.font, "§7[Lvl " + lv + "] " + title(pt.type()) + (pt.active() ? " ★" : ""), cw - 30), cx + 26, cy + 6, col, false
               );
               String sub = title(pt.tier())
                  + " · "
                  + Fmt.coins(pt.exp())
                  + " XP"
                  + (pt.held().isEmpty() ? "" : " · " + title(pt.held().replaceFirst("^PET_ITEM_", "")))
                  + (pt.skin().isEmpty() ? "" : " · Skin");
               g.text(this.font, Theme.fit(this.font, sub, cw - 30), cx + 26, cy + 18, -7892824, false);
               if (hov) {
                  this.tip = List.of(
                     Component.literal("[Lvl " + lv + "] " + title(pt.type())).withColor(col),
                     Component.literal("§7" + title(pt.tier()) + " · " + Fmt.num(pt.exp()) + " XP"),
                     Component.literal(pt.held().isEmpty() ? Fmt.tr("§8Kein Item", "§8No item") : "§7Item: §f" + Data.name(pt.held()))
                  );
               }
            }
         }
      }

      int hgt = rows * (ch + 6) - 6;
      if (st.pets.size() > 48) {
         hgt += 4 + this.line(g, d, px, py + hgt + 4, "+ " + (st.pets.size() - 48) + Fmt.tr(" weitere", " more"));
      }

      return hgt;
   }

   private int hotmTree(GuiGraphicsExtractor g, boolean d, ProfileStats st, int tx, int ty, int tw, int mx, int my) {
      List<ProfileStats.Perk> perks = ProfileStats.perks();
      if (perks.isEmpty()) {
         return 0;
      }

      int cell = Math.max(18, Math.min(26, tw / 7));
      int gx = tx + (tw - cell * 7) / 2;
      int hgt = cell * 10;
      if (d && this.vis(ty, hgt)) {
         Map<Long, ProfileStats.Perk> at = new HashMap<>();

         for (ProfileStats.Perk pk : perks) {
            at.put((long)pk.x() << 8 | pk.y(), pk);
         }

         for (ProfileStats.Perk pk : perks) {
            for (int[] dd : new int[][]{{1, 0}, {0, 1}}) {
               ProfileStats.Perk o = at.get((long)(pk.x() + dd[0]) << 8 | pk.y() + dd[1]);
               if (o != null) {
                  boolean on = st.perkLevel(pk) > 0 && st.perkLevel(o) > 0;
                  int ax = gx + pk.x() * cell + cell / 2;
                  int ay = ty + pk.y() * cell + cell / 2;
                  int bx = gx + o.x() * cell + cell / 2;
                  int by = ty + o.y() * cell + cell / 2;
                  int c = on ? Theme.alpha(-13315175, 170) : Theme.alpha(-13945515, 204);
                  if (dd[0] == 1) {
                     g.fill(ax, ay - 1, bx, ay + 1, c);
                  } else {
                     g.fill(ax - 1, ay, ax + 1, by, c);
                  }
               }
            }
         }

         long now = System.currentTimeMillis();

         for (ProfileStats.Perk pk : perks) {
            int lvl = st.perkLevel(pk);
            boolean core = pk.key().equals("core_of_the_mountain");
            boolean sel = pk.ability() && pk.key().equalsIgnoreCase(st.ability);
            Item ic = core
               ? Items.REDSTONE_BLOCK
               : (
                  pk.ability()
                     ? (lvl > 0 ? Items.EMERALD_BLOCK : Items.COAL_BLOCK)
                     : (lvl <= 0 ? Items.COAL : (lvl >= pk.max() ? Items.DIAMOND : Items.EMERALD))
               );
            int nx = gx + pk.x() * cell + (cell - 18) / 2;
            int ny = ty + pk.y() * cell + (cell - 18) / 2;
            boolean hov = over(mx, my, nx, ny, 18, 18);
            int frame = sel ? -18905 : (lvl >= pk.max() ? -10696449 : (lvl > 0 ? -13315175 : -13945515));
            if (sel) {
               Theme.rrect(g, nx - 3, ny - 3, 24, 24, 6, Theme.alpha(-18905, (int)(48.0 + 80.0 * (0.5 + 0.5 * Math.sin(now / 250.0)))));
            }

            Theme.box(g, nx, ny, 18, 18, Theme.alpha(-16316145, 221), Theme.alpha(frame, hov ? 255 : 170));
            float sc = hov ? 1.15F : 1.0F;
            g.pose().pushMatrix();
            g.pose().translate(nx + 9, ny + 9);
            g.pose().scale(sc, sc);

            try {
               g.item(STACKS.computeIfAbsent(ic, ItemStack::new), -8, -8);
            } catch (Exception var28) {
            }

            g.pose().popMatrix();
            if (lvl > 1 && pk.max() > 1) {
               String l = String.valueOf(lvl);
               g.pose().pushMatrix();
               g.pose().translate(nx + 18 - this.font.width(l) * 0.6F, ny + 12);
               g.pose().scale(0.6F, 0.6F);
               g.text(this.font, l, 0, 0, -1, true);
               g.pose().popMatrix();
            }

            if (hov) {
               this.tip = List.of(
                  Component.literal(pk.name()).withColor(frame == -13945515 ? -7892824 : frame),
                  Component.literal(
                     pk.ability()
                        ? Fmt.tr("§6Pickaxe-Fähigkeit", "§6Pickaxe ability") + (sel ? Fmt.tr(" §a(ausgewählt)", " §a(selected)") : "")
                        : "§7Level: §f" + lvl + " / " + pk.max()
                  ),
                  Component.literal("§8" + title(pk.powder()) + " Powder")
               );
            }
         }

         return hgt;
      } else {
         return hgt;
      }
   }

   @Override
   public boolean click(double mx, double my, int button) {
      return this.clickHits(mx, my) ? true : this.view != 0 && super.click(mx, my, button);
   }

   @Override
   public boolean drag(double mx, double my, double dx, double dy) {
      if (this.view == 0 && !(mx < this.skinX) && !(mx > this.skinX + this.skinW) && !(my < Math.max(this.top, this.skinY)) && !(my > this.skinY + this.skinH)) {
         this.yaw += (float)dx * 0.025F;
         this.pitch = Math.max(-0.6F, Math.min(0.6F, this.pitch + (float)dy * 0.015F));
         this.dragAt = System.currentTimeMillis();
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean scroll(double mx, double my, double v) {
      if (this.view != 0) {
         return super.scroll(mx, my, v);
      }

      if (my < this.top) {
         return false;
      }

      this.scrollTo = Math.max(0.0, this.scrollTo - v * 40.0);
      return true;
   }

   private interface Body {
      int run(boolean var1, int var2, int var3, int var4);
   }

   private record CH(String icon, String text, String bold, boolean off) {
   }

   private record NW(String label, String icon, double value, int color) {
   }

   private record SK(String name, double lv, int max, String sub, String icon, boolean gold) {
   }

   private record T(String label, String value, String sub, String icon, int color) {
   }
}
