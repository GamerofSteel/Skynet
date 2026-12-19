package net.skynet.window;

import com.sun.jna.platform.win32.WinDef.HWND;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.Fmt;
import net.skynet.Safe;
import net.skynet.common.Fx;
import net.skynet.common.JsonCfg;
import net.skynet.compat.GameWindow;
import net.skynet.compat.Mc;
import net.skynet.gui.Theme;

/**
 * Ein echtes Programmfenster (Browser) über Minecraft halten. Das Fenster bleibt beim Browser (Login, Ton, Klicks),
 * die Mod setzt nur Position, Größe und „immer oben“. Läuft im Client-Tick, nur solange ein Platz aktiv ist.
 */
public final class Dock {
   public static final class Data {
      public float x = 0.68F;
      public float y = 0.02F;
      public float w = 0.30F;
      public float h = 0.34F;
   }

   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-window.json", Data.class, Data::new);
   static Data D = new Data();
   static final int AC = 0xFFB57CFF;
   private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
   /** Platz wartet auf ein Fenster (erst nach /skynet window, damit nichts aus Versehen andockt). */
   static boolean armed;
   private static HWND docked;
   private static String dockedTitle = "";
   /** Altes Rechteck, null = war minimiert (dann gibt es keine sinnvolle alte Position). */
   private static int[] origin;
   private static boolean wasMax;
   private static boolean wasTop;
   private static HWND dragged;
   private static int[] target;
   /** Rechteck, in dem das Fenster zur Ruhe gekommen ist; null = noch am Platzieren. */
   private static int[] lastFrame;
   private static int tries;
   private static boolean hold;
   private static boolean closing;
   /** Hat sonst eine Titelleiste: fehlt sie, zeigt der Browser gerade Vollbild (Video oder F11). */
   private static boolean framed;
   /** Minecraft oder das Fenster ist vorne: Rahmen wird gehalten. */
   private static boolean active;

   private Dock() {
   }

