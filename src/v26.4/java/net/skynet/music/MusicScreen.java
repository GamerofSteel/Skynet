package net.skynet.music;

import net.skynet.gui.Boxes;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.skynet.music.Config.SpinSong;
import net.skynet.music.audio.AudioPlayer;

public class MusicScreen extends Screen {
   private static final int V_LIKED = 0;
   private static final int V_PLAYLISTS = 1;
   private static final int V_SEARCH = 2;
   private static final int V_OPENED = 3;
   private static final int V_SETTINGS = 4;
   private static int src = Config.D.source;
   private static int view = 0;
   private static String query = "";
   private static String pendingQuery = null;
   private static int searchTab = 0;
   private static volatile boolean open = false;
   private static boolean loadedOnce0;
   private static boolean loadedOnce1;
   private final List<MusicScreen.Hit> hits = new ArrayList<>();
   private float f = 1.0F;
   private int W;
   private int H;
   private final int SIDE = 150;
   /** Versatz des Music-Inhalts unter den gemeinsamen Chrome-Kopf (Chrome.TOP). */
   private static final int D = 50;
   private final int BAR = 56;
   private double scroll = 0.0;
   private EditBox search;
   private EditBox spId;
   private EditBox scId;
   private EditBox scSecret;
   private Library.Playlist openedPl;
   private int flashKind = -1;
   private long flashAt;
   private int listTop;
   private int listBottom;
   private String[] emptyHint;
   private double lastClickX;
   private static final String[] BASS = new String[]{"Aus", "Leicht", "Mittel", "Stark", "Max"};
   private static final String[] BASS_EN = new String[]{"Off", "Light", "Medium", "Strong", "Max"};
   private int drag = 0;
   private int dragX;
   private int dragW;
   private int unmuteVol = 50;
   private long dragDur;
   private double dragRel;
   private int volX;
   private int volY;
   private int volW;
   private int volH;
   private List<String> devList;
   private int spinKind = 0;

   public MusicScreen() {
      super(Component.literal("SkyNet Music"));
   }

   public static boolean isOpen() {
      return open;
   }

   public static void openSearch(String q) {
      pendingQuery = q;
   }

   private Library lib() {
      return src == 1 ? SoundCloud.I : Spotify.I;
   }

   @Override
   protected void init() {
      open = true;
      src = Config.D.source;
      double gui = this.minecraft.getWindow().getGuiScale();
      int eff = (int)Math.max(1.0, Math.min(gui, Math.round(this.minecraft.getWindow().getHeight() / 450.0)));
      this.f = (float)(gui / eff);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
      int mx0 = 166;
      this.search = this.box(
         mx0,
         36,
         Math.min(320, this.W - mx0 - 16),
         Theme.tr("Titel, Künstler, Playlist oder Link (Enter)", "Track, artist, playlist or link (Enter)"),
         query,
         s -> query = s
      );
      this.search.setMaxLength(400);

      for (Library lb : new Library[]{Spotify.I, SoundCloud.I}) {
         lb.onLinkPlaylist = p -> this.minecraft.execute(() -> {
            if (this.minecraft.gui.screen() == this) {
               this.openedPl = p;
               this.lib().openPlaylist(p);
               this.go(3);
            }
         });
      }

      if (pendingQuery != null) {
         query = pendingQuery;
         this.search.setValue(query);
         view = 2;
         pendingQuery = null;
         this.lib().search(query);
      }

      if (view == 4) {
         int cw = Math.max(260, (this.W - mx0 - 16 - 12) / 2);
         this.spId = this.box(mx0 + 10, 118, cw - 20, "Spotify Client ID", Config.D.spClientId, s -> Config.D.spClientId = s.trim());
         int sx = mx0 + cw + 12 + 10;
         if (mx0 + cw * 2 + 12 > this.W - 16) {
            sx = mx0 + 10;
         }

         this.scId = this.box(sx, 118, cw - 20, "SoundCloud Client ID", Config.D.scClientId, s -> Config.D.scClientId = s.trim());
         this.scSecret = this.box(sx, 146, cw - 20, "SoundCloud Client Secret", Config.D.scSecret, s -> Config.D.scSecret = s.trim());
         this.scSecret.addFormatter((s, i) -> FormattedCharSequence.forward("•".repeat(s.length()), Style.EMPTY));
      }

      if (Spotify.I.connected() && !loadedOnce0) {
         loadedOnce0 = true;
         Spotify.I.loadLiked();
         Spotify.I.loadPlaylists();
      }

      if (SoundCloud.I.connected() && !loadedOnce1) {
         loadedOnce1 = true;
         SoundCloud.I.loadLiked();
         SoundCloud.I.loadPlaylists();
      }
   }

   private EditBox box(int x, int y, int w, String hint, String value, Consumer<String> on) {
      EditBox e = new EditBox(this.font, x + 18, y + 5, w - 22, 10, Component.literal(hint));
      e.setBordered(false);
      e.setMaxLength(200);
      e.setTextColor(-1446409);
      e.setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
      e.setValue(value == null ? "" : value);
      e.setResponder(on);
      return this.addRenderableWidget(e);
   }

   private void field(GuiGraphicsExtractor g, EditBox e, String icon) {
      if (e != null) {
         int fx = e.getX() - 18;
         int fy = e.getY() - 5;
         int fw = e.getWidth() + 22;
         Theme.box(g, fx, fy, fw, 18, -16052454, e.isFocused() ? Theme.alpha(this.lib().color(), 170) : -13945515);
         g.text(this.font, icon, fx + 6, fy + 5, -10656384, false);
      }
   }

   @Override
   public void removed() {
      open = false;
      Config.save();
      super.removed();
   }

   private void go(int v) {
      view = v;
      this.scroll = 0.0;
      this.rebuildWidgets();
   }

   private void setSrc(int s) {
      src = s;
      Config.D.source = s;
      Config.save();
      if (view == 3) {
         view = 1;
      }

      this.scroll = 0.0;
      this.rebuildWidgets();
   }

