package net.skynet.slayer;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/**
 * Session-Karte: Rückblick als 1200×675-Bild (Kristall-Stil) → screenshots/skynet-session-….png,
 * unter Windows zusätzlich in die Zwischenablage (zum Einfügen in Discord). Nur auf Knopfdruck.
 */
public final class SessionCard {
   public static final int W = 1200;
   public static final int H = 675;
   private static final Color BG0 = new Color(0x0B0718);
   private static final Color BG1 = new Color(0x1C0F3A);
   private static final Color ACCENT = new Color(0xC08CFF);
   private static final Color TEXT = new Color(0xEEE6FF);
   private static final Color DIM = new Color(0x9A8CB8);
   private static final Color GOLD = new Color(0xFFD86B);

   private SessionCard() {
   }

   /** Daten der Karte (testbar ohne Spiel). */
   public record Data(String title, String date, String[][] stats, List<Object[]> drops, String slayer, int slayerColor, String[][] since, double[] unlucky,
      int[] sinceColors, String footer) {
   }

   public static Data collect() {
      List<Config.Drop> drops = Session.drops();
      double value = 0.0;
      Map<String, Object[]> agg = new LinkedHashMap<>();
      for (Config.Drop d : drops) {
         double v = d.value;
         if (!(v >= 100.0)) {
            double live = SkyItems.price(d.name, d.id);
            v = Double.isNaN(live) ? 0.0 : live * Math.max(1, d.count); // Wert beim Drop fehlte: aktueller Preis
         }
         value += Math.max(0.0, v);
         Object[] a = agg.computeIfAbsent(d.slayer + "|" + d.name, k -> new Object[]{d.name, d.rank, 0, 0.0, d.id});
         a[2] = (Integer)a[2] + Math.max(1, d.count);
         a[3] = (Double)a[3] + Math.max(0.0, v);
      }
      int items = 0;
      for (Object[] a : agg.values()) {
         items += (Integer)a[2];
      }
      List<Object[]> list = new ArrayList<>(agg.values());
      list.sort((a, b) -> {
         int r = (Integer)b[1] - (Integer)a[1];
         return r != 0 ? r : Double.compare((Double)b[3], (Double)a[3]);
      });
      double pr = Session.profit();
      double ph = Session.perHour(pr);
      long act = Session.activeMs() / 60000L;
      String[][] stats = {
         {"ACTIVE TIME", act >= 60 ? act / 60 + "h " + act % 60 + "m" : act + "m"},
         {"KILLS", String.valueOf(Session.kills())},
         {"DROPS", String.valueOf(items)},
         {"DROP VALUE", Slayer.fmt(value)},
         {"PROFIT", (pr < 0 ? "-" : "") + Slayer.fmt(Math.abs(pr))},
         {"COINS / H", Double.isNaN(ph) ? "–" : Slayer.fmt(ph)}
      };
      SlayerType t = mainSlayer();
      String[][] since = new String[4][];
      double[] unl = new double[4];
      int[] cols = new int[4];
      String[] heads = {"Drop", "Crazy Rare", "RNGesus", "Golden"};
      int[] ranks = {1, 3, 4, 5};
      for (int i = 0; i < 4; i++) {
         String v = t == null ? "–" : Session.since(t, ranks[i]);
         since[i] = new String[]{heads[i], v};
         double p = t == null ? 0.0 : Odds.chanceRank(t, ranks[i]);
         long n = parse(v);
         unl[i] = p > 0.0 && n >= 0 ? Odds.unlucky(p, n) : -1.0;
         cols[i] = i == 0 ? 0xFFEEE6FF : SkyItems.rankColor(ranks[i]);
      }
      String date = new SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.ROOT).format(new Date());
      String ver = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("skynet").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
      return new Data("SLAYER SESSION", date, stats, list, t == null ? "Slayer" : t.display, t == null ? 0xFFC08CFF : t.color, since, unl, cols,
         "SkyNet " + ver);
   }

   static long parse(String v) {
      try {
         return Long.parseLong(v.replaceAll("[≈+,]", "").trim());
      } catch (NumberFormatException e) {
         return -1L;
      }
   }

   /** Slayer mit den meisten Kills dieser Session, sonst der aktuelle. */
   static SlayerType mainSlayer() {
      Map<String, Integer> n = new LinkedHashMap<>();
      for (Config.Kill k : new ArrayList<>(Config.D.kills)) {
         if (k != null && k.at >= Session.startAt && k.slayer != null && !k.slayer.isEmpty()) {
            n.merge(k.slayer, 1, Integer::sum);
         }
      }
      String best = null;
      int max = 0;
      for (Map.Entry<String, Integer> e : n.entrySet()) {
         if (e.getValue() > max) {
            max = e.getValue();
            best = e.getKey();
         }
      }
      if (best != null) {
         try {
            return SlayerType.valueOf(best);
         } catch (IllegalArgumentException ignored) {
         }
      }
      return Slayer.type != null ? Slayer.type : Slayer.lastType;
   }

   static Color c(int argb) {
      return new Color(argb | 0xFF000000);
   }

   static BufferedImage icon(Path dir, String id) {
      if (dir == null || id == null || id.isEmpty()) {
         return null;
      }
      try {
         File f = dir.resolve(id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_") + ".png").toFile();
         return f.isFile() ? ImageIO.read(f) : null;
      } catch (Exception e) {
         return null;
      }
   }

   public static BufferedImage render(Data d, Path iconDir) {
      BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = img.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
      // Hintergrund: Verlauf + zwei Kristall-Glows + feine Facetten
      g.setPaint(new GradientPaint(0, 0, BG1, W, H, BG0));
      g.fillRect(0, 0, W, H);
      Color sc = c(d.slayerColor());
      g.setPaint(new RadialGradientPaint(W * 0.85f, H * 0.1f, 520f, new float[]{0f, 1f}, new Color[]{alpha(sc, 70), alpha(sc, 0)}));
      g.fillRect(0, 0, W, H);
      g.setPaint(new RadialGradientPaint(W * 0.1f, H * 0.95f, 480f, new float[]{0f, 1f}, new Color[]{alpha(ACCENT, 55), alpha(ACCENT, 0)}));
      g.fillRect(0, 0, W, H);
      g.setStroke(new BasicStroke(1f));
      for (int i = 0; i < 9; i++) {
         g.setColor(alpha(ACCENT, 10 + i % 3 * 4));
         int x = 120 + i * 130;
         g.drawLine(x, 0, x - 260, H);
      }
      // Rahmen
      g.setStroke(new BasicStroke(3f));
      g.setPaint(new GradientPaint(0, 0, alpha(ACCENT, 230), W, H, alpha(sc, 230)));
      g.draw(new RoundRectangle2D.Float(8, 8, W - 16, H - 16, 28, 28));
      g.setStroke(new BasicStroke(1f));
      g.setColor(alpha(Color.WHITE, 30));
      g.draw(new RoundRectangle2D.Float(14, 14, W - 28, H - 28, 22, 22));

      // Kopf
      g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
      g.setColor(ACCENT);
      g.drawString("✦ SKYNET", 44, 58);
      g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 42));
      g.setColor(TEXT);
      g.drawString(d.title(), 44, 104);
      int tw = g.getFontMetrics().stringWidth(d.title());
      g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
      g.setColor(sc);
      g.drawString("· " + d.slayer(), 44 + tw + 14, 102);
      g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
      g.setColor(DIM);
      int dw = g.getFontMetrics().stringWidth(d.date());
      g.drawString(d.date(), W - 44 - dw, 58);

      // Kennzahlen-Kacheln
      int n = d.stats().length;
      int gap = 12;
      int tileW = (W - 88 - gap * (n - 1)) / n;
      for (int i = 0; i < n; i++) {
         int x = 44 + i * (tileW + gap);
         int y = 130;
         Color col = i == 4 ? (d.stats()[i][1].startsWith("-") ? new Color(0xFF6B6B) : new Color(0x6BFF9E)) : i == 3 ? GOLD : ACCENT;
         tile(g, x, y, tileW, 86, col);
         g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
         g.setColor(DIM);
         g.drawString(d.stats()[i][0], x + 16, y + 28);
         g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
         g.setColor(i == 4 ? col : TEXT);
         g.drawString(d.stats()[i][1], x + 16, y + 66);
      }

      // Drops (links)
      int lx = 44;
      int ly = 252;
      int lw = 690;
      tile(g, lx, ly, lw, H - ly - 64, ACCENT);
      g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
      g.setColor(ACCENT);
      g.drawString("DROPS THIS SESSION", lx + 18, ly + 30);
      List<Object[]> drops = d.drops();
      int rowH = 34;
      int max = Math.min(drops.size(), 9);
      int cols = drops.size() > 9 ? 2 : 1;
      max = Math.min(drops.size(), cols == 2 ? 18 : 9);
      int colW = (lw - 36) / cols;
      for (int i = 0; i < max; i++) {
         Object[] a = drops.get(i);
         int cx = lx + 18 + i / 9 * colW;
         int cy = ly + 46 + i % 9 * rowH;
         Color rc = c(SkyItems.rankColor((Integer)a[1]));
         g.setColor(alpha(rc, 38));
         g.fill(new RoundRectangle2D.Float(cx, cy, colW - 10, rowH - 6, 10, 10));
         g.setColor(rc);
         g.fillRect(cx, cy + 3, 3, rowH - 12);
         BufferedImage ic = icon(iconDir, (String)a[4]);
         if (ic != null) {
            g.drawImage(ic, cx + 8, cy + 2, 24, 24, null);
         }
         int tx = cx + (ic != null ? 40 : 14);
         String val = (Double)a[3] >= 100.0 ? Slayer.fmt((Double)a[3]) : "";
         String cnt = "x" + a[2];
         g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
         int vw = g.getFontMetrics().stringWidth(val);
         int cw = g.getFontMetrics().stringWidth(cnt);
         g.setColor(GOLD);
         g.drawString(val, cx + colW - 22 - vw, cy + 20);
         g.setColor(TEXT);
         g.drawString(cnt, cx + colW - 30 - vw - cw, cy + 20);
         g.setColor(rc);
         g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
         g.drawString(fit(g, (String)a[0], cx + colW - 40 - vw - cw - tx), tx, cy + 20);
      }
      if (drops.isEmpty()) {
         g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
         g.setColor(DIM);
         g.drawString("No drops yet this session", lx + 18, ly + 70);
      } else if (drops.size() > max) {
         g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
         g.setColor(DIM);
         g.drawString("+" + (drops.size() - max) + " more", lx + lw - 90, ly + 30);
      }

      // Bosse seit / Pech-Meter (rechts)
      int rx = lx + lw + 16;
      int rw = W - 44 - rx;
      tile(g, rx, ly, rw, H - ly - 64, sc);
      g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
      g.setColor(sc);
      g.drawString("BOSSES SINCE LAST …", rx + 18, ly + 30);
      for (int i = 0; i < 4; i++) {
         int y = ly + 50 + i * 78;
         Color col = c(d.sinceColors()[i]);
         g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
         g.setColor(col);
         g.drawString(d.since()[i][0], rx + 18, y + 16);
         g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
         g.setColor(TEXT);
         String v = d.since()[i][1];
         int vw = g.getFontMetrics().stringWidth(v);
         g.drawString(v, rx + rw - 18 - vw, y + 22);
         double u = d.unlucky()[i];
         if (u >= 0.0) {
            int bx = rx + 18;
            int bw = rw - 36;
            int by = y + 36;
            g.setColor(alpha(Color.WHITE, 22));
            g.fill(new RoundRectangle2D.Float(bx, by, bw, 10, 10, 10));
            Color uc = u < 0.5 ? new Color(0x6BFF9E) : u < 0.8 ? GOLD : new Color(0xFF6B6B);
            g.setPaint(new GradientPaint(bx, 0, alpha(uc, 160), bx + bw, 0, uc));
            g.fill(new RoundRectangle2D.Float(bx, by, Math.max(10, (float)(bw * u)), 10, 10, 10));
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
            g.setColor(DIM);
            g.drawString(String.format(Locale.ROOT, "Unluckier than %.0f%% of players", u * 100.0), bx, by + 28);
         }
      }

      // Fuß
      g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
      g.setColor(alpha(ACCENT, 200));
      g.drawString(d.footer(), 44, H - 30);
      g.dispose();
      return img;
   }

   static void tile(Graphics2D g, int x, int y, int w, int h, Color c) {
      g.setPaint(new GradientPaint(x, y, alpha(c, 40), x, y + h, alpha(c, 14)));
      g.fill(new RoundRectangle2D.Float(x, y, w, h, 18, 18));
      g.setColor(alpha(c, 110));
      g.setStroke(new BasicStroke(1.5f));
      g.draw(new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, w - 1, h - 1, 18, 18));
      g.setColor(alpha(Color.WHITE, 26));
      g.drawLine(x + 12, y + 1, x + w - 12, y + 1);
   }

   static String fit(Graphics2D g, String s, int w) {
      if (g.getFontMetrics().stringWidth(s) <= w) {
         return s;
      }
      while (s.length() > 1 && g.getFontMetrics().stringWidth(s + "…") > w) {
         s = s.substring(0, s.length() - 1);
      }
      return s + "…";
   }

   static Color alpha(Color c, int a) {
      return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
   }

   /** Knopf „Session-Karte“: rendern, speichern, (Windows) kopieren, Link in den Chat. Läuft im Hintergrund. */
   public static void export() {
      Minecraft mc = Minecraft.getInstance();
      Data d = collect();
      Path dir = mc.gameDirectory.toPath().resolve("screenshots");
      Path icons = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("icons");
      Thread th = new Thread(() -> {
         try {
            Files.createDirectories(dir);
            Path f = dir.resolve("skynet-session-" + new SimpleDateFormat("yyyy-MM-dd_HH.mm.ss", Locale.ROOT).format(new Date()) + ".png");
            ImageIO.write(render(d, icons), "png", f.toFile());
            boolean copied = copy(f);
            mc.execute(() -> {
               if (mc.player != null) {
                  Component link = Component.literal("§d§n" + f.getFileName())
                     .withStyle(st -> st.withClickEvent(new ClickEvent.OpenFile(f.toFile().getAbsolutePath()))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("§7Open image"))));
                  mc.player.sendSystemMessage(Component.literal(copied
                        ? "§c[SkyNet Slayer] §r§7" + net.skynet.slayer.Theme.tr("Session-Karte kopiert – in Discord einfügen (Strg+V). ", "Session card copied – paste it in Discord (Ctrl+V). ")
                        : "§c[SkyNet Slayer] §r§7" + net.skynet.slayer.Theme.tr("Session-Karte gespeichert: ", "Session card saved: "))
                     .append(link));
               }
            });
         } catch (Exception e) {
            mc.execute(() -> SlayerClient.msg("§c" + net.skynet.slayer.Theme.tr("Session-Karte fehlgeschlagen: ", "Session card failed: ") + e.getMessage()));
         }
      }, "SkyNet session card");
      th.setDaemon(true);
      th.start();
   }

   /** Bild in die Windows-Zwischenablage (Minecraft läuft ohne AWT-Fenster, daher über PowerShell). */
   static boolean copy(Path f) {
      if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
         return false;
      }
      try {
         String p = f.toAbsolutePath().toString().replace("'", "''");
         Process pr = new ProcessBuilder("powershell", "-NoProfile", "-STA", "-WindowStyle", "Hidden", "-Command",
            "Add-Type -AssemblyName System.Windows.Forms,System.Drawing; [System.Windows.Forms.Clipboard]::SetImage([System.Drawing.Image]::FromFile('" + p + "'))")
            .redirectErrorStream(true).start();
         pr.getInputStream().readAllBytes();
         return pr.waitFor() == 0;
      } catch (Exception e) {
         return false;
      }
   }
}