   public static void load() {
      D = FILE.load();
      set(Zone.clamp(D.x, D.y, D.w, D.h));
      if (WINDOWS) {
         // auch bei einem Absturz soll der Browser nicht „immer oben“ bleiben
         Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
               closing = true;
               release(true);
            } catch (Throwable ignored) {
            }
         }, "SkyNet window release"));
      }
   }

   public static boolean supported() {
      return WINDOWS;
   }

   static float[] zone() {
      return new float[]{D.x, D.y, D.w, D.h};
   }

   static void set(float[] z) {
      D.x = z[0];
      D.y = z[1];
      D.w = z[2];
      D.h = z[3];
   }

   static void save() {
      FILE.save();
   }

   static boolean isDocked() {
      return docked != null;
   }

   static String title() {
      return dockedTitle;
   }

   static List<Win.Entry> windows() {
      return Safe.get("window list", Win::list, List.of());
   }

   /** Minecraft.pauseIfInactive: kein Pausenmenü, während man im Browser klickt oder ihn gerade hereinzieht. */
   public static boolean holdPause() {
      return hold;
   }

   public static void stop() {
      closing = true;
      FILE.flush();
      if (WINDOWS) {
         Safe.run("window release", () -> release(true));
      }
   }

   static void dock(HWND h) {
      if (docked != null && !docked.equals(h)) {
         release(true);
      }
      if (docked == null) {
         origin = Win.minimized(h) ? null : Win.outer(h);
         wasMax = Win.maximized(h);
         wasTop = Win.topmost(h);
         framed = !Win.bare(h) || Win.fillsMonitor(h);
      }
      docked = h;
      dockedTitle = Win.title(h);
      target = null;
      armed = true;
      Fx.sound("block.amethyst_block.chime", 1.2F, 0.8F);
   }

   /** restore = auf alte Größe und Position zurück, sonst bleibt das Fenster, wo der User es hingezogen hat. */
   static synchronized void release(boolean restore) {
      HWND h = docked;
      docked = null;
      if (h == null || !Win.exists(h)) {
         return;
      }
      boolean video = framed && Win.bare(h);
      if (video && restore && origin != null) {
         Win.force(h, origin);
      }
      if (!wasTop) {
         Win.lower(h, null);
      }
      if (restore && !video && !Win.minimized(h)) {
         // Maximieren nimmt den Fokus: im Vollbild nur die alte Fläche setzen
         if (wasMax && (closing || !GameWindow.borderless())) {
            Win.maximize(h);
         } else if (origin != null) {
            Win.setOuter(h, origin);
         }
      }
   }

   static void remove() {
      release(true);
      armed = false;
      hold = false;
   }

   private static boolean video() {
      return framed && Win.bare(docked) && !Win.minimized(docked);
   }

   /** Jedes Bild: schaltet der Browser auf Vollbild, sofort in den Rahmen holen, damit er Minecraft nicht verdeckt. */
   public static void frameCheck() {
      if (docked != null && active && target != null) {
         Safe.run("window fullscreen", () -> {
            if (video()) {
               keepVideo();
            }
         });
      }
   }

   private static void keepVideo() {
      int[] f = Win.frame(docked);
      if (f != null && !Zone.near(f, target)) {
         Win.force(docked, target);
      }
   }

   private static HWND game(Minecraft mc) {
      return Win.hwnd(GameWindow.hwnd(mc));
   }

   public static void tick(Minecraft mc) {
      if (!WINDOWS || !armed && docked == null && !GameWindow.borderless()) {
         hold = false;
         return;
      }
      if (docked != null && !Win.exists(docked)) {
         docked = null;
         Fx.msg("§d[SkyNet]", Fmt.tr("§7Das Fenster wurde geschlossen.", "§7The window was closed."));
      }
      active = false;
      GameWindow.update(mc, docked != null);
      HWND game = game(mc);
      HWND fg = Win.foreground();
      HWND mv = Win.moving();
      hold = docked != null ? docked.equals(fg) || mv != null : armed && !Mc.fullscreen(mc);
      if (Win.minimized(game)) {
         hold = false;
         if (docked != null && !wasTop && Win.topmost(docked)) {
            Win.lower(docked, null);
         }
         return;
      }
      int[] area = GameWindow.area(mc);
      if (area[2] < 50 || area[3] < 50) {
         return;
      }
      if (mv != null) {
         dragged = mv;
         return; // nicht gegen die Maus des Users arbeiten
      }
      if (dragged != null) {
         HWND d = dragged;
         dragged = null;
         dropped(d, game, area);
      }
      if (docked != null) {
         follow(game, fg, area);
      }
   }

   private static void dropped(HWND h, HWND game, int[] area) {
      if (h.equals(game) || !Win.exists(h)) {
         return;
      }
      int[] f = Win.frame(h);
      if (h.equals(docked)) {
         if (f != null && Zone.inside(area, f[0] + f[2] / 2, f[1] + f[3] / 2)) {
            set(Zone.fractions(f, area));
            save();
            target = null;
         } else {
            release(false);
            Fx.msg("§d[SkyNet]", Fmt.tr("§7Fenster gelöst.", "§7Window released."));
         }
         return;
      }
      int[] c = Win.cursor();
      int[] z = Zone.pixels(zone(), area);
      boolean hit = c != null && Zone.inside(z, c[0], c[1]) || f != null && Zone.inside(z, f[0] + f[2] / 2, f[1] + f[3] / 2);
      if (armed && hit && Win.usable(h)) {
         dock(h);
      }
   }

   private static void follow(HWND game, HWND fg, int[] area) {
      if (!game.equals(fg) && !docked.equals(fg)) {
         // anderes Programm vorne (Alt+Tab): nicht darüber liegen. Taskleiste/Startmenü sind selbst topmost, da nichts tun
         if (!wasTop && fg != null && !Win.topmost(fg) && Win.topmost(docked)) {
            Win.lower(docked, fg);
         }
         return;
      }
      if (video()) {
         active = true;
         target = Zone.pixels(zone(), area);
         lastFrame = null;
         tries = 0;
         keepVideo();
         if (!Win.topmost(docked)) {
            Win.raise(docked);
         }
         return;
      }
      if (Win.minimized(docked) || Win.maximized(docked)) {
         Win.normal(docked);
         target = null;
         return;
      }
      int[] want = Zone.pixels(zone(), area);
      int[] f = Win.frame(docked);
      if (f == null) {
         return;
      }
      if (!Arrays.equals(want, target) || lastFrame != null && !Zone.near(f, lastFrame)) {
         target = want;
         lastFrame = null;
         tries = 0;
      }
      active = true;
      if (lastFrame == null) {
         // nach den ersten Versuchen die echte (Mindest-)Größe übernehmen
         int[] goal = tries < 3 ? want : Zone.anchor(want, f[2], f[3], area);
         if (tries > 0 && Zone.near(f, goal)) {
            lastFrame = f;
         } else if (++tries > 20) {
            release(false);
            Fx.msg("§d[SkyNet]", Fmt.tr("§cDieses Fenster lässt sich nicht andocken (läuft es als Administrator?).",
               "§cThis window cannot be docked (is it running as administrator?)."));
            return;
         } else {
            Win.place(docked, goal);
         }
      }
      if (!Win.topmost(docked)) {
         Win.raise(docked);
      }
   }

   /** Platz-Rahmen über Spiel und Menüs, solange auf ein Fenster gewartet wird. */
   public static void hint(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (!WINDOWS || !armed || docked != null || mc.gui.screen() instanceof WindowScreen || Mc.fullscreen(mc)) {
         return;
      }
      int[] r = Zone.pixels(zone(), new int[]{0, 0, g.guiWidth(), g.guiHeight()});
      frame(g, r, dragged != null);
      String t = Theme.fit(mc.font, Fmt.tr("Fenster hier loslassen", "Drop a window here"), r[2] - 8);
      g.text(mc.font, t, r[0] + r[2] / 2 - mc.font.width(t) / 2, r[1] + r[3] / 2 - 4, -1, true);
   }

   static void frame(GuiGraphicsExtractor g, int[] r, boolean hot) {
      float pulse = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 300.0));
      int c = hot ? Theme.mix(AC, -1, pulse * 0.5F) : AC;
      g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], Theme.alpha(AC, hot ? 70 : 30));
      g.fill(r[0], r[1], r[0] + r[2], r[1] + 2, c);
      g.fill(r[0], r[1] + r[3] - 2, r[0] + r[2], r[1] + r[3], c);
      g.fill(r[0], r[1], r[0] + 2, r[1] + r[3], c);
      g.fill(r[0] + r[2] - 2, r[1], r[0] + r[2], r[1] + r[3], c);
   }

   /** /skynet window debug: Zustand (ohne Fenstertitel, damit man ihn weitergeben kann). */
   static String debug(Minecraft mc) {
      if (!WINDOWS) {
         return "not Windows";
      }
      return "armed=" + armed + " docked=" + (docked != null) + " " + GameWindow.debug(mc) + " fullscreen=" + Mc.fullscreen(mc)
         + " gameFocus=" + game(mc).equals(Win.foreground())
         + " area=" + Arrays.toString(GameWindow.area(mc)) + " want=" + Arrays.toString(target)
         + (docked == null ? "" : " frame=" + Arrays.toString(Win.frame(docked)) + " topmost=" + Win.topmost(docked) + " tries=" + tries);
   }
}