   private boolean over(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private int pill(GuiGraphicsExtractor g, int x, int y, String label, boolean primary, int mx, int my, Runnable r) {
      int w = this.font.width(label) + 16;
      boolean hov = this.over(mx, my, x, y, w, 18);
      int acc = this.lib().color();
      if (primary) {
         Theme.round(g, x, y, w, 18, hov ? Theme.mix(acc, -1, 0.25F) : acc);
      } else {
         Theme.box(g, x, y, w, 18, hov ? -14735552 : -15393746, -13945515);
      }

      g.text(this.font, label, x + 8, y + 5, primary ? -16316145 : (hov ? -1446409 : -7892824), false);
      this.hits.add(new MusicScreen.Hit(x, y, w, 18, r));
      return w;
   }

   private int toggle(GuiGraphicsExtractor g, int x, int y, String label, boolean on, int mx, int my, Runnable r) {
      int w = this.font.width(label) + 28;
      boolean hov = this.over(mx, my, x, y, w, 18);
      int acc = this.lib().color();
      Theme.box(g, x, y, w, 18, hov ? -15393746 : -15789022, on ? Theme.alpha(acc, 153) : -14735552);
      Theme.box(g, x + 6, y + 5, 8, 8, on ? acc : -15393746, on ? acc : -13945515);
      g.text(this.font, label, x + 20, y + 5, on ? -1446409 : -7892824, false);
      this.hits.add(new MusicScreen.Hit(x, y, w, 18, r));
      return w;
   }

   private int seg(GuiGraphicsExtractor g, int x, int y, String[] opts, int sel, IntConsumer on) {
      int total = 4;

      for (String o : opts) {
         total += this.font.width(o) + 16;
      }

      Theme.box(g, x, y, total, 18, -15789022, -14735552);
      int cx = x + 2;

      for (int i = 0; i < opts.length; i++) {
         int ow = this.font.width(opts[i]) + 16;
         if (i == sel) {
            Theme.round(g, cx, y + 2, ow, 14, this.lib().color());
         }

         g.text(this.font, opts[i], cx + 8, y + 5, i == sel ? -16316145 : -7892824, false);
         int idx = i;
         this.hits.add(new MusicScreen.Hit(cx, y + 2, ow, 14, () -> on.accept(idx)));
         cx += ow;
      }

      return total;
   }

   private void card(GuiGraphicsExtractor g, int x, int y, int w, int h, String title, int accent) {
      g.fill(x + 3, y + h, x + w - 3, y + h + 2, 805306368);
      Theme.box(g, x, y, w, h, -15789022, -14735552);
      g.fillGradient(x + 2, y + 2, x + w - 2, y + Math.min(h - 2, 40), Theme.alpha(accent, 28), Theme.alpha(accent, 0));
      g.fill(x + 3, y + 1, x + w - 3, y + 2, Theme.alpha(accent, 204));
      g.fill(x + 10, y + 11, x + 13, y + 14, accent);
      g.text(this.font, title.toUpperCase(Locale.ROOT), x + 17, y + 9, -7892824, false);
   }

   private static void triRight(GuiGraphicsExtractor g, int x, int y, int h, int c) {
      for (int i = 0; i < h; i++) {
         int w = i < h / 2 ? i + 1 : h - i;
         Boxes.add(x, y + i, x + w, y + i + 1, c);
      }
      Boxes.flush(g);
   }

   private static void triLeft(GuiGraphicsExtractor g, int x, int y, int h, int c) {
      int maxW = (h + 1) / 2;

      for (int i = 0; i < h; i++) {
         int w = i < h / 2 ? i + 1 : h - i;
         Boxes.add(x + maxW - w, y + i, x + maxW, y + i + 1, c);
      }
      Boxes.flush(g);
   }

   private void iconButton(GuiGraphicsExtractor g, int x, int y, int s, int kind, boolean primary, int mx, int my, Runnable r) {
      boolean hov = this.over(mx, my, x, y, s, s);
      int acc = this.lib().color();
      boolean flash = this.flashKind == kind && System.currentTimeMillis() - this.flashAt < 180L;
      if (primary) {
         Theme.round(g, x, y, s, s, flash ? -1 : (hov ? Theme.mix(acc, -1, 0.25F) : acc));
      } else {
         Theme.round(g, x, y, s, s, flash ? Theme.alpha(acc, 136) : (hov ? -14735552 : -15789022));
      }

      int c = primary ? -16316145 : (!hov && !flash ? -7892824 : -1446409);
      Runnable inner = r;
      r = () -> {
         this.flashKind = kind;
         this.flashAt = System.currentTimeMillis();
         inner.run();
      };
      int ih = s / 2 | 1;
      int ix = x + (s - ih / 2 - 1) / 2;
      int iy = y + (s - ih) / 2;
      switch (kind) {
         case 0:
            triRight(g, ix + 1, iy, ih, c);
            break;
         case 1:
            g.fill(x + s / 2 - 3, iy, x + s / 2 - 1, iy + ih, c);
            g.fill(x + s / 2 + 1, iy, x + s / 2 + 3, iy + ih, c);
            break;
         case 2:
            triRight(g, ix - 1, iy, ih, c);
            g.fill(ix + ih / 2 + 1, iy, ix + ih / 2 + 3, iy + ih, c);
            break;
         case 3:
            g.fill(ix - 2, iy, ix, iy + ih, c);
            triLeft(g, ix + 1, iy, ih, c);
      }

      this.hits.add(new MusicScreen.Hit(x, y, s, s, r));
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, -184088305);
      g.pose().pushMatrix();
      g.pose().scale(1.0F / this.f, 1.0F / this.f);
      int acc = this.lib().color();
      long now = System.currentTimeMillis();
      Random r = new Random(5L);

      for (int i = 0; i < 30; i++) {
         float sx = 150.0F + r.nextFloat() * (this.W - 150);
         float sp = 5.0F + r.nextFloat() * 12.0F;
         float ph = r.nextFloat() * 1000.0F;
         float yy = this.H - (now % 3600000L / 1000.0F * sp + ph * 3.0F) % (this.H + 20);
         float xx = sx + (float)Math.sin(now / 1700.0 + ph) * 5.0F;
         int a = (int)(35.0 + 45.0 * Math.abs(Math.sin(now / 700.0 + ph)));
         Boxes.add((int)xx, (int)yy, (int)xx + 1, (int)yy + 2, Theme.alpha(i % 3 == 0 ? -18905 : acc, a));
      }
      Boxes.flush(g);

      // keine eigene Seitenleisten-Fläche mehr: gleicher Hintergrund wie in den anderen Modul-Menüs
      g.pose().popMatrix();
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f) - D;
      this.hits.clear();
      Spotify.I.queueFor = "";
      g.pose().pushMatrix();
      g.pose().scale(1.0F / this.f, 1.0F / this.f);
      Library l = this.lib();
      // derselbe Kopf wie in allen Modul-Menüs (Logo, Titel, Untertitel, Modul-Leiste); Klickflächen in Music-Koordinaten (y − D)
      Track np = l.now();
      String status = np != null ? (l.playing() ? "▶ " : "❚❚ ") + np.title() : Theme.tr("Nichts läuft gerade", "Nothing playing");
      net.skynet.common.Chrome.header(g, this.font, this.W, "music", net.skynet.common.Chrome.stack(net.minecraft.world.item.Items.JUKEBOX),
         "Music", Theme.tr("Spotify & SoundCloud · im Spiel", "Spotify & SoundCloud · in game"), l.color(), status, null, mx, my + D,
         (hx, hy, hw, hh, hr) -> this.hits.add(new MusicScreen.Hit(hx, hy - D, hw, hh, hr)));
      // alles Weitere liegt unter dem Kopf
      g.pose().translate(0.0F, (float)D);
      this.H -= D;
      int y = 52;
      g.text(this.font, Theme.tr("QUELLE", "SOURCE"), 16, y, -10656384, false);
      y += 12;

      for (int s = 0; s < 2; s++) {
         Library ls = s == 0 ? Spotify.I : SoundCloud.I;
         boolean on = s == src;
         boolean hov = this.over(mx, my, 10, y, 130, 26);
         if (on) {
            Theme.box(g, 10, y, 130, 26, Theme.alpha(ls.color(), 34), Theme.alpha(ls.color(), 119));
         } else if (hov) {
            Theme.round(g, 10, y, 130, 26, 268435455);
         }

         Theme.round(g, 17, y + 9, 8, 8, ls.color());
         g.text(this.font, ls.name(), 31, y + 5, on ? -1446409 : -7892824, false);
         String st = ls.connected() ? (s == 0 ? Config.D.spUser : Config.D.scUser) : Theme.tr("nicht verbunden", "not connected");
         if (st.isEmpty()) {
            st = Theme.tr("verbunden", "connected");
         }

         g.text(this.font, Theme.fit(this.font, st, 100), 31, y + 15, ls.connected() ? -13315175 : -10656384, false);
         int fs = s;
         this.hits.add(new MusicScreen.Hit(10, y, 130, 26, () -> this.setSrc(fs)));
         y += 30;
      }

      y += 6;
      g.text(this.font, Theme.tr("BIBLIOTHEK", "LIBRARY"), 16, y, -10656384, false);
      y += 12;
      String[] names = new String[]{src == 0 ? Theme.tr("Lieblingssongs", "Liked songs") : "Likes", "Playlists", Theme.tr("Suche", "Search")};

      for (int i = 0; i < names.length; i++) {
         boolean on = view == i || i == 1 && view == 3;
         boolean hov = this.over(mx, my, 10, y, 130, 18);
         if (on) {
            Theme.round(g, 10, y, 130, 18, Theme.alpha(l.color(), 38));
         } else if (hov) {
            Theme.round(g, 10, y, 130, 18, 268435455);
         }

         g.text(this.font, names[i], 20, y + 5, on ? -1446409 : (hov ? -1446409 : -7892824), false);
         int fi = i;
         this.hits.add(new MusicScreen.Hit(10, y, 130, 18, () -> {
            this.go(fi);
            if (fi == 0 && this.lib().liked.isEmpty()) {
               this.lib().loadLiked();
            }

            if (fi == 1 && this.lib().playlists.isEmpty()) {
               this.lib().loadPlaylists();
            }
         }));
         y += 20;
      }

      int sy = this.H - 56 - 30;
      boolean son = view == 4;
      boolean shov = this.over(mx, my, 10, sy, 130, 18);
      if (son) {
         Theme.round(g, 10, sy, 130, 18, Theme.alpha(-18905, 38));
      } else if (shov) {
         Theme.round(g, 10, sy, 130, 18, 268435455);
      }

      g.text(this.font, "⚙ " + Theme.tr("Einstellungen", "Settings"), 20, sy + 5, !son && !shov ? -7892824 : -1446409, false);
      this.hits.add(new MusicScreen.Hit(10, sy, 130, 18, () -> this.go(4)));
      int cx = 166;
      int cw = this.W - cx - 16;
      int top = 64;
      int bottom = this.H - 56 - 8;
      this.field(g, this.search, "⌕");
      if (this.search != null) {
         int bx = this.search.getX() + this.search.getWidth() + 8;
         this.pill(g, bx, 36, Theme.tr("Suchen", "Search"), true, mx, my, this::doSearch);
         if (l.loading) {
            g.text(this.font, Theme.tr("lädt…", "loading…"), bx + 60, 41, -10656384, false);
         }
      }

      if (!l.status.isEmpty()) {
         int sw = this.font.width(l.status) + 16;
         int stx = Math.max(cx + 360, this.W - 16 - sw);
         if (stx + sw <= this.W - 8) {
            Theme.box(g, stx, 36, sw, 18, Theme.alpha(-303249, 34), Theme.alpha(-303249, 102));
            g.text(this.font, l.status, stx + 8, 41, -1446409, false);
         } else {
            g.text(this.font, Theme.fit(this.font, l.status, cw), cx, 36, -303249, false);
         }
      }

      if (view == 4) {
         this.settingsArea(g, cx, top, cw, bottom - top, mx, my);
      } else if (!l.connected()) {
         this.notConnected(g, cx, top, cw, mx, my);
      } else if (view == 1) {
         this.playlists(g, cx, top, cw, bottom - top, mx, my, l.playlists, Theme.tr("Meine Playlists", "My playlists"));
      } else if (view == 2) {
         if (searchTab == 1) {
            this.playlists(g, cx, top, cw, bottom - top, mx, my, l.foundPlaylists, Theme.tr("Playlists", "Playlists") + (query.isEmpty() ? "" : " · " + query));
         } else {
            this.tracks(g, cx, top, cw, bottom - top, Theme.tr("Titel", "Tracks") + (query.isEmpty() ? "" : " · " + query), l.results, mx, my);
         }

         String[] tabs = new String[]{Theme.tr("Titel", "Tracks") + " (" + l.results.size() + ")", "Playlists (" + l.foundPlaylists.size() + ")"};
         int sw = 4;

         for (String s : tabs) {
            sw += this.font.width(s) + 16;
         }

         this.seg(g, cx + cw - sw - 8, top + 3, tabs, searchTab, i -> {
            searchTab = i;
            this.scroll = 0.0;
         });
      } else {
         List<Track> list = view == 0 ? l.liked : (view == 2 ? l.results : l.opened);
         String title = view == 0
            ? names[0]
            : (view == 2 ? Theme.tr("Suchergebnisse", "Search results") + (query.isEmpty() ? "" : " · " + query) : l.openedName);
         this.emptyHint = null;
         boolean foreign = src == 0 && view == 3 && this.openedPl != null && list.isEmpty() && !l.loading;
         String ctx = this.openedPl == null ? "" : this.openedPl.id().substring(0, Math.max(0, this.openedPl.id().indexOf(124)));
         Spotify.I.queueFor = foreign ? ctx : "";
         if (foreign) {
            if (Spotify.I.contextUri.equals(ctx) && !Spotify.I.upNext.isEmpty()) {
               list = Spotify.I.upNext;
               title = l.openedName + Theme.tr(" · läuft – nächste Titel", " · playing – up next");
            } else {
               this.emptyHint = new String[]{
                  Theme.tr("Spotify zeigt bei fremden Playlists keine komplette Titelliste.", "Spotify doesn't list the tracks of other people's playlists."),
                  Theme.tr(
                     "Klick oben rechts auf „Alles abspielen“ – dann erscheinen hier die nächsten Titel.",
                     "Click \"Play all\" at the top right – the next tracks then show up here."
                  )
               };
            }
         }

         this.tracks(g, cx, top, cw, bottom - top, title, list, mx, my);
      }

      this.player(g, 151, this.H - 56, this.W - 150 - 1, 56, mx, my);
      super.extractRenderState(g);
      this.H += D;
      g.pose().popMatrix();
      if (view == 4 && Config.D.hud) {
         Track t = l.now();
         if (t == null) {
            t = new Track(
               src, "preview", Theme.tr("Beispiel-Titel mit langem Namen", "Example track with a long name"), Theme.tr("Künstler", "Artist"), 215000L, "", true
            );
         }

         Hud.draw(g, this.minecraft, l, t, Config.D.hudSize / 100.0F, Config.D.hudCorner);
      }
   }

   private void notConnected(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
      Library l = this.lib();
      int cw = Math.min(w, 460);
      this.card(g, x, y, cw, 120, l.name() + Theme.tr(" verbinden", " – connect"), l.color());
      String[] lines = src == 0
         ? new String[]{
            Theme.tr("Steuere deine Spotify-Musik aus Minecraft: Titel, Cover,", "Control your Spotify music from Minecraft: track, cover,"),
            Theme.tr("Play/Pause, Weiter, Lautstärke, Playlists und Suche.", "play/pause, skip, volume, playlists and search."),
            Theme.tr("§7Der Ton kommt aus deiner Spotify-App. Steuern braucht Premium.", "§7Sound comes from your Spotify app. Control needs Premium.")
         }
         : new String[]{
            Theme.tr("Hör deine SoundCloud-Likes, Playlists und Suchergebnisse", "Listen to your SoundCloud likes, playlists and search results"),
            Theme.tr("direkt im Spiel – ohne Browser im Hintergrund.", "right in the game – no browser in the background."),
            Theme.tr("§7Braucht eine eigene SoundCloud-App (Client ID + Secret).", "§7Needs your own SoundCloud app (client ID + secret).")
         };

      for (int i = 0; i < lines.length; i++) {
         g.text(this.font, lines[i], x + 12, y + 28 + i * 12, -1446409, false);
      }

      boolean hasId = src == 0 ? !Config.D.spClientId.isEmpty() : !Config.D.scClientId.isEmpty() && !Config.D.scSecret.isEmpty();
      int bx = x + 12;
      if (hasId) {
         bx += this.pill(g, bx, y + 90, Theme.tr("Jetzt verbinden", "Connect now"), true, mx, my, l::connect) + 6;
      }

      this.pill(
         g,
         bx,
         y + 90,
         hasId ? Theme.tr("Einstellungen", "Settings") : Theme.tr("Einrichten (Einstellungen)", "Set up (settings)"),
         !hasId,
         mx,
         my,
         () -> this.go(4)
      );
   }

   private void tracks(GuiGraphicsExtractor g, int x, int y, int w, int h, String title, List<Track> list, int mx, int my) {
      Library l = this.lib();
      this.card(g, x, y, w, h, title + " · " + list.size(), l.color());
      if (view == 3 && this.openedPl != null) {
         int bw = this.font.width(Theme.tr("Alles abspielen", "Play all")) + 16;
         this.pill(g, x + w - bw - 8, y + 4, Theme.tr("Alles abspielen", "Play all"), true, mx, my, () -> l.playPlaylist(this.openedPl));
      }

      int rowH = 28;
      this.listTop = y + 24;
      this.listBottom = y + h - 4;
      int visible = this.listBottom - this.listTop;
      double max = Math.max(0, list.size() * rowH - visible);
      this.scroll = Math.max(0.0, Math.min(this.scroll, max));
      if (list.isEmpty() && this.emptyHint != null) {
         for (int i = 0; i < this.emptyHint.length; i++) {
            g.text(this.font, this.emptyHint[i], x + 14, this.listTop + 8 + i * 13, i == 0 ? -7892824 : -10656384, false);
         }
      } else if (list.isEmpty()) {
         String e = l.loading
            ? Theme.tr("lädt…", "loading…")
            : (
               view == 2
                  ? Theme.tr("Gib oben etwas ein und drück Enter.", "Type something above and press Enter.")
                  : Theme.tr("Nichts gefunden.", "Nothing found.")
            );
         g.text(this.font, e, x + 14, this.listTop + 8, -10656384, false);
      } else {
         g.enableScissor(x + 2, this.listTop, x + w - 2, this.listBottom);
         Track cur = l.now();
         int first = (int)(this.scroll / rowH);

         for (int i = first; i < list.size(); i++) {
            int ry = this.listTop + i * rowH - (int)this.scroll;
            if (ry > this.listBottom) {
               break;
            }

            Track t = list.get(i);
            boolean isCur = cur != null && cur.id().equals(t.id());
            boolean hov = this.over(mx, my, x + 4, ry, w - 8, rowH - 2) && my >= this.listTop && my < this.listBottom;
            if (isCur) {
               Theme.round(g, x + 4, ry, w - 8, rowH - 2, Theme.alpha(l.color(), 34));
            } else if (hov) {
               Theme.round(g, x + 4, ry, w - 8, rowH - 2, 285212671);
            }

            if (isCur) {
               Theme.eq(g, x + 10, ry + 9, 8, l.color(), l.playing());
            } else {
               g.text(this.font, String.valueOf(i + 1), x + 22 - this.font.width(String.valueOf(i + 1)), ry + 9, -10656384, false);
            }

            Cover.draw(g, t.art(), x + 28, ry + 2, 22, l.color());
            int tx = x + 56;
            int tw = w - 56 - 60;
            g.text(this.font, Theme.fit(this.font, t.title(), tw), tx, ry + 4, isCur ? l.color() : (t.playable() ? -1446409 : -10656384), false);
            g.text(
               this.font,
               Theme.fit(this.font, t.artist() + (t.playable() ? "" : Theme.tr("  · nur Vorschau", "  · preview only")), tw),
               tx,
               ry + 15,
               -7892824,
               false
            );
            String d = Theme.time(t.durationMs());
            g.text(this.font, d, x + w - 14 - this.font.width(d), ry + 9, -10656384, false);
            if (ry + rowH > this.listTop && ry < this.listBottom) {
               int hy = Math.max(ry, this.listTop);
               int hb = Math.min(ry + rowH - 2, this.listBottom);
               List<Track> fl = list;
               Library.Playlist pl = view == 3 ? this.openedPl : null;
               this.hits.add(new MusicScreen.Hit(x + 4, hy, w - 8, hb - hy, () -> this.lib().play(t, fl, pl)));
            }
         }

         g.disableScissor();
         this.scrollbar(g, x + w - 5, this.listTop, visible, list.size() * rowH);
      }
   }

   private void scrollbar(GuiGraphicsExtractor g, int x, int y, int visible, int content) {
      if (content > visible) {
         int th = Math.max(16, visible * visible / content);
         int ty = y + (int)((visible - th) * (this.scroll / (content - visible)));
         g.fill(x, y, x + 2, y + visible, -14735552);
         g.fill(x, ty, x + 2, ty + th, -13945515);
      }
   }

   private void playlists(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my, List<Library.Playlist> list, String title) {
      Library l = this.lib();
      this.card(g, x, y, w, h, title + " · " + list.size(), l.color());
      int rowH = 34;
      this.listTop = y + 24;
      this.listBottom = y + h - 4;
      int visible = this.listBottom - this.listTop;
      this.scroll = Math.max(0.0, Math.min(this.scroll, Math.max(0, list.size() * rowH - visible)));
      if (list.isEmpty()) {
         g.text(
            this.font,
            l.loading
               ? Theme.tr("lädt…", "loading…")
               : (
                  view == 2 && query.isEmpty()
                     ? Theme.tr("Gib oben etwas ein und drück Enter.", "Type something above and press Enter.")
                     : Theme.tr("Keine Playlists.", "No playlists.")
               ),
            x + 14,
            this.listTop + 8,
            -10656384,
            false
         );
         if (!l.loading) {
            g.text(
               this.font,
               Theme.tr(
                  "Tipp: Playlist-Link von Spotify/SoundCloud oben einfügen, um jede Playlist zu öffnen.",
                  "Tip: paste a Spotify/SoundCloud playlist link above to open any playlist."
               ),
               x + 14,
               this.listTop + 22,
               -10656384,
               false
            );
         }
      } else {
         g.enableScissor(x + 2, this.listTop, x + w - 2, this.listBottom);
         String playLbl = Theme.tr("Abspielen", "Play");
         int pw = this.font.width(playLbl) + 16;

         for (int i = (int)(this.scroll / rowH); i < list.size(); i++) {
            int ry = this.listTop + i * rowH - (int)this.scroll;
            if (ry > this.listBottom) {
               break;
            }

            Library.Playlist p = list.get(i);
            boolean inList = my >= this.listTop && my < this.listBottom;
            boolean hov = this.over(mx, my, x + 4, ry, w - 8, rowH - 2) && inList;
            if (hov) {
               Theme.round(g, x + 4, ry, w - 8, rowH - 2, 285212671);
            }

            Cover.draw(g, p.art(), x + 10, ry + 2, 28, l.color());
            g.text(this.font, Theme.fit(this.font, p.name(), w - 60 - pw - 20), x + 46, ry + 7, -1446409, false);
            g.text(this.font, p.count() + Theme.tr(" Titel", " tracks"), x + 46, ry + 19, -7892824, false);
            int hy = Math.max(ry, this.listTop);
            int hb = Math.min(ry + rowH - 2, this.listBottom);
            if (hb > hy) {
               this.hits.add(new MusicScreen.Hit(x + 4, hy, w - 8, hb - hy, () -> {
                  this.openedPl = p;
                  this.lib().openPlaylist(p);
                  this.go(3);
               }));
               if (ry + 8 >= this.listTop && ry + 26 <= this.listBottom) {
                  this.pill(g, x + w - pw - 14, ry + 8, playLbl, false, inList ? mx : -1, my, () -> this.lib().playPlaylist(p));
               }
            }
         }

         g.disableScissor();
         this.scrollbar(g, x + w - 5, this.listTop, visible, list.size() * rowH);
      }
   }

   /** Einstellungen mit Scrollen: sonst liegt die letzte Zeile unter der Player-Leiste. */
   private void settingsArea(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
      int content = (w >= 532 ? 200 : 372) + 230;
      this.scroll = Math.max(0.0, Math.min(this.scroll, Math.max(0, content - h)));
      int from = this.hits.size();
      g.enableScissor(x - 2, y, x + w + 2, y + h);
      this.settings(g, x, y - (int)this.scroll, w - (content > h ? 8 : 0), h, mx, my >= y && my < y + h ? my : -9999);
      g.disableScissor();
      for (int i = this.hits.size() - 1; i >= from; i--) {
         MusicScreen.Hit t = this.hits.get(i);
         int a = Math.max(y, t.y());
         int b = Math.min(y + h, t.y() + t.h());
         if (b <= a) {
            this.hits.remove(i);
         } else {
            this.hits.set(i, new MusicScreen.Hit(t.x(), a, t.w(), b - a, t.r()));
         }
      }
      for (EditBox e : new EditBox[]{this.spId, this.scId, this.scSecret}) {
         if (e != null) {
            e.setVisible(e.getY() - 5 >= y && e.getY() + 13 <= y + h);
         }
      }
      this.scrollbar(g, x + w - 3, y, h, content);
   }

   private void settings(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
      int cw = Math.max(260, (w - 12) / 2);
      boolean twoCol = x + cw * 2 + 12 <= this.W - 16;
      if (!twoCol) {
         cw = w;
      }

      int sx = x;
      int sy = y;
      this.card(g, sx, sy, cw, 160, "Spotify", -14756000);
      g.text(
         this.font,
         Theme.tr("1. Auf developer.spotify.com eine App anlegen (Web API).", "1. Create an app on developer.spotify.com (Web API)."),
         sx + 10,
         sy + 26,
         -1446409,
         false
      );
      g.text(this.font, Theme.tr("2. Diese Redirect URI eintragen:", "2. Add this redirect URI:"), sx + 10, sy + 38, -1446409, false);
      g.text(this.font, "§ehttp://127.0.0.1:43819/callback", sx + 18, sy + 50, -1446409, false);
      int bx = sx + 10;
      bx += this.pill(g, bx, sy + 62, Theme.tr("URI kopieren", "Copy URI"), false, mx, my, () -> {
         this.minecraft.keyboardHandler.setClipboard("http://127.0.0.1:43819/callback");
         Spotify.I.status = Theme.tr("Redirect URI kopiert.", "Redirect URI copied.");
      }) + 6;
      this.pill(
         g,
         bx,
         sy + 62,
         Theme.tr("Dashboard öffnen", "Open dashboard"),
         false,
         mx,
         my,
         () -> net.skynet.compat.Mc.openUri("https://developer.spotify.com/dashboard")
      );
      g.text(
         this.font, Theme.tr("3. Client ID (32 Zeichen, 0-9 a-f) einfügen:", "3. Paste the client ID (32 chars, 0-9 a-f):"), sx + 10, sy + 86, -1446409, false
      );
      if (this.spId != null) {
         this.spId.setPosition(sx + 10 + 18, sy + 98 + 5);
         this.field(g, this.spId, "#");
         String v = this.spId.getValue().trim();
         if (!v.isEmpty()) {
            boolean ok = v.matches("[0-9a-fA-F]{32}");
            g.text(
               this.font,
               ok ? "§a✔" : "§c✘ " + v.length() + "/32",
               this.spId.getX() + this.spId.getWidth() - (ok ? 8 : this.font.width("✘ " + v.length() + "/32")),
               sy + 98 + 5,
               -1446409,
               false
            );
         }
      }

      bx = sx + 10;
      if (Spotify.I.connected()) {
         g.text(
            this.font,
            "§a✔ " + Theme.tr("verbunden", "connected") + (Config.D.spUser.isEmpty() ? "" : " §7· " + Config.D.spUser),
            bx,
            sy + 126 + 5,
            -1446409,
            false
         );
         this.pill(
            g,
            sx + cw - 10 - this.font.width(Theme.tr("Trennen", "Disconnect")) - 16,
            sy + 126,
            Theme.tr("Trennen", "Disconnect"),
            false,
            mx,
            my,
            Spotify.I::disconnect
         );
      } else {
         this.pill(g, bx, sy + 126, Theme.tr("Mit Spotify verbinden", "Connect Spotify"), true, mx, my, () -> {
            Config.save();
            Spotify.I.connect();
         });
      }

      g.text(
         this.font,
         Theme.tr("§8Premium nötig zum Steuern · Ton aus deiner Spotify-App", "§8Premium needed for control · sound from your Spotify app"),
         sx + 10,
         sy + 148,
         -10656384,
         false
      );
      int kx = twoCol ? x + cw + 12 : x;
      int ky = twoCol ? y : y + 172;
      this.card(g, kx, ky, cw, 188, "SoundCloud", -43776);
      g.text(
         this.font,
         Theme.tr("1. Auf soundcloud.com/you/apps eine App registrieren.", "1. Register an app on soundcloud.com/you/apps."),
         kx + 10,
         ky + 26,
         -1446409,
         false
      );
      g.text(this.font, Theme.tr("2. Redirect URI (wie bei Spotify):", "2. Redirect URI (same as Spotify):"), kx + 10, ky + 38, -1446409, false);
      g.text(this.font, "§ehttp://127.0.0.1:43819/callback", kx + 18, ky + 50, -1446409, false);
      bx = kx + 10;
      bx += this.pill(g, bx, ky + 62, Theme.tr("URI kopieren", "Copy URI"), false, mx, my, () -> {
         this.minecraft.keyboardHandler.setClipboard("http://127.0.0.1:43819/callback");
         SoundCloud.I.status = Theme.tr("Redirect URI kopiert.", "Redirect URI copied.");
      }) + 6;
      this.pill(g, bx, ky + 62, Theme.tr("Apps öffnen", "Open apps"), false, mx, my, () -> net.skynet.compat.Mc.openUri("https://soundcloud.com/you/apps"));
      g.text(this.font, Theme.tr("3. Client ID und Client Secret einfügen:", "3. Paste client ID and client secret:"), kx + 10, ky + 86, -1446409, false);
      if (this.scId != null) {
         this.scId.setPosition(kx + 10 + 18, ky + 98 + 5);
         this.field(g, this.scId, "#");
      }

      if (this.scSecret != null) {
         this.scSecret.setPosition(kx + 10 + 18, ky + 122 + 5);
         this.field(g, this.scSecret, "*");
      }

      if (SoundCloud.I.connected()) {
         g.text(
            this.font,
            "§a✔ " + Theme.tr("verbunden", "connected") + (Config.D.scUser.isEmpty() ? "" : " §7· " + Config.D.scUser),
            kx + 10,
            ky + 150 + 5,
            -1446409,
            false
         );
         this.pill(
            g,
            kx + cw - 10 - this.font.width(Theme.tr("Trennen", "Disconnect")) - 16,
            ky + 150,
            Theme.tr("Trennen", "Disconnect"),
            false,
            mx,
            my,
            SoundCloud.I::disconnect
         );
      } else {
         this.pill(g, kx + 10, ky + 150, Theme.tr("Mit SoundCloud verbinden", "Connect SoundCloud"), true, mx, my, () -> {
            Config.save();
            SoundCloud.I.connect();
         });
      }

      g.text(
         this.font,
         Theme.tr("§8Das Secret bleibt in config/skynet-music.json auf deinem PC.", "§8The secret stays in config/skynet-music.json on your PC."),
         kx + 10,
         ky + 174,
         -10656384,
         false
      );
      int ay = twoCol ? y + 200 : ky + 200;
      int aw = twoCol ? w : cw;
      this.card(g, x, ay, aw, 206, Theme.tr("Anzeige & Ton", "Display & sound"), -18905);
      int tx = x + 10;
      int ty = ay + 24;
      tx += this.toggle(g, tx, ty, Theme.tr("Now-Playing-HUD", "Now playing HUD"), Config.D.hud, mx, my, () -> {
         Config.D.hud = !Config.D.hud;
         Config.save();
      }) + 6;
      tx += this.toggle(g, tx, ty, Theme.tr("Cover im HUD", "Cover in HUD"), Config.D.hudCover, mx, my, () -> {
         Config.D.hudCover = !Config.D.hudCover;
         Config.save();
      }) + 6;
      this.toggle(g, tx, ty, Theme.tr("Neuen Titel im Chat zeigen", "Show new track in chat"), Config.D.announce, mx, my, () -> {
         Config.D.announce = !Config.D.announce;
         Config.save();
      });
      ty += 24;
      tx = x + 10;
      g.text(this.font, Theme.tr("HUD-Ecke", "HUD corner"), tx, ty + 5, -7892824, false);
      tx += this.font.width(Theme.tr("HUD-Ecke", "HUD corner")) + 6;
      tx += this.seg(
            g, tx, ty, new String[]{Theme.tr("OL", "TL"), Theme.tr("OR", "TR"), Theme.tr("UL", "BL"), Theme.tr("UR", "BR")}, Config.D.hudCorner, i -> {
               Config.D.hudCorner = i;
               Config.save();
            }
         )
         + 14;
      String sl = Theme.tr("HUD-Größe", "HUD size");
      g.text(this.font, sl, tx, ty + 5, -7892824, false);
      tx += this.font.width(sl) + 6;
      tx += this.pill(g, tx, ty, "-", false, mx, my, () -> {
         Config.D.hudSize = Math.max(50, Config.D.hudSize - 10);
         Config.save();
      }) + 4;
      String sv = Config.D.hudSize + "%";
      String widest = "200%";
      g.text(this.font, sv, tx + (this.font.width(widest) - this.font.width(sv)) / 2, ty + 5, -10390, false);
      tx += this.font.width(widest) + 4;
      tx += this.pill(g, tx, ty, "+", false, mx, my, () -> {
         Config.D.hudSize = Math.min(200, Config.D.hudSize + 10);
         Config.save();
      }) + 6;
      this.pill(g, tx, ty, "100%", false, mx, my, () -> {
         Config.D.hudSize = 100;
         Config.save();
      });
      ty += 24;
      tx = x + 10;
      tx += this.toggle(
            g, tx, ty, Theme.tr("MC-Musik aus, wenn SoundCloud spielt", "Mute MC music while SoundCloud plays"), Config.D.muteMcMusic, mx, my, () -> {
               Config.D.muteMcMusic = !Config.D.muteMcMusic;
               Config.save();
            }
         )
         + 6;
      this.toggle(g, tx, ty, Theme.tr("An MC-Musikregler koppeln", "Follow MC music slider"), Config.D.followMcMusic, mx, my, () -> {
         Config.D.followMcMusic = !Config.D.followMcMusic;
         Config.save();
      });
      ty += 24;
      tx = x + 10;
      tx += this.toggle(
            g, tx, ty, Theme.tr("Alle MC-Sounds aus, solange Musik läuft", "Mute all MC sounds while music plays"), Config.D.muteAllMc, mx, my, () -> {
               Config.D.muteAllMc = !Config.D.muteAllMc;
               Config.save();
            }
         )
         + 6;
      this.toggle(g, tx, ty, Theme.tr("30-s-Vorschauen überspringen", "Skip 30 s previews"), Config.D.skipPreviews, mx, my, () -> {
         Config.D.skipPreviews = !Config.D.skipPreviews;
         Config.save();
      });
      ty += 24;
      tx = x + 10;
      g.text(this.font, "Bass-Boost", tx, ty + 5, -7892824, false);
      tx += this.font.width("Bass-Boost") + 6;
      tx += this.seg(g, tx, ty, Theme.de() ? BASS : BASS_EN, Config.D.bass, i -> {
         Config.D.bass = i;
         Config.save();
      }) + 14;
      g.text(this.font, Theme.tr("Höhen", "Treble"), tx, ty + 5, -7892824, false);
      tx += this.font.width(Theme.tr("Höhen", "Treble")) + 6;
      tx += this.seg(g, tx, ty, new String[]{"−6", "−3", "0", "+3", "+6"}, Config.D.treble + 2, i -> {
         Config.D.treble = i - 2;
         Config.save();
      }) + 14;
      g.text(this.font, Theme.tr("Mausrad", "Wheel"), tx, ty + 5, -7892824, false);
      tx += this.font.width(Theme.tr("Mausrad", "Wheel")) + 6;
      int[] steps = new int[]{2, 5, 10};
      int si = Config.D.volStep == 2 ? 0 : (Config.D.volStep == 10 ? 2 : 1);
      this.seg(g, tx, ty, new String[]{"2%", "5%", "10%"}, si, i -> {
         Config.D.volStep = steps[i];
         Config.save();
      });
      ty += 24;
      tx = x + 10;
      g.text(this.font, Theme.tr("Ausgabegerät", "Output device"), tx, ty + 5, -7892824, false);
      tx += this.font.width(Theme.tr("Ausgabegerät", "Output device")) + 6;
      String dn = Config.D.outDevice.isEmpty() ? Theme.tr("Windows-Standard", "Windows default") : Config.D.outDevice;
      tx += this.pill(g, tx, ty, Theme.fit(this.font, dn, 150) + "  ▸", false, mx, my, () -> {
         if (this.devList == null) {
            this.devList = AudioPlayer.devices();
         }

         List<String> all = new ArrayList<>();
         all.add("");
         all.addAll(this.devList);
         int i = all.indexOf(Config.D.outDevice);
         Config.D.outDevice = all.get((i + 1) % all.size());
         Config.save();
         AudioPlayer.setDevice(Config.D.outDevice);
         if (AudioPlayer.active()) {
            SoundCloud.I.seek(AudioPlayer.position());
         }
      }) + 14;
      g.text(this.font, "Tempo", tx, ty + 5, -7892824, false);
      tx += this.font.width("Tempo") + 6;
      tx += this.pill(g, tx, ty, "-", false, mx, my, () -> {
         Config.D.speed = Math.max(50, Config.D.speed - 5);
         Config.save();
      }) + 4;
      String spv = Config.D.speed + "%";
      g.text(this.font, spv, tx + (this.font.width("150%") - this.font.width(spv)) / 2, ty + 5, Config.D.speed == 100 ? -10390 : -43776, false);
      tx += this.font.width("150%") + 4;
      tx += this.pill(g, tx, ty, "+", false, mx, my, () -> {
         Config.D.speed = Math.min(150, Config.D.speed + 5);
         Config.save();
      }) + 6;
      this.pill(g, tx, ty, "100%", false, mx, my, () -> {
         Config.D.speed = 100;
         Config.save();
      });
      ty += 24;
      tx = x + 10;
      g.text(this.font, "Song on Spin", tx, ty + 5, -7892824, false);
      tx += this.font.width("Song on Spin") + 6;
      tx += this.seg(g, tx, ty, new String[]{"Slayer", "Diana", "Hollows"}, this.spinKind, i -> this.spinKind = i) + 8;
      String kind = SpinSongs.KINDS[this.spinKind];
      SpinSong ss = Config.D.spinSongs.get(kind);
      tx += this.pill(
            g,
            tx,
            ty,
            Theme.tr("Aktuellen Song hier setzen", "Use current song here"),
            true,
            mx,
            my,
            () -> {
               SpinSong n = SpinSongs.fromCurrent(this.lib());
               if (n == null) {
                  SoundCloud.I.status = Theme.tr(
                     "Erst einen Song abspielen – er startet im Spin an der aktuellen Stelle.", "Play a song first – the spin starts it at the current spot."
                  );
               } else {
                  Config.D.spinSongs.put(kind, n);
                  Config.save();
               }
            }
         )
         + 6;
      if (ss != null) {
         tx += this.pill(g, tx, ty, "✕", false, mx, my, () -> {
            Config.D.spinSongs.remove(kind);
            Config.save();
         }) + 6;
         long s = ss.startMs / 1000L;
         g.text(
            this.font,
            Theme.fit(
               this.font, (ss.source == 0 ? "§a" : "§6") + ss.title + " §7@" + s / 60L + ":" + String.format("%02d", s % 60L), Math.max(40, x + aw - 10 - tx)
            ),
            tx,
            ty + 5,
            -1446409,
            false
         );
      } else {
         g.text(this.font, Theme.tr("§8kein Song", "§8no song"), tx, ty + 5, -10656384, false);
      }

      g.text(
         this.font,
         Theme.tr(
            "§8Bass/Höhen/Tempo: Spiel-Player (SoundCloud). Spin-Song: SoundCloud im Spiel, Spotify über die App.",
            "§8Bass/treble/tempo: in-game player (SoundCloud). Spin song: SoundCloud in game, Spotify via the app."
         ),
         x + 10,
         ty + 22,
         -10656384,
         false
      );
      g.text(
         this.font,
         Theme.tr(
            "§8Vorschau der HUD-Karte siehst du in der gewählten Ecke · Tasten: Steuerung → Tastenbelegung → SkyNet Music · /music",
            "§8The HUD preview shows in the chosen corner · Keys: Controls → Key binds → SkyNet Music · /music"
         ),
         x + 10,
         ay + 218,
         -10656384,
         false
      );
   }

   private void player(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
      Library l = this.lib();
      g.fill(x, y, x + w, y + h, -16118506);
      g.fill(x, y, x + w, y + 1, -14735552);
      Track t = l.now();
      int acc = l.color();
      int infoW = Math.min(240, w / 3);
      if (t != null) {
         Cover.draw(g, t.art(), x + 10, y + 8, 40, acc);
         g.text(this.font, Theme.fit(this.font, t.title(), infoW - 60), x + 58, y + 12, -1446409, true);
         g.text(this.font, Theme.fit(this.font, t.artist(), infoW - 60), x + 58, y + 24, -7892824, false);
         g.text(this.font, Theme.fit(this.font, l.where(), infoW - 60), x + 58, y + 36, -10656384, false);
      } else {
         g.text(this.font, Theme.tr("Nichts läuft", "Nothing playing"), x + 14, y + 16, -7892824, false);
         g.text(
            this.font,
            l.connected()
               ? Theme.tr("Wähle einen Titel aus der Liste", "Pick a track from the list")
               : l.name() + Theme.tr(" ist nicht verbunden", " is not connected"),
            x + 14,
            y + 28,
            -10656384,
            false
         );
      }

      int mid = x + w / 2;
      int by = y + 6;
      String sh = Theme.tr("Zufall", "Shuffle");
      int shw = this.font.width(sh) + 12;
      boolean shOn = l.shuffle();
      boolean shHov = this.over(mx, my, mid - 74 - shw, by + 5, shw, 14);
      Theme.box(g, mid - 74 - shw, by + 5, shw, 14, shOn ? Theme.alpha(acc, 51) : (shHov ? -15393746 : -15789022), shOn ? acc : -14735552);
      g.text(this.font, sh, mid - 74 - shw + 6, by + 8, shOn ? -1446409 : -7892824, false);
      this.hits.add(new MusicScreen.Hit(mid - 74 - shw, by + 5, shw, 14, () -> l.setShuffle(!l.shuffle())));
      this.iconButton(g, mid - 48, by + 2, 22, 3, false, mx, my, l::prev);
      this.iconButton(g, mid - 14, by - 1, 28, l.playing() ? 1 : 0, true, mx, my, l::toggle);
      this.iconButton(g, mid + 26, by + 2, 22, 2, false, mx, my, l::next);
      int pbW = Math.min(420, w - 2 * infoW - 40);
      int pbX = mid - pbW / 2;
      int pbY = y + h - 14;
      long dur = t == null ? 0L : Math.max(1L, t.durationMs());
      long pos = this.drag == 2 ? (long)(this.dragRel * dur) : l.positionMs();
      String a = Theme.time(pos);
      String b = Theme.time(dur);
      g.text(this.font, a, pbX - 6 - this.font.width(a), pbY - 3, this.drag == 2 ? -1446409 : -10656384, false);
      g.text(this.font, b, pbX + pbW + 6, pbY - 3, -10656384, false);
      boolean pbHov = this.over(mx, my, pbX, pbY - 5, pbW, 12) && t != null || this.drag == 2;
      this.bar(g, pbX, pbY, pbW, t == null ? 0.0 : Math.min(1.0, (double)pos / dur), acc, pbHov);
      if (t != null) {
         long fd = dur;
         this.hits.add(new MusicScreen.Hit(pbX - 3, pbY - 5, pbW + 6, 12, () -> this.startDrag(2, pbX, pbW, fd)));
      }

      int vol = this.drag == 1 ? (int)Math.round(this.dragRel * 100.0) : l.volume();
      int vw = 96;
      int vx = x + w - vw - 16;
      int vy = y + h / 2 + 2;
      this.volX = vx - 20;
      this.volY = vy - 16;
      this.volW = vw + 24;
      this.volH = 26;
      int sc = this.over(mx, my, vx - 18, vy - 5, 12, 12) ? -1446409 : -7892824;
      g.fill(vx - 17, vy - 1, vx - 14, vy + 4, sc);
      triLeft(g, vx - 16, vy - 4, 11, sc);
      if (vol > 0) {
         g.fill(vx - 9, vy, vx - 8, vy + 3, sc);
      }

      if (vol > 50) {
         g.fill(vx - 7, vy - 2, vx - 6, vy + 5, sc);
      }

      if (vol == 0) {
         g.text(this.font, "§c×", vx - 10, vy - 3, -303249, false);
      }

      this.hits.add(new MusicScreen.Hit(vx - 18, vy - 5, 12, 12, () -> {
         int cur = l.volume();
         if (cur > 0) {
            this.unmuteVol = cur;
            l.setVolume(0);
         } else {
            l.setVolume(this.unmuteVol > 0 ? this.unmuteVol : 50);
         }

         Config.save();
      }));
      String vs = vol < 0 ? "–" : vol + "%";
      g.text(this.font, vs, vx + vw - this.font.width(vs), vy - 13, this.drag == 1 ? -1446409 : -7892824, false);
      g.text(this.font, Theme.tr("Lautstärke", "Volume"), vx, vy - 13, -10656384, false);
      boolean vHov = this.over(mx, my, vx - 3, vy - 5, vw + 6, 13) || this.drag == 1;
      this.bar(g, vx, vy, vw, vol < 0 ? 0.0 : vol / 100.0, acc, vHov);
      this.hits.add(new MusicScreen.Hit(vx - 3, vy - 5, vw + 6, 13, () -> this.startDrag(1, vx, vw, 0L)));
      if (src == 1 && l.playing() && l.positionMs() > 0L) {
         float lv = AudioPlayer.level();
         g.fill(vx, vy + 8, vx + 30, vy + 11, -13945515);
         g.fill(vx, vy + 8, vx + (int)(30.0F * Math.min(1.0F, lv)), vy + 11, lv > 0.01F ? -13315175 : -303249);
         g.text(this.font, "§8" + Theme.fit(this.font, AudioPlayer.usedDevice(), vw - 34), vx + 34, vy + 6, -10656384, false);
      } else if (src == 1 && (Config.D.bass > 0 || Config.D.treble != 0)) {
         g.text(
            this.font,
            "§8"
               + (Config.D.bass > 0 ? "Bass " + (Theme.de() ? BASS : BASS_EN)[Config.D.bass] : "")
               + (
                  Config.D.treble != 0
                     ? (Config.D.bass > 0 ? " · " : "") + Theme.tr("Höhen ", "Treble ") + (Config.D.treble > 0 ? "+" : "") + Config.D.treble * 3 + " dB"
                     : ""
               ),
            vx,
            vy + 7,
            -10656384,
            false
         );
      }

      if (l.connected()) {
         if (src == 1 && t != null && l.playing() && l.positionMs() == 0L) {
            g.text(this.font, "§e" + Theme.tr("Lädt Stream…", "Loading stream…"), vx - 40, vy + 17, -10656384, false);
         }

         if (src == 1 && !AudioPlayer.error().isEmpty() && t != null && !l.playing()) {
            g.text(this.font, Theme.fit(this.font, AudioPlayer.error(), vw + 40), vx - 40, vy + 8, -303249, false);
         }
      }
   }

   private void startDrag(int kind, int x, int w, long dur) {
      this.drag = kind;
      this.dragX = x;
      this.dragW = w;
      this.dragDur = dur;
      this.dragTo(this.lastClickX);
   }

   private void dragTo(double mx) {
      this.dragRel = Math.max(0.0, Math.min(1.0, (mx - this.dragX) / this.dragW));
      if (this.drag == 1) {
         this.lib().setVolume((int)Math.round(this.dragRel * 100.0));
      }
   }

   private void endDrag() {
      if (this.drag == 2) {
         this.lib().seek((long)(this.dragRel * this.dragDur));
      }

      if (this.drag == 1) {
         Config.save();
      }

      this.drag = 0;
   }

   private void bar(GuiGraphicsExtractor g, int x, int y, int w, double rel, int acc, boolean hov) {
      int fw = (int)Math.round(w * Math.max(0.0, Math.min(1.0, rel)));
      g.fill(x, y, x + w, y + 3, -13945515);
      g.fill(x, y, x + fw, y + 3, hov ? Theme.mix(acc, -1, 0.25F) : acc);
      if (hov) {
         g.fill(x + fw - 3, y - 2, x + fw + 3, y + 5, -1446409);
         g.fill(x + fw - 2, y - 3, x + fw + 2, y + 6, -1446409);
      }
   }

   private void doSearch() {
      if (this.search != null) {
         query = this.search.getValue().trim();
         if (!query.isEmpty()) {
            for (int s = 0; s < 2; s++) {
               Library lb = s == 0 ? Spotify.I : SoundCloud.I;
               if (lb.isLink(query)) {
                  if (s != src) {
                     src = s;
                     Config.D.source = s;
                     Config.save();
                  }

                  if (!lb.connected()) {
                     lb.status = lb.name() + Theme.tr(" ist nicht verbunden.", " is not connected.");
                     return;
                  }

                  lb.openLink(query);
                  this.setFocused(null);
                  return;
               }
            }

            if (view != 2) {
               view = 2;
               this.scroll = 0.0;
            }

            this.lib().search(query);
            this.setFocused(null);
         }
      }
   }

   private MouseButtonEvent v(MouseButtonEvent e) {
      return new MouseButtonEvent(e.x() * this.f, e.y() * this.f - D, e.buttonInfo());
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent re, boolean doubled) {
      MouseButtonEvent e = this.v(re);
      if (super.mouseClicked(e, doubled)) {
         return true;
      }

      this.setFocused(null);
      double mx = e.x();
      double my = e.y();
      this.lastClickX = mx;

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         MusicScreen.Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }

      return false;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent e) {
      if (this.drag != 0) {
         this.endDrag();
         return true;
      } else {
         return super.mouseReleased(this.v(e));
      }
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      if (this.drag != 0) {
         this.dragTo(e.x() * this.f);
         return true;
      } else {
         return super.mouseDragged(this.v(e), dx * this.f, dy * this.f);
      }
   }

   @Override
   public void mouseMoved(double mx, double my) {
      super.mouseMoved(mx * this.f, my * this.f - D);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double vv) {
      if (this.over((int)(mx * this.f), (int)(my * this.f) - D, this.volX, this.volY, this.volW, this.volH) && this.lib().volume() >= 0) {
         this.lib().setVolume(this.lib().volume() + (int)Math.signum(vv) * Config.D.volStep);
         Config.save();
         return true;
      }

      this.scroll -= vv * 28.0;
      if (this.scroll < 0.0) {
         this.scroll = 0.0;
      }

      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent e) {
      if ((e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER) && this.search != null && this.search.isFocused()) {
         this.doSearch();
         return true;
      } else if (e.key() == InputConstants.KEY_SPACE && this.getFocused() == null) {
         this.lib().toggle();
         return true;
      } else {
         return super.keyPressed(e);
      }
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
